package com.vanya.player.playback

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.vanya.player.data.Library
import com.vanya.player.model.Book
import com.vanya.player.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

/** Единый плеер приложения: им управляет и экран, и шторка уведомлений. */
@OptIn(UnstableApi::class)
object PlayerHolder {
    lateinit var player: ExoPlayer
        private set
    private lateinit var app: Context
    private val handler = Handler(Looper.getMainLooper())
    private var musicRepeat = Player.REPEAT_MODE_OFF

    val currentBookId = MutableStateFlow<String?>(null)
    val sleepEndAt = MutableStateFlow<Long?>(null)
    val sleepEndOfChapter = MutableStateFlow(false)

    private val saveLoop = object : Runnable {
        override fun run() {
            saveBookProgress()
            if (player.isPlaying) handler.postDelayed(this, 5_000)
        }
    }

    private val sleepRunnable = Runnable {
        player.pause()
        sleepEndAt.value = null
    }

    fun init(context: Context) {
        app = context.applicationContext
        player = ExoPlayer.Builder(app)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setSeekBackIncrementMs(30_000)
            .setSeekForwardIncrementMs(30_000)
            .build()

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                saveBookProgress()
                handler.removeCallbacks(saveLoop)
                if (isPlaying) handler.postDelayed(saveLoop, 5_000)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                mediaItem?.mediaId?.let { Library.markPlayed(it) }
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && sleepEndOfChapter.value) {
                    player.pause()
                    sleepEndOfChapter.value = false
                }
                saveBookProgress()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    currentBookId.value?.let { Library.markFinished(it, true) }
                }
            }
        })
    }

    fun saveBookProgress() {
        val id = currentBookId.value ?: return
        if (player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) return
        Library.saveProgress(id, player.currentMediaItemIndex, player.currentPosition)
    }

    fun playTracks(list: List<Track>, start: Int, shuffle: Boolean = false) {
        if (list.isEmpty()) return
        saveBookProgress()
        if (currentBookId.value != null) player.repeatMode = musicRepeat
        currentBookId.value = null
        player.setPlaybackSpeed(1f)
        player.shuffleModeEnabled = shuffle
        val startIndex = if (shuffle) list.indices.random() else start.coerceIn(0, list.lastIndex)
        player.setMediaItems(list.map { it.toMediaItem(null) }, startIndex, 0L)
        player.prepare()
        player.play()
        ensureService()
    }

    fun playBook(book: Book, fromIndex: Int? = null) {
        if (fromIndex == null && currentBookId.value == book.id && player.mediaItemCount > 0) {
            if (!player.isPlaying) togglePlay()
            return
        }
        saveBookProgress()
        if (currentBookId.value == null) musicRepeat = player.repeatMode
        val p = Library.progressOf(book.id)
        val resume = fromIndex == null && p != null && !p.finished
        val index = (fromIndex ?: if (resume) p!!.trackIndex else 0).coerceIn(0, book.tracks.lastIndex)
        // Отматываем 3 секунды назад, чтобы вспомнить, на чём остановился.
        val position = if (resume) (p!!.positionMs - 3_000).coerceAtLeast(0) else 0L
        if (p?.finished == true) Library.markFinished(book.id, false)
        currentBookId.value = book.id
        player.shuffleModeEnabled = false
        player.repeatMode = Player.REPEAT_MODE_OFF
        player.setMediaItems(book.tracks.map { it.toMediaItem(book) }, index, position)
        player.setPlaybackSpeed(Library.bookSpeed)
        player.prepare()
        player.play()
        ensureService()
    }

    fun togglePlay() {
        val state = player.playbackState
        if (player.playWhenReady && state != Player.STATE_ENDED && state != Player.STATE_IDLE) {
            player.pause()
            return
        }
        if (player.mediaItemCount == 0) return
        if (state == Player.STATE_ENDED) {
            currentBookId.value?.let { Library.markFinished(it, false) }
            player.seekToDefaultPosition(0)
        }
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        player.play()
        ensureService()
    }

    fun playNext(track: Track) {
        if (player.mediaItemCount == 0 || currentBookId.value != null) {
            playTracks(listOf(track), 0)
            return
        }
        player.addMediaItem(player.currentMediaItemIndex + 1, track.toMediaItem(null))
    }

    fun addToQueue(track: Track) {
        if (player.mediaItemCount == 0 || currentBookId.value != null) {
            playTracks(listOf(track), 0)
            return
        }
        player.addMediaItem(track.toMediaItem(null))
    }

    /** Убирает удалённые файлы из очереди воспроизведения. */
    fun removeFromQueue(paths: Collection<String>, bookId: String? = null) {
        if (bookId != null && currentBookId.value == bookId) {
            player.stop()
            player.clearMediaItems()
            currentBookId.value = null
            return
        }
        for (i in player.mediaItemCount - 1 downTo 0) {
            if (player.getMediaItemAt(i).mediaId in paths) player.removeMediaItem(i)
        }
    }

    /** После переименования файла обновляем название в очереди, не прерывая музыку. */
    fun updatePath(oldPath: String, newPath: String, title: String) {
        for (i in 0 until player.mediaItemCount) {
            val item = player.getMediaItemAt(i)
            if (item.mediaId != oldPath || i == player.currentMediaItemIndex) continue
            val updated = item.buildUpon()
                .setMediaId(newPath)
                .setUri(Uri.fromFile(File(newPath)))
                .setMediaMetadata(item.mediaMetadata.buildUpon().setTitle(title).build())
                .build()
            player.replaceMediaItem(i, updated)
        }
    }

    fun setSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
        if (currentBookId.value != null) Library.bookSpeed = speed
    }

    fun cycleRepeat() {
        player.repeatMode = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        musicRepeat = player.repeatMode
    }

    fun setSleepTimer(minutes: Int) {
        cancelSleep()
        val ms = minutes * 60_000L
        sleepEndAt.value = System.currentTimeMillis() + ms
        handler.postDelayed(sleepRunnable, ms)
    }

    fun setSleepEndOfChapter() {
        cancelSleep()
        sleepEndOfChapter.value = true
    }

    fun cancelSleep() {
        handler.removeCallbacks(sleepRunnable)
        sleepEndAt.value = null
        sleepEndOfChapter.value = false
    }

    private fun ensureService() {
        try {
            app.startService(Intent(app, PlaybackService::class.java))
        } catch (_: Exception) {
        }
    }

    private fun Track.toMediaItem(book: Book?): MediaItem = MediaItem.Builder()
        .setMediaId(path)
        .setUri(Uri.fromFile(File(path)))
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(book?.title ?: artist.ifBlank { null })
                .setAlbumTitle(book?.title ?: album.ifBlank { null })
                .build(),
        )
        .build()
}
