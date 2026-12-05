package com.vanya.player.data

import android.content.Context
import android.content.SharedPreferences
import com.vanya.player.model.Book
import com.vanya.player.model.BookProgress
import com.vanya.player.model.Category
import com.vanya.player.model.LibraryState
import com.vanya.player.model.Playlist
import com.vanya.player.model.Track
import com.vanya.player.util.NaturalOrder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Вся библиотека: найденные файлы, разделение музыка/книги, плейлисты, прогресс книг. */
object Library {
    private lateinit var app: Context
    private lateinit var prefs: SharedPreferences
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var cacheJob: Job? = null
    @Volatile private var rescanAgain = false

    private val _tracks = MutableStateFlow<List<Track>>(emptyList())
    private val _loaded = MutableStateFlow(false)
    private val _overrides = MutableStateFlow<Map<String, Category>>(emptyMap())
    private val _hidden = MutableStateFlow<Set<String>>(emptySet())
    private val _titles = MutableStateFlow<Map<String, String>>(emptyMap())

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _lastScan = MutableStateFlow(0L)
    val lastScan: StateFlow<Long> = _lastScan.asStateFlow()

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    private val _played = MutableStateFlow<Set<String>>(emptySet())
    val played: StateFlow<Set<String>> = _played.asStateFlow()

    private val _progress = MutableStateFlow<Map<String, BookProgress>>(emptyMap())
    val progress: StateFlow<Map<String, BookProgress>> = _progress.asStateFlow()

    val state: StateFlow<LibraryState> =
        combine(_tracks, _overrides, _hidden, _titles, _loaded) { t, o, h, n, l -> build(t, o, h, n, l) }
            .stateIn(scope, SharingStarted.Eagerly, LibraryState.EMPTY)

    var bookSpeed: Float
        get() = prefs.getFloat("book_speed", 1f)
        set(v) {
            prefs.edit().putFloat("book_speed", v).apply()
        }

    fun getString(key: String, def: String): String = prefs.getString(key, def) ?: def
    fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    fun init(context: Context) {
        app = context.applicationContext
        prefs = app.getSharedPreferences("library", Context.MODE_PRIVATE)
        _overrides.value = loadOverrides()
        _titles.value = loadTitles()
        _hidden.value = prefs.getStringSet("hidden", emptySet())?.toSet() ?: emptySet()
        _played.value = prefs.getStringSet("played", emptySet())?.toSet() ?: emptySet()
        _playlists.value = loadPlaylists()
        _progress.value = loadProgress()
        _lastScan.value = prefs.getLong("last_scan", 0L)
        cacheJob = scope.launch {
            _tracks.value = loadCache()
            _loaded.value = true
        }
    }

    // ---------- Сканирование ----------

    fun rescan() {
        if (!::app.isInitialized) return
        if (_scanning.value) {
            rescanAgain = true
            return
        }
        _scanning.value = true
        scope.launch {
            try {
                cacheJob?.join()
                val files = Scanner.listAudioFiles(app)
                val old = _tracks.value.associateBy { it.path }
                val firstScan = !prefs.getBoolean("scanned_once", false)
                val now = System.currentTimeMillis()
                val result = ArrayList<Track>(files.size)
                var fresh = 0
                for (f in files) {
                    val path = f.absolutePath
                    val modified = f.lastModified()
                    val size = f.length()
                    val prev = old[path]
                    if (prev != null && prev.modified == modified && prev.size == size) {
                        result += prev
                        continue
                    }
                    val meta = Scanner.readMeta(f)
                    result += Track(
                        path = path,
                        title = meta.title,
                        artist = meta.artist,
                        album = meta.album,
                        durationMs = meta.durationMs,
                        modified = modified,
                        size = size,
                        firstSeen = prev?.firstSeen ?: if (firstScan) modified else now,
                        autoCategory = Scanner.autoCategory(path, meta.durationMs),
                    )
                    fresh++
                    if (firstScan && fresh % 30 == 0) _tracks.value = ArrayList(result)
                }
                _tracks.value = result
                saveCache(result)
                _lastScan.value = now
                prefs.edit().putBoolean("scanned_once", true).putLong("last_scan", now).apply()
            } catch (_: Exception) {
            } finally {
                _scanning.value = false
                if (rescanAgain) {
                    rescanAgain = false
                    rescan()
                }
            }
        }
    }

