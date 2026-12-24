package com.jeizi.youprem.core.navigation

import android.graphics.SurfaceTexture
import android.util.Log
import android.view.TextureView
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import coil3.compose.AsyncImage
import com.jeizi.youprem.core.design.BorderSubtle
import com.jeizi.youprem.core.design.ElevatedSurface
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.TextMuted
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.BuildConfig
import com.jeizi.youprem.player.controller.PlayerUiState
import com.jeizi.youprem.player.controller.VideoSurfaceOwner
import com.jeizi.youprem.player.controller.YouPremPlayerController

private class MiniPlayerSurfaceHolder(
    val textureView: TextureView,
    var aspectRatio: Float = 16f / 9f,
    var shouldOwnSurface: Boolean = false
)

/**
 * Mochy-inspired Mini Cinema Strip with LIVE 16:9 video playback powered by the
 * single authoritative [YouPremPlayerController]. Never creates a second ExoPlayer
 * or triggers stream re-extraction.
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalFoundationApi::class)
@Composable
fun YouPremMiniPlayer(
    visible: Boolean,
    controller: YouPremPlayerController?,
    playerState: PlayerUiState,
    onTapBody: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible && controller != null && playerState.hasActiveMedia,
        enter = fadeIn(tween(200)) + slideInVertically(initialOffsetY = { it / 2 }, animationSpec = tween(240)),
        exit = fadeOut(tween(180)) + slideOutVertically(targetOffsetY = { it / 2 }, animationSpec = tween(200)),
        modifier = modifier
    ) {
        val progress = if (playerState.durationMs > 0L) {
            (playerState.positionMs.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val showBuffering = playerState.isBuffering && playerState.errorMessage == null && !playerState.isEnded
        val activeController = controller ?: return@AnimatedVisibility

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .height(84.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(22.dp),
                    ambientColor = Color.Black.copy(alpha = 0.6f),
                    spotColor = Color.Black.copy(alpha = 0.78f)
                )
                .clip(RoundedCornerShape(22.dp))
                .background(FloatingSurface)
                .border(
                    width = 1.dp,
                    color = BorderSubtle.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(22.dp)
                )
                .clickable(onClick = onTapBody)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(start = 8.dp, end = 4.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Live 16:9 video preview reusing the single authoritative ExoPlayer.
                Box(
                    modifier = Modifier
                        .width(126.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(ElevatedSurface),
                    contentAlignment = Alignment.Center
                ) {
                    if (!playerState.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = playerState.thumbnailUrl,
                            contentDescription = playerState.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    AndroidView(
                        factory = { ctx ->
                            val initialRatio = playerState.videoAspectRatio
                            val holder = MiniPlayerSurfaceHolder(
                                textureView = TextureView(ctx),
                                aspectRatio = initialRatio,
                                shouldOwnSurface = visible
                            )
                            val textureView = holder.textureView.apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                    override fun onSurfaceTextureAvailable(
                                        surface: SurfaceTexture,
                                        width: Int,
                                        height: Int
                                    ) {
                                        if (holder.shouldOwnSurface) {
                                            if (BuildConfig.DEBUG) {
                                                Log.d(
                                                    "YipyipVideoSurface",
                                                    "[${activeController.instanceId}] Mini onSurfaceTextureAvailable ${width}x$height"
                                                )
                                            }
                                            activeController.attachTextureView(
                                                textureView = this@apply,
                                                owner = VideoSurfaceOwner.MINI_PLAYER,
                                                forceRebind = true
                                            )
                                        }
                                    }

                                    override fun onSurfaceTextureSizeChanged(
                                        surface: SurfaceTexture,
                                        width: Int,
                                        height: Int
                                    ) = Unit

                                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                                        if (BuildConfig.DEBUG) {
                                            Log.d(
                                                "YipyipVideoSurface",
                                                "[${activeController.instanceId}] Mini onSurfaceTextureDestroyed"
                                            )
                                        }
                                        activeController.detachTextureView(
                                            this@apply,
                                            VideoSurfaceOwner.MINI_PLAYER
                                        )
                                        return true
                                    }

                                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                                }
                            }
                            AspectRatioFrameLayout(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                setAspectRatio(initialRatio)
                                addView(textureView)
                                tag = holder
                                if (holder.shouldOwnSurface && textureView.isAvailable) {
                                    activeController.attachTextureView(
                                        textureView = textureView,
                                        owner = VideoSurfaceOwner.MINI_PLAYER
                                    )
                                }
                            }
                        },
                        update = { frameLayout ->
                            val holder = frameLayout.tag as? MiniPlayerSurfaceHolder ?: return@AndroidView
                            val targetRatio = playerState.videoAspectRatio
                            if (kotlin.math.abs(holder.aspectRatio - targetRatio) > 0.001f) {
                                holder.aspectRatio = targetRatio
                                frameLayout.setAspectRatio(targetRatio)
                            }
                            holder.shouldOwnSurface = visible
                            if (!visible) {
                                // Stop competing with Watch/Fullscreen immediately during exit animation.
                                activeController.detachTextureView(
                                    holder.textureView,
                                    VideoSurfaceOwner.MINI_PLAYER
                                )
                            } else if (
                                holder.textureView.isAttachedToWindow &&
                                holder.textureView.isAvailable &&
                                !activeController.isTextureViewBound(holder.textureView)
                            ) {
                                activeController.attachTextureView(
                                    holder.textureView,
                                    VideoSurfaceOwner.MINI_PLAYER
                                )
                            }
                        },
                        onRelease = { frameLayout ->
                            val holder = frameLayout.tag as? MiniPlayerSurfaceHolder
                            if (holder != null) {
                                holder.shouldOwnSurface = false
                                holder.textureView.surfaceTextureListener = null
                                activeController.detachTextureView(
                                    holder.textureView,
                                    VideoSurfaceOwner.MINI_PLAYER
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playerState.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 13.sp,
                            letterSpacing = (-0.1).sp
                        ),
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(
                            iterations = Int.MAX_VALUE,
                            initialDelayMillis = 1200,
                            repeatDelayMillis = 1200
                        )
                    )
                    if (playerState.channelName.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = playerState.channelName,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (showBuffering) {
                    Box(
                        modifier = Modifier.size(38.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = PlayerLavender,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                            tint = PlayerLavender,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close mini-player",
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Thin 2dp read-only progress bar along the lower edge.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.BottomCenter)
                    .background(Color.White.copy(alpha = 0.10f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(2.dp)
                        .background(PlayerLavender)
                )
            }
        }
    }
}
