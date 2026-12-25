package com.jeizi.youprem.feature.discover

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jeizi.youprem.BuildConfig
import com.jeizi.youprem.data.local.FollowingStore
import com.jeizi.youprem.data.local.InterestPreferences
import com.jeizi.youprem.data.local.InterestPreferencesStore
import com.jeizi.youprem.data.local.SavedVideosStore
import com.jeizi.youprem.data.local.SearchHistoryStore
import com.jeizi.youprem.data.local.WatchHistoryEntry
import com.jeizi.youprem.data.local.WatchHistoryStore
import com.jeizi.youprem.data.model.ExtractorResult
import com.jeizi.youprem.data.model.FollowedCreator
import com.jeizi.youprem.data.model.InterestCatalog
import com.jeizi.youprem.data.model.VideoSummary
import com.jeizi.youprem.data.repository.ExtractorRepository
import com.jeizi.youprem.feature.trending.TrendingRepository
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import org.schabi.newpipe.extractor.Page

/**
 * Local-first personalized Discover pipeline with:
 * - Phase 5A: In-place interest filtering + intelligent manual refresh + race safety
 * - Phase 5B: Watch-history-aware deterministic recommendation ranking & creator diversity
 * - Phase 5C: Independent per-shelf progressive pagination (6 initial + real NewPipe continuation pages)
 */
