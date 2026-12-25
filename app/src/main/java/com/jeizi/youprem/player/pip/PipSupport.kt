package com.jeizi.youprem.player.pip

import android.app.Activity
import android.app.AppOpsManager
import android.app.PictureInPictureParams
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.util.Log
import android.util.Rational
import com.jeizi.youprem.BuildConfig
import com.jeizi.youprem.MainActivity
import com.jeizi.youprem.core.design.YipyipAppInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference
import kotlin.math.roundToInt

/**
 * Pure Kotlin snapshot of conditions governing Picture-in-Picture eligibility.
 * Keeping this free of Android framework types allows deterministic JVM unit testing.
 */
data class PipEligibilityInput(
    val isHostPipSupported: Boolean,
    val isPipEnabledByUser: Boolean,
    val isOnWatchScreen: Boolean,
    val hasActiveMedia: Boolean,
    val isPlaying: Boolean,
    val hasVideoFrame: Boolean,
    val isAudioOnly: Boolean,
    val hasError: Boolean,
    val isEnded: Boolean,
    val isInPipMode: Boolean,
    val isOnboarding: Boolean
)

/**
 * Minimal value snapshot pushed from Compose UI to [MainActivity] so PiP params
 * update only when eligibility or video aspect ratio actually changes.
 */
data class PipHostState(
    val canAutoEnter: Boolean = false,
    val aspectRatioNumerator: Int = 16,
    val aspectRatioDenominator: Int = 9
)

object PipEligibility {
    // Android enforces PiP aspect ratio within [1 / 2.39, 2.39 / 1].
    private const val MIN_ASPECT_RATIO = 0.42f
    private const val MAX_ASPECT_RATIO = 2.38f

    fun canEnterPipManually(input: PipEligibilityInput): Boolean {
        return input.isHostPipSupported &&
            input.isPipEnabledByUser &&
            input.isOnWatchScreen &&
            input.hasActiveMedia &&
            input.hasVideoFrame &&
            !input.isAudioOnly &&
            !input.hasError &&
            !input.isEnded &&
            !input.isInPipMode &&
            !input.isOnboarding
    }

    fun canAutoEnterPip(input: PipEligibilityInput): Boolean {
        return canEnterPipManually(input) && input.isPlaying
    }

    fun computeClampedAspectRatio(rawAspectRatio: Float): Pair<Int, Int> {
        if (!rawAspectRatio.isFinite() || rawAspectRatio <= 0f) {
            return 16 to 9
        }
        val clamped = rawAspectRatio.coerceIn(MIN_ASPECT_RATIO, MAX_ASPECT_RATIO)
        val denominator = 100
        val numerator = (clamped * denominator).roundToInt().coerceIn(42, 238)
        return numerator to denominator
    }
}

data class PipCapabilityReport(
    val isSupported: Boolean,
    val hasSystemFeature: Boolean,
    val isStandaloneHost: Boolean,
    val activityRegistered: Boolean,
    val reason: String
)

/**
 * Capability-aware detector distinguishing standalone Yipyip builds from preview hosts
 * (such as Kodok) using only public Android SDK APIs — no hidden ActivityInfo flags
 * or reflection.
 */
object PipCapabilities {
    private const val TAG = "YipyipPipCompat"

    @Volatile
    private var cachedReport: PipCapabilityReport? = null

    fun detect(context: Context): PipCapabilityReport {
        cachedReport?.let { return it }
        synchronized(this) {
            cachedReport?.let { return it }
            val report = inspect(context.applicationContext)
            cachedReport = report
            if (BuildConfig.DEBUG) {
                Log.d(
                    TAG,
                    "isSupported=${report.isSupported} feature=${report.hasSystemFeature} " +
                        "standalone=${report.isStandaloneHost} activityRegistered=${report.activityRegistered} " +
                        "reason=${report.reason}"
                )
            }
            return report
        }
    }

    fun isActivityPipCapable(activity: Activity?): Boolean {
        if (activity !is MainActivity) return false
        return detect(activity).isSupported
    }

