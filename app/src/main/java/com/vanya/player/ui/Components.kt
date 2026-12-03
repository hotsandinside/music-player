package com.vanya.player.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import com.vanya.player.model.Track
import com.vanya.player.util.formatTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

// ---------- Обложки ----------

object ArtworkCache {
    private object None

    private val small = LruCache<String, Any>(400)
    private val large = LruCache<String, Any>(10)
    private val folders = LruCache<String, Any>(200)
    private val coverNames = listOf("cover", "folder", "front", "album", "обложка")
    private val imageExt = setOf("jpg", "jpeg", "png", "webp")

    private fun cache(big: Boolean) = if (big) large else small

    fun peek(path: String?, big: Boolean): ImageBitmap? =
        path?.let { cache(big).get(it) as? ImageBitmap }

    suspend fun load(path: String?, big: Boolean): ImageBitmap? = withContext(Dispatchers.IO) {
        if (path == null) return@withContext null
        val c = cache(big)
        val cached = c.get(path)
        if (cached != null) return@withContext cached as? ImageBitmap
        val target = if (big) 1000 else 180
        val bytes = embedded(path)
        val bmp = (bytes?.let { decodeBytes(it, target) } ?: folderCover(path, target))?.asImageBitmap()
        c.put(path, bmp ?: None)
        bmp
    }

    private fun embedded(path: String): ByteArray? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(path)
            r.embeddedPicture
        } catch (_: Exception) {
            null
        } finally {
            try {
                r.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun sampleSize(w: Int, h: Int, target: Int): Int {
        var s = 1
        while (w / (s * 2) >= target && h / (s * 2) >= target) s *= 2
        return s
    }

    private fun decodeBytes(bytes: ByteArray, target: Int): Bitmap? = try {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize(o.outWidth, o.outHeight, target) }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    } catch (_: Throwable) {
        null
    }

    private fun decodeFile(file: File, target: Int): Bitmap? = try {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, o)
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize(o.outWidth, o.outHeight, target) }
        BitmapFactory.decodeFile(file.absolutePath, opts)
    } catch (_: Throwable) {
        null
    }

    private fun folderCover(path: String, target: Int): Bitmap? {
        val dir = File(path).parentFile ?: return null
        val key = dir.absolutePath
        val known = folders.get(key)
        val pick: File? = if (known != null) {
            known as? File
        } else {
            val images = dir.listFiles()?.filter { it.isFile && it.extension.lowercase() in imageExt } ?: emptyList()
            val found = images.firstOrNull { img ->
                val n = img.nameWithoutExtension.lowercase()
                coverNames.any { n.contains(it) }
            } ?: images.takeIf { it.size in 1..2 }?.first()
            folders.put(key, found ?: None)
            found
        }
        return pick?.let { decodeFile(it, target) }
    }
}

private val PLACEHOLDERS = listOf(
    Color(0xFF7C4DFF) to Color(0xFFFF6E9C),
    Color(0xFF00BFA5) to Color(0xFF2979FF),
    Color(0xFFFF9100) to Color(0xFFFF4081),
    Color(0xFF536DFE) to Color(0xFF18FFFF),
    Color(0xFFAA00FF) to Color(0xFF651FFF),
    Color(0xFFFF5252) to Color(0xFFFFB300),
    Color(0xFF00C853) to Color(0xFF00B8D4),
    Color(0xFF3D5AFE) to Color(0xFFD500F9),
)

@Composable
fun Artwork(
    path: String?,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    icon: ImageVector = Icons.Rounded.MusicNote,
) {
    val bitmap by produceState<ImageBitmap?>(ArtworkCache.peek(path, large), path, large) {
        value = ArtworkCache.peek(path, large)
        value = ArtworkCache.load(path, large)
    }
    val look = LocalLook.current
    val cs = MaterialTheme.colorScheme
    val colors = remember(path) {
        PLACEHOLDERS[((path?.hashCode() ?: 0) and 0x7fffffff) % PLACEHOLDERS.size]
    }
    // Заглушка без обложки: у «Слоновой кости» — бумага, у «Стекла» — дымка, иначе — градиент.
    val placeholder: Modifier = when {
        look.editorial -> Modifier.background(cs.surfaceContainerHighest)
        look.glass -> Modifier.background(
            Brush.linearGradient(listOf(colors.first.copy(alpha = 0.55f), colors.second.copy(alpha = 0.35f))),
        )
        else -> Modifier.background(Brush.linearGradient(listOf(colors.first, colors.second)))
    }
    val iconTint = if (look.editorial) cs.onSurfaceVariant else Color.White.copy(alpha = 0.9f)
    Box(
        modifier.then(placeholder),
        contentAlignment = Alignment.Center,
    ) {
        val b = bitmap
        if (b != null) {
            Image(
                bitmap = b,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.fillMaxSize(0.42f),
            )
        }
    }
}

/** Главный цвет обложки — для фона плеера. */
@Composable
fun rememberAccent(path: String?, fallback: Color): Color {
    val target by produceState(fallback, path) {
        val rgb = withContext(Dispatchers.Default) {
            val bmp = ArtworkCache.load(path, false) ?: return@withContext null
            try {
                val p = Palette.from(bmp.asAndroidBitmap()).maximumColorCount(16).generate()
                (p.vibrantSwatch ?: p.mutedSwatch ?: p.dominantSwatch)?.rgb
            } catch (_: Throwable) {
                null
            }
        }
        value = if (rgb != null) Color(rgb) else fallback
    }
    val animated by animateColorAsState(target, animationSpec = tween(700), label = "accent")
    return animated
}

