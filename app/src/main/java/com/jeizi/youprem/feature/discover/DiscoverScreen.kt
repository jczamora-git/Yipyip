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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jeizi.youprem.core.design.AccentTint
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.ElevatedSurface
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.SecondaryBackground
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.model.VideoSummary

@Composable
fun DiscoverScreen(
    viewModel: DiscoverViewModel,
    onVideoClick: (VideoSummary) -> Unit,
    onSearchClick: () -> Unit,
    onCategoryClick: (DiscoverCategory) -> Unit,
    onOpenPersonalization: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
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
                                eyebrowLabel = if (state.isPersonalized) "FEATURED FOR YOU" else "FEATURED",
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
                            items(
                                items = state.categoryPills,
                                key = { it.id }
                            ) { category ->
                                CategoryPill(
                                    label = category.label,
                                    selected = state.selectedCategoryId == category.id,
                                    onClick = {
                                        viewModel.selectCategory(category.id)
                                        onCategoryClick(category)
                                    }
                                )
                            }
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
                            onVideoClick = onVideoClick,
                            onSeeAll = shelf.seeAllQuery?.let { query ->
                                {
                                    onCategoryClick(
                                        DiscoverCategory(
                                            id = shelf.id,
                                            label = shelf.title,
                                            searchQuery = query
                                        )
                                    )
                                }
                            }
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

                    if (state.exploreVideos.isNotEmpty()) {
                        item(key = "explore_shelf") {
                            Spacer(modifier = Modifier.height(30.dp))
                            DiscoverVideoShelf(
                                title = if (state.isPersonalized) {
                                    "Explore Beyond Your Interests"
                                } else {
                                    "Trending Now"
                                },
                                subtitle = if (state.isPersonalized) {
                                    "Popular videos outside your selected topics"
                                } else {
                                    null
                                },
                                videos = state.exploreVideos,
                                onVideoClick = onVideoClick
                            )
                        }
                    }
                }
            }
        }

        // Immersive translucent top header with YouPrem wordmark + search trigger.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBg)
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "YouPrem",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 30.sp,
                        letterSpacing = (-0.8).sp
                    ),
                    color = TextPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.width(5.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(PlayerLavender)
                )
            }

            IconButton(
                onClick = viewModel::refresh,
                enabled = !state.isRefreshing,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.38f))
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh Discover",
                    tint = if (state.isRefreshing) TextSecondary else TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = onOpenPersonalization,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.38f))
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = "Personalize YouPrem",
                    tint = TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = onSearchClick,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.38f))
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = TextPrimary,
                    modifier = Modifier.size(22.dp)
                )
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
