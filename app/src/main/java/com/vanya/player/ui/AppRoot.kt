package com.vanya.player.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vanya.player.data.Library
import com.vanya.player.model.Book
import com.vanya.player.model.LibraryState
import com.vanya.player.model.Track
import com.vanya.player.playback.PlayerHolder
import com.vanya.player.util.NaturalOrder
import com.vanya.player.util.formatLong
import com.vanya.player.util.plural

sealed interface Sub {
    data class Folder(val path: String) : Sub
    data class Artist(val name: String) : Sub
    data class Album(val name: String) : Sub
    data class PlaylistSub(val id: String) : Sub
    data class AddToPlaylist(val id: String) : Sub
    data class BookSub(val id: String) : Sub
    data object Hidden : Sub
}

class Nav(
    val open: (Sub) -> Unit,
    val back: () -> Unit,
    val trackMenu: (Track, String?) -> Unit,
    val bookMenu: (Book) -> Unit,
    val selection: Selection,
)

private class TabItem(val label: String, val icon: ImageVector)

private val TABS = listOf(
    TabItem("Музыка", Icons.Rounded.LibraryMusic),
    TabItem("Аудиокниги", Icons.Rounded.Headphones),
    TabItem("Ещё", Icons.Rounded.MoreHoriz),
)

const val UNKNOWN_ARTIST = "Неизвестный исполнитель"
const val NO_ALBUM = "Без альбома"

fun artistKey(t: Track) = t.artist.ifBlank { UNKNOWN_ARTIST }
fun albumKey(t: Track) = t.album.ifBlank { NO_ALBUM }

fun folderTitle(path: String): String {
    val name = path.substringAfterLast('/')
    return when {
        path == "/storage/emulated/0" -> "Память телефона"
        Regex("[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}").matches(name) -> "SD-карта"
        else -> name
    }
}

fun folderHint(path: String): String = path
    .removePrefix("/storage/emulated/0")
    .replace(Regex("^/storage/[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}"), "SD-карта")
    .ifBlank { "/" }

@Composable
fun AppRoot(onRequestPermission: () -> Unit) {
    val granted by AppState.storageGranted
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        if (!granted) PermissionScreen(onRequestPermission) else MainScaffold()
    }
}

@Composable
private fun MainScaffold() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val stack = remember { mutableStateListOf<Sub>() }
    var playerOpen by remember { mutableStateOf(false) }
    var trackSheet by remember { mutableStateOf<Pair<Track, String?>?>(null) }
    var bookSheet by remember { mutableStateOf<Book?>(null) }
    val selection = remember { Selection() }

    val ui = rememberPlayerUi(PlayerHolder.player)
    val lib by Library.state.collectAsState()

    val nav = remember {
        Nav(
            open = { stack.add(it) },
            back = { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) },
            trackMenu = { t, playlistId -> trackSheet = t to playlistId },
            bookMenu = { bookSheet = it },
            selection = selection,
        )
    }

    BackHandler(enabled = playerOpen) { playerOpen = false }
    BackHandler(enabled = !playerOpen && stack.isNotEmpty()) { stack.removeAt(stack.lastIndex) }
    BackHandler(enabled = !playerOpen && selection.active) { selection.clear() }
    androidx.compose.runtime.LaunchedEffect(tab, stack.size) { selection.clear() }

    val look = LocalLook.current
    val accent = rememberAccent(ui.mediaId, MaterialTheme.colorScheme.primary)
    Box(Modifier.fillMaxSize()) {
        if (look.glass) GlassBackdrop(ui.mediaId, accent)
        Scaffold(
            containerColor = if (look.glass) Color.Transparent else MaterialTheme.colorScheme.background,
            bottomBar = {
                if (selection.active) {
                    SelectionBar(selection)
                } else Column {
                    if (ui.mediaId != null) MiniPlayer(ui, onOpen = { playerOpen = true })
                    BottomTabs(
                        selected = tab,
                        onSelect = {
                            tab = it
                            stack.clear()
                        },
                    )
                }
            },
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
                val top = stack.lastOrNull()
                when {
                    top != null -> SubScreen(top, lib, ui, nav)
                    tab == 0 -> MusicScreen(lib, ui, nav)
                    tab == 1 -> BooksScreen(lib, ui, nav)
                    else -> MoreScreen(lib, nav)
                }
            }
        }

        AnimatedVisibility(
            visible = playerOpen,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            FullPlayer(ui, onClose = { playerOpen = false })
        }
    }

    trackSheet?.let { (track, playlistId) ->
        val isBook = remember(track, lib) { lib.music.none { it.path == track.path } }
        TrackSheet(track, playlistId, isBook, if (isBook) null else selection, onDismiss = { trackSheet = null })
    }
    bookSheet?.let { book ->
        BookSheet(book, onDismiss = { bookSheet = null })
    }

    // Пришли файлы из Telegram с цифрами вместо имени — сразу спрашиваем название.
    val pending = AppState.pendingRenames
    val renamePath = pending.firstOrNull()
    if (renamePath != null) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val left = pending.size
        androidx.compose.runtime.key(renamePath) {
            NameDialog(
                title = if (left > 1) "Как назвать трек? (ещё $left)" else "Как назвать трек?",
                confirm = "Сохранить",
                dismissText = "Позже",
                hint = "Telegram не передал название — только цифры. Впиши название, которое видишь в Telegram, и так файл будет называться во всех приложениях.",
                onDismiss = { pending.remove(renamePath) },
                onConfirm = { name ->
                    val ok = renameEverywhere(renamePath, name)
                    android.widget.Toast.makeText(
                        context,
                        if (ok) "Сохранено: $name" else "Название сохранено только в Ivory",
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                },
            )
        }
    }
}

