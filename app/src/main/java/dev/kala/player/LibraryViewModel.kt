package dev.kala.player

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.kala.player.data.AppPrefs
import dev.kala.player.data.FileOpResult
import dev.kala.player.data.MediaRepository
import dev.kala.player.data.Prefs
import dev.kala.player.data.db.HistoryDb
import dev.kala.player.data.db.HistoryEntry
import dev.kala.player.model.FolderItem
import dev.kala.player.model.LayoutMode
import dev.kala.player.model.SortOrder
import dev.kala.player.model.VideoItem
import dev.kala.player.model.groupFolders
import dev.kala.player.model.sortVideos
import dev.kala.player.util.shouldResume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class VideoSource {
    data class Bucket(val id: Long, val name: String) : VideoSource()
    data object Recents : VideoSource()
    data object Favourites : VideoSource()
    data object Queue : VideoSource()
}

sealed class Screen {
    data object Folders : Screen()
    data class Videos(val source: VideoSource, val title: String) : Screen()
    data class Player(val items: List<VideoItem>, val startIndex: Int, val external: Boolean = false) : Screen()
    data object Settings : Screen()
}

class LibraryViewModel(app: Application) : AndroidViewModel(app) {
    val repo = MediaRepository(app)
    val prefs = Prefs(app)
    private val dao = HistoryDb.get(app).dao()

    val prefsState: StateFlow<AppPrefs> = prefs.flow.stateIn(viewModelScope, SharingStarted.Eagerly, AppPrefs())

    val videos = MutableStateFlow<List<VideoItem>>(emptyList())
    val folders = MutableStateFlow<List<FolderItem>>(emptyList())
    val loading = MutableStateFlow(false)
    val permissionGranted = MutableStateFlow(false)

    val history: StateFlow<Map<String, HistoryEntry>> =
        dao.allFlow()
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
            .let { flow ->
                val map = MutableStateFlow<Map<String, HistoryEntry>>(emptyMap())
                viewModelScope.launch { flow.collect { list -> map.value = list.associateBy { it.uri } } }
                map
            }

    val screenStack = MutableStateFlow<List<Screen>>(listOf(Screen.Folders))

    fun navigate(to: Screen) { screenStack.value = screenStack.value + to }
    fun back(): Boolean {
        val stack = screenStack.value
        if (stack.size <= 1) return false
        screenStack.value = stack.dropLast(1)
        return true
    }

    fun setPermission(granted: Boolean) {
        permissionGranted.value = granted
        if (granted) refresh()
    }

    fun rescanAndRefresh() {
        viewModelScope.launch(Dispatchers.IO) {
            repo.rescan()
            kotlinx.coroutines.delay(1500)
            refresh()
        }
    }

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            loading.value = true
            val vids = repo.queryVideos()
            videos.value = vids
            folders.value = groupFolders(vids)
            loading.value = false
        }
    }

    fun videosFor(source: VideoSource, sort: SortOrder): List<VideoItem> = when (source) {
        is VideoSource.Bucket -> sortVideos(videos.value.filter { it.bucketId == source.id }, sort)
        VideoSource.Recents -> history.value.values
            .filter { it.lastPlayedAt > 0 }
            .sortedByDescending { it.lastPlayedAt }
            .mapNotNull { e -> videos.value.firstOrNull { it.uri == e.uri } }
            .take(50)
        VideoSource.Favourites -> history.value.values
            .filter { it.favourite }
            .sortedBy { it.title.lowercase() }
            .mapNotNull { e -> videos.value.firstOrNull { it.uri == e.uri } }
        VideoSource.Queue -> history.value.values
            .filter { it.queued }
            .sortedBy { it.title.lowercase() }
            .mapNotNull { e -> videos.value.firstOrNull { it.uri == e.uri } }
    }

    fun saveProgress(video: VideoItem, positionMs: Long, durationMs: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val watched = durationMs > 0 && positionMs >= durationMs - 10_000
            val existing = dao.get(video.uri)
            if (existing == null) {
                dao.upsert(HistoryEntry(video.uri, video.name, positionMs, durationMs, System.currentTimeMillis(), watched, false, false))
            } else {
                dao.updateProgress(video.uri, positionMs, durationMs, System.currentTimeMillis(), watched || existing.watched, video.name)
            }
        }
    }

    fun resumePosition(video: VideoItem, prefs: AppPrefs): Long {
        if (!prefs.resumePlayback) return 0L
        val e = history.value[video.uri] ?: return 0L
        return if (shouldResume(e.positionMs, e.durationMs)) e.positionMs else 0L
    }

    fun toggleFavourite(video: VideoItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = dao.get(video.uri)
            if (existing == null) {
                dao.upsert(HistoryEntry(video.uri, video.name, 0, video.durationMs, 0, false, true, false))
            } else {
                dao.setFavourite(video.uri, !existing.favourite)
            }
        }
    }

    fun toggleQueue(video: VideoItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = dao.get(video.uri)
            if (existing == null) {
                dao.upsert(HistoryEntry(video.uri, video.name, 0, video.durationMs, 0, false, false, true))
            } else {
                dao.setQueued(video.uri, !existing.queued)
            }
        }
    }

    fun removeHistory(uri: String) { viewModelScope.launch(Dispatchers.IO) { dao.delete(uri) } }

    fun openExternal(uri: Uri) {
        val name = runCatching {
            getApplication<Application>().contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
            }
        }.getOrNull() ?: uri.lastPathSegment ?: "External video"
        val item = VideoItem(
            id = -1, uri = uri.toString(), name = name, durationMs = 0, sizeBytes = 0,
            width = 0, height = 0, dateModifiedSec = 0, bucketId = -1, bucketName = ""
        )
        navigate(Screen.Player(listOf(item), 0, external = true))
    }
}
