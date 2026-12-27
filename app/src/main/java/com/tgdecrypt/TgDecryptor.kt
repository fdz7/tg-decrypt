package com.tgdecrypt

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.LinkedHashMap
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

object TgPaths {
    const val TG_PKG = "org.telegram.messenger"

    /**
     * Dove Telegram mette i .enc (cache esterna; fallback interne).
     * Su WSA/Android 15 il path interno cambia vista a seconda del mount
     * namespace (/data/data vs /data/user/0 vs /data/user_de/0): si provano tutte.
     */
    val ENC_DIRS = listOf(
        "/storage/emulated/0/Android/data/$TG_PKG/cache",
        "/data/media/0/Android/data/$TG_PKG/cache",
        "/data/data/$TG_PKG/cache",
        "/data/user/0/$TG_PKG/cache",
        "/data/user_de/0/$TG_PKG/cache",
    )

    /** Dove Telegram mette le chiavi .enc.key (viste interne della cache). */
    val KEY_DIRS = listOf(
        "/data/data/$TG_PKG/cache",
        "/data/user/0/$TG_PKG/cache",
        "/data/user_de/0/$TG_PKG/cache",
    )

    const val OUT_RELATIVE_PATH = "Pictures/Telegram Decrypted"
}

data class EncFile(
    val name: String,
    val encPath: String,
    val keyPath: String?,
    val size: Long,
)

class DecryptReport(val total: Int, val done: Int, val failed: Int, val skippedNoKey: Int)

object TgDecryptor {

    private const val PREFS = "tgdecrypt"
    private const val KEY_DONE = "done"

