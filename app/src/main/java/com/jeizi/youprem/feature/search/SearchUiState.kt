package com.jeizi.youprem.feature.search

import com.jeizi.youprem.data.local.WatchHistoryEntry
import com.jeizi.youprem.data.model.VideoSummary

data class SearchUiState(
    val query: String = "",
    val hasSearched: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingSuggestions: Boolean = false,
    val suggestions: List<String> = emptyList(),
    val suggestionsError: Boolean = false,
    val results: List<VideoSummary> = emptyList(),
    val hasMoreResults: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: String? = null,
    val recentSearches: List<String> = emptyList(),
    val recentlyWatched: List<WatchHistoryEntry> = emptyList(),
    val errorMessage: String? = null
)
