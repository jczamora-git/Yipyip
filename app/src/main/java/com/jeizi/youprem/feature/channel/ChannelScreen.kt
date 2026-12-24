package com.jeizi.youprem.feature.channel

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.jeizi.youprem.core.design.AccentTint
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.ElevatedSurface
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.Formatters
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.SecondaryBackground
import com.jeizi.youprem.core.design.TextMuted
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.local.FollowingStore
import com.jeizi.youprem.data.local.PinToggleResult
import com.jeizi.youprem.data.model.ChannelDetails
import com.jeizi.youprem.data.model.ChannelSection
import com.jeizi.youprem.data.model.ChannelSectionType
import com.jeizi.youprem.data.model.PlaylistSummary
import com.jeizi.youprem.data.model.VideoSummary

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChannelScreen(
    viewModel: ChannelViewModel,
    followingStore: FollowingStore? = null,
    onVideoClick: (VideoSummary) -> Unit,
    onPlaylistClick: (PlaylistSummary) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pinnedUrls by (followingStore?.pinnedUrls
        ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptyList<String>()) })
        .collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var menuExpanded by remember { mutableStateOf(false) }

    val isHeaderCollapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 280
        }
    }
    val topBarBg by animateColorAsState(
        targetValue = if (isHeaderCollapsed) Color.Black.copy(alpha = 0.92f) else Color.Transparent,
        animationSpec = tween(200),
        label = "channelTopBarBg"
    )

    val activeTabState = state.activeTabState
    val shouldLoadMore by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 3
        }
    }

    LaunchedEffect(shouldLoadMore, state.selectedSectionType, activeTabState.nextPage) {
        if (
            shouldLoadMore &&
            state.selectedSectionType != ChannelSectionType.ABOUT &&
            state.selectedSectionType != ChannelSectionType.VIDEOS &&
            activeTabState.hasMore &&
            !activeTabState.isLoading &&
            !activeTabState.isLoadingMore
        ) {
            viewModel.loadMoreActiveTab()
        }
    }

    fun shareChannel(channel: ChannelDetails) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, channel.name)
            putExtra(Intent.EXTRA_TEXT, channel.url)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share channel")) }
    }

    fun copyChannelLink(channel: ChannelDetails) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(channel.name, channel.url))
    }

    fun openInBrowser(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .navigationBarsPadding()
    ) {
        when {
            state.isLoadingDetails && state.details == null -> {
                ChannelLoadingSkeleton()
            }

            state.detailsError != null && state.details == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = state.detailsError.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = viewModel::retryDetails,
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

            state.details != null -> {
                val channel = state.details!!
                val sections = state.availableSections
                val latestVideo = channel.videos.firstOrNull()

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 36.dp)
                ) {
                    // Immersive edge-to-edge hero with banner-to-black seamless blend
                    item(key = "channel_hero") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (!channel.bannerUrl.isNullOrBlank()) 300.dp else 245.dp)
                                .background(SecondaryBackground)
                        ) {
                            if (!channel.bannerUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = channel.bannerUrl,
                                    contentDescription = "${channel.name} banner",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0.0f to Color.Black.copy(alpha = 0.34f),
                                                0.45f to Color.Black.copy(alpha = 0.48f),
                                                0.82f to Color.Black.copy(alpha = 0.90f),
                                                1.0f to AmoledBlack
                                            )
                                        )
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0.0f to ElevatedSurface,
                                                0.65f to SecondaryBackground,
                                                1.0f to AmoledBlack
                                            )
                                        )
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = 20.dp, vertical = 14.dp)
                            ) {
                                // Overlapping 80dp circular avatar
                                if (!channel.avatarUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = channel.avatarUrl,
                                        contentDescription = channel.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(80.dp)
                                            .clip(CircleShape)
                                            .border(2.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                                            .background(FloatingSurface)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(80.dp)
                                            .clip(CircleShape)
                                            .border(2.dp, PlayerLavender.copy(alpha = 0.35f), CircleShape)
                                            .background(AccentTint),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = channel.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = PlayerLavender,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Text(
                                    text = channel.name,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontSize = 32.sp,
                                        lineHeight = 36.sp,
                                        letterSpacing = (-0.8).sp
                                    ),
                                    color = TextPrimary,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Formatters.formatSubscriberCount(channel.subscriberCount)?.let { subs ->
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = subs,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Actions + short description preview
                    item(key = "channel_actions") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .padding(top = 6.dp, bottom = 14.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val followBg by animateColorAsState(
                                    targetValue = if (state.isFollowing) AccentTint else PlayerLavender,
                                    animationSpec = tween(200),
                                    label = "channelFollowBg"
                                )
                                val followFg by animateColorAsState(
                                    targetValue = if (state.isFollowing) PlayerLavender else AmoledBlack,
                                    animationSpec = tween(200),
                                    label = "channelFollowFg"
                                )
                                Row(
                                    modifier = Modifier
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(followBg)
                                        .clickable(onClick = viewModel::toggleFollow)
                                        .padding(horizontal = 20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (state.isFollowing) Icons.Default.Check else Icons.Default.Add,
                                        contentDescription = null,
                                        tint = followFg,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (state.isFollowing) "Following" else "Follow",
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp),
                                        color = followFg,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (latestVideo != null) {
                                    Row(
                                        modifier = Modifier
                                            .height(42.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(FloatingSurface)
                                            .clickable { onVideoClick(latestVideo) }
                                            .padding(horizontal = 20.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Play latest video",
                                            tint = TextPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Latest",
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp),
                                            color = TextPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                if (followingStore != null) {
                                    val isPinned = channel.url in pinnedUrls
                                    IconButton(
                                        onClick = {
                                            when (followingStore.togglePin(channel.url)) {
                                                PinToggleResult.NOT_FOLLOWED -> {
                                                    Toast.makeText(
                                                        context,
                                                        "Follow this creator to pin them.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                                PinToggleResult.LIMIT_REACHED -> {
                                                    Toast.makeText(
                                                        context,
                                                        "You can pin up to 5 creators. Unpin one to make room.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                                else -> Unit
                                            }
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                            contentDescription = if (isPinned) "Unpin ${channel.name}" else "Pin ${channel.name}",
                                            tint = if (isPinned) PlayerLavender else TextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            channel.description?.takeIf { it.isNotBlank() }?.let { desc ->
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Read more",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PlayerLavender,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { viewModel.selectSection(ChannelSectionType.ABOUT) }
                                        .padding(vertical = 2.dp)
                                )
                            }
                        }
                    }

                    // Sticky floating pill section selector
                    stickyHeader(key = "channel_section_pills") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(AmoledBlack.copy(alpha = 0.96f))
                                .padding(vertical = 10.dp)
                        ) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(sections, key = { it.key }) { section ->
                                    val selected = section.type == state.selectedSectionType
                                    val pillBg by animateColorAsState(
                                        targetValue = if (selected) PlayerLavender else FloatingSurface,
                                        animationSpec = tween(200),
                                        label = "sectionPillBg"
                                    )
                                    val pillFg by animateColorAsState(
                                        targetValue = if (selected) AmoledBlack else TextSecondary,
                                        animationSpec = tween(200),
                                        label = "sectionPillFg"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .height(38.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(pillBg)
                                            .clickable { viewModel.selectSection(section.type) }
                                            .padding(horizontal = 18.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = section.displayName,
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.5.sp),
                                            color = pillFg,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Active section content
                    when (state.selectedSectionType) {
                        ChannelSectionType.ABOUT -> {
                            item(key = "about_section") {
                                ChannelAboutSection(
                                    channel = channel,
                                    onCopyLink = { copyChannelLink(channel) },
                                    onShare = { shareChannel(channel) },
                                    onOpenLink = ::openInBrowser
                                )
                            }
                        }

                        ChannelSectionType.SHORTS -> {
                            when {
                                activeTabState.isLoading && activeTabState.videos.isEmpty() -> {
                                    item(key = "shorts_loading") { TabLoadingSpinner() }
                                }
                                activeTabState.errorMessage != null && activeTabState.videos.isEmpty() -> {
                                    item(key = "shorts_error") {
                                        TabErrorState(
                                            message = activeTabState.errorMessage.orEmpty(),
                                            onRetry = viewModel::retryActiveTab
                                        )
                                    }
                                }
                                activeTabState.videos.isEmpty() -> {
                                    item(key = "shorts_empty") { TabEmptyMessage("No Shorts available.") }
                                }
                                else -> {
                                    val rows = activeTabState.videos.chunked(2)
                                    items(rows.size, key = { "shorts_row_$it" }) { idx ->
                                        val pair = rows[idx]
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 20.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            pair.forEach { short ->
                                                ShortGridCard(
                                                    video = short,
                                                    onClick = { onVideoClick(short) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        ChannelSectionType.PLAYLISTS -> {
                            when {
                                activeTabState.isLoading && activeTabState.playlists.isEmpty() -> {
                                    item(key = "pl_loading") { TabLoadingSpinner() }
                                }
                                activeTabState.errorMessage != null && activeTabState.playlists.isEmpty() -> {
                                    item(key = "pl_error") {
                                        TabErrorState(
                                            message = activeTabState.errorMessage.orEmpty(),
                                            onRetry = viewModel::retryActiveTab
                                        )
                                    }
                                }
                                activeTabState.playlists.isEmpty() -> {
                                    item(key = "pl_empty") { TabEmptyMessage("No public playlists available.") }
                                }
                                else -> {
                                    val rows = activeTabState.playlists.chunked(2)
                                    items(rows.size, key = { "pl_row_$it" }) { idx ->
                                        val pair = rows[idx]
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 20.dp, vertical = 7.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            pair.forEach { playlist ->
                                                PlaylistGridCard(
                                                    playlist = playlist,
                                                    onClick = { onPlaylistClick(playlist) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        ChannelSectionType.VIDEOS -> {
                            val shelfState = state.videosShelfState
                            val visibleSections = shelfState.groupedSections.take(shelfState.visibleSectionCount)
                            val hasMoreOlderSections =
                                shelfState.groupedSections.size > shelfState.visibleSectionCount ||
                                    activeTabState.hasMore

                            when {
                                activeTabState.isLoading && activeTabState.videos.isEmpty() -> {
                                    item(key = "vids_loading") { TabLoadingSpinner() }
                                }
                                activeTabState.errorMessage != null && activeTabState.videos.isEmpty() -> {
                                    item(key = "vids_error") {
                                        TabErrorState(
                                            message = activeTabState.errorMessage.orEmpty(),
                                            onRetry = viewModel::retryActiveTab
                                        )
                                    }
                                }
                                visibleSections.isEmpty() -> {
                                    item(key = "vids_empty") {
                                        TabEmptyMessage("No public videos available.")
                                    }
                                }
                                else -> {
                                    items(
                                        items = visibleSections,
                                        key = { "month_shelf_${it.key}" }
                                    ) { section ->
                                        val visibleLimit = shelfState.visibleCountFor(section.key)
                                        val visibleVideos = section.videos.take(visibleLimit)
                                        val showMoreButton = section.videos.size > visibleLimit ||
                                            activeTabState.hasMore
                                        val isExpanding = shelfState.expandingSectionKey == section.key

                                        MonthlyVideoShelf(
                                            sectionKey = section.key,
                                            title = section.title,
                                            videos = visibleVideos,
                                            showMoreButton = showMoreButton,
                                            isExpanding = isExpanding,
                                            onVideoClick = onVideoClick,
                                            onMoreClick = { viewModel.onMoreClicked(section.key) }
                                        )
                                    }

                                    if (hasMoreOlderSections) {
                                        item(key = "load_older_uploads") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 8.dp, bottom = 20.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (shelfState.isLoadingOlderSections) {
                                                    CircularProgressIndicator(
                                                        color = PlayerLavender,
                                                        strokeWidth = 2.5.dp,
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(50))
                                                            .background(FloatingSurface)
                                                            .clickable(onClick = viewModel::onLoadOlderSections)
                                                            .padding(horizontal = 22.dp, vertical = 10.dp)
                                                    ) {
                                                        Text(
                                                            text = "Load older uploads",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = PlayerLavender,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            when {
                                activeTabState.isLoading && activeTabState.videos.isEmpty() -> {
                                    item(key = "live_loading") { TabLoadingSpinner() }
                                }
                                activeTabState.errorMessage != null && activeTabState.videos.isEmpty() -> {
                                    item(key = "live_error") {
                                        TabErrorState(
                                            message = activeTabState.errorMessage.orEmpty(),
                                            onRetry = viewModel::retryActiveTab
                                        )
                                    }
                                }
                                activeTabState.videos.isEmpty() -> {
                                    item(key = "live_empty") {
                                        TabEmptyMessage("No live streams available.")
                                    }
                                }
                                else -> {
                                    item(key = "live_heading") {
                                        Column(
                                            modifier = Modifier
                                                .padding(horizontal = 20.dp)
                                                .padding(top = 6.dp, bottom = 6.dp)
                                        ) {
                                            Text(
                                                text = "Live",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TextPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    items(
                                        items = activeTabState.videos,
                                        key = { "ch_${state.selectedSectionType}_${it.url}" }
                                    ) { video ->
                                        ChannelVideoRow(
                                            video = video,
                                            onClick = { onVideoClick(video) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (activeTabState.isLoadingMore) {
                        item(key = "tab_loading_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = PlayerLavender,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Collapsing translucent top overlay toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(topBarBg)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.48f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            AnimatedContent(
                targetState = if (isHeaderCollapsed) state.details?.name.orEmpty() else "",
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                modifier = Modifier.weight(1f),
                label = "collapsedChannelTitle"
            ) { title ->
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            state.details?.let { channel ->
                IconButton(
                    onClick = { shareChannel(channel) },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.48f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share channel",
                        tint = TextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.48f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More options",
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        shape = RoundedCornerShape(20.dp),
                        containerColor = ElevatedSurface
                    ) {
                        DropdownMenuItem(
                            text = { Text("Copy channel link", color = TextPrimary) },
                            leadingIcon = {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = TextPrimary)
                            },
                            onClick = {
                                menuExpanded = false
                                copyChannelLink(channel)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Open in browser", color = TextPrimary) },
                            leadingIcon = {
                                Icon(Icons.Default.OpenInBrowser, contentDescription = null, tint = TextPrimary)
                            },
                            onClick = {
                                menuExpanded = false
                                openInBrowser(channel.url)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyVideoShelf(
    sectionKey: String,
    title: String,
    videos: List<VideoSummary>,
    showMoreButton: Boolean,
    isExpanding: Boolean,
    onVideoClick: (VideoSummary) -> Unit,
    onMoreClick: () -> Unit
) {
    val rowState = remember(sectionKey) { androidx.compose.foundation.lazy.LazyListState() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 14.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 22.sp,
                letterSpacing = (-0.3).sp
            ),
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            items(
                items = videos,
                key = { "${sectionKey}_${it.id.ifBlank { it.url }}" }
            ) { video ->
                MonthlyShelfVideoCard(
                    video = video,
                    onClick = { onVideoClick(video) }
                )
            }

            if (showMoreButton) {
                item(key = "${sectionKey}_more_control") {
                    // Minimal circular icon-only More button aligned to the thumbnail center.
                    Box(
                        modifier = Modifier
                            .padding(top = 34.dp)
                            .size(48.dp)
                            .clickable(
                                enabled = !isExpanding,
                                onClick = onMoreClick
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(ElevatedSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isExpanding) {
                                CircularProgressIndicator(
                                    color = PlayerLavender,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Show more videos",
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
private fun MonthlyShelfVideoCard(
    video: VideoSummary,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(208.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(ElevatedSurface)
        ) {
            if (!video.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier
                        .size(26.dp)
                        .align(Alignment.Center)
                )
            }
            if (video.isLive) {
                Text(
                    text = "LIVE",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                    color = AmoledBlack,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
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
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.80f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = video.title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 13.5.sp,
                lineHeight = 18.sp
            ),
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        val metaParts = buildList {
            Formatters.formatViewCount(video.viewCount)?.let(::add)
            Formatters.formatUploadDate(video.uploadedText)?.let(::add)
        }
        if (metaParts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = metaParts.joinToString("  ·  "),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun ChannelVideoRow(
    video: VideoSummary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .width(152.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(ElevatedSurface)
        ) {
            if (!video.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier
                        .size(24.dp)
                        .align(Alignment.Center)
                )
            }
            if (video.isLive) {
                Text(
                    text = "LIVE",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                    color = AmoledBlack,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(4.dp))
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
                        .padding(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.80f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 14.5.sp,
                    lineHeight = 19.sp
                ),
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val metaParts = buildList {
                Formatters.formatViewCount(video.viewCount)?.let(::add)
                Formatters.formatUploadDate(video.uploadedText)?.let(::add)
            }
            if (metaParts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = metaParts.joinToString("  ·  "),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ShortGridCard(
    video: VideoSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(9f / 14f)
                .clip(RoundedCornerShape(16.dp))
                .background(ElevatedSurface)
        ) {
            if (!video.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = video.title,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 13.sp,
                lineHeight = 17.sp
            ),
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Formatters.formatViewCount(video.viewCount)?.let { views ->
            Text(
                text = views,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = TextMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlaylistGridCard(
    playlist: PlaylistSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(ElevatedSurface)
        ) {
            if (!playlist.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = playlist.thumbnailUrl,
                    contentDescription = playlist.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.PlaylistPlay,
                    contentDescription = null,
                    tint = PlayerLavender,
                    modifier = Modifier.size(14.dp)
                )
                if (playlist.videoCount >= 0L) {
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = playlist.videoCount.toString(),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = playlist.name,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 13.5.sp,
                lineHeight = 17.5.sp
            ),
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (playlist.videoCount >= 0L) {
            Text(
                text = "${playlist.videoCount} videos",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = TextMuted
            )
        }
    }
}

@Composable
private fun ChannelAboutSection(
    channel: ChannelDetails,
    onCopyLink: () -> Unit,
    onShare: () -> Unit,
    onOpenLink: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = "About this creator",
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        )

        channel.description?.takeIf { it.isNotBlank() }?.let { desc ->
            Text(
                text = desc,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                color = TextPrimary.copy(alpha = 0.9f)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Details",
                style = MaterialTheme.typography.labelMedium,
                color = PlayerLavender,
                fontWeight = FontWeight.Bold
            )
            Formatters.formatSubscriberCount(channel.subscriberCount)?.let { subs ->
                Text(text = subs, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(FloatingSurface)
                    .clickable(onClick = onCopyLink)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = channel.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy channel URL",
                    tint = PlayerLavender,
                    modifier = Modifier.size(18.dp)
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(FloatingSurface)
                    .clickable(onClick = onShare)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                Text("Share channel", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
            }
        }

        if (channel.donationLinks.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Links",
                    style = MaterialTheme.typography.labelMedium,
                    color = PlayerLavender,
                    fontWeight = FontWeight.Bold
                )
                channel.donationLinks.forEach { link ->
                    Text(
                        text = link,
                        style = MaterialTheme.typography.bodySmall,
                        color = PlayerLavender,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenLink(link) }
                            .padding(vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelLoadingSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp)
                .background(SecondaryBackground)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .width(88.dp)
                        .height(40.dp)
                        .clip(RoundedCornerShape(50))
                        .background(FloatingSurface)
                )
            }
        }
        Spacer(modifier = Modifier.height(22.dp))
        repeat(4) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .width(152.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(FloatingSurface)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(16.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(FloatingSurface)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(FloatingSurface)
                    )
                }
            }
        }
    }
}

@Composable
private fun TabLoadingSpinner() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 44.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = PlayerLavender, strokeWidth = 2.5.dp)
    }
}

@Composable
private fun TabErrorState(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onRetry,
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

@Composable
private fun TabEmptyMessage(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = TextMuted,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 32.dp)
    )
}
