package com.jeizi.youprem.feature.library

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import com.jeizi.youprem.core.design.SheetSurface
import com.jeizi.youprem.core.design.TextMuted
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.local.LocalPlaylistsStore
import com.jeizi.youprem.data.local.SavedVideoEntry
import com.jeizi.youprem.data.local.WatchHistoryEntry
import com.jeizi.youprem.data.model.FollowedCreator
import com.jeizi.youprem.data.model.VideoSummary

/**
 * Phase 7 — Horizontal-First Personal Media Library.
 * One vertical LazyColumn containing four independent horizontal LazyRow shelves:
 * Your Creators, Your Playlists, Recently Saved, and Watch History.
 */
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    playlistsStore: LocalPlaylistsStore?,
    onVideoClick: (VideoSummary) -> Unit,
    onCreatorClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit,
    onDiscoverCreators: () -> Unit,
    scrollToHistory: Boolean = false,
    onConsumedScrollToHistory: () -> Unit = {},
    bottomPadding: Dp = 112.dp,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val columnState = rememberLazyListState()
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var saveSheetVideo by remember { mutableStateOf<VideoSummary?>(null) }

    val creatorsRowState = remember(LibraryViewModel.SHELF_CREATORS) { LazyListState() }
    val playlistsRowState = remember(LibraryViewModel.SHELF_PLAYLISTS) { LazyListState() }
    val savedRowState = remember(LibraryViewModel.SHELF_RECENTLY_SAVED) { LazyListState() }
    val historyRowState = remember(LibraryViewModel.SHELF_WATCH_HISTORY) { LazyListState() }

    LaunchedEffect(scrollToHistory) {
        if (scrollToHistory) {
            columnState.animateScrollToItem(4)
            onConsumedScrollToHistory()
        }
    }

    LazyColumn(
        state = columnState,
        modifier = modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 18.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(26.dp)
    ) {
        item(key = "library_header") {
            Text(
                text = "Library.",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 36.sp,
                    letterSpacing = (-1.0).sp
                ),
                color = TextPrimary,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        // SECTION 1: Your Creators (horizontal avatar shelf with lavender new-upload rings)
        item(key = LibraryViewModel.SHELF_CREATORS) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ShelfHeader(title = "Your Creators")
                Spacer(modifier = Modifier.height(12.dp))
                if (state.creators.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(FloatingSurface)
                            .clickable(onClick = onDiscoverCreators)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "No creators followed yet. Follow creators to see them here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                } else {
                    val visibleLimit = state.visibleCount(LibraryViewModel.SHELF_CREATORS)
                    val visibleCreators = state.creators.take(visibleLimit)
                    val hasMore = state.creators.size > visibleLimit

                    LazyRow(
                        state = creatorsRowState,
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        items(visibleCreators, key = { "lib_cr_${it.url}" }) { creator ->
                            CreatorAvatarItem(
                                creator = creator,
                                hasNewUpload = creator.url in state.creatorsWithNewUploads,
                                onClick = { onCreatorClick(creator.url) }
                            )
                        }
                        if (hasMore) {
                            item(key = "lib_cr_more") {
                                ShelfMoreButton(
                                    contentDescription = "Show more creators",
                                    topPadding = 10.dp,
                                    onClick = { viewModel.showMore(LibraryViewModel.SHELF_CREATORS) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // SECTION 2: Your Playlists (horizontal square-card shelf + minimal Plus button)
        item(key = LibraryViewModel.SHELF_PLAYLISTS) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ShelfHeader(
                    title = "Your Playlists",
                    trailingAction = {
                        if (playlistsStore != null) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(ElevatedSurface)
                                    .clickable { showCreatePlaylistDialog = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Create playlist",
                                    tint = PlayerLavender,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
                val visibleLimit = state.visibleCount(LibraryViewModel.SHELF_PLAYLISTS)
                val visiblePlaylists = state.playlists.take(visibleLimit)
                val hasMore = state.playlists.size > visibleLimit

                LazyRow(
                    state = playlistsRowState,
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(visiblePlaylists, key = { "lib_pl_${it.playlist.id}" }) { model ->
                        PlaylistShelfCard(
                            model = model,
                            onClick = { onPlaylistClick(model.playlist.id) }
                        )
                    }
                    if (hasMore) {
                        item(key = "lib_pl_more") {
                            ShelfMoreButton(
                                contentDescription = "Show more playlists",
                                topPadding = 54.dp,
                                onClick = { viewModel.showMore(LibraryViewModel.SHELF_PLAYLISTS) }
                            )
                        }
                    }
                }
            }
        }

        // SECTION 3: Recently Saved
        item(key = LibraryViewModel.SHELF_RECENTLY_SAVED) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ShelfHeader(title = "Recently Saved")
                Spacer(modifier = Modifier.height(12.dp))
                if (state.recentlySaved.isEmpty()) {
                    CompactEmptyRow("Videos you save will appear here.")
                } else {
                    val visibleLimit = state.visibleCount(LibraryViewModel.SHELF_RECENTLY_SAVED)
                    val visibleSaved = state.recentlySaved.take(visibleLimit)
                    val hasMore = state.recentlySaved.size > visibleLimit

                    LazyRow(
                        state = savedRowState,
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        items(visibleSaved, key = { "lib_sv_${it.id.ifBlank { it.url }}" }) { entry ->
                            SavedShelfVideoCard(
                                entry = entry,
                                onClick = { onVideoClick(entry.toVideoSummary()) },
                                onManagePlaylists = playlistsStore?.let {
                                    { saveSheetVideo = entry.toVideoSummary() }
                                }
                            )
                        }
                        if (hasMore) {
                            item(key = "lib_sv_more") {
                                ShelfMoreButton(
                                    contentDescription = "Show more saved videos",
                                    topPadding = 34.dp,
                                    onClick = { viewModel.showMore(LibraryViewModel.SHELF_RECENTLY_SAVED) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // SECTION 4: Watch History (horizontal row with inline Manage & Clear all confirmation)
        item(key = LibraryViewModel.SHELF_WATCH_HISTORY) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ShelfHeader(
                    title = "Watch History",
                    trailingAction = {
                        if (state.watchHistory.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (state.isManagingHistory) {
                                    Text(
                                        text = "Clear all",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { showClearHistoryDialog = true }
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = if (state.isManagingHistory) "Done" else "Manage",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PlayerLavender,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = viewModel::toggleManageHistory)
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (state.watchHistory.isEmpty()) {
                    CompactEmptyRow("Your recently watched videos will appear here.")
                } else {
                    val visibleLimit = state.visibleCount(LibraryViewModel.SHELF_WATCH_HISTORY)
                    val visibleHistory = state.watchHistory.take(visibleLimit)
                    val hasMore = state.watchHistory.size > visibleLimit

                    LazyRow(
                        state = historyRowState,
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        items(visibleHistory, key = { "lib_wh_${it.id.ifBlank { it.url }}" }) { entry ->
                            HistoryShelfVideoCard(
                                entry = entry,
                                isManaging = state.isManagingHistory,
                                onClick = { onVideoClick(entry.toVideoSummary()) },
                                onRemove = { viewModel.removeHistoryEntry(entry.url) }
                            )
                        }
                        if (hasMore) {
                            item(key = "lib_wh_more") {
                                ShelfMoreButton(
                                    contentDescription = "Show more watch history",
                                    topPadding = 34.dp,
                                    onClick = { viewModel.showMore(LibraryViewModel.SHELF_WATCH_HISTORY) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylistDialog && playlistsStore != null) {
        CreatePlaylistDialog(
            title = "Create playlist",
            confirmLabel = "Create",
            onConfirm = { name ->
                val result = playlistsStore.createPlaylist(name)
                if (result.isSuccess) showCreatePlaylistDialog = false
                result.exceptionOrNull()?.message
            },
            onDismiss = { showCreatePlaylistDialog = false }
        )
    }

    if (saveSheetVideo != null && playlistsStore != null) {
        SaveToPlaylistBottomSheet(
            video = saveSheetVideo!!,
            playlistsStore = playlistsStore,
            onDismiss = { saveSheetVideo = null }
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = SheetSurface,
            title = { Text("Clear watch history?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This removes all local watch history records. Saved videos, playlists, and followed creators will not be affected.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearWatchHistory()
                        showClearHistoryDialog = false
                    }
                ) {
                    Text("Clear", color = PlayerLavender, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ShelfHeader(
    title: String,
    trailingAction: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 21.sp,
                letterSpacing = (-0.3).sp
            ),
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        trailingAction?.invoke()
    }
}

@Composable
private fun CreatorAvatarItem(
    creator: FollowedCreator,
    hasNewUpload: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(78.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .then(
                    if (hasNewUpload) {
                        Modifier
                            .border(2.5.dp, PlayerLavender, CircleShape)
                            .padding(4.dp)
                    } else {
                        Modifier.padding(2.dp)
                    }
                )
                .clip(CircleShape)
                .background(AccentTint),
            contentAlignment = Alignment.Center
        ) {
            if (!creator.avatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = creator.avatarUrl,
                    contentDescription = creator.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = creator.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                    style = MaterialTheme.typography.titleMedium,
                    color = PlayerLavender,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = creator.name,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PlaylistShelfCard(
    model: LibraryPlaylistCardModel,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(156.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(FloatingSurface),
            contentAlignment = Alignment.Center
        ) {
            if (!model.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = model.coverUrl,
                    contentDescription = model.playlist.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.PlaylistPlay,
                    contentDescription = null,
                    tint = PlayerLavender,
                    modifier = Modifier.size(40.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = model.playlist.name,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = if (model.videoCount == 1) "1 video" else "${model.videoCount} videos",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
            color = TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun SavedShelfVideoCard(
    entry: SavedVideoEntry,
    onClick: () -> Unit,
    onManagePlaylists: (() -> Unit)?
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
            if (!entry.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = entry.thumbnailUrl,
                    contentDescription = entry.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (onManagePlaylists != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.68f))
                        .clickable(onClick = onManagePlaylists),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Bookmark,
                        contentDescription = "Save to playlist",
                        tint = PlayerLavender,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            if (entry.durationSeconds > 0L) {
                Text(
                    text = Formatters.formatDurationSeconds(entry.durationSeconds),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.8f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = entry.title,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp, lineHeight = 18.sp),
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (entry.channelName.isNotBlank()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = entry.channelName,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HistoryShelfVideoCard(
    entry: WatchHistoryEntry,
    isManaging: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit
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
            if (!entry.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = entry.thumbnailUrl,
                    contentDescription = entry.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (isManaging) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.78f))
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Remove from history",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            if (!entry.isLive && entry.durationSeconds > 0L) {
                Text(
                    text = Formatters.formatDurationSeconds(entry.durationSeconds),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 6.dp, bottom = if (entry.progressFraction > 0.02f) 7.dp else 6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.8f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
            if (entry.progressFraction > 0.02f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .align(Alignment.BottomCenter)
                        .background(Color.White.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(entry.progressFraction)
                            .height(2.5.dp)
                            .background(PlayerLavender)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = entry.title,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp, lineHeight = 18.sp),
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (entry.channelName.isNotBlank()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = entry.channelName,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ShelfMoreButton(
    contentDescription: String,
    topPadding: Dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .padding(top = topPadding)
            .size(48.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(ElevatedSurface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = contentDescription,
                tint = PlayerLavender,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun CompactEmptyRow(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = TextMuted,
        modifier = Modifier.padding(horizontal = 20.dp)
    )
}
