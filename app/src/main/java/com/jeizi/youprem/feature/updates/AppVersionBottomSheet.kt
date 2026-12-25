package com.jeizi.youprem.feature.updates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.TextMuted
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.core.design.YipyipAppInfo
import com.jeizi.youprem.core.design.YipyipInfoSheetScaffold
import com.jeizi.youprem.core.design.YipyipSheetCard
import com.jeizi.youprem.core.design.YipyipSheetHeader
import com.jeizi.youprem.core.design.YipyipSheetPrimaryButton
import com.jeizi.youprem.core.design.YipyipSheetSecondaryButton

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
        "Video quality auto-recovery and unified Yipyip bottom-sheet design.",
        "Activity-based Discover recommendations inspired by recent watches and searches."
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

@Composable
fun AppVersionBottomSheet(
    installedVersion: InstalledAppVersion,
    updateState: UpdateState,
    onCheckForUpdates: () -> Unit,
    onViewAvailableUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    val isChecking = updateState is UpdateState.Checking
    val isPreviewHost = installedVersion.packageName != YipyipAppInfo.APPLICATION_ID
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
        else -> TextSecondary
    }

    val notes = installedReleaseHighlights(installedVersion.versionName)

    YipyipInfoSheetScaffold(onDismissRequest = onDismiss) {
        YipyipSheetHeader(
            title = "Yipyip Version",
            subtitle = if (isPreviewHost) "Preview environment" else null,
            badgeText = "Yipyip · v${installedVersion.versionName} · Build ${installedVersion.versionCode}"
        )

        // Update status card
        YipyipSheetCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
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
        }

        // What's New for the currently installed version (omitted when unavailable)
        if (notes.isNotEmpty()) {
            YipyipSheetCard(horizontalPadding = 16, verticalPadding = 16) {
                Text(
                    text = "WHAT'S NEW IN v${installedVersion.versionName}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        letterSpacing = 1.3.sp
                    ),
                    color = PlayerLavender,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                androidx.compose.foundation.layout.Column(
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
        } else {
            Text(
                text = "Release notes for this build are unavailable.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Primary action: Check for Updates (or View Available Update)
        YipyipSheetPrimaryButton(
            label = when {
                isChecking -> "Checking..."
                hasUpdateAvailable -> "View Available Update"
                else -> "Check for Updates"
            },
            isLoading = isChecking,
            onClick = {
                if (hasUpdateAvailable) {
                    onDismiss()
                    onViewAvailableUpdate()
                } else {
                    onCheckForUpdates()
                }
            }
        )

        // Unified neutral Done button
        YipyipSheetSecondaryButton(
            label = "Done",
            onClick = onDismiss
        )
    }
}
