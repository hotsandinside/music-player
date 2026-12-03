package com.vanya.player.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vanya.player.data.Library
import com.vanya.player.model.Book
import com.vanya.player.model.BookProgress
import com.vanya.player.model.LibraryState
import com.vanya.player.playback.PlayerHolder
import com.vanya.player.util.formatLong
import com.vanya.player.util.formatTime
import com.vanya.player.util.plural

enum class BookFilter(val label: String) {
    ALL("Все"),
    LISTENING("Слушаю"),
    NEW("Не начатые"),
    DONE("Прослушанные"),
}

private fun chapters(n: Int) = plural(n, "глава", "главы", "глав")

private fun Book.fraction(p: BookProgress?): Float =
    if (totalMs > 0) (listenedMs(p).toFloat() / totalMs).coerceIn(0f, 1f) else 0f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BooksScreen(lib: LibraryState, ui: PlayerUi, nav: Nav) {
    val progress by Library.progress.collectAsState()
    val currentBookId by PlayerHolder.currentBookId.collectAsState()
    val scanning by Library.scanning.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by remember { mutableStateOf(BookFilter.ALL) }

    val sorted = remember(lib.books, progress) {
        lib.books.sortedWith(
            compareByDescending<Book> { b -> progress[b.id]?.takeIf { !it.finished }?.updated ?: 0L }
                .thenByDescending { it.firstSeen },
        )
    }
    val continueBook = remember(sorted, progress) {
        sorted.firstOrNull { b -> progress[b.id]?.let { !it.finished } == true }
    }
    val shown = remember(sorted, progress, query, filter) {
        sorted.filter { b ->
            val p = progress[b.id]
            when (filter) {
                BookFilter.ALL -> true
                BookFilter.LISTENING -> p != null && !p.finished
                BookFilter.NEW -> p == null
                BookFilter.DONE -> p?.finished == true
            }
        }.filter { b ->
            query.isBlank() || b.title.contains(query.trim(), true) || b.author.contains(query.trim(), true)
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(156.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 16.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            ScreenHeader("Аудиокниги", plural(lib.books.size, "книга", "книги", "книг"), scanning, startPad = 10.dp)
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            SearchField(query, { query = it }, "Поиск книг", hPad = 6.dp)
        }
        val cont = continueBook
        if (cont != null && query.isBlank() && filter == BookFilter.ALL) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ContinueCard(
                    book = cont,
                    p = progress[cont.id],
                    playingThis = currentBookId == cont.id && ui.isPlaying,
                    onPlay = {
                        if (currentBookId == cont.id) PlayerHolder.togglePlay() else PlayerHolder.playBook(cont)
                    },
                    onOpen = { nav.open(Sub.BookSub(cont.id)) },
                )
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(BookFilter.entries.size) { i ->
                    val f = BookFilter.entries[i]
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.label) },
                        shape = LocalLook.current.chipShape,
                    )
                }
            }
        }
        if (shown.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                when {
                    query.isNotBlank() -> EmptyState(Icons.Rounded.SearchOff, "Ничего не нашлось", "Ищу по названию книги и автору.")
                    lib.books.isEmpty() -> EmptyState(
                        Icons.Rounded.Headphones,
                        "Аудиокниг пока нет",
                        "Сюда сами попадают файлы длиннее 20 минут, формат .m4b и всё из папок со словом «книги» или «audiobook». Любой трек можно перенести сюда свайпом влево.",
                    )
                    else -> EmptyState(Icons.Rounded.Headphones, "Здесь пусто", "В этом разделе книг пока нет.")
                }
            }
        }
        items(shown, key = { it.id }) { b ->
            BookCard(
                book = b,
                p = progress[b.id],
                isCurrent = b.id == currentBookId,
                onClick = { nav.open(Sub.BookSub(b.id)) },
                onLongClick = { nav.bookMenu(b) },
            )
        }
    }
}

