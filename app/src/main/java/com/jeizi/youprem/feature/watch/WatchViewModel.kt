package com.jeizi.youprem.feature.watch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jeizi.youprem.data.local.SavedVideosStore
import com.jeizi.youprem.data.model.CommentItem
import com.jeizi.youprem.data.model.ExtractorResult
import com.jeizi.youprem.data.model.PlaybackSource
import com.jeizi.youprem.data.model.VideoDetails
import com.jeizi.youprem.data.repository.ExtractorRepository
import com.jeizi.youprem.player.controller.StreamSelector
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.Page

data class RepliesUiState(
    val isExpanded: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val replies: List<CommentItem> = emptyList(),
    val nextPage: Page? = null,
    val errorMessage: String? = null
)

data class CommentsUiState(
    val hasLoaded: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isDisabled: Boolean = false,
    val totalCount: Int = -1,
    val comments: List<CommentItem> = emptyList(),
    val nextPage: Page? = null,
    val errorMessage: String? = null,
    val repliesByCommentId: Map<String, RepliesUiState> = emptyMap()
)

data class WatchUiState(
    val currentVideoUrl: String = "",
    val isLoading: Boolean = true,
    val details: VideoDetails? = null,
    val playbackSource: PlaybackSource? = null,
    val errorMessage: String? = null,
    val isSaved: Boolean = false,
    val commentsState: CommentsUiState = CommentsUiState()
)

/**
 * Manages video extraction, local save state, and lazy read-only comments/replies
 * for the integrated Watch Page without blocking inline or fullscreen playback.
 */
