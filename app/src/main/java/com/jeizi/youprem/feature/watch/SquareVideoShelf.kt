package com.jeizi.youprem.feature.watch

import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.ElevatedSurface
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.Formatters
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.core.design.YouPremTheme
import com.jeizi.youprem.data.model.VideoSummary

/**
 * Reusable Mochy-inspired horizontal square video shelf.
 * Backed only by real extracted videos; no fake entries or auto-scrolling.
 */
@Composable
fun HorizontalVideoShelf(
    title: String,
    videos: List<VideoSummary>,
    onVideoClick: (VideoSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    if (videos.isEmpty()) return

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val cardSize: Dp = if (isLandscape) {
        190.dp
    } else {
        (configuration.screenWidthDp * 0.46f).coerceIn(164f, 184f).dp
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 21.sp,
                letterSpacing = (-0.2).sp
            ),
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(
                items = videos,
                key = { "shelf_${it.url}" }
            ) { video ->
                SquareVideoCard(
                    video = video,
                    cardSize = cardSize,
                    onClick = { onVideoClick(video) }
                )
            }
        }
    }
}

/**
 * Square-silhouette video card preserving natural 16:9 thumbnails in the upper region
 * and crisp editorial title/channel metadata below.
 *
 * Signature intentionally kept stable for binary/hot-reload compatibility with existing callers.
 */
@Composable
fun SquareVideoCard(
    video: VideoSummary,
    cardSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SquareVideoCardContent(
        video = video,
        cardSize = cardSize,
        onClick = onClick,
        modifier = modifier,
        progressFraction = null
    )
}

@Composable
internal fun SquareVideoCardContent(
    video: VideoSummary,
    cardSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    progressFraction: Float? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = tween(durationMillis = 140),
        label = "squareCardScale"
    )

    Column(
        modifier = modifier
            .width(cardSize)
            .height(cardSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(20.dp))
            .background(if (pressed) ElevatedSurface else FloatingSurface)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF23232A))
        ) {
            if (!video.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (video.isLive) {
                Text(
                    text = "LIVE",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                    color = AmoledBlack,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(PlayerLavender)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
            } else if (video.durationSeconds > 0L) {
                Text(
                    text = Formatters.formatDurationSeconds(video.durationSeconds),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                    color = Color.White,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 5.dp, bottom = if (progressFraction != null && progressFraction > 0.02f) 7.dp else 5.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }

            if (progressFraction != null && progressFraction > 0.02f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.BottomCenter)
                        .background(Color.White.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                            .height(3.dp)
                            .background(PlayerLavender)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = video.title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 13.5.sp,
                lineHeight = 17.5.sp
            ),
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )

        if (video.channelName.isNotBlank()) {
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = video.channelName,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun HorizontalVideoShelfPreview() {
    YouPremTheme {
        Box(
            modifier = Modifier
                .background(AmoledBlack)
                .padding(vertical = 16.dp)
        ) {
            HorizontalVideoShelf(
                title = "Up Next",
                videos = listOf(
                    VideoSummary(
                        id = "1",
                        url = "https://example.com/1",
                        title = "Multo (Live at The Cozy Cove)",
                        channelName = "Nine Degrees North",
                        channelUrl = null,
                        thumbnailUrl = null,
                        durationSeconds = 245,
                        viewCount = 12_000_000,
                        uploadedText = "2025-03-12",
                        isLive = false
                    ),
                    VideoSummary(
                        id = "2",
                        url = "https://example.com/2",
                        title = "Tingin (Official Acoustic Session)",
                        channelName = "Cup of Joe",
                        channelUrl = null,
                        thumbnailUrl = null,
                        durationSeconds = 218,
                        viewCount = 8_500_000,
                        uploadedText = "2025-01-20",
                        isLive = false
                    )
                ),
                onVideoClick = {}
            )
        }
    }
}
