package com.jeizi.youprem.feature.watch

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.jeizi.youprem.core.design.AccentTint
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.RichTextFormatter
import com.jeizi.youprem.core.design.ScrimDark
import com.jeizi.youprem.core.design.SheetSurface
import com.jeizi.youprem.core.design.SubtleDivider
import com.jeizi.youprem.core.design.TextMuted
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.model.CommentItem
import java.util.Locale

@Composable
fun WatchCommentsPreview(
    commentsState: CommentsUiState,
    onOpenComments: () -> Unit,
    modifier: Modifier = Modifier
) {
    val countLabel = if (commentsState.totalCount >= 0) {
        formatCompactCount(commentsState.totalCount)
    } else null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(FloatingSurface)
            .clickable(onClick = onOpenComments)
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Comments",
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            if (countLabel != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = if (commentsState.isDisabled) "Disabled" else "View all",
                style = MaterialTheme.typography.labelMedium,
                color = if (commentsState.isDisabled) TextMuted else PlayerLavender,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        when {
            commentsState.isLoading -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = PlayerLavender,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Loading comments...",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            commentsState.isDisabled -> {
                Text(
                    text = "Comments are turned off for this video.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
            commentsState.comments.isNotEmpty() -> {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    commentsState.comments.take(2).forEach { comment ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CommentAvatar(
                                url = comment.authorAvatarUrl,
                                name = comment.authorName,
                                sizeDp = 28
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = comment.authorName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = RichTextFormatter.toPlainFormattedText(comment.content),
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                    color = TextPrimary.copy(alpha = 0.9f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            commentsState.errorMessage != null -> {
                Text(
                    text = "Tap to load comments",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            else -> {
                Text(
                    text = if (commentsState.hasLoaded) "No comments yet." else "Tap to read comments",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
fun WatchCommentsSheet(
    visible: Boolean,
    commentsState: CommentsUiState,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onToggleReplies: (CommentItem) -> Unit,
    onLoadMoreReplies: (CommentItem) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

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

        val panelBody: @Composable (Modifier) -> Unit = { surfaceModifier ->
            Column(
                modifier = surfaceModifier
                    .background(SheetSurface)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                if (!isLandscape) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(38.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.24f))
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 22.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Comments",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    if (commentsState.totalCount >= 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatCompactCount(commentsState.totalCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = onRefresh,
                        enabled = !commentsState.isLoading && !commentsState.isRefreshing
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh comments",
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close comments",
                            tint = TextSecondary
                        )
                    }
                }
                HorizontalDivider(color = SubtleDivider)

                when {
                    commentsState.isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = PlayerLavender,
                                strokeWidth = 2.5.dp
                            )
                        }
                    }

                    commentsState.isDisabled -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Comments are disabled for this video.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }

                    commentsState.comments.isEmpty() && commentsState.errorMessage != null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = commentsState.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = onRefresh,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PlayerLavender,
                                    contentColor = AmoledBlack
                                )
                            ) {
                                Text("Retry", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    commentsState.comments.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No comments found.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            if (commentsState.isRefreshing) {
                                item(key = "refreshing") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            color = PlayerLavender,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            items(
                                items = commentsState.comments,
                                key = { it.id }
                            ) { comment ->
                                val replyState = commentsState.repliesByCommentId[comment.id]
                                CommentItemRow(
                                    comment = comment,
                                    replyState = replyState,
                                    onToggleReplies = { onToggleReplies(comment) },
                                    onLoadMoreReplies = { onLoadMoreReplies(comment) }
                                )
                                HorizontalDivider(
                                    color = SubtleDivider,
                                    modifier = Modifier.padding(start = 72.dp, end = 20.dp)
                                )
                            }

                            if (commentsState.nextPage != null) {
                                item(key = "load_more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (commentsState.isLoadingMore) {
                                            CircularProgressIndicator(
                                                color = PlayerLavender,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        } else {
                                            TextButton(onClick = onLoadMore) {
                                                Text(
                                                    text = "Load more comments",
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
                panelBody(Modifier.fillMaxSize())
            }
        } else {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(initialOffsetY = { it / 2 }, animationSpec = tween(260)) + fadeIn(tween(200)),
                exit = slideOutVertically(targetOffsetY = { it / 2 }, animationSpec = tween(200)) + fadeOut(tween(160)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height((configuration.screenHeightDp * 0.78f).dp)
                    .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
            ) {
                panelBody(Modifier.fillMaxSize().navigationBarsPadding())
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
fun CommentItemRow(
    comment: CommentItem,
    replyState: RepliesUiState? = null,
    onToggleReplies: (() -> Unit)? = null,
    onLoadMoreReplies: (() -> Unit)? = null,
    isReply: Boolean = false
) {
    val context = LocalContext.current
    val annotated = remember(comment.content) {
        RichTextFormatter.buildRichAnnotatedString(comment.content)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(180))
            .padding(
                start = if (isReply) 60.dp else 20.dp,
                end = 20.dp,
                top = if (isReply) 10.dp else 14.dp,
                bottom = 12.dp
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            CommentAvatar(
                url = comment.authorAvatarUrl,
                name = comment.authorName,
                sizeDp = if (isReply) 28 else 38
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = comment.authorName,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!comment.publishedText.isNullOrBlank()) {
                        Text(
                            text = comment.publishedText,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = TextMuted,
                            maxLines = 1
                        )
                    }
                    if (comment.isPinned) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = "Pinned",
                            tint = PlayerLavender,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(5.dp))

                ClickableText(
                    text = annotated,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = TextPrimary.copy(alpha = 0.94f),
                        lineHeight = 21.sp,
                        fontSize = 14.sp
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

                val likesLabel = comment.likeCountText?.takeIf { it.isNotBlank() }
                    ?: if (comment.likeCount > 0) formatCompactCount(comment.likeCount) else null
                val hasReplies = !isReply && comment.repliesPage != null && comment.replyCount > 0

                if (likesLabel != null || comment.isHeartedByCreator || hasReplies) {
                    Spacer(modifier = Modifier.height(9.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (likesLabel != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ThumbUp,
                                    contentDescription = "Likes",
                                    tint = TextMuted,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = likesLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                        }

                        if (comment.isHeartedByCreator) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = "Hearted by creator",
                                tint = PlayerLavender,
                                modifier = Modifier.size(14.dp)
                            )
                        }

                        if (hasReplies && onToggleReplies != null) {
                            val expanded = replyState?.isExpanded == true
                            val label = when {
                                expanded -> "Hide replies"
                                comment.replyCount == 1 -> "View 1 reply"
                                else -> "View ${formatCompactCount(comment.replyCount)} replies"
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = PlayerLavender,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onToggleReplies)
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        if (!isReply && replyState != null && replyState.isExpanded) {
            Spacer(modifier = Modifier.height(6.dp))
            when {
                replyState.isLoading -> {
                    Row(
                        modifier = Modifier.padding(start = 60.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = PlayerLavender,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Loading replies...",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                replyState.errorMessage != null && replyState.replies.isEmpty() -> {
                    Text(
                        text = replyState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(start = 60.dp, top = 4.dp)
                    )
                }
                else -> {
                    replyState.replies.forEach { reply ->
                        CommentItemRow(comment = reply, isReply = true)
                    }
                    if (replyState.nextPage != null && onLoadMoreReplies != null) {
                        Box(modifier = Modifier.padding(start = 60.dp, top = 4.dp)) {
                            if (replyState.isLoadingMore) {
                                CircularProgressIndicator(
                                    color = PlayerLavender,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Text(
                                    text = "More replies",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PlayerLavender,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clickable(onClick = onLoadMoreReplies)
                                        .padding(vertical = 4.dp)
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
private fun CommentAvatar(
    url: String?,
    name: String,
    sizeDp: Int
) {
    if (!url.isNullOrBlank()) {
        AsyncImage(
            model = url,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(FloatingSurface)
        )
    } else {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(AccentTint),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = name.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                style = MaterialTheme.typography.bodySmall,
                color = PlayerLavender,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun formatCompactCount(count: Int): String {
    return when {
        count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
        count >= 1_000 -> String.format(Locale.US, "%.1fK", count / 1_000.0)
        else -> count.toString()
    }
}
