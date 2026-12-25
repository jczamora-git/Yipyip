package com.jeizi.youprem.player.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.PlayerCharcoalOverlay
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.PlayerLavenderGlow
import com.jeizi.youprem.core.design.PlayerSurfaceOverlay
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.core.design.YouPremTheme
import com.jeizi.youprem.player.controller.PLAYER_SPEED_OPTIONS
import com.jeizi.youprem.player.controller.SpeedBoostState
import java.util.Locale

internal fun formatSpeedLabel(speed: Float): String {
    return if (speed % 1f == 0f) {
        "${speed.toInt()}x"
    } else {
        val formatted = String.format(Locale.US, "%.2f", speed).trimEnd('0').trimEnd('.')
        "${formatted}x"
    }
}

/**
 * Compact, high-responsiveness seekbar with buffered progress, soft lavender active track,
 * generous touch height, and deferred ExoPlayer seeking until scrub release or tap.
 */
@Composable
fun CinematicSeekBar(
    positionMs: Long,
    bufferedPositionMs: Long,
    durationMs: Long,
    enabled: Boolean,
    onScrubStart: () -> Unit,
    onScrubChange: (Long) -> Unit,
    onScrubEnd: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val safeDuration = durationMs.coerceAtLeast(1L).toFloat()
    val playedFraction = if (isDragging) {
        dragFraction
    } else {
        (positionMs.toFloat() / safeDuration).coerceIn(0f, 1f)
    }
    val bufferedFraction = (bufferedPositionMs.toFloat() / safeDuration).coerceIn(0f, 1f)

    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 5.dp else 3.dp,
        animationSpec = tween(durationMillis = 150),
        label = "seekTrackHeight"
    )
    val thumbRadius by animateDpAsState(
        targetValue = if (isDragging) 8.dp else 6.dp,
        animationSpec = tween(durationMillis = 150),
        label = "seekThumbRadius"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .semantics { contentDescription = "Playback timeline" }
            .pointerInput(enabled, durationMs) {
                if (!enabled || durationMs <= 0L) return@pointerInput
                detectTapGestures { offset ->
                    val fraction = (offset.x / widthPx).coerceIn(0f, 1f)
                    onScrubEnd((fraction * durationMs).toLong())
                }
            }
            .pointerInput(enabled, durationMs) {
                if (!enabled || durationMs <= 0L) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                        onScrubStart()
                        onScrubChange((dragFraction * durationMs).toLong())
                    },
                    onDragEnd = {
                        val finalPosition = (dragFraction * durationMs).toLong()
                        isDragging = false
                        onScrubEnd(finalPosition)
                    },
                    onDragCancel = {
                        val finalPosition = (dragFraction * durationMs).toLong()
                        isDragging = false
                        onScrubEnd(finalPosition)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                        onScrubChange((dragFraction * durationMs).toLong())
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
        ) {
            val trackPx = trackHeight.toPx()
            val radius = trackPx / 2f
            val centerY = size.height / 2f
            val topY = centerY - radius
            val fullWidth = size.width

            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(0f, topY),
                size = Size(fullWidth, trackPx),
                cornerRadius = CornerRadius(radius, radius)
            )

            if (bufferedFraction > 0f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.40f),
                    topLeft = Offset(0f, topY),
                    size = Size(fullWidth * bufferedFraction, trackPx),
                    cornerRadius = CornerRadius(radius, radius)
                )
            }

            if (playedFraction > 0f) {
                drawRoundRect(
                    color = if (enabled) PlayerLavender else Color.White.copy(alpha = 0.4f),
                    topLeft = Offset(0f, topY),
                    size = Size(fullWidth * playedFraction, trackPx),
                    cornerRadius = CornerRadius(radius, radius)
                )
            }

            if (enabled) {
                val thumbX = (fullWidth * playedFraction).coerceIn(0f, fullWidth)
                if (isDragging) {
                    drawCircle(
                        color = PlayerLavenderGlow,
                        radius = (thumbRadius + 5.dp).toPx(),
                        center = Offset(thumbX, centerY)
                    )
                }
                drawCircle(
                    color = PlayerLavender,
                    radius = thumbRadius.toPx(),
                    center = Offset(thumbX, centerY)
                )
            }
        }
    }
}

