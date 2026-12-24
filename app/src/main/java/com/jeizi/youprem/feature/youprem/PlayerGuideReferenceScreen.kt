package com.jeizi.youprem.feature.youprem

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jeizi.youprem.core.design.AccentTint
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.SheetSurface
import com.jeizi.youprem.core.design.TextMuted
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.data.local.PlayerGuidePreferencesStore

/**
 * Dedicated standalone Player Guide reference screen accessible from App Settings.
 * Does NOT replace the three-slide fullscreen tutorial overlay.
 */
@Composable
fun PlayerGuideReferenceScreen(
    onBack: () -> Unit,
    bottomPadding: Dp = 36.dp
) {
    val context = LocalContext.current
    val guideStore = remember(context) { PlayerGuidePreferencesStore(context) }
    val guidePrefs by guideStore.preferences.collectAsStateWithLifecycle()

    // Reduced-motion flag preserved for future animated callouts; diagrams remain calm and instant.
    val reducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    var expandedSection by remember { mutableStateOf("basic") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(FloatingSurface)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Player Guide",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 34.sp,
                        letterSpacing = (-0.9).sp
                    ),
                    color = TextPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Everything you need to control your viewing experience.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            // A. Basic Playback
            item {
                ExpandableGuideCard(
                    icon = Icons.Outlined.PlayCircle,
                    title = "Basic Playback",
                    subtitle = "Tap, skip, scrub, and switch fullscreen",
                    expanded = expandedSection == "basic",
                    onToggle = {
                        expandedSection = if (expandedSection == "basic") "" else "basic"
                    }
                ) {
                    GuideBulletRow("Single tap", "Show or hide playback controls.")
                    GuideBulletRow("Play / Pause", "Tap the center button to pause or resume.")
                    GuideBulletRow("Double-tap left", "Rewind 10 seconds.")
                    GuideBulletRow("Double-tap right", "Forward 10 seconds.")
                    GuideBulletRow("Timeline scrubbing", "Drag the progress bar to jump to any moment.")
                    GuideBulletRow("Fullscreen mode", "Tap the bottom-right icon to watch in landscape.")
                }
            }

            // B. Advanced Gestures
            item {
                ExpandableGuideCard(
                    icon = Icons.Outlined.TouchApp,
                    title = "Advanced Gestures",
                    subtitle = "Swipe and hold gestures in fullscreen",
                    expanded = expandedSection == "gestures",
                    onToggle = {
                        expandedSection = if (expandedSection == "gestures") "" else "gestures"
                    }
                ) {
                    if (!reducedMotion || true) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MiniGestureTag(Icons.Outlined.BrightnessHigh, "Left · Brightness", Modifier.weight(1f))
                            MiniGestureTag(Icons.AutoMirrored.Filled.VolumeUp, "Right · Volume", Modifier.weight(1f))
                        }
                    }
                    GuideBulletRow("Brightness swipe", "Swipe vertically on the left side in landscape fullscreen.")
                    GuideBulletRow("Volume swipe", "Swipe vertically on the right side in landscape fullscreen.")
                    GuideBulletRow("Temporary 2×", "Press and hold the video without moving first.")
                    GuideBulletRow("Pin 2× speed", "Long-press, then drag downward to keep 2× active.")
                    GuideBulletRow("Precise seeking", "Long-press, then drag left or right to fine-tune timestamp.")
                    GuideBulletRow("Live frame scrubbing", "Preview frames update near your target while dragging.")
                }
            }

            // C. Fullscreen Controls
            item {
                ExpandableGuideCard(
                    icon = Icons.Outlined.Tune,
                    title = "Fullscreen Controls",
                    subtitle = "Lock, resize, settings, and Up Next",
                    expanded = expandedSection == "controls",
                    onToggle = {
                        expandedSection = if (expandedSection == "controls") "" else "controls"
                    }
                ) {
                    GuideBulletRow("Lock", "Prevents accidental touches; long-press the pill to unlock.")
                    GuideBulletRow("Fit / Fill / Zoom", "Cycles video scaling to match your screen.")
                    GuideBulletRow("Playback Settings", "Single hub for Quality, Audio, Subtitles, and Speed.")
                    GuideBulletRow("Quality selection", "Switch between available extracted stream resolutions.")
                    GuideBulletRow("Audio tracks", "Choose Original or available dubbed audio tracks.")
                    GuideBulletRow("Subtitles", "Turn captions off or pick available/auto tracks.")
                    GuideBulletRow("Playback speed", "Pick speeds from 0.5× up to 2.0×.")
                    GuideBulletRow("Up Next drawer", "Tap the right-edge chevron to browse related videos.")
                    GuideBulletRow("Help (?) button", "Upper-right button reopens the quick 3-slide tutorial.")
                }
            }

            // D. Portrait vs Fullscreen
            item {
                ExpandableGuideCard(
                    icon = Icons.Outlined.AspectRatio,
                    title = "Portrait vs Fullscreen",
                    subtitle = "How controls adapt to orientation",
                    expanded = expandedSection == "orientation",
                    onToggle = {
                        expandedSection = if (expandedSection == "orientation") "" else "orientation"
                    }
                ) {
                    GuideBulletRow("Portrait Watch Page", "Minimal Back, Settings, Play/Pause, compact timeline, and Fullscreen.")
                    GuideBulletRow("Portrait gestures", "Single tap and double-tap ±10s seek keep page scrolling smooth.")
                    GuideBulletRow("Landscape fullscreen", "Unlocks Brightness/Volume swipes, Hold-to-Seek, Lock, Fit, and Up Next.")
                }
            }

            // Tutorial Preferences
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "TUTORIAL PREFERENCES",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, letterSpacing = 1.3.sp),
                    color = PlayerLavender,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(FloatingSurface)
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { guideStore.commitDismissal(!guidePrefs.repeatEnabled) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Show guide every time I enter fullscreen",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Leave off for uninterrupted viewing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = guidePrefs.repeatEnabled,
                            onCheckedChange = { guideStore.commitDismissal(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = AmoledBlack,
                                checkedTrackColor = PlayerLavender,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = SheetSurface
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Tap the ? icon in the fullscreen player to open the quick tutorial anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniGestureTag(icon: ImageVector, label: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(AccentTint)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = PlayerLavender, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = PlayerLavender,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
internal fun ExpandableGuideCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(FloatingSurface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 18.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = PlayerLavender,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.5.sp),
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = TextMuted,
                modifier = Modifier.size(22.dp)
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
internal fun GuideBulletRow(label: String, description: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
            color = PlayerLavender,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
            color = TextSecondary
        )
    }
}
