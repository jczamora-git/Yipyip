package com.jeizi.youprem.feature.watch

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.jeizi.youprem.core.design.AmoledBlack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

private val FallbackAtmosphereColor = Color(0xFF1A1628)
private val artworkColorCache = ConcurrentHashMap<String, Color>()

/**
 * Computes and caches a darkened, desaturated dominant atmosphere color from
 * the video's thumbnail artwork without adding extra Palette dependencies.
 */
@Composable
fun rememberArtworkAtmosphereColor(thumbnailUrl: String?): Color {
    val context = LocalContext.current
    var targetColor by remember(thumbnailUrl) {
        mutableStateOf(
            thumbnailUrl?.let { artworkColorCache[it] } ?: FallbackAtmosphereColor
        )
    }

    LaunchedEffect(thumbnailUrl) {
        if (thumbnailUrl.isNullOrBlank()) {
            targetColor = FallbackAtmosphereColor
            return@LaunchedEffect
        }
        artworkColorCache[thumbnailUrl]?.let { cached ->
            targetColor = cached
            return@LaunchedEffect
        }

        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(thumbnailUrl)
                    .size(48, 27)
                    .allowHardware(false)
                    .build()
                val result = SingletonImageLoader.get(context).execute(request)
                val bitmap = result.image?.toBitmap() ?: return@runCatching null
                sampleMutedDominantColor(bitmap)
            }.getOrNull()
        } ?: FallbackAtmosphereColor

        artworkColorCache[thumbnailUrl] = extracted
        targetColor = extracted
    }

    val animated by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 480),
        label = "watchAtmosphereColor"
    )
    return animated
}

/**
 * Subtle vertical atmospheric gradient rendered behind the Watch Page header
 * (never over the video pixels), fading smoothly into pure AMOLED black.
 */
@Composable
fun WatchAmbientBackground(
    atmosphereColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(340.dp)
            .background(
                Brush.verticalGradient(
                    0.0f to atmosphereColor.copy(alpha = 0.85f),
                    0.38f to atmosphereColor.copy(alpha = 0.42f),
                    0.75f to atmosphereColor.copy(alpha = 0.10f),
                    1.0f to AmoledBlack
                )
            )
    )
}

private fun sampleMutedDominantColor(bitmap: Bitmap): Color {
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) return FallbackAtmosphereColor

    var rSum = 0L
    var gSum = 0L
    var bSum = 0L
    var count = 0L

    val stepX = (width / 12).coerceAtLeast(1)
    val stepY = (height / 12).coerceAtLeast(1)

    var y = 0
    while (y < height) {
        var x = 0
        while (x < width) {
            val pixel = bitmap.getPixel(x, y)
            val a = android.graphics.Color.alpha(pixel)
            if (a > 128) {
                rSum += android.graphics.Color.red(pixel)
                gSum += android.graphics.Color.green(pixel)
                bSum += android.graphics.Color.blue(pixel)
                count++
            }
            x += stepX
        }
        y += stepY
    }

    if (count == 0L) return FallbackAtmosphereColor

    val avgColor = android.graphics.Color.rgb(
        (rSum / count).toInt(),
        (gSum / count).toInt(),
        (bSum / count).toInt()
    )

    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(avgColor, hsl)
    // Desaturate and darken so the atmosphere remains calm, cinematic, and AMOLED-friendly.
    hsl[1] = hsl[1].coerceAtMost(0.36f)
    hsl[2] = hsl[2].coerceIn(0.11f, 0.20f)
    return Color(ColorUtils.HSLToColor(hsl))
}
