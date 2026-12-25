package com.jeizi.youprem.feature.updates

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeizi.youprem.core.design.AccentTint
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.ElevatedSurface
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.TextMuted
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.core.design.YipyipLogo

private val VersionSheetSurface = Color(0xFF101014)

/**
 * Verified highlights for the currently installed Yipyip version only.
 * Never displays upcoming remote release notes as if they belong to this build.
 */
private fun installedReleaseHighlights(versionName: String): List<String> = when (versionName.trim().removePrefix("v")) {
    "1.1.0" -> listOf(
        "Native Android Picture-in-Picture support with manual button and auto-entry.",
        "In-App Updates powered by GitHub Releases with APK integrity and signature checks.",
        "App Version sheet with installed build info, highlights, and update checks.",
        "Search Load More pagination with duplicate protection and inline retry.",
        "Kodok Preview PiP compilation fixes and improved PiP Settings controls."
    )
    "1.0.0" -> listOf(
        "Personalized Discover with Trending Now kiosks and Your Favorites shelves.",
        "Three-step App Onboarding and Personalization 2.0.",
        "Creator Profiles, Following, Pinned Creators, and Library 2.0 playlists.",
        "Search 2.0 with live debounced suggestions and local history.",
        "Player 2.0 with gestures, live frame scrubbing, Mini Cinema Strip, and background audio."
    )
    else -> emptyList()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppVersionBottomSheet(
    installedVersion: InstalledAppVersion,
    updateState: UpdateState,
    onCheckForUpdates: () -> Unit,
    onViewAvailableUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isChecking = updateState is UpdateState.Checking
    val hasUpdateAvailable = updateState is UpdateState.UpdateAvailable ||
        updateState is UpdateState.Downloading ||
        updateState is UpdateState.DownloadFailed ||
        updateState is UpdateState.Downloaded ||
        updateState is UpdateState.ValidationFailed ||
        updateState is UpdateState.ReadyToInstall ||
        updateState is UpdateState.InstallPermissionRequired

    val statusText = when (updateState) {
        UpdateState.Idle -> "Not checked yet"
        UpdateState.Checking -> "Checking for updates..."
        is UpdateState.UpToDate -> "You're up to date"
        is UpdateState.NoPublishedUpdates -> "You're up to date"
        is UpdateState.CheckFailed -> updateState.message
        else -> "New update available"
    }

    val statusAccent = when (updateState) {
        is UpdateState.UpToDate,
        is UpdateState.NoPublishedUpdates,
        is UpdateState.UpdateAvailable,
        is UpdateState.ReadyToInstall -> PlayerLavender
        is UpdateState.CheckFailed -> TextSecondary
        else -> TextSecondary
    }

    val notes = installedReleaseHighlights(installedVersion.versionName)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VersionSheetSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Centered header matching About Yipyip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                YipyipLogo(
                    color = PlayerLavender,
                    contentDescription = "Yipyip",
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Yipyip Version",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 24.sp,
                        letterSpacing = (-0.5).sp
                    ),
                    color = TextPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "v${installedVersion.versionName} · Build ${installedVersion.versionCode}",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                    color = PlayerLavender,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(AccentTint)
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }

            // Update status card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(FloatingSurface)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "UPDATE STATUS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            letterSpacing = 1.3.sp
                        ),
                        color = PlayerLavender,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
                        color = statusAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (isChecking) {
                    Spacer(modifier = Modifier.width(12.dp))
                    CircularProgressIndicator(
                        color = PlayerLavender,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // What's New for the currently installed version (omitted when unavailable)
            if (notes.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(FloatingSurface)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = "WHAT'S NEW IN v${installedVersion.versionName}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            letterSpacing = 1.3.sp
                        ),
                        color = PlayerLavender,
                        fontWeight = FontWeight.Bold
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        notes.forEach { bullet ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "•",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PlayerLavender,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                                Text(
                                    text = bullet,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.sp,
                                        lineHeight = 18.5.sp
                                    ),
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Primary action: Check for Updates (or View Update if already found)
            Button(
                onClick = {
                    if (hasUpdateAvailable) {
                        onDismiss()
                        onViewAvailableUpdate()
                    } else {
                        onCheckForUpdates()
                    }
                },
                enabled = !isChecking,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PlayerLavender,
                    contentColor = AmoledBlack,
                    disabledContainerColor = PlayerLavender.copy(alpha = 0.45f),
                    disabledContentColor = AmoledBlack.copy(alpha = 0.7f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                if (isChecking) {
                    CircularProgressIndicator(
                        color = AmoledBlack,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Checking...",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(
                        text = if (hasUpdateAvailable) "View Available Update" else "Check for Updates",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Secondary action: Close
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElevatedSurface,
                    contentColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = "Close",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = "Yipyip · ${installedVersion.packageName}",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
