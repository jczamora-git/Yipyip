package com.jeizi.youprem.player.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.jeizi.youprem.core.design.AccentTint
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.BorderSubtle
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.Formatters
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.SurfaceCard
import com.jeizi.youprem.core.design.TextMuted
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.model.AudioStreamFormat
import com.jeizi.youprem.data.model.SubtitleTrack
import com.jeizi.youprem.data.model.VideoDetails
import com.jeizi.youprem.data.model.VideoStreamFormat
import com.jeizi.youprem.data.model.VideoSummary
import com.jeizi.youprem.player.controller.PLAYER_SPEED_OPTIONS
import com.jeizi.youprem.player.controller.StreamSelector
import org.schabi.newpipe.extractor.stream.AudioTrackType

enum class PlayerPanelType {
    SETTINGS,
    UP_NEXT
}

enum class SettingsTab(val label: String) {
    QUALITY("Quality"),
    AUDIO("Audio"),
    SUBTITLES("Subtitles"),
    SPEED("Speed")
}

private const val AUTO_QUALITY_SENTINEL = "__auto__"

private val PortraitSheetSurface = Color(0xFF141418)

/**
 * Unified Playback Settings interface:
 * - Landscape fullscreen: Cloudstream-inspired AMOLED black fullscreen overlay
 * - Portrait Watch Page: compact dark charcoal modal bottom sheet
 *
 * Uses staged selections committed only on **Apply**; **Cancel** / **Back** discards edits.
 * Never recreates ExoPlayer or disposes the active video TextureView.
 */
