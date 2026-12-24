package com.jeizi.youprem.feature.channel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jeizi.youprem.data.local.FollowingStore
import com.jeizi.youprem.data.model.ChannelDetails
import com.jeizi.youprem.data.model.ChannelSection
import com.jeizi.youprem.data.model.ChannelSectionType
import com.jeizi.youprem.data.model.ExtractorResult
import com.jeizi.youprem.data.model.PlaylistSummary
import com.jeizi.youprem.data.model.VideoSummary
import com.jeizi.youprem.data.repository.ExtractorRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.Page

data class ChannelTabUiState(
    val hasLoaded: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val videos: List<VideoSummary> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val nextPage: Page? = null,
    val errorMessage: String? = null
) {
    val hasMore: Boolean get() = nextPage != null
}

data class ChannelVideosShelfState(
    val groupedSections: List<VideoTimeSection> = emptyList(),
    val visibleSectionCount: Int = ChannelViewModel.INITIAL_VISIBLE_SECTIONS,
    val visibleCountBySection: Map<String, Int> = emptyMap(),
    val expandingSectionKey: String? = null,
    val isLoadingOlderSections: Boolean = false,
    val paginationError: String? = null
) {
    fun visibleCountFor(sectionKey: String): Int =
        visibleCountBySection[sectionKey] ?: ChannelViewModel.INITIAL_VISIBLE_VIDEOS_PER_SECTION
}

data class ChannelUiState(
    val channelUrl: String = "",
    val isLoadingDetails: Boolean = true,
    val details: ChannelDetails? = null,
    val detailsError: String? = null,
    val selectedSectionType: ChannelSectionType = ChannelSectionType.VIDEOS,
    val isFollowing: Boolean = false,
    val tabStates: Map<ChannelSectionType, ChannelTabUiState> = emptyMap(),
    val videosShelfState: ChannelVideosShelfState = ChannelVideosShelfState()
) {
    val availableSections: List<ChannelSection>
        get() = details?.sections?.takeIf { it.isNotEmpty() } ?: listOf(
            ChannelSection("videos", "Videos", ChannelSectionType.VIDEOS),
            ChannelSection("about", "About", ChannelSectionType.ABOUT)
        )

    val activeTabState: ChannelTabUiState
        get() = tabStates[selectedSectionType] ?: ChannelTabUiState()
}

/**
 * Owns Creator Profile state, per-tab extraction, pagination, and synchronized
 * local Follow/Unfollow state independently of Compose recompositions.
 */
