package com.vanya.player.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.VisibilityOff
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import com.vanya.player.util.plural
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vanya.player.data.Library
import com.vanya.player.model.Book
import com.vanya.player.model.Category
import com.vanya.player.model.Track
import com.vanya.player.playback.PlayerHolder

@Composable
private fun SheetHeader(path: String, title: String, subtitle: String, icon: ImageVector) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(path, Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)), icon = icon)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    HorizontalDivider()
}

/** Переименовывает файл; если не вышло — хотя бы название внутри Ivory. */
fun renameEverywhere(path: String, name: String): Boolean {
    val newPath = Library.renameFile(path, name)
    if (newPath != null) {
        PlayerHolder.updatePath(path, newPath, name)
        return true
    }
    Library.rename(path, name)
    return false
}

@Composable
private fun DeleteDialog(title: String, text: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { androidx.compose.material3.Icon(Icons.Rounded.DeleteForever, contentDescription = null) },
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Удалить", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackSheet(track: Track, playlistId: String?, isBook: Boolean, selection: Selection?, onDismiss: () -> Unit) {
    val playlists by Library.playlists.collectAsState()
    var choosePlaylist by remember { mutableStateOf(false) }
    var newPlaylist by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val context = LocalContext.current

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            SheetHeader(track.path, track.title, track.artist.ifBlank { UNKNOWN_ARTIST }, Icons.Rounded.MusicNote)
            if (!choosePlaylist) {
                SheetItem(Icons.Rounded.SkipNext, "Играть следующим") {
                    PlayerHolder.playNext(track)
                    onDismiss()
                }
                SheetItem(Icons.Rounded.Add, "Добавить в очередь") {
                    PlayerHolder.addToQueue(track)
                    onDismiss()
                }
                if (selection != null) {
                    SheetItem(Icons.Rounded.CheckBox, "Выбрать несколько") {
                        selection.start(track.path)
                        onDismiss()
                    }
                }
                SheetItem(Icons.Rounded.Edit, "Переименовать") { renaming = true }
                SheetItem(Icons.Rounded.LibraryMusic, "Добавить в плейлист") { choosePlaylist = true }
                if (playlistId != null) {
                    SheetItem(Icons.Rounded.RemoveCircleOutline, "Убрать из этого плейлиста") {
                        Library.removeFromPlaylist(playlistId, track.path)
                        onDismiss()
                    }
                }
                if (isBook) {
                    SheetItem(Icons.Rounded.MusicNote, "Перенести в «Музыку»") {
                        Library.setCategory(listOf(track.path), Category.MUSIC)
                        onDismiss()
                    }
                } else {
                    SheetItem(Icons.Rounded.Headphones, "Перенести в «Аудиокниги»") {
                        Library.setCategory(listOf(track.path), Category.BOOK)
                        onDismiss()
                    }
                }
                SheetItem(Icons.Rounded.VisibilityOff, "Скрыть из плеера") {
                    Library.hide(listOf(track.path))
                    onDismiss()
                }
                SheetItem(Icons.Rounded.DeleteForever, "Удалить с телефона", danger = true) { confirmDelete = true }
                Text(
                    folderHint(track.path),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            } else {
                Text(
                    "В какой плейлист?",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
                SheetItem(Icons.Rounded.Add, "Новый плейлист…") { newPlaylist = true }
                playlists.forEach { p ->
                    val already = track.path in p.paths
                    SheetItem(
                        if (already) Icons.Rounded.Check else Icons.Rounded.LibraryMusic,
                        if (already) p.name + " — уже есть" else p.name,
                    ) {
                        if (!already) Library.addToPlaylist(p.id, track.path)
                        onDismiss()
                    }
                }
            }
        }
    }
    if (confirmDelete) {
        DeleteDialog(
            title = "Удалить «${track.title}»?",
            text = "Файл удалится с телефона навсегда, восстановить его не получится.",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                PlayerHolder.removeFromQueue(listOf(track.path))
                val n = Library.deleteFiles(listOf(track.path))
                Toast.makeText(context, if (n > 0) "Удалено" else "Не получилось удалить файл", Toast.LENGTH_SHORT).show()
                onDismiss()
            },
        )
    }
    if (renaming) {
        NameDialog(
            title = "Название трека",
            confirm = "Сохранить",
            initial = if (Library.isTelegramId(track.path)) "" else track.title,
            hint = "Файл переименуется на телефоне, и новое название увидят все приложения.",
            onDismiss = { renaming = false },
            onConfirm = { name ->
                val ok = renameEverywhere(track.path, name)
                Toast.makeText(
                    context,
                    if (ok) "Переименовано" else "Файл переименовать не получилось — название сохранено только в Ivory",
                    Toast.LENGTH_SHORT,
                ).show()
                onDismiss()
            },
        )
    }
    if (newPlaylist) {
        NameDialog(
            title = "Новый плейлист",
            confirm = "Создать",
            onDismiss = { newPlaylist = false },
            onConfirm = { name ->
                Library.createPlaylist(name, track.path)
                onDismiss()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookSheet(book: Book, onDismiss: () -> Unit) {
    val progress by Library.progress.collectAsState()
    val p = progress[book.id]
    var confirmDelete by remember { mutableStateOf(false) }
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            SheetHeader(book.coverPath, book.title, book.author.ifBlank { "Аудиокнига" }, Icons.Rounded.Headphones)
            SheetItem(Icons.Rounded.PlayArrow, if (p != null && !p.finished) "Продолжить" else "Слушать") {
                PlayerHolder.playBook(book)
                onDismiss()
            }
            if (p?.finished != true) {
                SheetItem(Icons.Rounded.DoneAll, "Отметить как прослушанную") {
                    Library.markFinished(book.id, true)
                    onDismiss()
                }
            }
            if (p != null) {
                SheetItem(Icons.Rounded.RestartAlt, "Сбросить прогресс") {
                    Library.resetProgress(book.id)
                    onDismiss()
                }
            }
            SheetItem(Icons.Rounded.MusicNote, "Перенести в «Музыку»") {
                Library.setCategory(book.tracks.map { it.path }, Category.MUSIC)
                onDismiss()
            }
            SheetItem(Icons.Rounded.VisibilityOff, "Скрыть из плеера") {
                Library.hide(book.tracks.map { it.path })
                onDismiss()
            }
            SheetItem(Icons.Rounded.DeleteForever, "Удалить с телефона", danger = true) { confirmDelete = true }
        }
    }
    if (confirmDelete) {
        val files = plural(book.tracks.size, "файл", "файла", "файлов")
        DeleteDialog(
            title = "Удалить «${book.title}»?",
            text = "С телефона навсегда удалится $files книги. Восстановить не получится.",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                val paths = book.tracks.map { it.path }
                PlayerHolder.removeFromQueue(paths, book.id)
                val n = Library.deleteFiles(paths)
                Library.resetProgress(book.id)
                Toast.makeText(context, if (n > 0) "Книга удалена" else "Не получилось удалить файлы", Toast.LENGTH_SHORT).show()
                onDismiss()
            },
        )
    }
}