@Composable
fun SeekRippleFeedback(
    visible: Boolean,
    isForward: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.85f, animationSpec = tween(140)),
        exit = fadeOut(tween(240)) + scaleOut(targetScale = 1.08f, animationSpec = tween(240)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .clip(CircleShape)
                .background(PlayerCharcoalOverlay)
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isForward) Icons.Default.FastForward else Icons.Default.FastRewind,
                contentDescription = if (isForward) "Forward 10 seconds" else "Rewind 10 seconds",
                tint = PlayerLavender,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (isForward) "+10" else "-10",
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun SpeedBoostIndicator(
    boostState: SpeedBoostState,
    dragProgress: Float,
    isUnlockGestureActive: Boolean = false,
    restoredSpeedLabel: String?,
    onUnlockSpeed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLocked = boostState == SpeedBoostState.LOCKED_BOOST
    val isTemp = boostState == SpeedBoostState.TEMP_BOOST
    val isVisible = isTemp || isLocked || restoredSpeedLabel != null

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.92f, animationSpec = tween(140)),
        exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.92f, animationSpec = tween(180)),
        modifier = modifier
    ) {
        val pillBackground = when {
            isLocked && !isUnlockGestureActive -> PlayerLavender.copy(alpha = 0.24f)
            else -> PlayerSurfaceOverlay
        }
        val iconVector = when {
            isLocked && isUnlockGestureActive && dragProgress >= 1f -> Icons.Default.LockOpen
            isLocked && isUnlockGestureActive -> Icons.Default.ArrowDownward
            isLocked -> Icons.Default.Lock
            isTemp && dragProgress > 0.15f -> Icons.Default.ArrowDownward
            else -> Icons.Default.FastForward
        }
        val label = when {
            isLocked && isUnlockGestureActive && dragProgress >= 1f -> "Release to Unlock"
            isLocked && isUnlockGestureActive -> "Drag down to unlock"
            isLocked -> "2x Locked"
            isTemp && dragProgress >= 1f -> "Release to Lock 2x"
            isTemp && dragProgress > 0.15f -> "Drag down to lock"
            isTemp -> "2x Speed"
            restoredSpeedLabel != null -> "Speed $restoredSpeedLabel"
            else -> ""
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(pillBackground)
                    .then(
                        if (isLocked) {
                            Modifier.clickable(onClick = onUnlockSpeed)
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .semantics {
                        contentDescription = if (isLocked) {
                            "2x speed locked. Long press and drag down or tap to unlock"
                        } else {
                            label
                        }
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = iconVector,
                    contentDescription = null,
                    tint = PlayerLavender,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    color = if (isLocked && !isUnlockGestureActive) PlayerLavender else TextPrimary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if ((isTemp || isUnlockGestureActive) && dragProgress > 0.05f) {
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.22f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(dragProgress.coerceIn(0f, 1f))
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(PlayerLavender)
                    )
                }
            }
        }
    }
}

@Composable
fun TempSpeedBadge(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    SpeedBoostIndicator(
        boostState = if (visible) SpeedBoostState.TEMP_BOOST else SpeedBoostState.NONE,
        dragProgress = 0f,
        restoredSpeedLabel = null,
        onUnlockSpeed = {},
        modifier = modifier
    )
}

@Composable
fun UnlockPlayerPill(
    dimmed: Boolean,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentAlpha by animateFloatAsState(
        targetValue = if (dimmed) 0.45f else 1f,
        animationSpec = tween(durationMillis = 300),
        label = "unlockAlpha"
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(PlayerCharcoalOverlay.copy(alpha = PlayerCharcoalOverlay.alpha * contentAlpha))
            .clickable(onClick = onUnlock)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .semantics { contentDescription = "Unlock player controls" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.LockOpen,
            contentDescription = null,
            tint = PlayerLavender.copy(alpha = contentAlpha),
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = "Unlock",
            color = TextPrimary.copy(alpha = contentAlpha),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun PlaybackSpeedSheet(
    visible: Boolean,
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(160))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(initialOffsetY = { it / 2 }, animationSpec = tween(220)) + fadeIn(tween(180)),
            exit = slideOutVertically(targetOffsetY = { it / 2 }, animationSpec = tween(180)) + fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 20.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(PlayerSurfaceOverlay)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(vertical = 12.dp)
            ) {
                Text(
                    text = "Playback Speed",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                PLAYER_SPEED_OPTIONS.forEach { speed ->
                    val isSelected = kotlin.math.abs(speed - currentSpeed) < 0.01f
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectSpeed(speed)
                                onDismiss()
                            }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (speed == 1.0f) "1x  (Normal)" else formatSpeedLabel(speed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isSelected) PlayerLavender else TextPrimary,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = PlayerLavender,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlayerErrorOverlay(
    message: String,
    title: String? = null,
    debugDiagnostic: String? = null,
    onRetry: () -> Unit,
    onTryAuto: (() -> Unit)? = null,
    onChangeQuality: (() -> Unit)? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(PlayerSurfaceOverlay)
            .padding(horizontal = 24.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = PlayerLavender,
            modifier = Modifier.size(34.dp)
        )
        if (!title.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        if (!debugDiagnostic.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = debugDiagnostic,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onTryAuto != null) {
                Button(
                    onClick = onTryAuto,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PlayerLavender,
                        contentColor = AmoledBlack
                    )
                ) {
                    Text("Try Auto", fontWeight = FontWeight.SemiBold)
                }
            }
            if (onChangeQuality != null) {
                TextButton(onClick = onChangeQuality) {
                    Text("Change Quality", color = PlayerLavender, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("Back", color = TextSecondary)
            }
            TextButton(onClick = onRetry) {
                Text("Retry", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun CinematicSeekBarPreview() {
    YouPremTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(AmoledBlack)
                .padding(16.dp)
        ) {
            CinematicSeekBar(
                positionMs = 45_000L,
                bufferedPositionMs = 90_000L,
                durationMs = 180_000L,
                enabled = true,
                onScrubStart = {},
                onScrubChange = {},
                onScrubEnd = {}
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun TempSpeedBadgePreview() {
    YouPremTheme {
        Box(
            modifier = Modifier
                .background(AmoledBlack)
                .padding(16.dp)
        ) {
            TempSpeedBadge(visible = true)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SeekRippleFeedbackPreview() {
    YouPremTheme {
        Row(
            modifier = Modifier
                .background(AmoledBlack)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            SeekRippleFeedback(visible = true, isForward = false)
            SeekRippleFeedback(visible = true, isForward = true)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun PlayerErrorOverlayPreview() {
    YouPremTheme {
        Box(
            modifier = Modifier
                .background(AmoledBlack)
                .padding(24.dp)
        ) {
            PlayerErrorOverlay(
                message = "Network error during playback. Check your connection and retry.",
                onRetry = {},
                onBack = {}
            )
        }
    }
}
