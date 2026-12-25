package com.jeizi.youprem.feature.discover

import com.jeizi.youprem.data.local.WatchHistoryEntry
import com.jeizi.youprem.data.model.FollowedCreator
import com.jeizi.youprem.data.model.VideoSummary

data class FavoriteCreatorShelfUiModel(
    val creator: FollowedCreator,
    val videos: List<VideoSummary> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val errorMessage: String? = null
)

sealed interface DiscoverFilter {
    data object ForYou : DiscoverFilter
    data class Interest(val interestId: String) : DiscoverFilter
}

data class DiscoverCategory(
    val id: String,
    val label: String,
    val searchQuery: String
)

val DISCOVER_CATEGORIES = listOf(
    DiscoverCategory("music", "Music", "official music video"),
    DiscoverCategory("gaming", "Gaming", "gaming highlights"),
    DiscoverCategory("technology", "Technology", "technology review"),
    DiscoverCategory("entertainment", "Entertainment", "entertainment"),
    DiscoverCategory("education", "Education", "science explained"),
    DiscoverCategory("podcasts", "Podcasts", "podcast full episode")
)

data class DiscoverShelfUiModel(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val videos: List<VideoSummary>,
    val seeAllQuery: String? = null,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: Boolean = false
)

data class DiscoverUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isFilterLoading: Boolean = false,
    val isPersonalized: Boolean = false,
    val hasPreferencesConfigured: Boolean = false,
    val activeFilter: DiscoverFilter = DiscoverFilter.ForYou,
    val categoryPills: List<DiscoverCategory> = DISCOVER_CATEGORIES,
    val heroEyebrowLabel: String = "FEATURED",
    val featuredVideos: List<VideoSummary> = emptyList(),
    val favoriteCreatorShelves: List<FavoriteCreatorShelfUiModel> = emptyList(),
    val fromYourCreators: List<VideoSummary> = emptyList(),
    val interestShelves: List<DiscoverShelfUiModel> = emptyList(),
    val continueWatching: List<WatchHistoryEntry> = emptyList(),
    val becauseYouWatched: List<VideoSummary> = emptyList(),
    val inspiredBySearches: List<VideoSummary> = emptyList(),
    val trendingVideos: List<VideoSummary> = emptyList(),
    val errorMessage: String? = null,
    val refreshErrorMessage: String? = null,
    val emptyFilterMessage: String? = null,
    val savedUrls: Set<String> = emptySet()
) {
    val hasAnyContent: Boolean
        get() = featuredVideos.isNotEmpty() ||
            fromYourCreators.isNotEmpty() ||
            interestShelves.any { it.videos.isNotEmpty() } ||
            continueWatching.isNotEmpty() ||
            becauseYouWatched.isNotEmpty() ||
            inspiredBySearches.isNotEmpty() ||
            trendingVideos.isNotEmpty()
}
