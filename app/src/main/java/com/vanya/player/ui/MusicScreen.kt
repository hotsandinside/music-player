package com.vanya.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vanya.player.data.Library
import com.vanya.player.model.Category
import com.vanya.player.model.LibraryState
import com.vanya.player.model.Playlist
import com.vanya.player.model.Track
import com.vanya.player.playback.PlayerHolder
import com.vanya.player.util.formatLong
import com.vanya.player.util.plural

enum class MusicView(val label: String) {
    ALL("Все треки"),
    FOLDERS("Папки"),
    ARTISTS("Исполнители"),
    ALBUMS("Альбомы"),
    PLAYLISTS("Плейлисты"),
}

enum class PlaylistSort(val label: String) {
    POPULAR("Сначала популярные"),
    NAME("По алфавиту"),
    SIZE("Сначала большие"),
    RECENT("Сначала новые"),
}

enum class SortMode(val label: String) {
    NEW("Сначала новые"),
    TITLE("По названию"),
    ARTIST("По исполнителю"),
    DURATION("Сначала длинные"),
}

private class Group(val key: String, val title: String, val subtitle: String, val tracks: List<Track>)

fun sortTracks(list: List<Track>, sort: SortMode): List<Track> = when (sort) {
    SortMode.NEW -> list.sortedByDescending { it.firstSeen }
    SortMode.TITLE -> list.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    SortMode.ARTIST -> list.sortedWith(
        compareBy<Track, String>(String.CASE_INSENSITIVE_ORDER) { it.artist.ifBlank { "￿" } }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title },
    )
    SortMode.DURATION -> list.sortedByDescending { it.durationMs }
}

private fun count(n: Int) = plural(n, "трек", "трека", "треков")

