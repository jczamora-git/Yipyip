package com.jeizi.youprem.feature.video

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jeizi.youprem.data.model.ExtractorResult
import com.jeizi.youprem.data.repository.ExtractorRepository
import com.jeizi.youprem.player.controller.StreamSelector
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class VideoDetailsViewModel(
    private val videoUrl: String,
    private val repository: ExtractorRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(VideoDetailsUiState(isLoading = true))
    val uiState: StateFlow<VideoDetailsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadDetails()
    }

    fun loadDetails() {
        loadJob?.cancel()
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        loadJob = viewModelScope.launch {
            when (val result = repository.getVideoDetails(videoUrl)) {
                is ExtractorResult.Success -> {
                    val details = result.data
                    val source = StreamSelector.selectBestPlaybackSource(details)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            details = details,
                            selectedSource = source,
                            errorMessage = null
                        )
                    }
                }
                is ExtractorResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            details = null,
                            selectedSource = null,
                            errorMessage = result.error.message
                        )
                    }
                }
            }
        }
    }

    class Factory(
        private val videoUrl: String,
        private val repository: ExtractorRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VideoDetailsViewModel(videoUrl, repository) as T
        }
    }
}
