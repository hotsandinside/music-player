package com.vanya.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.Player
import kotlinx.coroutines.delay

/** Снимок состояния плеера для экрана. */
class PlayerUi {
    var isPlaying by mutableStateOf(false)
    var mediaId by mutableStateOf<String?>(null)
    var title by mutableStateOf("")
    var artist by mutableStateOf("")
    var durationMs by mutableLongStateOf(0L)
    var positionMs by mutableLongStateOf(0L)
    var index by mutableIntStateOf(0)
    var count by mutableIntStateOf(0)
    var shuffle by mutableStateOf(false)
    var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_OFF)
    var speed by mutableFloatStateOf(1f)

    val fraction: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

@Composable
fun rememberPlayerUi(player: Player): PlayerUi {
    val ui = remember { PlayerUi() }
    DisposableEffect(player) {
        fun sync() {
            ui.isPlaying = player.isPlaying
            ui.mediaId = player.currentMediaItem?.mediaId
            val md = player.mediaMetadata
            ui.title = md.title?.toString() ?: ""
            ui.artist = md.artist?.toString() ?: ""
            val d = player.duration
            ui.durationMs = if (d == C.TIME_UNSET || d < 0) 0L else d
            ui.positionMs = player.currentPosition
            ui.index = player.currentMediaItemIndex
            ui.count = player.mediaItemCount
            ui.shuffle = player.shuffleModeEnabled
            ui.repeatMode = player.repeatMode
            ui.speed = player.playbackParameters.speed
        }

        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                sync()
            }
        }
        player.addListener(listener)
        sync()
        onDispose { player.removeListener(listener) }
    }
    LaunchedEffect(player) {
        while (true) {
            ui.positionMs = player.currentPosition
            if (ui.durationMs == 0L) {
                val d = player.duration
                if (d > 0) ui.durationMs = d
            }
            delay(500)
        }
    }
    return ui
}
