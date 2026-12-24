package com.jeizi.youprem.feature.discover

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.jeizi.youprem.core.design.AccentTint
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.Formatters
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.SecondaryBackground
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.core.design.YouPremTheme
import com.jeizi.youprem.data.model.VideoSummary

/**
 * Full-bleed cinematic hero carousel backed by real extracted videos.
 * No background autoplay and no ExoPlayer instances are created here.
 */
@Composable
fun FeaturedHeroCarousel(
    videos: List<VideoSummary>,
    savedUrls: Set<String>,
    onWatchNow: (VideoSummary) -> Unit,
    onToggleSave: (VideoSummary) -> Unit,
    eyebrowLabel: String = "FEATURED",
    modifier: Modifier = Modifier
) {
    if (videos.isEmpty()) return

    val pagerState = rememberPagerState(pageCount = { videos.size })

    // Keep pager index valid when list changes; reset to 0 only when the hero set rotates.
    LaunchedEffect(videos.map { it.id.ifBlank { it.url } }) {
        if (videos.isNotEmpty()) {
            pagerState.scrollToPage(0)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(440.dp)
            .background(SecondaryBackground)
    ) {
        HorizontalPager(
            state = pagerState,
            key = { index -> "hero_${videos[index].url}" },
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val video = videos[page]
            val isSaved = video.url in savedUrls
            FeaturedHeroSlide(
                video = video,
                isSaved = isSaved,
                eyebrowLabel = eyebrowLabel,
                onWatchNow = { onWatchNow(video) },
                onToggleSave = { onToggleSave(video) }
            )
        }

        if (videos.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 30.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(videos.size) { index ->
                    val selected = pagerState.currentPage == index
                    val dotWidth by animateDpAsState(
                        targetValue = if (selected) 18.dp else 6.dp,
                        animationSpec = tween(220),
                        label = "heroDotWidth"
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (selected) PlayerLavender else Color.White.copy(alpha = 0.35f),
                        animationSpec = tween(220),
                        label = "heroDotColor"
                    )
                    Box(
                        modifier = Modifier
                            .width(dotWidth)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedHeroSlide(
    video: VideoSummary,
    isSaved: Boolean,
    eyebrowLabel: String,
    onWatchNow: () -> Unit,
    onToggleSave: () -> Unit
) {
    val watchInteraction = remember { MutableInteractionSource() }
    val watchPressed by watchInteraction.collectIsPressedAsState()
    val watchScale by animateFloatAsState(
        targetValue = if (watchPressed) 0.96f else 1f,
        animationSpec = tween(120),
        label = "watchNowScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onWatchNow)
    ) {
        if (!video.thumbnailUrl.isNullOrBlank()) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Top subtle scrim for YouPrem wordmark readability
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.72f),
                        1.0f to Color.Transparent
                    )
                )
        )

        // Bottom-heavy AMOLED fade for title, metadata, and CTA clarity
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.45f to Color.Black.copy(alpha = 0.62f),
                        0.82f to Color.Black.copy(alpha = 0.90f),
                        1.0f to AmoledBlack
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(horizontal = 20.dp, vertical = 22.dp)
        ) {
            Text(
                text = eyebrowLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    letterSpacing = 1.6.sp
                ),
                color = PlayerLavender,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = video.title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 27.sp,
                    lineHeight = 32.sp,
                    letterSpacing = (-0.4).sp
                ),
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(0.95f)
            )

            val metaParts = buildList {
                if (video.channelName.isNotBlank()) add(video.channelName)
                Formatters.formatViewCount(video.viewCount)?.let(::add)
                if (video.isLive) {
                    add("LIVE")
                } else if (video.durationSeconds > 0L) {
                    add(Formatters.formatDurationSeconds(video.durationSeconds))
                }
            }
            if (metaParts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = metaParts.joinToString("  ·  "),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = watchScale
                            scaleY = watchScale
                        }
                        .clip(RoundedCornerShape(50))
                        .background(PlayerLavender)
                        .clickable(
                            interactionSource = watchInteraction,
                            indication = null,
                            onClick = onWatchNow
                        )
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = AmoledBlack,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Watch Now",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp),
                        color = AmoledBlack,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (isSaved) AccentTint else FloatingSurface.copy(alpha = 0.88f))
                        .clickable(onClick = onToggleSave),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = if (isSaved) "Remove saved video" else "Save video",
                        tint = if (isSaved) PlayerLavender else TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun FeaturedHeroCarouselPreview() {
    YouPremTheme {
        FeaturedHeroCarousel(
            videos = listOf(
                VideoSummary(
                    id = "1",
                    url = "https://example.com/1",
                    title = "Multo (Live at The Cozy Cove)",
                    channelName = "Nine Degrees North",
                    channelUrl = null,
                    thumbnailUrl = null,
                    durationSeconds = 245,
                    viewCount = 18_500_000,
                    uploadedText = "2025-03-12",
                    isLive = false
                )
            ),
            savedUrls = emptySet(),
            onWatchNow = {},
            onToggleSave = {}
        )
    }
}
