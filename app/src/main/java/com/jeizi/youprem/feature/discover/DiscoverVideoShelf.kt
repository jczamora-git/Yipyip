package com.jeizi.youprem.feature.discover

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.model.VideoSummary
import com.jeizi.youprem.feature.watch.SquareVideoCard
import com.jeizi.youprem.feature.watch.SquareVideoCardContent

/**
 * Reusable Discover video shelf reusing the approved [SquareVideoCard] design
 * with 16:9 thumbnail framing and smooth native horizontal scrolling.
 */
@Composable
fun DiscoverVideoShelf(
    title: String,
    videos: List<VideoSummary>,
    onVideoClick: (VideoSummary) -> Unit,
    subtitle: String? = null,
    onSeeAll: (() -> Unit)? = null,
    hasMore: Boolean = false,
    isLoadingMore: Boolean = false,
    loadMoreError: Boolean = false,
    onLoadMore: (() -> Unit)? = null,
    progressByUrl: Map<String, Float> = emptyMap(),
    modifier: Modifier = Modifier
) {
    if (videos.isEmpty()) return

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val cardSize: Dp = if (isLandscape) {
        192.dp
    } else {
        (configuration.screenWidthDp * 0.45f).coerceIn(164f, 184f).dp
    }

    Column(modifier = modifier.fillMaxWidth()) {
        val headerSeeAll = if (onLoadMore == null) onSeeAll else null
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (headerSeeAll != null) {
                        Modifier.clickable(onClick = headerSeeAll)
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 21.sp,
                        letterSpacing = (-0.2).sp
                    ),
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            val moreAction = onLoadMore ?: onSeeAll
            val showMoreIcon = (onLoadMore != null && (hasMore || isLoadingMore || loadMoreError)) ||
                (onLoadMore == null && onSeeAll != null)
            if (showMoreIcon && moreAction != null) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !isLoadingMore, onClick = moreAction),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoadingMore) {
                        CircularProgressIndicator(
                            color = PlayerLavender,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (loadMoreError) Icons.Default.Refresh else Icons.Default.ChevronRight,
                            contentDescription = if (loadMoreError) "Retry loading more videos" else "Load more videos",
                            tint = PlayerLavender,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(
                items = videos,
                key = { "${title}_${it.id.ifBlank { it.url }}" }
            ) { video ->
                val progress = progressByUrl[video.url]
                if (progress != null) {
                    SquareVideoCardContent(
                        video = video,
                        cardSize = cardSize,
                        onClick = { onVideoClick(video) },
                        progressFraction = progress
                    )
                } else {
                    SquareVideoCard(
                        video = video,
                        cardSize = cardSize,
                        onClick = { onVideoClick(video) }
                    )
                }
            }
        }
    }
}
