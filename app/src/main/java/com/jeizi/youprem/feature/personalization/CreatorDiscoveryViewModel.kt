package com.jeizi.youprem.feature.personalization

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jeizi.youprem.data.local.FollowingStore
import com.jeizi.youprem.data.model.CreatorSummary
import com.jeizi.youprem.data.model.ExtractorResult
import com.jeizi.youprem.data.model.InterestCatalog
import com.jeizi.youprem.data.model.VideoSummary
import com.jeizi.youprem.data.repository.ExtractorRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.schabi.newpipe.extractor.Page

data class TopicFilterOption(
    val id: String,
    val label: String,
    val isCustomTopic: Boolean = false
)

data class CreatorDiscoveryUiState(
    val activeCategoryId: String? = null,
    val activeTopicFilterId: String = TOPIC_FILTER_ALL,
    val topicFilters: List<TopicFilterOption> = emptyList(),
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val isLoadingSuggestions: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val creators: List<CreatorSummary> = emptyList(),
    val errorMessage: String? = null,
    val emptyTopicMessage: String? = null
) {
    companion object {
        const val TOPIC_FILTER_ALL = "__all__"
    }
}

/**
 * Topic-aware YouTube creator discovery powered by NewPipeExtractor:
 * - Video-first discovery for specific custom topics (e.g. "Blood Strike")
 * - Subtopic-driven discovery when subtopics are selected
 * - Broad interest fallback when neither is selected
 * - Independent debounced manual channel search with real continuation pagination
 * - Real incremental "Load more" (10 initial, +10 per tap) with bounded concurrency
 */
