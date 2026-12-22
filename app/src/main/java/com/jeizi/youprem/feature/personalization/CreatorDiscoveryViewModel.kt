package com.jeizi.youprem.feature.personalization

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jeizi.youprem.data.local.FollowingStore
import com.jeizi.youprem.data.model.CreatorSummary
import com.jeizi.youprem.data.model.ExtractorResult
import com.jeizi.youprem.data.model.InterestCatalog
import com.jeizi.youprem.data.repository.ExtractorRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CreatorDiscoveryUiState(
    val activeCategoryId: String? = null,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val isLoadingSuggestions: Boolean = false,
    val creators: List<CreatorSummary> = emptyList(),
    val errorMessage: String? = null
)

/**
 * Discovers real YouTube creators via NewPipeExtractor CHANNELS filter.
 * Caches results per query and cancels stale requests cleanly.
 */
class CreatorDiscoveryViewModel(
    private val repository: ExtractorRepository,
    private val followingStore: FollowingStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreatorDiscoveryUiState())
    val uiState: StateFlow<CreatorDiscoveryUiState> = _uiState.asStateFlow()

    private val queryCache = mutableMapOf<String, List<CreatorSummary>>()
    private var fetchJob: Job? = null

    fun loadSuggestionsForInterest(interestId: String) {
        if (_uiState.value.activeCategoryId == interestId &&
            _uiState.value.searchQuery.isBlank() &&
            _uiState.value.creators.isNotEmpty()
        ) {
            return
        }

        val interest = InterestCatalog.byId(interestId) ?: return
        val query = interest.creatorSearchQueries.firstOrNull() ?: "${interest.label} channels"
        _uiState.update {
            it.copy(
                activeCategoryId = interestId,
                searchQuery = "",
                isSearching = false,
                errorMessage = null
            )
        }
        fetchChannels(query, isManualSearch = false)
    }

    fun onQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun submitSearch() {
        val trimmed = _uiState.value.searchQuery.trim()
        if (trimmed.isEmpty()) {
            _uiState.value.activeCategoryId?.let(::loadSuggestionsForInterest)
            return
        }
        fetchChannels(trimmed, isManualSearch = true)
    }

    fun retry() {
        val query = _uiState.value.searchQuery.trim()
        if (query.isNotEmpty()) {
            fetchChannels(query, isManualSearch = true)
        } else {
            _uiState.value.activeCategoryId?.let { id ->
                val interest = InterestCatalog.byId(id) ?: return@let
                val fallbackQuery = interest.creatorSearchQueries.firstOrNull() ?: "${interest.label} channels"
                fetchChannels(fallbackQuery, isManualSearch = false)
            }
        }
    }

    fun toggleFollow(creator: CreatorSummary) {
        followingStore.toggleFollow(creator)
    }

    private fun fetchChannels(query: String, isManualSearch: Boolean) {
        val cacheKey = query.lowercase()
        queryCache[cacheKey]?.let { cached ->
            _uiState.update {
                it.copy(
                    isSearching = false,
                    isLoadingSuggestions = false,
                    creators = cached,
                    errorMessage = null
                )
            }
            return
        }

        fetchJob?.cancel()
        _uiState.update {
            it.copy(
                isSearching = isManualSearch,
                isLoadingSuggestions = !isManualSearch,
                errorMessage = null
            )
        }

        fetchJob = viewModelScope.launch {
            when (val result = repository.searchChannels(query)) {
                is ExtractorResult.Success -> {
                    queryCache[cacheKey] = result.data
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            isLoadingSuggestions = false,
                            creators = result.data,
                            errorMessage = null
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

    class Factory(
        private val repository: ExtractorRepository,
        private val followingStore: FollowingStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CreatorDiscoveryViewModel(repository, followingStore) as T
        }
    }
}
