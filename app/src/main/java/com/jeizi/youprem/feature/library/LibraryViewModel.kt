package com.jeizi.youprem.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jeizi.youprem.data.local.FollowingStore
import com.jeizi.youprem.data.local.LocalPlaylist
import com.jeizi.youprem.data.local.LocalPlaylistsStore
import com.jeizi.youprem.data.local.SavedVideoEntry
import com.jeizi.youprem.data.local.SavedVideosStore
import com.jeizi.youprem.data.local.WatchHistoryEntry
import com.jeizi.youprem.data.local.WatchHistoryStore
import com.jeizi.youprem.data.model.ExtractorResult
import com.jeizi.youprem.data.model.FollowedCreator
import com.jeizi.youprem.data.repository.ExtractorRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class LibraryPlaylistCardModel(
    val playlist: LocalPlaylist,
    val videoCount: Int,
    val coverUrl: String?
)

data class LibraryUiState(
    val creators: List<FollowedCreator> = emptyList(),
    val creatorsWithNewUploads: Set<String> = emptySet(),
    val playlists: List<LibraryPlaylistCardModel> = emptyList(),
    val recentlySaved: List<SavedVideoEntry> = emptyList(),
    val watchHistory: List<WatchHistoryEntry> = emptyList(),
    val visibleCounts: Map<String, Int> = emptyMap(),
    val isManagingHistory: Boolean = false
) {
    fun visibleCount(shelfId: String): Int =
        visibleCounts[shelfId] ?: LibraryViewModel.INITIAL_BATCH_SIZE
}

/**
 * Coordinates horizontal-first Library 2.0 shelves using existing local stores
 * and lightweight, bounded creator new-upload detection (last 7 calendar days).
 */
class LibraryViewModel(
    private val repository: ExtractorRepository,
    private val followingStore: FollowingStore?,
    private val playlistsStore: LocalPlaylistsStore?,
    private val savedVideosStore: SavedVideosStore,
    private val watchHistoryStore: WatchHistoryStore?
) : ViewModel() {

    private data class CachedCreatorCheck(
        val hasRecentUnwatched: Boolean,
        val checkedAtMs: Long
    )

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private val creatorCheckCache = mutableMapOf<String, CachedCreatorCheck>()
    private val checkSemaphore = Semaphore(3)

    init {
        val followedFlow = followingStore?.followed ?: MutableStateFlow(emptyList())
        val playlistsFlow = playlistsStore?.playlists ?: MutableStateFlow(emptyList())
        val membershipsFlow = playlistsStore?.memberships ?: MutableStateFlow(emptyList())
        val historyFlow = watchHistoryStore?.entries ?: MutableStateFlow(emptyList())

        viewModelScope.launch {
            combine(
                followedFlow,
                playlistsFlow,
                membershipsFlow,
                savedVideosStore.savedEntries,
                historyFlow
            ) { creators, playlists, _, savedEntries, history ->
                val playlistModels = playlists.map { pl ->
                    LibraryPlaylistCardModel(
                        playlist = pl,
                        videoCount = playlistsStore?.videoCountForPlaylist(pl.id) ?: 0,
                        coverUrl = playlistsStore?.coverThumbnailForPlaylist(pl.id)
                    )
                }
                Triple(creators, playlistModels, savedEntries to history)
            }.collect { (creators, playlistModels, savedAndHistory) ->
                val (saved, history) = savedAndHistory
                _uiState.update {
                    it.copy(
                        creators = creators,
                        playlists = playlistModels,
                        recentlySaved = saved.sortedByDescending { e -> e.savedAtMs },
                        watchHistory = history.sortedByDescending { e -> e.lastWatchedAtMs }
                    )
                }
            }
        }

        // Refresh lightweight new-upload rings when followed list or history changes.
        viewModelScope.launch {
            combine(followedFlow, historyFlow) { creators, history ->
                creators.take(MAX_CREATORS_TO_CHECK).map { it.url } to history.map { it.id.ifBlank { it.url } }.toSet()
            }
                .distinctUntilChanged()
                .collect { (creatorUrls, watchedKeys) ->
                    checkRecentUploadsForCreators(creatorUrls, watchedKeys)
                }
        }
    }

    fun showMore(shelfId: String) {
        _uiState.update { state ->
            val current = state.visibleCount(shelfId)
            val updated = state.visibleCounts.toMutableMap().apply {
                put(shelfId, current + EXPAND_STEP)
            }
            state.copy(visibleCounts = updated)
        }
    }

    fun toggleManageHistory() {
        _uiState.update { it.copy(isManagingHistory = !it.isManagingHistory) }
    }

    fun removeHistoryEntry(url: String) {
        watchHistoryStore?.removeEntry(url)
    }

    fun clearWatchHistory() {
        watchHistoryStore?.clearAll()
        _uiState.update { it.copy(isManagingHistory = false) }
    }

    private suspend fun checkRecentUploadsForCreators(
        creatorUrls: List<String>,
        watchedKeys: Set<String>
    ) = coroutineScope {
        if (creatorUrls.isEmpty()) {
            _uiState.update { it.copy(creatorsWithNewUploads = emptySet()) }
            return@coroutineScope
        }

        val now = System.currentTimeMillis()
        val results = creatorUrls.map { url ->
            async {
                val cached = creatorCheckCache[url]
                if (cached != null && now - cached.checkedAtMs < CHECK_CACHE_TTL_MS) {
                    return@async url to cached.hasRecentUnwatched
                }
                checkSemaphore.withPermit {
                    val hasNew = try {
                        when (val result = repository.getChannelDetails(url)) {
                            is ExtractorResult.Success -> {
                                result.data.videos.take(5).any { video ->
                                    val ts = video.uploadTimestampMs
                                    val isRecent = ts != null && ts > 0L && (now - ts) <= RECENT_WINDOW_MS
                                    val key = video.id.ifBlank { video.url }
                                    isRecent && key !in watchedKeys && video.url !in watchedKeys
                                }
                            }
                            is ExtractorResult.Failure -> cached?.hasRecentUnwatched ?: false
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        cached?.hasRecentUnwatched ?: false
                    }
                    creatorCheckCache[url] = CachedCreatorCheck(hasNew, now)
                    url to hasNew
                }
            }
        }.awaitAll()

        val flagged = results.filter { it.second }.mapTo(mutableSetOf()) { it.first }
        _uiState.update { it.copy(creatorsWithNewUploads = flagged) }
    }

    class Factory(
        private val repository: ExtractorRepository,
        private val followingStore: FollowingStore?,
        private val playlistsStore: LocalPlaylistsStore?,
        private val savedVideosStore: SavedVideosStore,
        private val watchHistoryStore: WatchHistoryStore?
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(
                repository = repository,
                followingStore = followingStore,
                playlistsStore = playlistsStore,
                savedVideosStore = savedVideosStore,
                watchHistoryStore = watchHistoryStore
            ) as T
        }
    }

    companion object {
        const val SHELF_CREATORS = "library_creators"
        const val SHELF_PLAYLISTS = "library_playlists"
        const val SHELF_RECENTLY_SAVED = "library_recently_saved"
        const val SHELF_WATCH_HISTORY = "library_watch_history"
        const val INITIAL_BATCH_SIZE = 5
        const val EXPAND_STEP = 5
        private const val MAX_CREATORS_TO_CHECK = 8
        private const val RECENT_WINDOW_MS = 7L * 24L * 60L * 60L * 1000L
        private const val CHECK_CACHE_TTL_MS = 15L * 60L * 1000L
    }
}
