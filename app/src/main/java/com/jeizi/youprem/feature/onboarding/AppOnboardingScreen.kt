package com.jeizi.youprem.feature.onboarding

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeizi.youprem.core.design.AccentTint
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.ElevatedSurface
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.TextMuted
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.core.design.YipyipLogo
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sin

enum class AppOnboardingMode {
    FIRST_LAUNCH,
    REPLAY
}

private const val INTRO_SLIDE_COUNT = 3

/**
 * Three-screen cinematic brand introduction for Yipyip.
 * Pure Compose illustrations (no network calls, no ExoPlayer, no TextureView).
 * Shared between FIRST_LAUNCH (leads to Personalization) and REPLAY (returns to Explore Yipyip).
 */
@Composable
fun AppOnboardingScreen(
    mode: AppOnboardingMode,
    onFinish: () -> Unit,
    onSkip: () -> Unit,
    onBackExitReplay: (() -> Unit)? = null,
    bottomInsetPadding: Dp = 0.dp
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

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { INTRO_SLIDE_COUNT })
    val scope = rememberCoroutineScope()
    var hasExited by remember { mutableStateOf(false) }

    fun triggerFinish() {
        if (hasExited) return
        hasExited = true
        onFinish()
    }

    fun triggerSkip() {
        if (hasExited) return
        hasExited = true
        onSkip()
    }

    BackHandler(enabled = pagerState.currentPage > 0 || mode == AppOnboardingMode.REPLAY) {
        if (pagerState.currentPage > 0) {
            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
        } else if (mode == AppOnboardingMode.REPLAY) {
            onBackExitReplay?.invoke() ?: triggerSkip()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = bottomInsetPadding)
    ) {
        // Top bar: Yipyip identity | Skip Intro
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                YipyipLogo(
                    color = PlayerLavender,
                    contentDescription = "Yipyip",
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Yipyip",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        letterSpacing = (-0.4).sp
                    ),
                    color = TextPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = ::triggerSkip) {
                Text(
                    text = if (mode == AppOnboardingMode.REPLAY) "Close" else "Skip Intro",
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
                0 -> IntroSlideWelcome(reducedMotion = reducedMotion)
                1 -> IntroSlideFavorites(reducedMotion = reducedMotion)
                else -> IntroSlidePlayback(reducedMotion = reducedMotion)
            }
        }

        // Indicators + Navigation Buttons
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(INTRO_SLIDE_COUNT) { idx ->
                    val active = idx == pagerState.currentPage
                    val width by animateDpAsState(
                        targetValue = if (active) 24.dp else 7.dp,
                        animationSpec = tween(220),
                        label = "introIndicatorWidth"
                    )
                    Box(
                        modifier = Modifier
                            .width(width)
                            .height(7.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (active) PlayerLavender else Color.White.copy(alpha = 0.24f))
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            val isLast = pagerState.currentPage == INTRO_SLIDE_COUNT - 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (pagerState.currentPage > 0) {
                    TextButton(
                        onClick = {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        },
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Previous", color = TextSecondary, fontWeight = FontWeight.Medium)
                    }
                }

                Button(
                    onClick = {
                        if (isLast) {
                            triggerFinish()
                        } else {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PlayerLavender,
                        contentColor = AmoledBlack
                    ),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                ) {
                    Text(
                        text = when {
                            isLast && mode == AppOnboardingMode.REPLAY -> "Done"
                            isLast -> "Get Started"
                            else -> "Continue"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun IntroSlideWelcome(reducedMotion: Boolean) {
    val floatY = if (reducedMotion) 0 else {
        val transition = rememberInfiniteTransition(label = "welcomeFloat")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "welcomePhase"
        )
        (sin(phase * Math.PI * 2.0) * 8.0).roundToInt()
    }

    IntroSlideScaffold(
        eyebrow = "WELCOME TO YIPYIP",
        title = "Watch your way.",
        description = "A viewing experience built around the things you love.",
        caption = "Your next favorite video starts here."
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp),
            contentAlignment = Alignment.Center
        ) {
            // Abstract silhouette cards behind logo
            Box(
                modifier = Modifier
                    .width(142.dp)
                    .aspectRatio(16f / 10f)
                    .offset(x = (-74).dp, y = (-34).dp)
                    .offset { IntOffset(0, floatY) }
                    .rotate(-9f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(FloatingSurface)
            )
            Box(
                modifier = Modifier
                    .width(148.dp)
                    .aspectRatio(16f / 10f)
                    .offset(x = 76.dp, y = 38.dp)
                    .offset { IntOffset(0, -floatY) }
                    .rotate(8f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(ElevatedSurface)
            )
            // Focal official Yipyip logo card
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(Color(0xFF1C1C1C))
                    .border(1.dp, PlayerLavender.copy(alpha = 0.35f), RoundedCornerShape(30.dp)),
                contentAlignment = Alignment.Center
            ) {
                YipyipLogo(
                    color = PlayerLavender,
                    contentDescription = "Yipyip",
                    modifier = Modifier.size(56.dp)
                )
            }
        }
    }
}

@Composable
private fun IntroSlideFavorites(reducedMotion: Boolean) {
    val shiftPx = if (reducedMotion) 0 else {
        val transition = rememberInfiniteTransition(label = "favMotion")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "favPhase"
        )
        (sin(phase * Math.PI * 2.0) * 6.0).roundToInt()
    }

    IntroSlideScaffold(
        eyebrow = "MAKE IT YOURS",
        title = "Keep your favorites close.",
        description = "Follow creators, pin your top five, and save videos into playlists made by you.",
        caption = "Everything you love, all in one place."
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Abstract creator avatar strip with lavender pinned ring
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(FloatingSurface)
                )
                Box(contentAlignment = Alignment.BottomEnd) {
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .border(2.5.dp, PlayerLavender, CircleShape)
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(AccentTint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = PlayerLavender,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(PlayerLavender),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = null,
                            tint = AmoledBlack,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(ElevatedSurface)
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Abstract saved video -> playlist destination pill
            Row(
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .offset { IntOffset(0, shiftPx) }
                    .clip(RoundedCornerShape(20.dp))
                    .background(FloatingSurface)
                    .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(20.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ElevatedSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = PlayerLavender,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(9.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.72f))
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.45f)
                            .height(7.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.28f))
                    )
                }
                Icon(
                    imageVector = Icons.Default.Bookmark,
                    contentDescription = null,
                    tint = PlayerLavender,
                    modifier = Modifier.size(20.dp)
                )
                Icon(
                    imageVector = Icons.Default.PlaylistPlay,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun IntroSlidePlayback(reducedMotion: Boolean) {
    val phase = if (reducedMotion) 0.5f else {
        val transition = rememberInfiniteTransition(label = "playbackDemo")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "playbackPhase"
        ).value
    }
    val pulseY = (sin(phase * Math.PI * 2.0) * 5.0).roundToInt()

    IntroSlideScaffold(
        eyebrow = "WATCH FREELY",
        title = "Your videos. Your rhythm.",
        description = "Keep watching as you browse, enjoy intuitive player controls, and listen in the background.",
        caption = "A smoother way to watch and listen."
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Abstract phone viewport showing minimized Mini Cinema Strip + background headphones
            Box(
                modifier = Modifier
                    .width(216.dp)
                    .height(186.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF101014))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(28.dp))
                    .padding(14.dp)
            ) {
                // Subtle background listening badge
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .align(Alignment.TopEnd)
                        .offset { IntOffset(0, pulseY) }
                        .clip(CircleShape)
                        .background(AccentTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Headphones,
                        contentDescription = null,
                        tint = PlayerLavender,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Simplified abstract video frame
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp, end = 42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ElevatedSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Mini Cinema Strip above simplified dock
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(FloatingSurface)
                            .border(1.dp, PlayerLavender.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(34.dp)
                                .height(20.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(ElevatedSurface)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.55f))
                        )
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = PlayerLavender,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    // Simplified dock bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(20.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(4) { idx ->
                            Box(
                                modifier = Modifier
                                    .size(if (idx == 0) 8.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(if (idx == 0) PlayerLavender else Color.White.copy(alpha = 0.3f))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IntroSlideScaffold(
    eyebrow: String,
    title: String,
    description: String,
    caption: String,
    visual: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        visual()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    letterSpacing = 1.6.sp
                ),
                color = PlayerLavender,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 34.sp,
                    lineHeight = 38.sp,
                    letterSpacing = (-1.0).sp
                ),
                color = TextPrimary,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                ),
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
    }
}
