package com.jeizi.youprem.player.controller

import android.content.Context
import android.net.Uri
import android.util.Log
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import com.jeizi.youprem.BuildConfig
import com.jeizi.youprem.core.design.Formatters
import com.jeizi.youprem.core.network.NetworkModule
import com.jeizi.youprem.data.local.WatchHistoryStore
import com.jeizi.youprem.data.model.AudioStreamFormat
import com.jeizi.youprem.data.model.PlaybackSource
import com.jeizi.youprem.data.model.SubtitleTrack
import com.jeizi.youprem.data.model.VideoDetails
import com.jeizi.youprem.data.model.VideoStreamFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference

val PLAYER_SPEED_OPTIONS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
private const val TEMP_BOOST_SPEED = 2.0f
private const val TAG = "YouPremPlayer"
private const val SURFACE_TAG = "YipyipVideoSurface"
private const val SCRUB_TAG = "YipyipScrubbing"
private const val PREVIEW_SEEK_THROTTLE_MS = 220L
private const val PREVIEW_SEEK_MIN_DELTA_MS = 350L

enum class ScrubSource {
    TIMELINE,
    PRECISE_SEEK
}

enum class VideoSurfaceOwner {
    NONE,
    WATCH,
    MINI_PLAYER,
    FULLSCREEN
}

enum class SpeedBoostState {
    NONE,
    TEMP_BOOST,
    LOCKED_BOOST
}

enum class VideoResizeMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom")
}

private data class HttpFailureInfo(
    val responseCode: Int,
    val failedTrack: String,
    val causeChain: String
)

data class PlayerUiState(
    val activeVideoUrl: String? = null,
    val title: String = "",
    val channelName: String = "",
    val thumbnailUrl: String? = null,
    val sourceLabel: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val isScrubbing: Boolean = false,
    val hasRenderedFirstFrame: Boolean = false,
    val hasRenderedFrameOnCurrentSurface: Boolean = false,
    val activeSurfaceOwner: VideoSurfaceOwner = VideoSurfaceOwner.NONE,
    val isEnded: Boolean = false,
    val positionMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val videoAspectRatio: Float = 16f / 9f,
    val resizeMode: VideoResizeMode = VideoResizeMode.FIT,
    val playbackSpeed: Float = 1.0f,
    val basePlaybackSpeed: Float = 1.0f,
    val speedBoostState: SpeedBoostState = SpeedBoostState.NONE,
    val availableDetails: VideoDetails? = null,
    val selectedVideoUrl: String? = null,
    val selectedAudioUrl: String? = null,
    val selectedSubtitle: SubtitleTrack? = null,
    val subtitleCues: List<Cue> = emptyList(),
    val errorMessage: String? = null,
    val qualityErrorTitle: String? = null,
    val isQualitySwitchError: Boolean = false,
    val isAutoQualityMode: Boolean = true,
    val qualityRecoveryMessage: String? = null,
    val debugDiagnostic: String? = null
) {
    val hasActiveMedia: Boolean
        get() = !activeVideoUrl.isNullOrBlank() && title.isNotBlank()

    val isTempSpeedActive: Boolean
        get() = speedBoostState == SpeedBoostState.TEMP_BOOST

    val isSpeedLocked: Boolean
        get() = speedBoostState == SpeedBoostState.LOCKED_BOOST
}

/**
 * Encapsulates Media3 ExoPlayer lifecycle, stream preparation, track switching,
 * resize modes, and playback controls independently of Jetpack Compose UI.
 */