class DiscoverViewModel(
    private val repository: ExtractorRepository,
    private val savedVideosStore: SavedVideosStore? = null,
    private val interestPreferencesStore: InterestPreferencesStore? = null,
    private val followingStore: FollowingStore? = null,
    private val watchHistoryStore: WatchHistoryStore? = null,
    private val searchHistoryStore: SearchHistoryStore? = null,
    private val trendingRepository: TrendingRepository = TrendingRepository(repository)
) : ViewModel() {

    private data class CachedVideos(
        val videos: List<VideoSummary>,
        val nextPage: Page?,
        val fetchedAtMs: Long
    )

    private data class PersonalizationSnapshot(
        val interestIds: Set<String>,
        val subtopicIds: Set<String>,
        val customTopicsByInterest: Map<String, List<String>>,
        val creatorUrls: List<String>
    )

    private data class ShelfPagingState(
        val shelfId: String,
        val query: String,
        val loadedVideos: List<VideoSummary>,
        val visibleCount: Int = INITIAL_SHELF_BATCH,
        val nextPage: Page? = null,
        val isLoadingMore: Boolean = false,
        val loadMoreError: Boolean = false
    ) {
        val hasMore: Boolean
            get() = loadedVideos.size > visibleCount || nextPage != null
    }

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

    // In-memory category-provenance pools + independent per-shelf pagination states.
    private var cachedFollowedVideos: List<VideoSummary> = emptyList()
    private val cachedInterestVideos = mutableMapOf<String, List<VideoSummary>>()
    private val cachedInterestNextPage = mutableMapOf<String, Page?>()
    private val cachedSubtopicShelves = mutableMapOf<String, List<DiscoverShelfUiModel>>()
    private val shelfPagingStates = mutableMapOf<String, ShelfPagingState>()
    private var cachedGeneralVideos: List<VideoSummary> = emptyList()
    private val recentlyFeaturedKeys = ArrayDeque<String>()
    private var lastHeroIds: List<String> = emptyList()
    private var lastRefreshWasForced: Boolean = false

    private val channelFetchSemaphore = Semaphore(MAX_CONCURRENT_CHANNEL_FETCHES)
    private val favoriteFetchSemaphore = Semaphore(MAX_CONCURRENT_FAVORITE_FETCHES)
    private val queryFetchSemaphore = Semaphore(MAX_CONCURRENT_QUERY_FETCHES)
    private val favoriteVisibleCounts = mutableMapOf<String, Int>()
    private val favoriteLoadingUrls = mutableSetOf<String>()
    private val favoriteErrors = mutableMapOf<String, String>()
    private val favoriteJobs = mutableMapOf<String, Job>()

    private var feedLoadJob: Job? = null
    private var filterLoadJob: Job? = null
    private var watchActivityJob: Job? = null
    private var searchActivityJob: Job? = null
    private val shelfMoreJobs = mutableMapOf<String, Job>()
    private var loadGeneration: Long = 0L
    private var filterGeneration: Long = 0L
    private var watchActivityGeneration: Long = 0L
    private var searchActivityGeneration: Long = 0L
    private val activityFetchSemaphore = Semaphore(2)
    private val watchActivityCache = mutableMapOf<String, List<VideoSummary>>()
    private val searchActivityCache = mutableMapOf<String, List<VideoSummary>>()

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
        val watchFlow = watchHistoryStore?.entries
            ?: MutableStateFlow(emptyList<WatchHistoryEntry>())
        val searchFlow = searchHistoryStore?.recentQueries
            ?: MutableStateFlow(emptyList<String>())

        // Observe watch history + activity preference independently.
        viewModelScope.launch {
            combine(
                watchFlow,
                prefsFlow.map { it.useActivityForRecommendations }.distinctUntilChanged()
            ) { entries, enabled -> entries to enabled }
                .collect { (entries, enabled) ->
                    if (!enabled || entries.isEmpty()) {
                        watchActivityJob?.cancel()
                        watchActivityGeneration++
                        watchActivityCache.clear()
                        _uiState.update { it.copy(becauseYouWatched = emptyList()) }
                    } else {
                        refreshWatchActivityRecommendations(entries)
                    }
                }
        }

        // Observe submitted search history + activity preference independently.
        viewModelScope.launch {
            combine(
                searchFlow,
                prefsFlow.map { it.useActivityForRecommendations }.distinctUntilChanged()
            ) { queries, enabled -> queries to enabled }
                .collect { (queries, enabled) ->
                    if (!enabled || queries.isEmpty()) {
                        searchActivityJob?.cancel()
                        searchActivityGeneration++
                        searchActivityCache.clear()
                        _uiState.update { it.copy(inspiredBySearches = emptyList()) }
                    } else {
                        refreshSearchActivityRecommendations(queries)
                    }
                }
        }

        val followedFlow = followingStore?.followed
            ?: MutableStateFlow(emptyList<FollowedCreator>())
        val pinnedUrlsFlow = followingStore?.pinnedUrls
            ?: MutableStateFlow(emptyList<String>())

        // Observe pinned creators independently so pinning/unpinning updates
        // Your Favorites reactively without clearing unrelated Discover caches.
        viewModelScope.launch {
            combine(followedFlow, pinnedUrlsFlow) { followed, pinnedUrls ->
                val byUrl = followed.associateBy { it.url }
                pinnedUrls.mapNotNull { byUrl[it] }.take(FollowingStore.MAX_PINNED_CREATORS)
            }
                .distinctUntilChanged()
                .collect { pinnedCreators ->
                    syncFavoriteCreatorShelves(pinnedCreators, forceRefresh = false)
                }
        }

        viewModelScope.launch {
            combine(prefsFlow, followedFlow) { prefs, followed ->
                PersonalizationSnapshot(
                    interestIds = prefs.selectedInterestIds,
                    subtopicIds = prefs.selectedSubtopicIds,
                    customTopicsByInterest = prefs.customTopicsByInterest,
                    creatorUrls = followed.map { it.url }
                )
            }
                .distinctUntilChanged()
                .collect { snapshot ->
                    val staleInterestKeys = cachedInterestVideos.keys.filterNot { it in snapshot.interestIds }
                    staleInterestKeys.forEach { key ->
                        cachedInterestVideos.remove(key)
                        cachedInterestNextPage.remove(key)
                        cachedSubtopicShelves.remove(key)
                        shelfPagingStates.keys.filter { it.contains(key) }.toList().forEach {
                            shelfPagingStates.remove(it)
                            shelfMoreJobs.remove(it)?.cancel()
                        }
                    }

                    // Ensure updated custom topics/subtopics rebuild shelf paging cleanly.
                    snapshot.interestIds.forEach { interestId ->
                        shelfPagingStates.remove("interest_$interestId")
                    }

                    val currentFilter = _uiState.value.activeFilter
                    if (currentFilter is DiscoverFilter.Interest &&
                        snapshot.interestIds.isNotEmpty() &&
                        currentFilter.interestId !in snapshot.interestIds
                    ) {
                        _uiState.update { it.copy(activeFilter = DiscoverFilter.ForYou) }
                    }

                    loadForYouFeed(forceRefresh = false)
                }
        }
    }

    fun selectFilter(filter: DiscoverFilter) {
        if (filter == _uiState.value.activeFilter) return
        filterLoadJob?.cancel()
        val generation = ++filterGeneration

        _uiState.update {
            it.copy(
                activeFilter = filter,
                refreshErrorMessage = null,
                emptyFilterMessage = null
            )
        }

        when (filter) {
            is DiscoverFilter.ForYou -> {
                _uiState.update { it.copy(isFilterLoading = false) }
                emitForYouState()
            }
            is DiscoverFilter.Interest -> {
                val cached = cachedInterestVideos[filter.interestId].orEmpty()
                if (cached.isNotEmpty()) {
                    emitInterestState(filter.interestId, isLoading = false, errorMessage = null)
                } else {
                    _uiState.update {
                        it.copy(
                            isFilterLoading = true,
                            heroEyebrowLabel = eyebrowForInterest(filter.interestId),
                            featuredVideos = emptyList(),
                            fromYourCreators = emptyList(),
                            interestShelves = emptyList(),
                            trendingVideos = emptyList(),
                            emptyFilterMessage = null
                        )
                    }
                    loadSingleInterest(filter.interestId, forceRefresh = false, generation = generation)
                }
            }
        }
    }

    fun refresh() {
        recordRecentlyFeatured(_uiState.value.featuredVideos)
        lastRefreshWasForced = true
        shelfMoreJobs.values.forEach { it.cancel() }
        shelfMoreJobs.clear()

        when (val filter = _uiState.value.activeFilter) {
            is DiscoverFilter.ForYou -> {
                val pinnedUrls = followingStore?.pinnedUrls?.value.orEmpty()
                val followedByUrl = followingStore?.followed?.value.orEmpty().associateBy { it.url }
                val pinned = pinnedUrls.mapNotNull { followedByUrl[it] }
                if (pinned.isNotEmpty()) {
                    syncFavoriteCreatorShelves(pinned, forceRefresh = true)
                }
                loadForYouFeed(forceRefresh = true)
            }
            is DiscoverFilter.Interest -> {
                filterLoadJob?.cancel()
                val generation = ++filterGeneration
                shelfPagingStates.keys.filter { it.contains(filter.interestId) }.toList().forEach {
                    shelfPagingStates.remove(it)
                }
                _uiState.update { it.copy(isRefreshing = true, refreshErrorMessage = null) }
                loadSingleInterest(filter.interestId, forceRefresh = true, generation = generation)
            }
        }
    }

    /**
     * Phase 5C incremental per-shelf pagination.
     * Reveals +6 already-fetched videos immediately when available; otherwise fetches
     * the real next NewPipeExtractor continuation page and appends deduplicated results.
     */
    fun loadMoreForShelf(shelfId: String) {
        val paging = shelfPagingStates[shelfId] ?: return
        if (paging.isLoadingMore) return

        if (paging.loadedVideos.size > paging.visibleCount) {
            val nextVisible = (paging.visibleCount + SHELF_EXPAND_STEP)
                .coerceAtMost(paging.loadedVideos.size)
            shelfPagingStates[shelfId] = paging.copy(
                visibleCount = nextVisible,
                loadMoreError = false
            )
            reEmitActiveFilter()
            return
        }

        val nextPage = paging.nextPage ?: return
        val requestGeneration = loadGeneration

        shelfPagingStates[shelfId] = paging.copy(isLoadingMore = true, loadMoreError = false)
        reEmitActiveFilter()

        shelfMoreJobs[shelfId]?.cancel()
        shelfMoreJobs[shelfId] = viewModelScope.launch {
            val result = try {
                queryFetchSemaphore.withPermit {
                    repository.getMoreSearchVideos(paging.query, nextPage)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(
                    com.jeizi.youprem.data.repository.ExtractorErrorMapper.map(e)
                )
            }

            if (requestGeneration != loadGeneration) return@launch
            val current = shelfPagingStates[shelfId] ?: return@launch

            when (result) {
                is ExtractorResult.Success -> {
                    val (newItems, newNextPage) = result.data
                    val existingKeys = current.loadedVideos.mapTo(mutableSetOf()) {
                        DiscoverPersonalizationEngine.canonicalKey(it)
                    }
                    val uniqueNew = newItems.filter { item ->
                        val key = DiscoverPersonalizationEngine.canonicalKey(item)
                        key.isNotBlank() && existingKeys.add(key)
                    }
                    val appended = current.loadedVideos + uniqueNew
                    val nextVisible = if (uniqueNew.isNotEmpty()) {
                        (current.visibleCount + SHELF_EXPAND_STEP).coerceAtMost(appended.size)
                    } else {
                        current.visibleCount
                    }
                    shelfPagingStates[shelfId] = current.copy(
                        loadedVideos = appended,
                        visibleCount = nextVisible,
                        nextPage = newNextPage,
                        isLoadingMore = false,
                        loadMoreError = false
                    )
                }
                is ExtractorResult.Failure -> {
                    shelfPagingStates[shelfId] = current.copy(
                        isLoadingMore = false,
                        loadMoreError = true
                    )
                }
            }
            reEmitActiveFilter()
        }
    }

    fun toggleSave(video: VideoSummary) {
        savedVideosStore?.toggleSaveSummary(video)
    }

    fun loadMoreForFavoriteCreator(channelUrl: String) {
        val currentVisible = favoriteVisibleCounts[channelUrl] ?: INITIAL_FAVORITE_BATCH
        favoriteVisibleCounts[channelUrl] = currentVisible + FAVORITE_EXPAND_STEP
        emitFavoriteShelves()
    }

    fun retryFavoriteCreator(channelUrl: String) {
        val followed = followingStore?.followed?.value.orEmpty()
        val creator = followed.firstOrNull { it.url == channelUrl } ?: return
        favoriteErrors.remove(channelUrl)
        fetchFavoriteCreatorUploads(creator, forceRefresh = true)
    }

    private fun syncFavoriteCreatorShelves(
        pinnedCreators: List<FollowedCreator>,
        forceRefresh: Boolean
    ) {
        val validUrls = pinnedCreators.mapTo(mutableSetOf()) { it.url }
        favoriteJobs.keys.filterNot { it in validUrls }.toList().forEach {
            favoriteJobs.remove(it)?.cancel()
            favoriteLoadingUrls.remove(it)
            favoriteErrors.remove(it)
        }
        emitFavoriteShelves()
        pinnedCreators.forEach { creator ->
            val cached = channelCache[creator.url]
            val now = System.currentTimeMillis()
            val isFresh = cached != null && now - cached.fetchedAtMs < CHANNEL_CACHE_TTL_MS
            if (forceRefresh || !isFresh) {
                fetchFavoriteCreatorUploads(creator, forceRefresh = forceRefresh)
            }
        }
    }

    private fun fetchFavoriteCreatorUploads(
        creator: FollowedCreator,
        forceRefresh: Boolean
    ) {
        val url = creator.url
        if (url in favoriteLoadingUrls && !forceRefresh) return
        favoriteJobs[url]?.cancel()
        favoriteLoadingUrls.add(url)
        favoriteErrors.remove(url)
        emitFavoriteShelves()

        favoriteJobs[url] = viewModelScope.launch {
            val now = System.currentTimeMillis()
            val existingCache = cacheMutex.withLock { channelCache[url] }
            try {
                favoriteFetchSemaphore.withPermit {
                    when (val result = repository.getChannelDetails(url)) {
                        is ExtractorResult.Success -> {
                            val videos = result.data.videos
                                .filter { !it.isLive && it.url.isNotBlank() && it.title.isNotBlank() }
                                .distinctBy { DiscoverPersonalizationEngine.canonicalKey(it) }
                            cacheMutex.withLock {
                                channelCache[url] = CachedVideos(videos, result.data.nextVideosPage, now)
                            }
                            favoriteErrors.remove(url)
                        }
                        is ExtractorResult.Failure -> {
                            if (existingCache == null || existingCache.videos.isEmpty()) {
                                favoriteErrors[url] = result.error.message
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (existingCache == null || existingCache.videos.isEmpty()) {
                    favoriteErrors[url] = e.message ?: "Unable to load uploads."
                }
            } finally {
                favoriteLoadingUrls.remove(url)
                emitFavoriteShelves()
            }
        }
    }

    private fun emitFavoriteShelves() {
        val followedByUrl = followingStore?.followed?.value.orEmpty().associateBy { it.url }
        val pinnedUrls = followingStore?.pinnedUrls?.value.orEmpty()
        val shelves = pinnedUrls.mapNotNull { url ->
            val creator = followedByUrl[url] ?: return@mapNotNull null
            val allVideos = channelCache[url]?.videos.orEmpty()
            val visibleCount = favoriteVisibleCounts[url] ?: INITIAL_FAVORITE_BATCH
            val visibleVideos = allVideos.take(visibleCount)
            FavoriteCreatorShelfUiModel(
                creator = creator,
                videos = visibleVideos,
                isLoading = url in favoriteLoadingUrls && allVideos.isEmpty(),
                isLoadingMore = false,
                hasMore = allVideos.size > visibleCount,
                errorMessage = if (allVideos.isEmpty()) favoriteErrors[url] else null
            )
        }
        _uiState.update { it.copy(favoriteCreatorShelves = shelves) }
    }

    private fun reEmitActiveFilter() {
        when (val filter = _uiState.value.activeFilter) {
            is DiscoverFilter.ForYou -> emitForYouState()
            is DiscoverFilter.Interest -> emitInterestState(filter.interestId, isLoading = false, errorMessage = null)
        }
    }

    private fun loadForYouFeed(forceRefresh: Boolean) {
        feedLoadJob?.cancel()
        val generation = ++loadGeneration

        val preferences = interestPreferencesStore?.preferences?.value ?: InterestPreferences()
        val followedCreators = followingStore?.followed?.value.orEmpty()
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
                errorMessage = null,
                refreshErrorMessage = null
            )
        }

        feedLoadJob = viewModelScope.launch {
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

            cachedFollowedVideos = followedVideos
            interestResults.forEach { (plan, cached) ->
                if (cached.videos.isNotEmpty()) {
                    cachedInterestVideos[plan.interestId] = cached.videos
                    cachedInterestNextPage[plan.interestId] = cached.nextPage
                    val shelfId = "interest_${plan.interestId}"
                    if (forceRefresh || !shelfPagingStates.containsKey(shelfId)) {
                        val ranked = DiscoverPersonalizationEngine.rankCandidates(
                            candidates = cached.videos,
                            followedCreators = followedCreators,
                            preferences = preferences,
                            watchHistory = watchHistoryStore?.entries?.value.orEmpty(),
                            matchesSelectedInterest = true
                        )
                        shelfPagingStates[shelfId] = ShelfPagingState(
                            shelfId = shelfId,
                            query = plan.query,
                            loadedVideos = ranked,
                            visibleCount = INITIAL_SHELF_BATCH,
                            nextPage = cached.nextPage
                        )
                    }
                }
            }

            val hasPersonalizedVideos = followedVideos.isNotEmpty() ||
                cachedInterestVideos.values.any { it.isNotEmpty() }

            cachedGeneralVideos = if (rawTrending.isNotEmpty()) {
                rawTrending
            } else if (!hasPersonalizedVideos) {
                fetchQueryCached("popular documentary technology music", forceRefresh).first.videos
            } else {
                cachedGeneralVideos
            }

            val activeFilter = _uiState.value.activeFilter
            if (activeFilter is DiscoverFilter.ForYou) {
                emitForYouState(errorFallback = trendingFailureMessage)
            } else if (activeFilter is DiscoverFilter.Interest) {
                val hasMatching = cachedInterestVideos[activeFilter.interestId].orEmpty().isNotEmpty()
                if (hasMatching) {
                    emitInterestState(activeFilter.interestId, isLoading = false, errorMessage = null)
                } else {
                    _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
                }
            }
        }
    }

    private fun loadSingleInterest(
        interestId: String,
        forceRefresh: Boolean,
        generation: Long
    ) {
        val preferences = interestPreferencesStore?.preferences?.value ?: InterestPreferences()
        val followedCreators = followingStore?.followed?.value.orEmpty()
        val watchHistory = watchHistoryStore?.entries?.value.orEmpty()
        val category = InterestCatalog.byId(interestId)
        val fallbackPill = DISCOVER_CATEGORIES.firstOrNull { it.id == interestId }
        val primaryQuery = if (category != null) {
            val selectedSubs = category.subtopics.filter { it.id in preferences.selectedSubtopicIds }
            if (selectedSubs.isNotEmpty()) {
                "${category.label} ${selectedSubs.take(2).joinToString(" ") { it.label }}"
            } else {
                "${category.label} videos reviews"
            }
        } else {
            fallbackPill?.searchQuery ?: "$interestId videos"
        }

        val subtopicTargets = category?.subtopics
            ?.filter { it.id in preferences.selectedSubtopicIds }
            ?.take(2)
            .orEmpty()

        filterLoadJob = viewModelScope.launch {
            val primaryDeferred = async {
                queryFetchSemaphore.withPermit {
                    fetchQueryCached(primaryQuery, forceRefresh)
                }
            }
            val subDeferreds = subtopicTargets.map { sub ->
                async {
                    queryFetchSemaphore.withPermit {
                        sub to fetchQueryCached("${category?.label.orEmpty()} ${sub.label}", forceRefresh).first
                    }
                }
            }

            val (primaryCached, primaryError) = primaryDeferred.await()
            val subResults = subDeferreds.awaitAll()

            if (generation != filterGeneration) return@launch
            if (_uiState.value.activeFilter != DiscoverFilter.Interest(interestId)) return@launch

            if (primaryCached.videos.isNotEmpty()) {
                cachedInterestVideos[interestId] = primaryCached.videos
                cachedInterestNextPage[interestId] = primaryCached.nextPage
                val primaryShelfId = "filtered_primary_$interestId"
                val rankedPrimary = DiscoverPersonalizationEngine.rankCandidates(
                    candidates = primaryCached.videos,
                    followedCreators = followedCreators,
                    preferences = preferences,
                    watchHistory = watchHistory,
                    matchesSelectedInterest = true
                )
                shelfPagingStates[primaryShelfId] = ShelfPagingState(
                    shelfId = primaryShelfId,
                    query = primaryQuery,
                    loadedVideos = rankedPrimary,
                    visibleCount = INITIAL_SHELF_BATCH,
                    nextPage = primaryCached.nextPage
                )
            }

            val subShelves = subResults.mapNotNull { (sub, cached) ->
                if (cached.videos.isEmpty()) {
                    null
                } else {
                    val subShelfId = "sub_${interestId}_${sub.id}"
                    val rankedSub = DiscoverPersonalizationEngine.rankCandidates(
                        candidates = cached.videos,
                        followedCreators = followedCreators,
                        preferences = preferences,
                        watchHistory = watchHistory,
                        matchesSelectedInterest = true
                    )
                    shelfPagingStates[subShelfId] = ShelfPagingState(
                        shelfId = subShelfId,
                        query = "${category?.label.orEmpty()} ${sub.label}",
                        loadedVideos = rankedSub,
                        visibleCount = INITIAL_SHELF_BATCH,
                        nextPage = cached.nextPage
                    )
                    DiscoverShelfUiModel(
                        id = subShelfId,
                        title = "${category?.label.orEmpty()} · ${sub.label}",
                        videos = rankedSub.take(INITIAL_SHELF_BATCH),
                        seeAllQuery = "${category?.label.orEmpty()} ${sub.label}",
                        hasMore = rankedSub.size > INITIAL_SHELF_BATCH || cached.nextPage != null
                    )
                }
            }
            if (subShelves.isNotEmpty()) {
                cachedSubtopicShelves[interestId] = subShelves
            }

            emitInterestState(
                interestId = interestId,
                isLoading = false,
                errorMessage = if (cachedInterestVideos[interestId].isNullOrEmpty()) primaryError else null
            )
        }
    }

    private fun emitForYouState(errorFallback: String? = null) {
        val preferences = interestPreferencesStore?.preferences?.value ?: InterestPreferences()
        val followedCreators = followingStore?.followed?.value.orEmpty()
        val watchHistory = watchHistoryStore?.entries?.value.orEmpty()
        val shelfPlans = DiscoverPersonalizationEngine.buildInterestShelfPlans(preferences)
        val categoryPills = DiscoverPersonalizationEngine.buildCategoryPills(preferences)
        val hasPreferencesConfigured =
            preferences.selectedInterestIds.isNotEmpty() || followedCreators.isNotEmpty()

        val interestVideosById = shelfPlans.associate { plan ->
            plan.interestId to cachedInterestVideos[plan.interestId].orEmpty()
        }
        val hasPersonalizedVideos = cachedFollowedVideos.isNotEmpty() ||
            interestVideosById.values.any { it.isNotEmpty() }

        val featured = DiscoverPersonalizationEngine.selectFeaturedVideos(
            followedVideos = cachedFollowedVideos,
            interestVideosById = interestVideosById,
            generalVideos = cachedGeneralVideos,
            followedCreators = followedCreators,
            preferences = preferences,
            watchHistory = watchHistory,
            recentlyFeaturedIds = recentlyFeaturedKeys.toSet(),
            maxCount = MAX_FEATURED_VIDEOS
        )
        val totalCandidateCount = cachedFollowedVideos.size +
            interestVideosById.values.sumOf { it.size } +
            cachedGeneralVideos.size
        logHeroSelectionDebug(
            filterLabel = "ForYou",
            candidateCount = totalCandidateCount,
            selected = featured
        )
        recordRecentlyFeatured(featured)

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
        val rankedCreators = DiscoverPersonalizationEngine.rankCandidates(
            candidates = cachedFollowedVideos,
            followedCreators = followedCreators,
            preferences = preferences,
            watchHistory = watchHistory,
            matchesSelectedInterest = false
        )
        val fromCreatorsShelf = dedupe(rankedCreators).take(INITIAL_SHELF_BATCH)

        val interestShelves = shelfPlans.mapNotNull { plan ->
            val shelfId = "interest_${plan.interestId}"
            val paging = shelfPagingStates[shelfId]
            val pool = paging?.loadedVideos ?: DiscoverPersonalizationEngine.rankCandidates(
                candidates = interestVideosById[plan.interestId].orEmpty(),
                followedCreators = followedCreators,
                preferences = preferences,
                watchHistory = watchHistory,
                matchesSelectedInterest = true
            )
            val deduped = dedupe(pool)
            val visibleCount = paging?.visibleCount ?: INITIAL_SHELF_BATCH
            val visibleVideos = deduped.take(visibleCount)
            if (visibleVideos.isEmpty()) {
                null
            } else {
                DiscoverShelfUiModel(
                    id = shelfId,
                    title = plan.title,
                    subtitle = plan.subtitle,
                    videos = visibleVideos,
                    seeAllQuery = plan.query,
                    hasMore = deduped.size > visibleCount || paging?.nextPage != null,
                    isLoadingMore = paging?.isLoadingMore == true,
                    loadMoreError = paging?.loadMoreError == true
                )
            }
        }

        // Trending Now uses category-specific trending feeds directly (not personalized
        // ranking) so it remains distinct from For You. Deduplicate only within this shelf.
        val trendingVideos = cachedGeneralVideos
            .filter { !it.isLive && it.url.isNotBlank() && it.title.isNotBlank() }
            .distinctBy { DiscoverPersonalizationEngine.canonicalKey(it) }
            .take(INITIAL_SHELF_BATCH)
        val continueWatching = extractContinueWatching(watchHistory)

        val allEmpty = featured.isEmpty() &&
            fromCreatorsShelf.isEmpty() &&
            interestShelves.isEmpty() &&
            trendingVideos.isEmpty() &&
            continueWatching.isEmpty()

        val isPersonalized = hasPreferencesConfigured && hasPersonalizedVideos

        _uiState.update {
            it.copy(
                isLoading = false,
                isRefreshing = false,
                isFilterLoading = false,
                isPersonalized = isPersonalized,
                hasPreferencesConfigured = hasPreferencesConfigured,
                categoryPills = categoryPills,
                heroEyebrowLabel = if (isPersonalized) "FEATURED FOR YOU" else "FEATURED",
                featuredVideos = featured,
                fromYourCreators = fromCreatorsShelf,
                interestShelves = interestShelves,
                continueWatching = continueWatching,
                trendingVideos = trendingVideos,
                errorMessage = if (allEmpty) errorFallback ?: "Unable to load Discover videos right now." else null,
                refreshErrorMessage = if (!allEmpty) errorFallback else null,
                emptyFilterMessage = null
            )
        }
    }

    private fun emitInterestState(
        interestId: String,
        isLoading: Boolean,
        errorMessage: String?
    ) {
        val preferences = interestPreferencesStore?.preferences?.value ?: InterestPreferences()
        val followedCreators = followingStore?.followed?.value.orEmpty()
        val watchHistory = watchHistoryStore?.entries?.value.orEmpty()
        val label = InterestCatalog.byId(interestId)?.label
            ?: DISCOVER_CATEGORIES.firstOrNull { it.id == interestId }?.label
            ?: interestId.replaceFirstChar { it.uppercase() }

        val primaryShelfId = "filtered_primary_$interestId"
        val primaryPaging = shelfPagingStates[primaryShelfId]
        val pool = primaryPaging?.loadedVideos ?: DiscoverPersonalizationEngine.rankCandidates(
            candidates = cachedInterestVideos[interestId].orEmpty(),
            followedCreators = followedCreators,
            preferences = preferences,
            watchHistory = watchHistory,
            matchesSelectedInterest = true
        )

        if (primaryPaging == null && pool.isNotEmpty()) {
            shelfPagingStates[primaryShelfId] = ShelfPagingState(
                shelfId = primaryShelfId,
                query = "$label videos",
                loadedVideos = pool,
                visibleCount = INITIAL_SHELF_BATCH,
                nextPage = cachedInterestNextPage[interestId]
            )
        }

        val seenKeys = mutableSetOf<String>()
        fun dedupe(items: List<VideoSummary>): List<VideoSummary> = items.filter { video ->
            val key = DiscoverPersonalizationEngine.canonicalKey(video)
            key.isNotBlank() && seenKeys.add(key)
        }

        val featured = DiscoverPersonalizationEngine.selectFeaturedVideos(
            followedVideos = emptyList(),
            interestVideosById = mapOf(interestId to pool),
            generalVideos = emptyList(),
            followedCreators = followedCreators,
            preferences = preferences,
            watchHistory = watchHistory,
            recentlyFeaturedIds = recentlyFeaturedKeys.toSet(),
            maxCount = MAX_FEATURED_VIDEOS
        )
        if (featured.isNotEmpty()) {
            logHeroSelectionDebug(
                filterLabel = "Interest:$interestId",
                candidateCount = pool.size,
                selected = featured
            )
            recordRecentlyFeatured(featured)
        }
        val featuredKeys = featured.mapTo(mutableSetOf()) { DiscoverPersonalizationEngine.canonicalKey(it) }
        seenKeys.addAll(featuredKeys)
        val dedupedPrimary = dedupe(pool)
        val activePrimaryPaging = shelfPagingStates[primaryShelfId]
        val primaryVisibleCount = activePrimaryPaging?.visibleCount ?: INITIAL_SHELF_BATCH
        val primaryShelfVideos = dedupedPrimary.take(primaryVisibleCount)

        val shelves = buildList {
            if (primaryShelfVideos.isNotEmpty()) {
                add(
                    DiscoverShelfUiModel(
                        id = primaryShelfId,
                        title = "$label Picks",
                        videos = primaryShelfVideos,
                        seeAllQuery = "$label videos",
                        hasMore = dedupedPrimary.size > primaryVisibleCount || activePrimaryPaging?.nextPage != null,
                        isLoadingMore = activePrimaryPaging?.isLoadingMore == true,
                        loadMoreError = activePrimaryPaging?.loadMoreError == true
                    )
                )
            }
            cachedSubtopicShelves[interestId].orEmpty().forEach { subShelf ->
                val subPaging = shelfPagingStates[subShelf.id]
                val dedupedSub = dedupe(subPaging?.loadedVideos ?: subShelf.videos)
                val subVisibleCount = subPaging?.visibleCount ?: INITIAL_SHELF_BATCH
                val visibleSub = dedupedSub.take(subVisibleCount)
                if (visibleSub.isNotEmpty()) {
                    add(
                        subShelf.copy(
                            videos = visibleSub,
                            hasMore = dedupedSub.size > subVisibleCount || subPaging?.nextPage != null,
                            isLoadingMore = subPaging?.isLoadingMore == true,
                            loadMoreError = subPaging?.loadMoreError == true
                        )
                    )
                }
            }
        }

        val hasContent = featured.isNotEmpty() || shelves.isNotEmpty()

        _uiState.update {
            it.copy(
                isLoading = false,
                isRefreshing = false,
                isFilterLoading = isLoading,
                heroEyebrowLabel = eyebrowForInterest(interestId),
                featuredVideos = featured,
                fromYourCreators = emptyList(),
                interestShelves = shelves,
                trendingVideos = emptyList(),
                refreshErrorMessage = if (hasContent) errorMessage else null,
                emptyFilterMessage = when {
                    isLoading || hasContent -> null
                    errorMessage != null -> errorMessage
                    else -> "No $label videos available right now."
                }
            )
        }
    }

    private fun eyebrowForInterest(interestId: String): String {
        val label = InterestCatalog.byId(interestId)?.label
            ?: DISCOVER_CATEGORIES.firstOrNull { it.id == interestId }?.label
            ?: interestId
        return "${label.uppercase()} PICK"
    }

    private fun recordRecentlyFeatured(videos: List<VideoSummary>) {
        videos.forEach { video ->
            val key = DiscoverPersonalizationEngine.canonicalKey(video)
            if (key.isNotBlank()) {
                recentlyFeaturedKeys.remove(key)
                recentlyFeaturedKeys.addLast(key)
            }
        }
        while (recentlyFeaturedKeys.size > MAX_RECENTLY_FEATURED_HISTORY) {
            recentlyFeaturedKeys.removeFirst()
        }
    }

    private fun logHeroSelectionDebug(
        filterLabel: String,
        candidateCount: Int,
        selected: List<VideoSummary>
    ) {
        val newIds = selected.map { DiscoverPersonalizationEngine.canonicalKey(it) }
        val changed = newIds != lastHeroIds
        val reason = when {
            candidateCount <= selected.size -> "pool_exhausted_no_alternatives"
            !changed -> "same_top_candidates_after_penalty"
            else -> "rotated"
        }
        if (BuildConfig.DEBUG) {
            Log.d(
                "YouPremDiscover",
                "heroSelection filter=$filterLabel candidates=$candidateCount " +
                    "recentPenaltyCount=${recentlyFeaturedKeys.size} freshRequested=$lastRefreshWasForced " +
                    "changed=$changed reason=$reason ids=$newIds"
            )
        }
        lastHeroIds = newIds
        lastRefreshWasForced = false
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
                        channelCache[channelUrl] = CachedVideos(videos, result.data.nextVideosPage, now)
                    }
                    videos
                }
                is ExtractorResult.Failure -> cached?.videos.orEmpty()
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
    ): List<Pair<InterestShelfPlan, CachedVideos>> = coroutineScope {
        if (plans.isEmpty()) return@coroutineScope emptyList()

        plans.map { plan ->
            async {
                queryFetchSemaphore.withPermit {
                    val (cached, _) = fetchQueryCached(plan.query, forceRefresh)
                    plan to cached
                }
            }
        }.awaitAll()
    }

    private suspend fun fetchQueryCached(
        query: String,
        forceRefresh: Boolean
    ): Pair<CachedVideos, String?> {
        val normalized = query.trim().lowercase()
        val now = System.currentTimeMillis()
        val cached = cacheMutex.withLock { queryCache[normalized] }
        if (!forceRefresh && cached != null && now - cached.fetchedAtMs < QUERY_CACHE_TTL_MS) {
            return cached to null
        }

        return try {
            when (val result = repository.searchVideosPage(query)) {
                is ExtractorResult.Success -> {
                    val (rawVideos, nextPage) = result.data
                    val videos = rawVideos.filter { it.url.isNotBlank() && it.title.isNotBlank() }
                    val updated = CachedVideos(videos, nextPage, now)
                    cacheMutex.withLock { queryCache[normalized] = updated }
                    updated to null
                }
                is ExtractorResult.Failure -> (cached ?: CachedVideos(emptyList(), null, 0L)) to result.error.message
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            (cached ?: CachedVideos(emptyList(), null, 0L)) to e.message
        }
    }

    private suspend fun fetchTrendingVideos(
        forceRefresh: Boolean
    ): Pair<List<VideoSummary>, String?> {
        return try {
            val (videos, error) = trendingRepository.fetchMixedTrending(
                maxItems = 18,
                forceRefresh = forceRefresh
            )
            if (videos.isNotEmpty()) {
                cacheMutex.withLock {
                    trendingCache = CachedVideos(videos, null, System.currentTimeMillis())
                }
            }
            videos to error
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val cached = cacheMutex.withLock { trendingCache }
            (cached?.videos.orEmpty()) to e.message
        }
    }

    private fun extractContinueWatching(entries: List<WatchHistoryEntry>): List<WatchHistoryEntry> {
        return entries
            .filter { it.isUnfinishedForContinueWatching }
            .take(MAX_CONTINUE_WATCHING_ITEMS)
    }

    private fun refreshWatchActivityRecommendations(entries: List<WatchHistoryEntry>) {
        val seeds = ActivityRecommendationEngine.selectWatchSeeds(entries)
        if (seeds.isEmpty()) {
            watchActivityJob?.cancel()
            watchActivityGeneration++
            _uiState.update { it.copy(becauseYouWatched = emptyList()) }
            return
        }

        val watchedKeys = entries.mapTo(HashSet()) {
            ActivityRecommendationEngine.canonicalVideoKey(it.id, it.url)
        }
        val gen = ++watchActivityGeneration
        watchActivityJob?.cancel()
        watchActivityJob = viewModelScope.launch {
            val collected = mutableListOf<ActivityCandidate>()
            coroutineScope {
                seeds.map { seed ->
                    async {
                        activityFetchSemaphore.withPermit {
                            val cacheKey = seed.entry.url
                            val videos = watchActivityCache[cacheKey] ?: run {
                                val related = when (val details = repository.getVideoDetails(seed.entry.url)) {
                                    is ExtractorResult.Success -> details.data.relatedVideos
                                    is ExtractorResult.Failure -> emptyList()
                                }
                                val fetched = if (related.isNotEmpty()) {
                                    related
                                } else {
                                    val fallbackQuery = ActivityRecommendationEngine.buildWatchFallbackQuery(seed.entry)
                                    when (val res = repository.searchVideos(fallbackQuery)) {
                                        is ExtractorResult.Success -> res.data
                                        is ExtractorResult.Failure -> emptyList()
                                    }
                                }
                                if (fetched.isNotEmpty()) {
                                    watchActivityCache[cacheKey] = fetched
                                }
                                fetched
                            }
                            videos.map { video ->
                                ActivityCandidate(
                                    video = video,
                                    seedKey = cacheKey,
                                    seedScore = seed.score
                                )
                            }
                        }
                    }
                }.forEach { deferred ->
                    collected.addAll(runCatching { deferred.await() }.getOrDefault(emptyList()))
                }
            }

            if (gen != watchActivityGeneration) return@launch
            if (interestPreferencesStore?.preferences?.value?.useActivityForRecommendations == false) return@launch

            val ranked = ActivityRecommendationEngine.rankCandidates(
                candidates = collected,
                watchedVideoKeys = watchedKeys
            )
            _uiState.update { it.copy(becauseYouWatched = ranked) }
        }
    }

    private fun refreshSearchActivityRecommendations(queries: List<String>) {
        val seeds = ActivityRecommendationEngine.selectSearchSeeds(queries)
        if (seeds.isEmpty()) {
            searchActivityJob?.cancel()
            searchActivityGeneration++
            _uiState.update { it.copy(inspiredBySearches = emptyList()) }
            return
        }

        val watchedKeys = watchHistoryStore?.entries?.value.orEmpty().mapTo(HashSet()) {
            ActivityRecommendationEngine.canonicalVideoKey(it.id, it.url)
        }
        val gen = ++searchActivityGeneration
        searchActivityJob?.cancel()
        searchActivityJob = viewModelScope.launch {
            val collected = mutableListOf<ActivityCandidate>()
            coroutineScope {
                seeds.map { seed ->
                    async {
                        activityFetchSemaphore.withPermit {
                            val normKey = seed.query.trim().lowercase()
                            val videos = searchActivityCache[normKey] ?: run {
                                val fetched = when (val res = repository.searchVideos(seed.query)) {
                                    is ExtractorResult.Success -> res.data
                                    is ExtractorResult.Failure -> emptyList()
                                }
                                if (fetched.isNotEmpty()) {
                                    searchActivityCache[normKey] = fetched
                                }
                                fetched
                            }
                            videos.map { video ->
                                ActivityCandidate(
                                    video = video,
                                    seedKey = normKey,
                                    seedScore = seed.score
                                )
                            }
                        }
                    }
                }.forEach { deferred ->
                    collected.addAll(runCatching { deferred.await() }.getOrDefault(emptyList()))
                }
            }

            if (gen != searchActivityGeneration) return@launch
            if (interestPreferencesStore?.preferences?.value?.useActivityForRecommendations == false) return@launch

            val ranked = ActivityRecommendationEngine.rankCandidates(
                candidates = collected,
                watchedVideoKeys = watchedKeys
            )
            _uiState.update { it.copy(inspiredBySearches = ranked) }
        }
    }

    class Factory(
        private val repository: ExtractorRepository,
        private val savedVideosStore: SavedVideosStore? = null,
        private val interestPreferencesStore: InterestPreferencesStore? = null,
        private val followingStore: FollowingStore? = null,
        private val watchHistoryStore: WatchHistoryStore? = null,
        private val searchHistoryStore: SearchHistoryStore? = null,
        private val trendingRepository: TrendingRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DiscoverViewModel(
                repository = repository,
                savedVideosStore = savedVideosStore,
                interestPreferencesStore = interestPreferencesStore,
                followingStore = followingStore,
                watchHistoryStore = watchHistoryStore,
                searchHistoryStore = searchHistoryStore,
                trendingRepository = trendingRepository ?: TrendingRepository(repository)
            ) as T
        }
    }

    companion object {
        private const val MAX_CONCURRENT_CHANNEL_FETCHES = 3
        private const val MAX_CONCURRENT_FAVORITE_FETCHES = 2
        private const val MAX_CONCURRENT_QUERY_FETCHES = 3
        private const val INITIAL_FAVORITE_BATCH = 5
        private const val FAVORITE_EXPAND_STEP = 5
        private const val MAX_FOLLOWED_CHANNELS = 8
        private const val MAX_UPLOADS_PER_CREATOR = 5
        private const val MAX_FOLLOWED_POOL = 24
        private const val MAX_FEATURED_VIDEOS = 5
        private const val MAX_RECENTLY_FEATURED_HISTORY = 15
        private const val INITIAL_SHELF_BATCH = 6
        private const val SHELF_EXPAND_STEP = 6
        private const val MAX_CONTINUE_WATCHING_ITEMS = 8
        private const val QUERY_CACHE_TTL_MS = 10 * 60 * 1000L
        private const val CHANNEL_CACHE_TTL_MS = 15 * 60 * 1000L
    }
}
