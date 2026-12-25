package com.jeizi.youprem.feature.youprem

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jeizi.youprem.core.design.AccentTint
import com.jeizi.youprem.core.design.AmoledBlack
import com.jeizi.youprem.core.design.BorderSubtle
import com.jeizi.youprem.core.design.ElevatedSurface
import com.jeizi.youprem.core.design.FloatingSurface
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.SheetSurface
import com.jeizi.youprem.core.design.TextMuted
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import com.jeizi.youprem.core.design.YipyipAppInfo
import com.jeizi.youprem.core.design.YipyipLogo
import com.jeizi.youprem.data.local.PlaybackPreferencesStore
import com.jeizi.youprem.data.local.SearchHistoryStore
import com.jeizi.youprem.data.local.WatchHistoryStore
import com.jeizi.youprem.feature.updates.AppVersionBottomSheet
import com.jeizi.youprem.feature.updates.InstalledAppVersion
import com.jeizi.youprem.feature.updates.UpdateState

private val DestructiveActionColor = Color(0xFFFF6B7A)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSettingsScreen(
    watchHistoryStore: WatchHistoryStore?,
    searchHistoryStore: SearchHistoryStore?,
    playbackPreferencesStore: PlaybackPreferencesStore? = null,
    isPipSupported: Boolean = false,
    isPipDeviceFeaturePresent: Boolean = true,
    isSystemPipPermissionAllowed: Boolean = true,
    onManagePipPermission: () -> Unit = {},
    installedVersion: InstalledAppVersion = InstalledAppVersion(
        versionName = YipyipAppInfo.VERSION_NAME,
        versionCode = YipyipAppInfo.VERSION_CODE.toLong(),
        packageName = YipyipAppInfo.APPLICATION_ID,
        isDebugSigned = false
    ),
    updateState: UpdateState = UpdateState.Idle,
    isUpdateSheetVisible: Boolean = false,
    onCheckForUpdates: () -> Unit = {},
    onViewAvailableUpdate: () -> Unit = {},
    onOpenPlayerGuide: () -> Unit = {},
    onOpenExploreYipyip: () -> Unit = {},
    onReplayIntro: () -> Unit = {},
    onBack: () -> Unit,
    bottomPadding: Dp = 36.dp
) {
    val backgroundPlaybackEnabled by (playbackPreferencesStore?.backgroundPlaybackEnabled
        ?: remember { kotlinx.coroutines.flow.MutableStateFlow(true) })
        .collectAsStateWithLifecycle()
    val pipEnabled by (playbackPreferencesStore?.pipEnabled
        ?: remember { kotlinx.coroutines.flow.MutableStateFlow(true) })
        .collectAsStateWithLifecycle()

    var confirmClearWatchHistory by remember { mutableStateOf(false) }
    var confirmClearSearchHistory by remember { mutableStateOf(false) }
    var showAppVersionSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        SettingsBackHeader(onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "App Settings",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 34.sp,
                        letterSpacing = (-0.9).sp
                    ),
                    color = TextPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Manage your playback and local data.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            // A. PLAYBACK
            item {
                SettingsSectionHeader("PLAYBACK", topPadding = 12.dp)
            }

            if (playbackPreferencesStore != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(FloatingSurface)
                            .clickable {
                                playbackPreferencesStore.setBackgroundPlaybackEnabled(!backgroundPlaybackEnabled)
                            }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Headphones,
                            contentDescription = "Background Playback",
                            tint = PlayerLavender,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Background Playback",
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Continue listening outside Yipyip",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = backgroundPlaybackEnabled,
                            onCheckedChange = { playbackPreferencesStore.setBackgroundPlaybackEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = AmoledBlack,
                                checkedTrackColor = PlayerLavender,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = SheetSurface
                            )
                        )
                    }
                }

                item {
                    val pipSubtitle = when {
                        !isPipDeviceFeaturePresent -> "Picture-in-Picture is not supported on this device."
                        !isPipSupported -> "Available in the installed Yipyip app."
                        !isSystemPipPermissionAllowed -> "Allow PiP in Android Settings to use floating video."
                        else -> "Keep videos in a floating window."
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(FloatingSurface)
                            .clickable(enabled = isPipSupported) {
                                playbackPreferencesStore.setPipEnabled(!pipEnabled)
                            }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PictureInPictureAlt,
                            contentDescription = "Picture-in-Picture",
                            tint = if (isPipSupported) PlayerLavender else TextMuted,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Picture-in-Picture",
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                                color = if (isPipSupported) TextPrimary else TextSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = pipSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isPipSupported) TextSecondary else TextMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = isPipSupported && pipEnabled,
                            enabled = isPipSupported,
                            onCheckedChange = { playbackPreferencesStore.setPipEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = AmoledBlack,
                                checkedTrackColor = PlayerLavender,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = SheetSurface,
                                disabledCheckedThumbColor = TextMuted,
                                disabledCheckedTrackColor = SheetSurface,
                                disabledUncheckedThumbColor = TextMuted,
                                disabledUncheckedTrackColor = SheetSurface
                            )
                        )
                    }
                }

                item {
                    val manageSubtitle = when {
                        !isPipDeviceFeaturePresent -> "Picture-in-Picture is not supported on this device."
                        !isPipSupported -> "Available in the installed Yipyip app."
                        !isSystemPipPermissionAllowed -> "System PiP access is currently off · tap to allow"
                        else -> "Manage Android Picture-in-Picture access"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(FloatingSurface)
                            .clickable(enabled = isPipSupported, onClick = onManagePipPermission)
                            .padding(horizontal = 18.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PictureInPictureAlt,
                            contentDescription = "Manage PiP Permission",
                            tint = if (isPipSupported) PlayerLavender else TextMuted,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Manage PiP Permission",
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                                color = if (isPipSupported) TextPrimary else TextSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = manageSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isPipSupported) TextSecondary else TextMuted
                            )
                        }
                        if (isPipSupported) {
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // APP UPDATES
            item {
                SettingsSectionHeader("APP UPDATES", topPadding = 14.dp)
            }

            item {
                val updateSubtitle = when (updateState) {
                    UpdateState.Idle -> "Get the latest version from GitHub"
                    UpdateState.Checking -> "Checking GitHub Releases..."
                    is UpdateState.UpToDate -> "You're on the latest version"
                    is UpdateState.NoPublishedUpdates -> "No published updates available"
                    is UpdateState.CheckFailed -> updateState.message
                    is UpdateState.UpdateAvailable -> "Update available: ${updateState.release.version}"
                    is UpdateState.Downloading -> "Downloading update..."
                    is UpdateState.DownloadFailed -> "Download failed · tap to retry"
                    is UpdateState.Downloaded -> "Verifying update..."
                    is UpdateState.ValidationFailed -> updateState.message
                    is UpdateState.ReadyToInstall -> "Ready to install ${updateState.release.version}"
                    is UpdateState.InstallPermissionRequired -> "Permission needed to install update"
                }
                SettingsRowItem(
                    icon = Icons.Outlined.Refresh,
                    title = "Check for Updates",
                    subtitle = updateSubtitle,
                    onClick = onCheckForUpdates
                )
            }

            item {
                SettingsRowItem(
                    icon = Icons.Outlined.Info,
                    title = "Current Version",
                    subtitle = "Yipyip v${installedVersion.versionName}",
                    onClick = { showAppVersionSheet = true }
                )
            }

            // B. HELP & GUIDES
            item {
                SettingsSectionHeader("HELP & GUIDES", topPadding = 14.dp)
            }

            item {
                SettingsRowItem(
                    icon = Icons.Outlined.PlayCircle,
                    title = "Player Guide",
                    subtitle = "Playback controls and gestures",
                    onClick = onOpenPlayerGuide
                )
            }

            item {
                SettingsRowItem(
                    icon = Icons.Outlined.Explore,
                    title = "Explore Yipyip",
                    subtitle = "Learn how to use the app",
                    onClick = onOpenExploreYipyip
                )
            }

            item {
                SettingsRowItem(
                    icon = Icons.Outlined.Replay,
                    title = "Replay App Introduction",
                    subtitle = "Watch the Yipyip welcome tour again",
                    onClick = onReplayIntro
                )
            }

            // C. PRIVACY & LOCAL DATA
            item {
                SettingsSectionHeader("PRIVACY & LOCAL DATA", topPadding = 14.dp)
            }

            if (watchHistoryStore != null) {
                item {
                    SettingsRowItem(
                        icon = Icons.Outlined.History,
                        title = "Clear Watch History",
                        subtitle = "Remove locally watched video records",
                        onClick = { confirmClearWatchHistory = true }
                    )
                }
            }

            if (searchHistoryStore != null) {
                item {
                    SettingsRowItem(
                        icon = Icons.Outlined.DeleteOutline,
                        title = "Clear Search History",
                        subtitle = "Remove your recent searches",
                        onClick = { confirmClearSearchHistory = true }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Yipyip · v${installedVersion.versionName}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showAppVersionSheet && !isUpdateSheetVisible) {
        AppVersionBottomSheet(
            installedVersion = installedVersion,
            updateState = updateState,
            onCheckForUpdates = onCheckForUpdates,
            onViewAvailableUpdate = {
                showAppVersionSheet = false
                onViewAvailableUpdate()
            },
            onDismiss = { showAppVersionSheet = false }
        )
    }

    if (confirmClearWatchHistory) {
        DestructiveConfirmSheet(
            title = "Clear Watch History?",
            description = "This removes your local watch history. Your playlists and followed creators will not be affected.",
            confirmLabel = "Clear History",
            onConfirm = {
                watchHistoryStore?.clearAll()
                confirmClearWatchHistory = false
            },
            onDismiss = { confirmClearWatchHistory = false }
        )
    }

    if (confirmClearSearchHistory) {
        DestructiveConfirmSheet(
            title = "Clear Search History?",
            description = "This removes your recent search queries. Your watch history, playlists, and followed creators will not be affected.",
            confirmLabel = "Clear History",
            onConfirm = {
                searchHistoryStore?.clearAll()
                confirmClearSearchHistory = false
            },
            onDismiss = { confirmClearSearchHistory = false }
        )
    }
}

/**
 * Mochy-inspired About Yipyip Modal Bottom Sheet displayed directly over Yipyip Hub.
 * Does not navigate to a separate About page or interrupt active playback.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutYipyipBottomSheet(
    onOpenLicenses: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun openRepository() {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(YipyipAppInfo.REPOSITORY_URL))
            context.startActivity(intent)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF101014),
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
            // Centered Brand Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                YipyipLogo(
                    color = PlayerLavender,
                    contentDescription = "Yipyip",
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "About Yipyip",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 24.sp,
                        letterSpacing = (-0.5).sp
                    ),
                    color = TextPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Watch your way.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PlayerLavender,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Yipyip · Version ${YipyipAppInfo.VERSION_NAME}",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    color = PlayerLavender,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(AccentTint)
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }

            // Short Application Description
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(FloatingSurface)
                    .padding(16.dp)
            ) {
                Text(
                    text = "A personalized, local-first video experience built around the creators and content you love.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp
                    ),
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Developer Credit
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(FloatingSurface)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Text(
                    text = "DEVELOPED BY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        letterSpacing = 1.3.sp
                    ),
                    color = PlayerLavender,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Jeizi Productions",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.5.sp),
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Yipyip on GitHub
            SettingsRowItem(
                icon = Icons.Outlined.OpenInNew,
                title = "Yipyip on GitHub",
                subtitle = "Explore the project repository",
                onClick = ::openRepository
            )

            // Mochy Music Inspiration Credit
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(FloatingSurface)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FavoriteBorder,
                        contentDescription = null,
                        tint = PlayerLavender,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "INSPIRED BY",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            letterSpacing = 1.3.sp
                        ),
                        color = PlayerLavender,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Mochy Music",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Mochy Music's design and user experience helped inspire the creation of Yipyip. Made with appreciation for its creators.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = TextSecondary
                )
            }

            // Open-Source Licenses
            SettingsRowItem(
                icon = Icons.Outlined.Code,
                title = "Open-Source Licenses",
                subtitle = "Libraries and acknowledgments",
                onClick = {
                    onDismiss()
                    onOpenLicenses()
                }
            )

            // Disclaimer
            Text(
                text = "Yipyip is an independent application and is not affiliated with YouTube, Google, or Mochy Music.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 17.sp),
                color = TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )

            // Neutral elevated Done button
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElevatedSurface,
                    contentColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private data class OpenSourceLibraryEntry(
    val name: String,
    val version: String,
    val license: String,
    val copyright: String,
    val note: String? = null
)

private val VERIFIED_OPEN_SOURCE_LIBRARIES = listOf(
    OpenSourceLibraryEntry(
        name = "NewPipeExtractor",
        version = "v0.27.2",
        license = "GPL-3.0-or-later",
        copyright = "© TeamNewPipe",
        note = "Yipyip is an open-source project built with NewPipeExtractor, licensed under GPL-3.0-or-later. Explore the project's source code and licensing information on GitHub."
    ),
    OpenSourceLibraryEntry(
        name = "AndroidX Media3",
        version = "1.7.1",
        license = "Apache-2.0",
        copyright = "© The Android Open Source Project"
    ),
    OpenSourceLibraryEntry(
        name = "Jetpack Compose & Material 3",
        version = "BOM 2025.05.00 / M3 1.3.2",
        license = "Apache-2.0",
        copyright = "© The Android Open Source Project"
    ),
    OpenSourceLibraryEntry(
        name = "OkHttp",
        version = "4.12.0",
        license = "Apache-2.0",
        copyright = "© Square, Inc."
    ),
    OpenSourceLibraryEntry(
        name = "Coil",
        version = "3.3.0",
        license = "Apache-2.0",
        copyright = "© Coil Contributors"
    ),
    OpenSourceLibraryEntry(
        name = "Kotlin Coroutines",
        version = "1.10.2",
        license = "Apache-2.0",
        copyright = "© JetBrains s.r.o."
    ),
    OpenSourceLibraryEntry(
        name = "Inter Font Family",
        version = "v4.1",
        license = "SIL Open Font License 1.1",
        copyright = "© Rasmus Andersson"
    )
)

@Composable
fun OpenSourceLicensesScreen(
    onBack: () -> Unit,
    bottomPadding: Dp = 36.dp
) {
    val context = LocalContext.current
    fun openRepository() {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(YipyipAppInfo.REPOSITORY_URL))
            context.startActivity(intent)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        SettingsBackHeader(onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Open-Source Licenses",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 30.sp,
                        letterSpacing = (-0.7).sp
                    ),
                    color = TextPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Third-party libraries and assets bundled in Yipyip.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            items(VERIFIED_OPEN_SOURCE_LIBRARIES, key = { it.name }) { lib ->
                if (lib.name == "NewPipeExtractor") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF211B2D))
                            .border(1.dp, Color(0xFF5E4C83), RoundedCornerShape(20.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Code,
                                    contentDescription = null,
                                    tint = PlayerLavender,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "CORE TECHNOLOGY",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.5.sp,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = PlayerLavender,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = lib.license,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = PlayerLavender,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(AccentTint)
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = lib.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${lib.version} · ${lib.copyright}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Text(
                            text = "NewPipeExtractor powers Yipyip's video discovery and stream extraction capabilities, helping make independent video browsing and playback possible. Actual media playback is handled by AndroidX Media3 ExoPlayer.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            ),
                            color = Color(0xFFC6BED2)
                        )
                        Text(
                            text = "Special thanks to TeamNewPipe and its contributors for developing and maintaining this open-source project.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp
                            ),
                            color = TextSecondary
                        )
                        if (!lib.note.isNullOrBlank()) {
                            Text(
                                text = lib.note,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    lineHeight = 17.5.sp
                                ),
                                color = TextMuted
                            )
                        }
                        Text(
                            text = "View source on GitHub",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                            color = PlayerLavender,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = ::openRepository)
                                .padding(vertical = 4.dp)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(FloatingSurface)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = lib.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = lib.license,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = PlayerLavender,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(AccentTint)
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = "${lib.version} · ${lib.copyright}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        if (!lib.note.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = lib.note,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                color = TextMuted
                            )
                        }
                    }
                }
            }

            item(key = "acknowledgments_section") {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "ACKNOWLEDGMENTS",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 11.sp,
                        letterSpacing = 1.3.sp
                    ),
                    color = PlayerLavender,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF211B2D))
                        .border(1.dp, Color(0xFF5E4C83), RoundedCornerShape(20.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FavoriteBorder,
                            contentDescription = null,
                            tint = PlayerLavender,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "DESIGN INSPIRATION",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                letterSpacing = 1.2.sp
                            ),
                            color = PlayerLavender,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Mochy Music",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Mochy Music's design and user experience inspired the creation of Yipyip.\n\nSpecial thanks to its creators for inspiring a more personal and enjoyable way to experience media.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        ),
                        color = Color(0xFFC6BED2)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Independent projects. No affiliation or endorsement.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = TextMuted
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DestructiveConfirmSheet(
    title: String,
    description: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SheetSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Cancel", color = TextSecondary, fontWeight = FontWeight.Medium)
                }
                Button(
                    onClick = onConfirm,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DestructiveActionColor,
                        contentColor = AmoledBlack
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(confirmLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String, topPadding: Dp = 0.dp) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, letterSpacing = 1.3.sp),
        color = PlayerLavender,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = topPadding)
    )
}

@Composable
private fun SettingsBackHeader(onBack: () -> Unit) {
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
}

@Composable
private fun SettingsRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(FloatingSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = PlayerLavender,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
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
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun AboutLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold
        )
    }
}
