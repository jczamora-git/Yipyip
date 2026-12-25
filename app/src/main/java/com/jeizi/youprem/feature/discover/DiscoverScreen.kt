package com.jeizi.youprem.feature.discover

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
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.jeizi.youprem.core.design.AccentTint
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.ElevatedSurface
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.SecondaryBackground
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.core.design.YipyipLogo
import com.jeizi.youprem.data.local.FollowingStore
import com.jeizi.youprem.data.model.FollowedCreator
import com.jeizi.youprem.data.model.VideoSummary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    viewModel: DiscoverViewModel,
    onVideoClick: (VideoSummary) -> Unit,
    onSearchClick: () -> Unit,
    onCategoryClick: (DiscoverCategory) -> Unit,
    onOpenPersonalization: () -> Unit = {},
    onOpenTrending: () -> Unit = {},
    followingStore: FollowingStore? = null,
    onOpenCreator: (String) -> Unit = {},
    onManageCreators: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val followedCreators by (followingStore?.followed
        ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptyList<FollowedCreator>()) })
        .collectAsStateWithLifecycle()
    val pinnedUrls by (followingStore?.pinnedUrls
        ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptyList<String>()) })
        .collectAsStateWithLifecycle()
    val pinnedCreators = remember(followedCreators, pinnedUrls) {
        val byUrl = followedCreators.associateBy { it.url }
        pinnedUrls.mapNotNull { byUrl[it] }
    }
    val listState = rememberLazyListState()
    val pullRefreshState = rememberPullToRefreshState()
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 120
        }
    }
    val headerBg by animateColorAsState(
        targetValue = if (isScrolled) Color.Black.copy(alpha = 0.88f) else Color.Transparent,
        animationSpec = tween(220),
        label = "discoverHeaderBg"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack)
    ) {
        when {
            state.isLoading && !state.hasAnyContent -> {
                DiscoverLoadingSkeleton(
                    modifier = Modifier.fillMaxSize()
                )
            }

            state.errorMessage != null && !state.hasAnyContent -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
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

            else -> {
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
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 112.dp)
                    ) {
                    if (state.featuredVideos.isNotEmpty()) {
                        item(key = "featured_hero") {
                            FeaturedHeroCarousel(
                                videos = state.featuredVideos,
                                savedUrls = state.savedUrls,
                                eyebrowLabel = state.heroEyebrowLabel,
                                onWatchNow = onVideoClick,
                                onToggleSave = viewModel::toggleSave
                            )
                        }
                    } else {
                        item(key = "top_spacer") {
                            Spacer(modifier = Modifier.statusBarsPadding().height(72.dp))
                        }
                    }

                    item(key = "categories") {
                        Spacer(modifier = Modifier.height(16.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item(key = "filter_for_you") {
                                CategoryPill(
                                    label = "For You",
                                    selected = state.activeFilter is DiscoverFilter.ForYou,
                                    onClick = { viewModel.selectFilter(DiscoverFilter.ForYou) }
                                )
                            }
                            items(
                                items = state.categoryPills,
                                key = { it.id }
                            ) { category ->
                                CategoryPill(
                                    label = category.label,
                                    selected = state.activeFilter == DiscoverFilter.Interest(category.id),
                                    onClick = {
                                        viewModel.selectFilter(DiscoverFilter.Interest(category.id))
                                    }
                                )
                            }
                        }
                    }

                    if (state.isFilterLoading) {
                        item(key = "filter_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 44.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                androidx.compose.material3.CircularProgressIndicator(
                                    color = PlayerLavender,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }

                    state.refreshErrorMessage?.let { err ->
                        item(key = "refresh_error") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 10.dp)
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

                    state.emptyFilterMessage?.let { msg ->
                        item(key = "empty_filter") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 48.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = viewModel::refresh,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = FloatingSurface,
                                        contentColor = PlayerLavender
                                    )
                                ) {
                                    Text("Retry", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    if (followedCreators.isNotEmpty() && state.activeFilter is DiscoverFilter.ForYou) {
                        item(key = "your_favorites_section") {
                            Spacer(modifier = Modifier.height(26.dp))
                            YourFavoritesSection(
                                shelves = state.favoriteCreatorShelves,
                                onCreatorClick = onOpenCreator,
                                onVideoClick = onVideoClick,
                                onLoadMore = viewModel::loadMoreForFavoriteCreator,
                                onRetry = viewModel::retryFavoriteCreator,
                                onManageClick = onManageCreators
                            )
                        }
                    }

                    if (state.fromYourCreators.isNotEmpty()) {
                        item(key = "from_your_creators_shelf") {
                            Spacer(modifier = Modifier.height(28.dp))
                            DiscoverVideoShelf(
                                title = "From Your Creators",
                                subtitle = "Latest public uploads from creators you follow",
                                videos = state.fromYourCreators,
                                onVideoClick = onVideoClick
                            )
                        }
                    }

                    items(
                        items = state.interestShelves,
                        key = { it.id }
                    ) { shelf ->
                        Spacer(modifier = Modifier.height(30.dp))
                        DiscoverVideoShelf(
                            title = shelf.title,
                            subtitle = shelf.subtitle,
                            videos = shelf.videos,
                            hasMore = shelf.hasMore,
                            isLoadingMore = shelf.isLoadingMore,
                            loadMoreError = shelf.loadMoreError,
                            onLoadMore = { viewModel.loadMoreForShelf(shelf.id) },
                            onVideoClick = onVideoClick
                        )
                    }

                    if (state.continueWatching.isNotEmpty()) {
                        item(key = "continue_watching_shelf") {
                            Spacer(modifier = Modifier.height(30.dp))
                            DiscoverVideoShelf(
                                title = "Continue Watching",
                                subtitle = "Pick up where you left off",
                                videos = state.continueWatching.map { it.toVideoSummary() },
                                progressByUrl = state.continueWatching.associate {
                                    it.url to it.progressFraction
                                },
                                onVideoClick = onVideoClick
                            )
                        }
                    }

                    if (state.becauseYouWatched.isNotEmpty()) {
                        item(key = "because_you_watched_shelf") {
                            Spacer(modifier = Modifier.height(30.dp))
                            DiscoverVideoShelf(
                                title = "Because You Watched",
                                subtitle = "Inspired by your recent watch activity",
                                videos = state.becauseYouWatched,
                                onVideoClick = onVideoClick
                            )
                        }
                    }

                    if (state.inspiredBySearches.isNotEmpty()) {
                        item(key = "inspired_by_searches_shelf") {
                            Spacer(modifier = Modifier.height(30.dp))
                            DiscoverVideoShelf(
                                title = "Inspired by Your Searches",
                                subtitle = "Based on topics you recently searched",
                                videos = state.inspiredBySearches,
                                onVideoClick = onVideoClick
                            )
                        }
                    }

                    if (state.trendingVideos.isNotEmpty()) {
                        item(key = "trending_now_shelf") {
                            Spacer(modifier = Modifier.height(30.dp))
                            DiscoverVideoShelf(
                                title = "Trending Now",
                                subtitle = "Popular videos people are watching",
                                videos = state.trendingVideos,
                                onSeeAll = onOpenTrending,
                                onVideoClick = onVideoClick
                            )
                        }
                    }
                    }
                }
            }
        }

        // Simplified top branding header with official Yipyip logo + wordmark.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBg)
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            YipyipLogo(
                color = PlayerLavender,
                contentDescription = "Yipyip",
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Yipyip",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 28.sp,
                    letterSpacing = (-0.7).sp
                ),
                color = TextPrimary,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun YourFavoritesSection(
    shelves: List<FavoriteCreatorShelfUiModel>,
    onCreatorClick: (String) -> Unit,
    onVideoClick: (VideoSummary) -> Unit,
    onLoadMore: (String) -> Unit,
    onRetry: (String) -> Unit,
    onManageClick: () -> Unit
) {
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val cardSize = if (isLandscape) {
        192.dp
    } else {
        (configuration.screenWidthDp * 0.45f).coerceIn(164f, 184f).dp
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Single Your Favorites header above all pinned creator shelves.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Your Favorites",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 21.sp,
                        letterSpacing = (-0.3).sp
                    ),
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Fresh uploads from your pinned creators.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Text(
                text = "Manage",
                style = MaterialTheme.typography.labelMedium,
                color = PlayerLavender,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onManageClick)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (shelves.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(FloatingSurface)
                    .clickable(onClick = onManageClick)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Keep your favorites close.",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Pin up to 5 creators for quick access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Choose Creators",
                    style = MaterialTheme.typography.labelMedium,
                    color = PlayerLavender,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                shelves.forEach { shelf ->
                    FavoriteCreatorShelfRow(
                        shelf = shelf,
                        cardSize = cardSize,
                        onCreatorClick = { onCreatorClick(shelf.creator.url) },
                        onVideoClick = onVideoClick,
                        onLoadMore = { onLoadMore(shelf.creator.url) },
                        onRetry = { onRetry(shelf.creator.url) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoriteCreatorShelfRow(
    shelf: FavoriteCreatorShelfUiModel,
    cardSize: androidx.compose.ui.unit.Dp,
    onCreatorClick: () -> Unit,
    onVideoClick: (VideoSummary) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit
) {
    val creator = shelf.creator
    Column(modifier = Modifier.fillMaxWidth()) {
        // Clickable compact creator header with 2dp lavender pinned ring.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onCreatorClick)
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .border(2.dp, PlayerLavender, CircleShape)
                    .padding(2.5.dp)
                    .clip(CircleShape)
                    .background(FloatingSurface),
                contentAlignment = Alignment.Center
            ) {
                if (!creator.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = creator.avatarUrl,
                        contentDescription = creator.name,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = creator.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                        style = MaterialTheme.typography.titleSmall,
                        color = PlayerLavender,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = creator.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.5.sp),
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Latest uploads",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = TextSecondary
                )
            }
            Icon(
                imageVector = androidx.compose.material.icons.Icons.Default.ChevronRight,
                contentDescription = "Open ${creator.name}",
                tint = TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        when {
            shelf.isLoading -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(3) {
                        Box(
                            modifier = Modifier
                                .size(cardSize)
                                .clip(RoundedCornerShape(18.dp))
                                .background(FloatingSurface)
                        )
                    }
                }
            }

            shelf.errorMessage != null && shelf.videos.isEmpty() -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(FloatingSurface)
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = shelf.errorMessage,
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

            shelf.videos.isEmpty() -> {
                Text(
                    text = "No recent uploads available.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }

            else -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    items(
                        items = shelf.videos,
                        key = { "fav_${creator.url}_${it.id.ifBlank { it.url }}" }
                    ) { video ->
                        com.jeizi.youprem.feature.watch.SquareVideoCard(
                            video = video,
                            cardSize = cardSize,
                            onClick = { onVideoClick(video) }
                        )
                    }

                    if (shelf.hasMore) {
                        item(key = "fav_more_${creator.url}") {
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
                                        .clickable(onClick = onLoadMore),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = androidx.compose.material.icons.Icons.Default.ChevronRight,
                                        contentDescription = "Show more uploads from ${creator.name}",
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
}

@Composable
private fun CategoryPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(120),
        label = "categoryScale"
    )
    val bg by animateColorAsState(
        targetValue = when {
            selected -> AccentTint
            pressed -> ElevatedSurface
            else -> FloatingSurface
        },
        animationSpec = tween(160),
        label = "categoryBg"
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

@Composable
private fun DiscoverLoadingSkeleton(modifier: Modifier = Modifier) {
    Column(modifier = modifier.background(AmoledBlack)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
                .background(SecondaryBackground)
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            repeat(4) {
                Box(
                    modifier = Modifier
                        .width(78.dp)
                        .height(40.dp)
                        .clip(RoundedCornerShape(50))
                        .background(FloatingSurface)
                )
            }
        }
        Spacer(modifier = Modifier.height(28.dp))
        Box(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .width(140.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(FloatingSurface)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            repeat(2) {
                Box(
                    modifier = Modifier
                        .size(172.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(FloatingSurface)
                )
            }
        }
    }
}
