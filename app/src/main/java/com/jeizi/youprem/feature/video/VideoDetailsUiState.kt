package com.jeizi.youprem.feature.video

import com.jeizi.youprem.data.model.PlaybackSource
import com.jeizi.youprem.data.model.VideoDetails

data class VideoDetailsUiState(
    val isLoading: Boolean = true,
    val details: VideoDetails? = null,
    val selectedSource: PlaybackSource? = null,
    val errorMessage: String? = null
)
