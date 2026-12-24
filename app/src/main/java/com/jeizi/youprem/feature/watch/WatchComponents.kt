package com.jeizi.youprem.feature.watch

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.jeizi.youprem.core.design.AccentTint
import com.jeizi.youprem.core.design.ElevatedSurface
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.Formatters
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.RichTextFormatter
import com.jeizi.youprem.core.design.ScrimDark
import com.jeizi.youprem.core.design.SheetSurface
import com.jeizi.youprem.core.design.SubtleDivider
import com.jeizi.youprem.core.design.TextMuted
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.model.VideoDetails

@Composable
fun WatchVideoHeader(
    details: VideoDetails,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 6.dp)
    ) {
        Text(
            text = details.title,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 25.sp,
                lineHeight = 31.sp,
                letterSpacing = (-0.35).sp
            ),
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        )

        val metaParts = buildList {
            Formatters.formatViewCount(details.viewCount)?.let(::add)
            Formatters.formatUploadDate(details.uploadDateText)?.let(::add)
            if (details.isLive) {
                add("LIVE")
            } else if (details.durationSeconds > 0L) {
                add(Formatters.formatDurationSeconds(details.durationSeconds))
            }
        }
        if (metaParts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = metaParts.joinToString("  ·  "),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
    }
}

/**
 * Refined Mochy-inspired channel row combining channel identity on the left
 * with compact Info (About) and More (floating Save/Share/Copy Link menu) actions on the right.
 */
@Composable
fun WatchChannelRow(
    details: VideoDetails,
    isSaved: Boolean,
    linkCopied: Boolean,
    onOpenAbout: () -> Unit,
    onToggleSave: () -> Unit,
    onShare: () -> Unit,
    onCopyLink: () -> Unit,
    onCreatorClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val validChannelUrl = details.channelUrl?.takeIf { it.isNotBlank() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Unified accessible creator identity surface (min 48dp touch target, non-overlapping actions).
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = onCreatorClick != null && validChannelUrl != null) {
                    if (validChannelUrl != null) onCreatorClick?.invoke(validChannelUrl)
                }
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!details.channelAvatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = details.channelAvatarUrl,
                    contentDescription = details.channelName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(FloatingSurface)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(AccentTint),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = details.channelName.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                        style = MaterialTheme.typography.titleMedium,
                        color = PlayerLavender,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = details.channelName.ifBlank { "Channel" },
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                details.category?.takeIf { it.isNotBlank() }?.let { category ->
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = category,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        IconButton(
            onClick = onOpenAbout,
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = "About this video",
                tint = TextPrimary,
                modifier = Modifier.size(22.dp)
            )
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "More video options",
                    tint = TextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                shape = RoundedCornerShape(22.dp),
                containerColor = ElevatedSurface,
                tonalElevation = 0.dp,
                shadowElevation = 10.dp
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (isSaved) "Remove Saved Video" else "Save Video",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isSaved) PlayerLavender else TextPrimary,
                            fontWeight = if (isSaved) FontWeight.SemiBold else FontWeight.Medium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = null,
                            tint = if (isSaved) PlayerLavender else TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onToggleSave()
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Share Video",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onShare()
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (linkCopied) "Copied!" else "Copy Link",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (linkCopied) PlayerLavender else TextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (linkCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                            contentDescription = null,
                            tint = if (linkCopied) PlayerLavender else TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onCopyLink()
                    }
                )
            }
        }
    }
}

/**
 * Opaque About sheet opening at a moderate 68% height in portrait with drag-up
 * expansion up to 88% (and drag-down collapse/dismiss), or a clean side panel in landscape.
 */
