package com.jeizi.youprem.player.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueuePlayNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.jeizi.youprem.core.design.BorderSubtle
import com.jeizi.youprem.core.design.Formatters
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.PlayerSurfaceOverlay
import com.jeizi.youprem.core.design.SurfaceCard
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.model.AudioStreamFormat
import com.jeizi.youprem.data.model.SubtitleTrack
import com.jeizi.youprem.data.model.VideoDetails
import com.jeizi.youprem.data.model.VideoStreamFormat
import com.jeizi.youprem.data.model.VideoSummary
import com.jeizi.youprem.player.controller.PLAYER_SPEED_OPTIONS
import com.jeizi.youprem.player.controller.StreamSelector
import com.jeizi.youprem.player.controller.VideoResizeMode
import org.schabi.newpipe.extractor.stream.AudioTrackType

enum class PlayerPanelType(val title: String) {
    QUALITY("Quality / Source"),
    AUDIO("Audio Track"),
    SUBTITLES("Subtitles"),
    SPEED("Playback Speed"),
    MORE("Player Settings"),
    UP_NEXT("Up Next")
}

@Composable
fun PlayerOverlayPanel(
    activePanel: PlayerPanelType?,
    details: VideoDetails?,
    selectedVideoUrl: String?,
    selectedAudioUrl: String?,
    selectedSubtitle: SubtitleTrack?,
    currentSpeed: Float,
    resizeMode: VideoResizeMode,
    onOpenPanel: (PlayerPanelType) -> Unit,
    onSelectQuality: (VideoStreamFormat) -> Unit,
    onSelectAudio: (AudioStreamFormat) -> Unit,
    onSelectSubtitle: (SubtitleTrack?) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onCycleResize: () -> Unit,
    onSelectRelatedVideo: (VideoSummary) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val visible = activePanel != null

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(160))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.48f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        if (isLandscape) {
            val panelWidth = (configuration.screenWidthDp * 0.37f).coerceIn(280f, 380f).dp
            AnimatedVisibility(
                visible = visible,
                enter = slideInHorizontally(
                    initialOffsetX = { it },
                    animationSpec = tween(220)
                ) + fadeIn(tween(180)),
                exit = slideOutHorizontally(
                    targetOffsetX = { it },
                    animationSpec = tween(180)
                ) + fadeOut(tween(140)),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(panelWidth)
                    .fillMaxHeight()
            ) {
                PanelSurface(
                    activePanel = activePanel,
                    details = details,
                    selectedVideoUrl = selectedVideoUrl,
                    selectedAudioUrl = selectedAudioUrl,
                    selectedSubtitle = selectedSubtitle,
                    currentSpeed = currentSpeed,
                    resizeMode = resizeMode,
                    onOpenPanel = onOpenPanel,
                    onSelectQuality = onSelectQuality,
                    onSelectAudio = onSelectAudio,
                    onSelectSubtitle = onSelectSubtitle,
                    onSelectSpeed = onSelectSpeed,
                    onCycleResize = onCycleResize,
                    onSelectRelatedVideo = onSelectRelatedVideo,
                    onDismiss = onDismiss,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(
                    initialOffsetY = { it / 2 },
                    animationSpec = tween(220)
                ) + fadeIn(tween(180)),
                exit = slideOutVertically(
                    targetOffsetY = { it / 2 },
                    animationSpec = tween(180)
                ) + fadeOut(tween(140)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .heightIn(max = (configuration.screenHeightDp * 0.56f).dp)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            ) {
                PanelSurface(
                    activePanel = activePanel,
                    details = details,
                    selectedVideoUrl = selectedVideoUrl,
                    selectedAudioUrl = selectedAudioUrl,
                    selectedSubtitle = selectedSubtitle,
                    currentSpeed = currentSpeed,
                    resizeMode = resizeMode,
                    onOpenPanel = onOpenPanel,
                    onSelectQuality = onSelectQuality,
                    onSelectAudio = onSelectAudio,
                    onSelectSubtitle = onSelectSubtitle,
                    onSelectSpeed = onSelectSpeed,
                    onCycleResize = onCycleResize,
                    onSelectRelatedVideo = onSelectRelatedVideo,
                    onDismiss = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                )
            }
        }
    }
}

