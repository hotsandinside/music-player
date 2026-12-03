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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.vanya.player.playback.PlayerHolder
import com.vanya.player.util.formatTime
import com.vanya.player.util.speedLabel

private val SPEEDS = listOf(0.8f, 1f, 1.1f, 1.25f, 1.5f, 1.75f, 2f)
private val SLEEP_MINUTES = listOf(10, 15, 30, 45, 60, 90)

// ---------- Мини-плеер ----------

@Composable
fun MiniPlayer(ui: PlayerUi, onOpen: () -> Unit) {
    val look = LocalLook.current
    when {
        look.glass -> GlassMiniPlayer(ui, onOpen)
        look.editorial -> IvoryMiniPlayer(ui, onOpen)
        else -> ExpressiveMiniPlayer(ui, onOpen)
    }
}

@Composable
private fun MiniTexts(ui: PlayerUi, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(modifier) {
        Text(ui.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            ui.artist.ifBlank { UNKNOWN_ARTIST },
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MiniControls(ui: PlayerUi, isBook: Boolean, playTint: Color? = null) {
    if (isBook) {
        IconButton(onClick = { PlayerHolder.player.seekBack() }) {
            Icon(Icons.Rounded.Replay30, contentDescription = "Назад на 30 секунд")
        }
    }
    if (playTint != null) {
        FilledIconButton(
            onClick = { PlayerHolder.togglePlay() },
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = playTint),
        ) {
            Icon(
                if (ui.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (ui.isPlaying) "Пауза" else "Играть",
            )
        }
    } else {
        IconButton(onClick = { PlayerHolder.togglePlay() }) {
            Icon(
                if (ui.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (ui.isPlaying) "Пауза" else "Играть",
                modifier = Modifier.size(30.dp),
            )
        }
    }
    if (!isBook) {
        IconButton(onClick = { PlayerHolder.player.seekToNext() }) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "Следующий")
        }
    }
}

@Composable
private fun ExpressiveMiniPlayer(ui: PlayerUi, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val look = LocalLook.current
    val bookId by PlayerHolder.currentBookId.collectAsState()
    val accent = rememberAccent(ui.mediaId, cs.secondaryContainer)
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(look.cardCorner),
        color = lerp(cs.surfaceContainerHigh, accent, 0.3f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Column {
            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Artwork(
                    ui.mediaId,
                    Modifier.size(50.dp).clip(look.artShape),
                    icon = if (bookId != null) Icons.Rounded.Headphones else Icons.Rounded.MusicNote,
                )
                MiniTexts(ui, Modifier.weight(1f).padding(horizontal = 12.dp))
                MiniControls(ui, bookId != null, playTint = cs.primary)
            }
            LinearProgressIndicator(
                progress = { ui.fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
            )
        }
    }
}

@Composable
private fun IvoryMiniPlayer(ui: PlayerUi, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val look = LocalLook.current
    val bookId by PlayerHolder.currentBookId.collectAsState()
    Column(
        Modifier
            .fillMaxWidth()
            .background(cs.surfaceContainerLow)
            .clickable(onClick = onOpen),
    ) {
        LinearProgressIndicator(
            progress = { ui.fraction },
            modifier = Modifier.fillMaxWidth().height(2.dp),
            trackColor = cs.outlineVariant,
        )
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Artwork(
                ui.mediaId,
                Modifier.size(44.dp).clip(look.artShape),
                icon = if (bookId != null) Icons.Rounded.Headphones else Icons.Rounded.MusicNote,
            )
            MiniTexts(ui, Modifier.weight(1f).padding(horizontal = 12.dp))
            MiniControls(ui, bookId != null)
        }
        HorizontalDivider(thickness = 0.5.dp, color = cs.outlineVariant)
    }
}

@Composable
private fun GlassMiniPlayer(ui: PlayerUi, onOpen: () -> Unit) {
    val bookId by PlayerHolder.currentBookId.collectAsState()
    val shape = RoundedCornerShape(30.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .glassSurface(shape)
            .clickable(onClick = onOpen),
    ) {
        // Обложка, размытая за стеклом.
        Artwork(
            ui.mediaId,
            Modifier
                .matchParentSize()
                .blur(40.dp)
                .alpha(0.55f),
            icon = Icons.Rounded.MusicNote,
        )
        Column {
            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Artwork(
                    ui.mediaId,
                    Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)),
                    icon = if (bookId != null) Icons.Rounded.Headphones else Icons.Rounded.MusicNote,
                )
                MiniTexts(ui, Modifier.weight(1f).padding(horizontal = 12.dp))
                MiniControls(ui, bookId != null)
            }
            LinearProgressIndicator(
                progress = { ui.fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, bottom = 10.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.2f),
            )
        }
    }
}

