package com.jeizi.youprem.feature.trending

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jeizi.youprem.core.design.AccentTint
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.ElevatedSurface
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.model.VideoSummary
import com.jeizi.youprem.feature.watch.SquareVideoCard

/**
 * Dedicated horizontal-first Trending page powered by supported category-specific
 * YouTube trending kiosks (Music, Gaming, Movies, Podcasts) with livestreams excluded.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrendingScreen(
    viewModel: TrendingViewModel,
    onVideoClick: (VideoSummary) -> Unit,
    onBack: () -> Unit,
    bottomPadding: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pullRefreshState = rememberPullToRefreshState()
    val listState = rememberLazyListState()

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val cardSize: Dp = if (isLandscape) {
        192.dp
    } else {
        (configuration.screenWidthDp * 0.45f).coerceIn(164f, 184f).dp
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding()
    ) {
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = {
                if (!state.isRefreshing) viewModel.refresh()
            },
            state = pullRefreshState,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullRefreshState,
                    isRefreshing = state.isRefreshing,
                    containerColor = ElevatedSurface,
                    color = PlayerLavender,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            },
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding)
            ) {
                item(key = "trending_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(FloatingSurface)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Trending Now.",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 34.sp,
                                lineHeight = 38.sp,
                                letterSpacing = (-0.9).sp
                            ),
                            color = TextPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "See what's popular.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
                            color = TextSecondary
                        )
                    }
                }

                item(key = "trending_filters") {
                    Spacer(modifier = Modifier.height(18.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "filter_all") {
                            TrendingFilterPill(
                                label = "All",
                                selected = state.selectedFilter is TrendingFilter.All,
                                onClick = { viewModel.selectFilter(TrendingFilter.All) }
                            )
                        }
                        items(
                            items = state.supportedCategories,
                            key = { it.id }
                        ) { category ->
                            TrendingFilterPill(
                                label = category.chipLabel,
                                selected = state.selectedFilter == TrendingFilter.Category(category),
                                onClick = { viewModel.selectFilter(TrendingFilter.Category(category)) }
                            )
                        }
                    }
                }

                when {
                    state.isLoading && !state.hasAnyContent -> {
                        item(key = "trending_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 80.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = PlayerLavender,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }

                    state.errorMessage != null && !state.hasAnyContent -> {
                        item(key = "trending_error") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 28.dp, vertical = 64.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = state.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = viewModel::refresh,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PlayerLavender,
                                        contentColor = AmoledBlack
                                    )
                                ) {
                                    Text("Retry", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    else -> {
                        state.refreshErrorMessage?.let { err ->
                            item(key = "trending_refresh_error") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 12.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(FloatingSurface)
                                        .clickable(onClick = viewModel::refresh)
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Retry",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PlayerLavender,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        items(
                            items = state.shelves,
                            key = { "trending_shelf_${it.category.id}" }
                        ) { shelf ->
                            Spacer(modifier = Modifier.height(28.dp))
                            TrendingCategoryShelf(
                                shelf = shelf,
                                cardSize = cardSize,
                                onVideoClick = onVideoClick,
                                onLoadMore = { viewModel.loadMore(shelf.category) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendingCategoryShelf(
    shelf: TrendingShelfUiModel,
    cardSize: Dp,
    onVideoClick: (VideoSummary) -> Unit,
    onLoadMore: () -> Unit
) {
    val rowState = rememberLazyListState()

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = shelf.title,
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
            state = rowState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            items(
                items = shelf.videos,
                key = { "${shelf.category.id}_${it.id.ifBlank { it.url }}" }
            ) { video ->
                SquareVideoCard(
                    video = video,
                    cardSize = cardSize,
                    onClick = { onVideoClick(video) }
                )
            }

            if (shelf.hasMore || shelf.isLoadingMore || shelf.loadMoreError) {
                item(key = "${shelf.category.id}_more_button") {
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .height(cardSize * 9f / 16f),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(FloatingSurface)
                                .clickable(enabled = !shelf.isLoadingMore, onClick = onLoadMore),
                            contentAlignment = Alignment.Center
                        ) {
                            if (shelf.isLoadingMore) {
                                CircularProgressIndicator(
                                    color = PlayerLavender,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (shelf.loadMoreError) {
                                        Icons.Default.Refresh
                                    } else {
                                        Icons.Default.ChevronRight
                                    },
                                    contentDescription = if (shelf.loadMoreError) {
                                        "Retry loading more videos"
                                    } else {
                                        "Load more videos"
                                    },
                                    tint = PlayerLavender,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendingFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(120),
        label = "trendingPillScale"
    )
    val bg by animateColorAsState(
        targetValue = when {
            selected -> AccentTint
            pressed -> ElevatedSurface
            else -> FloatingSurface
        },
        animationSpec = tween(160),
        label = "trendingPillBg"
    )

    Box(
        modifier = Modifier
            .height(42.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) PlayerLavender else TextPrimary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}