@Composable
private fun PanelSurface(
    activePanel: PlayerPanelType?,
    details: VideoDetails?,
    selectedVideoUrl: String?,
    selectedAudioUrl: String?,
    selectedSubtitle: SubtitleTrack?,
    currentSpeed: Float,
    resizeMode: VideoResizeMode,
    onOpenPanel: (PlayerPanelType) -> Unit,
    onSelectQuality: (VideoStreamFormat) -> Unit,
    onSelectAudio: (AudioStreamFormat) -> Unit,
    onSelectSubtitle: (SubtitleTrack?) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onCycleResize: () -> Unit,
    onSelectRelatedVideo: (VideoSummary) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(PlayerSurfaceOverlay)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = activePanel?.title.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close panel",
                    tint = TextSecondary
                )
            }
        }
        HorizontalDivider(color = BorderSubtle.copy(alpha = 0.7f))

        when (activePanel) {
            PlayerPanelType.QUALITY -> QualityPanelContent(
                details = details,
                selectedVideoUrl = selectedVideoUrl,
                onSelect = { video ->
                    onSelectQuality(video)
                    onDismiss()
                }
            )
            PlayerPanelType.AUDIO -> AudioPanelContent(
                details = details,
                selectedAudioUrl = selectedAudioUrl,
                onSelect = { audio ->
                    onSelectAudio(audio)
                    onDismiss()
                }
            )
            PlayerPanelType.SUBTITLES -> SubtitlesPanelContent(
                subtitles = details?.subtitles.orEmpty(),
                selectedSubtitle = selectedSubtitle,
                onSelect = { sub ->
                    onSelectSubtitle(sub)
                    onDismiss()
                }
            )
            PlayerPanelType.SPEED -> SpeedPanelContent(
                currentSpeed = currentSpeed,
                onSelect = { speed ->
                    onSelectSpeed(speed)
                    onDismiss()
                }
            )
            PlayerPanelType.MORE -> MoreSettingsPanelContent(
                details = details,
                selectedVideoUrl = selectedVideoUrl,
                selectedSubtitle = selectedSubtitle,
                currentSpeed = currentSpeed,
                resizeMode = resizeMode,
                onOpenPanel = onOpenPanel,
                onCycleResize = onCycleResize
            )
            PlayerPanelType.UP_NEXT -> UpNextPanelContent(
                relatedVideos = details?.relatedVideos.orEmpty(),
                onSelectVideo = { video ->
                    onDismiss()
                    onSelectRelatedVideo(video)
                }
            )
            null -> Unit
        }
    }
}

@Composable
private fun QualityPanelContent(
    details: VideoDetails?,
    selectedVideoUrl: String?,
    onSelect: (VideoStreamFormat) -> Unit
) {
    val qualities = remember(details) {
        details?.let(StreamSelector::availableVideoQualities).orEmpty()
    }
    if (qualities.isEmpty()) {
        EmptyPanelMessage("No selectable quality streams reported for this video.")
        return
    }
    LazyColumn(contentPadding = PaddingValues(vertical = 6.dp)) {
        items(qualities, key = { it.url }) { stream ->
            val selected = stream.url == selectedVideoUrl
            val fpsTag = if (stream.fps >= 50) " ${stream.fps}fps" else ""
            val label = "${stream.resolution}$fpsTag"
            val meta = "${stream.formatName} • ${if (stream.isVideoOnly) "Adaptive" else "Muxed"}"
            SelectableRow(
                title = label,
                subtitle = meta,
                selected = selected,
                onClick = { onSelect(stream) }
            )
        }
    }
}

@Composable
private fun AudioPanelContent(
    details: VideoDetails?,
    selectedAudioUrl: String?,
    onSelect: (AudioStreamFormat) -> Unit
) {
    val tracks = remember(details) {
        details?.let { StreamSelector.availableAudioTracks(it) }.orEmpty()
    }
    if (tracks.isEmpty()) {
        EmptyPanelMessage("No separate audio tracks available for this video.")
        return
    }
    LazyColumn(contentPadding = PaddingValues(vertical = 6.dp)) {
        items(tracks, key = { it.url }) { track ->
            val selected = track.url == selectedAudioUrl
            val badge = when (track.audioTrackType) {
                AudioTrackType.ORIGINAL -> "Original"
                AudioTrackType.DUBBED -> "Dubbed"
                AudioTrackType.DESCRIPTIVE -> "Descriptive"
                AudioTrackType.SECONDARY -> "Secondary"
                null -> null
            }
            val title = track.audioTrackName?.takeIf { it.isNotBlank() }
                ?: track.audioLocale?.takeIf { it.language.isNotBlank() }?.displayLanguage
                ?: track.formatName
            val subtitleParts = buildList {
                track.audioLocale?.takeIf { it.language.isNotBlank() }?.let { add(it.displayLanguage) }
                add(track.formatName)
                if (track.averageBitrateKbps > 0) add("${track.averageBitrateKbps} kbps")
            }
            SelectableRow(
                title = title,
                subtitle = subtitleParts.distinct().joinToString(" • "),
                badge = badge,
                selected = selected,
                onClick = { onSelect(track) }
            )
        }
    }
}

