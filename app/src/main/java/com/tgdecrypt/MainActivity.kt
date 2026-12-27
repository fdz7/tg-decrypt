package com.tgdecrypt

import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val scope: CoroutineScope = MainScope()

    private lateinit var list: RecyclerView
    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private lateinit var adapter: FileAdapter

    private var items: List<EncFile> = emptyList()
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        setSupportActionBar(findViewById(R.id.toolbar))

        list = findViewById(R.id.list)
        status = findViewById(R.id.status)
        progress = findViewById(R.id.progress)

        list.layoutManager = LinearLayoutManager(this)
        adapter = FileAdapter()
        list.adapter = adapter

        findViewById<Button>(R.id.btnScan).setOnClickListener { doScan() }
        findViewById<Button>(R.id.btnDecryptNew).setOnClickListener { doDecrypt(onlyNew = true) }
        findViewById<Button>(R.id.btnDecryptAll).setOnClickListener { doDecrypt(onlyNew = false) }

        AutoDecrypt.schedule(this)

        if (!RootShell.hasRoot()) {
            status.text = getString(R.string.no_root)
        } else {
            doScan()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    // backup della stessa azione dalla toolbar, se la riga dei pulsanti
    // venisse mangiata dagli inset su qualche versione
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.menuScan -> {
            doScan()
            true
        }
        R.id.menuDecryptNew -> {
            doDecrypt(onlyNew = true)
            true
        }
        R.id.menuDecryptAll -> {
            doDecrypt(onlyNew = false)
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    private fun doScan() {
        if (busy) return
        busy = true
        status.text = "Scansione…"
        scope.launch(Dispatchers.IO) {
            val found = TgDecryptor.scan(this@MainActivity)
            val done = TgDecryptor.doneSet(this@MainActivity)
            items = found
            val withKey = found.count { it.keyPath != null }
            val seen = found.count { done.contains("${it.name}:${it.size}") }
            val keySeen = TgDecryptor.countKeys()
            launch(Dispatchers.Main) {
                adapter.submit(found)
                progress.max = found.size.coerceAtLeast(1)
                progress.progress = 0
                status.text = "Trovati ${found.size} file .enc — $withKey con chiave, $seen gia decriptati." +
                    " (.key visibili: $keySeen, via: ${RootShell.pathLabel()})"
                busy = false
            }
        }
    }

    private fun doDecrypt(onlyNew: Boolean) {
        if (busy) return
        if (items.isEmpty()) {
            doScan()
            return
        }
        busy = true
        scope.launch(Dispatchers.Main) {
            val report = TgDecryptor.decryptBatch(
                this@MainActivity, items, onlyNew,
            ) { index, total, file, ok ->
                // il callback arriva dal dispatcher IO: la UI va aggiornata sul main
                runOnUiThread {
                    progress.max = total
                    progress.progress = index
                    status.text = "${if (ok) "Decriptata" else "Errore"}: ${file.name} ($index/$total)"
                    adapter.refreshStatus(file, ok)
                }
            }
            status.text = "Fatto: ${report.done} decriptate, ${report.failed} fallite, " +
                "${report.skippedNoKey} senza chiave. Uscita: ${TgPaths.OUT_RELATIVE_PATH}"
            busy = false
        }
    }

    inner class FileAdapter : RecyclerView.Adapter<FileAdapter.VH>() {

        private var rows: List<EncFile> = emptyList()
        private val statusByText = HashMap<String, String>()

        fun submit(rows: List<EncFile>) {
            this.rows = rows
            statusByText.clear()
            val done = TgDecryptor.doneSet(this@MainActivity)
            for (f in rows) {
                statusByText[f.name] = when {
                    f.keyPath == null -> getString(R.string.row_nokey)
                    done.contains("${f.name}:${f.size}") -> getString(R.string.row_seen)
                    else -> getString(R.string.row_ready)
                }
            }
            notifyDataSetChanged()
        }

        fun refreshStatus(f: EncFile, ok: Boolean) {
            statusByText[f.name] = if (ok) getString(R.string.row_done) else getString(R.string.row_failed)
            notifyDataSetChanged()
        }

        inner class VH(val view: View) : RecyclerView.ViewHolder(view) {
            val name: TextView = view.findViewById(R.id.name)
            val size: TextView = view.findViewById(R.id.size)
            val rowStatus: TextView = view.findViewById(R.id.rowStatus)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
            VH(LayoutInflater.from(parent.context).inflate(R.layout.item_file, parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) {
            val f = rows[position]
            holder.name.text = f.name.removeSuffix(".enc")
            holder.size.text = humanSize(f.size)
            val st = statusByText[f.name] ?: ""
            holder.rowStatus.text = st
            holder.rowStatus.setTextColor(
                ContextCompat.getColor(
                    holder.itemView.context,
                    when (st) {
                        getString(R.string.row_ready), getString(R.string.row_done) -> R.color.st_ok
                        getString(R.string.row_nokey) -> R.color.st_warn
                        getString(R.string.row_failed) -> R.color.st_err
                        else -> R.color.st_muted
                    },
                ),
            )
            holder.view.setOnClickListener {
                if (!busy) {
                    busy = true
                    scope.launch(Dispatchers.Main) {
                        val ok = TgDecryptor.decryptOne(this@MainActivity, f).isSuccess
                        refreshStatus(f, ok)
                        status.text = if (ok) "Decriptata: ${f.name}" else "Errore: ${f.name}"
                        busy = false
                    }
                }
            }
        }

        override fun getItemCount(): Int = rows.size
    }

    companion object {
        fun humanSize(bytes: Long): String = when {
            bytes >= 1 shl 30 -> "%.1f GB".format(bytes / 1073741824.0)
            bytes >= 1 shl 20 -> "%.1f MB".format(bytes / 1048576.0)
            bytes >= 1 shl 10 -> "%.0f KB".format(bytes / 1024.0)
            else -> "$bytes B"
        }
    }
}