@OptIn(UnstableApi::class)
class YouPremPlayerController(
    context: Context,
    private var onRefreshSource: (suspend (videoUrl: String) -> PlaybackSource?)? = null,
    private var watchHistoryStore: WatchHistoryStore? = null
) {
    val instanceId: String = Integer.toHexString(System.identityHashCode(this))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var progressJob: Job? = null
    private var refreshJob: Job? = null
    private var currentVideoUrl: String? = null
    private var currentSource: PlaybackSource? = null
    private var currentDetails: VideoDetails? = null
    private var selectedVideoStream: VideoStreamFormat? = null
    private var selectedAudioStream: AudioStreamFormat? = null
    private var selectedSubtitleTrack: SubtitleTrack? = null
    private var currentTitle: String = ""
    private var lastSavedPositionMs: Long = 0L
    private var lastHistoryWriteMs: Long = 0L
    private var hasRecordedHistoryStart: Boolean = false
    private var wasPlayingBeforePause: Boolean = true
    private var basePlaybackSpeed: Float = 1.0f
    private var speedBoostState: SpeedBoostState = SpeedBoostState.NONE
    private var hasAttemptedAutoRefresh: Boolean = false
    private var hasAttemptedFormatFallback: Boolean = false
    private val rejectedStreamUrls = mutableSetOf<String>()
    private val recoveryCoordinator = QualityRecoveryCoordinator()
    private var lastWorkingSource: PlaybackSource? = null
    private var lastWorkingVideoStream: VideoStreamFormat? = null
    private var lastWorkingAudioStream: AudioStreamFormat? = null
    private var isAutoQualityMode: Boolean = true
    private var pendingRecoveryBanner: String? = null
    private var recoveryBannerJob: Job? = null
    private var isFullscreenActive: Boolean = false
    private var isReleased: Boolean = false
    private var boundTextureView: WeakReference<TextureView>? = null
    private var activeSurfaceOwner: VideoSurfaceOwner = VideoSurfaceOwner.NONE
    private var surfaceGeneration: Long = 0L
    private var lastRenderedSurfaceGeneration: Long = -1L

    private var isScrubbingActive: Boolean = false
    private var scrubSource: ScrubSource? = null
    private var scrubSessionKey: String = ""
    private var scrubOriginPositionMs: Long = 0L
    private var scrubTargetPositionMs: Long = 0L
    private var scrubWasPlaying: Boolean = false
    private var lastPreviewSeekTargetMs: Long = -1L
    private var lastPreviewSeekAtMs: Long = 0L
    private var previewSeekJob: Job? = null

    private val dataSourceFactory = OkHttpDataSource.Factory(NetworkModule.okHttpClient)
        .setUserAgent(NetworkModule.USER_AGENT)

    val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            /* handleAudioFocus = */ true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()
    private val playerId: String = Integer.toHexString(System.identityHashCode(player))

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            Log.d(TAG, "[$instanceId/$playerId] onIsPlayingChanged: isPlaying=$isPlaying pos=${player.currentPosition}")
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                recordHistoryStartIfNeeded()
                startProgressUpdates()
            } else {
                stopProgressUpdates()
                syncProgress()
                flushHistoryPosition(ended = false)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val stateName = when (playbackState) {
                Player.STATE_IDLE -> "IDLE"
                Player.STATE_BUFFERING -> "BUFFERING"
                Player.STATE_READY -> "READY"
                Player.STATE_ENDED -> "ENDED"
                else -> playbackState.toString()
            }
            Log.d(TAG, "[$instanceId/$playerId] onPlaybackStateChanged: $stateName pos=${player.currentPosition} dur=${player.duration}")
            val isBuffering = playbackState == Player.STATE_BUFFERING
            val isEnded = playbackState == Player.STATE_ENDED
            if (playbackState == Player.STATE_READY && _uiState.value.errorMessage == null) {
                recordCurrentStreamAsWorking()
            }
            _uiState.update {
                it.copy(
                    isBuffering = isBuffering,
                    isEnded = isEnded,
                    durationMs = player.duration.coerceAtLeast(0L)
                )
            }
            syncProgress()
            if (isEnded) {
                flushHistoryPosition(ended = true)
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                val ratio = (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height
                logSurface(
                    "onVideoSizeChanged size=${videoSize.width}x${videoSize.height} ratio=$ratio " +
                        "owner=$activeSurfaceOwner fullscreen=$isFullscreenActive pos=${player.currentPosition}"
                )
                _uiState.update { it.copy(videoAspectRatio = ratio) }
            }
        }

        override fun onRenderedFirstFrame() {
            lastRenderedSurfaceGeneration = surfaceGeneration
            recordCurrentStreamAsWorking()
            logSurface(
                "onRenderedFirstFrame owner=$activeSurfaceOwner gen=$surfaceGeneration " +
                    "view=${viewId(boundTextureView?.get())} fullscreen=$isFullscreenActive " +
                    "pos=${player.currentPosition} fmt=${videoFormatSummary()}"
            )
            _uiState.update {
                it.copy(
                    hasRenderedFirstFrame = true,
                    hasRenderedFrameOnCurrentSurface = true
                )
            }
            pendingRecoveryBanner?.let { banner ->
                pendingRecoveryBanner = null
                showTransientRecoveryBanner(banner)
            }
        }

        override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
            logSurface(
                "onTracksChanged owner=$activeSurfaceOwner fmt=${videoFormatSummary()} " +
                    "videoSelected=${tracks.isTypeSelected(C.TRACK_TYPE_VIDEO)} " +
                    "audioSelected=${tracks.isTypeSelected(C.TRACK_TYPE_AUDIO)} " +
                    "pos=${player.currentPosition}"
            )
        }

        override fun onCues(cueGroup: CueGroup) {
            _uiState.update { it.copy(subtitleCues = cueGroup.cues) }
        }

        override fun onPlayerError(error: PlaybackException) {
            val failurePosMs = player.currentPosition.coerceAtLeast(lastSavedPositionMs)
            val wasPlaying = player.playWhenReady
            val httpInfo = extractHttpFailureInfo(error)
            val sourceType = currentSource?.let { sourceTypeName(it) } ?: "none"
            val causeChain = httpInfo?.causeChain ?: buildCauseChain(error)

            Log.e(
                TAG,
                "[$instanceId/$playerId] onPlayerError: code=${error.errorCodeName}(${error.errorCode}) " +
                    "http=${httpInfo?.responseCode ?: "n/a"} " +
                    "track=${httpInfo?.failedTrack ?: "unknown"} " +
                    "pos=$failurePosMs " +
                    "sourceType=$sourceType " +
                    "label=${currentSource?.let(::sourceLabel) ?: "none"} " +
                    "fullscreen=$isFullscreenActive " +
                    "autoRefreshAttempted=$hasAttemptedAutoRefresh " +
                    "causes=$causeChain"
            )

            if (speedBoostState == SpeedBoostState.TEMP_BOOST) {
                endTempSpeedBoost()
            }

            // Detect Media3 runtime binary mismatch (e.g. HlsMediaChunk / MediaChunk NoSuchMethodError).
            // Never confuse this with HTTP 403 or trigger an HTTP stream refresh retry.
            if (isBinaryCompatibilityError(error)) {
                val activeSource = currentSource
                val details = currentDetails
                if (activeSource is PlaybackSource.Hls && details != null) {
                    val nonHlsFallback = StreamSelector.selectBestPlaybackSource(
                        details = details,
                        avoidHls = true
                    )
                    if (nonHlsFallback != null && nonHlsFallback !is PlaybackSource.Hls) {
                        Log.w(TAG, "[$instanceId/$playerId] HLS binary mismatch; switching to compatible ${sourceTypeName(nonHlsFallback)}")
                        applyTrackSwitch(nonHlsFallback, failurePosMs, wasPlaying)
                        return
                    }
                }
                showPlaybackError(error, httpInfo = null, positionMs = failurePosMs)
                return
            }

            val failureKind = classifyPlaybackFailure(error, httpInfo)
            val failedKey = currentSource?.let(::primaryStreamUrl)
            val canAutoRefresh = currentVideoUrl != null && onRefreshSource != null
            val detailsRef = currentDetails

            if (failureKind == QualityRecoveryFailureKind.EXPIRED_OR_FORBIDDEN) {
                recordRejectedUrl(currentSource, httpInfo)
            } else if (!failedKey.isNullOrBlank()) {
                rejectedStreamUrls.add(failedKey)
            }

            val hasAutoFallback = detailsRef != null &&
                StreamSelector.selectFallbackPlaybackSource(
                    details = detailsRef,
                    rejectedUrls = rejectedStreamUrls,
                    preferredAudio = selectedAudioStream
                ) != null

            val action = recoveryCoordinator.nextAction(
                failedKey = failedKey,
                failureKind = failureKind,
                canRefreshUrl = canAutoRefresh,
                hasAutoFallback = hasAutoFallback
            )

            when (action) {
                is QualityRecoveryAction.RestorePrevious -> {
                    val prevSource = lastWorkingSource
                    if (prevSource != null && !isSourceUrlRejected(prevSource)) {
                        Log.w(TAG, "[$instanceId/$playerId] Quality switch failed; restoring previous working stream")
                        selectedVideoStream = lastWorkingVideoStream
                        selectedAudioStream = lastWorkingAudioStream
                        pendingRecoveryBanner = buildRecoveryBanner(lastWorkingVideoStream)
                        applyTrackSwitch(prevSource, failurePosMs, wasPlaying)
                        return
                    }
                    if (hasAutoFallback && attemptDistinctFormatFallback(failurePosMs, wasPlaying, isAutoFallback = true)) {
                        return
                    }
                    showPlaybackError(error, httpInfo, failurePosMs, qualitySwitchFailed = recoveryCoordinator.inQualitySwitch)
                }
                QualityRecoveryAction.RefreshStreamUrl -> {
                    attemptSingleStreamRefresh(
                        videoUrl = currentVideoUrl!!,
                        resumePositionMs = failurePosMs,
                        shouldResume = wasPlaying,
                        originalError = error,
                        httpInfo = httpInfo
                    )
                }
                QualityRecoveryAction.TryAutoFallback -> {
                    if (attemptDistinctFormatFallback(failurePosMs, wasPlaying, isAutoFallback = true)) {
                        return
                    }
                    showPlaybackError(error, httpInfo, failurePosMs, qualitySwitchFailed = recoveryCoordinator.inQualitySwitch)
                }
                QualityRecoveryAction.BoundedRetry -> {
                    val retrySource = currentSource
                    if (retrySource != null) {
                        Log.w(TAG, "[$instanceId/$playerId] Temporary network failure; performing bounded retry")
                        applyTrackSwitch(retrySource, failurePosMs, wasPlaying)
                        return
                    }
                    showPlaybackError(error, httpInfo, failurePosMs, qualitySwitchFailed = recoveryCoordinator.inQualitySwitch)
                }
                is QualityRecoveryAction.Fail -> {
                    showPlaybackError(
                        error = error,
                        httpInfo = httpInfo,
                        positionMs = failurePosMs,
                        qualitySwitchFailed = recoveryCoordinator.inQualitySwitch,
                        overrideTitle = action.title,
                        overrideMessage = action.message
                    )
                }
            }
        }
    }

    init {
        player.addListener(listener)
    }

    fun updateRefreshCallback(callback: (suspend (videoUrl: String) -> PlaybackSource?)?) {
        onRefreshSource = callback
    }

    fun updateWatchHistoryStore(store: WatchHistoryStore?) {
        watchHistoryStore = store
    }

    /**
     * Stops active playback and clears mini-player session state without releasing
     * the shared controller or clearing watch history / user preferences.
     */
    fun stopAndClear() {
        cancelScrubbing()
        flushHistoryPosition(ended = player.playbackState == Player.STATE_ENDED)
        refreshJob?.cancel()
        refreshJob = null
        stopProgressUpdates()
        player.stop()
        player.clearMediaItems()
        boundTextureView?.get()?.let { player.clearVideoTextureView(it) }
        boundTextureView = null
        activeSurfaceOwner = VideoSurfaceOwner.NONE
        currentVideoUrl = null
        currentSource = null
        currentDetails = null
        selectedVideoStream = null
        selectedAudioStream = null
        selectedSubtitleTrack = null
        currentTitle = ""
        hasRecordedHistoryStart = false
        lastHistoryWriteMs = 0L
        lastSavedPositionMs = 0L
        hasAttemptedAutoRefresh = false
        hasAttemptedFormatFallback = false
        rejectedStreamUrls.clear()
        recoveryCoordinator.resetForNewVideo()
        lastWorkingSource = null
        lastWorkingVideoStream = null
        lastWorkingAudioStream = null
        isAutoQualityMode = true
        pendingRecoveryBanner = null
        recoveryBannerJob?.cancel()
        recoveryBannerJob = null
        speedBoostState = SpeedBoostState.NONE
        _uiState.value = PlayerUiState()
    }

    fun isTextureViewBound(textureView: TextureView): Boolean {
        return !isReleased && boundTextureView?.get() === textureView
    }

    fun currentSurfaceOwner(): VideoSurfaceOwner = activeSurfaceOwner

    fun attachTextureView(
        textureView: TextureView,
        owner: VideoSurfaceOwner = VideoSurfaceOwner.WATCH,
        forceRebind: Boolean = false
    ) {
        if (isReleased) return
        val currentBound = boundTextureView?.get()
        val sameView = currentBound === textureView
        val sameOwner = activeSurfaceOwner == owner

        if (sameView && sameOwner && !forceRebind) {
            return
        }

        if (sameView && !sameOwner && !forceRebind) {
            // Same view transitioned between WATCH and FULLSCREEN — update owner without
            // disturbing ExoPlayer's active SurfaceTexture.
            activeSurfaceOwner = owner
            _uiState.update { it.copy(activeSurfaceOwner = owner) }
            logSurface(
                "ownerChanged view=${viewId(textureView)} owner=$owner gen=$surfaceGeneration " +
                    "available=${textureView.isAvailable} fullscreen=$isFullscreenActive pos=${player.currentPosition}"
            )
            return
        }

        val previousOwner = activeSurfaceOwner
        val previousView = currentBound
        boundTextureView = WeakReference(textureView)
        activeSurfaceOwner = owner
        surfaceGeneration++
        val gen = surfaceGeneration

        // When forcing a rebind on the exact same TextureView (e.g. its SurfaceTexture was
        // recreated after an orientation/surface lifecycle event), clear first so Media3
        // cannot treat setVideoTextureView(sameView) as a no-op.
        if (sameView && forceRebind) {
            player.clearVideoTextureView(textureView)
        }
        player.setVideoTextureView(textureView)

        _uiState.update {
            it.copy(
                activeSurfaceOwner = owner,
                hasRenderedFrameOnCurrentSurface = false
            )
        }

        logSurface(
            "attachTextureView view=${viewId(textureView)} prevView=${viewId(previousView)} " +
                "owner=$owner prevOwner=$previousOwner forceRebind=$forceRebind gen=$gen " +
                "attached=${textureView.isAttachedToWindow} available=${textureView.isAvailable} " +
                "fullscreen=$isFullscreenActive pos=${player.currentPosition} fmt=${videoFormatSummary()}"
        )
    }

    fun detachTextureView(
        textureView: TextureView,
        owner: VideoSurfaceOwner? = null
    ) {
        val currentBound = boundTextureView?.get()
        if (currentBound === textureView && (owner == null || activeSurfaceOwner == owner)) {
            val prevOwner = activeSurfaceOwner
            boundTextureView = null
            activeSurfaceOwner = VideoSurfaceOwner.NONE
            if (!isReleased) {
                player.clearVideoTextureView(textureView)
            }
            _uiState.update {
                it.copy(
                    activeSurfaceOwner = VideoSurfaceOwner.NONE,
                    hasRenderedFrameOnCurrentSurface = false
                )
            }
            logSurface(
                "detachTextureView cleared view=${viewId(textureView)} prevOwner=$prevOwner " +
                    "fullscreen=$isFullscreenActive pos=${player.currentPosition}"
            )
        } else {
            logSurface(
                "detachTextureView skipped stale view=${viewId(textureView)} reqOwner=$owner " +
                    "activeView=${viewId(currentBound)} activeOwner=$activeSurfaceOwner"
            )
        }
    }

    fun setFullscreenState(isFullscreen: Boolean) {
        if (isFullscreenActive == isFullscreen) return
        isFullscreenActive = isFullscreen
        logSurface(
            "setFullscreenState fullscreen=$isFullscreen owner=$activeSurfaceOwner " +
                "view=${viewId(boundTextureView?.get())} pos=${player.currentPosition} fmt=${videoFormatSummary()}"
        )
    }

    private fun viewId(view: TextureView?): String =
        view?.let { Integer.toHexString(System.identityHashCode(it)) } ?: "none"

    private fun videoFormatSummary(): String {
        val fmt = player.videoFormat ?: return "none"
        return "${fmt.sampleMimeType ?: "?"} ${fmt.width}x${fmt.height}@${fmt.frameRate.toInt()} codecs=${fmt.codecs ?: "?"}"
    }

    private fun logSurface(message: String) {
        if (BuildConfig.DEBUG) {
            Log.d(SURFACE_TAG, "[$instanceId/$playerId] $message")
        }
    }

    fun setResizeMode(mode: VideoResizeMode) {
        _uiState.update { it.copy(resizeMode = mode) }
    }

    fun cycleResizeMode() {
        val values = VideoResizeMode.entries
        val next = values[(_uiState.value.resizeMode.ordinal + 1) % values.size]
        setResizeMode(next)
    }

    fun currentDetailsSnapshot(): VideoDetails? = currentDetails

    fun currentSourceSnapshot(): PlaybackSource? = currentSource

    fun isSameActiveVideo(videoUrl: String?, videoId: String? = null): Boolean {
        if (player.playbackState == Player.STATE_IDLE || _uiState.value.errorMessage != null) return false
        if (currentSource == null) return false
        val activeKey = canonicalVideoKey(currentVideoUrl, currentDetails?.id)
        val requestedKey = canonicalVideoKey(videoUrl, videoId)
        return activeKey.isNotBlank() && requestedKey.isNotBlank() && activeKey == requestedKey
    }

    private fun canonicalVideoKey(url: String?, id: String?): String {
        val cleanId = id?.trim().orEmpty()
        if (cleanId.isNotEmpty() && !cleanId.startsWith("http")) return cleanId
        val rawUrl = url?.trim().orEmpty()
        if (rawUrl.isEmpty()) return ""
        val vParam = Regex("[?&]v=([A-Za-z0-9_-]{6,})").find(rawUrl)?.groupValues?.getOrNull(1)
        if (!vParam.isNullOrBlank()) return vParam
        val shortMatch = Regex("youtu\\.be/([A-Za-z0-9_-]{6,})").find(rawUrl)?.groupValues?.getOrNull(1)
        if (!shortMatch.isNullOrBlank()) return shortMatch
        return rawUrl
    }

    fun prepare(
        title: String,
        source: PlaybackSource,
        videoUrl: String? = null,
        details: VideoDetails? = null,
        startPositionMs: Long = 0L,
        forceReload: Boolean = false
    ) {
        if (
            !forceReload &&
            startPositionMs == 0L &&
            isSameActiveVideo(videoUrl, details?.id)
        ) {
            Log.d(
                TAG,
                "[$instanceId/$playerId] prepare skipped: same active video restored (pos=${player.currentPosition}, playing=${player.isPlaying})"
            )
            if (details != null && details != currentDetails) {
                currentDetails = details
                _uiState.update { it.copy(availableDetails = details) }
            }
            if (title.isNotBlank() && title != currentTitle) {
                currentTitle = title
                _uiState.update { it.copy(title = title) }
            }
            return
        }

        if (details != null && details != currentDetails) {
            currentDetails = details
            _uiState.update { it.copy(availableDetails = details) }
        }

        val activeKey = canonicalVideoKey(currentVideoUrl, currentDetails?.id)
        val requestedKey = canonicalVideoKey(videoUrl, details?.id)
        val isNewVideo = requestedKey.isBlank() || activeKey.isBlank() || requestedKey != activeKey
        if (isNewVideo) {
            // Cancel any in-flight scrubbing before switching to a different video.
            cancelScrubbing()
            // Flush outgoing video position before switching to the new video.
            flushHistoryPosition(ended = false)
            hasAttemptedAutoRefresh = false
            hasAttemptedFormatFallback = false
            rejectedStreamUrls.clear()
            selectedSubtitleTrack = null
            speedBoostState = SpeedBoostState.NONE
            hasRecordedHistoryStart = false
            lastHistoryWriteMs = 0L
        }
        refreshJob?.cancel()
        refreshJob = null

        val activeDetails = details ?: currentDetails
        // Preflight HLS binary compatibility check BEFORE instantiating HlsMediaSource.
        val resolvedSource = if (source is PlaybackSource.Hls && !HlsRuntimeCompat.isHlsSupported) {
            val fallback = activeDetails?.let {
                StreamSelector.selectBestPlaybackSource(details = it, avoidHls = true)
            }
            if (fallback != null && fallback !is PlaybackSource.Hls) {
                Log.w(TAG, "[$instanceId/$playerId] Avoided incompatible HLS; selected ${sourceTypeName(fallback)}")
                fallback
            } else {
                Log.w(TAG, "[$instanceId/$playerId] No non-HLS fallback available in incompatible runtime")
                currentTitle = title
                currentVideoUrl = videoUrl
                currentSource = source
                _uiState.update {
                    it.copy(
                        title = title,
                        sourceLabel = sourceLabel(source),
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = "This live/HLS video is incompatible with the current dev runtime (Media3 version mismatch). Rebuild the dev client or try another video.",
                        debugDiagnostic = if (BuildConfig.DEBUG) "HLS_RUNTIME_INCOMPATIBLE | MediaChunk.<init> mismatch" else null
                    )
                }
                return
            }
        } else {
            source
        }

        val effectiveStartPositionMs = if (
            isNewVideo &&
            startPositionMs == 0L &&
            videoUrl != null &&
            activeDetails?.isLive != true
        ) {
            watchHistoryStore?.getResumePositionMs(
                url = activeDetails?.url ?: videoUrl,
                videoId = activeDetails?.id
            ) ?: 0L
        } else {
            startPositionMs
        }

        val sourceType = sourceTypeName(resolvedSource)
        Log.d(
            TAG,
            "[$instanceId/$playerId] prepare: title=$title type=$sourceType startPositionMs=$effectiveStartPositionMs " +
                "label=${sourceLabel(resolvedSource)} isNewVideo=$isNewVideo"
        )
        currentTitle = title
        currentSource = resolvedSource
        currentVideoUrl = videoUrl
        lastSavedPositionMs = effectiveStartPositionMs
        syncSelectedStreamsFromSource(resolvedSource, activeDetails)

        val activeSpeed = currentActiveSpeed()

        _uiState.update {
            it.copy(
                activeVideoUrl = videoUrl,
                title = title,
                channelName = activeDetails?.channelName.orEmpty(),
                thumbnailUrl = activeDetails?.thumbnailUrl,
                sourceLabel = sourceLabel(resolvedSource),
                isBuffering = true,
                hasRenderedFirstFrame = false,
                isEnded = false,
                errorMessage = null,
                qualityErrorTitle = null,
                isQualitySwitchError = false,
                isAutoQualityMode = isAutoQualityMode,
                debugDiagnostic = null,
                positionMs = effectiveStartPositionMs,
                bufferedPositionMs = effectiveStartPositionMs,
                playbackSpeed = activeSpeed,
                basePlaybackSpeed = basePlaybackSpeed,
                speedBoostState = speedBoostState,
                availableDetails = activeDetails,
                selectedVideoUrl = selectedVideoStream?.url,
                selectedAudioUrl = selectedAudioStream?.url,
                selectedSubtitle = selectedSubtitleTrack,
                subtitleCues = emptyList()
            )
        }

        val mediaSource = buildMediaSource(resolvedSource, selectedSubtitleTrack)
        player.setMediaSource(mediaSource, effectiveStartPositionMs)
        player.setPlaybackSpeed(activeSpeed)
        player.prepare()
        player.playWhenReady = true
    }

    fun selectQuality(videoStream: VideoStreamFormat) {
        val details = currentDetails ?: return
        val newSource = StreamSelector.buildSourceForSelection(
            details = details,
            videoStream = videoStream,
            audioStream = selectedAudioStream
        ) ?: return
        if (videoStream.url == selectedVideoStream?.url && !isAutoQualityMode && _uiState.value.errorMessage == null) return

        val resumePos = player.currentPosition.coerceAtLeast(lastSavedPositionMs)
        val shouldResume = player.playWhenReady || _uiState.value.errorMessage != null
        val previousKey = lastWorkingSource?.let(::primaryStreamUrl)
        recoveryCoordinator.beginQualitySwitch(previousKey)
        pendingRecoveryBanner = null
        isAutoQualityMode = false
        selectedVideoStream = videoStream
        applyTrackSwitch(newSource, resumePos, shouldResume)
    }

    fun selectAutoQuality() {
        val details = currentDetails ?: return
        val resumePos = player.currentPosition.coerceAtLeast(lastSavedPositionMs)
        val shouldResume = player.playWhenReady || _uiState.value.errorMessage != null
        val selectedSource = StreamSelector.selectFallbackPlaybackSource(
            details = details,
            rejectedUrls = rejectedStreamUrls,
            preferredAudio = selectedAudioStream
        ) ?: StreamSelector.selectBestPlaybackSource(details = details) ?: return

        recoveryCoordinator.resetForNewVideo()
        pendingRecoveryBanner = null
        isAutoQualityMode = true
        syncSelectedStreamsFromSource(selectedSource, details)
        applyTrackSwitch(selectedSource, resumePos, shouldResume)
    }

    fun clearQualityRecoveryMessage() {
        recoveryBannerJob?.cancel()
        recoveryBannerJob = null
        _uiState.update { it.copy(qualityRecoveryMessage = null) }
    }

    fun selectAudio(audioStream: AudioStreamFormat) {
        val details = currentDetails ?: return
        val newSource = StreamSelector.buildSourceForSelection(
            details = details,
            videoStream = selectedVideoStream,
            audioStream = audioStream
        ) ?: return
        if (audioStream.url == selectedAudioStream?.url) return

        val resumePos = player.currentPosition.coerceAtLeast(0L)
        val shouldResume = player.playWhenReady
        selectedAudioStream = audioStream
        applyTrackSwitch(newSource, resumePos, shouldResume)
    }

    fun selectSubtitle(subtitle: SubtitleTrack?) {
        if (subtitle?.url == selectedSubtitleTrack?.url) return
        val source = currentSource ?: return
        val resumePos = player.currentPosition.coerceAtLeast(0L)
        val shouldResume = player.playWhenReady
        selectedSubtitleTrack = subtitle
        applyTrackSwitch(source, resumePos, shouldResume)
    }

    private fun applyTrackSwitch(
        newSource: PlaybackSource,
        resumePositionMs: Long,
        shouldResume: Boolean
    ) {
        currentSource = newSource
        lastSavedPositionMs = resumePositionMs
        val activeSpeed = currentActiveSpeed()
        Log.d(
            TAG,
            "[$instanceId/$playerId] applyTrackSwitch: ${sourceTypeName(newSource)} " +
                "label=${sourceLabel(newSource)} sub=${selectedSubtitleTrack?.languageTag ?: "off"} pos=$resumePositionMs"
        )
        _uiState.update {
            it.copy(
                sourceLabel = sourceLabel(newSource),
                isBuffering = true,
                errorMessage = null,
                qualityErrorTitle = null,
                isQualitySwitchError = false,
                isAutoQualityMode = isAutoQualityMode,
                debugDiagnostic = null,
                selectedVideoUrl = selectedVideoStream?.url,
                selectedAudioUrl = selectedAudioStream?.url,
                selectedSubtitle = selectedSubtitleTrack,
                subtitleCues = if (selectedSubtitleTrack == null) emptyList() else it.subtitleCues,
                playbackSpeed = activeSpeed
            )
        }
        val mediaSource = buildMediaSource(newSource, selectedSubtitleTrack)
        player.setMediaSource(mediaSource, resumePositionMs)
        player.setPlaybackSpeed(activeSpeed)
        player.prepare()
        player.playWhenReady = shouldResume
    }

    private fun syncSelectedStreamsFromSource(source: PlaybackSource, details: VideoDetails?) {
        if (details == null) return
        when (source) {
            is PlaybackSource.AdaptiveMerged -> {
                selectedVideoStream = details.videoOnlyStreams.firstOrNull { it.url == source.videoUrl }
                    ?: details.muxedStreams.firstOrNull { it.url == source.videoUrl }
                selectedAudioStream = details.audioStreams.firstOrNull { it.url == source.audioUrl }
            }
            is PlaybackSource.ProgressiveMuxed -> {
                selectedVideoStream = details.muxedStreams.firstOrNull { it.url == source.videoUrl }
                selectedAudioStream = null
            }
            is PlaybackSource.Dash, is PlaybackSource.Hls -> {
                selectedVideoStream = null
                selectedAudioStream = null
            }
        }
    }

    fun retry() {
        val videoUrl = currentVideoUrl
        val refresh = onRefreshSource
        val resumePos = lastSavedPositionMs
        if (videoUrl != null && refresh != null) {
            refreshJob?.cancel()
            _uiState.update {
                it.copy(
                    isBuffering = true,
                    errorMessage = null,
                    debugDiagnostic = null
                )
            }
            refreshJob = scope.launch {
                val freshSource = runCatching { refresh(videoUrl) }.getOrNull()
                if (freshSource != null) {
                    prepare(
                        title = currentTitle,
                        source = freshSource,
                        videoUrl = videoUrl,
                        details = currentDetails,
                        startPositionMs = resumePos,
                        forceReload = true
                    )
                } else {
                    val fallback = currentSource ?: return@launch
                    prepare(
                        title = currentTitle,
                        source = fallback,
                        videoUrl = videoUrl,
                        details = currentDetails,
                        startPositionMs = resumePos,
                        forceReload = true
                    )
                }
            }
        } else {
            val source = currentSource ?: return
            prepare(currentTitle, source, currentVideoUrl, currentDetails, resumePos, forceReload = true)
        }
    }

    fun togglePlayPause() {
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0L)
            player.play()
        } else if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val duration = player.duration
        val target = if (duration > 0L) {
            positionMs.coerceIn(0L, duration)
        } else {
            positionMs.coerceAtLeast(0L)
        }
        player.seekTo(target)
        lastSavedPositionMs = target
        _uiState.update { it.copy(positionMs = target, isEnded = false) }
    }

    fun seekBy(deltaMs: Long) {
        seekTo(player.currentPosition + deltaMs)
    }

    /**
     * Begins a shared live-frame scrubbing session (used by both the timeline slider
     * and hold+horizontal precise seeking). Temporarily pauses playback without
     * releasing ExoPlayer or detaching the TextureView.
     */
    fun beginScrubbing(source: ScrubSource): Boolean {
        if (isReleased || _uiState.value.errorMessage != null) return false
        val duration = player.duration
        if (!player.isCurrentMediaItemSeekable || duration <= 0L) {
            logScrub("begin skipped source=$source seekable=${player.isCurrentMediaItemSeekable} dur=$duration")
            return false
        }

        previewSeekJob?.cancel()
        previewSeekJob = null

        val origin = player.currentPosition.coerceIn(0L, duration)
        val sessionKey = canonicalVideoKey(currentVideoUrl, currentDetails?.id)
        isScrubbingActive = true
        scrubSource = source
        scrubSessionKey = sessionKey
        scrubOriginPositionMs = origin
        scrubTargetPositionMs = origin
        scrubWasPlaying = player.playWhenReady
        lastPreviewSeekTargetMs = origin
        lastPreviewSeekAtMs = 0L

        if (scrubWasPlaying) {
            player.pause()
        }
        stopProgressUpdates()
        _uiState.update { it.copy(isScrubbing = true, positionMs = origin) }
        logScrub("begin source=$source origin=$origin wasPlaying=$scrubWasPlaying dur=$duration")
        return true
    }

    /**
     * Updates the requested scrub timestamp immediately and dispatches a throttled
     * preview seek to the existing ExoPlayer so nearby frames render on the live surface.
     * Never queues unbounded intermediate seeks.
     */
    fun updateScrubTarget(targetPositionMs: Long) {
        if (!isScrubbingActive || isReleased) return
        val activeKey = canonicalVideoKey(currentVideoUrl, currentDetails?.id)
        if (scrubSessionKey.isNotBlank() && activeKey != scrubSessionKey) {
            logScrub("update session mismatch active=$activeKey scrub=$scrubSessionKey")
            cancelScrubbing()
            return
        }
        val duration = player.duration
        if (duration <= 0L) return

        val clamped = targetPositionMs.coerceIn(0L, duration)
        scrubTargetPositionMs = clamped
        _uiState.update { it.copy(positionMs = clamped, isEnded = false) }

        if (kotlin.math.abs(clamped - lastPreviewSeekTargetMs) < PREVIEW_SEEK_MIN_DELTA_MS) {
            return
        }

        val now = android.os.SystemClock.elapsedRealtime()
        val elapsed = now - lastPreviewSeekAtMs
        if (elapsed >= PREVIEW_SEEK_THROTTLE_MS) {
            previewSeekJob?.cancel()
            previewSeekJob = null
            dispatchPreviewSeek(clamped, now)
        } else if (previewSeekJob == null) {
            val waitMs = (PREVIEW_SEEK_THROTTLE_MS - elapsed).coerceAtLeast(16L)
            previewSeekJob = scope.launch {
                delay(waitMs)
                previewSeekJob = null
                if (!isScrubbingActive || isReleased) return@launch
                val currentKey = canonicalVideoKey(currentVideoUrl, currentDetails?.id)
                if (scrubSessionKey.isNotBlank() && currentKey != scrubSessionKey) return@launch
                val latestTarget = scrubTargetPositionMs
                if (kotlin.math.abs(latestTarget - lastPreviewSeekTargetMs) >= PREVIEW_SEEK_MIN_DELTA_MS) {
                    dispatchPreviewSeek(latestTarget, android.os.SystemClock.elapsedRealtime())
                }
            }
        }
    }

    /**
     * Commits the final exact scrub target (bypassing the preview throttle) and restores
     * prior playing/paused intent for the same active session.
     */
    fun commitScrubbing(finalPositionMs: Long? = null) {
        if (!isScrubbingActive) return
        previewSeekJob?.cancel()
        previewSeekJob = null

        val activeKey = canonicalVideoKey(currentVideoUrl, currentDetails?.id)
        val sameSession = scrubSessionKey.isBlank() || activeKey == scrubSessionKey
        val wasPlaying = scrubWasPlaying
        val source = scrubSource

        val duration = player.duration
        val rawTarget = finalPositionMs ?: scrubTargetPositionMs
        val finalTarget = if (duration > 0L) rawTarget.coerceIn(0L, duration) else rawTarget.coerceAtLeast(0L)

        clearScrubState()

        if (sameSession && !isReleased) {
            player.seekTo(finalTarget)
            lastSavedPositionMs = finalTarget
            _uiState.update { it.copy(isScrubbing = false, positionMs = finalTarget, isEnded = false) }
            if (wasPlaying && _uiState.value.errorMessage == null && player.playbackState != Player.STATE_ENDED) {
                player.play()
            }
            logScrub("commit source=$source pos=$finalTarget resume=$wasPlaying")
        } else {
            _uiState.update { it.copy(isScrubbing = false) }
            logScrub("commit skipped session mismatch source=$source")
        }
    }

    /**
     * Cancels an in-flight scrub without committing the unconfirmed target.
     * Restores the original position if preview seeks already moved playback on the same session.
     */
    fun cancelScrubbing() {
        if (!isScrubbingActive) return
        previewSeekJob?.cancel()
        previewSeekJob = null

        val activeKey = canonicalVideoKey(currentVideoUrl, currentDetails?.id)
        val sameSession = scrubSessionKey.isBlank() || activeKey == scrubSessionKey
        val origin = scrubOriginPositionMs
        val wasPlaying = scrubWasPlaying
        val source = scrubSource
        val movedByPreview = lastPreviewSeekTargetMs >= 0L &&
            kotlin.math.abs(lastPreviewSeekTargetMs - origin) > 0L

        clearScrubState()

        if (sameSession && !isReleased) {
            if (movedByPreview) {
                player.seekTo(origin)
            }
            lastSavedPositionMs = origin
            _uiState.update { it.copy(isScrubbing = false, positionMs = origin) }
            if (wasPlaying && _uiState.value.errorMessage == null && player.playbackState != Player.STATE_ENDED) {
                player.play()
            }
            logScrub("cancel source=$source restoredOrigin=$origin moved=$movedByPreview resume=$wasPlaying")
        } else {
            _uiState.update { it.copy(isScrubbing = false) }
            logScrub("cancel skipped session mismatch source=$source")
        }
    }

    private fun dispatchPreviewSeek(targetMs: Long, timestampMs: Long) {
        lastPreviewSeekTargetMs = targetMs
        lastPreviewSeekAtMs = timestampMs
        player.seekTo(targetMs)
        logScrub("preview source=$scrubSource target=$targetMs")
    }

    private fun clearScrubState() {
        isScrubbingActive = false
        scrubSource = null
        scrubSessionKey = ""
        scrubOriginPositionMs = 0L
        scrubTargetPositionMs = 0L
        scrubWasPlaying = false
        lastPreviewSeekTargetMs = -1L
        lastPreviewSeekAtMs = 0L
    }

    private fun logScrub(message: String) {
        if (BuildConfig.DEBUG) {
            Log.d(SCRUB_TAG, "[$instanceId/$playerId] $message")
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val safeSpeed = speed.coerceIn(0.5f, 2.0f)
        basePlaybackSpeed = safeSpeed
        speedBoostState = SpeedBoostState.NONE
        player.setPlaybackSpeed(safeSpeed)
        _uiState.update {
            it.copy(
                playbackSpeed = safeSpeed,
                basePlaybackSpeed = safeSpeed,
                speedBoostState = SpeedBoostState.NONE
            )
        }
    }

    fun startTempSpeedBoost() {
        if (speedBoostState != SpeedBoostState.NONE) return
        if (player.playbackState == Player.STATE_ENDED || _uiState.value.errorMessage != null) return
        speedBoostState = SpeedBoostState.TEMP_BOOST
        player.setPlaybackSpeed(TEMP_BOOST_SPEED)
        _uiState.update {
            it.copy(
                playbackSpeed = TEMP_BOOST_SPEED,
                basePlaybackSpeed = basePlaybackSpeed,
                speedBoostState = SpeedBoostState.TEMP_BOOST
            )
        }
    }

    fun lockTempSpeedBoost() {
        if (speedBoostState != SpeedBoostState.TEMP_BOOST) return
        speedBoostState = SpeedBoostState.LOCKED_BOOST
        player.setPlaybackSpeed(TEMP_BOOST_SPEED)
        _uiState.update {
            it.copy(
                playbackSpeed = TEMP_BOOST_SPEED,
                basePlaybackSpeed = basePlaybackSpeed,
                speedBoostState = SpeedBoostState.LOCKED_BOOST
            )
        }
    }

    fun endTempSpeedBoost() {
        if (speedBoostState != SpeedBoostState.TEMP_BOOST) return
        speedBoostState = SpeedBoostState.NONE
        player.setPlaybackSpeed(basePlaybackSpeed)
        _uiState.update {
            it.copy(
                playbackSpeed = basePlaybackSpeed,
                basePlaybackSpeed = basePlaybackSpeed,
                speedBoostState = SpeedBoostState.NONE
            )
        }
    }

    fun unlockSpeedBoost(): Float {
        if (speedBoostState == SpeedBoostState.NONE) return basePlaybackSpeed
        speedBoostState = SpeedBoostState.NONE
        player.setPlaybackSpeed(basePlaybackSpeed)
        _uiState.update {
            it.copy(
                playbackSpeed = basePlaybackSpeed,
                basePlaybackSpeed = basePlaybackSpeed,
                speedBoostState = SpeedBoostState.NONE
            )
        }
        return basePlaybackSpeed
    }

    fun flushHistoryForBackground() {
        flushHistoryPosition(ended = false)
    }

    fun onPauseLifecycle() {
        Log.d(TAG, "[$instanceId/$playerId] onPauseLifecycle: pos=${player.currentPosition} boost=$speedBoostState")
        if (speedBoostState == SpeedBoostState.TEMP_BOOST) {
            endTempSpeedBoost()
        }
        wasPlayingBeforePause = player.playWhenReady
        lastSavedPositionMs = player.currentPosition.coerceAtLeast(0L)
        flushHistoryPosition(ended = false)
        player.pause()
    }

    fun onResumeLifecycle() {
        Log.d(TAG, "[$instanceId/$playerId] onResumeLifecycle: wasPlaying=$wasPlayingBeforePause boost=$speedBoostState")
        if (wasPlayingBeforePause && player.playbackState != Player.STATE_ENDED) {
            player.play()
        }
    }

    fun release() {
        if (isReleased) return
        cancelScrubbing()
        flushHistoryPosition(ended = player.playbackState == Player.STATE_ENDED)
        isReleased = true
        Log.d(TAG, "[$instanceId/$playerId] release: pos=${player.currentPosition}")
        refreshJob?.cancel()
        stopProgressUpdates()
        boundTextureView?.get()?.let { player.clearVideoTextureView(it) }
        boundTextureView = null
        activeSurfaceOwner = VideoSurfaceOwner.NONE
        speedBoostState = SpeedBoostState.NONE
        lastSavedPositionMs = player.currentPosition.coerceAtLeast(0L)
        onRefreshSource = null
        watchHistoryStore = null
        player.removeListener(listener)
        player.release()
        scope.cancel()
    }

    private fun recordHistoryStartIfNeeded() {
        if (hasRecordedHistoryStart) return
        val details = currentDetails ?: return
        val store = watchHistoryStore ?: return
        hasRecordedHistoryStart = true
        store.recordPlaybackStart(details, player.currentPosition.coerceAtLeast(0L))
        lastHistoryWriteMs = System.currentTimeMillis()
    }

    private fun flushHistoryPosition(ended: Boolean) {
        if (!hasRecordedHistoryStart) return
        val details = currentDetails
        val url = details?.url?.takeIf { it.isNotBlank() } ?: currentVideoUrl ?: return
        val store = watchHistoryStore ?: return
        val pos = if (details?.isLive == true) 0L else player.currentPosition.coerceAtLeast(0L)
        val dur = if (details?.isLive == true) 0L else player.duration.coerceAtLeast(0L)
        store.updatePosition(
            url = url,
            positionMs = pos,
            durationMs = dur,
            ended = ended && details?.isLive != true,
            videoId = details?.id
        )
        lastHistoryWriteMs = System.currentTimeMillis()
    }

    private fun currentActiveSpeed(): Float {
        return if (speedBoostState == SpeedBoostState.LOCKED_BOOST) {
            TEMP_BOOST_SPEED
        } else {
            basePlaybackSpeed
        }
    }

    private fun attemptSingleStreamRefresh(
        videoUrl: String,
        resumePositionMs: Long,
        shouldResume: Boolean,
        originalError: PlaybackException,
        httpInfo: HttpFailureInfo?
    ) {
        hasAttemptedAutoRefresh = true
        val capturedGeneration = recoveryCoordinator.generation
        lastSavedPositionMs = resumePositionMs
        Log.d(
            TAG,
            "[$instanceId/$playerId] Attempting single stream refresh (http=${httpInfo?.responseCode}, pos=$resumePositionMs, resume=$shouldResume)"
        )

        _uiState.update {
            it.copy(
                isBuffering = true,
                isPlaying = false,
                errorMessage = null,
                qualityErrorTitle = null,
                isQualitySwitchError = false,
                debugDiagnostic = null
            )
        }

        refreshJob?.cancel()
        refreshJob = scope.launch {
            val freshSource = try {
                onRefreshSource?.invoke(videoUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "[$instanceId/$playerId] Stream refresh failed: ${e.javaClass.simpleName}: ${e.message}")
                null
            }

            if (recoveryCoordinator.isStale(capturedGeneration)) {
                Log.d(TAG, "[$instanceId/$playerId] Ignoring stale stream refresh callback")
                return@launch
            }

            if (freshSource != null && !isSourceUrlRejected(freshSource)) {
                Log.d(TAG, "[$instanceId/$playerId] Stream refresh succeeded: ${sourceTypeName(freshSource)} (${sourceLabel(freshSource)})")
                currentSource = freshSource
                val activeSpeed = currentActiveSpeed()
                _uiState.update {
                    it.copy(
                        sourceLabel = sourceLabel(freshSource),
                        isBuffering = true,
                        errorMessage = null,
                        qualityErrorTitle = null,
                        isQualitySwitchError = false,
                        debugDiagnostic = null,
                        playbackSpeed = activeSpeed
                    )
                }
                val mediaSource = buildMediaSource(freshSource, selectedSubtitleTrack)
                player.setMediaSource(mediaSource, resumePositionMs)
                player.setPlaybackSpeed(activeSpeed)
                player.prepare()
                player.playWhenReady = shouldResume
            } else {
                Log.w(TAG, "[$instanceId/$playerId] Stream refresh returned null or already-rejected URL; checking distinct format fallback")
                if (
                    !hasAttemptedFormatFallback &&
                    attemptDistinctFormatFallback(resumePositionMs, shouldResume, isAutoFallback = true)
                ) {
                    return@launch
                }
                showPlaybackError(
                    error = originalError,
                    httpInfo = httpInfo,
                    positionMs = resumePositionMs,
                    qualitySwitchFailed = recoveryCoordinator.inQualitySwitch
                )
            }
        }
    }

    private fun showPlaybackError(
        error: PlaybackException,
        httpInfo: HttpFailureInfo?,
        positionMs: Long,
        qualitySwitchFailed: Boolean = false,
        overrideTitle: String? = null,
        overrideMessage: String? = null
    ) {
        val diagnostic = if (BuildConfig.DEBUG) {
            val httpPart = httpInfo?.responseCode?.let { "HTTP $it" } ?: "non-HTTP"
            val trackPart = httpInfo?.failedTrack ?: "unknown"
            "code=${error.errorCodeName} | $httpPart | track=$trackPart | " +
                "pos=${Formatters.formatDurationMillis(positionMs)} | " +
                "type=${currentSource?.let(::sourceTypeName) ?: "none"} | " +
                "fs=$isFullscreenActive"
        } else {
            null
        }

        _uiState.update {
            it.copy(
                isBuffering = false,
                isPlaying = false,
                errorMessage = overrideMessage ?: mapPlaybackError(error, httpInfo),
                qualityErrorTitle = overrideTitle ?: if (qualitySwitchFailed) "Can't play this quality" else null,
                isQualitySwitchError = qualitySwitchFailed,
                debugDiagnostic = diagnostic
            )
        }
    }

    private fun attemptDistinctFormatFallback(
        resumePositionMs: Long,
        shouldResume: Boolean,
        isAutoFallback: Boolean = false
    ): Boolean {
        val details = currentDetails ?: return false
        val fallback = StreamSelector.selectFallbackPlaybackSource(
            details = details,
            rejectedUrls = rejectedStreamUrls,
            preferredAudio = selectedAudioStream
        ) ?: return false

        hasAttemptedFormatFallback = true
        if (isAutoFallback) {
            isAutoQualityMode = true
        }
        syncSelectedStreamsFromSource(fallback, details)
        pendingRecoveryBanner = buildRecoveryBanner(selectedVideoStream)
        Log.w(
            TAG,
            "[$instanceId/$playerId] Fallback switching to distinct ${sourceTypeName(fallback)} (${sourceLabel(fallback)})"
        )
        applyTrackSwitch(fallback, resumePositionMs, shouldResume)
        return true
    }

    private fun recordCurrentStreamAsWorking() {
        val source = currentSource ?: return
        lastWorkingSource = source
        lastWorkingVideoStream = selectedVideoStream
        lastWorkingAudioStream = selectedAudioStream
        recoveryCoordinator.markPlaybackRecovered()
    }

    private fun showTransientRecoveryBanner(message: String) {
        recoveryBannerJob?.cancel()
        _uiState.update { it.copy(qualityRecoveryMessage = message) }
        recoveryBannerJob = scope.launch {
            delay(3_500L)
            _uiState.update { it.copy(qualityRecoveryMessage = null) }
        }
    }

    private fun buildRecoveryBanner(videoStream: VideoStreamFormat?): String {
        val res = videoStream?.resolution?.takeIf { it.isNotBlank() }
        return if (res != null) {
            "Switched to $res for smoother playback"
        } else {
            "Quality automatically adjusted"
        }
    }

    private fun primaryStreamUrl(source: PlaybackSource): String = when (source) {
        is PlaybackSource.Dash -> source.manifestUrl
        is PlaybackSource.Hls -> source.manifestUrl
        is PlaybackSource.ProgressiveMuxed -> source.videoUrl
        is PlaybackSource.AdaptiveMerged -> source.videoUrl
    }

    private fun classifyPlaybackFailure(
        error: PlaybackException,
        httpInfo: HttpFailureInfo?
    ): QualityRecoveryFailureKind {
        val code = httpInfo?.responseCode
        if (code == 403 || code == 404 || code == 410) {
            return QualityRecoveryFailureKind.EXPIRED_OR_FORBIDDEN
        }
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ->
                QualityRecoveryFailureKind.CODEC_OR_DECODER
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                QualityRecoveryFailureKind.NETWORK
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ->
                QualityRecoveryFailureKind.MANIFEST_OR_SOURCE
            else -> QualityRecoveryFailureKind.UNKNOWN
        }
    }

    private fun recordRejectedUrl(source: PlaybackSource?, httpInfo: HttpFailureInfo?) {
        if (source == null) return
        val rejected = when (source) {
            is PlaybackSource.Dash -> source.manifestUrl
            is PlaybackSource.Hls -> source.manifestUrl
            is PlaybackSource.ProgressiveMuxed -> source.videoUrl
            is PlaybackSource.AdaptiveMerged ->
                if (httpInfo?.failedTrack == "audio") source.audioUrl else source.videoUrl
        }
        if (rejected.isNotBlank()) {
            rejectedStreamUrls.add(rejected)
        }
    }

    private fun isSourceUrlRejected(source: PlaybackSource): Boolean = when (source) {
        is PlaybackSource.Dash -> source.manifestUrl in rejectedStreamUrls
        is PlaybackSource.Hls -> source.manifestUrl in rejectedStreamUrls
        is PlaybackSource.ProgressiveMuxed -> source.videoUrl in rejectedStreamUrls
        is PlaybackSource.AdaptiveMerged ->
            source.videoUrl in rejectedStreamUrls || source.audioUrl in rejectedStreamUrls
    }

    private fun isPotentiallyExpiredHttpError(httpInfo: HttpFailureInfo?): Boolean {
        val code = httpInfo?.responseCode ?: return false
        return code == 403 || code == 404 || code == 410
    }

    private fun isBinaryCompatibilityError(error: Throwable): Boolean {
        return generateSequence<Throwable>(error) { it.cause }
            .any { it is LinkageError || it is NoSuchMethodError }
    }

    private fun extractHttpFailureInfo(error: PlaybackException): HttpFailureInfo? {
        val invalidResponse = generateSequence<Throwable>(error) { it.cause }
            .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
            .firstOrNull() ?: return null

        val uri = invalidResponse.dataSpec.uri
        val mimeParam = runCatching { uri.getQueryParameter("mime").orEmpty() }.getOrDefault("")
        val path = runCatching { uri.path.orEmpty() }.getOrDefault("")
        val failedTrack = when {
            mimeParam.startsWith("video", ignoreCase = true) -> "video"
            mimeParam.startsWith("audio", ignoreCase = true) -> "audio"
            path.endsWith(".m3u8", ignoreCase = true) || path.endsWith(".mpd", ignoreCase = true) -> "manifest"
            else -> "unknown"
        }

        return HttpFailureInfo(
            responseCode = invalidResponse.responseCode,
            failedTrack = failedTrack,
            causeChain = buildCauseChain(error)
        )
    }

    private fun buildCauseChain(error: Throwable): String {
        return generateSequence(error) { it.cause }
            .take(5)
            .joinToString(" -> ") { it.javaClass.simpleName }
    }

    private fun buildMediaSource(
        source: PlaybackSource,
        subtitle: SubtitleTrack?
    ): MediaSource {
        val baseSource: MediaSource = when (source) {
            is PlaybackSource.Dash -> {
                DashMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(MediaItem.fromUri(source.manifestUrl))
            }
            is PlaybackSource.Hls -> {
                HlsMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(MediaItem.fromUri(source.manifestUrl))
            }
            is PlaybackSource.ProgressiveMuxed -> {
                ProgressiveMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(
                        MediaItem.Builder()
                            .setUri(source.videoUrl)
                            .setMimeType(source.mimeType)
                            .build()
                    )
            }
            is PlaybackSource.AdaptiveMerged -> {
                val videoSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(
                        MediaItem.Builder()
                            .setUri(source.videoUrl)
                            .setMimeType(source.videoMimeType)
                            .build()
                    )
                val audioSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(
                        MediaItem.Builder()
                            .setUri(source.audioUrl)
                            .setMimeType(source.audioMimeType)
                            .build()
                    )
                MergingMediaSource(true, videoSource, audioSource)
            }
        }

        if (subtitle == null) return baseSource

        val subtitleConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(subtitle.url))
            .setMimeType(subtitle.mimeType)
            .setLanguage(subtitle.languageTag.ifBlank { null })
            .setLabel(subtitle.displayName)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        val subtitleSource = SingleSampleMediaSource.Factory(dataSourceFactory)
            .createMediaSource(subtitleConfig, C.TIME_UNSET)

        return MergingMediaSource(baseSource, subtitleSource)
    }

    private fun startProgressUpdates() {
        stopProgressUpdates()
        progressJob = scope.launch {
            while (isActive) {
                syncProgress()
                delay(250L)
            }
        }
    }

    private fun stopProgressUpdates() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun syncProgress() {
        if (isScrubbingActive) return
        val pos = player.currentPosition.coerceAtLeast(0L)
        val buffered = player.bufferedPosition.coerceAtLeast(0L)
        val dur = player.duration.coerceAtLeast(0L)
        lastSavedPositionMs = pos
        _uiState.update {
            it.copy(
                positionMs = pos,
                bufferedPositionMs = buffered,
                durationMs = dur
            )
        }
        val now = System.currentTimeMillis()
        if (hasRecordedHistoryStart && now - lastHistoryWriteMs >= 8_000L) {
            flushHistoryPosition(ended = false)
        }
    }

    private fun sourceTypeName(source: PlaybackSource): String = when (source) {
        is PlaybackSource.Dash -> "DASH"
        is PlaybackSource.Hls -> "HLS"
        is PlaybackSource.ProgressiveMuxed -> "MUXED"
        is PlaybackSource.AdaptiveMerged -> "ADAPTIVE_MERGED"
    }

    private fun sourceLabel(source: PlaybackSource): String = when (source) {
        is PlaybackSource.Dash -> source.label
        is PlaybackSource.Hls -> source.label
        is PlaybackSource.ProgressiveMuxed -> source.label
        is PlaybackSource.AdaptiveMerged -> source.label
    }

    private fun mapPlaybackError(error: PlaybackException, httpInfo: HttpFailureInfo?): String {
        if (isBinaryCompatibilityError(error)) {
            return "HLS playback is incompatible with the current app runtime (Media3 version mismatch). Rebuild the dev client or try a non-live video."
        }
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "Network error during playback. Check your connection and retry."
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> when (httpInfo?.responseCode) {
                403 -> "This video stream is currently unavailable."
                404, 410 -> "The stream link expired or is no longer available (HTTP ${httpInfo.responseCode})."
                429 -> "Too many requests (HTTP 429). Please wait a moment and try again."
                null -> "The stream URL could not be opened (HTTP error)."
                else -> "The stream URL could not be opened (HTTP ${httpInfo.responseCode})."
            }
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED ->
                "This video format could not be decoded on this device."
            else -> error.message?.takeIf { it.isNotBlank() }
                ?: "Playback failed (code ${error.errorCode})."
        }
    }
}
