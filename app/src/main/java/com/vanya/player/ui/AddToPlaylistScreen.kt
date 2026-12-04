package com.vanya.player.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.vanya.player.data.Library
import com.vanya.player.model.LibraryState
import com.vanya.player.util.plural

/** Экран «Добавить треки в плейлист»: весь список музыки с галочками. */
@Composable
fun AddToPlaylistScreen(playlistId: String, lib: LibraryState, nav: Nav) {
    val playlists by Library.playlists.collectAsState()
    val pl = playlists.find { it.id == playlistId }
    if (pl == null) {
        LaunchedEffect(Unit) { nav.back() }
        return
    }
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    var sort by remember {
        mutableStateOf(SortMode.entries.firstOrNull { it.name == Library.getString("music_sort", "NEW") } ?: SortMode.NEW)
    }
    val picked = remember { mutableStateListOf<String>() }

    // Треки, которых ещё нет в плейлисте.
    val available = remember(lib.music, pl.paths, sort) {
        val inPlaylist = pl.paths.toSet()
        sortTracks(lib.music.filter { it.path !in inPlaylist }, sort)
    }
    val shown = remember(available, query) {
        if (query.isBlank()) available else available.filter { it.matches(query.trim()) }
    }
    val allShownPicked = shown.isNotEmpty() && shown.all { it.path in picked }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = if (picked.isEmpty()) 16.dp else 104.dp),
        ) {
            item {
                BackBar(nav.back, actions = {
                    if (shown.isNotEmpty()) {
                        IconButton(onClick = {
                            if (allShownPicked) {
                                picked.removeAll(shown.map { it.path })
                            } else {
                                shown.forEach { if (it.path !in picked) picked.add(it.path) }
                            }
                        }) {
                            Icon(
                                Icons.Rounded.DoneAll,
                                contentDescription = if (allShownPicked) "Снять все" else "Выбрать все",
                                tint = if (allShownPicked) cs.primary else cs.onSurfaceVariant,
                            )
                        }
                    }
                })
            }
            item {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 4.dp)) {
                    Text("Добавить в плейлист", style = screenTitleStyle(), maxLines = 2)
                    Text(
                        pl.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            item { SearchField(query, { query = it }, "Поиск музыки") }

            if (shown.isEmpty()) {
                item {
                    when {
                        query.isNotBlank() -> EmptyState(
                            Icons.Rounded.SearchOff,
                            "Ничего не нашлось",
                            "Ищу по названию, исполнителю и имени файла.",
                        )
                        available.isEmpty() && lib.music.isNotEmpty() -> EmptyState(
                            Icons.Rounded.LibraryMusic,
                            "Все треки уже здесь",
                            "В плейлисте «${pl.name}» уже есть вся музыка из библиотеки.",
                        )
                        else -> EmptyState(
                            Icons.Rounded.LibraryMusic,
                            "Музыки пока нет",
                            "Сохрани треки на телефон — они появятся здесь сами.",
                        )
                    }
                }
            } else {
                items(shown.size, key = { shown[it].path }) { i ->
                    val t = shown[i]
                    val isPicked = t.path in picked
                    TrackRow(
                        track = t,
                        current = false,
                        playing = false,
                        isNew = false,
                        onClick = { if (isPicked) picked.remove(t.path) else picked.add(t.path) },
                        onLongClick = { if (isPicked) picked.remove(t.path) else picked.add(t.path) },
                        selected = isPicked,
                    )
                }
            }
        }

        if (picked.isNotEmpty()) {
            Surface(
                color = cs.surfaceContainerHigh,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
            ) {
                Column(Modifier.navigationBarsPadding().padding(16.dp)) {
                    Button(
                        onClick = {
                            val n = picked.size
                            Library.addManyToPlaylist(playlistId, picked.toList())
                            Toast.makeText(
                                context,
                                "Добавлено: ${plural(n, "трек", "трека", "треков")}",
                                Toast.LENGTH_SHORT,
                            ).show()
                            nav.back()
                        },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = LocalLook.current.buttonShape,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Добавить ${plural(picked.size, "трек", "трека", "треков")}", maxLines = 1)
                    }
                }
            }
        }
    }
}