    // ---------- Разделение на музыку и книги ----------

    private val GENERIC_FOLDERS = setOf(
        "download", "downloads", "telegram", "telegram audio", "telegram documents",
        "music", "audiobooks", "audiobook", "аудиокниги", "аудіокниги", "аудиокнига",
        "books", "книги", "bluetooth", "documents", "audio", "media", "0", "recordings",
    )
    private val SD_ROOT = Regex("[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}")

    private fun build(
        tracks: List<Track>,
        overrides: Map<String, Category>,
        hidden: Set<String>,
        titles: Map<String, String>,
        loaded: Boolean,
    ): LibraryState {
        val music = ArrayList<Track>()
        val bookTracks = ArrayList<Track>()
        val hiddenTracks = ArrayList<Track>()
        for (raw in tracks) {
            val t = titles[raw.path]?.let { raw.copy(title = it) } ?: raw
            if (t.path in hidden) {
                hiddenTracks += t
                continue
            }
            if ((overrides[t.path] ?: t.autoCategory) == Category.MUSIC) music += t else bookTracks += t
        }
        return LibraryState(music, groupBooks(bookTracks), hiddenTracks, loaded)
    }

    /** Папка с главами = одна книга. Файлы в общих папках (Загрузки, Telegram) — отдельные книги. */
    private fun groupBooks(list: List<Track>): List<Book> {
        val out = ArrayList<Book>()
        for ((folder, items) in list.groupBy { it.folderPath }) {
            val name = folder.substringAfterLast('/')
            val generic = items.size == 1 || name.lowercase() in GENERIC_FOLDERS || SD_ROOT.matches(name)
            if (generic) {
                for (t in items) out += Book(t.path, t.title, t.artist, listOf(t))
            } else {
                val sorted = items.sortedWith(compareBy(NaturalOrder) { it.fileName })
                val albums = sorted.map { it.album }.filter { it.isNotBlank() }.distinct()
                val title = if (albums.size == 1) albums[0] else name
                val author = sorted.firstOrNull { it.artist.isNotBlank() }?.artist ?: ""
                out += Book(folder, title, author, sorted)
            }
        }
        return out
    }

    fun setCategory(paths: Collection<String>, category: Category) {
        _overrides.update { m -> m.toMutableMap().apply { paths.forEach { put(it, category) } } }
        saveOverrides()
    }

    private fun saveOverrides() {
        val o = JSONObject()
        _overrides.value.forEach { (k, v) -> o.put(k, if (v == Category.BOOK) "B" else "M") }
        prefs.edit().putString("overrides", o.toString()).apply()
    }

    private fun loadOverrides(): Map<String, Category> = try {
        val o = JSONObject(prefs.getString("overrides", "{}") ?: "{}")
        val m = HashMap<String, Category>()
        o.keys().forEach { k -> m[k] = if (o.getString(k) == "B") Category.BOOK else Category.MUSIC }
        m
    } catch (_: Exception) {
        emptyMap()
    }

    // ---------- Удаление файлов с телефона ----------

    /** Удаляет файлы навсегда. Возвращает, сколько удалось удалить. */
    fun deleteFiles(paths: Collection<String>): Int {
        val gone = HashSet<String>()
        for (p in paths) {
            val f = File(p)
            try {
                if (!f.exists() || f.delete()) gone += p
            } catch (_: Exception) {
            }
        }
        if (gone.isEmpty()) return 0
        _tracks.update { list -> list.filter { it.path !in gone } }
        _playlists.update { list -> list.map { pl -> pl.copy(paths = pl.paths.filter { it !in gone }) } }
        savePlaylists()
        if (_hidden.value.any { it in gone }) {
            _hidden.update { it - gone }
            prefs.edit().putStringSet("hidden", HashSet(_hidden.value)).apply()
        }
        val snapshot = _tracks.value
        scope.launch { saveCache(snapshot) }
        return gone.size
    }

    // ---------- Свои названия треков ----------

    fun rename(path: String, title: String) {
        _titles.update { it + (path to title) }
        saveTitles()
    }

    private fun saveTitles() {
        val o = JSONObject()
        _titles.value.forEach { (k, v) -> o.put(k, v) }
        prefs.edit().putString("titles", o.toString()).apply()
    }

