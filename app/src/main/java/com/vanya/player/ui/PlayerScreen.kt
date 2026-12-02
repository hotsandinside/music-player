package com.vanya.player.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay30
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.vanya.player.playback.PlayerHolder
import com.vanya.player.util.formatTime
import com.vanya.player.util.speedLabel

private val SPEEDS = listOf(0.8f, 1f, 1.1f, 1.25f, 1.5f, 1.75f, 2f)
private val SLEEP_MINUTES = listOf(10, 15, 30, 45, 60, 90)

@Composable
fun MiniPlayer(ui: PlayerUi, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val bookId by PlayerHolder.currentBookId.collectAsState()
    val accent = rememberAccent(ui.mediaId, cs.secondaryContainer)
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(24.dp),
        color = lerp(cs.surfaceContainerHigh, accent, 0.28f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Column {
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Artwork(
                    ui.mediaId,
                    Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)),
                    icon = if (bookId != null) Icons.Rounded.Headphones else Icons.Rounded.MusicNote,
                )
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(ui.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        ui.artist.ifBlank { UNKNOWN_ARTIST },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (bookId != null) {
                    IconButton(onClick = { PlayerHolder.player.seekBack() }) {
                        Icon(Icons.Rounded.Replay30, contentDescription = "Назад на 30 секунд")
                    }
                }
                IconButton(onClick = { PlayerHolder.togglePlay() }) {
                    Icon(
                        if (ui.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (ui.isPlaying) "Пауза" else "Играть",
                        modifier = Modifier.size(30.dp),
                    )
                }
                if (bookId == null) {
                    IconButton(onClick = { PlayerHolder.player.seekToNext() }) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Следующий")
                    }
                }
            }
            LinearProgressIndicator(
                progress = { ui.fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp)),
            )
        }
    }
}

@Composable
private fun PlayButton(playing: Boolean, onClick: () -> Unit) {
    val corner by animateDpAsState(if (playing) 28.dp else 44.dp, label = "playShape")
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(corner),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(88.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playing) "Пауза" else "Играть",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(44.dp),
            )
        }
    }
}