fun sortPlaylists(list: List<Playlist>, lib: LibraryState, sort: PlaylistSort): List<Playlist> {
    fun size(p: Playlist) = p.paths.count { it in lib.byPath }
    return when (sort) {
        // Сначала те, что включают чаще; при равенстве — те, что слушали недавно.
        PlaylistSort.POPULAR -> list.sortedWith(
            compareByDescending<Playlist> { it.plays }
                .thenByDescending { it.lastPlayed }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name },
        )
        PlaylistSort.NAME -> list.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        PlaylistSort.SIZE -> list.sortedWith(
            compareByDescending<Playlist> { size(it) }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name },
        )
        PlaylistSort.RECENT -> list.asReversed()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicScreen(lib: LibraryState, ui: PlayerUi, nav: Nav) {
    var view by remember {
        mutableStateOf(MusicView.entries.firstOrNull { it.name == Library.getString("music_view", "ALL") } ?: MusicView.ALL)
    }
    var sort by remember {
        mutableStateOf(SortMode.entries.firstOrNull { it.name == Library.getString("music_sort", "NEW") } ?: SortMode.NEW)
    }
    var query by rememberSaveable { mutableStateOf("") }
    var sortMenu by remember { mutableStateOf(false) }
    var plSort by remember {
        mutableStateOf(
            PlaylistSort.entries.firstOrNull { it.name == Library.getString("playlist_sort", "RECENT") }
                ?: PlaylistSort.RECENT,
        )
    }
    var newPlaylist by remember { mutableStateOf(false) }
    val scanning by Library.scanning.collectAsState()
    val played by Library.played.collectAsState()
    val playlists by Library.playlists.collectAsState()
    val now = remember(lib) { System.currentTimeMillis() }

    val sorted = remember(lib.music, sort) { sortTracks(lib.music, sort) }
    val filtered = remember(sorted, query) {
        if (query.isBlank()) sorted else sorted.filter { it.matches(query.trim()) }
    }
    val folders = remember(lib.music) {
        lib.music.groupBy { it.folderPath }
            .map { (path, ts) ->
                Group(path, folderTitle(path), "${count(ts.size)} · ${folderHint(path)}", ts.sortedByDescending { it.firstSeen })
            }
            .sortedByDescending { g -> g.tracks.maxOf { it.firstSeen } }
    }
    val artists = remember(lib.music) {
        lib.music.groupBy { artistKey(it) }
            .map { (name, ts) -> Group(name, name, count(ts.size), ts) }
            .sortedWith(compareBy<Group> { it.key == UNKNOWN_ARTIST }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    }
    val albums = remember(lib.music) {
        lib.music.groupBy { albumKey(it) }
            .map { (name, ts) ->
                val artist = ts.firstOrNull { it.artist.isNotBlank() }?.artist
                Group(name, name, listOfNotNull(artist, count(ts.size)).joinToString(" · "), ts)
            }
            .sortedWith(compareBy<Group> { it.key == NO_ALBUM }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    }

    val showTracks = query.isNotBlank() || view == MusicView.ALL
    val sel = nav.selection
    SideEffect { sel.visible = if (showTracks) filtered.map { it.path } else emptyList() }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            ScreenHeader("Музыка", count(lib.music.size), scanning) {
                if (showTracks && filtered.isNotEmpty() && !sel.active) {
                    IconButton(onClick = { sel.start() }) {
                        Icon(Icons.Rounded.CheckBox, contentDescription = "Выбрать несколько")
                    }
                }
                val showPlaylistSort = !showTracks && view == MusicView.PLAYLISTS && playlists.size > 1
                if (showTracks || showPlaylistSort) {
                    Box {
                        IconButton(onClick = { sortMenu = true }) {
                            Icon(Icons.Rounded.SwapVert, contentDescription = "Сортировка")
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            if (showTracks) {
                                SortMode.entries.forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text(m.label) },
                                        onClick = {
                                            sort = m
                                            Library.putString("music_sort", m.name)
                                            sortMenu = false
                                        },
                                        leadingIcon = {
                                            if (m == sort) Icon(Icons.Rounded.Check, contentDescription = null)
                                        },
                                    )
                                }
                            } else {
                                PlaylistSort.entries.forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text(m.label) },
                                        onClick = {
                                            plSort = m
                                            Library.putString("playlist_sort", m.name)
                                            sortMenu = false
                                        },
                                        leadingIcon = {
                                            if (m == plSort) Icon(Icons.Rounded.Check, contentDescription = null)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        item { SearchField(query, { query = it }, "Поиск музыки") }
        if (query.isBlank()) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(MusicView.entries) { v ->
                        FilterChip(
                            selected = view == v,
                            onClick = {
                                view = v
                                Library.putString("music_view", v.name)
                            },
                            label = { Text(v.label) },
                            shape = LocalLook.current.chipShape,
                        )
                    }
                }
            }
        }

        if (showTracks) {
            if (filtered.isEmpty()) {
                item {
                    when {
                        query.isNotBlank() -> EmptyState(Icons.Rounded.SearchOff, "Ничего не нашлось", "Попробуй другое слово — ищу по названию, исполнителю и имени файла.")
                        scanning || !lib.loaded -> EmptyState(Icons.Rounded.MusicNote, "Ищу музыку…", "Первый поиск по телефону и SD-карте может занять минуту.")
                        else -> EmptyState(Icons.Rounded.MusicNote, "Музыки пока нет", "Сохрани треки в память телефона или на SD-карту — они появятся здесь сами.")
                    }
                }
            } else {
                item {
                    PlayShuffleRow(
                        onPlay = { PlayerHolder.playTracks(filtered, 0) },
                        onShuffle = { PlayerHolder.playTracks(filtered, 0, shuffle = true) },
                    )
                }
                items(filtered.size, key = { filtered[it].path }) { i ->
                    val t = filtered[i]
                    val row: @Composable () -> Unit = {
                        TrackRow(
                            track = t,
                            current = ui.mediaId == t.path,
                            playing = ui.isPlaying,
                            isNew = t.isNew(played, now),
                            onClick = { if (sel.active) sel.toggle(t.path) else PlayerHolder.playTracks(filtered, i) },
                            onLongClick = { if (sel.active) sel.toggle(t.path) else nav.trackMenu(t, null) },
                            selected = if (sel.active) sel.isSelected(t.path) else null,
                        )
                    }
                    if (sel.active) {
                        row()
                    } else {
                        SwipeToMove("В аудиокниги", Icons.Rounded.Headphones, onMove = {
                            Library.setCategory(listOf(t.path), Category.BOOK)
                        }, content = row)
                    }
                }
            }
        } else {
            when (view) {
                MusicView.FOLDERS -> items(folders, key = { "f:" + it.key }) { g ->
                    GroupRow(g.title, g.subtitle, g.tracks.firstOrNull()?.path, Icons.Rounded.Folder, onClick = { nav.open(Sub.Folder(g.key)) })
                }
                MusicView.ARTISTS -> items(artists, key = { "a:" + it.key }) { g ->
                    GroupRow(g.title, g.subtitle, g.tracks.firstOrNull()?.path, Icons.Rounded.Person, onClick = { nav.open(Sub.Artist(g.key)) }, circle = true)
                }
                MusicView.ALBUMS -> items(albums, key = { "al:" + it.key }) { g ->
                    GroupRow(g.title, g.subtitle, g.tracks.firstOrNull()?.path, Icons.Rounded.Album, onClick = { nav.open(Sub.Album(g.key)) })
                }
                MusicView.PLAYLISTS -> {
                    item {
                        GroupRow("Новый плейлист", "Собери свою подборку", null, Icons.Rounded.Add, onClick = { newPlaylist = true })
                    }
                    val ordered = sortPlaylists(playlists, lib, plSort)
                    items(ordered, key = { "p:" + it.id }) { p ->
                        val ts = p.paths.mapNotNull { lib.byPath[it] }
                        val base = "${count(ts.size)} · ${formatLong(ts.sumOf { it.durationMs })}"
                        GroupRow(
                            p.name,
                            if (plSort == PlaylistSort.POPULAR && p.plays > 0) {
                                "$base · ${plural(p.plays, "прослушивание", "прослушивания", "прослушиваний")}"
                            } else {
                                base
                            },
                            ts.firstOrNull()?.path,
                            Icons.Rounded.LibraryMusic,
                            onClick = { nav.open(Sub.PlaylistSub(p.id)) },
                        )
                    }
                    if (playlists.isEmpty()) {
                        item {
                            Text(
                                "Добавлять треки в плейлист — долгим нажатием на треке.",
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                MusicView.ALL -> Unit
            }
        }
    }

    if (newPlaylist) {
        NameDialog("Новый плейлист", "Создать", onDismiss = { newPlaylist = false }, onConfirm = { Library.createPlaylist(it) })
    }
}
