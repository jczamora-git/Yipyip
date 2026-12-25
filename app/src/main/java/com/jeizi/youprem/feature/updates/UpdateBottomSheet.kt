package com.jeizi.youprem.feature.updates

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import java.util.Locale

private val UpdateSheetSurface = Color(0xFF101014)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateBottomSheet(
    state: UpdateState,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onRetryDownload: () -> Unit,
    onInstall: () -> Unit,
    onOpenInstallSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun openReleasePage(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = UpdateSheetSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (state) {
                is UpdateState.UpdateAvailable -> {
                    UpdateHeader(
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                tint = PlayerLavender,
                                modifier = Modifier.size(40.dp)
                            )
                        },
                        title = "Update Available",
                        subtitle = "A fresh Yipyip experience is ready."
                    )

                    VersionComparisonCard(
                        currentVersion = state.currentVersion,
                        availableVersion = state.release.version.toString()
                    )

                    ReleaseNotesCard(
                        body = state.release.body,
                        sizeBytes = state.release.asset?.sizeBytes ?: -1L
                    )

                    if (state.isDebugBuild) {
                        InfoNoteCard(
                            text = "You're running a development build. Official release APKs signed with a different key cannot replace it in-place."
                        )
                    }

                    if (state.release.asset != null) {
                        PrimaryActionButton(
                            label = "Download Update",
                            onClick = onDownload
                        )
                        SecondaryActionButton(
                            label = "Not Now",
                            onClick = onDismiss
                        )
                        TertiaryLinkButton(
                            label = "View on GitHub",
                            onClick = { openReleasePage(state.release.htmlUrl) }
                        )
                    } else {
                        InfoNoteCard(
                            text = "No compatible release APK asset was attached to this release."
                        )
                        PrimaryActionButton(
                            label = "View on GitHub",
                            onClick = { openReleasePage(state.release.htmlUrl) }
                        )
                        SecondaryActionButton(
                            label = "Not Now",
                            onClick = onDismiss
                        )
                    }
                }

                is UpdateState.Downloading -> {
                    UpdateHeader(
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                tint = PlayerLavender,
                                modifier = Modifier.size(40.dp)
                            )
                        },
                        title = "Downloading Update",
                        subtitle = "${state.release.version} from GitHub Releases"
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(FloatingSurface)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (state.totalBytes > 0L) {
                            LinearProgressIndicator(
                                progress = { state.progressFraction },
                                color = PlayerLavender,
                                trackColor = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${(state.progressFraction * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PlayerLavender,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${formatMegabytes(state.bytesDownloaded)} / ${formatMegabytes(state.totalBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        } else {
                            LinearProgressIndicator(
                                color = PlayerLavender,
                                trackColor = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                            Text(
                                text = formatMegabytes(state.bytesDownloaded),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    SecondaryActionButton(
                        label = "Cancel",
                        onClick = onCancelDownload
                    )
                }

                is UpdateState.Downloaded -> {
                    UpdateHeader(
                        icon = {
                            CircularProgressIndicator(
                                color = PlayerLavender,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(34.dp)
                            )
                        },
                        title = "Verifying Update",
                        subtitle = "Checking APK integrity and signature..."
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                is UpdateState.DownloadFailed -> {
                    UpdateHeader(
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = PlayerLavender,
                                modifier = Modifier.size(40.dp)
                            )
                        },
                        title = "Download Failed",
                        subtitle = state.message
                    )

                    PrimaryActionButton(
                        label = "Retry",
                        onClick = onRetryDownload
                    )
                    SecondaryActionButton(
                        label = "Not Now",
                        onClick = onDismiss
                    )
                    TertiaryLinkButton(
                        label = "View on GitHub",
                        onClick = { openReleasePage(state.release.htmlUrl) }
                    )
                }

                is UpdateState.ValidationFailed -> {
                    UpdateHeader(
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.Security,
                                contentDescription = null,
                                tint = PlayerLavender,
                                modifier = Modifier.size(40.dp)
                            )
                        },
                        title = if (state.isSignatureMismatch) "Cannot Replace Build" else "Verification Failed",
                        subtitle = state.message
                    )

                    PrimaryActionButton(
                        label = "View on GitHub",
                        onClick = { openReleasePage(state.release.htmlUrl) }
                    )
                    SecondaryActionButton(
                        label = "Done",
                        onClick = onDismiss
                    )
                }

                is UpdateState.ReadyToInstall -> {
                    UpdateHeader(
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = PlayerLavender,
                                modifier = Modifier.size(40.dp)
                            )
                        },
                        title = "Ready to Install",
                        subtitle = "${state.release.version} passed integrity and signature checks."
                    )

                    VersionComparisonCard(
                        currentVersion = state.currentVersion,
                        availableVersion = state.release.version.toString()
                    )

                    PrimaryActionButton(
                        label = "Install Update",
                        onClick = onInstall
                    )
                    SecondaryActionButton(
                        label = "Not Now",
                        onClick = onDismiss
                    )
                }

                is UpdateState.InstallPermissionRequired -> {
                    UpdateHeader(
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.Security,
                                contentDescription = null,
                                tint = PlayerLavender,
                                modifier = Modifier.size(40.dp)
                            )
                        },
                        title = "Allow App Installs",
                        subtitle = "To install Yipyip updates from GitHub Releases, allow installing unknown apps for Yipyip in Android Settings."
                    )

                    PrimaryActionButton(
                        label = "Open Settings",
                        onClick = onOpenInstallSettings
                    )
                    SecondaryActionButton(
                        label = "Install Update",
                        onClick = onInstall
                    )
                    TertiaryLinkButton(
                        label = "Not Now",
                        onClick = onDismiss
                    )
                }

                else -> Unit
            }
        }
    }
}