class ChannelViewModel(
    private val channelUrl: String,
    private val repository: ExtractorRepository,
    private val followingStore: FollowingStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ChannelUiState(
            channelUrl = channelUrl,
            isFollowing = followingStore.isFollowing(channelUrl)
        )
    )
    val uiState: StateFlow<ChannelUiState> = _uiState.asStateFlow()

    private var detailsJob: Job? = null
    private val tabJobs = mutableMapOf<ChannelSectionType, Job>()

    init {
        viewModelScope.launch {
            followingStore.followed.collect { followed ->
                val details = _uiState.value.details
                val match = followed.any {
                    it.url == channelUrl ||
                        (details != null && (it.url == details.url || (details.id.isNotBlank() && it.id == details.id)))
                }
                _uiState.update { it.copy(isFollowing = match) }
            }
        }
        loadChannelDetails()
    }

    fun retryDetails() {
        loadChannelDetails()
    }

    fun selectSection(type: ChannelSectionType) {
        _uiState.update { it.copy(selectedSectionType = type) }
        if (type == ChannelSectionType.ABOUT) return
        val existing = _uiState.value.tabStates[type]
        if (existing == null || (!existing.hasLoaded && !existing.isLoading)) {
            loadTabContent(type)
        }
    }

    fun retryActiveTab() {
        val type = _uiState.value.selectedSectionType
        if (type != ChannelSectionType.ABOUT) {
            loadTabContent(type)
        }
    }

    fun onMoreClicked(sectionKey: String) {
        val currentShelf = _uiState.value.videosShelfState
        if (currentShelf.expandingSectionKey != null || currentShelf.isLoadingOlderSections) return

        val section = currentShelf.groupedSections.firstOrNull { it.key == sectionKey } ?: return
        val currentlyVisible = currentShelf.visibleCountFor(sectionKey)

        // If enough matching videos are already fetched, reveal +5 immediately with no network call.
        if (section.videos.size > currentlyVisible) {
            val nextCount = (currentlyVisible + VIDEOS_EXPAND_STEP).coerceAtMost(section.videos.size)
            _uiState.update { state ->
                val updatedMap = state.videosShelfState.visibleCountBySection.toMutableMap().apply {
                    put(sectionKey, nextCount)
                }
                state.copy(
                    videosShelfState = state.videosShelfState.copy(
                        visibleCountBySection = updatedMap,
                        paginationError = null
                    )
                )
            }
            return
        }

        // Otherwise, fetch a bounded number of continuation pages to find more videos in this period.
        val videosSection = _uiState.value.details?.sections?.firstOrNull { it.type == ChannelSectionType.VIDEOS }
            ?: return
        val videosTab = _uiState.value.tabStates[ChannelSectionType.VIDEOS] ?: return
        if (videosTab.nextPage == null) return

        tabJobs[ChannelSectionType.VIDEOS]?.cancel()
        _uiState.update {
            it.copy(
                videosShelfState = it.videosShelfState.copy(
                    expandingSectionKey = sectionKey,
                    paginationError = null
                )
            )
        }

        tabJobs[ChannelSectionType.VIDEOS] = viewModelScope.launch {
            var nextPage: Page? = videosTab.nextPage
            var accumulatedVideos = videosTab.videos
            var pagesFetched = 0
            var failureMessage: String? = null

            while (nextPage != null && pagesFetched < MAX_BOUNDED_PAGES_PER_MORE) {
                pagesFetched++
                when (val result = repository.getMoreChannelTabItems(videosSection, nextPage)) {
                    is ExtractorResult.Success -> {
                        val existingUrls = accumulatedVideos.mapTo(mutableSetOf()) { it.url }
                        accumulatedVideos = accumulatedVideos +
                            result.data.videos.filterNot { it.url in existingUrls }
                        nextPage = result.data.nextPage

                        val regrouped = ChannelVideoGrouper.groupVideos(accumulatedVideos)
                        val targetCount = regrouped.firstOrNull { it.key == sectionKey }?.videos?.size ?: 0
                        if (targetCount > currentlyVisible) break
                    }
                    is ExtractorResult.Failure -> {
                        failureMessage = result.error.message
                        break
                    }
                }
            }

            val regrouped = ChannelVideoGrouper.groupVideos(accumulatedVideos)
            val newSectionSize = regrouped.firstOrNull { it.key == sectionKey }?.videos?.size ?: currentlyVisible
            val nextVisibleCount = if (newSectionSize > currentlyVisible) {
                (currentlyVisible + VIDEOS_EXPAND_STEP).coerceAtMost(newSectionSize)
            } else {
                currentlyVisible
            }

            updateTabState(ChannelSectionType.VIDEOS) {
                it.copy(
                    isLoadingMore = false,
                    videos = accumulatedVideos,
                    nextPage = nextPage,
                    errorMessage = failureMessage
                )
            }
            _uiState.update { state ->
                val updatedMap = state.videosShelfState.visibleCountBySection.toMutableMap().apply {
                    put(sectionKey, nextVisibleCount)
                }
                state.copy(
                    videosShelfState = state.videosShelfState.copy(
                        groupedSections = regrouped,
                        visibleCountBySection = updatedMap,
                        expandingSectionKey = null,
                        paginationError = failureMessage
                    )
                )
            }
        }
    }

    fun onLoadOlderSections() {
        val currentShelf = _uiState.value.videosShelfState
        if (currentShelf.isLoadingOlderSections || currentShelf.expandingSectionKey != null) return

        // If additional populated sections are already fetched and hidden, reveal up to +2 immediately.
        if (currentShelf.groupedSections.size > currentShelf.visibleSectionCount) {
            val nextSectionCount = (currentShelf.visibleSectionCount + OLDER_SECTIONS_STEP)
                .coerceAtMost(currentShelf.groupedSections.size)
            _uiState.update {
                it.copy(
                    videosShelfState = it.videosShelfState.copy(
                        visibleSectionCount = nextSectionCount,
                        paginationError = null
                    )
                )
            }
            return
        }

        val videosSection = _uiState.value.details?.sections?.firstOrNull { it.type == ChannelSectionType.VIDEOS }
            ?: return
        val videosTab = _uiState.value.tabStates[ChannelSectionType.VIDEOS] ?: return
        val nextPage = videosTab.nextPage ?: return

        tabJobs[ChannelSectionType.VIDEOS]?.cancel()
        _uiState.update {
            it.copy(
                videosShelfState = it.videosShelfState.copy(
                    isLoadingOlderSections = true,
                    paginationError = null
                )
            )
        }

        tabJobs[ChannelSectionType.VIDEOS] = viewModelScope.launch {
            when (val result = repository.getMoreChannelTabItems(videosSection, nextPage)) {
                is ExtractorResult.Success -> {
                    val existingUrls = videosTab.videos.mapTo(mutableSetOf()) { it.url }
                    val merged = videosTab.videos + result.data.videos.filterNot { it.url in existingUrls }
                    val regrouped = ChannelVideoGrouper.groupVideos(merged)
                    val nextSectionCount = if (regrouped.size > currentShelf.visibleSectionCount) {
                        (currentShelf.visibleSectionCount + OLDER_SECTIONS_STEP).coerceAtMost(regrouped.size)
                    } else {
                        currentShelf.visibleSectionCount
                    }
                    updateTabState(ChannelSectionType.VIDEOS) {
                        it.copy(
                            isLoadingMore = false,
                            videos = merged,
                            nextPage = result.data.nextPage,
                            errorMessage = null
                        )
                    }
                    _uiState.update {
                        it.copy(
                            videosShelfState = it.videosShelfState.copy(
                                groupedSections = regrouped,
                                visibleSectionCount = nextSectionCount,
                                isLoadingOlderSections = false,
                                paginationError = null
                            )
                        )
                    }
                }
                is ExtractorResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            videosShelfState = it.videosShelfState.copy(
                                isLoadingOlderSections = false,
                                paginationError = result.error.message
                            )
                        )
                    }
                }
            }
        }
    }

    fun loadMoreActiveTab() {
        val type = _uiState.value.selectedSectionType
        if (type == ChannelSectionType.ABOUT || type == ChannelSectionType.VIDEOS) return
        val section = _uiState.value.details?.sections?.firstOrNull { it.type == type } ?: return
        val tabState = _uiState.value.tabStates[type] ?: return
        val nextPage = tabState.nextPage ?: return
        if (tabState.isLoading || tabState.isLoadingMore) return

        tabJobs[type]?.cancel()
        updateTabState(type) { it.copy(isLoadingMore = true, errorMessage = null) }

        tabJobs[type] = viewModelScope.launch {
            when (val result = repository.getMoreChannelTabItems(section, nextPage)) {
                is ExtractorResult.Success -> {
                    val data = result.data
                    updateTabState(type) { current ->
                        val existingVideoUrls = current.videos.mapTo(mutableSetOf()) { it.url }
                        val existingPlaylistUrls = current.playlists.mapTo(mutableSetOf()) { it.url }
                        current.copy(
                            isLoadingMore = false,
                            videos = current.videos + data.videos.filterNot { it.url in existingVideoUrls },
                            playlists = current.playlists + data.playlists.filterNot { it.url in existingPlaylistUrls },
                            nextPage = data.nextPage,
                            errorMessage = null
                        )
                    }
                }
                is ExtractorResult.Failure -> {
                    updateTabState(type) {
                        it.copy(isLoadingMore = false, errorMessage = result.error.message)
                    }
                }
            }
        }
    }

    fun toggleFollow() {
        val details = _uiState.value.details ?: return
        followingStore.toggleFollow(details)
    }

    private fun loadChannelDetails() {
        detailsJob?.cancel()
        _uiState.update { it.copy(isLoadingDetails = true, detailsError = null) }

        detailsJob = viewModelScope.launch {
            when (val result = repository.getChannelDetails(channelUrl)) {
                is ExtractorResult.Success -> {
                    val data = result.data
                    val firstSection = data.sections.firstOrNull()?.type ?: ChannelSectionType.ABOUT
                    val initialVideosTab = ChannelTabUiState(
                        hasLoaded = data.videos.isNotEmpty() || data.sections.none { it.type == ChannelSectionType.VIDEOS },
                        videos = data.videos,
                        nextPage = data.nextVideosPage
                    )
                    val isFollowed = followingStore.followed.value.any {
                        it.url == channelUrl || it.url == data.url || (data.id.isNotBlank() && it.id == data.id)
                    }
                    _uiState.update { current ->
                        val nextSelected = if (data.sections.any { it.type == current.selectedSectionType }) {
                            current.selectedSectionType
                        } else {
                            firstSection
                        }
                        val updatedTabs = current.tabStates.toMutableMap().apply {
                            if (data.sections.any { it.type == ChannelSectionType.VIDEOS }) {
                                put(ChannelSectionType.VIDEOS, initialVideosTab)
                            }
                        }
                        val grouped = ChannelVideoGrouper.groupVideos(data.videos)
                        current.copy(
                            isLoadingDetails = false,
                            details = data,
                            detailsError = null,
                            selectedSectionType = nextSelected,
                            isFollowing = isFollowed,
                            tabStates = updatedTabs,
                            videosShelfState = current.videosShelfState.copy(
                                groupedSections = grouped
                            )
                        )
                    }
                    val activeType = _uiState.value.selectedSectionType
                    if (activeType != ChannelSectionType.ABOUT &&
                        _uiState.value.tabStates[activeType]?.hasLoaded != true
                    ) {
                        loadTabContent(activeType)
                    }
                }
                is ExtractorResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoadingDetails = false,
                            detailsError = result.error.message
                        )
                    }
                }
            }
        }
    }

    private fun loadTabContent(type: ChannelSectionType) {
        val section = _uiState.value.details?.sections?.firstOrNull { it.type == type } ?: return
        tabJobs[type]?.cancel()
        updateTabState(type) { it.copy(isLoading = true, errorMessage = null) }

        tabJobs[type] = viewModelScope.launch {
            when (val result = repository.getChannelTabContent(section)) {
                is ExtractorResult.Success -> {
                    val data = result.data
                    updateTabState(type) {
                        ChannelTabUiState(
                            hasLoaded = true,
                            isLoading = false,
                            videos = data.videos,
                            playlists = data.playlists,
                            nextPage = data.nextPage,
                            errorMessage = null
                        )
                    }
                    if (type == ChannelSectionType.VIDEOS) {
                        val grouped = ChannelVideoGrouper.groupVideos(data.videos)
                        _uiState.update {
                            it.copy(
                                videosShelfState = it.videosShelfState.copy(
                                    groupedSections = grouped
                                )
                            )
                        }
                    }
                }
                is ExtractorResult.Failure -> {
                    updateTabState(type) {
                        it.copy(
                            hasLoaded = true,
                            isLoading = false,
                            errorMessage = result.error.message
                        )
                    }
                }
            }
        }
    }

    private fun updateTabState(
        type: ChannelSectionType,
        transform: (ChannelTabUiState) -> ChannelTabUiState
    ) {
        _uiState.update { state ->
            val currentMap = state.tabStates.toMutableMap()
            val current = currentMap[type] ?: ChannelTabUiState()
            currentMap[type] = transform(current)
            state.copy(tabStates = currentMap)
        }
    }

    class Factory(
        private val channelUrl: String,
        private val repository: ExtractorRepository,
        private val followingStore: FollowingStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChannelViewModel(channelUrl, repository, followingStore) as T
        }
    }

    companion object {
        const val INITIAL_VISIBLE_SECTIONS = 3
        const val INITIAL_VISIBLE_VIDEOS_PER_SECTION = 5
        const val VIDEOS_EXPAND_STEP = 5
        const val OLDER_SECTIONS_STEP = 2
        private const val MAX_BOUNDED_PAGES_PER_MORE = 2
    }
}