class CreatorDiscoveryViewModel(
    private val repository: ExtractorRepository,
    private val followingStore: FollowingStore
) : ViewModel() {

    private data class DiscoverySourceState(
        val allLoaded: List<CreatorSummary> = emptyList(),
        val visibleCount: Int = INITIAL_BATCH_SIZE,
        val videoEvidence: Map<String, List<VideoSummary>> = emptyMap(),
        val channelQuery: String? = null,
        val channelNextPage: Page? = null,
        val videoQuery: String? = null,
        val videoNextPage: Page? = null,
        val specificTopics: List<String> = emptyList(),
        val subtopicLabels: List<String> = emptyList(),
        val broadInterestLabel: String = ""
    ) {
        val hasMore: Boolean
            get() = allLoaded.size > visibleCount || channelNextPage != null || videoNextPage != null
    }

    private val _uiState = MutableStateFlow(CreatorDiscoveryUiState())
    val uiState: StateFlow<CreatorDiscoveryUiState> = _uiState.asStateFlow()

    private val cache = mutableMapOf<String, DiscoverySourceState>()
    private val extractorSemaphore = Semaphore(MAX_CONCURRENT_EXTRACTIONS)

    private var currentSubtopicIds: Set<String> = emptySet()
    private var currentCustomTopicsByInterest: Map<String, List<String>> = emptyMap()

    private var fetchJob: Job? = null
    private var searchDebounceJob: Job? = null
    private var loadMoreJob: Job? = null
    private var requestGeneration: Long = 0L

    fun updateDraftTopics(
        subtopicIds: Set<String>,
        customTopicsByInterest: Map<String, List<String>>
    ) {
        val changed = subtopicIds != currentSubtopicIds ||
            customTopicsByInterest != currentCustomTopicsByInterest
        currentSubtopicIds = subtopicIds
        currentCustomTopicsByInterest = customTopicsByInterest
        if (changed) {
            cache.keys.filter { it.startsWith("interest:") }.toList().forEach { cache.remove(it) }
            _uiState.value.activeCategoryId?.let { id ->
                val filters = buildTopicFilters(id)
                _uiState.update { it.copy(topicFilters = filters) }
            }
        }
    }

    fun loadSuggestionsForInterest(
        interestId: String,
        topicFilterId: String = CreatorDiscoveryUiState.TOPIC_FILTER_ALL
    ) {
        val filters = buildTopicFilters(interestId)
        val validFilterId = if (filters.any { it.id == topicFilterId }) {
            topicFilterId
        } else {
            CreatorDiscoveryUiState.TOPIC_FILTER_ALL
        }
        val cacheKey = interestCacheKey(interestId, validFilterId)

        searchDebounceJob?.cancel()
        loadMoreJob?.cancel()

        cache[cacheKey]?.let { cached ->
            requestGeneration++
            _uiState.update {
                it.copy(
                    activeCategoryId = interestId,
                    activeTopicFilterId = validFilterId,
                    topicFilters = filters,
                    searchQuery = "",
                    isSearching = false,
                    isLoadingSuggestions = false,
                    isLoadingMore = false,
                    creators = cached.allLoaded.take(cached.visibleCount),
                    hasMore = cached.hasMore,
                    errorMessage = null,
                    emptyTopicMessage = emptyMessageIfNeeded(cached.allLoaded, validFilterId)
                )
            }
            return
        }

        val interest = InterestCatalog.byId(interestId) ?: return
        val activeFilter = filters.firstOrNull { it.id == validFilterId }
        val customTopics = currentCustomTopicsByInterest[interestId].orEmpty()
        val selectedSubs = interest.subtopics
            .filter { it.id in currentSubtopicIds }
            .map { it.label }

        val (channelQuery, videoQuery, targetTopics, targetSubs) = when {
            activeFilter != null && activeFilter.id != CreatorDiscoveryUiState.TOPIC_FILTER_ALL -> {
                if (activeFilter.isCustomTopic) {
                    QueryPlan(
                        channelQuery = activeFilter.label,
                        videoQuery = "${activeFilter.label} gameplay guide",
                        targetTopics = listOf(activeFilter.label),
                        targetSubs = emptyList()
                    )
                } else {
                    QueryPlan(
                        channelQuery = "${interest.label} ${activeFilter.label}",
                        videoQuery = "${activeFilter.label} ${interest.label}",
                        targetTopics = emptyList(),
                        targetSubs = listOf(activeFilter.label)
                    )
                }
            }
            customTopics.isNotEmpty() -> {
                val leadTopic = customTopics.first()
                QueryPlan(
                    channelQuery = leadTopic,
                    videoQuery = "$leadTopic ${selectedSubs.firstOrNull() ?: interest.label}",
                    targetTopics = customTopics,
                    targetSubs = selectedSubs
                )
            }
            selectedSubs.isNotEmpty() -> {
                val subPair = selectedSubs.take(2).joinToString(" ")
                QueryPlan(
                    channelQuery = "${interest.label} $subPair",
                    videoQuery = "$subPair ${interest.label}",
                    targetTopics = emptyList(),
                    targetSubs = selectedSubs
                )
            }
            else -> {
                val broad = interest.creatorSearchQueries.firstOrNull() ?: "${interest.label} reviews"
                QueryPlan(
                    channelQuery = broad,
                    videoQuery = "${interest.label} videos",
                    targetTopics = emptyList(),
                    targetSubs = emptyList()
                )
            }
        }

        val gen = ++requestGeneration
        fetchJob?.cancel()
        _uiState.update {
            it.copy(
                activeCategoryId = interestId,
                activeTopicFilterId = validFilterId,
                topicFilters = filters,
                searchQuery = "",
                isSearching = false,
                isLoadingSuggestions = true,
                isLoadingMore = false,
                errorMessage = null,
                emptyTopicMessage = null
            )
        }

        fetchJob = viewModelScope.launch {
            val state = executeDiscoveryFetch(
                channelQuery = channelQuery,
                videoQuery = videoQuery,
                targetTopics = targetTopics,
                targetSubs = targetSubs,
                broadInterestLabel = interest.label
            )
            // Always cache valid result for later tab switches even if superseded.
            if (state.allLoaded.isNotEmpty()) {
                cache[cacheKey] = state
            }
            if (gen != requestGeneration) return@launch

            _uiState.update {
                it.copy(
                    isLoadingSuggestions = false,
                    isSearching = false,
                    isLoadingMore = false,
                    creators = state.allLoaded.take(state.visibleCount),
                    hasMore = state.hasMore,
                    errorMessage = if (state.allLoaded.isEmpty()) "Couldn't load creators right now." else null,
                    emptyTopicMessage = emptyMessageIfNeeded(state.allLoaded, validFilterId)
                )
            }
        }
    }

    fun selectTopicFilter(topicFilterId: String) {
        val catId = _uiState.value.activeCategoryId ?: return
        if (topicFilterId == _uiState.value.activeTopicFilterId && _uiState.value.searchQuery.isBlank()) {
            return
        }
        loadSuggestionsForInterest(catId, topicFilterId)
    }

    fun onQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchDebounceJob?.cancel()

        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            val catId = _uiState.value.activeCategoryId
            val filterId = _uiState.value.activeTopicFilterId
            if (catId != null) {
                loadSuggestionsForInterest(catId, filterId)
            }
            return
        }

        searchDebounceJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            submitSearchInternal(trimmed)
        }
    }

    fun submitSearch() {
        searchDebounceJob?.cancel()
        val trimmed = _uiState.value.searchQuery.trim()
        if (trimmed.isEmpty()) {
            val catId = _uiState.value.activeCategoryId
            if (catId != null) {
                loadSuggestionsForInterest(catId, _uiState.value.activeTopicFilterId)
            }
            return
        }
        submitSearchInternal(trimmed)
    }

    private fun submitSearchInternal(trimmed: String) {
        val cacheKey = searchCacheKey(trimmed)
        loadMoreJob?.cancel()
        cache[cacheKey]?.let { cached ->
            requestGeneration++
            _uiState.update {
                it.copy(
                    isSearching = false,
                    isLoadingSuggestions = false,
                    isLoadingMore = false,
                    creators = cached.allLoaded.take(cached.visibleCount),
                    hasMore = cached.hasMore,
                    errorMessage = null,
                    emptyTopicMessage = null
                )
            }
            return
        }

        val gen = ++requestGeneration
        fetchJob?.cancel()
        _uiState.update {
            it.copy(
                isSearching = true,
                isLoadingSuggestions = false,
                isLoadingMore = false,
                errorMessage = null,
                emptyTopicMessage = null
            )
        }

        fetchJob = viewModelScope.launch {
            val result = try {
                extractorSemaphore.withPermit {
                    repository.searchChannelsPage(trimmed)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractorResult.Failure(
                    com.jeizi.youprem.data.repository.ExtractorErrorMapper.map(e)
                )
            }

            if (gen != requestGeneration) return@launch

            when (result) {
                is ExtractorResult.Success -> {
                    val (items, nextPage) = result.data
                    val deduped = items.distinctBy {
                        CreatorDiscoveryScorer.canonicalChannelKey(it.url, it.id)
                    }
                    val sourceState = DiscoverySourceState(
                        allLoaded = deduped,
                        visibleCount = INITIAL_BATCH_SIZE.coerceAtMost(deduped.size.coerceAtLeast(INITIAL_BATCH_SIZE)),
                        channelQuery = trimmed,
                        channelNextPage = nextPage
                    )
                    cache[cacheKey] = sourceState
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            isLoadingSuggestions = false,
                            creators = sourceState.allLoaded.take(sourceState.visibleCount),
                            hasMore = sourceState.hasMore,
                            errorMessage = null,
                            emptyTopicMessage = null
                        )
                    }
                }
                is ExtractorResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            isLoadingSuggestions = false,
                            errorMessage = result.error.message
                        )
                    }
                }
            }
        }
    }

    fun loadMore() {
        val currentState = _uiState.value
        if (currentState.isLoadingMore || currentState.isSearching || currentState.isLoadingSuggestions) return

        val cacheKey = activeCacheKey() ?: return
        val source = cache[cacheKey] ?: return

        // Reveal buffered creators before fetching next continuation page.
        if (source.allLoaded.size > source.visibleCount) {
            val nextVisible = (source.visibleCount + LOAD_MORE_STEP)
                .coerceAtMost(source.allLoaded.size)
            val updated = source.copy(visibleCount = nextVisible)
            cache[cacheKey] = updated
            _uiState.update {
                it.copy(
                    creators = updated.allLoaded.take(updated.visibleCount),
                    hasMore = updated.hasMore
                )
            }
            return
        }

        val hasNextChannel = source.channelNextPage != null && !source.channelQuery.isNullOrBlank()
        val hasNextVideo = source.videoNextPage != null && !source.videoQuery.isNullOrBlank()
        if (!hasNextChannel && !hasNextVideo) {
            _uiState.update { it.copy(hasMore = false) }
            return
        }

        val gen = requestGeneration
        _uiState.update { it.copy(isLoadingMore = true) }

        loadMoreJob?.cancel()
        loadMoreJob = viewModelScope.launch {
            val mergedCreators = source.allLoaded.toMutableList()
            val seenKeys = mergedCreators.mapTo(mutableSetOf()) {
                CreatorDiscoveryScorer.canonicalChannelKey(it.url, it.id)
            }
            val evidenceMap = source.videoEvidence.mapValues { it.value.toMutableList() }.toMutableMap()
            var nextChPage: Page? = source.channelNextPage
            var nextVidPage: Page? = source.videoNextPage

            try {
                coroutineScope {
                    val chDeferred = if (hasNextChannel) {
                        async {
                            extractorSemaphore.withPermit {
                                repository.getMoreSearchChannels(source.channelQuery!!, source.channelNextPage!!)
                            }
                        }
                    } else null

                    val vidDeferred = if (hasNextVideo) {
                        async {
                            extractorSemaphore.withPermit {
                                repository.getMoreSearchVideos(source.videoQuery!!, source.videoNextPage!!)
                            }
                        }
                    } else null

                    val newCandidates = mutableListOf<CreatorSummary>()
                    if (chDeferred != null) {
                        when (val res = chDeferred.await()) {
                            is ExtractorResult.Success -> {
                                nextChPage = res.data.second
                                newCandidates.addAll(res.data.first)
                            }
                            is ExtractorResult.Failure -> {
                                nextChPage = null
                            }
                        }
                    }

                    if (vidDeferred != null) {
                        when (val res = vidDeferred.await()) {
                            is ExtractorResult.Success -> {
                                nextVidPage = res.data.second
                                res.data.first.forEach { video ->
                                    val chUrl = video.channelUrl?.takeIf { it.isNotBlank() } ?: return@forEach
                                    val key = CreatorDiscoveryScorer.canonicalChannelKey(chUrl)
                                    if (key.isBlank()) return@forEach
                                    evidenceMap.getOrPut(key) { mutableListOf() }.add(video)
                                    newCandidates.add(
                                        CreatorSummary(
                                            id = chUrl,
                                            url = chUrl,
                                            name = video.channelName.ifBlank { "Creator" },
                                            avatarUrl = null,
                                            subscriberCount = -1L,
                                            description = null
                                        )
                                    )
                                }
                            }
                            is ExtractorResult.Failure -> {
                                nextVidPage = null
                            }
                        }
                    }

                    val rankedNew = CreatorDiscoveryScorer.rank(
                        creators = newCandidates,
                        videoEvidenceByChannelKey = evidenceMap,
                        specificTopics = source.specificTopics,
                        subtopicLabels = source.subtopicLabels,
                        broadInterestLabel = source.broadInterestLabel
                    )
                    rankedNew.forEach { creator ->
                        val key = CreatorDiscoveryScorer.canonicalChannelKey(creator.url, creator.id)
                        if (key.isNotBlank() && seenKeys.add(key)) {
                            mergedCreators.add(creator)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep existing results intact.
            }

            val updatedVisible = (source.visibleCount + LOAD_MORE_STEP)
                .coerceAtMost(mergedCreators.size.coerceAtLeast(source.visibleCount))
            val updated = source.copy(
                allLoaded = mergedCreators,
                visibleCount = updatedVisible,
                videoEvidence = evidenceMap,
                channelNextPage = nextChPage,
                videoNextPage = nextVidPage
            )
            cache[cacheKey] = updated

            if (gen != requestGeneration) return@launch
            _uiState.update {
                it.copy(
                    isLoadingMore = false,
                    creators = updated.allLoaded.take(updated.visibleCount),
                    hasMore = updated.hasMore
                )
            }
        }
    }

    fun retry() {
        val query = _uiState.value.searchQuery.trim()
        if (query.isNotEmpty()) {
            cache.remove(searchCacheKey(query))
            submitSearchInternal(query)
        } else {
            val catId = _uiState.value.activeCategoryId ?: return
            val filterId = _uiState.value.activeTopicFilterId
            cache.remove(interestCacheKey(catId, filterId))
            loadSuggestionsForInterest(catId, filterId)
        }
    }

    fun toggleFollow(creator: CreatorSummary) {
        followingStore.toggleFollow(creator)
    }

    private suspend fun executeDiscoveryFetch(
        channelQuery: String,
        videoQuery: String,
        targetTopics: List<String>,
        targetSubs: List<String>,
        broadInterestLabel: String
    ): DiscoverySourceState = coroutineScope {
        val chDeferred = async {
            extractorSemaphore.withPermit {
                runCatching { repository.searchChannelsPage(channelQuery) }.getOrNull()
            }
        }
        val vidDeferred = async {
            extractorSemaphore.withPermit {
                runCatching { repository.searchVideosPage(videoQuery) }.getOrNull()
            }
        }

        val chResult = chDeferred.await()
        val vidResult = vidDeferred.await()

        val candidatesByKey = linkedMapOf<String, CreatorSummary>()
        val evidenceByKey = mutableMapOf<String, MutableList<VideoSummary>>()
        var chNextPage: Page? = null
        var vidNextPage: Page? = null

        if (chResult is ExtractorResult.Success) {
            chNextPage = chResult.data.second
            chResult.data.first.forEach { creator ->
                val key = CreatorDiscoveryScorer.canonicalChannelKey(creator.url, creator.id)
                if (key.isNotBlank()) {
                    candidatesByKey[key] = creator
                }
            }
        }

        if (vidResult is ExtractorResult.Success) {
            vidNextPage = vidResult.data.second
            vidResult.data.first.forEach { video ->
                val chUrl = video.channelUrl?.takeIf { it.isNotBlank() } ?: return@forEach
                val key = CreatorDiscoveryScorer.canonicalChannelKey(chUrl)
                if (key.isBlank()) return@forEach
                evidenceByKey.getOrPut(key) { mutableListOf() }.add(video)
                if (!candidatesByKey.containsKey(key)) {
                    candidatesByKey[key] = CreatorSummary(
                        id = chUrl,
                        url = chUrl,
                        name = video.channelName.ifBlank { "Creator" },
                        avatarUrl = null,
                        subscriberCount = -1L,
                        description = null
                    )
                }
            }
        }

        val ranked = CreatorDiscoveryScorer.rank(
            creators = candidatesByKey.values.toList(),
            videoEvidenceByChannelKey = evidenceByKey,
            specificTopics = targetTopics,
            subtopicLabels = targetSubs,
            broadInterestLabel = broadInterestLabel
        )

        DiscoverySourceState(
            allLoaded = ranked,
            visibleCount = INITIAL_BATCH_SIZE.coerceAtMost(ranked.size.coerceAtLeast(INITIAL_BATCH_SIZE)),
            videoEvidence = evidenceByKey,
            channelQuery = channelQuery,
            channelNextPage = chNextPage,
            videoQuery = videoQuery,
            videoNextPage = vidNextPage,
            specificTopics = targetTopics,
            subtopicLabels = targetSubs,
            broadInterestLabel = broadInterestLabel
        )
    }

    private fun buildTopicFilters(interestId: String): List<TopicFilterOption> {
        val interest = InterestCatalog.byId(interestId)
        val customTopics = currentCustomTopicsByInterest[interestId].orEmpty()
        val selectedSubs = interest?.subtopics
            ?.filter { it.id in currentSubtopicIds }
            .orEmpty()

        if (customTopics.isEmpty() && selectedSubs.isEmpty()) {
            return emptyList()
        }

        return buildList {
            add(TopicFilterOption(CreatorDiscoveryUiState.TOPIC_FILTER_ALL, "All"))
            customTopics.forEach { topic ->
                add(TopicFilterOption("custom:${topic.lowercase()}", topic, isCustomTopic = true))
            }
            selectedSubs.forEach { sub ->
                add(TopicFilterOption("sub:${sub.id}", sub.label, isCustomTopic = false))
            }
        }
    }

    private fun emptyMessageIfNeeded(creators: List<CreatorSummary>, filterId: String): String? {
        return if (creators.isEmpty() && filterId != CreatorDiscoveryUiState.TOPIC_FILTER_ALL) {
            "No creators found for this topic yet."
        } else {
            null
        }
    }

    private fun activeCacheKey(): String? {
        val trimmed = _uiState.value.searchQuery.trim()
        if (trimmed.isNotEmpty()) return searchCacheKey(trimmed)
        val catId = _uiState.value.activeCategoryId ?: return null
        return interestCacheKey(catId, _uiState.value.activeTopicFilterId)
    }

    private fun interestCacheKey(interestId: String, filterId: String): String =
        "interest:${interestId.lowercase()}:${filterId.lowercase()}"

    private fun searchCacheKey(query: String): String =
        "search:${query.trim().lowercase()}"

    private data class QueryPlan(
        val channelQuery: String,
        val videoQuery: String,
        val targetTopics: List<String>,
        val targetSubs: List<String>
    )

    class Factory(
        private val repository: ExtractorRepository,
        private val followingStore: FollowingStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CreatorDiscoveryViewModel(repository, followingStore) as T
        }
    }

    companion object {
        private const val INITIAL_BATCH_SIZE = 10
        private const val LOAD_MORE_STEP = 10
        private const val MAX_CONCURRENT_EXTRACTIONS = 3
        private const val SEARCH_DEBOUNCE_MS = 350L
    }
}