/** Нижние вкладки: у каждой темы своя подача. */
@Composable
private fun BottomTabs(selected: Int, onSelect: (Int) -> Unit) {
    val look = LocalLook.current
    val cs = MaterialTheme.colorScheme
    when {
        look.glass -> {
            // Плавающая стеклянная капсула.
            Row(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp)
                    .glassSurface(RoundedCornerShape(32.dp))
                    .padding(6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                TABS.forEachIndexed { i, t ->
                    val active = selected == i
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(26.dp))
                            .background(if (active) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable { onSelect(i) }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            t.icon,
                            contentDescription = null,
                            tint = if (active) Color.White else Color.White.copy(alpha = 0.6f),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            t.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) Color.White else Color.White.copy(alpha = 0.6f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        look.editorial -> {
            Column {
                HorizontalDivider(thickness = 0.5.dp, color = cs.outlineVariant)
                NavigationBar(containerColor = cs.background, tonalElevation = 0.dp) {
                    TABS.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = selected == i,
                            onClick = { onSelect(i) },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(t.label) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = Color.Transparent,
                                selectedIconColor = cs.primary,
                                selectedTextColor = cs.primary,
                                unselectedIconColor = cs.onSurfaceVariant,
                                unselectedTextColor = cs.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        }
        else -> NavigationBar {
            TABS.forEachIndexed { i, t ->
                NavigationBarItem(
                    selected = selected == i,
                    onClick = { onSelect(i) },
                    icon = { Icon(t.icon, contentDescription = null) },
                    label = { Text(t.label) },
                )
            }
        }
    }
}

@Composable
private fun SubScreen(sub: Sub, lib: LibraryState, ui: PlayerUi, nav: Nav) {
    val playlists by Library.playlists.collectAsState()
    when (sub) {
        is Sub.Folder -> {
            val tracks = remember(lib, sub) {
                lib.music.filter { it.folderPath == sub.path }.sortedWith(compareBy(NaturalOrder) { it.fileName })
            }
            TrackListScreen(folderTitle(sub.path), folderHint(sub.path), tracks, ui, nav, icon = Icons.Rounded.Folder)
        }
        is Sub.Artist -> {
            val tracks = remember(lib, sub) {
                lib.music.filter { artistKey(it) == sub.name }
                    .sortedWith(compareBy<Track>({ it.album.lowercase() }, { it.title.lowercase() }))
            }
            TrackListScreen(sub.name, "Исполнитель", tracks, ui, nav, circle = true)
        }
        is Sub.Album -> {
            val tracks = remember(lib, sub) {
                lib.music.filter { albumKey(it) == sub.name }.sortedWith(compareBy(NaturalOrder) { it.fileName })
            }
            val artist = tracks.firstOrNull { it.artist.isNotBlank() }?.artist ?: "Альбом"
            TrackListScreen(sub.name, artist, tracks, ui, nav)
        }
        is Sub.PlaylistSub -> {
            val pl = playlists.find { it.id == sub.id }
            if (pl == null) {
                LaunchedEffect(Unit) { nav.back() }
                return
            }
            val tracks = remember(lib, pl) { pl.paths.mapNotNull { lib.byPath[it] } }
            var confirmDelete by remember { mutableStateOf(false) }
            TrackListScreen(
                pl.name, "Плейлист", tracks, ui, nav,
                playlistId = pl.id,
                swipe = false,
                icon = Icons.Rounded.LibraryMusic,
                onAddTracks = { nav.open(Sub.AddToPlaylist(pl.id)) },
                actions = {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Удалить плейлист")
                    }
                },
            )
            if (confirmDelete) {
                AlertDialog(
                    onDismissRequest = { confirmDelete = false },
                    title = { Text("Удалить плейлист «${pl.name}»?") },
                    text = { Text("Сами файлы останутся на телефоне.") },
                    confirmButton = {
                        TextButton(onClick = {
                            confirmDelete = false
                            Library.deletePlaylist(pl.id)
                            nav.back()
                        }) { Text("Удалить") }
                    },
                    dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } },
                )
            }
        }
        is Sub.AddToPlaylist -> AddToPlaylistScreen(sub.id, lib, nav)
        is Sub.BookSub -> BookDetailScreen(lib.books.find { it.id == sub.id }, ui, nav)
        Sub.Hidden -> HiddenScreen(lib, nav)
    }
}

@Composable
fun TrackListScreen(
    title: String,
    subtitle: String,
    tracks: List<Track>,
    ui: PlayerUi,
    nav: Nav,
    playlistId: String? = null,
    swipe: Boolean = true,
    circle: Boolean = false,
    icon: ImageVector = Icons.Rounded.MusicNote,
    onAddTracks: (() -> Unit)? = null,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    val played by Library.played.collectAsState()
    val now = remember { System.currentTimeMillis() }
    val sel = nav.selection
    androidx.compose.runtime.SideEffect { sel.visible = tracks.map { it.path } }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            BackBar(nav.back, actions = {
                if (onAddTracks != null && !sel.active) {
                    IconButton(onClick = onAddTracks) {
                        Icon(Icons.Rounded.Add, contentDescription = "Добавить треки")
                    }
                }
                if (tracks.isNotEmpty() && !sel.active) {
                    IconButton(onClick = { sel.start() }) {
                        Icon(Icons.Rounded.CheckBox, contentDescription = "Выбрать несколько")
                    }
                }
                actions()
            })
        }
        item {
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Artwork(
                    tracks.firstOrNull()?.path,
                    Modifier.size(112.dp).clip(if (circle) androidx.compose.foundation.shape.CircleShape else LocalLook.current.heroShape),
                    icon = icon,
                )
                Spacer(Modifier.size(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.headlineSmall, maxLines = 2)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    Text(
                        "${plural(tracks.size, "трек", "трека", "треков")} · ${formatLong(tracks.sumOf { it.durationMs })}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        if (tracks.isEmpty()) {
            if (onAddTracks != null) {
                item {
                    EmptyState(Icons.Rounded.LibraryMusic, "Плейлист пустой", "Нажми кнопку ниже и отметь треки, которые сюда добавить.")
                }
                item {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                        Button(
                            onClick = onAddTracks,
                            modifier = Modifier.height(52.dp),
                            shape = LocalLook.current.buttonShape,
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.size(8.dp))
                            Text("Добавить треки")
                        }
                    }
                }
            } else {
                item { EmptyState(Icons.Rounded.MusicNote, "Пока пусто", "Добавить трек можно долгим нажатием на нём → «Добавить в плейлист».") }
            }
        } else {
            item {
                PlayShuffleRow(
                    onPlay = {
                        playlistId?.let { Library.notePlaylistPlayed(it) }
                        PlayerHolder.playTracks(tracks, 0)
                    },
                    onShuffle = {
                        playlistId?.let { Library.notePlaylistPlayed(it) }
                        PlayerHolder.playTracks(tracks, 0, shuffle = true)
                    },
                )
            }
            items(tracks.size, key = { tracks[it].path }) { i ->
                val t = tracks[i]
                val row: @Composable () -> Unit = {
                    TrackRow(
                        track = t,
                        current = ui.mediaId == t.path,
                        playing = ui.isPlaying,
                        isNew = t.isNew(played, now),
                        onClick = {
                            if (sel.active) {
                                sel.toggle(t.path)
                            } else {
                                playlistId?.let { Library.notePlaylistPlayed(it) }
                                PlayerHolder.playTracks(tracks, i)
                            }
                        },
                        onLongClick = { if (sel.active) sel.toggle(t.path) else nav.trackMenu(t, playlistId) },
                        selected = if (sel.active) sel.isSelected(t.path) else null,
                    )
                }
                if (swipe && !sel.active) {
                    SwipeToMove("В аудиокниги", Icons.Rounded.Headphones, onMove = {
                        Library.setCategory(listOf(t.path), com.vanya.player.model.Category.BOOK)
                    }, content = row)
                } else {
                    row()
                }
            }
        }
    }
}

