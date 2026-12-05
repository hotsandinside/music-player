package com.vanya.player.model

enum class Category { MUSIC, BOOK }

data class Track(
    val path: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val modified: Long,
    val size: Long,
    val firstSeen: Long,
    val autoCategory: Category,
) {
    val folderPath: String get() = path.substringBeforeLast('/')
    val folderName: String get() = folderPath.substringAfterLast('/')
    val fileName: String get() = path.substringAfterLast('/')

    fun matches(q: String): Boolean =
        title.contains(q, ignoreCase = true) ||
            artist.contains(q, ignoreCase = true) ||
            album.contains(q, ignoreCase = true) ||
            fileName.contains(q, ignoreCase = true)

    fun isNew(played: Set<String>, now: Long): Boolean =
        path !in played && now - firstSeen < 3L * 24 * 3600 * 1000
}

data class Book(
    val id: String,
    val title: String,
    val author: String,
    val tracks: List<Track>,
) {
    val totalMs: Long = tracks.sumOf { it.durationMs }
    val firstSeen: Long = tracks.maxOf { it.firstSeen }
    val coverPath: String get() = tracks.first().path

    fun listenedMs(p: BookProgress?): Long {
        if (p == null) return 0L
        if (p.finished) return totalMs
        val idx = p.trackIndex.coerceIn(0, tracks.lastIndex)
        return tracks.take(idx).sumOf { it.durationMs } + p.positionMs
    }
}

data class Playlist(
    val id: String,
    val name: String,
    val paths: List<String>,
    /** Сколько раз плейлист включали — для сортировки по популярности. */
    val plays: Int = 0,
    val lastPlayed: Long = 0L,
)

data class BookProgress(
    val trackIndex: Int,
    val positionMs: Long,
    val updated: Long,
    val finished: Boolean,
)

data class LibraryState(
    val music: List<Track>,
    val books: List<Book>,
    val hidden: List<Track>,
    val loaded: Boolean,
) {
    val byPath: Map<String, Track> by lazy {
        (music + books.flatMap { it.tracks }).associateBy { it.path }
    }

    companion object {
        val EMPTY = LibraryState(emptyList(), emptyList(), emptyList(), false)
    }
}
