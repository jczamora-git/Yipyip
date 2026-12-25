package com.jeizi.youprem.feature.watch

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.model.VideoDetails
import com.jeizi.youprem.player.controller.YouPremPlayerController
import com.jeizi.youprem.player.ui.PlayerScreen
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WatchScreen(
    viewModel: WatchViewModel,
    controller: YouPremPlayerController,
    onLeaveWatchPage: () -> Unit,
    onBack: () -> Unit,
    onCreatorClick: (String) -> Unit = {},
    isInPipMode: Boolean = false,
    canEnterPip: Boolean = false,
    onEnterPip: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val activity = remember(context) { context.findWatchActivity() }
    val latestOnLeaveWatchPage by rememberUpdatedState(onLeaveWatchPage)

    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    var showAboutSheet by remember { mutableStateOf(false) }
    var showCommentsSheet by remember { mutableStateOf(false) }
    var linkCopied by remember { mutableStateOf(false) }
    var copyFeedbackJob by remember { mutableStateOf<Job?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val atmosphereColor = rememberArtworkAtmosphereColor(state.details?.thumbnailUrl)

    // Keep the Activity-scoped PlaybackSessionViewModel controller alive when minimizing
    // back to other in-app screens so the floating mini-player continues playing smoothly.
    // The TextureView is safely detached inside PlayerScreen's AndroidView disposal.
    DisposableEffect(activity) {
        onDispose {
            copyFeedbackJob?.cancel()
        }
    }

    // Pause current playback immediately while loading a DIFFERENT newly selected Up Next
    // video so old audio never plays over the loading spinner. Never pause when restoring
    // the exact video already active in the mini-player.
    LaunchedEffect(state.isLoading, state.currentVideoUrl) {
        if (state.isLoading && !controller.isSameActiveVideo(state.currentVideoUrl)) {
            controller.player.pause()
        }
    }

    // Close overlays cleanly when switching videos.
    LaunchedEffect(state.currentVideoUrl) {
        showAboutSheet = false
        showCommentsSheet = false
        linkCopied = false
    }

    BackHandler(enabled = showAboutSheet || showCommentsSheet) {
        when {
            showCommentsSheet -> showCommentsSheet = false
            showAboutSheet -> showAboutSheet = false
        }
    }

    fun shareOriginalUrl(details: VideoDetails) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, details.title)
            putExtra(Intent.EXTRA_TEXT, details.url)
        }
        runCatching {
            context.startActivity(Intent.createChooser(shareIntent, "Share video"))
        }
    }

    fun copyOriginalUrl(details: VideoDetails) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(details.title, details.url))
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        linkCopied = true
        copyFeedbackJob?.cancel()
        copyFeedbackJob = scope.launch {
            delay(1_800L)
            linkCopied = false
        }
    }

    val playerContainerModifier = if (isInPipMode || isFullscreen) {
        Modifier.fillMaxSize()
    } else {
        Modifier
            .statusBarsPadding()
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Single stable slot for inline 16:9 and fullscreen playback.
            // Video pixels stay completely unobstructed (no atmospheric gradient over video).
            Box(modifier = playerContainerModifier.background(AmoledBlack)) {
                when {
                    state.details != null && state.playbackSource != null -> {
                        val details = state.details!!
                        val source = state.playbackSource!!
                        PlayerScreen(
                            controller = controller,
                            title = details.title,
                            source = source,
                            videoUrl = details.url,
                            details = details,
                            isFullscreenOverride = isFullscreen,
                            onFullscreenChange = { isFullscreen = it },
                            manageLifecycleRelease = false,
                            isInPipMode = isInPipMode,
                            canEnterPip = canEnterPip,
                            onEnterPip = onEnterPip,
                            onSelectRelatedVideo = { related ->
                                isFullscreen = false
                                viewModel.switchVideo(related.url)
                                scope.launch { listState.scrollToItem(0) }
                            },
                            onBack = onBack,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    state.isLoading -> {
                        WatchPlayerLoadingBox(onBack = onBack)
                    }

                    else -> {
                        WatchPlayerErrorBox(
                            message = state.errorMessage ?: "Unable to load this video.",
                            onRetry = viewModel::retry,
                            onBack = onBack
                        )
                    }
                }
            }

            if (!isFullscreen && !isInPipMode) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(AmoledBlack)
                ) {
                    // Subtle dynamic artwork atmosphere ONLY behind the Watch Page header.
                    WatchAmbientBackground(
                        atmosphereColor = atmosphereColor,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(bottom = 36.dp)
                    ) {
                        val details = state.details
                        if (details != null) {
                            item(key = "header_${details.url}") {
                                AnimatedContent(
                                    targetState = details,
                                    transitionSpec = {
                                        fadeIn(tween(240)) togetherWith fadeOut(tween(160))
                                    },
                                    label = "watchHeaderTransition"
                                ) { currentDetails ->
                                    Column {
                                        WatchVideoHeader(details = currentDetails)
                                        WatchChannelRow(
                                            details = currentDetails,
                                            isSaved = state.isSaved,
                                            linkCopied = linkCopied,
                                            onOpenAbout = { showAboutSheet = true },
                                            onToggleSave = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                viewModel.toggleSaved()
                                            },
                                            onShare = { shareOriginalUrl(currentDetails) },
                                            onCopyLink = { copyOriginalUrl(currentDetails) },
                                            onCreatorClick = onCreatorClick
                                        )
                                    }
                                }
                            }

                            item(key = "comments_${details.url}") {
                                Spacer(modifier = Modifier.height(10.dp))
                                WatchCommentsPreview(
                                    commentsState = state.commentsState,
                                    onOpenComments = {
                                        viewModel.ensureCommentsLoaded()
                                        showCommentsSheet = true
                                    }
                                )
                            }

                            if (details.relatedVideos.isNotEmpty()) {
                                item(key = "up_next_shelf_${details.url}") {
                                    Spacer(modifier = Modifier.height(30.dp))
                                    HorizontalVideoShelf(
                                        title = "Up Next",
                                        videos = details.relatedVideos,
                                        onVideoClick = { relatedVideo ->
                                            viewModel.switchVideo(relatedVideo.url)
                                            scope.launch { listState.scrollToItem(0) }
                                        }
                                    )
                                }
                            }
                        } else if (state.isLoading) {
                            item(key = "loading_skeleton") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 20.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.9f)
                                            .height(26.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(FloatingSurface)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.55f)
                                            .height(14.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(FloatingSurface)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        repeat(3) {
                                            Box(
                                                modifier = Modifier
                                                    .width(88.dp)
                                                    .height(44.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(FloatingSurface)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Opaque high-contrast About sheet (portrait) / side panel (landscape).
        WatchAboutSheet(
            visible = showAboutSheet,
            details = state.details,
            onCopyLink = { details -> copyOriginalUrl(details) },
            onDismiss = { showAboutSheet = false }
        )

        // Opaque high-contrast Comments sheet (portrait) / side panel (landscape).
        WatchCommentsSheet(
            visible = showCommentsSheet,
            commentsState = state.commentsState,
            onRefresh = viewModel::refreshComments,
            onLoadMore = viewModel::loadMoreComments,
            onToggleReplies = viewModel::toggleReplies,
            onLoadMoreReplies = viewModel::loadMoreReplies,
            onDismiss = { showCommentsSheet = false }
        )
    }
}

@Composable
private fun WatchPlayerLoadingBox(onBack: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = TextPrimary
            )
        }
        CircularProgressIndicator(
            color = PlayerLavender,
            strokeWidth = 3.dp,
            modifier = Modifier
                .size(38.dp)
                .align(Alignment.Center)
        )
    }
}

@Composable
private fun WatchPlayerErrorBox(
    message: String,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0D))
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("Back", color = TextSecondary)
            }
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PlayerLavender,
                    contentColor = AmoledBlack
                )
            ) {
                Text("Retry", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private tailrec fun Context.findWatchActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findWatchActivity()
    else -> null
}