@Suppress("DEPRECATION")
@Composable
fun WatchAboutSheet(
    visible: Boolean,
    details: VideoDetails?,
    onCopyLink: (VideoDetails) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val context = LocalContext.current

    var isExpanded by remember { mutableStateOf(false) }
    var dragAccumulatorPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(visible) {
        if (!visible) {
            isExpanded = false
            dragAccumulatorPx = 0f
        }
    }

    val defaultPortraitHeight: Dp = (configuration.screenHeightDp * 0.68f).dp
    val expandedPortraitHeight: Dp = (configuration.screenHeightDp * 0.88f).dp
    val animatedSheetHeight by animateDpAsState(
        targetValue = if (isExpanded) expandedPortraitHeight else defaultPortraitHeight,
        animationSpec = tween(durationMillis = 240),
        label = "aboutSheetHeight"
    )

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ScrimDark)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        val sheetContent: @Composable (Modifier) -> Unit = { surfaceModifier ->
            Column(
                modifier = surfaceModifier
                    .background(SheetSurface)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (!isLandscape) {
                                Modifier.pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onDragStart = { dragAccumulatorPx = 0f },
                                        onVerticalDrag = { _, dragAmount ->
                                            dragAccumulatorPx += dragAmount
                                        },
                                        onDragEnd = {
                                            when {
                                                dragAccumulatorPx < -80f -> isExpanded = true
                                                dragAccumulatorPx > 140f && !isExpanded -> onDismiss()
                                                dragAccumulatorPx > 80f && isExpanded -> isExpanded = false
                                            }
                                            dragAccumulatorPx = 0f
                                        },
                                        onDragCancel = { dragAccumulatorPx = 0f }
                                    )
                                }
                            } else {
                                Modifier
                            }
                        )
                ) {
                    if (!isLandscape) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(38.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.28f))
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 22.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "About this video",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close about",
                                tint = TextSecondary
                            )
                        }
                    }
                }
                HorizontalDivider(color = SubtleDivider)

                if (details != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Text(
                            text = details.title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = 20.sp,
                                lineHeight = 26.sp
                            ),
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Formatters.formatViewCount(details.viewCount)?.let {
                                AboutMetaLine("Views", it.removeSuffix(" views"))
                            }
                            Formatters.formatUploadDate(details.uploadDateText)?.let {
                                AboutMetaLine("Published", it)
                            }
                            if (details.durationSeconds > 0L) {
                                AboutMetaLine("Duration", Formatters.formatDurationSeconds(details.durationSeconds))
                            }
                            if (details.channelName.isNotBlank()) {
                                AboutMetaLine("Channel", details.channelName)
                            }
                            details.category?.takeIf { it.isNotBlank() }?.let {
                                AboutMetaLine("Category", it)
                            }
                            details.license?.takeIf { it.isNotBlank() }?.let {
                                AboutMetaLine("License", it)
                            }
                        }

                        HorizontalDivider(color = SubtleDivider)

                        if (details.descriptionContent.isBlank) {
                            Text(
                                text = "No description provided for this video.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Description",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PlayerLavender,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val annotated = remember(details.descriptionContent) {
                                    RichTextFormatter.buildRichAnnotatedString(details.descriptionContent)
                                }
                                ClickableText(
                                    text = annotated,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = TextPrimary.copy(alpha = 0.88f),
                                        fontSize = 14.5.sp,
                                        lineHeight = 23.sp
                                    ),
                                    onClick = { offset ->
                                        annotated.getStringAnnotations(
                                            tag = RichTextFormatter.TAG_URL,
                                            start = offset,
                                            end = offset
                                        ).firstOrNull()?.let { hit ->
                                            RichTextFormatter.openSafeUrl(context, hit.item)
                                        }
                                    }
                                )
                            }
                        }

                        HorizontalDivider(color = SubtleDivider)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(FloatingSurface)
                                .clickable { onCopyLink(details) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Original video link",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PlayerLavender,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = details.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy original link",
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        }

        if (isLandscape) {
            val width = (configuration.screenWidthDp * 0.44f).coerceIn(320f, 440f).dp
            AnimatedVisibility(
                visible = visible,
                enter = slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(240)) + fadeIn(tween(200)),
                exit = slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(190)) + fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(width)
                    .fillMaxHeight()
            ) {
                sheetContent(Modifier.fillMaxSize())
            }
        } else {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(initialOffsetY = { it / 2 }, animationSpec = tween(240)) + fadeIn(tween(180)),
                exit = slideOutVertically(targetOffsetY = { it / 2 }, animationSpec = tween(190)) + fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(animatedSheetHeight)
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            ) {
                sheetContent(Modifier.fillMaxSize().navigationBarsPadding())
            }
        }
    }
}

@Composable
private fun AboutMetaLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = PlayerLavender,
            modifier = Modifier.width(92.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}