    /** Имя вида «2_5404501826961708743» — служебное имя Telegram без названия. */
    private val TELEGRAM_ID = Regex("^\\d{1,3}_\\d{8,}$")

    fun isTelegramId(path: String): Boolean =
        TELEGRAM_ID.matches(path.substringAfterLast('/').substringBeforeLast('.'))

    /**
     * Переименовывает сам файл на телефоне, поэтому новое имя видят все приложения.
     * Возвращает новый путь или null, если не получилось.
     */
    fun renameFile(path: String, newTitle: String): String? {
        val f = File(path)
        if (!f.exists()) return null
        val clean = newTitle.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").trim().trim('.')
        if (clean.isEmpty()) return null
        val dir = f.parentFile ?: return null
        val ext = f.extension
        val suffix = if (ext.isEmpty()) "" else ".$ext"
        var target = File(dir, clean + suffix)
        if (target.absolutePath == f.absolutePath) return path
        var i = 2
        while (target.exists()) {
            target = File(dir, "$clean ($i)$suffix")
            i++
        }
        val ok = try {
            f.renameTo(target)
        } catch (_: Exception) {
            false
        }
        if (!ok) return null
        val np = target.absolutePath
        val title = target.nameWithoutExtension

        _tracks.update { list -> list.map { if (it.path == path) it.copy(path = np, title = title) else it } }
        _overrides.value[path]?.let { v ->
            _overrides.update { (it - path) + (np to v) }
            saveOverrides()
        }
        if (_titles.value.containsKey(path)) {
            _titles.update { it - path }
            saveTitles()
        }
        if (path in _hidden.value) {
            _hidden.update { (it - path) + np }
            prefs.edit().putStringSet("hidden", HashSet(_hidden.value)).apply()
        }
        if (path in _played.value) {
            _played.update { (it - path) + np }
            prefs.edit().putStringSet("played", HashSet(_played.value)).apply()
        }
        if (_playlists.value.any { path in it.paths }) {
            _playlists.update { list -> list.map { pl -> pl.copy(paths = pl.paths.map { p -> if (p == path) np else p }) } }
            savePlaylists()
        }
        _progress.value[path]?.let { v ->
            _progress.update { (it - path) + (np to v) }
            saveProgressPrefs()
        }
        val snapshot = _tracks.value
        scope.launch { saveCache(snapshot) }
        rescan()
        return np
    }

    private fun loadTitles(): Map<String, String> = try {
        val o = JSONObject(prefs.getString("titles", "{}") ?: "{}")
        val m = HashMap<String, String>()
        o.keys().forEach { k -> m[k] = o.getString(k) }
        m
    } catch (_: Exception) {
        emptyMap()
    }

    // ---------- Скрытые и прослушанные ----------

    fun hide(paths: Collection<String>) {
        _hidden.update { it + paths }
        prefs.edit().putStringSet("hidden", HashSet(_hidden.value)).apply()
    }

    fun unhide(path: String) {
        _hidden.update { it - path }
        prefs.edit().putStringSet("hidden", HashSet(_hidden.value)).apply()
    }

    fun markPlayed(path: String) {
        if (path in _played.value) return
        _played.update { it + path }
        prefs.edit().putStringSet("played", HashSet(_played.value)).apply()
    }

    // ---------- Плейлисты ----------

    fun createPlaylist(name: String, firstPath: String? = null): String {
        val id = System.currentTimeMillis().toString()
        _playlists.update { it + Playlist(id, name, listOfNotNull(firstPath)) }
        savePlaylists()
        return id
    }

    fun addToPlaylist(id: String, path: String) {
        _playlists.update { list ->
            list.map { if (it.id == id && path !in it.paths) it.copy(paths = it.paths + path) else it }
        }
        savePlaylists()
    }

    fun addManyToPlaylist(id: String, paths: Collection<String>) {
        if (paths.isEmpty()) return
        _playlists.update { list ->
            list.map { pl ->
                if (pl.id == id) pl.copy(paths = pl.paths + paths.filter { it !in pl.paths }) else pl
            }
        }
        savePlaylists()
    }