@Composable
private fun SubtitlesPanelContent(
    subtitles: List<SubtitleTrack>,
    selectedSubtitle: SubtitleTrack?,
    onSelect: (SubtitleTrack?) -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(vertical = 6.dp)) {
        item(key = "off") {
            SelectableRow(
                title = "Off",
                subtitle = "Disable captions",
                selected = selectedSubtitle == null,
                onClick = { onSelect(null) }
            )
        }
        if (subtitles.isEmpty()) {
            item(key = "empty") {
                EmptyPanelMessage("No captions available for this video.")
            }
        } else {
            items(subtitles, key = { it.url }) { track ->
                val selected = track.url == selectedSubtitle?.url
                SelectableRow(
                    title = track.displayName,
                    subtitle = track.languageTag.ifBlank { null },
                    badge = if (track.isAutoGenerated) "Auto" else null,
                    selected = selected,
                    onClick = { onSelect(track) }
                )
            }
        }
    }
}

@Composable
private fun SpeedPanelContent(
    currentSpeed: Float,
    onSelect: (Float) -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(vertical = 6.dp)) {
        items(PLAYER_SPEED_OPTIONS, key = { it }) { speed ->
            val selected = kotlin.math.abs(speed - currentSpeed) < 0.01f
            SelectableRow(
                title = if (speed == 1.0f) "1x  (Normal)" else formatSpeedLabel(speed),
                selected = selected,
                onClick = { onSelect(speed) }
            )
        }
    }
}

@Composable
private fun MoreSettingsPanelContent(
    details: VideoDetails?,
    selectedVideoUrl: String?,
    selectedSubtitle: SubtitleTrack?,
    currentSpeed: Float,
    resizeMode: VideoResizeMode,
    onOpenPanel: (PlayerPanelType) -> Unit,
    onCycleResize: () -> Unit
) {
    val activeQuality = remember(details, selectedVideoUrl) {
        details?.let { d ->
            (d.videoOnlyStreams + d.muxedStreams).firstOrNull { it.url == selectedVideoUrl }?.resolution
        } ?: "Auto"
    }
    LazyColumn(contentPadding = PaddingValues(vertical = 6.dp)) {
        item {
            SettingsActionRow(
                icon = Icons.Default.HighQuality,
                title = "Quality / Source",
                value = activeQuality,
                onClick = { onOpenPanel(PlayerPanelType.QUALITY) }
            )
        }
        item {
            SettingsActionRow(
                icon = Icons.Default.GraphicEq,
                title = "Audio Track",
                value = "${details?.audioStreams?.size ?: 0} available",
                onClick = { onOpenPanel(PlayerPanelType.AUDIO) }
            )
        }
        item {
            SettingsActionRow(
                icon = Icons.Default.ClosedCaption,
                title = "Subtitles",
                value = selectedSubtitle?.displayName ?: "Off",
                onClick = { onOpenPanel(PlayerPanelType.SUBTITLES) }
            )
        }
        item {
            SettingsActionRow(
                icon = Icons.Default.Speed,
                title = "Playback Speed",
                value = formatSpeedLabel(currentSpeed),
                onClick = { onOpenPanel(PlayerPanelType.SPEED) }
            )
        }
        item {
            SettingsActionRow(
                icon = Icons.Default.AspectRatio,
                title = "Resize Mode",
                value = resizeMode.label,
                onClick = onCycleResize
            )
        }
        item {
            SettingsActionRow(
                icon = Icons.Default.QueuePlayNext,
                title = "Up Next",
                value = "${details?.relatedVideos?.size ?: 0} videos",
                onClick = { onOpenPanel(PlayerPanelType.UP_NEXT) }
            )
        }
    }
}

@Composable
private fun UpNextPanelContent(
    relatedVideos: List<VideoSummary>,
    onSelectVideo: (VideoSummary) -> Unit
) {
    if (relatedVideos.isEmpty()) {
        EmptyPanelMessage("No related videos available.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(relatedVideos, key = { it.url }) { video ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceCard.copy(alpha = 0.72f))
                    .clickable { onSelectVideo(video) }
                    .padding(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .width(116.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF1E1E24))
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
                            tint = TextSecondary,
                            modifier = Modifier
                                .size(22.dp)
                                .align(Alignment.Center)
                        )
                    }
                    if (video.durationSeconds > 0L) {
                        Text(
                            text = Formatters.formatDurationSeconds(video.durationSeconds),
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(3.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.Black.copy(alpha = 0.8f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = video.channelName,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectableRow(
    title: String,
    subtitle: String? = null,
    badge: String? = null,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selected) PlayerLavender else TextPrimary,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (badge != null) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (badge == "Original" || selected) PlayerLavender else TextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (badge == "Original") PlayerLavender.copy(alpha = 0.16f)
                                else Color.White.copy(alpha = 0.08f)
                            )
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Selected",
                tint = PlayerLavender,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextPrimary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = PlayerLavender
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun EmptyPanelMessage(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    }
}