@Composable
private fun HiddenScreen(lib: LibraryState, nav: Nav) {
    LazyColumn(Modifier.fillMaxSize()) {
        item { BackBar(nav.back, title = "Скрытые файлы") }
        if (lib.hidden.isEmpty()) {
            item { EmptyState(Icons.Rounded.Visibility, "Ничего не скрыто", "Скрыть файл можно долгим нажатием на нём.") }
        } else {
            item {
                Text(
                    "Нажми на файл, чтобы вернуть его в плеер.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            items(lib.hidden, key = { it.path }) { t ->
                TrackRow(
                    track = t,
                    current = false,
                    playing = false,
                    isNew = false,
                    onClick = { Library.unhide(t.path) },
                    onLongClick = { Library.unhide(t.path) },
                    subtitle = folderHint(t.folderPath),
                )
            }
        }
    }
}

@Composable
private fun PermissionScreen(onGrant: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(120.dp)
                .clip(RoundedCornerShape(40.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFE6D3B8), Color(0xFFB08968)))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color.White, modifier = Modifier.size(56.dp))
        }
        Spacer(Modifier.height(32.dp))
        Text("Привет, Ваня!", style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(
            "Чтобы плеер сам находил всю музыку и аудиокниги — из Telegram, загрузок и с SD-карты, — дай ему доступ к файлам.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(32.dp))
        Button(
            onClick = onGrant,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = LocalLook.current.buttonShape,
        ) { Text("Дать доступ", style = MaterialTheme.typography.titleMedium) }
        Spacer(Modifier.height(12.dp))
        Text(
            "В открывшемся окне включи «Доступ ко всем файлам» и вернись назад.",
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