    fun removeFromPlaylist(id: String, path: String) {
        _playlists.update { list -> list.map { if (it.id == id) it.copy(paths = it.paths - path) else it } }
        savePlaylists()
    }

    /** Запоминает, что плейлист включили. */
    fun notePlaylistPlayed(id: String) {
        _playlists.update { list ->
            list.map {
                if (it.id == id) it.copy(plays = it.plays + 1, lastPlayed = System.currentTimeMillis()) else it
            }
        }
        savePlaylists()
    }

    fun deletePlaylist(id: String) {
        _playlists.update { list -> list.filter { it.id != id } }
        savePlaylists()
    }

    private fun savePlaylists() {
        val arr = JSONArray()
        for (p in _playlists.value) {
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("paths", JSONArray(p.paths))
                put("plays", p.plays)
                put("lastPlayed", p.lastPlayed)
            })
        }
        prefs.edit().putString("playlists", arr.toString()).apply()
    }

    private fun loadPlaylists(): List<Playlist> = try {
        val arr = JSONArray(prefs.getString("playlists", "[]") ?: "[]")
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val ps = o.getJSONArray("paths")
            Playlist(
                id = o.getString("id"),
                name = o.getString("name"),
                paths = (0 until ps.length()).map { ps.getString(it) },
                plays = o.optInt("plays"),
                lastPlayed = o.optLong("lastPlayed"),
            )
        }
    } catch (_: Exception) {
        emptyList()
    }

    // ---------- Прогресс аудиокниг ----------

    fun progressOf(bookId: String): BookProgress? = _progress.value[bookId]

    fun saveProgress(bookId: String, index: Int, positionMs: Long) {
        _progress.update { it + (bookId to BookProgress(index, positionMs, System.currentTimeMillis(), false)) }
        saveProgressPrefs()
    }

    fun markFinished(bookId: String, finished: Boolean) {
        _progress.update { m ->
            if (finished) m + (bookId to BookProgress(0, 0L, System.currentTimeMillis(), true)) else m - bookId
        }
        saveProgressPrefs()
    }

    fun resetProgress(bookId: String) {
        _progress.update { it - bookId }
        saveProgressPrefs()
    }

    private fun saveProgressPrefs() {
        val o = JSONObject()
        _progress.value.forEach { (k, v) ->
            o.put(k, JSONObject().apply {
                put("i", v.trackIndex)
                put("p", v.positionMs)
                put("u", v.updated)
                put("f", v.finished)
            })
        }
        prefs.edit().putString("progress", o.toString()).apply()
    }

    private fun loadProgress(): Map<String, BookProgress> = try {
        val o = JSONObject(prefs.getString("progress", "{}") ?: "{}")
        val m = HashMap<String, BookProgress>()
        o.keys().forEach { k ->
            val v = o.getJSONObject(k)
            m[k] = BookProgress(v.optInt("i"), v.optLong("p"), v.optLong("u"), v.optBoolean("f"))
        }
        m
    } catch (_: Exception) {
        emptyMap()
    }

    // ---------- Кэш библиотеки ----------

    private fun cacheFile() = File(app.filesDir, "library.json")

    private fun saveCache(list: List<Track>) {
        try {
            val arr = JSONArray()
            for (t in list) {
                arr.put(JSONObject().apply {
                    put("p", t.path)
                    put("t", t.title)
                    put("a", t.artist)
                    put("al", t.album)
                    put("d", t.durationMs)
                    put("m", t.modified)
                    put("s", t.size)
                    put("f", t.firstSeen)
                    put("c", t.autoCategory.name)
                })
            }
            val tmp = File(app.filesDir, "library.json.tmp")
            tmp.writeText(arr.toString())
            tmp.renameTo(cacheFile())
        } catch (_: Exception) {
        }
    }

    private fun loadCache(): List<Track> = try {
        val f = cacheFile()
        if (!f.exists()) {
            emptyList()
        } else {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Track(
                    path = o.getString("p"),
                    title = o.optString("t"),
                    artist = o.optString("a"),
                    album = o.optString("al"),
                    durationMs = o.optLong("d"),
                    modified = o.optLong("m"),
                    size = o.optLong("s"),
                    firstSeen = o.optLong("f"),
                    autoCategory = if (o.optString("c") == "BOOK") Category.BOOK else Category.MUSIC,
                )
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}
