package com.vanya.player.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Environment
import com.vanya.player.model.Category
import java.io.File
import java.nio.charset.Charset

/** Ищет аудиофайлы по всей памяти телефона и SD-карте. */
object Scanner {
    val AUDIO_EXT = setOf("mp3", "m4a", "m4b", "aac", "flac", "ogg", "oga", "opus", "wav")

    private val SKIP_DIRS = setOf(
        "notifications", "ringtones", "alarms", "call_rec", "voice notes",
        "whatsapp voice notes", "lost.dir", "sound_recorder",
    )
    private val BOOK_WORDS = listOf(
        "аудиокниг", "аудіокниг", "audiobook", "audio book", "audio-book",
        "/книги/", "/книга/", "/books/", "/book/",
    )
    private const val BOOK_MIN_MS = 20 * 60_000L
    private const val MIN_SIZE = 40_000L

    class Meta(val title: String, val artist: String, val album: String, val durationMs: Long)

    @Suppress("DEPRECATION")
    fun storageRoots(context: Context): List<File> {
        val roots = LinkedHashSet<File>()
        roots += Environment.getExternalStorageDirectory()
        context.getExternalFilesDirs(null).filterNotNull().forEach { f ->
            val p = f.absolutePath
            val idx = p.indexOf("/Android/data/")
            if (idx > 0) roots += File(p.substring(0, idx))
        }
        return roots.filter { it.exists() && it.canRead() }
    }

    fun listAudioFiles(context: Context): List<File> {
        val out = ArrayList<File>()
        for (root in storageRoots(context)) walk(root, root, out, 0)
        return out.distinctBy { it.absolutePath }
    }

    private fun walk(root: File, dir: File, out: MutableList<File>, depth: Int) {
        if (depth > 14) return
        val children = dir.listFiles() ?: return
        for (f in children) {
            val name = f.name
            if (f.isDirectory) {
                if (name.startsWith(".")) continue
                val lower = name.lowercase()
                if (dir == root && lower == "android") {
                    // В Android/data чужие приложения не пускают, Android/media — можно.
                    val media = File(f, "media")
                    if (media.isDirectory) walk(root, media, out, depth + 2)
                    continue
                }
                if (lower in SKIP_DIRS) continue
                walk(root, f, out, depth + 1)
            } else {
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext in AUDIO_EXT && f.length() > MIN_SIZE) out += f
            }
        }
    }

    fun readMeta(file: File): Meta {
        var title = ""
        var artist = ""
        var album = ""
        var duration = 0L
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(file.absolutePath)
            title = fixText(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE))
            artist = fixText(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST))
            if (artist.isBlank()) {
                artist = fixText(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST))
            }
            album = fixText(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM))
            duration = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
        } finally {
            try {
                r.release()
            } catch (_: Exception) {
            }
        }
        if (title.isBlank()) {
            title = file.nameWithoutExtension.replace('_', ' ').trim()
        }
        return Meta(title, artist, album, duration)
    }

    fun autoCategory(path: String, durationMs: Long): Category {
        val lower = path.lowercase()
        if (lower.endsWith(".m4b")) return Category.BOOK
        if (BOOK_WORDS.any { lower.contains(it) }) return Category.BOOK
        if (durationMs >= BOOK_MIN_MS) return Category.BOOK
        return Category.MUSIC
    }

    private val cp1251: Charset? = try {
        Charset.forName("windows-1251")
    } catch (_: Exception) {
        null
    }

    /** Чинит «кракозябры» в тегах старых русских/украинских MP3. */
    private fun fixText(raw: String?): String {
        val s = raw?.replace('\u0000', ' ')?.trim() ?: return ""
        val cs = cp1251 ?: return s
        if (s.isEmpty()) return s
        val hasCyrillic = s.any { it in 'Ѐ'..'ӿ' }
        val highLatin = s.count { it in 'À'..'ÿ' }
        if (!hasCyrillic && highLatin >= 2 && s.all { it.code < 256 }) {
            val fixed = String(s.toByteArray(Charsets.ISO_8859_1), cs)
            if (fixed.any { it in 'Ѐ'..'ӿ' }) return fixed
        }
        return s
    }
}
