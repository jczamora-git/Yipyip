package com.jeizi.youprem.player.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.util.Log
import android.view.Gravity
import android.view.TextureView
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
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueuePlayNext
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Speed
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
import com.jeizi.youprem.data.model.PlaybackSource
import com.jeizi.youprem.data.model.VideoDetails
import com.jeizi.youprem.data.model.VideoSummary
import com.jeizi.youprem.player.controller.SpeedBoostState
import com.jeizi.youprem.player.controller.VideoResizeMode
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

    fun registerInteraction() {
        interactionTick++
    }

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

    DisposableEffect(lifecycleOwner, controller, activity) {
        val observer = LifecycleEventObserver { _, event ->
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
        // Video surface: TextureView inside AspectRatioFrameLayout with owner safeguards.
        AndroidView(
            factory = { ctx ->
                val textureView = TextureView(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        Gravity.CENTER
                    )
                    keepScreenOn = true
                }
                val initialRatio = state.videoAspectRatio
                val holder = TextureSurfaceHolder(
                    textureView = textureView,
                    aspectRatio = initialRatio,
                    resizeMode = state.resizeMode,
                    isAttachedToPlayer = true
                )
                AspectRatioFrameLayout(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    resizeMode = mapMedia3ResizeMode(state.resizeMode)
                    setAspectRatio(initialRatio)
                    addView(textureView)
                    tag = holder
                    controller.attachTextureView(textureView)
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
                if (holder.textureView.isAttachedToWindow && !holder.isAttachedToPlayer) {
                    holder.isAttachedToPlayer = true
                    controller.attachTextureView(holder.textureView)
                }
            },
            onRelease = { frameLayout ->
                val holder = frameLayout.tag as? TextureSurfaceHolder
                if (holder != null) {
                    holder.isAttachedToPlayer = false
                    controller.detachTextureView(holder.textureView)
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(lockDragThresholdPx) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        if (latestHasError || latestPanelOpen) return@awaitEachGesture

                        if (latestIsLocked) {
                            registerInteraction()
                            return@awaitEachGesture
                        }

                        val downX = down.position.x
                        val downY = down.position.y
                        var latestPointerY = downY
                        var movedPastSlop = false
                        var releasedBeforeLongPress = false

                        val longPressWaitResult = withTimeoutOrNull(LONG_PRESS_THRESHOLD_MS) {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    releasedBeforeLongPress = true
                                    return@withTimeoutOrNull true
                                }
                                latestPointerY = change.position.y
                                val dx = kotlin.math.abs(change.position.x - downX)
                                val dy = kotlin.math.abs(change.position.y - downY)
                                if (dx > touchSlop || dy > touchSlop) {
                                    movedPastSlop = true
                                    return@withTimeoutOrNull false
                                }
                            }
                        }

                        if (movedPastSlop) {
                            return@awaitEachGesture
                        }

                        if (longPressWaitResult == null) {
                            pendingSingleTapJob?.cancel()
                            pendingSingleTapJob = null
                            val lockOriginY = latestPointerY
                            val startedLocked = latestSpeedBoostState == SpeedBoostState.LOCKED_BOOST
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)

                            if (startedLocked) {
                                // FLOW B: Long press while 2x Locked -> drag down to unlock (committed on release).
                                isUnlockGestureActive = true
                                var readyToUnlock = false
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                        if (change == null || !change.pressed) break
                                        val downwardDrag = (change.position.y - lockOriginY).coerceAtLeast(0f)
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
                                }
                            } else {
                                // FLOW A: Long press from normal playback -> temp 2x, drag down to lock on release.
                                controller.startTempSpeedBoost()
                                var readyToLock = false
                                var completedNaturally = false
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                        if (change == null || !change.pressed) {
                                            completedNaturally = change != null
                                            break
                                        }
                                        val downwardDrag = (change.position.y - lockOriginY).coerceAtLeast(0f)
                                        speedLockDragProgress = (downwardDrag / lockDragThresholdPx).coerceIn(0f, 1f)
                                        val crossedThreshold = downwardDrag >= lockDragThresholdPx
                                        if (crossedThreshold && !readyToLock) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        readyToLock = crossedThreshold
                                        change.consume()
                                    }
                                    if (completedNaturally && readyToLock) {
                                        controller.lockTempSpeedBoost()
                                    } else {
                                        controller.endTempSpeedBoost()
                                    }
                                } finally {
                                    speedLockDragProgress = 0f
                                    if (!readyToLock || !completedNaturally) {
                                        controller.endTempSpeedBoost()
                                    }
                                }
                            }
                            return@awaitEachGesture
                        }

                        if (releasedBeforeLongPress) {
                            val now = System.currentTimeMillis()
                            val width = containerWidthPx.toFloat().coerceAtLeast(1f)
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

        // Main controls overlay (hidden during initial load, when locked, errored, panel open, or temp 2x hold).
        val showControls = controlsVisible &&
            !isInitialLoading &&
            !isLocked &&
            activePanel == null &&
            state.errorMessage == null &&
            !state.isTempSpeedActive &&
            !isUnlockGestureActive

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
                        .height(110.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.78f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.88f)
                                )
                            )
                        )
                )

                // Top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .then(safeInsetsModifier)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (isFullscreen) {
                                updateFullscreen(false)
                            } else {
                                onBack()
                            }
                        }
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
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (state.sourceLabel.isNotBlank()) {
                            Text(
                                text = state.sourceLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            activePanel = PlayerPanelType.MORE
                            registerInteraction()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More settings",
                            tint = TextPrimary
                        )
                    }
                }

                // Center playback controls
                AnimatedVisibility(
                    visible = !showLoadingSpinner,
                    enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.9f, animationSpec = tween(180)),
                    exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.9f, animationSpec = tween(140)),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(32.dp)
                    ) {
                        IconButton(
                            onClick = {
                                controller.seekBy(-SEEK_DELTA_MS)
                                triggerSeekFeedback(isForward = false)
                                registerInteraction()
                            },
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(PlayerCharcoalOverlay)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Replay10,
                                contentDescription = "Rewind 10 seconds",
                                tint = TextPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                controller.togglePlayPause()
                                registerInteraction()
                            },
                            modifier = Modifier
                                .size(70.dp)
                                .clip(CircleShape)
                                .background(PlayerCharcoalOverlay)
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
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                controller.seekBy(SEEK_DELTA_MS)
                                triggerSeekFeedback(isForward = true)
                                registerInteraction()
                            },
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(PlayerCharcoalOverlay)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Forward10,
                                contentDescription = "Forward 10 seconds",
                                tint = TextPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                // Bottom timeline & advanced control bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .then(safeInsetsModifier)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    val duration = state.durationMs.coerceAtLeast(0L)
                    val displayPosition = if (isScrubbing) scrubPositionMs else state.positionMs

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = Formatters.formatDurationMillis(displayPosition),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = " / ${Formatters.formatDurationMillis(duration)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(
                            onClick = {
                                updateFullscreen(!isFullscreen)
                                registerInteraction()
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) {
                                    Icons.Default.FullscreenExit
                                } else {
                                    Icons.Default.Fullscreen
                                },
                                contentDescription = if (isFullscreen) "Exit fullscreen" else "Enter fullscreen",
                                tint = TextPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    CinematicSeekBar(
                        positionMs = displayPosition,
                        bufferedPositionMs = state.bufferedPositionMs,
                        durationMs = duration,
                        enabled = duration > 0L,
                        onScrubStart = {
                            isScrubbing = true
                            registerInteraction()
                        },
                        onScrubChange = { pos ->
                            scrubPositionMs = pos
                        },
                        onScrubEnd = { pos ->
                            scrubPositionMs = pos
                            isScrubbing = false
                            controller.seekTo(pos)
                            registerInteraction()
                        }
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                                registerInteraction()
                            }
                        )
                        BottomActionChip(
                            icon = Icons.Default.HighQuality,
                            label = "Quality",
                            onClick = {
                                activePanel = PlayerPanelType.QUALITY
                                registerInteraction()
                            }
                        )
                        BottomActionChip(
                            icon = Icons.Default.GraphicEq,
                            label = "Audio",
                            onClick = {
                                activePanel = PlayerPanelType.AUDIO
                                registerInteraction()
                            }
                        )
                        BottomActionChip(
                            icon = Icons.Default.ClosedCaption,
                            label = "Subtitles",
                            highlighted = state.selectedSubtitle != null,
                            onClick = {
                                activePanel = PlayerPanelType.SUBTITLES
                                registerInteraction()
                            }
                        )
                        BottomActionChip(
                            icon = Icons.Default.Speed,
                            label = formatSpeedLabel(state.playbackSpeed),
                            highlighted = kotlin.math.abs(state.playbackSpeed - 1.0f) > 0.01f,
                            onClick = {
                                activePanel = PlayerPanelType.SPEED
                                registerInteraction()
                            }
                        )
                        BottomActionChip(
                            icon = Icons.Default.QueuePlayNext,
                            label = "Up Next",
                            onClick = {
                                activePanel = PlayerPanelType.UP_NEXT
                                registerInteraction()
                            }
                        )
                    }
                }
            }
        }

        // Top-center 2x speed boost / drag-to-lock / locked pill / drag-to-unlock / restored confirmation.
        if (!isLocked && activePanel == null) {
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
            visible = isLocked,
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

        // Playback error overlay
        if (state.errorMessage != null) {
            PlayerErrorOverlay(
                message = state.errorMessage.orEmpty(),
                debugDiagnostic = state.debugDiagnostic,
                onRetry = controller::retry,
                onBack = onBack,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            )
        }

        // Responsive settings side panel (landscape) / bottom sheet (portrait).
        PlayerOverlayPanel(
            activePanel = activePanel,
            details = state.availableDetails,
            selectedVideoUrl = state.selectedVideoUrl,
            selectedAudioUrl = state.selectedAudioUrl,
            selectedSubtitle = state.selectedSubtitle,
            currentSpeed = state.basePlaybackSpeed,
            resizeMode = state.resizeMode,
            onOpenPanel = { panel -> activePanel = panel },
            onSelectQuality = { video -> controller.selectQuality(video) },
            onSelectAudio = { audio -> controller.selectAudio(audio) },
            onSelectSubtitle = { subtitle -> controller.selectSubtitle(subtitle) },
            onSelectSpeed = { speed ->
                controller.setPlaybackSpeed(speed)
                restoredSpeedLabel = null
                registerInteraction()
            },
            onCycleResize = {
                controller.cycleResizeMode()
                registerInteraction()
            },
            onSelectRelatedVideo = onSelectRelatedVideo,
            onDismiss = {
                activePanel = null
                registerInteraction()
            }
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
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (highlighted) PlayerLavender else TextPrimary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlighted) PlayerLavender else TextPrimary,
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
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
    var isAttachedToPlayer: Boolean
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
