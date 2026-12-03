package com.vanya.player.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.vanya.player.data.Library
import com.vanya.player.model.Category
import com.vanya.player.playback.PlayerHolder
import com.vanya.player.util.plural

/** Режим выбора нескольких треков. */
class Selection {
    var active by mutableStateOf(false)
    private val items = mutableStateMapOf<String, Unit>()

    /** Треки, которые сейчас видны на экране, — для «Выбрать все». */
    var visible: List<String> = emptyList()

    val count: Int get() = items.size
    val paths: List<String> get() = items.keys.toList()

    fun isSelected(path: String) = items.containsKey(path)

    fun toggle(path: String) {
        if (items.containsKey(path)) items.remove(path) else items[path] = Unit
    }

    fun start(path: String? = null) {
        items.clear()
        if (path != null) items[path] = Unit
        active = true
    }

    fun selectAll() {
        val all = visible
        if (all.isNotEmpty() && all.all { items.containsKey(it) }) {
            items.clear()
        } else {
            all.forEach { items[it] = Unit }
        }
    }

    fun clear() {
        items.clear()
        active = false
    }
}

private fun tracks(n: Int) = plural(n, "трек", "трека", "треков")

@Composable
private fun BarAction(icon: ImageVector, label: String, tint: Color, enabled: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick, enabled = enabled) {
            Icon(icon, contentDescription = label, tint = if (enabled) tint else tint.copy(alpha = 0.38f))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) tint else tint.copy(alpha = 0.38f),
            maxLines = 1,
        )
    }
}

@Composable
fun SelectionBar(sel: Selection) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    val n = sel.count
    val allSelected = sel.visible.isNotEmpty() && n >= sel.visible.size

    val look = LocalLook.current
    Surface(
        color = if (look.glass) Color(0xFF1E1E27) else cs.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = look.cardCorner, topEnd = look.cardCorner),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { sel.clear() }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Отменить выбор")
                }
                Text(
                    if (n == 0) "Выбери треки" else "Выбрано: ${tracks(n)}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                TextButton(onClick = { sel.selectAll() }) {
                    Text(if (allSelected) "Снять все" else "Выбрать все", maxLines = 1)
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                BarAction(Icons.Rounded.Headphones, "В книги", cs.onSurface, n > 0) {
                    Library.setCategory(sel.paths, Category.BOOK)
                    Toast.makeText(context, "Перенесено в аудиокниги: ${tracks(n)}", Toast.LENGTH_SHORT).show()
                    sel.clear()
                }
                BarAction(Icons.Rounded.VisibilityOff, "Скрыть", cs.onSurface, n > 0) {
                    Library.hide(sel.paths)
                    Toast.makeText(context, "Скрыто: ${tracks(n)}", Toast.LENGTH_SHORT).show()
                    sel.clear()
                }
                BarAction(Icons.Rounded.DeleteForever, "Удалить", cs.error, n > 0) { confirmDelete = true }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(28.dp)) },
            title = { Text("Удалить ${tracks(n)}?") },
            text = { Text("Файлы удалятся с телефона навсегда, восстановить их не получится.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    val paths = sel.paths
                    PlayerHolder.removeFromQueue(paths)
                    val done = Library.deleteFiles(paths)
                    val msg = if (done == paths.size) "Удалено: ${tracks(done)}" else "Удалено ${done} из ${paths.size}"
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    sel.clear()
                }) { Text("Удалить", color = cs.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } },
        )
    }
}