@Composable
fun PlayerSettingsOverlay(
    visible: Boolean,
    isFullscreen: Boolean,
    details: VideoDetails?,
    selectedVideoUrl: String?,
    isAutoQualityMode: Boolean = true,
    selectedAudioUrl: String?,
    selectedSubtitle: SubtitleTrack?,
    currentSpeed: Float,
    onApply: (
        video: VideoStreamFormat?,
        selectAuto: Boolean,
        audio: AudioStreamFormat?,
        subtitleChanged: Boolean,
        subtitle: SubtitleTrack?,
        speed: Float?
    ) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val useFullscreenOverlay = isFullscreen || configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Snapshot staged selections each time the overlay opens.
    val initialVideoSelection = if (isAutoQualityMode) AUTO_QUALITY_SENTINEL else selectedVideoUrl
    var activeTab by remember(visible) { mutableStateOf(SettingsTab.QUALITY) }
    var draftVideoUrl by remember(visible, selectedVideoUrl, isAutoQualityMode) { mutableStateOf(initialVideoSelection) }
    var draftAudioUrl by remember(visible, selectedAudioUrl) { mutableStateOf(selectedAudioUrl) }
    var draftSubtitle by remember(visible, selectedSubtitle) { mutableStateOf(selectedSubtitle) }
    var draftSpeed by remember(visible, currentSpeed) { mutableStateOf(currentSpeed) }

    val availableQualities = remember(details) {
        details?.let(StreamSelector::availableVideoQualities).orEmpty()
    }
    val availableAudio = remember(details) {
        details?.let(StreamSelector::availableAudioTracks).orEmpty()
    }
    val availableSubtitles = details?.subtitles.orEmpty()

    fun commitApply() {
        val selectAuto = draftVideoUrl == AUTO_QUALITY_SENTINEL && !isAutoQualityMode
        val videoToApply = if (draftVideoUrl != AUTO_QUALITY_SENTINEL && (draftVideoUrl != selectedVideoUrl || isAutoQualityMode)) {
            availableQualities.firstOrNull { it.url == draftVideoUrl }
        } else {
            null
        }
        val audioToApply = if (draftAudioUrl != selectedAudioUrl) {
            availableAudio.firstOrNull { it.url == draftAudioUrl }
        } else {
            null
        }
        val subtitleChanged = draftSubtitle?.url != selectedSubtitle?.url
        val speedToApply = if (kotlin.math.abs(draftSpeed - currentSpeed) > 0.005f) {
            draftSpeed
        } else {
            null
        }
        onApply(videoToApply, selectAuto, audioToApply, subtitleChanged, draftSubtitle, speedToApply)
        onDismiss()
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (useFullscreenOverlay) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(180)),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AmoledBlack.copy(alpha = 0.96f))
                        .displayCutoutPadding()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .padding(horizontal = 24.dp, vertical = 14.dp)
                ) {
                    // Header: < Back   Playback settings
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Playback settings",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                letterSpacing = (-0.3).sp
                            ),
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Category Tabs
                    SettingsCategoryTabs(
                        activeTab = activeTab,
                        onSelectTab = { activeTab = it }
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))

                    // Scrollable Option List
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        SettingsTabContent(
                            activeTab = activeTab,
                            qualities = availableQualities,
                            audioTracks = availableAudio,
                            subtitles = availableSubtitles,
                            draftVideoUrl = draftVideoUrl,
                            draftAudioUrl = draftAudioUrl,
                            draftSubtitle = draftSubtitle,
                            draftSpeed = draftSpeed,
                            onSelectVideoUrl = { draftVideoUrl = it },
                            onSelectAudioUrl = { draftAudioUrl = it },
                            onSelectSubtitle = { draftSubtitle = it },
                            onSelectSpeed = { draftSpeed = it }
                        )
                    }

                    // Bottom-right Apply / Cancel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = "Cancel",
                                color = TextSecondary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = ::commitApply,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PlayerLavender,
                                contentColor = AmoledBlack
                            ),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "Apply",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        } else {
            // Portrait Watch Page compact bottom sheet
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(160))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.54f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss
                        )
                )
            }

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
                    .heightIn(max = (configuration.screenHeightDp * 0.58f).dp)
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PortraitSheetSurface)
                        .navigationBarsPadding()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .padding(top = 12.dp, bottom = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.22f))
                            .align(Alignment.CenterHorizontally)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Playback settings",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    SettingsCategoryTabs(
                        activeTab = activeTab,
                        onSelectTab = { activeTab = it },
                        contentPadding = PaddingValues(horizontal = 20.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = BorderSubtle.copy(alpha = 0.5f))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(min = 180.dp, max = 300.dp)
                    ) {
                        SettingsTabContent(
                            activeTab = activeTab,
                            qualities = availableQualities,
                            audioTracks = availableAudio,
                            subtitles = availableSubtitles,
                            draftVideoUrl = draftVideoUrl,
                            draftAudioUrl = draftAudioUrl,
                            draftSubtitle = draftSubtitle,
                            draftSpeed = draftSpeed,
                            onSelectVideoUrl = { draftVideoUrl = it },
                            onSelectAudioUrl = { draftAudioUrl = it },
                            onSelectSubtitle = { draftSubtitle = it },
                            onSelectSpeed = { draftSpeed = it }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancel", color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = ::commitApply,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PlayerLavender,
                                contentColor = AmoledBlack
                            ),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
                        ) {
                            Text("Apply", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Right-edge Up Next side drawer for fullscreen playback.
 * Supports swipe-right to close, outside tap to dismiss, and Back dismissal.
 * Keeps playback active underneath.
 */
@Composable
fun PlayerUpNextDrawer(
    visible: Boolean,
    relatedVideos: List<VideoSummary>,
    onSelectVideo: (VideoSummary) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val drawerWidth = (configuration.screenWidthDp * 0.38f).coerceIn(270f, 360f).dp
    var dragAccumulated by remember(visible) { mutableFloatStateOf(0f) }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = tween(250)
            ) + fadeIn(tween(200)),
            exit = slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = tween(220)
            ) + fadeOut(tween(160)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(drawerWidth)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF0101014))
                    .displayCutoutPadding()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragAccumulated = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                if (dragAmount > 0f) {
                                    dragAccumulated += dragAmount
                                }
                            },
                            onDragEnd = {
                                if (dragAccumulated > 90f) onDismiss()
                                dragAccumulated = 0f
                            },
                            onDragCancel = { dragAccumulated = 0f }
                        )
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 6.dp, top = 10.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Up Next",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Close Up Next",
                            tint = TextPrimary
                        )
                    }
                }
                HorizontalDivider(color = BorderSubtle.copy(alpha = 0.45f))

                if (relatedVideos.isEmpty()) {
                    EmptyPanelMessage("No related videos available.")
                } else {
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
                                    .clickable {
                                        onDismiss()
                                        onSelectVideo(video)
                                    }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(108.dp)
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(7.dp))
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
                                                .size(20.dp)
                                                .align(Alignment.Center)
                                        )
                                    }
                                    if (video.durationSeconds > 0L) {
                                        Text(
                                            text = Formatters.formatDurationSeconds(video.durationSeconds),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = TextPrimary,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(4.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Color.Black.copy(alpha = 0.78f))
                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = video.title,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 12.5.sp,
                                            lineHeight = 16.sp
                                        ),
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (video.channelName.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = video.channelName,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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
}

@Composable
private fun SettingsCategoryTabs(
    activeTab: SettingsTab,
    onSelectTab: (SettingsTab) -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    LazyRow(
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(SettingsTab.entries, key = { it.name }) { tab ->
            val selected = tab == activeTab
            val bg by animateColorAsState(
                targetValue = if (selected) AccentTint else FloatingSurface,
                animationSpec = tween(150),
                label = "settingsTabBg"
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(bg)
                    .clickable { onSelectTab(tab) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                    color = if (selected) PlayerLavender else TextSecondary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun SettingsTabContent(
    activeTab: SettingsTab,
    qualities: List<VideoStreamFormat>,
    audioTracks: List<AudioStreamFormat>,
    subtitles: List<SubtitleTrack>,
    draftVideoUrl: String?,
    draftAudioUrl: String?,
    draftSubtitle: SubtitleTrack?,
    draftSpeed: Float,
    onSelectVideoUrl: (String) -> Unit,
    onSelectAudioUrl: (String) -> Unit,
    onSelectSubtitle: (SubtitleTrack?) -> Unit,
    onSelectSpeed: (Float) -> Unit
) {
    when (activeTab) {
        SettingsTab.QUALITY -> {
            if (qualities.isEmpty()) {
                EmptyPanelMessage("No selectable quality formats available.")
            } else {
                LazyColumn(contentPadding = PaddingValues(vertical = 6.dp)) {
                    item(key = AUTO_QUALITY_SENTINEL) {
                        SelectableRow(
                            title = "Auto (Recommended)",
                            subtitle = "Selects the best compatible stream",
                            selected = draftVideoUrl == AUTO_QUALITY_SENTINEL,
                            onClick = { onSelectVideoUrl(AUTO_QUALITY_SENTINEL) }
                        )
                    }
                    items(qualities, key = { it.url }) { stream ->
                        val fpsTag = if (stream.fps >= 50) " ${stream.fps}fps" else ""
                        val label = "${stream.resolution}$fpsTag"
                        val meta = "${stream.formatName} · ${if (stream.isVideoOnly) "Adaptive" else "Muxed"}"
                        SelectableRow(
                            title = label,
                            subtitle = meta,
                            selected = stream.url == draftVideoUrl,
                            onClick = { onSelectVideoUrl(stream.url) }
                        )
                    }
                }
            }
        }

        SettingsTab.AUDIO -> {
            if (audioTracks.isEmpty()) {
                EmptyPanelMessage("No separate audio tracks available.")
            } else {
                LazyColumn(contentPadding = PaddingValues(vertical = 6.dp)) {
                    items(audioTracks, key = { it.url }) { track ->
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
                            subtitle = subtitleParts.distinct().joinToString(" · "),
                            badge = badge,
                            selected = track.url == draftAudioUrl,
                            onClick = { onSelectAudioUrl(track.url) }
                        )
                    }
                }
            }
        }

        SettingsTab.SUBTITLES -> {
            LazyColumn(contentPadding = PaddingValues(vertical = 6.dp)) {
                item(key = "sub_off") {
                    SelectableRow(
                        title = "Off",
                        subtitle = "Disable captions",
                        selected = draftSubtitle == null,
                        onClick = { onSelectSubtitle(null) }
                    )
                }
                if (subtitles.isEmpty()) {
                    item(key = "sub_empty") {
                        EmptyPanelMessage("No subtitles available.")
                    }
                } else {
                    items(subtitles, key = { it.url }) { track ->
                        SelectableRow(
                            title = track.displayName,
                            subtitle = track.languageTag.ifBlank { null },
                            badge = if (track.isAutoGenerated) "Auto" else null,
                            selected = track.url == draftSubtitle?.url,
                            onClick = { onSelectSubtitle(track) }
                        )
                    }
                }
            }
        }

        SettingsTab.SPEED -> {
            LazyColumn(contentPadding = PaddingValues(vertical = 6.dp)) {
                items(PLAYER_SPEED_OPTIONS, key = { it }) { speed ->
                    SelectableRow(
                        title = if (speed == 1.0f) "1x (Normal)" else formatSpeedLabel(speed),
                        selected = kotlin.math.abs(speed - draftSpeed) < 0.01f,
                        onClick = { onSelectSpeed(speed) }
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
            .padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
                    color = if (selected) PlayerLavender else TextPrimary,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!badge.isNullOrBlank()) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (selected) PlayerLavender else TextSecondary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) AccentTint else FloatingSurface)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (selected) {
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Selected",
                tint = PlayerLavender,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun EmptyPanelMessage(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted
        )
    }
}
