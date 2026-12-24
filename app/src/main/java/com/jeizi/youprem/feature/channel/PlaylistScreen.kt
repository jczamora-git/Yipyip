package com.jeizi.youprem.feature.channel

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.TextMuted
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.model.ExtractorResult
import com.jeizi.youprem.data.model.PlaylistDetails
import com.jeizi.youprem.data.model.VideoSummary
import com.jeizi.youprem.data.repository.ExtractorRepository
import kotlinx.coroutines.launch

@Composable
fun PlaylistScreen(
    playlistUrl: String,
    repository: ExtractorRepository,
    onVideoClick: (VideoSummary) -> Unit,
    onCreatorClick: (String) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var isLoading by remember(playlistUrl) { mutableStateOf(true) }
    var isLoadingMore by remember(playlistUrl) { mutableStateOf(false) }
    var details by remember(playlistUrl) { mutableStateOf<PlaylistDetails?>(null) }
    var errorMessage by remember(playlistUrl) { mutableStateOf<String?>(null) }
    var retryTick by remember(playlistUrl) { mutableStateOf(0) }

    LaunchedEffect(playlistUrl, retryTick) {
        isLoading = true
        errorMessage = null
        when (val result = repository.getPlaylistDetails(playlistUrl)) {
            is ExtractorResult.Success -> {
                details = result.data
                isLoading = false
            }
            is ExtractorResult.Failure -> {
                errorMessage = result.error.message
                isLoading = false
            }
        }
    }

    fun loadMore() {
        val current = details ?: return
        val nextPage = current.nextPage ?: return
        if (isLoadingMore) return
        isLoadingMore = true
        scope.launch {
            when (val result = repository.getMorePlaylistVideos(playlistUrl, nextPage)) {
                is ExtractorResult.Success -> {
                    val (moreVideos, newNextPage) = result.data
                    val existing = current.videos.mapTo(mutableSetOf()) { it.url }
                    details = current.copy(
                        videos = current.videos + moreVideos.filterNot { it.url in existing },
                        nextPage = newNextPage
                    )
                }
                is ExtractorResult.Failure -> {
                    errorMessage = result.error.message
                }
            }
            isLoadingMore = false
        }
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 4
        }
    }

    LaunchedEffect(shouldLoadMore, details?.nextPage) {
        if (shouldLoadMore && details?.nextPage != null && !isLoadingMore) {
            loadMore()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .navigationBarsPadding()
    ) {
        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PlayerLavender, strokeWidth = 3.dp)
                }
            }

            errorMessage != null && details == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { retryTick++ },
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

            details != null -> {
                val playlist = details!!
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 36.dp)
                ) {
                    item(key = "playlist_header") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .background(FloatingSurface)
                        ) {
                            if (!playlist.thumbnailUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = playlist.thumbnailUrl,
                                    contentDescription = playlist.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0f to Color.Black.copy(alpha = 0.4f),
                                            0.55f to Color.Black.copy(alpha = 0.55f),
                                            1f to AmoledBlack
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = 20.dp, vertical = 14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlaylistPlay,
                                        contentDescription = null,
                                        tint = PlayerLavender,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (playlist.streamCount >= 0L) {
                                            "PLAYLIST · ${playlist.streamCount} videos"
                                        } else {
                                            "PLAYLIST"
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 11.sp,
                                            letterSpacing = 1.2.sp
                                        ),
                                        color = PlayerLavender,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontSize = 26.sp,
                                        lineHeight = 30.sp,
                                        letterSpacing = (-0.5).sp
                                    ),
                                    color = TextPrimary,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (playlist.uploaderName.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = playlist.uploaderName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable(enabled = !playlist.uploaderUrl.isNullOrBlank()) {
                                                playlist.uploaderUrl?.let(onCreatorClick)
                                            }
                                            .padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (!playlist.description.isNullOrBlank()) {
                        item(key = "playlist_desc") {
                            Text(
                                text = playlist.description,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                color = TextSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                            )
                        }
                    }

                    if (playlist.videos.isEmpty()) {
                        item(key = "playlist_empty") {
                            Text(
                                text = "No public videos in this playlist.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
                            )
                        }
                    } else {
                        items(playlist.videos, key = { "pl_vid_${it.url}" }) { video ->
                            ChannelVideoRow(
                                video = video,
                                onClick = { onVideoClick(video) }
                            )
                        }
                    }

                    if (isLoadingMore) {
                        item(key = "playlist_loading_more") {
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

        IconButton(
            onClick = onBack,
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .align(Alignment.TopStart)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = TextPrimary
            )
        }
    }
}
