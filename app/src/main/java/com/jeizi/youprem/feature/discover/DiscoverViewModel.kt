package com.jeizi.youprem.feature.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jeizi.youprem.data.local.FollowingStore
import com.jeizi.youprem.data.local.InterestPreferences
import com.jeizi.youprem.data.local.InterestPreferencesStore
import com.jeizi.youprem.data.local.SavedVideosStore
import com.jeizi.youprem.data.local.WatchHistoryEntry
import com.jeizi.youprem.data.local.WatchHistoryStore
import com.jeizi.youprem.data.model.ExtractorResult
import com.jeizi.youprem.data.model.FollowedCreator
import com.jeizi.youprem.data.model.VideoSummary
import com.jeizi.youprem.data.repository.ExtractorRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

/**
 * Local-first personalized Discover pipeline backed by existing stores:
 * - [InterestPreferencesStore] (selected interests & subtopics)
 * - [FollowingStore] (locally followed creators)
 * - [WatchHistoryStore] (Continue Watching & local affinity signal)
 * - [SavedVideosStore] (saved indicator in hero carousel)
 *
 * Uses bounded concurrency, TTL caching, partial failure isolation, and a generation
 * counter so stale requests never overwrite newer personalized results.
 */
class DiscoverViewModel(
    private val repository: ExtractorRepository,
    private val savedVideosStore: SavedVideosStore? = null,
    private val interestPreferencesStore: InterestPreferencesStore? = null,
    private val followingStore: FollowingStore? = null,
    private val watchHistoryStore: WatchHistoryStore? = null
) : ViewModel() {

    private data class CachedVideos(
        val videos: List<VideoSummary>,
        val fetchedAtMs: Long
    )

    private data class PersonalizationSnapshot(
        val interestIds: Set<String>,
        val subtopicIds: Set<String>,
        val creatorUrls: List<String>
    )

    private val _uiState = MutableStateFlow(
        DiscoverUiState(
            isLoading = true,
            savedUrls = savedVideosStore?.savedUrls?.value.orEmpty(),
            continueWatching = extractContinueWatching(watchHistoryStore?.entries?.value.orEmpty())
        )
    )
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    private val cacheMutex = Mutex()
    private val queryCache = mutableMapOf<String, CachedVideos>()
    private val channelCache = mutableMapOf<String, CachedVideos>()
    private var trendingCache: CachedVideos? = null

    private val channelFetchSemaphore = Semaphore(MAX_CONCURRENT_CHANNEL_FETCHES)
    private val queryFetchSemaphore = Semaphore(MAX_CONCURRENT_QUERY_FETCHES)

    private var loadJob: Job? = null
    private var loadGeneration: Long = 0L

    init {
        if (savedVideosStore != null) {
            viewModelScope.launch {
                savedVideosStore.savedUrls.collect { urls ->
                    _uiState.update { it.copy(savedUrls = urls) }
                }
            }
        }

        if (watchHistoryStore != null) {
            viewModelScope.launch {
                watchHistoryStore.entries.collect { entries ->
                    val continueItems = extractContinueWatching(entries)
                    _uiState.update { it.copy(continueWatching = continueItems) }
                }
            }
        }

        val prefsFlow = interestPreferencesStore?.preferences
            ?: MutableStateFlow(InterestPreferences())
        val followedFlow = followingStore?.followed
            ?: MutableStateFlow(emptyList<FollowedCreator>())

        viewModelScope.launch {
            combine(prefsFlow, followedFlow) { prefs, followed ->
                PersonalizationSnapshot(
                    interestIds = prefs.selectedInterestIds,
                    subtopicIds = prefs.selectedSubtopicIds,
                    creatorUrls = followed.map { it.url }
                )
            }
                .distinctUntilChanged()
                .collect {
                    loadDiscoverFeeds(forceRefresh = false)
                }
        }
    }

    fun refresh() {
        loadDiscoverFeeds(forceRefresh = true)
    }

    fun toggleSave(video: VideoSummary) {
        savedVideosStore?.toggleSaveSummary(video)
    }

    fun selectCategory(categoryId: String) {
        _uiState.update { it.copy(selectedCategoryId = categoryId) }
    }

    private fun loadDiscoverFeeds(forceRefresh: Boolean) {
        loadJob?.cancel()
        val generation = ++loadGeneration

        val preferences = interestPreferencesStore?.preferences?.value ?: InterestPreferences()
        val followedCreators = followingStore?.followed?.value.orEmpty()
        val watchHistory = watchHistoryStore?.entries?.value.orEmpty()
        val shelfPlans = DiscoverPersonalizationEngine.buildInterestShelfPlans(preferences)
        val categoryPills = DiscoverPersonalizationEngine.buildCategoryPills(preferences)
        val hasPreferencesConfigured =
            preferences.selectedInterestIds.isNotEmpty() || followedCreators.isNotEmpty()

        _uiState.update {
            it.copy(
                isLoading = !it.hasAnyContent,
                isRefreshing = it.hasAnyContent,
                hasPreferencesConfigured = hasPreferencesConfigured,
                categoryPills = categoryPills,
                errorMessage = null
            )
        }

        loadJob = viewModelScope.launch {
            val followedDeferred = async {
                fetchFollowedCreatorVideos(
                    creators = followedCreators.take(MAX_FOLLOWED_CHANNELS),
                    forceRefresh = forceRefresh
                )
            }
            val interestDeferred = async {
                fetchInterestShelves(
                    plans = shelfPlans,
                    forceRefresh = forceRefresh
                )
            }
            val trendingDeferred = async {
                fetchTrendingVideos(forceRefresh = forceRefresh)
            }

            val followedVideos = followedDeferred.await()
            val interestResults = interestDeferred.await()
            val (rawTrending, trendingFailureMessage) = trendingDeferred.await()

            if (generation != loadGeneration) return@launch

            val interestVideosById = interestResults.associate { (plan, videos) ->
                plan.interestId to videos
            }

            val hasPersonalizedVideos = followedVideos.isNotEmpty() ||
                interestVideosById.values.any { it.isNotEmpty() }

            val generalPool = if (rawTrending.isNotEmpty()) {
                rawTrending
            } else if (!hasPersonalizedVideos) {
                fetchQueryCached("popular documentary technology music", forceRefresh).first
            } else {
                emptyList()
            }

            val featured = DiscoverPersonalizationEngine.selectFeaturedVideos(
                followedVideos = followedVideos,
                interestVideosById = interestVideosById,
                generalVideos = generalPool,
                followedCreators = followedCreators,
                preferences = preferences,
                watchHistory = watchHistory,
                maxCount = MAX_FEATURED_VIDEOS
            )

            val seenKeys = mutableSetOf<String>()
            fun markSeen(video: VideoSummary) {
                val key = DiscoverPersonalizationEngine.canonicalKey(video)
                if (key.isNotBlank()) seenKeys.add(key)
            }
            fun dedupe(items: List<VideoSummary>): List<VideoSummary> {
                return items.filter { item ->
                    val key = DiscoverPersonalizationEngine.canonicalKey(item)
                    key.isNotBlank() && seenKeys.add(key)
                }
            }

            featured.forEach(::markSeen)

            val fromCreatorsShelf = dedupe(followedVideos).take(MAX_SHELF_ITEMS)

            val interestShelves = interestResults.mapNotNull { (plan, rawVideos) ->
                val deduped = dedupe(rawVideos).take(MAX_SHELF_ITEMS)
                if (deduped.isEmpty()) {
                    null
                } else {
                    DiscoverShelfUiModel(
                        id = "interest_${plan.interestId}",
                        title = plan.title,
                        subtitle = plan.subtitle,
                        videos = deduped,
                        seeAllQuery = plan.query
                    )
                }
            }

            val exploreVideos = dedupe(generalPool).take(MAX_SHELF_ITEMS)
            val continueWatching = extractContinueWatching(watchHistoryStore?.entries?.value.orEmpty())

            val allEmpty = featured.isEmpty() &&
                fromCreatorsShelf.isEmpty() &&
                interestShelves.isEmpty() &&
                exploreVideos.isEmpty() &&
                continueWatching.isEmpty()

            val errorMsg = if (allEmpty) {
                trendingFailureMessage ?: "Unable to load Discover videos right now."
            } else {
                null
            }

            if (generation != loadGeneration) return@launch

            _uiState.update {
                it.copy(
                    isLoading = false,
                    isRefreshing = false,
                    isPersonalized = hasPreferencesConfigured && hasPersonalizedVideos,
                    hasPreferencesConfigured = hasPreferencesConfigured,
                    categoryPills = categoryPills,
                    featuredVideos = featured,
                    fromYourCreators = fromCreatorsShelf,
                    interestShelves = interestShelves,
                    continueWatching = continueWatching,
                    exploreVideos = exploreVideos,
                    errorMessage = errorMsg
                )
            }
        }
    }

    private suspend fun fetchFollowedCreatorVideos(
        creators: List<FollowedCreator>,
        forceRefresh: Boolean
    ): List<VideoSummary> = coroutineScope {
        if (creators.isEmpty()) return@coroutineScope emptyList()

        val perCreatorLists = creators.map { creator ->
            async {
                channelFetchSemaphore.withPermit {
                    fetchChannelVideosCached(creator.url, forceRefresh)
                }
            }
        }.awaitAll()

        // Interleave uploads across creators so one channel does not dominate the shelf.
        val interleaved = mutableListOf<VideoSummary>()
        val seenKeys = mutableSetOf<String>()
        var round = 0
        while (round < MAX_UPLOADS_PER_CREATOR && interleaved.size < MAX_FOLLOWED_POOL) {
            var addedAny = false
            for (list in perCreatorLists) {
                val video = list.getOrNull(round) ?: continue
                addedAny = true
                val key = DiscoverPersonalizationEngine.canonicalKey(video)
                if (key.isNotBlank() && seenKeys.add(key)) {
                    interleaved.add(video)
                    if (interleaved.size >= MAX_FOLLOWED_POOL) break
                }
            }
            if (!addedAny) break
            round++
        }
        interleaved
    }

    private suspend fun fetchChannelVideosCached(
        channelUrl: String,
        forceRefresh: Boolean
    ): List<VideoSummary> {
        val now = System.currentTimeMillis()
        val cached = cacheMutex.withLock { channelCache[channelUrl] }
        if (!forceRefresh && cached != null && now - cached.fetchedAtMs < CHANNEL_CACHE_TTL_MS) {
            return cached.videos
        }

        return try {
            when (val result = repository.getChannelDetails(channelUrl)) {
                is ExtractorResult.Success -> {
                    val videos = result.data.videos
                        .filter { it.url.isNotBlank() && it.title.isNotBlank() }
                        .take(MAX_UPLOADS_PER_CREATOR)
                    cacheMutex.withLock {
                        channelCache[channelUrl] = CachedVideos(videos, now)
                    }
                    videos
                }
                is ExtractorResult.Failure -> {
                    // Keep previously cached uploads when a single channel fails extraction.
                    cached?.videos.orEmpty()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            cached?.videos.orEmpty()
        }
    }

    private suspend fun fetchInterestShelves(
        plans: List<InterestShelfPlan>,
        forceRefresh: Boolean
    ): List<Pair<InterestShelfPlan, List<VideoSummary>>> = coroutineScope {
        if (plans.isEmpty()) return@coroutineScope emptyList()

        plans.map { plan ->
            async {
                queryFetchSemaphore.withPermit {
                    val (videos, _) = fetchQueryCached(plan.query, forceRefresh)
                    plan to videos
                }
            }
        }.awaitAll()
    }

    private suspend fun fetchQueryCached(
        query: String,
        forceRefresh: Boolean
    ): Pair<List<VideoSummary>, String?> {
        val normalized = query.trim().lowercase()
        val now = System.currentTimeMillis()
        val cached = cacheMutex.withLock { queryCache[normalized] }
        if (!forceRefresh && cached != null && now - cached.fetchedAtMs < QUERY_CACHE_TTL_MS) {
            return cached.videos to null
        }

        return try {
            when (val result = repository.getExploreVideos(query)) {
                is ExtractorResult.Success -> {
                    val videos = result.data.filter { it.url.isNotBlank() && it.title.isNotBlank() }
                    cacheMutex.withLock {
                        queryCache[normalized] = CachedVideos(videos, now)
                    }
                    videos to null
                }
                is ExtractorResult.Failure -> {
                    // Preserve cached results on transient failure; isolate from other shelves.
                    (cached?.videos.orEmpty()) to result.error.message
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            (cached?.videos.orEmpty()) to e.message
        }
    }

    private suspend fun fetchTrendingVideos(
        forceRefresh: Boolean
    ): Pair<List<VideoSummary>, String?> {
        val now = System.currentTimeMillis()
        val cached = cacheMutex.withLock { trendingCache }
        if (!forceRefresh && cached != null && now - cached.fetchedAtMs < QUERY_CACHE_TTL_MS) {
            return cached.videos to null
        }

        return try {
            when (val result = repository.getTrendingVideos()) {
                is ExtractorResult.Success -> {
                    val videos = result.data.filter { it.url.isNotBlank() && it.title.isNotBlank() }
                    cacheMutex.withLock {
                        trendingCache = CachedVideos(videos, now)
                    }
                    videos to null
                }
                is ExtractorResult.Failure -> {
                    (cached?.videos.orEmpty()) to result.error.message
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            (cached?.videos.orEmpty()) to e.message
        }
    }

    private fun extractContinueWatching(entries: List<WatchHistoryEntry>): List<WatchHistoryEntry> {
        return entries
            .filter { it.isUnfinishedForContinueWatching }
            .take(MAX_CONTINUE_WATCHING_ITEMS)
    }

    class Factory(
        private val repository: ExtractorRepository,
        private val savedVideosStore: SavedVideosStore? = null,
        private val interestPreferencesStore: InterestPreferencesStore? = null,
        private val followingStore: FollowingStore? = null,
        private val watchHistoryStore: WatchHistoryStore? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DiscoverViewModel(
                repository = repository,
                savedVideosStore = savedVideosStore,
                interestPreferencesStore = interestPreferencesStore,
                followingStore = followingStore,
                watchHistoryStore = watchHistoryStore
            ) as T
        }
    }

    companion object {
        private const val MAX_CONCURRENT_CHANNEL_FETCHES = 3
        private const val MAX_CONCURRENT_QUERY_FETCHES = 3
        private const val MAX_FOLLOWED_CHANNELS = 8
        private const val MAX_UPLOADS_PER_CREATOR = 5
        private const val MAX_FOLLOWED_POOL = 24
        private const val MAX_FEATURED_VIDEOS = 5
        private const val MAX_SHELF_ITEMS = 14
        private const val MAX_CONTINUE_WATCHING_ITEMS = 8
        private const val QUERY_CACHE_TTL_MS = 10 * 60 * 1000L
        private const val CHANNEL_CACHE_TTL_MS = 15 * 60 * 1000L
    }
}
