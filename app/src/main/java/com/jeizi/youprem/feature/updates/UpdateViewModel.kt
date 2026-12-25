package com.jeizi.youprem.feature.updates

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jeizi.youprem.core.design.YipyipAppInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

class UpdateViewModel(
    private val repository: UpdateRepository,
    private val preferencesStore: UpdatePreferencesStore
) : ViewModel() {

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val _isSheetVisible = MutableStateFlow(false)
    val isSheetVisible: StateFlow<Boolean> = _isSheetVisible.asStateFlow()

    private var hasQueuedAutoPrompt = false
    private var sessionDismissedTag: String? = null
    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    fun performAutomaticCheckIfDue(context: Context) {
        if (checkJob?.isActive == true || downloadJob?.isActive == true) return
        if (!preferencesStore.shouldAutoCheck()) return
        checkForUpdates(context = context.applicationContext, manual = false)
    }

    fun checkForUpdates(context: Context, manual: Boolean) {
        val appContext = context.applicationContext
        if (downloadJob?.isActive == true) {
            if (manual) _isSheetVisible.value = true
            return
        }

        val installed = repository.getInstalledVersion(appContext)
        val installedSemantic = SemanticVersion.parse(installed.versionName)
            ?: SemanticVersion.parse(YipyipAppInfo.VERSION_NAME)
            ?: SemanticVersion(1, 0, 0)

        checkJob?.cancel()
        if (manual) {
            _state.value = UpdateState.Checking
        }

        checkJob = viewModelScope.launch {
            when (val result = repository.fetchLatestStableRelease()) {
                is ReleaseFetchResult.Found -> {
                    preferencesStore.recordSuccessfulCheck()
                    val release = result.release
                    val isNewer = release.version > installedSemantic
                    if (!isNewer) {
                        hasQueuedAutoPrompt = false
                        _state.value = UpdateState.UpToDate(
                            currentVersion = installedSemantic.toString(),
                            checkedAtMs = System.currentTimeMillis()
                        )
                    } else {
                        val availableState = UpdateState.UpdateAvailable(
                            release = release,
                            currentVersion = installedSemantic.toString(),
                            isDebugBuild = installed.isDebugSigned
                        )
                        _state.value = availableState
                        if (manual) {
                            hasQueuedAutoPrompt = false
                            _isSheetVisible.value = true
                        } else if (!preferencesStore.isDismissed(release.tagName) &&
                            sessionDismissedTag != release.tagName
                        ) {
                            hasQueuedAutoPrompt = true
                        }
                    }
                }
                ReleaseFetchResult.NoPublishedUpdates -> {
                    preferencesStore.recordSuccessfulCheck()
                    hasQueuedAutoPrompt = false
                    _state.value = UpdateState.NoPublishedUpdates(installedSemantic.toString())
                }
                is ReleaseFetchResult.RateLimited -> {
                    preferencesStore.recordRateLimitBackoff(result.retryAfterMs)
                    if (manual) {
                        _state.value = UpdateState.CheckFailed(
                            "GitHub rate limit reached. Please try again later."
                        )
                    }
                }
                is ReleaseFetchResult.Failure -> {
                    if (manual) {
                        _state.value = UpdateState.CheckFailed(result.message)
                    }
                }
            }
        }
    }

    /**
     * Called when the foreground UI reaches a safe destination (e.g., Discover, not
     * in onboarding, fullscreen playback, or another modal sheet).
     */
    fun tryPresentQueuedPrompt() {
        if (!hasQueuedAutoPrompt) return
        val current = _state.value
        if (current is UpdateState.UpdateAvailable &&
            sessionDismissedTag != current.release.tagName &&
            !preferencesStore.isDismissed(current.release.tagName)
        ) {
            hasQueuedAutoPrompt = false
            _isSheetVisible.value = true
        }
    }

    fun startDownload(context: Context) {
        val current = _state.value
        val (release, currentVersion) = when (current) {
            is UpdateState.UpdateAvailable -> current.release to current.currentVersion
            is UpdateState.DownloadFailed -> current.release to current.currentVersion
            else -> return
        }
        val asset = release.asset ?: return
        val appContext = context.applicationContext

        downloadJob?.cancel()
        _state.value = UpdateState.Downloading(
            release = release,
            currentVersion = currentVersion,
            bytesDownloaded = 0L,
            totalBytes = asset.sizeBytes
        )

        downloadJob = viewModelScope.launch {
            val result = try {
                repository.downloadApk(
                    context = appContext,
                    asset = asset,
                    onProgress = { downloaded, total ->
                        val stateNow = _state.value
                        if (stateNow is UpdateState.Downloading && stateNow.release.tagName == release.tagName) {
                            _state.value = stateNow.copy(
                                bytesDownloaded = downloaded,
                                totalBytes = total
                            )
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            }

            result.fold(
                onSuccess = { apkFile ->
                    _state.value = UpdateState.Downloaded(
                        release = release,
                        currentVersion = currentVersion,
                        apkFile = apkFile
                    )
                    validateDownloadedApk(appContext, release, currentVersion, apkFile)
                },
                onFailure = { error ->
                    _state.value = UpdateState.DownloadFailed(
                        release = release,
                        currentVersion = currentVersion,
                        message = error.message ?: "Download failed. Please try again."
                    )
                }
            )
        }
    }

    private suspend fun validateDownloadedApk(
        context: Context,
        release: GitHubReleaseInfo,
        currentVersion: String,
        apkFile: File
    ) {
        val installed = repository.getInstalledVersion(context)
        when (val validation = repository.validateApk(
            context = context,
            apkFile = apkFile,
            expectedSha256 = release.asset?.sha256Digest,
            installed = installed
        )) {
            is ApkValidationResult.Valid -> {
                _state.value = UpdateState.ReadyToInstall(
                    release = release,
                    currentVersion = currentVersion,
                    apkFile = apkFile,
                    apkVersionCode = validation.versionCode
                )
            }
            is ApkValidationResult.Invalid -> {
                repository.cleanupDownloadedApks(context)
                _state.value = UpdateState.ValidationFailed(
                    release = release,
                    currentVersion = currentVersion,
                    message = validation.message,
                    isSignatureMismatch = validation.isSignatureMismatch
                )
            }
        }
    }

    fun cancelDownload(context: Context) {
        downloadJob?.cancel()
        downloadJob = null
        val current = _state.value
        repository.cleanupDownloadedApks(context.applicationContext)
        if (current is UpdateState.Downloading) {
            val installed = repository.getInstalledVersion(context.applicationContext)
            _state.value = UpdateState.UpdateAvailable(
                release = current.release,
                currentVersion = current.currentVersion,
                isDebugBuild = installed.isDebugSigned
            )
        }
    }

    fun installUpdate(context: Context) {
        val current = _state.value
        val (release, currentVersion, apkFile, apkVersionCode) = when (current) {
            is UpdateState.ReadyToInstall -> Quad(
                current.release, current.currentVersion, current.apkFile, current.apkVersionCode
            )
            is UpdateState.InstallPermissionRequired -> Quad(
                current.release, current.currentVersion, current.apkFile, current.apkVersionCode
            )
            else -> return
        }

        if (context.packageName != YipyipAppInfo.APPLICATION_ID) {
            _state.value = UpdateState.ValidationFailed(
                release = release,
                currentVersion = currentVersion,
                message = "This update cannot replace the currently installed development build.",
                isSignatureMismatch = true
            )
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            _state.value = UpdateState.InstallPermissionRequired(
                release = release,
                currentVersion = currentVersion,
                apkFile = apkFile,
                apkVersionCode = apkVersionCode
            )
            return
        }

        runCatching {
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
        }.onFailure {
            _state.value = UpdateState.ValidationFailed(
                release = release,
                currentVersion = currentVersion,
                message = "Unable to open Android's package installer on this device."
            )
        }
    }

    fun openUnknownSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun recheckInstallPermissionAndProceed(context: Context) {
        val current = _state.value
        if (current is UpdateState.InstallPermissionRequired &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            context.packageManager.canRequestPackageInstalls()
        ) {
            _state.value = UpdateState.ReadyToInstall(
                release = current.release,
                currentVersion = current.currentVersion,
                apkFile = current.apkFile,
                apkVersionCode = current.apkVersionCode
            )
        }
    }

    fun dismissSheet() {
        val current = _state.value
        if (current is UpdateState.UpdateAvailable) {
            sessionDismissedTag = current.release.tagName
            preferencesStore.dismissRelease(current.release.tagName)
        }
        hasQueuedAutoPrompt = false
        _isSheetVisible.value = false
    }

    fun openSheetForCurrentUpdate() {
        val current = _state.value
        if (current is UpdateState.UpdateAvailable ||
            current is UpdateState.Downloading ||
            current is UpdateState.DownloadFailed ||
            current is UpdateState.Downloaded ||
            current is UpdateState.ValidationFailed ||
            current is UpdateState.ReadyToInstall ||
            current is UpdateState.InstallPermissionRequired
        ) {
            _isSheetVisible.value = true
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    class Factory(
        private val repository: UpdateRepository,
        private val preferencesStore: UpdatePreferencesStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return UpdateViewModel(repository, preferencesStore) as T
        }
    }
}