    /**
     * Checks Android's system Picture-in-Picture app-op permission using public SDK APIs.
     * Never throws on unsupported hosts or manufacturer-specific Settings behavior.
     */
    fun isSystemPipPermissionAllowed(context: Context): Boolean {
        if (context.packageName != YipyipAppInfo.APPLICATION_ID) return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return@runCatching true
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_PICTURE_IN_PICTURE,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_PICTURE_IN_PICTURE,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED || mode == AppOpsManager.MODE_DEFAULT
        }.getOrDefault(true)
    }

    /**
     * Opens the device's Picture-in-Picture settings for Yipyip, falling back safely
     * to Android Application Details settings if unavailable on a manufacturer ROM.
     */
    fun openPipSettings(context: Context): Boolean {
        if (context.packageName != YipyipAppInfo.APPLICATION_ID) return false
        val pkgUri = Uri.parse("package:${context.packageName}")
        val pipIntent = Intent("android.settings.PICTURE_IN_PICTURE_SETTINGS", pkgUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedPip = runCatching {
            context.startActivity(pipIntent)
            true
        }.getOrDefault(false)
        if (openedPip) return true

        val detailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(detailsIntent)
            true
        }.getOrDefault(false)
    }

    private fun inspect(appContext: Context): PipCapabilityReport {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return PipCapabilityReport(
                isSupported = false,
                hasSystemFeature = false,
                isStandaloneHost = false,
                activityRegistered = false,
                reason = "android_api_below_26"
            )
        }

        val pm = appContext.packageManager
        val hasFeature = runCatching {
            pm.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        }.getOrDefault(false)

        if (!hasFeature) {
            return PipCapabilityReport(
                isSupported = false,
                hasSystemFeature = false,
                isStandaloneHost = false,
                activityRegistered = false,
                reason = "device_lacks_pip_feature"
            )
        }

        val isStandaloneHost = appContext.packageName == YipyipAppInfo.APPLICATION_ID

        val activityRegistered = runCatching {
            val component = ComponentName(appContext, MainActivity::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getActivityInfo(component, PackageManager.ComponentInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getActivityInfo(component, 0)
            }
            true
        }.getOrDefault(false)

        val reason = when {
            !isStandaloneHost -> "non_standalone_host_environment"
            !activityRegistered -> "main_activity_not_declared_in_host_manifest"
            else -> "native_pip_supported"
        }

        return PipCapabilityReport(
            isSupported = hasFeature && isStandaloneHost && activityRegistered,
            hasSystemFeature = hasFeature,
            isStandaloneHost = isStandaloneHost,
            activityRegistered = activityRegistered,
            reason = reason
        )
    }
}

/**
 * Owns Picture-in-Picture Activity state and platform calls outside [MainActivity] so
 * Kodok's generated launcher compiles cleanly without referencing MainActivity-only members.
 */
object PipHostController {
    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode.asStateFlow()

    private var activityRef: WeakReference<Activity>? = null
    private var lastAppliedPipState: PipHostState? = null
    private var pipEntryRequestedThisPause: Boolean = false

    fun attach(activity: Activity) {
        if (!PipCapabilities.isActivityPipCapable(activity)) return
        activityRef = WeakReference(activity)
    }

    fun detach(activity: Activity) {
        if (activityRef?.get() === activity) {
            activityRef = null
            lastAppliedPipState = null
            pipEntryRequestedThisPause = false
            _isInPipMode.value = false
        }
    }

    fun updatePipHostState(newState: PipHostState) {
        val activity = activityRef?.get() ?: return
        if (!PipCapabilities.isActivityPipCapable(activity)) return
        if (lastAppliedPipState == newState) return
        lastAppliedPipState = newState
        runCatching {
            activity.setPictureInPictureParams(buildPipParams(newState))
        }
    }

    fun requestEnterPip(): Boolean {
        val activity = activityRef?.get() ?: return false
        if (!PipCapabilities.isActivityPipCapable(activity)) return false
        if (activity.isInPictureInPictureMode || pipEntryRequestedThisPause) return false
        val currentState = lastAppliedPipState ?: PipHostState(canAutoEnter = false)
        pipEntryRequestedThisPause = true
        return runCatching {
            activity.enterPictureInPictureMode(buildPipParams(currentState))
        }.getOrElse {
            pipEntryRequestedThisPause = false
            false
        }
    }

    fun onUserLeaveHint(activity: Activity) {
        if (!PipCapabilities.isActivityPipCapable(activity)) return
        // Android 12+ uses setAutoEnterEnabled(true) via PictureInPictureParams.
        // For Android 8–11, enter PiP explicitly when leaving with eligible active playback.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            val state = lastAppliedPipState ?: return
            if (state.canAutoEnter && !activity.isInPictureInPictureMode && !pipEntryRequestedThisPause) {
                requestEnterPip()
            }
        }
    }

    fun onResume(activity: Activity) {
        if (!PipCapabilities.isActivityPipCapable(activity)) return
        pipEntryRequestedThisPause = false
        if (!activity.isInPictureInPictureMode && _isInPipMode.value) {
            _isInPipMode.value = false
        }
    }

    fun onPictureInPictureModeChanged(activity: Activity, isInPictureInPictureMode: Boolean) {
        if (!PipCapabilities.isActivityPipCapable(activity)) return
        _isInPipMode.value = isInPictureInPictureMode
        if (!isInPictureInPictureMode) {
            pipEntryRequestedThisPause = false
        }
    }

    private fun buildPipParams(state: PipHostState): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(state.aspectRatioNumerator, state.aspectRatioDenominator))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(state.canAutoEnter)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }
}
