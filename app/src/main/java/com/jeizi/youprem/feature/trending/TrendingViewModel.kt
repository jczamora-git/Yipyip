package com.jeizi.youprem.feature.trending

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jeizi.youprem.data.model.VideoSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.Page

sealed interface TrendingFilter {
    data object All : TrendingFilter
    data class Category(val category: TrendingCategory) : TrendingFilter
}

data class TrendingShelfUiModel(
    val category: TrendingCategory,
    val title: String,
    val videos: List<VideoSummary>,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: Boolean = false
)

data class TrendingUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val supportedCategories: List<TrendingCategory> = emptyList(),
    val selectedFilter: TrendingFilter = TrendingFilter.All,
    val shelves: List<TrendingShelfUiModel> = emptyList(),
    val countryCode: String? = null,
    val errorMessage: String? = null,
    val refreshErrorMessage: String? = null
) {
    val hasAnyContent: Boolean
        get() = shelves.any { it.videos.isNotEmpty() }
}

class TrendingViewModel(
    private val trendingRepository: TrendingRepository
) : ViewModel() {

    private data class CategoryPagingState(
        val loadedVideos: List<VideoSummary> = emptyList(),
        val visibleCount: Int = INITIAL_BATCH_SIZE,
        val nextPage: Page? = null,
        val isLoadingMore: Boolean = false,
        val loadMoreError: Boolean = false,
        val errorMessage: String? = null,
        val countryCode: String? = null
    ) {
        val hasMore: Boolean
            get() = loadedVideos.size > visibleCount || nextPage != null
    }

    private val _uiState = MutableStateFlow(TrendingUiState(isLoading = true))
    val uiState: StateFlow<TrendingUiState> = _uiState.asStateFlow()

    private var supportedCategories: List<TrendingCategory> = emptyList()
    private val pagingByCategory = mutableMapOf<TrendingCategory, CategoryPagingState>()
    private var loadJob: Job? = null
    private val moreJobs = mutableMapOf<TrendingCategory, Job>()

    init {
        loadAll(forceRefresh = false)
    }

    fun selectFilter(filter: TrendingFilter) {
        if (filter == _uiState.value.selectedFilter) return
        _uiState.update { it.copy(selectedFilter = filter, refreshErrorMessage = null) }
        emitState()

        if (filter is TrendingFilter.Category) {
            val state = pagingByCategory[filter.category]
            if (state == null || state.loadedVideos.isEmpty()) {
                loadCategory(filter.category, forceRefresh = false)
            }
        }
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        when (val filter = _uiState.value.selectedFilter) {
            is TrendingFilter.All -> loadAll(forceRefresh = true)
            is TrendingFilter.Category -> loadCategory(filter.category, forceRefresh = true)
        }
    }

    fun loadMore(category: TrendingCategory) {
        val current = pagingByCategory[category] ?: return
        if (current.isLoadingMore) return

        // Reveal already-fetched items immediately before requesting continuation page.
        if (current.loadedVideos.size > current.visibleCount) {
            val nextVisible = (current.visibleCount + EXPAND_STEP)
                .coerceAtMost(current.loadedVideos.size)
            pagingByCategory[category] = current.copy(
                visibleCount = nextVisible,
                loadMoreError = false
            )
            emitState()
            return
        }

        val nextPage = current.nextPage ?: return
        pagingByCategory[category] = current.copy(isLoadingMore = true, loadMoreError = false)
        emitState()

        moreJobs[category]?.cancel()
        moreJobs[category] = viewModelScope.launch {
            try {
                val res = trendingRepository.fetchMoreForCategory(category, nextPage)
                val latest = pagingByCategory[category] ?: return@launch
                if (res.errorMessage != null && res.videos.size == latest.loadedVideos.size) {
                    pagingByCategory[category] = latest.copy(
                        isLoadingMore = false,
                        loadMoreError = true
                    )
                } else {
                    val added = res.videos.size > latest.loadedVideos.size
                    val nextVisible = if (added) {
                        (latest.visibleCount + EXPAND_STEP).coerceAtMost(res.videos.size)
                    } else {
                        latest.visibleCount
                    }
                    pagingByCategory[category] = latest.copy(
                        loadedVideos = res.videos,
                        visibleCount = nextVisible,
                        nextPage = res.nextPage,
                        isLoadingMore = false,
                        loadMoreError = false,
                        countryCode = res.countryCode ?: latest.countryCode
                    )
                }
                emitState()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                val latest = pagingByCategory[category] ?: return@launch
                pagingByCategory[category] = latest.copy(
                    isLoadingMore = false,
                    loadMoreError = true
                )
                emitState()
            }
        }
    }

    private fun loadAll(forceRefresh: Boolean) {
        loadJob?.cancel()
        moreJobs.values.forEach { it.cancel() }
        moreJobs.clear()

        _uiState.update {
            it.copy(
                isLoading = !it.hasAnyContent,
                isRefreshing = it.hasAnyContent && forceRefresh,
                errorMessage = null,
                refreshErrorMessage = null
            )
        }

        loadJob = viewModelScope.launch {
            try {
                supportedCategories = trendingRepository.supportedCategories()
                val results = trendingRepository.fetchAllCategories(forceRefresh = forceRefresh)
                results.forEach { res ->
                    val existing = pagingByCategory[res.category]
                    val visibleCount = if (forceRefresh || existing == null) {
                        INITIAL_BATCH_SIZE
                    } else {
                        existing.visibleCount
                    }
                    pagingByCategory[res.category] = CategoryPagingState(
                        loadedVideos = res.videos,
                        visibleCount = visibleCount.coerceAtMost(res.videos.size.coerceAtLeast(INITIAL_BATCH_SIZE)),
                        nextPage = res.nextPage,
                        isLoadingMore = false,
                        loadMoreError = false,
                        errorMessage = res.errorMessage,
                        countryCode = res.countryCode
                    )
                }

                val anyLoaded = results.any { it.videos.isNotEmpty() }
                val firstError = results.firstOrNull { it.errorMessage != null }?.errorMessage
                emitState(
                    isLoading = false,
                    isRefreshing = false,
                    globalError = if (!anyLoaded) firstError ?: "No trending videos available right now." else null,
                    refreshError = if (anyLoaded && forceRefresh && results.all { it.errorMessage != null }) firstError else null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val hasContent = _uiState.value.hasAnyContent
                emitState(
                    isLoading = false,
                    isRefreshing = false,
                    globalError = if (!hasContent) e.message ?: "Unable to load trending videos." else null,
                    refreshError = if (hasContent) e.message else null
                )
            }
        }
    }

    private fun loadCategory(category: TrendingCategory, forceRefresh: Boolean) {
        loadJob?.cancel()
        moreJobs[category]?.cancel()

        _uiState.update {
            it.copy(
                isLoading = !it.hasAnyContent,
                isRefreshing = it.hasAnyContent && forceRefresh,
                errorMessage = null,
                refreshErrorMessage = null
            )
        }

        loadJob = viewModelScope.launch {
            try {
                if (supportedCategories.isEmpty()) {
                    supportedCategories = trendingRepository.supportedCategories()
                }
                val res = trendingRepository.fetchCategory(category, forceRefresh = forceRefresh)
                pagingByCategory[category] = CategoryPagingState(
                    loadedVideos = res.videos,
                    visibleCount = INITIAL_BATCH_SIZE.coerceAtMost(res.videos.size.coerceAtLeast(INITIAL_BATCH_SIZE)),
                    nextPage = res.nextPage,
                    isLoadingMore = false,
                    loadMoreError = false,
                    errorMessage = res.errorMessage,
                    countryCode = res.countryCode
                )
                emitState(
                    isLoading = false,
                    isRefreshing = false,
                    globalError = if (res.videos.isEmpty()) res.errorMessage ?: "No videos available in ${category.chipLabel} right now." else null,
                    refreshError = if (res.videos.isNotEmpty()) res.errorMessage else null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val hasContent = _uiState.value.hasAnyContent
                emitState(
                    isLoading = false,
                    isRefreshing = false,
                    globalError = if (!hasContent) e.message ?: "Unable to load trending videos." else null,
                    refreshError = if (hasContent) e.message else null
                )
            }
        }
    }

    private fun emitState(
        isLoading: Boolean = false,
        isRefreshing: Boolean = false,
        globalError: String? = null,
        refreshError: String? = null
    ) {
        val filter = _uiState.value.selectedFilter
        val activeCategories = when (filter) {
            is TrendingFilter.All -> supportedCategories
            is TrendingFilter.Category -> listOf(filter.category)
        }
        val shelves = activeCategories.mapNotNull { category ->
            val state = pagingByCategory[category] ?: return@mapNotNull null
            if (state.loadedVideos.isEmpty()) return@mapNotNull null
            TrendingShelfUiModel(
                category = category,
                title = category.sectionTitle,
                videos = state.loadedVideos.take(state.visibleCount),
                hasMore = state.hasMore,
                isLoadingMore = state.isLoadingMore,
                loadMoreError = state.loadMoreError
            )
        }
        val countryCode = activeCategories.firstNotNullOfOrNull { pagingByCategory[it]?.countryCode }

        _uiState.update {
            it.copy(
                isLoading = isLoading,
                isRefreshing = isRefreshing,
                supportedCategories = supportedCategories,
                shelves = shelves,
                countryCode = countryCode,
                errorMessage = globalError,
                refreshErrorMessage = refreshError
            )
        }
    }

    class Factory(
        private val trendingRepository: TrendingRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TrendingViewModel(trendingRepository) as T
        }
    }

    companion object {
        private const val INITIAL_BATCH_SIZE = 6
        private const val EXPAND_STEP = 6
    }
}