class WatchViewModel(
    initialVideoUrl: String,
    private val repository: ExtractorRepository,
    private val savedVideosStore: SavedVideosStore? = null,
    restoredDetails: VideoDetails? = null,
    restoredSource: PlaybackSource? = null
) : ViewModel() {

    private val hasRestoredSession = restoredDetails != null && restoredSource != null

    private val _uiState = MutableStateFlow(
        WatchUiState(
            currentVideoUrl = restoredDetails?.url ?: initialVideoUrl,
            isLoading = !hasRestoredSession,
            details = restoredDetails,
            playbackSource = restoredSource,
            isSaved = savedVideosStore?.isSaved(restoredDetails?.url ?: initialVideoUrl) == true
        )
    )
    val uiState: StateFlow<WatchUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var commentsJob: Job? = null
    private var loadMoreCommentsJob: Job? = null
    private val replyJobs = mutableMapOf<String, Job>()

    init {
        if (!hasRestoredSession) {
            loadVideo(initialVideoUrl)
        }
    }

    fun switchVideo(videoUrl: String) {
        if (videoUrl.isBlank()) return
        if (videoUrl == _uiState.value.currentVideoUrl && _uiState.value.details != null) return
        loadVideo(videoUrl)
    }

    fun retry() {
        loadVideo(_uiState.value.currentVideoUrl)
    }

    fun toggleSaved(): Boolean {
        val details = _uiState.value.details ?: return false
        val store = savedVideosStore ?: return false
        val nowSaved = store.toggleSave(details)
        _uiState.update { it.copy(isSaved = nowSaved) }
        return nowSaved
    }

    fun ensureCommentsLoaded() {
        val state = _uiState.value.commentsState
        if (state.hasLoaded || state.isLoading) return
        fetchComments(isRefresh = false)
    }

    fun refreshComments() {
        fetchComments(isRefresh = true)
    }

    fun loadMoreComments() {
        val state = _uiState.value.commentsState
        val nextPage = state.nextPage ?: return
        if (state.isLoadingMore || state.isLoading) return
        val videoUrl = _uiState.value.currentVideoUrl

        loadMoreCommentsJob?.cancel()
        _uiState.update {
            it.copy(
                commentsState = it.commentsState.copy(isLoadingMore = true, errorMessage = null)
            )
        }

        loadMoreCommentsJob = viewModelScope.launch {
            when (val result = repository.getMoreComments(videoUrl, nextPage)) {
                is ExtractorResult.Success -> {
                    if (_uiState.value.currentVideoUrl != videoUrl) return@launch
                    _uiState.update { current ->
                        val existingIds = current.commentsState.comments.mapTo(mutableSetOf()) { it.id }
                        val deduped = result.data.comments.filterNot { it.id in existingIds }
                        current.copy(
                            commentsState = current.commentsState.copy(
                                isLoadingMore = false,
                                comments = current.commentsState.comments + deduped,
                                nextPage = result.data.nextPage
                            )
                        )
                    }
                }
                is ExtractorResult.Failure -> {
                    if (_uiState.value.currentVideoUrl != videoUrl) return@launch
                    _uiState.update {
                        it.copy(
                            commentsState = it.commentsState.copy(
                                isLoadingMore = false,
                                errorMessage = result.error.message
                            )
                        )
                    }
                }
            }
        }
    }

    fun toggleReplies(comment: CommentItem) {
        val currentMap = _uiState.value.commentsState.repliesByCommentId
        val existing = currentMap[comment.id]

        if (existing != null && existing.isExpanded) {
            updateReplyState(comment.id) { it.copy(isExpanded = false) }
            return
        }

        if (existing != null && existing.replies.isNotEmpty()) {
            updateReplyState(comment.id) { it.copy(isExpanded = true, errorMessage = null) }
            return
        }

        val repliesPage = comment.repliesPage ?: return
        val videoUrl = _uiState.value.currentVideoUrl
        replyJobs[comment.id]?.cancel()
        updateReplyState(comment.id) {
            RepliesUiState(isExpanded = true, isLoading = true)
        }

        replyJobs[comment.id] = viewModelScope.launch {
            when (val result = repository.getCommentReplies(videoUrl, repliesPage)) {
                is ExtractorResult.Success -> {
                    if (_uiState.value.currentVideoUrl != videoUrl) return@launch
                    updateReplyState(comment.id) {
                        it.copy(
                            isExpanded = true,
                            isLoading = false,
                            replies = result.data.comments,
                            nextPage = result.data.nextPage,
                            errorMessage = null
                        )
                    }
                }
                is ExtractorResult.Failure -> {
                    if (_uiState.value.currentVideoUrl != videoUrl) return@launch
                    updateReplyState(comment.id) {
                        it.copy(
                            isExpanded = true,
                            isLoading = false,
                            errorMessage = result.error.message
                        )
                    }
                }
            }
        }
    }

    fun loadMoreReplies(comment: CommentItem) {
        val replyState = _uiState.value.commentsState.repliesByCommentId[comment.id] ?: return
        val nextPage = replyState.nextPage ?: return
        if (replyState.isLoadingMore || replyState.isLoading) return
        val videoUrl = _uiState.value.currentVideoUrl

        replyJobs[comment.id]?.cancel()
        updateReplyState(comment.id) { it.copy(isLoadingMore = true, errorMessage = null) }

        replyJobs[comment.id] = viewModelScope.launch {
            when (val result = repository.getCommentReplies(videoUrl, nextPage)) {
                is ExtractorResult.Success -> {
                    if (_uiState.value.currentVideoUrl != videoUrl) return@launch
                    updateReplyState(comment.id) { current ->
                        val existingIds = current.replies.mapTo(mutableSetOf()) { it.id }
                        val deduped = result.data.comments.filterNot { it.id in existingIds }
                        current.copy(
                            isLoadingMore = false,
                            replies = current.replies + deduped,
                            nextPage = result.data.nextPage
                        )
                    }
                }
                is ExtractorResult.Failure -> {
                    if (_uiState.value.currentVideoUrl != videoUrl) return@launch
                    updateReplyState(comment.id) {
                        it.copy(
                            isLoadingMore = false,
                            errorMessage = result.error.message
                        )
                    }
                }
            }
        }
    }

    private fun fetchComments(isRefresh: Boolean) {
        val videoUrl = _uiState.value.currentVideoUrl
        commentsJob?.cancel()
        loadMoreCommentsJob?.cancel()
        _uiState.update {
            it.copy(
                commentsState = it.commentsState.copy(
                    isLoading = !isRefresh,
                    isRefreshing = isRefresh,
                    errorMessage = null
                )
            )
        }

        commentsJob = viewModelScope.launch {
            when (val result = repository.getComments(videoUrl)) {
                is ExtractorResult.Success -> {
                    if (_uiState.value.currentVideoUrl != videoUrl) return@launch
                    val page = result.data
                    _uiState.update {
                        it.copy(
                            commentsState = CommentsUiState(
                                hasLoaded = true,
                                isLoading = false,
                                isRefreshing = false,
                                isDisabled = page.isDisabled,
                                totalCount = page.totalCount,
                                comments = page.comments,
                                nextPage = page.nextPage
                            )
                        )
                    }
                }
                is ExtractorResult.Failure -> {
                    if (_uiState.value.currentVideoUrl != videoUrl) return@launch
                    _uiState.update {
                        it.copy(
                            commentsState = it.commentsState.copy(
                                hasLoaded = true,
                                isLoading = false,
                                isRefreshing = false,
                                errorMessage = result.error.message
                            )
                        )
                    }
                }
            }
        }
    }

    private fun cancelCommentRequests() {
        commentsJob?.cancel()
        loadMoreCommentsJob?.cancel()
        replyJobs.values.forEach { it.cancel() }
        replyJobs.clear()
    }

    private fun updateReplyState(commentId: String, transform: (RepliesUiState) -> RepliesUiState) {
        _uiState.update { state ->
            val currentMap = state.commentsState.repliesByCommentId
            val currentReplyState = currentMap[commentId] ?: RepliesUiState()
            val updatedMap = currentMap.toMutableMap().apply {
                put(commentId, transform(currentReplyState))
            }
            state.copy(
                commentsState = state.commentsState.copy(repliesByCommentId = updatedMap)
            )
        }
    }

    private fun loadVideo(videoUrl: String) {
        loadJob?.cancel()
        cancelCommentRequests()
        _uiState.update {
            it.copy(
                currentVideoUrl = videoUrl,
                isLoading = true,
                details = null,
                playbackSource = null,
                errorMessage = null,
                isSaved = savedVideosStore?.isSaved(videoUrl) == true,
                commentsState = CommentsUiState()
            )
        }

        loadJob = viewModelScope.launch {
            when (val result = repository.getVideoDetails(videoUrl)) {
                is ExtractorResult.Success -> {
                    val details = result.data
                    val source = StreamSelector.selectBestPlaybackSource(details)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            details = details,
                            playbackSource = source,
                            isSaved = savedVideosStore?.isSaved(details.url) == true,
                            errorMessage = if (source == null) {
                                "No playable streams were found for this video."
                            } else {
                                null
                            }
                        )
                    }
                }
                is ExtractorResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            details = null,
                            playbackSource = null,
                            errorMessage = result.error.message
                        )
                    }
                }
            }
        }
    }

    class Factory(
        private val initialVideoUrl: String,
        private val repository: ExtractorRepository,
        private val savedVideosStore: SavedVideosStore? = null,
        private val restoredDetails: VideoDetails? = null,
        private val restoredSource: PlaybackSource? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WatchViewModel(
                initialVideoUrl = initialVideoUrl,
                repository = repository,
                savedVideosStore = savedVideosStore,
                restoredDetails = restoredDetails,
                restoredSource = restoredSource
            ) as T
        }
    }
}
