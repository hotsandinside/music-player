package com.vanya.player.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.File

/**
 * Принимает файлы через «Поделиться» (например, из Telegram) и сохраняет их
 * в Music/Ivory под настоящим именем, которое показывал Telegram.
 */
object Importer {
    class Result(val saved: List<String>, val savedPaths: List<String>, val skipped: Int, val failed: Int)

    @Suppress("DEPRECATION")
    fun targetDir(): File = File(Environment.getExternalStorageDirectory(), "Music/Ivory")

    fun import(context: Context, uris: List<Uri>): Result {
        val dir = targetDir()
        dir.mkdirs()
        val saved = ArrayList<String>()
        val savedPaths = ArrayList<String>()
        var skipped = 0
        var failed = 0
        for (uri in uris) {
            try {
                val (rawName, size) = query(context, uri)
                val mime = context.contentResolver.getType(uri)
                val name = buildName(rawName, mime)
                val existing = File(dir, name)
                if (existing.exists() && size > 0 && existing.length() == size) {
                    skipped++
                    continue
                }
                val target = unique(dir, name)
                val input = context.contentResolver.openInputStream(uri) ?: throw IllegalStateException("no stream")
                input.use { inp -> target.outputStream().use { out -> inp.copyTo(out) } }
                saved += target.nameWithoutExtension
                savedPaths += target.absolutePath
            } catch (_: Exception) {
                failed++
            }
        }
        return Result(saved, savedPaths, skipped, failed)
    }

    private fun query(context: Context, uri: Uri): Pair<String?, Long> {
        var name: String? = null
        var size = -1L
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val si = c.getColumnIndex(OpenableColumns.SIZE)
                    if (ni >= 0) name = c.getString(ni)
                    if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
                }
            }
        } catch (_: Exception) {
        }
        if (name.isNullOrBlank()) name = uri.lastPathSegment?.substringAfterLast('/')
        return name to size
    }

    private fun buildName(raw: String?, mime: String?): String {
        val clean = (raw ?: "").replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").trim().trim('.')
        val base = clean.ifBlank { "Трек " + System.currentTimeMillis() }
        val ext = base.substringAfterLast('.', "").lowercase()
        if (ext in Scanner.AUDIO_EXT) return base
        val guessed = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
            ?.takeIf { it in Scanner.AUDIO_EXT } ?: "mp3"
        return "$base.$guessed"
    }

    private fun unique(dir: File, name: String): File {
        var f = File(dir, name)
        if (!f.exists()) return f
        val base = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.')
        var i = 2
        while (f.exists()) {
            f = File(dir, "$base ($i).$ext")
            i++
        }
        return f
    }
}
