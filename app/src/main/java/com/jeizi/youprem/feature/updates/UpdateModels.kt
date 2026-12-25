package com.jeizi.youprem.feature.updates

import java.io.File

/**
 * Strict semantic version (major.minor.patch) with numeric comparison.
 * Rejects prerelease suffixes, build metadata, or malformed tags so stable
 * update checks never misorder versions lexicographically (e.g., 1.10.0 > 1.9.0).
 */
data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int
) : Comparable<SemanticVersion> {

    override fun compareTo(other: SemanticVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        return patch.compareTo(other.patch)
    }

    override fun toString(): String = "v$major.$minor.$patch"

    companion object {
        private val STABLE_TAG_REGEX = Regex("^v?(\\d+)\\.(\\d+)\\.(\\d+)$")

        fun parse(raw: String?): SemanticVersion? {
            val trimmed = raw?.trim().orEmpty()
            val match = STABLE_TAG_REGEX.matchEntire(trimmed) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: return null
            val patch = match.groupValues[3].toIntOrNull() ?: return null
            return SemanticVersion(major, minor, patch)
        }
    }
}

data class ReleaseAssetInfo(
    val name: String,
    val sizeBytes: Long,
    val downloadUrl: String,
    val sha256Digest: String? = null
)

data class GitHubReleaseInfo(
    val tagName: String,
    val version: SemanticVersion,
    val title: String,
    val body: String,
    val htmlUrl: String,
    val asset: ReleaseAssetInfo?
)

data class InstalledAppVersion(
    val versionName: String,
    val versionCode: Long,
    val packageName: String,
    val isDebugSigned: Boolean
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(
        val currentVersion: String,
        val checkedAtMs: Long
    ) : UpdateState
    data class NoPublishedUpdates(
        val currentVersion: String
    ) : UpdateState
    data class CheckFailed(
        val message: String
    ) : UpdateState
    data class UpdateAvailable(
        val release: GitHubReleaseInfo,
        val currentVersion: String,
        val isDebugBuild: Boolean
    ) : UpdateState
    data class Downloading(
        val release: GitHubReleaseInfo,
        val currentVersion: String,
        val bytesDownloaded: Long,
        val totalBytes: Long
    ) : UpdateState {
        val progressFraction: Float
            get() = if (totalBytes > 0L) {
                (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
    }
    data class DownloadFailed(
        val release: GitHubReleaseInfo,
        val currentVersion: String,
        val message: String
    ) : UpdateState
    data class Downloaded(
        val release: GitHubReleaseInfo,
        val currentVersion: String,
        val apkFile: File
    ) : UpdateState
    data class ValidationFailed(
        val release: GitHubReleaseInfo,
        val currentVersion: String,
        val message: String,
        val isSignatureMismatch: Boolean = false
    ) : UpdateState
    data class ReadyToInstall(
        val release: GitHubReleaseInfo,
        val currentVersion: String,
        val apkFile: File,
        val apkVersionCode: Long
    ) : UpdateState
    data class InstallPermissionRequired(
        val release: GitHubReleaseInfo,
        val currentVersion: String,
        val apkFile: File,
        val apkVersionCode: Long
    ) : UpdateState
}