@Composable
private fun ContinueCard(book: Book, p: BookProgress?, playingThis: Boolean, onPlay: () -> Unit, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val look = LocalLook.current
    val accent = rememberAccent(book.coverPath, cs.primaryContainer)
    val listened = book.listenedMs(p)
    Panel(
        onClick = onOpen,
        color = when {
            look.glass -> null
            look.editorial -> cs.surfaceContainerLow
            else -> lerp(cs.surfaceContainerHigh, accent, 0.3f)
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(6.dp),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Artwork(book.coverPath, Modifier.size(92.dp).clip(look.artShape), icon = Icons.Rounded.Headphones)
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp),
            ) {
                Text("Продолжить", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (book.author.isNotBlank()) {
                    Text(book.author, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1)
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { book.fraction(p) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Осталось ${formatLong(book.totalMs - listened)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
            FilledIconButton(onClick = onPlay, modifier = Modifier.size(56.dp)) {
                Icon(if (playingThis) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookCard(book: Book, p: BookProgress?, isCurrent: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val look = LocalLook.current
    Column(
        Modifier
            .padding(4.dp)
            .clip(RoundedCornerShape(look.cardCorner.coerceAtMost(24.dp)))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(6.dp),
    ) {
        Box {
            Artwork(
                book.coverPath,
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .then(if (look.glass) Modifier.glassSurface(look.heroShape).padding(1.dp) else Modifier)
                    .clip(if (look.editorial) RoundedCornerShape(8.dp) else RoundedCornerShape(look.heroCorner.coerceAtMost(28.dp))),
                icon = Icons.Rounded.Headphones,
            )
            val badge = when {
                isCurrent -> Icons.Rounded.GraphicEq
                p?.finished == true -> Icons.Rounded.Check
                else -> null
            }
            if (badge != null) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(cs.primary)
                        .padding(6.dp),
                ) {
                    Icon(badge, contentDescription = null, tint = cs.onPrimary, modifier = Modifier.size(16.dp))
                }
            }
        }
        if (p != null && !p.finished) {
            LinearProgressIndicator(
                progress = { book.fraction(p) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
            )
        }
        Text(
            book.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (book.author.isNotBlank()) {
            Text(book.author, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val status = when {
            p?.finished == true -> "Прослушано"
            p != null -> "Осталось ${formatLong(book.totalMs - book.listenedMs(p))}"
            book.tracks.size > 1 -> "${formatLong(book.totalMs)} · ${chapters(book.tracks.size)}"
            else -> formatLong(book.totalMs)
        }
        Text(status, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
    }
}

@Composable
fun BookDetailScreen(book: Book?, ui: PlayerUi, nav: Nav) {
    if (book == null) {
        LaunchedEffect(Unit) { nav.back() }
        return
    }
    val cs = MaterialTheme.colorScheme
    val progress by Library.progress.collectAsState()
    val currentBookId by PlayerHolder.currentBookId.collectAsState()
    val p = progress[book.id]
    val isCurrent = currentBookId == book.id
    val listened = if (isCurrent && p?.finished != true) {
        book.tracks.take(ui.index.coerceIn(0, book.tracks.size)).sumOf { it.durationMs } + ui.positionMs
    } else {
        book.listenedMs(p)
    }
    val fraction = if (book.totalMs > 0) (listened.toFloat() / book.totalMs).coerceIn(0f, 1f) else 0f
    val accent = rememberAccent(book.coverPath, cs.primaryContainer)
    val look = LocalLook.current

    LazyColumn(
        Modifier
            .fillMaxSize()
            .then(
                if (look.editorial || look.glass) Modifier
                else Modifier.background(Brush.verticalGradient(0f to accent.copy(alpha = 0.35f), 0.45f to Color.Transparent)),
            ),
    ) {
        item {
            BackBar(nav.back, actions = {
                IconButton(onClick = { nav.bookMenu(book) }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Действия")
                }
            })
        }
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Artwork(
                    book.coverPath,
                    Modifier
                        .size(220.dp)
                        .then(if (look.glass) Modifier.glassSurface(look.heroShape).padding(1.dp) else Modifier)
                        .clip(look.heroShape),
                    large = true,
                    icon = Icons.Rounded.Headphones,
                )
                Spacer(Modifier.height(20.dp))
                Text(book.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                if (book.author.isNotBlank()) {
                    Text(book.author, style = MaterialTheme.typography.titleMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    if (book.tracks.size > 1) "${formatLong(book.totalMs)} · ${chapters(book.tracks.size)}" else formatLong(book.totalMs),
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    when {
                        p?.finished == true && !isCurrent -> "Прослушано полностью"
                        listened <= 0L -> "Ещё не начата"
                        else -> "Прослушано ${formatLong(listened)} из ${formatLong(book.totalMs)}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val playingNow = isCurrent && ui.isPlaying
                    Button(
                        onClick = { if (isCurrent) PlayerHolder.togglePlay() else PlayerHolder.playBook(book) },
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = look.buttonShape,
                    ) {
                        Icon(if (playingNow) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when {
                                playingNow -> "Пауза"
                                isCurrent || (p != null && !p.finished) -> "Продолжить"
                                else -> "Слушать"
                            },
                        )
                    }
                    if (p != null || isCurrent) {
                        FilledTonalButton(
                            onClick = { PlayerHolder.playBook(book, fromIndex = 0) },
                            modifier = Modifier.height(56.dp),
                            shape = look.buttonShape,
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("С начала")
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
        if (book.tracks.size > 1) {
            item {
                Text(
                    "Главы",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            items(book.tracks.size, key = { book.tracks[it].path }) { i ->
                val t = book.tracks[i]
                TrackRow(
                    track = t,
                    current = isCurrent && ui.index == i,
                    playing = ui.isPlaying,
                    isNew = false,
                    onClick = { PlayerHolder.playBook(book, fromIndex = i) },
                    onLongClick = { nav.trackMenu(t, null) },
                    leading = "${i + 1}",
                    subtitle = formatTime(t.durationMs),
                    background = Color.Transparent,
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

