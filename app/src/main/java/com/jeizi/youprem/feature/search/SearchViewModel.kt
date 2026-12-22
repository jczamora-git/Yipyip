package com.jeizi.youprem.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jeizi.youprem.data.local.SearchHistoryStore
import com.jeizi.youprem.data.local.WatchHistoryStore
import com.jeizi.youprem.data.model.ExtractorResult
import com.jeizi.youprem.data.repository.ExtractorRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SearchViewModel(
    private val repository: ExtractorRepository,
    private val historyStore: SearchHistoryStore? = null,
    private val watchHistoryStore: WatchHistoryStore? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SearchUiState(
            recentSearches = historyStore?.recentQueries?.value.orEmpty(),
            recentlyWatched = watchHistoryStore?.entries?.value.orEmpty().take(8)
        )
    )
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        if (historyStore != null) {
            viewModelScope.launch {
                historyStore.recentQueries.collect { queries ->
                    _uiState.update { it.copy(recentSearches = queries) }
                }
            }
        }
        if (watchHistoryStore != null) {
            viewModelScope.launch {
                watchHistoryStore.entries.collect { entries ->
                    _uiState.update { it.copy(recentlyWatched = entries.take(8)) }
                }
            }
        }
    }

    fun onQueryChanged(query: String) {
        _uiState.update { it.copy(query = query) }
    }

    fun clearQuery() {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                query = "",
                hasSearched = false,
                isLoading = false,
                results = emptyList(),
                errorMessage = null
            )
        }
    }

    fun searchWithQuery(query: String) {
        _uiState.update { it.copy(query = query) }
        submitSearch()
    }

    fun removeHistoryItem(query: String) {
        historyStore?.removeQuery(query)
    }

    fun clearHistory() {
        historyStore?.clearAll()
    }

    fun removeRecentlyWatched(url: String) {
        watchHistoryStore?.removeEntry(url)
    }

    fun clearRecentlyWatched() {
        watchHistoryStore?.clearAll()
    }

    fun submitSearch() {
        val currentQuery = _uiState.value.query.trim()
        if (currentQuery.isEmpty()) return

        historyStore?.addQuery(currentQuery)

        searchJob?.cancel()
        _uiState.update {
            it.copy(
                isLoading = true,
                hasSearched = true,
                errorMessage = null
            )
        }

        searchJob = viewModelScope.launch {
            when (val result = repository.searchVideos(currentQuery)) {
                is ExtractorResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            results = result.data,
                            errorMessage = null
                        )
                    }
                }
                is ExtractorResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            results = emptyList(),
                            errorMessage = result.error.message
                        )
                    }
                }
            }
        }
    }

    class Factory(
        private val repository: ExtractorRepository,
        private val historyStore: SearchHistoryStore? = null,
        private val watchHistoryStore: WatchHistoryStore? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SearchViewModel(repository, historyStore, watchHistoryStore) as T
        }
    }
}
