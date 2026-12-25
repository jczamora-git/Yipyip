package com.jeizi.youprem.feature.updates

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import com.jeizi.youprem.core.design.YipyipAppInfo
import com.jeizi.youprem.core.network.NetworkModule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale

sealed interface ReleaseFetchResult {
    data class Found(val release: GitHubReleaseInfo) : ReleaseFetchResult
    data object NoPublishedUpdates : ReleaseFetchResult
    data class RateLimited(val retryAfterMs: Long) : ReleaseFetchResult
    data class Failure(val message: String) : ReleaseFetchResult
}

sealed interface ApkValidationResult {
    data class Valid(val versionCode: Long) : ApkValidationResult
    data class Invalid(
        val message: String,
        val isSignatureMismatch: Boolean = false
    ) : ApkValidationResult
}

/**
 * Handles public GitHub Releases API checks, deterministic APK asset selection,
 * cancellable OkHttp downloads into app-controlled cache storage, and strict
 * APK integrity/signature validation prior to invoking Android's installer.
 */
class UpdateRepository(
    private val httpClient: OkHttpClient = NetworkModule.okHttpClient,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    fun getInstalledVersion(context: Context): InstalledAppVersion {
        val pkgName = context.packageName
        val isStandaloneYipyip = pkgName == YipyipAppInfo.APPLICATION_ID
        if (!isStandaloneYipyip) {
            // Preserve Yipyip's authoritative version when running inside Kodok preview host.
            return InstalledAppVersion(
                versionName = YipyipAppInfo.VERSION_NAME,
                versionCode = YipyipAppInfo.VERSION_CODE.toLong(),
                packageName = pkgName,
                isDebugSigned = true
            )
        }

        val info = getInstalledPackageInfo(context)
        val versionName = info?.versionName?.takeIf { it.isNotBlank() } ?: YipyipAppInfo.VERSION_NAME
        val versionCode = info?.let(::readVersionCode) ?: YipyipAppInfo.VERSION_CODE.toLong()
        val isDebugSigned = info?.let(::isDebuggableApp) ?: false
        return InstalledAppVersion(
            versionName = versionName,
            versionCode = versionCode,
            packageName = pkgName,
            isDebugSigned = isDebugSigned
        )
    }

    suspend fun fetchLatestStableRelease(): ReleaseFetchResult = withContext(ioDispatcher) {
        try {
            val request = Request.Builder()
                .url(LATEST_RELEASE_ENDPOINT)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "${YipyipAppInfo.APP_NAME}/${YipyipAppInfo.VERSION_NAME}")
                .build()

            httpClient.newCall(request).execute().use { response ->
                when (response.code) {
                    404 -> return@withContext ReleaseFetchResult.NoPublishedUpdates
                    403, 429 -> {
                        val retryMs = parseRetryAfterMs(
                            retryAfterHeader = response.header("Retry-After"),
                            resetEpochHeader = response.header("X-RateLimit-Reset")
                        )
                        return@withContext ReleaseFetchResult.RateLimited(retryMs)
                    }
                }

                if (!response.isSuccessful) {
                    return@withContext ReleaseFetchResult.Failure(
                        "Unable to check for updates (HTTP ${response.code})."
                    )
                }

                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext ReleaseFetchResult.Failure("Received an empty response from GitHub.")
                }

                val parsed = parseReleaseJson(body)
                    ?: return@withContext ReleaseFetchResult.NoPublishedUpdates

                ReleaseFetchResult.Found(parsed)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ReleaseFetchResult.Failure("Couldn't reach GitHub Releases. Check your connection and try again.")
        }
    }

    suspend fun downloadApk(
        context: Context,
        asset: ReleaseAssetInfo,
        onProgress: (bytesDownloaded: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(ioDispatcher) {
        val updatesDir = File(context.cacheDir, UPDATES_CACHE_DIR).apply { mkdirs() }
        // Remove previous downloaded update APKs so cache storage does not accumulate copies.
        updatesDir.listFiles()?.forEach { existing ->
            runCatching { existing.delete() }
        }

        val safeName = asset.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val tempFile = File(updatesDir, "$safeName.part")
        val finalFile = File(updatesDir, safeName)

        try {
            val request = Request.Builder()
                .url(asset.downloadUrl)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "${YipyipAppInfo.APP_NAME}/${YipyipAppInfo.VERSION_NAME}")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Download failed (HTTP ${response.code}).")
                    )
                }
                val body = response.body
                    ?: return@withContext Result.failure(
                        IllegalStateException("Download response was empty.")
                    )

                val totalBytes = when {
                    body.contentLength() > 0L -> body.contentLength()
                    asset.sizeBytes > 0L -> asset.sizeBytes
                    else -> -1L
                }

                var downloaded = 0L
                var lastReportMs = 0L
                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 100L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastReportMs = now
                                onProgress(downloaded, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }

                if (downloaded <= 0L) {
                    tempFile.delete()
                    return@withContext Result.failure(
                        IllegalStateException("Downloaded file was empty.")
                    )
                }
            }

            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            Result.success(finalFile)
        } catch (e: CancellationException) {
            tempFile.delete()
            finalFile.delete()
            throw e
        } catch (e: Exception) {
            tempFile.delete()
            finalFile.delete()
            Result.failure(
                IllegalStateException(
                    e.message?.takeIf { it.isNotBlank() } ?: "Download interrupted. Please try again."
                )
            )
        }
    }

    suspend fun validateApk(
        context: Context,
        apkFile: File,
        expectedSha256: String?,
        installed: InstalledAppVersion
    ): ApkValidationResult = withContext(ioDispatcher) {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return@withContext ApkValidationResult.Invalid("Downloaded APK is missing or empty.")
        }

        // 1. Optional SHA-256 verification against the trusted GitHub release digest.
        if (!expectedSha256.isNullOrBlank()) {
            val actualHash = computeSha256(apkFile)
            if (actualHash == null || !actualHash.equals(expectedSha256.trim(), ignoreCase = true)) {
                return@withContext ApkValidationResult.Invalid(
                    "Checksum verification failed. The downloaded file may be corrupted."
                )
            }
        }

        // 2. Parse archive metadata and verify package identity.
        val pm = context.packageManager
        val archiveInfo = getArchivePackageInfo(pm, apkFile.absolutePath)
            ?: return@withContext ApkValidationResult.Invalid(
                "The downloaded file is not a valid Android APK."
            )

        if (archiveInfo.packageName != YipyipAppInfo.APPLICATION_ID) {
            return@withContext ApkValidationResult.Invalid(
                "This APK belongs to a different package and cannot update Yipyip."
            )
        }

        // 3. Authoritative upgrade order check via versionCode.
        val apkVersionCode = readVersionCode(archiveInfo)
        if (apkVersionCode <= installed.versionCode) {
            return@withContext ApkValidationResult.Invalid(
                "This APK is not newer than the installed version."
            )
        }

        // 4. Kodok preview host cannot be replaced in-place by a standalone Yipyip APK.
        if (installed.packageName != YipyipAppInfo.APPLICATION_ID) {
            return@withContext ApkValidationResult.Invalid(
                message = "This update cannot replace the currently installed development build.",
                isSignatureMismatch = true
            )
        }

        // 5. Verify signing identity against the currently installed Yipyip APK.
        val installedInfo = getInstalledPackageInfo(context)
            ?: return@withContext ApkValidationResult.Invalid(
                "Unable to verify the currently installed app signature."
            )

        val signaturesMatch = areSignaturesCompatible(installedInfo, archiveInfo)
        if (!signaturesMatch) {
            return@withContext ApkValidationResult.Invalid(
                message = "This update cannot replace the currently installed development build.",
                isSignatureMismatch = true
            )
        }

        ApkValidationResult.Valid(apkVersionCode)
    }

    fun cleanupDownloadedApks(context: Context) {
        val updatesDir = File(context.cacheDir, UPDATES_CACHE_DIR)
        updatesDir.listFiles()?.forEach { file ->
            runCatching { file.delete() }
        }
    }

    private fun parseRetryAfterMs(retryAfterHeader: String?, resetEpochHeader: String?): Long {
        val now = System.currentTimeMillis()
        retryAfterHeader?.trim()?.toLongOrNull()?.let { seconds ->
            return now + (seconds.coerceIn(60L, 24L * 3600L) * 1000L)
        }
        resetEpochHeader?.trim()?.toLongOrNull()?.let { epochSec ->
            val targetMs = epochSec * 1000L
            if (targetMs > now) return targetMs.coerceAtMost(now + 24L * 3600L * 1000L)
        }
        return now + DEFAULT_RATE_LIMIT_BACKOFF_MS
    }

    private fun computeSha256(file: File): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    private fun getInstalledPackageInfo(context: Context): PackageInfo? = runCatching {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        pm.getPackageInfo(context.packageName, flags)
    }.getOrNull()

    private fun getArchivePackageInfo(pm: PackageManager, path: String): PackageInfo? = runCatching {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        pm.getPackageArchiveInfo(path, flags)
    }.getOrNull()

    private fun readVersionCode(info: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }

    private fun isDebuggableApp(info: PackageInfo): Boolean {
        val appInfo = info.applicationInfo ?: return false
        return (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
    }

    private fun areSignaturesCompatible(installed: PackageInfo, candidate: PackageInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val installedSigning = installed.signingInfo ?: return false
            val candidateSigning = candidate.signingInfo ?: return false

            val installedSet = signingFingerprints(
                if (installedSigning.hasMultipleSigners()) installedSigning.apkContentsSigners
                else installedSigning.signingCertificateHistory
            )
            val candidateHistory = signingFingerprints(
                if (candidateSigning.hasMultipleSigners()) candidateSigning.apkContentsSigners
                else candidateSigning.signingCertificateHistory
            )
            if (installedSet.isEmpty() || candidateHistory.isEmpty()) return false
            // Supports both identical signer and rotated certificate lineage containing the installed signer.
            return installedSet.all { it in candidateHistory }
        } else {
            @Suppress("DEPRECATION")
            val installedSet = signingFingerprints(installed.signatures)
            @Suppress("DEPRECATION")
            val candidateSet = signingFingerprints(candidate.signatures)
            return installedSet.isNotEmpty() && installedSet == candidateSet
        }
    }

    private fun signingFingerprints(signatures: Array<Signature>?): Set<String> {
        if (signatures.isNullOrEmpty()) return emptySet()
        return signatures.mapNotNullTo(HashSet()) { sig ->
            runCatching {
                val md = MessageDigest.getInstance("SHA-256")
                md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
            }.getOrNull()
        }
    }

    companion object {
        const val LATEST_RELEASE_ENDPOINT =
            "https://api.github.com/repos/jczamora-git/Yipyip/releases/latest"
        private const val UPDATES_CACHE_DIR = "updates"
        private const val DEFAULT_RATE_LIMIT_BACKOFF_MS = 60L * 60L * 1000L

        internal fun parseReleaseJson(rawJson: String): GitHubReleaseInfo? {
            val json = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
            if (json.optBoolean("draft", false)) return null
            if (json.optBoolean("prerelease", false)) return null

            val tagName = json.optString("tag_name", "").trim()
            val version = SemanticVersion.parse(tagName) ?: return null
            val htmlUrl = json.optString("html_url", "").trim()
            if (!htmlUrl.startsWith("https://")) return null

            val title = json.optString("name", "").trim().ifBlank { "Yipyip $version" }
            val body = json.optString("body", "").trim()
            val assets = json.optJSONArray("assets")
            val asset = selectReleaseApkAsset(assets, tagName, version)

            return GitHubReleaseInfo(
                tagName = tagName,
                version = version,
                title = title,
                body = body,
                htmlUrl = htmlUrl,
                asset = asset
            )
        }

        internal fun selectReleaseApkAsset(
            assetsArray: JSONArray?,
            tagName: String,
            version: SemanticVersion
        ): ReleaseAssetInfo? {
            if (assetsArray == null || assetsArray.length() == 0) return null

            val candidates = mutableListOf<ReleaseAssetInfo>()
            for (i in 0 until assetsArray.length()) {
                val obj = assetsArray.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                val downloadUrl = obj.optString("browser_download_url", "").trim()
                val size = obj.optLong("size", -1L)
                if (name.isBlank() || !downloadUrl.startsWith("https://")) continue

                val lower = name.lowercase(Locale.ROOT)
                if (!lower.endsWith(".apk")) continue
                if (lower.contains("debug")) continue

                val rawDigest = obj.optString("digest", "").trim()
                val sha256 = rawDigest
                    .takeIf { it.startsWith("sha256:", ignoreCase = true) }
                    ?.substringAfter(":")
                    ?.trim()
                    ?.takeIf { it.length == 64 }

                candidates += ReleaseAssetInfo(
                    name = name,
                    sizeBytes = size,
                    downloadUrl = downloadUrl,
                    sha256Digest = sha256
                )
            }

            if (candidates.isEmpty()) return null

            val expectedExact = "yipyip-${tagName.lowercase(Locale.ROOT)}.apk"
            val expectedNormalized = "yipyip-${version.toString().lowercase(Locale.ROOT)}.apk"

            candidates.firstOrNull {
                val lower = it.name.lowercase(Locale.ROOT)
                lower == expectedExact || lower == expectedNormalized
            }?.let { return it }

            val yipyipReleaseCandidates = candidates.filter {
                val lower = it.name.lowercase(Locale.ROOT)
                lower.startsWith("yipyip") && (lower.contains("release") || lower.contains(version.toString().lowercase(Locale.ROOT)))
            }
            if (yipyipReleaseCandidates.size == 1) return yipyipReleaseCandidates.first()

            return if (candidates.size == 1) candidates.first() else null
        }
    }
}
