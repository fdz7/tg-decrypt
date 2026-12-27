package com.tgdecrypt

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.RandomAccessFile

/**
 * Mini shell per comandi `su -c`, con fallback "direct": se nessuna su
 * funziona (es. SELinux che blocca la transizione dalla domini app), si
 * leggono i file con la File API normale — sufficiente quando le directory
 * hanno i modi permissivi (emulatore, adb root) o quando si ha gia il root.
 *
 * Sintassi e percorsi cambiano col root: Magisk / KernelSU / APatch usano
 * `su -c cmd` (/system/bin/su); la su toybox usa `su root sh -c cmd`.
 */
object RootShell {

    private val SU_CANDIDATES = listOf(
        arrayOf("/system/bin/su", "-M", "-c"),
        arrayOf("/system/bin/su", "-M", "root", "sh", "-c"),
        arrayOf("/system/bin/su", "-c"),
        arrayOf("/system/xbin/su", "-c"),
        arrayOf("/data/local/tmp/su", "-c"),
        arrayOf("su", "-c"),
        arrayOf("/system/bin/su", "root", "sh", "-c"),
        arrayOf("/system/xbin/su", "root", "sh", "-c"),
        arrayOf("/data/local/tmp/su", "root", "sh", "-c"),
        arrayOf("su", "root", "sh", "-c"),
    )

    @Volatile private var workingStyle: Array<String>? = null
    @Volatile private var suOk: Boolean? = null

    /**
     * Ponte root senza setuid: una shell root (adb root) legge comandi da una
     * FIFO e scrive l'output in un file. Serve dove no_new_privs mata il setuid
     * (emulatori senza Magisk): la su non parte ma il demone root si.
     */
    private const val FIFO = "/data/local/tmp/rootcmd.fifo"
    private const val CMD_FILE = "/data/local/tmp/rootcmd"
    private const val ROOT_OUT = "/data/local/tmp/rootout"

    private fun fifoAvailable(): Boolean = File(FIFO).exists()

    private fun runViaFifo(cmd: String): Result<ByteArray> = try {
        File(ROOT_OUT).writeText("")
        // protocollo senza handshake: file-comando + reader in polling
        File(CMD_FILE).writeText(cmd)
        val outF = File(ROOT_OUT)
        val endRe = Regex("==END==\\d+\\s*$")
        var s = ""
        var raw = ByteArray(0)
        val deadline = System.currentTimeMillis() + 20000
        while (System.currentTimeMillis() < deadline) {
            raw = outF.readBytes()
            s = String(raw, Charsets.ISO_8859_1)  // 1 byte = 1 char: lossless
            if (endRe.containsMatchIn(s)) break
            Thread.sleep(60)
        }
        if (!endRe.containsMatchIn(s)) {
            Result.failure(RuntimeException("fifo: timeout senza ==END=="))
        } else {
            val idx = s.lastIndexOf("==END==")
            val body = raw.copyOfRange(0, idx)
            val code = s.substring(idx + 7).trim().toIntOrNull() ?: 1
            if (code == 0) Result.success(body)
            else Result.failure(RuntimeException("fifo exit=$code: " + String(body, Charsets.ISO_8859_1).take(200)))
        }
    } catch (t: Throwable) {
        Result.failure(t)
    }

    private fun exec(style: Array<String>, cmd: String): Process =
        Runtime.getRuntime().exec(style + cmd)

    private fun runWith(style: Array<String>, cmd: String): Result<ByteArray> = try {
        val p = exec(style, cmd)
        val out = p.inputStream.readBytes()
        val err = p.errorStream.readBytes()
        val code = p.waitFor()
        if (code == 0) Result.success(out)
        else Result.failure(RuntimeException("su exit=$code: " + err.toString(Charsets.UTF_8).trim()))
    } catch (t: Throwable) {
        Result.failure(t)
    }