@Composable
private fun UpdateHeader(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        icon()
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 24.sp,
                letterSpacing = (-0.5).sp
            ),
            color = TextPrimary,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun VersionComparisonCard(
    currentVersion: String,
    availableVersion: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(FloatingSurface)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "CURRENT",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.2.sp),
                color = TextMuted,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = currentVersion,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = PlayerLavender,
            modifier = Modifier.size(18.dp)
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "AVAILABLE",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.2.sp),
                color = PlayerLavender,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = availableVersion,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                color = PlayerLavender,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ReleaseNotesCard(
    body: String,
    sizeBytes: Long
) {
    val lines = body
        .lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(FloatingSurface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "WHAT'S NEW",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    letterSpacing = 1.3.sp
                ),
                color = PlayerLavender,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (sizeBytes > 0L) {
                Text(
                    text = formatMegabytes(sizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = PlayerLavender,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(AccentTint)
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 180.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (lines.isEmpty()) {
                Text(
                    text = "See GitHub Releases for details about this update.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            } else {
                lines.forEach { rawLine ->
                    val cleaned = rawLine.removePrefix("- ").removePrefix("* ").removePrefix("• ").trim()
                    val isBullet = rawLine.startsWith("- ") || rawLine.startsWith("* ") || rawLine.startsWith("• ")
                    if (isBullet) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodySmall,
                                color = PlayerLavender,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Text(
                                text = cleaned,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                    lineHeight = 18.5.sp
                                ),
                                color = TextSecondary
                            )
                        }
                    } else {
                        Text(
                            text = rawLine.removePrefix("### ").removePrefix("## ").removePrefix("# ").trim(),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                lineHeight = 18.5.sp
                            ),
                            color = if (rawLine.startsWith("#")) TextPrimary else TextSecondary,
                            fontWeight = if (rawLine.startsWith("#")) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoNoteCard(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(AccentTint)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PrimaryActionButton(
    label: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = PlayerLavender,
            contentColor = AmoledBlack
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SecondaryActionButton(
    label: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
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
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun TertiaryLinkButton(
    label: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        TextButton(onClick = onClick) {
            Icon(
                imageVector = Icons.Outlined.OpenInNew,
                contentDescription = null,
                tint = PlayerLavender,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = PlayerLavender,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun formatMegabytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}
