package com.jeizi.youprem.feature.youprem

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.ElevatedSurface
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.TextMuted
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.core.design.YipyipLogo

private val PreferencesBentoSurface = Color(0xFF211D29)
private val PreferencesBentoPressed = Color(0xFF2B2536)

/**
 * Personal Yipyip Hub — fourth top-level dock destination rendered as an
 * editorial asymmetric bento dashboard with standalone icons (no icon boxes).
 * Watch History lives inside Library 2.0.
 */
@Composable
fun YourYouPremScreen(
    onOpenYourCreators: () -> Unit,
    onOpenWatchInsights: () -> Unit,
    onOpenPreferences: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLicenses: () -> Unit = {},
    bottomPadding: Dp = 112.dp
) {
    var showAboutSheet by remember { mutableStateOf(false) }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 18.dp,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 1. Brand Header
        item(key = "hub_header") {
            Column(modifier = Modifier.padding(bottom = 4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    YipyipLogo(
                        color = PlayerLavender,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Yipyip",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 13.sp,
                            letterSpacing = 0.2.sp
                        ),
                        color = PlayerLavender,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Your Yipyip.",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 36.sp,
                        lineHeight = 40.sp,
                        letterSpacing = (-1.0).sp
                    ),
                    color = TextPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Your watching world, your way.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
                    color = TextSecondary
                )
            }
        }

        // 2. Featured Personal Space Card
        item(key = "hub_personal_space_card") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(FloatingSurface)
            ) {
                // Subtle cropped decorative brand mark in upper-right corner
                YipyipLogo(
                    color = PlayerLavender.copy(alpha = 0.14f),
                    contentDescription = null,
                    modifier = Modifier
                        .size(138.dp)
                        .align(Alignment.TopEnd)
                        .offset(x = 26.dp, y = (-22).dp)
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "YOUR SPACE",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 11.sp,
                            letterSpacing = 1.6.sp
                        ),
                        color = PlayerLavender,
                        fontWeight = FontWeight.Bold
                    )
                    Column(modifier = Modifier.padding(end = 36.dp)) {
                        Text(
                            text = "Made for your taste.",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = 24.sp,
                                lineHeight = 29.sp,
                                letterSpacing = (-0.5).sp
                            ),
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Your favorite creators, interests, and activity.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp
                            ),
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // 3. Primary Action Bento
        item(key = "hub_primary_section") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "What would you like to do?",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PrimaryBentoCard(
                        icon = Icons.Outlined.Group,
                        iconTint = PlayerLavender,
                        title = "Your Creators",
                        subtitle = "Channels you follow",
                        onClick = onOpenYourCreators,
                        modifier = Modifier.weight(1f)
                    )
                    PrimaryBentoCard(
                        icon = Icons.Outlined.BarChart,
                        iconTint = PlayerLavender,
                        title = "Watch Insights",
                        subtitle = "Your viewing patterns",
                        onClick = onOpenWatchInsights,
                        modifier = Modifier.weight(1f)
                    )
                }

                // 4. Wide Personalization Bento
                PersonalizationBentoCard(
                    onClick = onOpenPreferences
                )
            }
        }

        // 5. Secondary Bento
        item(key = "hub_more_section") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "More from Yipyip",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CompactBentoCard(
                        icon = Icons.Outlined.Settings,
                        title = "App Settings",
                        onClick = onOpenAppSettings,
                        modifier = Modifier.weight(1f)
                    )
                    CompactBentoCard(
                        icon = Icons.Outlined.Info,
                        title = "About Yipyip",
                        onClick = { showAboutSheet = true },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showAboutSheet) {
        AboutYipyipBottomSheet(
            onOpenLicenses = onOpenLicenses,
            onDismiss = { showAboutSheet = false }
        )
    }
}

@Composable
private fun PrimaryBentoCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(140),
        label = "primaryBentoScale"
    )

    Column(
        modifier = modifier
            .height(168.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(28.dp))
            .background(if (pressed) ElevatedSurface else FloatingSurface)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = iconTint,
            modifier = Modifier.size(30.dp)
        )
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.5.sp,
                    letterSpacing = (-0.2).sp
                ),
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PersonalizationBentoCard(
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = tween(140),
        label = "preferencesBentoScale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(108.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(28.dp))
            .background(if (pressed) PreferencesBentoPressed else PreferencesBentoSurface)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Tune,
            contentDescription = "Personalize your Yipyip",
            tint = PlayerLavender,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.width(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Personalize your Yipyip",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.5.sp,
                    letterSpacing = (-0.2).sp
                ),
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "Edit interests and followed creators",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun CompactBentoCard(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(140),
        label = "compactBentoScale"
    )

    Column(
        modifier = modifier
            .height(124.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(26.dp))
            .background(if (pressed) ElevatedSurface else FloatingSurface)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = TextPrimary,
            modifier = Modifier.size(26.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 15.5.sp,
                letterSpacing = (-0.2).sp
            ),
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