// ---------- Кнопки полного плеера ----------

@Composable
private fun PlayButton(playing: Boolean, onClick: () -> Unit) {
    val look = LocalLook.current
    val cs = MaterialTheme.colorScheme
    val icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow
    val label = if (playing) "Пауза" else "Играть"
    when {
        look.cookiePlay -> {
            val t = rememberMorph(playing)
            Surface(
                onClick = onClick,
                shape = morphShape(t),
                color = cs.primary,
                modifier = Modifier.size(96.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = label, tint = cs.onPrimary, modifier = Modifier.size(46.dp))
                }
            }
        }
        look.glass -> {
            Box(
                Modifier
                    .size(88.dp)
                    .shadow(28.dp, CircleShape, ambientColor = cs.primary, spotColor = cs.primary)
                    .glassSurface(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(44.dp))
            }
        }
        else -> {
            val corner by animateDpAsState(if (playing) 24.dp else 40.dp, label = "playShape")
            Surface(
                onClick = onClick,
                shape = RoundedCornerShape(corner),
                color = cs.onSurface,
                modifier = Modifier.size(80.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = label, tint = cs.surface, modifier = Modifier.size(40.dp))
                }
            }
        }
    }
}

@Composable
private fun ControlButton(icon: ImageVector, label: String, tint: Color, size: Int = 32, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(56.dp)) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(size.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerChip(text: String, icon: ImageVector, onClick: () -> Unit) {
    val look = LocalLook.current
    val cs = MaterialTheme.colorScheme
    val colors = when {
        look.glass -> AssistChipDefaults.assistChipColors(
            containerColor = Color.White.copy(alpha = 0.10f),
            labelColor = Color.White,
            leadingIconContentColor = Color.White,
        )
        look.cookiePlay -> AssistChipDefaults.assistChipColors(
            containerColor = cs.secondaryContainer,
            labelColor = cs.onSecondaryContainer,
            leadingIconContentColor = cs.onSecondaryContainer,
        )
        else -> AssistChipDefaults.assistChipColors()
    }
    AssistChip(
        onClick = onClick,
        label = { Text(text, maxLines = 1, softWrap = false) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
        shape = look.chipShape,
        colors = colors,
        border = if (look.cookiePlay) null else AssistChipDefaults.assistChipBorder(enabled = true, borderColor = cs.outline),
    )
}

// ---------- Полный плеер ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullPlayer(ui: PlayerUi, onClose: () -> Unit) {
    val player = PlayerHolder.player
    val cs = MaterialTheme.colorScheme
    val look = LocalLook.current
    val bookId by PlayerHolder.currentBookId.collectAsState()
    val sleepAt by PlayerHolder.sleepEndAt.collectAsState()
    val sleepChapter by PlayerHolder.sleepEndOfChapter.collectAsState()
    val isBook = bookId != null
    val accent = rememberAccent(ui.mediaId, cs.primary)
    var drag by remember { mutableStateOf<Float?>(null) }
    var dragTotal by remember { mutableFloatStateOf(0f) }
    var speedMenu by remember { mutableStateOf(false) }
    var sleepMenu by remember { mutableStateOf(false) }

    val backgroundModifier = when {
        look.glass -> Modifier.background(Color(0xFF0A0A10))
        look.editorial -> Modifier.background(cs.background)
        else -> Modifier
            .background(cs.background)
            .background(
                Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0.55f), accent.copy(alpha = 0.15f), Color.Transparent),
                ),
            )
    }

    Box(
        Modifier
            .fillMaxSize()
            .then(backgroundModifier)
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
        if (look.glass) {
            GlassBackdrop(ui.mediaId, accent)
        }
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
                    (if (isBook) "Аудиокнига" else "Сейчас играет").let { if (look.editorial) it.uppercase() else it },
                    style = if (look.editorial) MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.4.sp) else MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.size(48.dp))
            }

            Spacer(Modifier.weight(0.6f))
            val artModifier = Modifier
                .fillMaxWidth(if (look.editorial) 0.8f else 0.88f)
                .aspectRatio(1f)
                .then(
                    if (look.glass) {
                        Modifier
                            .shadow(30.dp, look.heroShape, ambientColor = accent, spotColor = accent)
                            .glassSurface(look.heroShape)
                            .padding(1.dp)
                            .clip(look.heroShape)
                    } else {
                        Modifier
                            .shadow(if (look.editorial) 10.dp else 24.dp, look.heroShape)
                            .clip(look.heroShape)
                    },
                )
            Artwork(
                ui.mediaId,
                artModifier,
                large = true,
                icon = if (isBook) Icons.Rounded.Headphones else Icons.Rounded.MusicNote,
            )
            Spacer(Modifier.weight(0.6f))

            Text(
                ui.title,
                style = if (look.editorial) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall,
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
            Spacer(Modifier.height(if (look.editorial) 24.dp else 16.dp))

            val shownPos = drag?.let { (it * ui.durationMs).toLong() } ?: ui.positionMs
            TrackSlider(
                fraction = drag ?: ui.fraction,
                onChange = { drag = it },
                onChangeFinished = {
                    drag?.let { player.seekTo((it * ui.durationMs).toLong()) }
                    drag = null
                },
                playing = ui.isPlaying,
                style = when {
                    look.wavy -> SliderStyle.WAVY
                    look.editorial -> SliderStyle.THIN
                    else -> SliderStyle.ROUND
                },
                activeColor = if (look.glass) Color.White else cs.primary,
                inactiveColor = if (look.glass) Color.White.copy(alpha = 0.22f) else cs.onSurface.copy(alpha = 0.16f),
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

            val controlTint = if (look.glass) Color.White else cs.onSurface
            val dimTint = if (look.glass) Color.White.copy(alpha = 0.55f) else cs.onSurfaceVariant
            val onTint = if (look.glass) Color.White else cs.primary
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isBook) {
                    ControlButton(Icons.Rounded.Replay30, "Назад на 30 секунд", controlTint) { player.seekBack() }
                    ControlButton(Icons.Rounded.SkipPrevious, "Предыдущая глава", controlTint, 36) { player.seekToPreviousMediaItem() }
                } else {
                    ControlButton(Icons.Rounded.Shuffle, "Вперемешку", if (ui.shuffle) onTint else dimTint, 26) {
                        player.shuffleModeEnabled = !player.shuffleModeEnabled
                    }
                    ControlButton(Icons.Rounded.SkipPrevious, "Предыдущий", controlTint, 40) { player.seekToPrevious() }
                }
                PlayButton(ui.isPlaying) { PlayerHolder.togglePlay() }
                if (isBook) {
                    ControlButton(Icons.Rounded.SkipNext, "Следующая глава", controlTint, 36) { player.seekToNextMediaItem() }
                    ControlButton(Icons.Rounded.Forward30, "Вперёд на 30 секунд", controlTint) { player.seekForward() }
                } else {
                    ControlButton(Icons.Rounded.SkipNext, "Следующий", controlTint, 40) { player.seekToNext() }
                    ControlButton(
                        if (ui.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        "Повтор",
                        if (ui.repeatMode != Player.REPEAT_MODE_OFF) onTint else dimTint,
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
                        PlayerChip("Скорость ${speedLabel(ui.speed)}", Icons.Rounded.Speed) { speedMenu = true }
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
                    PlayerChip(sleepLabel, Icons.Rounded.Bedtime) { sleepMenu = true }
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
