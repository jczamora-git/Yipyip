package com.jeizi.youprem.player.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.content.ContextCompat
import com.jeizi.youprem.BuildConfig
import com.jeizi.youprem.MainActivity
import com.jeizi.youprem.R
import com.jeizi.youprem.core.network.NetworkModule
import com.jeizi.youprem.data.local.WatchHistoryStore
import com.jeizi.youprem.data.model.PlaybackSource
import com.jeizi.youprem.player.controller.PlayerUiState
import com.jeizi.youprem.player.controller.YouPremPlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import okhttp3.Request

/**
 * Native Android foreground playback service using framework [MediaSession] and
 * [Notification.MediaStyle] — zero `media3-session` or `androidx.media` dependencies,
 * avoiding AAPT2 notification resource-linking conflicts in Kodok.
 *
 * Owns the SINGLE authoritative [YouPremPlayerController] / ExoPlayer instance shared
 * by the Watch Page, fullscreen player, and Mini Cinema Strip.
 */
class YouPremPlaybackService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stateCollectorJob: Job? = null
    private var thumbnailJob: Job? = null
    private var mediaSession: MediaSession? = null
    private var lastThumbnailUrl: String? = null
    private var cachedThumbnail: Bitmap? = null
    private var isForeground: Boolean = false

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        mediaSession = MediaSession(this, "YipyipMediaSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    sharedController?.let {
                        if (it.uiState.value.hasActiveMedia) {
                            it.player.play()
                        }
                    }
                }

                override fun onPause() {
                    sharedController?.player?.pause()
                }

                override fun onSeekTo(pos: Long) {
                    sharedController?.seekTo(pos)
                }

                override fun onStop() {
                    stopPlaybackAndSelf()
                }
            })
            isActive = true
        }

        observeActiveController()
        Log.d(TAG, "Service created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PLAY_PAUSE -> {
                sharedController?.togglePlayPause()
                syncNotificationNow()
            }
            ACTION_STOP -> {
                stopPlaybackAndSelf()
                return START_NOT_STICKY
            }
            else -> {
                observeActiveController()
                syncNotificationNow()
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        val controller = sharedController
        if (controller == null || !controller.player.isPlaying) {
            stopPlaybackAndSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        stateCollectorJob?.cancel()
        thumbnailJob?.cancel()
        mediaSession?.isActive = false
        mediaSession?.release()
        mediaSession = null
        cachedThumbnail = null
        lastThumbnailUrl = null
        isForeground = false
        scope.cancel()
        Log.d(TAG, "Service destroyed")
        super.onDestroy()
    }

    private fun observeActiveController() {
        val controller = sharedController ?: return
        stateCollectorJob?.cancel()
        stateCollectorJob = scope.launch {
            controller.uiState.collect { state ->
                if (!state.hasActiveMedia) {
                    if (isForeground) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        isForeground = false
                    }
                    stopSelf()
                    return@collect
                }
                maybeLoadThumbnail(state.thumbnailUrl)
                updateMediaSession(state)
                postNotification(state)
            }
        }
    }

    private fun syncNotificationNow() {
        val state = sharedController?.uiState?.value ?: return
        if (!state.hasActiveMedia) {
            stopPlaybackAndSelf()
            return
        }
        maybeLoadThumbnail(state.thumbnailUrl)
        updateMediaSession(state)
        postNotification(state)
    }

    private fun maybeLoadThumbnail(url: String?) {
        if (url.isNullOrBlank() || url == lastThumbnailUrl) return
        lastThumbnailUrl = url
        thumbnailJob?.cancel()
        thumbnailJob = scope.launch(Dispatchers.IO) {
            val bitmap = runCatching {
                val request = Request.Builder().url(url).build()
                NetworkModule.okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val bytes = response.body?.bytes() ?: return@use null
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            }.getOrNull()
            if (bitmap != null && url == lastThumbnailUrl) {
                cachedThumbnail = bitmap
                val current = sharedController?.uiState?.value ?: return@launch
                if (current.hasActiveMedia) {
                    updateMediaSession(current)
                    postNotification(current)
                }
            }
        }
    }

    private fun updateMediaSession(state: PlayerUiState) {
        val session = mediaSession ?: return
        val metadataBuilder = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, state.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, state.channelName.ifBlank { "Yipyip" })
            .putLong(MediaMetadata.METADATA_KEY_DURATION, state.durationMs.coerceAtLeast(0L))
        cachedThumbnail?.let { bmp ->
            metadataBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, bmp)
        }
        session.setMetadata(metadataBuilder.build())

        val playbackStateValue = when {
            state.errorMessage != null -> PlaybackState.STATE_ERROR
            state.isPlaying -> PlaybackState.STATE_PLAYING
            state.isBuffering -> PlaybackState.STATE_BUFFERING
            state.isEnded -> PlaybackState.STATE_STOPPED
            else -> PlaybackState.STATE_PAUSED
        }
        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_STOP or
            PlaybackState.ACTION_SEEK_TO

        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(actions)
                .setState(playbackStateValue, state.positionMs.coerceAtLeast(0L), state.playbackSpeed)
                .build()
        )
    }

    private fun postNotification(state: PlayerUiState) {
        val notification = buildNotification(state)
        try {
            if (!isForeground) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
                isForeground = true
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "Foreground media notification started")
                }
            } else {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.notify(NOTIFICATION_ID, notification)
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "Foreground service denied by system policy: ${e.message}")
            isForeground = false
            stopSelf()
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Foreground service start not allowed in current state: ${e.message}")
            isForeground = false
            stopSelf()
        }
    }

    private fun buildNotification(state: PlayerUiState): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, YouPremPlaybackService::class.java).apply {
                action = ACTION_TOGGLE_PLAY_PAUSE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, YouPremPlaybackService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIconRes = if (state.isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val toggleLabel = if (state.isPlaying) "Pause" else "Play"

        val toggleAction = Notification.Action.Builder(
            Icon.createWithResource(this, toggleIconRes),
            toggleLabel,
            toggleIntent
        ).build()

        val stopAction = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
            "Close",
            stopIntent
        ).build()

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_yipyip)
            .setContentTitle(state.title.ifBlank { "Yipyip" })
            .setContentText(state.channelName.ifBlank { "Playing in background" })
            .setSubText("Yipyip")
            .setContentIntent(contentIntent)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setOngoing(state.isPlaying)
            .addAction(toggleAction)
            .addAction(stopAction)

        cachedThumbnail?.let { builder.setLargeIcon(it) }

        mediaSession?.sessionToken?.let { token ->
            builder.setStyle(
                Notification.MediaStyle()
                    .setMediaSession(token)
                    .setShowActionsInCompactView(0, 1)
            )
        }

        return builder.build()
    }

    private fun stopPlaybackAndSelf() {
        sharedController?.stopAndClear()
        if (isForeground) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            isForeground = false
        }
        stopSelf()
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Playback",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Media playback controls for Yipyip"
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    companion object {
        private const val TAG = "YipyipPlaybackService"
        private const val CHANNEL_ID = "yipyip_media_playback"
        private const val NOTIFICATION_ID = 4091
        const val ACTION_TOGGLE_PLAY_PAUSE = "com.jeiziproductions.yipyip.action.TOGGLE_PLAY_PAUSE"
        const val ACTION_STOP = "com.jeiziproductions.yipyip.action.STOP"

        @Volatile
        private var sharedController: YouPremPlayerController? = null

        fun peekController(): YouPremPlayerController? = sharedController

        fun ensureController(
            context: Context,
            onRefreshSource: suspend (videoUrl: String) -> PlaybackSource?,
            watchHistoryStore: WatchHistoryStore? = null
        ): YouPremPlayerController {
            val existing = sharedController
            if (existing != null) {
                existing.updateRefreshCallback(onRefreshSource)
                existing.updateWatchHistoryStore(watchHistoryStore)
                return existing
            }
            return YouPremPlayerController(
                context = context.applicationContext,
                onRefreshSource = onRefreshSource,
                watchHistoryStore = watchHistoryStore
            ).also { created ->
                sharedController = created
                Log.d(TAG, "Created single authoritative controller=${created.instanceId}")
            }
        }

        fun ensureForegroundStarted(context: Context): Boolean {
            val controller = sharedController ?: return false
            if (!controller.uiState.value.hasActiveMedia) return false
            val report = PlaybackCapabilities.detect(context)
            if (report.mode != PlaybackRuntimeMode.FULL_MEDIA_SUPPORT) {
                if (BuildConfig.DEBUG) {
                    Log.d(
                        "YipyipMediaCompat",
                        "Full media notification unavailable in current runtime; using limited playback mode (${report.reason})"
                    )
                }
                return false
            }
            val intent = Intent(context.applicationContext, YouPremPlaybackService::class.java)
            return try {
                ContextCompat.startForegroundService(context.applicationContext, intent)
                true
            } catch (e: SecurityException) {
                Log.w("YipyipMediaCompat", "Foreground service start denied: ${e.message}")
                false
            } catch (e: IllegalArgumentException) {
                Log.w("YipyipMediaCompat", "Playback service component unavailable: ${e.message}")
                false
            } catch (e: IllegalStateException) {
                Log.w("YipyipMediaCompat", "Foreground service start restricted in current lifecycle: ${e.message}")
                false
            }
        }

        fun stopAndClose(context: Context) {
            sharedController?.stopAndClear()
            val report = PlaybackCapabilities.detect(context)
            if (!report.serviceRegistered) return
            val intent = Intent(context.applicationContext, YouPremPlaybackService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.applicationContext.stopService(intent)
            } catch (e: SecurityException) {
                Log.w("YipyipMediaCompat", "Unable to stop playback service: ${e.message}")
            } catch (e: IllegalArgumentException) {
                Log.w("YipyipMediaCompat", "Playback service not registered on stop: ${e.message}")
            }
        }

        fun releaseAll(context: Context) {
            stopAndClose(context)
            val current = sharedController
            sharedController = null
            current?.release()
        }
    }
}
