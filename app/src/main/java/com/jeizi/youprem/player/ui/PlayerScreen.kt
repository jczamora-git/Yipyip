package com.jeizi.youprem.player.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.SurfaceTexture
import android.util.Log
import android.view.Gravity
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.SubtitleView
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.Formatters
import com.jeizi.youprem.core.design.PlayerCharcoalOverlay
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.local.PlayerGuidePreferencesStore
import com.jeizi.youprem.data.model.PlaybackSource
import com.jeizi.youprem.data.model.VideoDetails
import com.jeizi.youprem.data.model.VideoSummary
import com.jeizi.youprem.player.controller.ScrubSource
import com.jeizi.youprem.player.controller.SpeedBoostState
import com.jeizi.youprem.player.controller.VideoResizeMode
import com.jeizi.youprem.player.controller.VideoSurfaceOwner
import com.jeizi.youprem.player.controller.YouPremPlayerController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "YouPremPlayer"
private const val SEEK_DELTA_MS = 10_000L
private const val CONTROLS_AUTO_HIDE_MS = 3_000L
private const val DOUBLE_TAP_WINDOW_MS = 260L
private const val LONG_PRESS_THRESHOLD_MS = 340L
private const val SEEK_FEEDBACK_DURATION_MS = 650L
private const val LOCK_DIM_DELAY_MS = 2_400L
private const val RESTORED_SPEED_BADGE_MS = 1_400L
private val LOCK_DRAG_THRESHOLD_DP = 72.dp

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    controller: YouPremPlayerController,
    title: String,
    source: PlaybackSource,
    videoUrl: String? = null,
    details: VideoDetails? = null,
    isFullscreenOverride: Boolean? = null,
    onFullscreenChange: ((Boolean) -> Unit)? = null,
    manageLifecycleRelease: Boolean = true,
    isInPipMode: Boolean = false,
    canEnterPip: Boolean = false,
    onEnterPip: () -> Unit = {},
    onSelectRelatedVideo: (VideoSummary) -> Unit = {},
    onLeavePlayer: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val lockDragThresholdPx = with(density) { LOCK_DRAG_THRESHOLD_DP.toPx() }
    val preciseSeekThresholdPx = with(density) { 24.dp.toPx() }
    val edgeExclusionPx = with(density) { 24.dp.toPx() }
    val verticalFullRangePx = with(density) { 210.dp.toPx() }
    val latestOnLeavePlayer by rememberUpdatedState(onLeavePlayer)

    val state by controller.uiState.collectAsStateWithLifecycle()

    var internalFullscreen by rememberSaveable { mutableStateOf(false) }
    val isFullscreen = isFullscreenOverride ?: internalFullscreen
    var hasToggledFullscreen by rememberSaveable { mutableStateOf(false) }
    var controlsVisible by rememberSaveable(videoUrl) { mutableStateOf(false) }
    var isLocked by rememberSaveable(videoUrl) { mutableStateOf(false) }
    var isUnlockDimmed by remember { mutableStateOf(false) }
    var activePanel by remember { mutableStateOf<PlayerPanelType?>(null) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(0L) }
    var interactionTick by remember { mutableIntStateOf(0) }

    fun registerInteraction() {
        interactionTick++
    }
    var containerWidthPx by remember { mutableIntStateOf(1) }

    fun updateFullscreen(target: Boolean) {
        hasToggledFullscreen = true
        if (onFullscreenChange != null) {
            onFullscreenChange(target)
        } else {
            internalFullscreen = target
        }
    }

    var speedLockDragProgress by remember { mutableFloatStateOf(0f) }
    var isUnlockGestureActive by remember { mutableStateOf(false) }
    var restoredSpeedLabel by remember { mutableStateOf<String?>(null) }
    var restoredSpeedJob by remember { mutableStateOf<Job?>(null) }
    var resizeBadgeLabel by remember { mutableStateOf<String?>(null) }
    var resizeBadgeJob by remember { mutableStateOf<Job?>(null) }

    var gestureMode by remember { mutableStateOf(PlayerGestureMode.IDLE) }
    var brightnessLevel by remember { mutableStateOf<Float?>(null) }
    var brightnessHideJob by remember { mutableStateOf<Job?>(null) }
    var volumeLevel by remember { mutableStateOf<Float?>(null) }
    var volumeHideJob by remember { mutableStateOf<Job?>(null) }
    var originalWindowBrightness by remember { mutableStateOf<Float?>(null) }
    var preciseSeekTargetMs by remember { mutableLongStateOf(0L) }
    var preciseSeekDeltaMs by remember { mutableLongStateOf(0L) }
    var showSeekingUnavailable by remember { mutableStateOf(false) }
    var seekUnavailableJob by remember { mutableStateOf<Job?>(null) }

    val guideStore = remember(context) { PlayerGuidePreferencesStore(context) }
    val guidePrefs by guideStore.preferences.collectAsStateWithLifecycle()
    var playerGuideVisible by rememberSaveable { mutableStateOf(false) }
    var guideShownThisFullscreen by rememberSaveable { mutableStateOf(false) }
    var wasPlayingBeforeGuide by rememberSaveable { mutableStateOf(false) }
    var guideSessionVideoUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var prevFullscreenForGuide by remember { mutableStateOf(isFullscreen) }
    val latestGuideVisible by rememberUpdatedState(playerGuideVisible)

    fun openPlayerGuide() {
        if (playerGuideVisible) return
        wasPlayingBeforeGuide = controller.player.playWhenReady
        guideSessionVideoUrl = controller.uiState.value.activeVideoUrl ?: videoUrl
        if (controller.player.isPlaying) {
            controller.player.pause()
        }
        playerGuideVisible = true
        controlsVisible = false
    }

    fun dismissPlayerGuide(repeatEnabled: Boolean) {
        guideStore.commitDismissal(repeatEnabled)
        playerGuideVisible = false
        val sameSession = guideSessionVideoUrl == null ||
            controller.isSameActiveVideo(guideSessionVideoUrl)
        if (wasPlayingBeforeGuide && sameSession && controller.uiState.value.errorMessage == null) {
            controller.player.play()
        }
        wasPlayingBeforeGuide = false
        guideSessionVideoUrl = null
        registerInteraction()
    }

    LaunchedEffect(isFullscreen) {
        if (isFullscreen && !prevFullscreenForGuide) {
            if (!guideShownThisFullscreen && guideStore.shouldAutoShow()) {
                guideShownThisFullscreen = true
                openPlayerGuide()
            }
        } else if (!isFullscreen && prevFullscreenForGuide) {
            guideShownThisFullscreen = false
            if (playerGuideVisible) {
                dismissPlayerGuide(guidePrefs.repeatEnabled)
            }
        }
        prevFullscreenForGuide = isFullscreen
    }

    val latestIsFullscreen by rememberUpdatedState(isFullscreen)
    val latestDurationMs by rememberUpdatedState(state.durationMs)
    val latestPositionMs by rememberUpdatedState(state.positionMs)
    val latestIsLive by rememberUpdatedState(state.availableDetails?.isLive == true)

    fun showBrightnessIndicator(value: Float) {
        brightnessHideJob?.cancel()
        volumeLevel = null
        brightnessLevel = value
    }

    fun hideBrightnessIndicatorDelayed() {
        brightnessHideJob?.cancel()
        brightnessHideJob = scope.launch {
            delay(650L)
            brightnessLevel = null
        }
    }

    fun showVolumeIndicator(fraction: Float) {
        volumeHideJob?.cancel()
        brightnessLevel = null
        volumeLevel = fraction
    }

    fun hideVolumeIndicatorDelayed() {
        volumeHideJob?.cancel()
        volumeHideJob = scope.launch {
            delay(650L)
            volumeLevel = null
        }
    }

    fun flashSeekingUnavailable() {
        seekUnavailableJob?.cancel()
        showSeekingUnavailable = true
        seekUnavailableJob = scope.launch {
            delay(1_100L)
            showSeekingUnavailable = false
        }
    }

    // Restore original window brightness whenever leaving fullscreen or exiting player.
    LaunchedEffect(isFullscreen, activity) {
        if (!isFullscreen && originalWindowBrightness != null) {
            PlayerHardwareControls.restoreWindowBrightness(activity, originalWindowBrightness)
            originalWindowBrightness = null
            brightnessLevel = null
            volumeLevel = null
        }
    }

    fun showResizeFeedback(mode: VideoResizeMode) {
        resizeBadgeJob?.cancel()
        resizeBadgeLabel = mode.label
        resizeBadgeJob = scope.launch {
            delay(1_200L)
            resizeBadgeLabel = null
        }
    }

    var showRewindFeedback by remember { mutableStateOf(false) }
    var showForwardFeedback by remember { mutableStateOf(false) }
    var seekFeedbackJob by remember { mutableStateOf<Job?>(null) }
    var pendingSingleTapJob by remember { mutableStateOf<Job?>(null) }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapWasLeft by remember { mutableStateOf<Boolean?>(null) }

    val latestControlsVisible by rememberUpdatedState(controlsVisible)
    val latestIsLocked by rememberUpdatedState(isLocked)
    val latestPanelOpen by rememberUpdatedState(activePanel != null)
    val latestHasError by rememberUpdatedState(state.errorMessage != null)
    val latestSpeedBoostState by rememberUpdatedState(state.speedBoostState)

    fun showRestoredSpeedConfirmation(speed: Float) {
        restoredSpeedJob?.cancel()
        restoredSpeedLabel = formatSpeedLabel(speed)
        restoredSpeedJob = scope.launch {
            delay(RESTORED_SPEED_BADGE_MS)
            restoredSpeedLabel = null
        }
    }

    fun triggerSeekFeedback(isForward: Boolean) {
        seekFeedbackJob?.cancel()
        if (isForward) {
            showRewindFeedback = false
            showForwardFeedback = true
        } else {
            showForwardFeedback = false
            showRewindFeedback = true
        }
        seekFeedbackJob = scope.launch {
            delay(SEEK_FEEDBACK_DURATION_MS)
            showRewindFeedback = false
            showForwardFeedback = false
        }
    }

    val isInitialLoading = state.errorMessage == null &&
        !state.hasRenderedFirstFrame &&
        !state.isPlaying &&
        !state.isEnded
    val latestIsInitialLoading by rememberUpdatedState(isInitialLoading)

    LaunchedEffect(videoUrl, title, source, details) {
        pendingSingleTapJob?.cancel()
        pendingSingleTapJob = null
        controller.prepare(
            title = title,
            source = source,
            videoUrl = videoUrl,
            details = details
        )
    }

    LaunchedEffect(isFullscreen, controller) {
        controller.setFullscreenState(isFullscreen)
    }

    LaunchedEffect(
        controlsVisible,
        state.isPlaying,
        state.isTempSpeedActive,
        isUnlockGestureActive,
        isScrubbing,
        activePanel,
        isLocked,
        interactionTick
    ) {
        if (
            controlsVisible &&
            state.isPlaying &&
            !state.isTempSpeedActive &&
            !isUnlockGestureActive &&
            !isScrubbing &&
            activePanel == null &&
            !isLocked
        ) {
            delay(CONTROLS_AUTO_HIDE_MS)
            controlsVisible = false
        }
    }

    LaunchedEffect(isLocked, interactionTick) {
        if (isLocked) {
            isUnlockDimmed = false
            delay(LOCK_DIM_DELAY_MS)
            isUnlockDimmed = true
        } else {
            isUnlockDimmed = false
        }
    }

    DisposableEffect(lifecycleOwner, controller, activity, manageLifecycleRelease) {
        val observer = LifecycleEventObserver { _, event ->
            // When hosted inside the shared app-level session (manageLifecycleRelease == false),
            // true app backgrounding is observed at YouPremNavHost scope so in-app navigation
            // (Watch Page -> floating mini-player) never triggers ON_PAUSE on the player.
            if (!manageLifecycleRelease) return@LifecycleEventObserver
            val changingConfig = activity?.isChangingConfigurations == true
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    if (!changingConfig) {
                        controller.onPauseLifecycle()
                    } else {
                        Log.d(TAG, "Skipping ON_PAUSE pause during configuration change")
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (!changingConfig) {
                        controller.onResumeLifecycle()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            pendingSingleTapJob?.cancel()
            seekFeedbackJob?.cancel()
            restoredSpeedJob?.cancel()
            resizeBadgeJob?.cancel()
            brightnessHideJob?.cancel()
            volumeHideJob?.cancel()
            seekUnavailableJob?.cancel()
            if (originalWindowBrightness != null) {
                PlayerHardwareControls.restoreWindowBrightness(activity, originalWindowBrightness)
                originalWindowBrightness = null
            }
            controller.cancelScrubbing()
            lifecycleOwner.lifecycle.removeObserver(observer)
            val changingConfig = activity?.isChangingConfigurations == true
            if (manageLifecycleRelease && !changingConfig) {
                Log.d(TAG, "[${controller.instanceId}] PlayerScreen onDispose: releasing session controller")
                latestOnLeavePlayer()
            } else {
                Log.d(TAG, "[${controller.instanceId}] PlayerScreen onDispose: preserving session controller (manage=$manageLifecycleRelease, changingConfig=$changingConfig)")
            }
        }
    }

    LaunchedEffect(isFullscreen, hasToggledFullscreen, activity) {
        if (!hasToggledFullscreen) return@LaunchedEffect
        if (activity != null && !activity.isFinishing && !activity.isDestroyed) {
            Log.d(TAG, "Fullscreen transition: isFullscreen=$isFullscreen")
            runCatching {
                val window = activity.window
                val decorView = window.decorView
                val insetsController = WindowCompat.getInsetsController(window, decorView)
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (isFullscreen) {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    decorView.post {
                        if (!activity.isFinishing && !activity.isDestroyed) {
                            runCatching {
                                WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                                    .hide(WindowInsetsCompat.Type.systemBars())
                            }.onFailure { error ->
                                Log.e(TAG, "Failed hiding system bars", error)
                            }
                        }
                    }
                } else {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    decorView.post {
                        if (!activity.isFinishing && !activity.isDestroyed) {
                            runCatching {
                                WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                                    .show(WindowInsetsCompat.Type.systemBars())
                            }.onFailure { error ->
                                Log.e(TAG, "Failed showing system bars", error)
                            }
                        }
                    }
                }
            }.onFailure { error ->
                Log.e(TAG, "Fullscreen transition failed", error)
            }
        }
    }

    DisposableEffect(activity) {
        onDispose {
            val shouldRestore = activity != null &&
                !activity.isFinishing &&
                !activity.isDestroyed &&
                !activity.isChangingConfigurations
            if (shouldRestore) {
                Log.d(TAG, "Restoring orientation and system bars on PlayerScreen exit")
                runCatching {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    val window = activity.window
                    WindowCompat.getInsetsController(window, window.decorView)
                        .show(WindowInsetsCompat.Type.systemBars())
                }.onFailure { error ->
                    Log.e(TAG, "Failed restoring orientation on exit", error)
                }
            } else {
                Log.d(TAG, "Skipped orientation restore onDispose (changingConfig=${activity?.isChangingConfigurations})")
            }
        }
    }

    BackHandler {
        when {
            playerGuideVisible -> dismissPlayerGuide(guidePrefs.repeatEnabled)
            activePanel != null -> activePanel = null
            isLocked -> registerInteraction()
            isFullscreen -> updateFullscreen(false)
            else -> onBack()
        }
    }

    val safeInsetsModifier = if (isFullscreen || isFullscreenOverride != null) {
        Modifier
    } else {
        Modifier
            .statusBarsPadding()
            .navigationBarsPadding()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .onSizeChanged { containerWidthPx = it.width.coerceAtLeast(1) }
    ) {
        // Video surface: TextureView inside AspectRatioFrameLayout with real ownership tracking,
        // SurfaceTextureListener, and attach-state recovery across fullscreen/mini-player transitions.
        val targetOwner = if (isFullscreen) VideoSurfaceOwner.FULLSCREEN else VideoSurfaceOwner.WATCH
        AndroidView(
            factory = { ctx ->
                val initialRatio = state.videoAspectRatio
                val holder = TextureSurfaceHolder(
                    textureView = TextureView(ctx),
                    aspectRatio = initialRatio,
                    resizeMode = state.resizeMode,
                    owner = targetOwner
                )
                val textureView = holder.textureView.apply {
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        Gravity.CENTER
                    )
                    keepScreenOn = true
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            surface: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            if (com.jeizi.youprem.BuildConfig.DEBUG) {
                                Log.d(
                                    "YipyipVideoSurface",
                                    "[${controller.instanceId}] Watch onSurfaceTextureAvailable " +
                                        "${width}x$height owner=${holder.owner}"
                                )
                            }
                            controller.attachTextureView(
                                textureView = this@apply,
                                owner = holder.owner,
                                forceRebind = true
                            )
                        }

                        override fun onSurfaceTextureSizeChanged(
                            surface: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) = Unit

                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                            if (com.jeizi.youprem.BuildConfig.DEBUG) {
                                Log.d(
                                    "YipyipVideoSurface",
                                    "[${controller.instanceId}] Watch onSurfaceTextureDestroyed owner=${holder.owner}"
                                )
                            }
                            controller.detachTextureView(this@apply, holder.owner)
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                    }
                    addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                        override fun onViewAttachedToWindow(v: View) {
                            if (com.jeizi.youprem.BuildConfig.DEBUG) {
                                Log.d(
                                    "YipyipVideoSurface",
                                    "[${controller.instanceId}] Watch onViewAttachedToWindow owner=${holder.owner}"
                                )
                            }
                            if (this@apply.isAvailable) {
                                controller.attachTextureView(
                                    textureView = this@apply,
                                    owner = holder.owner,
                                    forceRebind = !controller.isTextureViewBound(this@apply)
                                )
                            }
                        }

                        override fun onViewDetachedFromWindow(v: View) {
                            if (com.jeizi.youprem.BuildConfig.DEBUG) {
                                Log.d(
                                    "YipyipVideoSurface",
                                    "[${controller.instanceId}] Watch onViewDetachedFromWindow owner=${holder.owner}"
                                )
                            }
                        }
                    })
                }
                AspectRatioFrameLayout(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    resizeMode = mapMedia3ResizeMode(state.resizeMode)
                    setAspectRatio(initialRatio)
                    addView(textureView)
                    tag = holder
                    // Attach immediately if already available; otherwise onSurfaceTextureAvailable
                    // will bind as soon as the compositor creates the SurfaceTexture.
                    if (textureView.isAvailable) {
                        controller.attachTextureView(textureView, holder.owner)
                    }
                }
            },
            update = { frameLayout ->
                val holder = frameLayout.tag as? TextureSurfaceHolder ?: return@AndroidView
                val targetRatio = state.videoAspectRatio
                if (kotlin.math.abs(holder.aspectRatio - targetRatio) > 0.001f) {
                    holder.aspectRatio = targetRatio
                    frameLayout.setAspectRatio(targetRatio)
                }
                if (holder.resizeMode != state.resizeMode) {
                    holder.resizeMode = state.resizeMode
                    frameLayout.resizeMode = mapMedia3ResizeMode(state.resizeMode)
                    val scale = if (state.resizeMode == VideoResizeMode.ZOOM) 1.2f else 1.0f
                    holder.textureView.scaleX = scale
                    holder.textureView.scaleY = scale
                }
                holder.owner = targetOwner
                // Verify real controller ownership instead of trusting a stale local boolean.
                if (
                    holder.textureView.isAttachedToWindow &&
                    holder.textureView.isAvailable &&
                    (!controller.isTextureViewBound(holder.textureView) ||
                        controller.currentSurfaceOwner() != targetOwner)
                ) {
                    controller.attachTextureView(holder.textureView, targetOwner)
                }
            },
            onRelease = { frameLayout ->
                val holder = frameLayout.tag as? TextureSurfaceHolder
                if (holder != null) {
                    holder.textureView.surfaceTextureListener = null
                    controller.detachTextureView(holder.textureView, holder.owner)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .align(Alignment.Center)
        )

        // Subtitles rendered directly over video when a caption track is selected.
        if (state.selectedSubtitle != null) {
            AndroidView(
                factory = { ctx ->
                    SubtitleView(ctx).apply {
                        setUserDefaultStyle()
                        setUserDefaultTextSize()
                    }
                },
                update = { subtitleView ->
                    subtitleView.setCues(state.subtitleCues)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (controlsVisible && !isLocked) 92.dp else 20.dp)
            )
        }

        // Gesture capture layer below buttons/seekbar so controls always take precedence.
        // Single authoritative gesture state machine:
        // - Immediate vertical swipe (fullscreen only): Left = Brightness, Right = Volume
        // - Long press: Temp 2x -> downward drag pins/unpins, horizontal drag enters Precise Seek
        // - Short tap / double-tap left/right: Toggle controls / seek +/-10s
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(lockDragThresholdPx, preciseSeekThresholdPx, edgeExclusionPx) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        if (latestHasError || latestPanelOpen || latestGuideVisible) return@awaitEachGesture

                        if (latestIsLocked) {
                            gestureMode = PlayerGestureMode.LOCKED
                            registerInteraction()
                            gestureMode = PlayerGestureMode.IDLE
                            return@awaitEachGesture
                        }

                        val downX = down.position.x
                        val downY = down.position.y
                        val width = containerWidthPx.toFloat().coerceAtLeast(1f)
                        val isInEdgeExclusion = downX < edgeExclusionPx || downX > (width - edgeExclusionPx)
                        var latestPointerX = downX
                        var latestPointerY = downY
                        var activeMode = PlayerGestureMode.PENDING
                        gestureMode = activeMode
                        var releasedBeforeLongPress = false
                        var multiTouchCancelled = false

                        val longPressWaitResult = withTimeoutOrNull(LONG_PRESS_THRESHOLD_MS) {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.changes.count { it.pressed } > 1) {
                                    multiTouchCancelled = true
                                    return@withTimeoutOrNull false
                                }
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    releasedBeforeLongPress = true
                                    return@withTimeoutOrNull true
                                }
                                latestPointerX = change.position.x
                                latestPointerY = change.position.y
                                val dx = latestPointerX - downX
                                val dy = latestPointerY - downY
                                val absDx = kotlin.math.abs(dx)
                                val absDy = kotlin.math.abs(dy)
                                if (absDx > touchSlop || absDy > touchSlop) {
                                    if (
                                        latestIsFullscreen &&
                                        !isInEdgeExclusion &&
                                        absDy > touchSlop &&
                                        absDy > absDx * 1.3f
                                    ) {
                                        activeMode = if (downX < width * 0.5f) {
                                            PlayerGestureMode.VERTICAL_BRIGHTNESS
                                        } else {
                                            PlayerGestureMode.VERTICAL_VOLUME
                                        }
                                        gestureMode = activeMode
                                    }
                                    return@withTimeoutOrNull false
                                }
                            }
                        }

                        if (multiTouchCancelled) {
                            gestureMode = PlayerGestureMode.IDLE
                            return@awaitEachGesture
                        }

                        // Immediate vertical brightness or volume adjustment (fullscreen only).
                        if (activeMode == PlayerGestureMode.VERTICAL_BRIGHTNESS) {
                            pendingSingleTapJob?.cancel()
                            pendingSingleTapJob = null
                            if (originalWindowBrightness == null && activity != null) {
                                originalWindowBrightness = activity.window.attributes.screenBrightness
                            }
                            val startBrightness = PlayerHardwareControls.readEffectiveBrightness(activity)
                            val anchorY = latestPointerY
                            showBrightnessIndicator(startBrightness)
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.count { it.pressed } > 1) break
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) break
                                    val deltaUp = anchorY - change.position.y
                                    val updated = (startBrightness + deltaUp / verticalFullRangePx)
                                        .coerceIn(
                                            PlayerHardwareControls.MIN_BRIGHTNESS,
                                            PlayerHardwareControls.MAX_BRIGHTNESS
                                        )
                                    PlayerHardwareControls.applyWindowBrightness(activity, updated)
                                    showBrightnessIndicator(updated)
                                    change.consume()
                                }
                            } finally {
                                hideBrightnessIndicatorDelayed()
                                gestureMode = PlayerGestureMode.IDLE
                            }
                            return@awaitEachGesture
                        }

                        if (activeMode == PlayerGestureMode.VERTICAL_VOLUME) {
                            pendingSingleTapJob?.cancel()
                            pendingSingleTapJob = null
                            val (startVol, maxVol) = PlayerHardwareControls.readVolumeState(context)
                            var lastAppliedVol = startVol
                            val startFraction = startVol.toFloat() / maxVol.toFloat()
                            val anchorY = latestPointerY
                            showVolumeIndicator(startFraction)
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.count { it.pressed } > 1) break
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) break
                                    val deltaUp = anchorY - change.position.y
                                    val fraction = (startFraction + deltaUp / verticalFullRangePx)
                                        .coerceIn(0f, 1f)
                                    val step = (fraction * maxVol).toInt().coerceIn(0, maxVol)
                                    if (step != lastAppliedVol) {
                                        lastAppliedVol = step
                                        PlayerHardwareControls.applyVolumeStep(context, step, maxVol)
                                    }
                                    showVolumeIndicator(fraction)
                                    change.consume()
                                }
                            } finally {
                                hideVolumeIndicatorDelayed()
                                gestureMode = PlayerGestureMode.IDLE
                            }
                            return@awaitEachGesture
                        }

                        // Early horizontal drag before long-press cancels tap without entering seek.
                        if (longPressWaitResult == false) {
                            gestureMode = PlayerGestureMode.IDLE
                            return@awaitEachGesture
                        }

                        // Long press recognized -> TEMPORARY_SPEED (with transitions to SPEED_PIN or PRECISE_SEEK).
                        if (longPressWaitResult == null) {
                            pendingSingleTapJob?.cancel()
                            pendingSingleTapJob = null
                            val anchorX = latestPointerX
                            val anchorY = latestPointerY
                            val startedLocked = latestSpeedBoostState == SpeedBoostState.LOCKED_BOOST
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)

                            if (startedLocked) {
                                activeMode = PlayerGestureMode.SPEED_PIN
                                gestureMode = activeMode
                                isUnlockGestureActive = true
                                var readyToUnlock = false
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        if (event.changes.count { it.pressed } > 1) {
                                            readyToUnlock = false
                                            break
                                        }
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                        if (change == null || !change.pressed) break
                                        val downwardDrag = (change.position.y - anchorY).coerceAtLeast(0f)
                                        speedLockDragProgress = (downwardDrag / lockDragThresholdPx).coerceIn(0f, 1f)
                                        val crossedThreshold = downwardDrag >= lockDragThresholdPx
                                        if (crossedThreshold && !readyToUnlock) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        readyToUnlock = crossedThreshold
                                        change.consume()
                                    }
                                    if (readyToUnlock) {
                                        val restored = controller.unlockSpeedBoost()
                                        showRestoredSpeedConfirmation(restored)
                                    }
                                } finally {
                                    speedLockDragProgress = 0f
                                    isUnlockGestureActive = false
                                    gestureMode = PlayerGestureMode.IDLE
                                }
                            } else {
                                activeMode = PlayerGestureMode.TEMPORARY_SPEED
                                gestureMode = activeMode
                                controller.startTempSpeedBoost()
                                var readyToLock = false
                                var completedNaturally = false
                                var seekOriginMs = 0L
                                var seekDurationMs = 0L
                                var seekAnchorX = anchorX
                                var seekTarget = 0L

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        if (event.changes.count { it.pressed } > 1) {
                                            completedNaturally = false
                                            break
                                        }
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                        if (change == null || !change.pressed) {
                                            completedNaturally = change != null
                                            break
                                        }

                                        if (activeMode == PlayerGestureMode.PRECISE_SEEK) {
                                            val deltaX = change.position.x - seekAnchorX
                                            seekTarget = PlayerHardwareControls.computePreciseSeekTarget(
                                                originPositionMs = seekOriginMs,
                                                durationMs = seekDurationMs,
                                                deltaXPx = deltaX,
                                                containerWidthPx = width
                                            )
                                            preciseSeekTargetMs = seekTarget
                                            preciseSeekDeltaMs = seekTarget - seekOriginMs
                                            controller.updateScrubTarget(seekTarget)
                                            change.consume()
                                        } else {
                                            val downwardDrag = (change.position.y - anchorY).coerceAtLeast(0f)
                                            val absHorizDrag = kotlin.math.abs(change.position.x - anchorX)

                                            // Transition: TEMPORARY_SPEED -> PRECISE_SEEK (fullscreen only)
                                            if (
                                                latestIsFullscreen &&
                                                absHorizDrag >= preciseSeekThresholdPx &&
                                                absHorizDrag > downwardDrag * 1.15f
                                            ) {
                                                controller.endTempSpeedBoost()
                                                speedLockDragProgress = 0f
                                                if (latestIsLive || latestDurationMs <= 0L) {
                                                    flashSeekingUnavailable()
                                                    completedNaturally = false
                                                    break
                                                }
                                                activeMode = PlayerGestureMode.PRECISE_SEEK
                                                gestureMode = activeMode
                                                seekOriginMs = latestPositionMs.coerceAtLeast(0L)
                                                seekDurationMs = latestDurationMs
                                                seekAnchorX = change.position.x
                                                seekTarget = seekOriginMs
                                                preciseSeekTargetMs = seekOriginMs
                                                preciseSeekDeltaMs = 0L
                                                controller.beginScrubbing(ScrubSource.PRECISE_SEEK)
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                change.consume()
                                            } else {
                                                // Transition: TEMPORARY_SPEED -> SPEED_PIN candidate
                                                speedLockDragProgress = (downwardDrag / lockDragThresholdPx).coerceIn(0f, 1f)
                                                val crossedThreshold = downwardDrag >= lockDragThresholdPx
                                                if (crossedThreshold && !readyToLock) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                }
                                                readyToLock = crossedThreshold
                                                change.consume()
                                            }
                                        }
                                    }

                                    when {
                                        activeMode == PlayerGestureMode.PRECISE_SEEK -> {
                                            if (completedNaturally) {
                                                controller.commitScrubbing(seekTarget)
                                                registerInteraction()
                                            } else {
                                                controller.cancelScrubbing()
                                            }
                                        }
                                        completedNaturally && readyToLock -> {
                                            controller.lockTempSpeedBoost()
                                        }
                                        else -> {
                                            controller.endTempSpeedBoost()
                                        }
                                    }
                                } finally {
                                    speedLockDragProgress = 0f
                                    if (activeMode != PlayerGestureMode.PRECISE_SEEK && (!readyToLock || !completedNaturally)) {
                                        controller.endTempSpeedBoost()
                                    }
                                    gestureMode = PlayerGestureMode.IDLE
                                }
                            }
                            return@awaitEachGesture
                        }

                        // Short tap / double-tap seek.
                        if (releasedBeforeLongPress) {
                            val now = System.currentTimeMillis()
                            val isLeftZone = downX < width * 0.38f
                            val isRightZone = downX > width * 0.62f
                            val sameSideAsLast = when {
                                isLeftZone && lastTapWasLeft == true -> true
                                isRightZone && lastTapWasLeft == false -> true
                                else -> false
                            }

                            if (sameSideAsLast && now - lastTapTimeMs <= DOUBLE_TAP_WINDOW_MS) {
                                pendingSingleTapJob?.cancel()
                                pendingSingleTapJob = null
                                lastTapTimeMs = 0L
                                lastTapWasLeft = null
                                if (isLeftZone) {
                                    controller.seekBy(-SEEK_DELTA_MS)
                                    triggerSeekFeedback(isForward = false)
                                } else {
                                    controller.seekBy(SEEK_DELTA_MS)
                                    triggerSeekFeedback(isForward = true)
                                }
                                registerInteraction()
                            } else {
                                lastTapTimeMs = now
                                lastTapWasLeft = when {
                                    isLeftZone -> true
                                    isRightZone -> false
                                    else -> null
                                }
                                pendingSingleTapJob?.cancel()
                                pendingSingleTapJob = scope.launch {
                                    delay(DOUBLE_TAP_WINDOW_MS)
                                    if (!latestIsInitialLoading) {
                                        controlsVisible = !latestControlsVisible
                                        if (controlsVisible) registerInteraction()
                                    }
                                }
                            }
                        }
                        gestureMode = PlayerGestureMode.IDLE
                    }
                }
        )

        // Initial loading or mid-playback buffering spinner (never shown on terminal error or ended state).
        val showLoadingSpinner = state.errorMessage == null &&
            (isInitialLoading || state.isBuffering) &&
            !state.isEnded
        val spinnerSize = if (isInitialLoading) 44.dp else 36.dp
        AnimatedVisibility(
            visible = showLoadingSpinner,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            CircularProgressIndicator(
                color = PlayerLavender,
                strokeWidth = 3.dp,
                modifier = Modifier.size(spinnerSize)
            )
        }

        // Double-tap seek feedback pills.
        SeekRippleFeedback(
            visible = showRewindFeedback && !isLocked,
            isForward = false,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 40.dp)
        )
        SeekRippleFeedback(
            visible = showForwardFeedback && !isLocked,
            isForward = true,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 40.dp)
        )

        // Main controls overlay (hidden in PiP, during initial load, when locked, errored, panel open, or temp 2x hold).
        val showControls = !isInPipMode &&
            controlsVisible &&
            !isInitialLoading &&
            !isLocked &&
            !playerGuideVisible &&
            activePanel == null &&
            state.errorMessage == null &&
            !state.isTempSpeedActive &&
            !isUnlockGestureActive &&
            gestureMode != PlayerGestureMode.VERTICAL_BRIGHTNESS &&
            gestureMode != PlayerGestureMode.VERTICAL_VOLUME &&
            gestureMode != PlayerGestureMode.PRECISE_SEEK

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(220)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isFullscreen) 110.dp else 72.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = if (isFullscreen) 0.78f else 0.62f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isFullscreen) 170.dp else 96.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = if (isFullscreen) 0.88f else 0.76f)
                                )
                            )
                        )
                )

                if (!isFullscreen) {
                    // MINIMAL PORTRAIT TOP BAR: Back (left) | Settings (right) — no duplicate title
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .then(safeInsetsModifier)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        if (canEnterPip) {
                            IconButton(
                                onClick = {
                                    onEnterPip()
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PictureInPictureAlt,
                                    contentDescription = "Enter Picture-in-Picture",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                activePanel = PlayerPanelType.SETTINGS
                                registerInteraction()
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Playback settings",
                                tint = TextPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // MINIMAL PORTRAIT CENTER: Single Play/Pause only (no Rewind/Forward buttons)
                    AnimatedVisibility(
                        visible = !showLoadingSpinner,
                        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.9f, animationSpec = tween(180)),
                        exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.9f, animationSpec = tween(140)),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        IconButton(
                            onClick = {
                                controller.togglePlayPause()
                                registerInteraction()
                            },
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.40f))
                        ) {
                            AnimatedContent(
                                targetState = Triple(state.isPlaying, state.isEnded, Unit),
                                transitionSpec = {
                                    (fadeIn(tween(140)) + scaleIn(initialScale = 0.8f)) togetherWith
                                        (fadeOut(tween(120)) + scaleOut(targetScale = 0.8f))
                                },
                                label = "portraitPlayPauseIcon"
                            ) { (isPlaying, isEnded, _) ->
                                val icon = when {
                                    isEnded -> Icons.Default.Replay
                                    isPlaying -> Icons.Default.Pause
                                    else -> Icons.Default.PlayArrow
                                }
                                val description = when {
                                    isEnded -> "Replay"
                                    isPlaying -> "Pause"
                                    else -> "Play"
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = description,
                                    tint = if (isPlaying) TextPrimary else PlayerLavender,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                    }

                    // MINIMAL PORTRAIT BOTTOM: Timestamp + Fullscreen + thin seek bar
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .then(safeInsetsModifier)
                            .padding(start = 12.dp, end = 4.dp, bottom = 0.dp)
                    ) {
                        val duration = state.durationMs.coerceAtLeast(0L)
                        val displayPosition = if (isScrubbing) scrubPositionMs else state.positionMs
                        val isSeekable = duration > 0L && state.availableDetails?.isLive != true

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isSeekable) {
                                Text(
                                    text = "${Formatters.formatDurationMillis(displayPosition)} / ${Formatters.formatDurationMillis(duration)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.5.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color.White.copy(alpha = 0.90f),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = {
                                    updateFullscreen(true)
                                    registerInteraction()
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Fullscreen,
                                    contentDescription = "Enter fullscreen",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        if (isSeekable) {
                            CinematicSeekBar(
                                positionMs = displayPosition,
                                bufferedPositionMs = state.bufferedPositionMs,
                                durationMs = duration,
                                enabled = true,
                                onScrubStart = {
                                    isScrubbing = true
                                    scrubPositionMs = displayPosition
                                    controller.beginScrubbing(ScrubSource.TIMELINE)
                                    registerInteraction()
                                },
                                onScrubChange = { pos ->
                                    scrubPositionMs = pos
                                    controller.updateScrubTarget(pos)
                                },
                                onScrubEnd = { pos ->
                                    scrubPositionMs = pos
                                    isScrubbing = false
                                    if (controller.uiState.value.isScrubbing) {
                                        controller.commitScrubbing(pos)
                                    } else {
                                        controller.seekTo(pos)
                                    }
                                    registerInteraction()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 8.dp)
                            )
                        }
                    }
                } else {
                // Top bar: Back | Video title + real quality/audio summary (no top-right overflow)
                val qualityAudioSummary = remember(state.availableDetails, state.selectedVideoUrl, state.selectedAudioUrl, state.sourceLabel) {
                    val detailsRef = state.availableDetails
                    val activeVideo = detailsRef?.let { d ->
                        (d.videoOnlyStreams + d.muxedStreams).firstOrNull { it.url == state.selectedVideoUrl }
                    }
                    val activeAudio = detailsRef?.audioStreams?.firstOrNull { it.url == state.selectedAudioUrl }
                    val qualityPart = activeVideo?.resolution?.takeIf { it.isNotBlank() }
                        ?: state.sourceLabel.takeIf { it.isNotBlank() }
                    val audioPart = when (activeAudio?.audioTrackType) {
                        org.schabi.newpipe.extractor.stream.AudioTrackType.ORIGINAL -> "Original audio"
                        org.schabi.newpipe.extractor.stream.AudioTrackType.DUBBED ->
                            activeAudio.audioLocale?.displayLanguage?.takeIf { it.isNotBlank() } ?: "Dubbed audio"
                        else -> activeAudio?.audioLocale?.displayLanguage?.takeIf { it.isNotBlank() }
                    }
                    listOfNotNull(qualityPart, audioPart).joinToString(" · ")
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .then(safeInsetsModifier)
                        .then(if (isFullscreen) Modifier.displayCutoutPadding() else Modifier)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (isFullscreen) {
                                updateFullscreen(false)
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isFullscreen) "Exit fullscreen" else "Back",
                            tint = TextPrimary
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 16.dp)
                    ) {
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (qualityAudioSummary.isNotBlank()) {
                            Text(
                                text = qualityAudioSummary,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (isFullscreen) {
                        if (canEnterPip) {
                            IconButton(
                                onClick = onEnterPip,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PictureInPictureAlt,
                                    contentDescription = "Enter Picture-in-Picture",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = ::openPlayerGuide,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.HelpOutline,
                                contentDescription = "Player gesture guide",
                                tint = TextPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Right-edge minimal Up Next drawer chevron (fullscreen only)
                if (isFullscreen) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .displayCutoutPadding()
                            .padding(end = 6.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.22f))
                            .clickable {
                                activePanel = PlayerPanelType.UP_NEXT
                                registerInteraction()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChevronLeft,
                            contentDescription = "Open Up Next",
                            tint = TextPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                // Center playback controls: minimal Rewind 10 | Play/Pause | Forward 10
                AnimatedVisibility(
                    visible = !showLoadingSpinner,
                    enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.9f, animationSpec = tween(180)),
                    exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.9f, animationSpec = tween(140)),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(38.dp)
                    ) {
                        IconButton(
                            onClick = {
                                controller.seekBy(-SEEK_DELTA_MS)
                                triggerSeekFeedback(isForward = false)
                                registerInteraction()
                            },
                            modifier = Modifier.size(56.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Replay10,
                                contentDescription = "Rewind 10 seconds",
                                tint = TextPrimary,
                                modifier = Modifier.size(38.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                controller.togglePlayPause()
                                registerInteraction()
                            },
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.42f))
                        ) {
                            AnimatedContent(
                                targetState = Triple(state.isPlaying, state.isEnded, Unit),
                                transitionSpec = {
                                    (fadeIn(tween(140)) + scaleIn(initialScale = 0.8f)) togetherWith
                                        (fadeOut(tween(120)) + scaleOut(targetScale = 0.8f))
                                },
                                label = "playPauseIcon"
                            ) { (isPlaying, isEnded, _) ->
                                val icon = when {
                                    isEnded -> Icons.Default.Replay
                                    isPlaying -> Icons.Default.Pause
                                    else -> Icons.Default.PlayArrow
                                }
                                val description = when {
                                    isEnded -> "Replay"
                                    isPlaying -> "Pause"
                                    else -> "Play"
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = description,
                                    tint = if (isPlaying) TextPrimary else PlayerLavender,
                                    modifier = Modifier.size(48.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                controller.seekBy(SEEK_DELTA_MS)
                                triggerSeekFeedback(isForward = true)
                                registerInteraction()
                            },
                            modifier = Modifier.size(56.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Forward10,
                                contentDescription = "Forward 10 seconds",
                                tint = TextPrimary,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                }

                // Bottom timeline + minimal 3-action bar: Lock | Fit | Settings
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .then(safeInsetsModifier)
                        .then(if (isFullscreen) Modifier.displayCutoutPadding() else Modifier)
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                ) {
                    val duration = state.durationMs.coerceAtLeast(0L)
                    val displayPosition = if (isScrubbing) scrubPositionMs else state.positionMs
                    val isSeekable = duration > 0L && state.availableDetails?.isLive != true

                    if (isSeekable) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = Formatters.formatDurationMillis(displayPosition),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = TextPrimary,
                                fontWeight = FontWeight.Medium
                            )
                            CinematicSeekBar(
                                positionMs = displayPosition,
                                bufferedPositionMs = state.bufferedPositionMs,
                                durationMs = duration,
                                enabled = true,
                                onScrubStart = {
                                    isScrubbing = true
                                    scrubPositionMs = displayPosition
                                    controller.beginScrubbing(ScrubSource.TIMELINE)
                                    registerInteraction()
                                },
                                onScrubChange = { pos ->
                                    scrubPositionMs = pos
                                    controller.updateScrubTarget(pos)
                                },
                                onScrubEnd = { pos ->
                                    scrubPositionMs = pos
                                    isScrubbing = false
                                    if (controller.uiState.value.isScrubbing) {
                                        controller.commitScrubbing(pos)
                                    } else {
                                        controller.seekTo(pos)
                                    }
                                    registerInteraction()
                                },
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = Formatters.formatDurationMillis(duration),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = Color.White.copy(alpha = 0.72f)
                            )
                            if (!isFullscreen) {
                                IconButton(
                                    onClick = {
                                        updateFullscreen(true)
                                        registerInteraction()
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Fullscreen,
                                        contentDescription = "Enter fullscreen",
                                        tint = TextPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    } else if (!isFullscreen) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            IconButton(
                                onClick = {
                                    updateFullscreen(true)
                                    registerInteraction()
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Fullscreen,
                                    contentDescription = "Enter fullscreen",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BottomActionChip(
                            icon = Icons.Default.Lock,
                            label = "Lock",
                            onClick = {
                                isLocked = true
                                controlsVisible = false
                                registerInteraction()
                            }
                        )
                        BottomActionChip(
                            icon = Icons.Default.AspectRatio,
                            label = state.resizeMode.label,
                            highlighted = state.resizeMode != VideoResizeMode.FIT,
                            onClick = {
                                controller.cycleResizeMode()
                                showResizeFeedback(controller.uiState.value.resizeMode)
                                registerInteraction()
                            }
                        )
                        BottomActionChip(
                            icon = Icons.Default.Settings,
                            label = "Settings",
                            onClick = {
                                activePanel = PlayerPanelType.SETTINGS
                                registerInteraction()
                            }
                        )
                    }
                }
                }
            }
        }

        // Thin read-only progress bar along bottom edge when portrait controls are hidden.
        val showPortraitEdgeProgress = !isInPipMode &&
            !isFullscreen &&
            !showControls &&
            !isInitialLoading &&
            state.errorMessage == null &&
            state.durationMs > 0L &&
            state.availableDetails?.isLive != true
        if (showPortraitEdgeProgress) {
            val edgeFraction = (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.BottomCenter)
                    .background(Color.White.copy(alpha = 0.16f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(edgeFraction)
                        .height(2.dp)
                        .background(PlayerLavender)
                )
            }
        }

        // Top-center 2x speed boost / drag-to-lock / locked pill / drag-to-unlock / restored confirmation.
        if (!isInPipMode && !isLocked && activePanel == null) {
            SpeedBoostIndicator(
                boostState = state.speedBoostState,
                dragProgress = speedLockDragProgress,
                isUnlockGestureActive = isUnlockGestureActive,
                restoredSpeedLabel = restoredSpeedLabel,
                onUnlockSpeed = {
                    val restored = controller.unlockSpeedBoost()
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showRestoredSpeedConfirmation(restored)
                    registerInteraction()
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .then(safeInsetsModifier)
                    .padding(top = 18.dp)
            )
        }

        // Minimal unlock affordance when player touch lock is enabled.
        AnimatedVisibility(
            visible = isLocked && !isInPipMode,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(safeInsetsModifier)
                .padding(bottom = 28.dp)
        ) {
            UnlockPlayerPill(
                dimmed = isUnlockDimmed,
                onUnlock = {
                    isLocked = false
                    controlsVisible = true
                    registerInteraction()
                }
            )
        }

        // Playback error overlay (hidden when Settings/Quality panel is open so users can switch quality)
        if (state.errorMessage != null && activePanel == null && !isInPipMode) {
            PlayerErrorOverlay(
                title = state.qualityErrorTitle,
                message = state.errorMessage.orEmpty(),
                debugDiagnostic = state.debugDiagnostic,
                onRetry = controller::retry,
                onTryAuto = { controller.selectAutoQuality() },
                onChangeQuality = {
                    activePanel = PlayerPanelType.SETTINGS
                    registerInteraction()
                },
                onBack = onBack,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            )
        }

        // Transient nonblocking feedback banner after automatic quality recovery.
        AnimatedVisibility(
            visible = !isInPipMode && state.qualityRecoveryMessage != null && state.errorMessage == null && activePanel == null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(200)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .then(safeInsetsModifier)
                .padding(top = 14.dp, start = 20.dp, end = 20.dp)
        ) {
            Text(
                text = state.qualityRecoveryMessage.orEmpty(),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.78f))
                    .clickable(onClick = controller::clearQualityRecoveryMessage)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            )
        }

        // Left-side Brightness & Right-side Volume indicators (clear of Up Next arrow).
        VerticalGestureIndicator(
            visible = brightnessLevel != null && !isLocked && activePanel == null,
            fraction = brightnessLevel ?: 0f,
            isBrightness = true,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .displayCutoutPadding()
                .padding(start = 28.dp)
        )
        VerticalGestureIndicator(
            visible = volumeLevel != null && !isLocked && activePanel == null,
            fraction = volumeLevel ?: 0f,
            isBrightness = false,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .displayCutoutPadding()
                .padding(end = 68.dp)
        )

        // Centered Precise Seek preview capsule during hold + horizontal drag.
        PreciseSeekOverlay(
            visible = gestureMode == PlayerGestureMode.PRECISE_SEEK && !isLocked && activePanel == null,
            targetPositionMs = preciseSeekTargetMs,
            deltaMs = preciseSeekDeltaMs,
            modifier = Modifier.align(Alignment.Center)
        )

        // Hint when precise seeking is attempted on live/non-seekable streams.
        AnimatedVisibility(
            visible = showSeekingUnavailable && !isLocked && activePanel == null,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(160)),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 110.dp)
        ) {
            Text(
                text = "Seeking unavailable",
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 16.dp, vertical = 7.dp)
            )
        }

        // Transient Fit/Fill/Zoom resize mode badge.
        AnimatedVisibility(
            visible = resizeBadgeLabel != null && !isLocked && activePanel == null,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 110.dp)
        ) {
            Text(
                text = resizeBadgeLabel.orEmpty(),
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.68f))
                    .padding(horizontal = 16.dp, vertical = 7.dp)
            )
        }

        // Unified staged Playback Settings overlay (fullscreen black in landscape, sheet in portrait).
        PlayerSettingsOverlay(
            visible = activePanel == PlayerPanelType.SETTINGS,
            isFullscreen = isFullscreen,
            details = state.availableDetails,
            selectedVideoUrl = state.selectedVideoUrl,
            isAutoQualityMode = state.isAutoQualityMode,
            selectedAudioUrl = state.selectedAudioUrl,
            selectedSubtitle = state.selectedSubtitle,
            currentSpeed = state.basePlaybackSpeed,
            onApply = { video, selectAuto, audio, subtitleChanged, subtitle, speed ->
                when {
                    selectAuto -> controller.selectAutoQuality()
                    video != null -> controller.selectQuality(video)
                }
                audio?.let { controller.selectAudio(it) }
                if (subtitleChanged) {
                    controller.selectSubtitle(subtitle)
                }
                if (speed != null) {
                    controller.setPlaybackSpeed(speed)
                    restoredSpeedLabel = null
                }
                registerInteraction()
            },
            onDismiss = {
                activePanel = null
                registerInteraction()
            }
        )

        // Cloudstream-inspired right-edge Up Next drawer (fullscreen).
        PlayerUpNextDrawer(
            visible = activePanel == PlayerPanelType.UP_NEXT && isFullscreen,
            relatedVideos = state.availableDetails?.relatedVideos.orEmpty(),
            onSelectVideo = onSelectRelatedVideo,
            onDismiss = {
                activePanel = null
                registerInteraction()
            }
        )

        // Fullscreen Player Gesture Guide overlay (first-time auto + manual Help ? button).
        PlayerGuideOverlay(
            visible = playerGuideVisible && isFullscreen,
            initialRepeatEnabled = guidePrefs.repeatEnabled,
            onDismiss = ::dismissPlayerGuide
        )
    }
}

@Composable
private fun BottomActionChip(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (highlighted) PlayerLavender else TextPrimary,
            modifier = Modifier.size(23.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlighted) PlayerLavender else TextPrimary,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@OptIn(UnstableApi::class)
private fun mapMedia3ResizeMode(mode: VideoResizeMode): Int = when (mode) {
    VideoResizeMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    VideoResizeMode.FILL, VideoResizeMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
}

private class TextureSurfaceHolder(
    val textureView: TextureView,
    var aspectRatio: Float,
    var resizeMode: VideoResizeMode,
    var owner: VideoSurfaceOwner
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