// ---------- Строки списков ----------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: Track,
    current: Boolean,
    playing: Boolean,
    isNew: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    leading: String? = null,
    subtitle: String? = null,
    background: Color = Color.Transparent,
    selected: Boolean? = null,
) {
    val cs = MaterialTheme.colorScheme
    val look = LocalLook.current
    val selectedBg = if (look.glass) GlassWhite.copy(alpha = 0.12f) else cs.primaryContainer.copy(alpha = 0.6f)
    Column(Modifier.fillMaxWidth().background(background)) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected == true) selectedBg else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = if (look.editorial) 10.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            Text(
                leading,
                style = MaterialTheme.typography.titleSmall,
                color = if (current) cs.primary else cs.onSurfaceVariant,
                modifier = Modifier.width(40.dp),
            )
        } else if (selected == true) {
            Box(
                Modifier.size(52.dp).clip(look.artShape).background(cs.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Check, contentDescription = "Выбран", tint = cs.onPrimary, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(14.dp))
        } else {
            Artwork(track.path, Modifier.size(52.dp).clip(look.artShape))
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isNew) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(cs.primary))
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (current) cs.primary else cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                subtitle ?: listOf(
                    track.artist.ifBlank { "Неизвестный исполнитель" },
                    formatTime(track.durationMs),
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (current) {
            Icon(
                if (playing) Icons.Rounded.GraphicEq else Icons.Rounded.Pause,
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.padding(start = 8.dp).size(20.dp),
            )
        }
    }
    if (look.editorial) {
        HorizontalDivider(
            modifier = Modifier.padding(start = if (leading != null) 56.dp else 82.dp, end = 16.dp),
            thickness = 0.5.dp,
            color = cs.outlineVariant,
        )
    }
    }
}

/** Свайп влево — перенести в другой раздел. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeToMove(label: String, icon: ImageVector, onMove: () -> Unit, content: @Composable () -> Unit) {
    val currentOnMove by rememberUpdatedState(onMove)
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) currentOnMove()
            false
        },
    )
    val cs = MaterialTheme.colorScheme
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            if (state.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(cs.tertiaryContainer)
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = cs.onTertiaryContainer, style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.width(8.dp))
                        Icon(icon, contentDescription = null, tint = cs.onTertiaryContainer)
                    }
                }
            }
        },
    ) {
        content()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GroupRow(
    title: String,
    subtitle: String,
    artPath: String?,
    icon: ImageVector,
    onClick: () -> Unit,
    circle: Boolean = false,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(
            artPath,
            Modifier.size(56.dp).clip(if (circle) CircleShape else LocalLook.current.artShape),
            icon = icon,
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------- Заголовки, поиск, кнопки ----------

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String,
    busy: Boolean,
    startPad: Dp = 20.dp,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = startPad, end = 8.dp, top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val look = LocalLook.current
        Column(Modifier.weight(1f)) {
            Text(title, style = screenTitleStyle(), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (look.editorial) subtitle.uppercase() else subtitle,
                    style = if (look.editorial) {
                        MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.4.sp)
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (busy) {
                    Spacer(Modifier.width(10.dp))
                    CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "ищу новые файлы…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        actions()
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, hint: String, hPad: Dp = 16.dp) {
    val focus = LocalFocusManager.current
    val cs = MaterialTheme.colorScheme
    val look = LocalLook.current
    val container = when {
        look.glass -> GlassWhite.copy(alpha = 0.10f)
        look.editorial -> cs.surfaceContainerLow
        else -> cs.surfaceContainerHigh
    }
    val fieldShape = when {
        look.glass -> RoundedCornerShape(28.dp)
        look.editorial -> RoundedCornerShape(12.dp)
        else -> RoundedCornerShape(28.dp)
    }
    TextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = hPad, vertical = 6.dp),
        placeholder = { Text(hint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Очистить")
                }
            }
        },
        singleLine = true,
        shape = fieldShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = if (look.editorial) cs.primary else Color.Transparent,
            unfocusedIndicatorColor = if (look.editorial) cs.outlineVariant else Color.Transparent,
            focusedContainerColor = container,
            unfocusedContainerColor = container,
        ),
    )
}

@Composable
fun BackBar(onBack: () -> Unit, title: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
        }
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        actions()
    }
}

@Composable
fun PlayShuffleRow(onPlay: () -> Unit, onShuffle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val look = LocalLook.current
        Button(
            onClick = onPlay,
            modifier = Modifier.weight(1f).height(52.dp),
            shape = look.buttonShape,
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Слушать", maxLines = 1, softWrap = false)
        }
        FilledTonalButton(
            onClick = onShuffle,
            modifier = Modifier.weight(1f).height(52.dp),
            shape = look.buttonShape,
        ) {
            Icon(Icons.Rounded.Shuffle, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Вперемешку", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, text: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(88.dp)
                .clip(LocalLook.current.cardShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
fun SheetItem(icon: ImageVector, text: String, danger: Boolean = false, onClick: () -> Unit) {
    val tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Spacer(Modifier.width(20.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun NameDialog(
    title: String,
    confirm: String,
    onDismiss: () -> Unit,
    initial: String = "",
    hint: String? = null,
    dismissText: String = "Отмена",
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (hint != null) {
                    Text(
                        hint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    placeholder = { Text("Название") },
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = text.isNotBlank(),
                onClick = {
                    onConfirm(text.trim())
                    onDismiss()
                },
            ) { Text(confirm) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(dismissText) }
        },
    )
}
