package com.jeizi.youprem.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jeizi.youprem.data.local.SearchHistoryStore
import com.jeizi.youprem.data.local.WatchHistoryStore
import com.jeizi.youprem.data.model.ExtractorResult
import com.jeizi.youprem.data.repository.ExtractorRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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

    private data class CachedSuggestions(
        val items: List<String>,
        val fetchedAtMs: Long
    )

    private val _uiState = MutableStateFlow(
        SearchUiState(
            recentSearches = historyStore?.recentQueries?.value.orEmpty(),
            recentlyWatched = watchHistoryStore?.entries?.value.orEmpty().take(8)
        )
    )
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var suggestionJob: Job? = null
    private var suggestionGeneration: Long = 0L

    // Bounded in-memory LRU cache (never caches failures as empty results).
    private val suggestionCache = object : LinkedHashMap<String, CachedSuggestions>(MAX_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedSuggestions>?): Boolean {
            return size > MAX_CACHE_ENTRIES
        }
    }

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
        val trimmed = query.trim()
        val prevTrimmed = _uiState.value.query.trim()

        _uiState.update {
            it.copy(
                query = query,
                hasSearched = if (trimmed != prevTrimmed) false else it.hasSearched,
                errorMessage = if (trimmed != prevTrimmed) null else it.errorMessage
            )
        }

        if (trimmed.isEmpty()) {
            cancelSuggestions()
            _uiState.update {
                it.copy(
                    hasSearched = false,
                    isLoading = false,
                    isLoadingSuggestions = false,
                    suggestions = emptyList(),
                    suggestionsError = false,
                    results = emptyList(),
                    errorMessage = null
                )
            }
            return
        }

        requestSuggestionsDebounced(trimmed)
    }

    fun fillQueryFromSuggestion(suggestion: String) {
        val trimmed = suggestion.trim()
        if (trimmed.isEmpty()) return
        _uiState.update {
            it.copy(
                query = trimmed,
                hasSearched = false,
                errorMessage = null
            )
        }
        requestSuggestionsDebounced(trimmed)
    }

    private fun requestSuggestionsDebounced(trimmedQuery: String) {
        val normalized = trimmedQuery.lowercase()
        val now = System.currentTimeMillis()
        val cached = suggestionCache[normalized]
        if (cached != null && now - cached.fetchedAtMs < SUGGESTION_CACHE_TTL_MS) {
            suggestionJob?.cancel()
            suggestionGeneration++
            _uiState.update {
                it.copy(
                    isLoadingSuggestions = false,
                    suggestions = cached.items,
                    suggestionsError = false
                )
            }
            return
        }

        val gen = ++suggestionGeneration
        suggestionJob?.cancel()
        _uiState.update {
            it.copy(
                isLoadingSuggestions = true,
                suggestionsError = false
            )
        }

        suggestionJob = viewModelScope.launch {
            delay(SUGGESTION_DEBOUNCE_MS)
            val result = try {
                repository.getSearchSuggestions(trimmedQuery)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }

            // Reject stale results if query changed while request was in flight.
            if (gen != suggestionGeneration) return@launch
            if (_uiState.value.query.trim().lowercase() != normalized) return@launch

            when (result) {
                is ExtractorResult.Success -> {
                    val items = result.data.take(MAX_SUGGESTIONS)
                    suggestionCache[normalized] = CachedSuggestions(
                        items = items,
                        fetchedAtMs = System.currentTimeMillis()
                    )
                    _uiState.update {
                        it.copy(
                            isLoadingSuggestions = false,
                            suggestions = items,
                            suggestionsError = false
                        )
                    }
                }
                else -> {
                    // Never cache failed responses as empty successful suggestions.
                    _uiState.update {
                        it.copy(
                            isLoadingSuggestions = false,
                            suggestions = emptyList(),
                            suggestionsError = true
                        )
                    }
                }
            }
        }
    }

    private fun cancelSuggestions() {
        suggestionJob?.cancel()
        suggestionJob = null
        suggestionGeneration++
    }

    fun clearQuery() {
        searchJob?.cancel()
        cancelSuggestions()
        _uiState.update {
            it.copy(
                query = "",
                hasSearched = false,
                isLoading = false,
                isLoadingSuggestions = false,
                suggestions = emptyList(),
                suggestionsError = false,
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

        cancelSuggestions()
        historyStore?.addQuery(currentQuery)

        searchJob?.cancel()
        _uiState.update {
            it.copy(
                isLoading = true,
                hasSearched = true,
                isLoadingSuggestions = false,
                suggestionsError = false,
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

    companion object {
        private const val SUGGESTION_DEBOUNCE_MS = 300L
        private const val MAX_SUGGESTIONS = 8
        private const val MAX_CACHE_ENTRIES = 32
        private const val SUGGESTION_CACHE_TTL_MS = 5 * 60 * 1000L
    }
}
