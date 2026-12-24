package com.jeizi.youprem.player.ui

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeizi.youprem.core.design.AccentTint
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.TextMuted
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.core.design.YipyipLogo
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sin

private const val GUIDE_PAGE_COUNT = 3

/**
 * Fullscreen landscape-first three-slide Player Gesture Guide overlay.
 * Consumes all pointer input while visible so underlying player gestures never fire.
 * Pure Compose animations with reduced-motion fallback; never modifies ExoPlayer or TextureView.
 */
@Composable
fun PlayerGuideOverlay(
    visible: Boolean,
    initialRepeatEnabled: Boolean,
    onDismiss: (repeatEnabled: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    var repeatDraft by rememberSaveable(visible, initialRepeatEnabled) {
        mutableStateOf(initialRepeatEnabled)
    }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { GUIDE_PAGE_COUNT })
    val scope = rememberCoroutineScope()

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(180)),
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(AmoledBlack.copy(alpha = 0.96f))
                .displayCutoutPadding()
                .statusBarsPadding()
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            // Top bar: Yipyip identity | Skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    YipyipLogo(
                        color = PlayerLavender,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Player Guide",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 13.sp,
                            letterSpacing = 0.3.sp
                        ),
                        color = PlayerLavender,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = { onDismiss(repeatDraft) }) {
                    Text(
                        text = "Skip",
                        color = TextSecondary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Main 3-slide pager
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                when (page) {
                    0 -> GuideSlideSwipeAdjust(reducedMotion = reducedMotion)
                    1 -> GuideSlideHoldControl(reducedMotion = reducedMotion)
                    else -> GuideSlideControlsMap(
                        repeatEnabled = repeatDraft,
                        onToggleRepeat = { repeatDraft = it }
                    )
                }
            }

            // Bottom: Page indicators + Previous / Next / Start Watching
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Indicators
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(GUIDE_PAGE_COUNT) { idx ->
                        val active = idx == pagerState.currentPage
                        val width by animateDpAsState(
                            targetValue = if (active) 22.dp else 7.dp,
                            animationSpec = tween(200),
                            label = "guideDotWidth"
                        )
                        Box(
                            modifier = Modifier
                                .width(width)
                                .height(7.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (active) PlayerLavender else Color.White.copy(alpha = 0.25f))
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                if (pagerState.currentPage > 0) {
                    TextButton(
                        onClick = {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        }
                    ) {
                        Text("Previous", color = TextSecondary, fontWeight = FontWeight.Medium)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }

                val isLastPage = pagerState.currentPage == GUIDE_PAGE_COUNT - 1
                Button(
                    onClick = {
                        if (isLastPage) {
                            onDismiss(repeatDraft)
                        } else {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PlayerLavender,
                        contentColor = AmoledBlack
                    ),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = if (isLastPage) "Start Watching" else "Next",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideSlideSwipeAdjust(reducedMotion: Boolean) {
    val phase = if (reducedMotion) 0.5f else {
        val transition = rememberInfiniteTransition(label = "swipeAdjust")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "swipePhase"
        ).value
    }
    val verticalOffsetPx = (sin(phase * Math.PI * 2.0) * 26.0).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Simplified split viewport demo
        Row(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .height(148.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(FloatingSurface)
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
        ) {
            // Left half: Brightness
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(AccentTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.BrightnessHigh,
                        contentDescription = null,
                        tint = PlayerLavender,
                        modifier = Modifier.size(26.dp)
                    )
                    Icon(
                        imageVector = Icons.Default.TouchApp,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier
                            .size(24.dp)
                            .offset { IntOffset(0, verticalOffsetPx) }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Brightness",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            // Subtle center divider
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = 0.10f))
            )
            // Right half: Volume
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = PlayerLavender,
                        modifier = Modifier.size(26.dp)
                    )
                    Icon(
                        imageVector = Icons.Default.TouchApp,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier
                            .size(24.dp)
                            .offset { IntOffset(0, -verticalOffsetPx) }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Volume",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Swipe to adjust.",
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Swipe up or down on the left for brightness, or on the right for volume.",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun GuideSlideHoldControl(reducedMotion: Boolean) {
    val phase = if (reducedMotion) 0.5f else {
        val transition = rememberInfiniteTransition(label = "holdControl")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "holdPhase"
        ).value
    }
    val downPx = (phase * 18f).roundToInt()
    val horizPx = (sin(phase * Math.PI * 2.0) * 18.0).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(0.88f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HoldDemoCard(
                badge = "2×",
                label = "Hold for speed",
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.TouchApp,
                    contentDescription = null,
                    tint = PlayerLavender,
                    modifier = Modifier.size(28.dp)
                )
            }
            HoldDemoCard(
                badge = "2× Pinned",
                label = "Hold + drag down",
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.TouchApp,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier
                        .size(28.dp)
                        .offset { IntOffset(0, downPx) }
                )
            }
            HoldDemoCard(
                badge = if (horizPx >= 0) "08:25" else "07:12",
                label = "Hold + drag sideways",
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.TouchApp,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier
                        .size(28.dp)
                        .offset { IntOffset(horizPx, 0) }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Hold to take control.",
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Hold first for 2× speed. Then drag down to pin it, or sideways to seek precisely.",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun HoldDemoCard(
    badge: String,
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .height(138.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(FloatingSurface)
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = badge,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontFeatureSettings = "tnum"
            ),
            color = PlayerLavender,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(AccentTint)
                .padding(horizontal = 10.dp, vertical = 3.dp)
        )
        Box(contentAlignment = Alignment.Center) { content() }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
            color = TextPrimary,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun GuideSlideControlsMap(
    repeatEnabled: Boolean,
    onToggleRepeat: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Simplified Player 2.0 schematic
        Box(
            modifier = Modifier
                .fillMaxWidth(0.74f)
                .height(120.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(FloatingSurface)
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Video title", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                Spacer(modifier = Modifier.weight(1f))
                Icon(Icons.Outlined.HelpOutline, null, tint = PlayerLavender, modifier = Modifier.size(16.dp))
            }
            Row(
                modifier = Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Replay10, null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.PlayArrow, null, tint = PlayerLavender, modifier = Modifier.size(18.dp))
                }
                Icon(Icons.Default.Forward10, null, tint = TextPrimary, modifier = Modifier.size(18.dp))
            }
            Icon(
                Icons.Default.ChevronLeft,
                null,
                tint = PlayerLavender,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(18.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, null, tint = TextSecondary, modifier = Modifier.size(13.dp))
                    Text("Lock", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextSecondary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AspectRatio, null, tint = TextSecondary, modifier = Modifier.size(13.dp))
                    Text("Fit", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextSecondary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Settings, null, tint = TextSecondary, modifier = Modifier.size(13.dp))
                    Text("Settings", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextSecondary)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Everything within reach.",
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp),
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Tap for controls · Double-tap to skip 10s · Need a refresher? Tap ? in the upper-right.",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            color = TextSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Optional repeat preference (OFF by default)
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable { onToggleRepeat(!repeatEnabled) }
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = repeatEnabled,
                onCheckedChange = onToggleRepeat,
                colors = CheckboxDefaults.colors(
                    checkedColor = PlayerLavender,
                    uncheckedColor = TextMuted,
                    checkmarkColor = AmoledBlack
                )
            )
            Column {
                Text(
                    text = "Show guide every time I enter fullscreen",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                    color = TextPrimary,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Leave off for uninterrupted viewing.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = TextMuted
                )
            }
        }
    }
}
