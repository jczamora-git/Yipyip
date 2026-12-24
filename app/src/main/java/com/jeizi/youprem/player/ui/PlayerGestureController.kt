package com.jeizi.youprem.player.ui

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeizi.youprem.core.design.Formatters
import com.jeizi.youprem.core.design.PlayerLavender
import com.jeizi.youprem.core.design.TextPrimary
import com.jeizi.youprem.core.design.TextSecondary
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Authoritative single-owner gesture state for a player touch interaction.
 * Prevents competing gestures from firing during the same pointer sequence.
 */
enum class PlayerGestureMode {
    IDLE,
    PENDING,
    VERTICAL_BRIGHTNESS,
    VERTICAL_VOLUME,
    TEMPORARY_SPEED,
    SPEED_PIN,
    PRECISE_SEEK,
    LOCKED
}

/**
 * Platform adapter for window-scoped brightness (no WRITE_SETTINGS permission)
 * and Android STREAM_MUSIC media volume.
 */
object PlayerHardwareControls {
    const val MIN_BRIGHTNESS = 0.01f
    const val MAX_BRIGHTNESS = 1.0f

    fun readEffectiveBrightness(activity: Activity?): Float {
        if (activity == null) return 0.5f
        val windowVal = activity.window.attributes.screenBrightness
        if (windowVal in MIN_BRIGHTNESS..MAX_BRIGHTNESS) {
            return windowVal
        }
        val systemVal = runCatching {
            Settings.System.getInt(
                activity.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS
            ) / 255f
        }.getOrDefault(0.5f)
        return systemVal.coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS)
    }

    fun applyWindowBrightness(activity: Activity?, brightness: Float) {
        if (activity == null || activity.isFinishing || activity.isDestroyed) return
        val window = activity.window
        val lp = window.attributes
        val clamped = brightness.coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS)
        if (abs(lp.screenBrightness - clamped) > 0.002f) {
            lp.screenBrightness = clamped
            window.attributes = lp
        }
    }

    fun restoreWindowBrightness(activity: Activity?, originalBrightness: Float?) {
        if (activity == null || activity.isFinishing || activity.isDestroyed) return
        val window = activity.window
        val lp = window.attributes
        lp.screenBrightness = originalBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        window.attributes = lp
    }

    fun readVolumeState(context: Context): Pair<Int, Int> {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return 0 to 15
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        return current to max
    }

    fun applyVolumeStep(context: Context, step: Int, maxStep: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val clamped = step.coerceIn(0, maxStep)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0)
    }

    /**
     * Bounded adaptive horizontal seek sensitivity:
     * - Short videos (<= 5 min) allow fine adjustment (~60-90s per full width)
     * - Medium videos (5-30 min) map full width to ~180s
     * - Long videos (30+ min) cap full width smoothly up to 15 min
     */
    fun computePreciseSeekTarget(
        originPositionMs: Long,
        durationMs: Long,
        deltaXPx: Float,
        containerWidthPx: Float
    ): Long {
        if (durationMs <= 0L) return originPositionMs.coerceAtLeast(0L)
        val safeWidth = containerWidthPx.coerceAtLeast(1f)
        val fullWidthSpanMs = when {
            durationMs <= 5 * 60_000L -> (durationMs * 0.45f).toLong().coerceIn(45_000L, 90_000L)
            durationMs <= 30 * 60_000L -> 180_000L
            else -> (durationMs * 0.12f).toLong().coerceIn(180_000L, 900_000L)
        }
        val offsetMs = ((deltaXPx / safeWidth) * fullWidthSpanMs).toLong()
        return (originPositionMs + offsetMs).coerceIn(0L, durationMs)
    }

    fun formatSignedOffset(deltaMs: Long): String {
        val sign = if (deltaMs >= 0L) "+" else "-"
        return "$sign${Formatters.formatDurationMillis(abs(deltaMs))}"
    }
}

@Composable
fun VerticalGestureIndicator(
    visible: Boolean,
    fraction: Float,
    isBrightness: Boolean,
    modifier: Modifier = Modifier
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val percent = (clamped * 100f).roundToInt()

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(180)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .width(58.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(vertical = 14.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = when {
                    isBrightness -> Icons.Default.BrightnessHigh
                    percent == 0 -> Icons.AutoMirrored.Filled.VolumeOff
                    else -> Icons.AutoMirrored.Filled.VolumeUp
                },
                contentDescription = if (isBrightness) "Brightness" else "Volume",
                tint = TextPrimary,
                modifier = Modifier.size(22.dp)
            )
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(104.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(clamped)
                        .clip(RoundedCornerShape(50))
                        .background(PlayerLavender)
                )
            }
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun PreciseSeekOverlay(
    visible: Boolean,
    targetPositionMs: Long,
    deltaMs: Long,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(160)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(Color.Black.copy(alpha = 0.78f))
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = Formatters.formatDurationMillis(targetPositionMs),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 24.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = PlayerHardwareControls.formatSignedOffset(deltaMs),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = PlayerLavender,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Release to seek",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = TextSecondary
            )
        }
    }
}