    fun doneSet(context: Context): MutableSet<String> =
        HashSet(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_DONE, emptySet()) ?: emptySet())

    private fun markDone(context: Context, f: EncFile) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val set = HashSet(prefs.getStringSet(KEY_DONE, emptySet()) ?: emptySet())
        set.add("${f.name}:${f.size}")
        prefs.edit().putStringSet(KEY_DONE, set).apply()
    }

    /** Scansiona le directory di Telegram eacciaia le coppie .enc / .enc.key. */
    suspend fun scan(context: Context): List<EncFile> = withContext(Dispatchers.IO) {
        val encs = LinkedHashMap<String, Pair<String, Long>>()
        for (dir in TgPaths.ENC_DIRS) {
            for ((name, size) in RootShell.listEncWithSize(dir)) {
                if (name.endsWith(".temp.enc") || name.endsWith("_64.iv.enc")) continue
                if (!encs.containsKey(name)) encs[name] = dir to size
            }
        }
        val keyDirBy = HashMap<String, Pair<String, String>>()  // base -> (dir, keyName)
        // le chiavi stanno nella cache interna; in direct mode (senza su)
        // si prova anche la directory stessa dove sta l'enc.
        // Naming accettato: <nome>.enc.key (corrente) e <nome>.key (varianti)
        val searchDirs = TgPaths.KEY_DIRS.toMutableList()
        searchDirs += encs.values.map { it.first }.distinct()
        for (dir in searchDirs) {
            for (kn in RootShell.listNames(dir, ".key")) {
                keyDirBy[kn.removeSuffix(".key")] = dir to kn
            }
        }
        android.util.Log.d(
            "TGDEC",
            "encs=${encs.keys} keys=${keyDirBy.keys} suOk=${RootShell.debugSuOk()} " +
                "encdirs=" + TgPaths.ENC_DIRS.joinToString(" | ") { d -> "$d->" + RootShell.debugEnc(d) } +
                " keydirs=" + TgPaths.KEY_DIRS.joinToString(" | ") { d -> "$d->" + RootShell.debugNames(d, ".key") },
        )
        encs.map { (name, info) ->
            val (dir, size) = info
            val base = name.removeSuffix(".enc")
            val hit = keyDirBy[name] ?: keyDirBy[base]
            // fallback senza listing: i path candidati della chiave si possono
            // provare con stat (serve solo la traverse della directory)
            val candidates = listOf(
                "$dir/$name.key",
                "$dir/$base.key",
                TgPaths.KEY_DIRS.first() + "/$name.key",
                TgPaths.KEY_DIRS.first() + "/$base.key",
            )
            val keyPath = hit?.let { (d, kn) -> "$d/$kn" }
                ?: candidates.firstOrNull { java.io.File(it).isFile }
            android.util.Log.d(
                "TGDEC",
                "fallback name=$name hits=" + candidates.zip(candidates.map { java.io.File(it).isFile }).toString(),
            )
            EncFile(name, "$dir/$name", keyPath, size)
        }
    }

    /** Quanti file .key sono visibili nelle directory note (diagnostica UI). */
    fun countKeys(): Int =
        (TgPaths.KEY_DIRS + TgPaths.ENC_DIRS).distinct().sumOf { RootShell.listNames(it, ".key").size }

    /**
     * Decripta una coppia: AES-256-CTR, key = primi 32 byte del .enc.key,
     * IV = byte 32..43 del .enc.key + 00000000 (gli ultimi 4 byte dell'IV
     * vengono sovrascritti dal contatore del blocco, come in Telegram).
     */
    suspend fun decryptOne(context: Context, f: EncFile): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val keyPath = f.keyPath ?: error("senza file chiave")
            val keyBytes = RootShell.readBytes(keyPath) ?: error("lettura chiave fallita")
            if (keyBytes.size < 48) error("file chiave inatteso (${keyBytes.size} byte)")

            val cipher = Cipher.getInstance("AES/CTR/NoPadding")
            val iv = ByteArray(16)
            System.arraycopy(keyBytes, 32, iv, 0, 12)
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(keyBytes.copyOfRange(0, 32), "AES"),
                IvParameterSpec(iv),
            )

            val outName = f.name.removeSuffix(".enc")
            val uri = insertOrUpdate(context, outName, mimeFor(outName)) ?: error("insert MediaStore fallita")
            val src = RootShell.openSource(f.encPath)
            CipherInputStream(src.stream, cipher).use { cin ->
                context.contentResolver.openOutputStream(uri, "wt")?.use { os ->
                    cin.copyTo(os, 1 shl 16)
                } ?: error("apri output fallita")
            }
            val code = src.finish()
            if (code != 0) error("cat exit=$code su ${f.encPath}")
        }.map { }
    }

    suspend fun decryptBatch(
        context: Context,
        files: List<EncFile>,
        onlyNew: Boolean,
        onProgress: (index: Int, total: Int, file: EncFile, ok: Boolean) -> Unit,
    ): DecryptReport = withContext(Dispatchers.IO) {
        val done = if (onlyNew) doneSet(context) else emptySet()
        val targets = files.filter { it.keyPath != null && (!onlyNew || !done.contains("${it.name}:${it.size}")) }
        val noKey = files.count { it.keyPath == null }
        var okCount = 0
        var failCount = 0
        targets.forEachIndexed { i, f ->
            val ok = decryptOne(context, f).isSuccess
            if (ok) {
                okCount++
                markDone(context, f)
            } else failCount++
            onProgress(i + 1, targets.size, f, ok)
        }
        DecryptReport(files.size, okCount, failCount, noKey)
    }

    private fun insertOrUpdate(context: Context, outName: String, mime: String): Uri? {
        val resolver = context.contentResolver
        val coll = when {
            mime.startsWith("image/") -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            mime.startsWith("video/") -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            mime.startsWith("audio/") -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            else -> MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        }
        resolver.query(
            coll,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
            arrayOf(outName, "%Telegram Decrypted%"),
            null,
        )?.use { c ->
            if (c.moveToFirst()) return Uri.withAppendedPath(coll, c.getLong(0).toString())
        }
        val cv = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, outName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, TgPaths.OUT_RELATIVE_PATH)
        }
        return resolver.insert(coll, cv)
    }

    private fun mimeFor(name: String): String =
        when (name.substringAfterLast('.', "").lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "opus", "ogg" -> "audio/ogg"
            "mp3", "m4a" -> "audio/mpeg"
            else -> "application/octet-stream"
        }
}
