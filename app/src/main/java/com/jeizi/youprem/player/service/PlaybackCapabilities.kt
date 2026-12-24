package com.jeizi.youprem.player.service

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import com.jeizi.youprem.BuildConfig

enum class PlaybackRuntimeMode {
    /** Standalone APK with registered foreground mediaPlayback service and permissions. */
    FULL_MEDIA_SUPPORT,

    /** Preview host (e.g. Kodok) lacking service declaration or foreground service permissions. */
    LIMITED_PREVIEW
}

data class PlaybackCapabilityReport(
    val mode: PlaybackRuntimeMode,
    val packageName: String,
    val serviceRegistered: Boolean,
    val hasForegroundServicePermission: Boolean,
    val hasMediaPlaybackPermission: Boolean,
    val hasMediaPlaybackServiceType: Boolean,
    val notificationsEnabled: Boolean,
    val reason: String
)

/**
 * Runtime capability detector distinguishing standalone Yipyip installs from preview
 * hosts (such as Kodok) that do not declare Yipyip's playback service or permissions.
 *
 * Uses PackageManager and Android system APIs instead of hardcoded package-name matching.
 * Does NOT treat POST_NOTIFICATIONS denial alone as fatal since Android 13+ exempts
 * properly configured MediaSession notifications.
 */
object PlaybackCapabilities {
    private const val TAG = "YipyipMediaCompat"

    @Volatile
    private var cachedReport: PlaybackCapabilityReport? = null

    fun detect(context: Context): PlaybackCapabilityReport {
        cachedReport?.let { return it }
        synchronized(this) {
            cachedReport?.let { return it }
            val report = inspect(context.applicationContext)
            cachedReport = report
            if (BuildConfig.DEBUG) {
                Log.d(
                    TAG,
                    "mode=${report.mode} pkg=${report.packageName} " +
                        "serviceRegistered=${report.serviceRegistered} " +
                        "fgPerm=${report.hasForegroundServicePermission} " +
                        "mediaFgPerm=${report.hasMediaPlaybackPermission} " +
                        "mediaType=${report.hasMediaPlaybackServiceType} " +
                        "notifEnabled=${report.notificationsEnabled} " +
                        "reason=${report.reason}"
                )
            }
            return report
        }
    }

    private fun inspect(appContext: Context): PlaybackCapabilityReport {
        val pkg = appContext.packageName
        val pm = appContext.packageManager
        val component = ComponentName(appContext, YouPremPlaybackService::class.java)

        val serviceInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getServiceInfo(component, PackageManager.ComponentInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getServiceInfo(component, 0)
            }
        }.getOrNull()

        val serviceRegistered = serviceInfo != null
        val hasMediaPlaybackType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && serviceInfo != null) {
            (serviceInfo.foregroundServiceType and ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) != 0
        } else {
            serviceRegistered
        }

        val hasFgPerm = pm.checkPermission(
            Manifest.permission.FOREGROUND_SERVICE,
            pkg
        ) == PackageManager.PERMISSION_GRANTED

        val hasMediaFgPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            pm.checkPermission(
                Manifest.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK,
                pkg
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val notificationsEnabled = nm?.areNotificationsEnabled() ?: false

        val canRunFullService = serviceRegistered && hasFgPerm && hasMediaFgPerm && hasMediaPlaybackType
        val reason = when {
            !serviceRegistered -> "playback_service_not_declared_in_host_manifest"
            !hasFgPerm -> "missing_FOREGROUND_SERVICE_permission"
            !hasMediaFgPerm -> "missing_FOREGROUND_SERVICE_MEDIA_PLAYBACK_permission"
            !hasMediaPlaybackType -> "missing_mediaPlayback_foregroundServiceType"
            !notificationsEnabled -> "notifications_restricted_but_service_capable"
            else -> "full_media_capabilities_available"
        }

        return PlaybackCapabilityReport(
            mode = if (canRunFullService) {
                PlaybackRuntimeMode.FULL_MEDIA_SUPPORT
            } else {
                PlaybackRuntimeMode.LIMITED_PREVIEW
            },
            packageName = pkg,
            serviceRegistered = serviceRegistered,
            hasForegroundServicePermission = hasFgPerm,
            hasMediaPlaybackPermission = hasMediaFgPerm,
            hasMediaPlaybackServiceType = hasMediaPlaybackType,
            notificationsEnabled = notificationsEnabled,
            reason = reason
        )
    }
}