@Composable
private fun ControlButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tint: Color, size: Int = 32, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(56.dp)) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(size.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullPlayer(ui: PlayerUi, onClose: () -> Unit) {
    val player = PlayerHolder.player
    val cs = MaterialTheme.colorScheme
    val bookId by PlayerHolder.currentBookId.collectAsState()
    val sleepAt by PlayerHolder.sleepEndAt.collectAsState()
    val sleepChapter by PlayerHolder.sleepEndOfChapter.collectAsState()
    val isBook = bookId != null
    val accent = rememberAccent(ui.mediaId, cs.primary)
    var drag by remember { mutableStateOf<Float?>(null) }
    var dragTotal by remember { mutableFloatStateOf(0f) }
    var speedMenu by remember { mutableStateOf(false) }
    var sleepMenu by remember { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxSize()
            .background(cs.background)
            .background(
                Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0.55f), accent.copy(alpha = 0.15f), Color.Transparent),
                ),
            )
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragTotal > 220f) onClose()
                        dragTotal = 0f
                    },
                    onDragCancel = { dragTotal = 0f },
                ) { _, amount -> dragTotal += amount }
            },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Свернуть", modifier = Modifier.size(32.dp))
                }
                Text(
                    if (isBook) "Аудиокнига" else "Сейчас играет",
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.size(48.dp))
            }

            Spacer(Modifier.weight(0.6f))
            Artwork(
                ui.mediaId,
                Modifier
                    .fillMaxWidth(0.88f)
                    .aspectRatio(1f)
                    .shadow(24.dp, RoundedCornerShape(36.dp))
                    .clip(RoundedCornerShape(36.dp)),
                large = true,
                icon = if (isBook) Icons.Rounded.Headphones else Icons.Rounded.MusicNote,
            )
            Spacer(Modifier.weight(0.6f))

            Text(
                ui.title,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                ui.artist.ifBlank { UNKNOWN_ARTIST },
                style = MaterialTheme.typography.titleMedium,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            if (isBook && ui.count > 1) {
                Text(
                    "Глава ${ui.index + 1} из ${ui.count}",
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(20.dp))

            val shownPos = drag?.let { (it * ui.durationMs).toLong() } ?: ui.positionMs
            Slider(
                value = drag ?: ui.fraction,
                onValueChange = { drag = it },
                onValueChangeFinished = {
                    drag?.let { player.seekTo((it * ui.durationMs).toLong()) }
                    drag = null
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth()) {
                Text(formatTime(shownPos), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text(
                    "−" + formatTime(ui.durationMs - shownPos),
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(12.dp))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isBook) {
                    ControlButton(Icons.Rounded.Replay30, "Назад на 30 секунд", cs.onSurface) { player.seekBack() }
                    ControlButton(Icons.Rounded.SkipPrevious, "Предыдущая глава", cs.onSurface, 36) { player.seekToPreviousMediaItem() }
                } else {
                    ControlButton(Icons.Rounded.Shuffle, "Вперемешку", if (ui.shuffle) cs.primary else cs.onSurfaceVariant, 26) {
                        player.shuffleModeEnabled = !player.shuffleModeEnabled
                    }
                    ControlButton(Icons.Rounded.SkipPrevious, "Предыдущий", cs.onSurface, 40) { player.seekToPrevious() }
                }
                PlayButton(ui.isPlaying) { PlayerHolder.togglePlay() }
                if (isBook) {
                    ControlButton(Icons.Rounded.SkipNext, "Следующая глава", cs.onSurface, 36) { player.seekToNextMediaItem() }
                    ControlButton(Icons.Rounded.Forward30, "Вперёд на 30 секунд", cs.onSurface) { player.seekForward() }
                } else {
                    ControlButton(Icons.Rounded.SkipNext, "Следующий", cs.onSurface, 40) { player.seekToNext() }
                    ControlButton(
                        if (ui.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        "Повтор",
                        if (ui.repeatMode != Player.REPEAT_MODE_OFF) cs.primary else cs.onSurfaceVariant,
                        26,
                    ) { PlayerHolder.cycleRepeat() }
                }
            }

            Spacer(Modifier.weight(0.5f))

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            ) {
                if (isBook) {
                    Box {
                        AssistChip(
                            onClick = { speedMenu = true },
                            label = { Text("Скорость ${speedLabel(ui.speed)}") },
                            leadingIcon = { Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            shape = RoundedCornerShape(14.dp),
                        )
                        DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                            SPEEDS.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(speedLabel(s)) },
                                    onClick = {
                                        PlayerHolder.setSpeed(s)
                                        speedMenu = false
                                    },
                                )
                            }
                        }
                    }
                }
                Box {
                    val sa = sleepAt
                    val sleepLabel = when {
                        sleepChapter -> "До конца главы"
                        sa != null -> "Сон через ${((sa - System.currentTimeMillis()) / 60_000L + 1).coerceAtLeast(1)} мин"
                        else -> "Таймер сна"
                    }
                    AssistChip(
                        onClick = { sleepMenu = true },
                        label = { Text(sleepLabel) },
                        leadingIcon = { Icon(Icons.Rounded.Bedtime, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        shape = RoundedCornerShape(14.dp),
                    )
                    DropdownMenu(expanded = sleepMenu, onDismissRequest = { sleepMenu = false }) {
                        SLEEP_MINUTES.forEach { m ->
                            DropdownMenuItem(
                                text = { Text("$m мин") },
                                onClick = {
                                    PlayerHolder.setSleepTimer(m)
                                    sleepMenu = false
                                },
                            )
                        }
                        if (isBook) {
                            DropdownMenuItem(
                                text = { Text("До конца главы") },
                                onClick = {
                                    PlayerHolder.setSleepEndOfChapter()
                                    sleepMenu = false
                                },
                            )
                        }
                        if (sa != null || sleepChapter) {
                            DropdownMenuItem(
                                text = { Text("Выключить таймер") },
                                onClick = {
                                    PlayerHolder.cancelSleep()
                                    sleepMenu = false
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