    private fun probeSu(): Boolean {
        suOk?.let { return it }
        for (style in SU_CANDIDATES) {
            val r = runWith(style, "id -u")
            android.util.Log.d(
                "TGDEC",
                "probe ${style.joinToString(" ")} -> " + r.fold({ "ok" }, { it.message ?: "fail" }),
            )
            if (r.isSuccess) {
                workingStyle = style
                suOk = true
                return true
            }
        }
        suOk = false
        return false
    }

    private fun resolveStyle(): Array<String> = workingStyle ?: SU_CANDIDATES.first()

    fun run(cmd: String): Result<ByteArray> {
        if (probeSu()) return runWith(workingStyle!!, cmd)
        if (fifoAvailable()) return runViaFifo(cmd)
        return Result.failure(RuntimeException("su non disponibile"))
    }

    /** true se c'e il root usable (su o demone root via fifo) o le directory si leggono senza. */
    fun hasRoot(): Boolean =
        probeSu() ||
            fifoAvailable() ||
            TgPaths.ENC_DIRS.any { listViaFile(it) != null } ||
            TgPaths.KEY_DIRS.any { namesViaFile(it, ".key") != null }

    fun debugSuOk(): Boolean = probeSu()

    /** Etichetta diagnostica: quale gamba sta leggendo i file. */
    fun pathLabel(): String = when {
        probeSu() -> "su"
        fifoAvailable() -> "bridge"
        else -> "direct"
    }

    fun readBytes(path: String): ByteArray? {
        if (probeSu() || fifoAvailable()) return run("cat '$path'").getOrNull()
        val f = File(path)
        return if (f.isFile) f.readBytes() else null
    }

    /** Sorgente di lettura di un file: processo `su cat` o FileInputStream. */
    class Source(val stream: InputStream, val finish: () -> Int)

    fun openSource(path: String): Source {
        if (probeSu()) {
            val p = exec(resolveStyle(), "cat '$path'")
            return Source(p.inputStream, { p.waitFor() })
        }
        if (fifoAvailable()) {
            val b = run("cat '$path'").getOrNull()
            if (b != null) return Source(b.inputStream(), { 0 })
        }
        return Source(FileInputStream(path), { 0 })
    }

    /** `nome<TAB>dimensione` per ogni *.enc in `dir` (una sola chiamata su). */
    fun listEncWithSize(dir: String): List<Pair<String, Long>> {
        if (probeSu() || fifoAvailable()) {
            val script =
                "cd '$dir' 2>/dev/null && for f in *.enc; do " +
                    "[ -f \"\$f\" ] && printf '%s\t%s\n' \"\$f\" \"\$(wc -c < \"\$f\")\"; " +
                    "done; true"
            val out = run(script).getOrNull() ?: return emptyList()
            return out.toString(Charsets.UTF_8).split('\n').mapNotNull { line ->
                val parts = line.split('\t')
                if (parts.size == 2 && parts[0].isNotEmpty()) {
                    parts[0] to (parts[1].trim().toLongOrNull() ?: 0L)
                } else null
            }
        }
        return listViaFile(dir) ?: emptyList()
    }

    /** Nomi file in `dir` che finiscono con `suffix`. */
    fun listNames(dir: String, suffix: String): List<String> {
        if (probeSu() || fifoAvailable()) {
            val out = run("ls -A '$dir' 2>/dev/null; true").getOrNull() ?: return emptyList()
            return out.toString(Charsets.UTF_8).split('\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() && it.endsWith(suffix) }
        }
        return namesViaFile(dir, suffix) ?: emptyList()
    }

    private fun listViaFile(dir: String): List<Pair<String, Long>>? {
        val d = File(dir)
        if (!d.isDirectory) return null
        return d.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".enc") }
            ?.map { it.name to it.length() }
    }

    fun debugEnc(dir: String): List<String>? = listViaFile(dir)?.map { it.first }

    fun debugNames(dir: String, suffix: String): List<String>? = namesViaFile(dir, suffix)

    private fun namesViaFile(dir: String, suffix: String): List<String>? {
        val d = File(dir)
        if (!d.isDirectory) return null
        return d.listFiles()?.filter { it.isFile && it.name.endsWith(suffix) }?.map { it.name }
    }
}
