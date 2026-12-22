package com.jeizi.youprem.player.controller

import android.util.Log
import androidx.media3.common.Format
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec

private const val COMPAT_TAG = "YouPremPlayer"

/**
 * Preflight check verifying that the loaded runtime's `MediaChunk` constructor matches
 * the signature expected by `media3-exoplayer-hls:1.7.1` BEFORE instantiating `HlsMediaSource`.
 *
 * Prevents fatal asynchronous `NoSuchMethodError` crashes inside companion/dev shells that
 * bundle a conflicting Media3 version while keeping HLS enabled normally when compatible.
 */
object HlsRuntimeCompat {
    val isHlsSupported: Boolean by lazy {
        val supported = runCatching {
            val mediaChunkClass = Class.forName("androidx.media3.exoplayer.source.chunk.MediaChunk")
            mediaChunkClass.getConstructor(
                DataSource::class.java,
                DataSpec::class.java,
                Format::class.java,
                Int::class.javaPrimitiveType,
                Any::class.java,
                Long::class.javaPrimitiveType,
                Long::class.javaPrimitiveType,
                Long::class.javaPrimitiveType
            )
            true
        }.getOrElse { error ->
            Log.w(
                COMPAT_TAG,
                "HLS disabled for this runtime due to Media3 MediaChunk mismatch: ${error.javaClass.simpleName}"
            )
            false
        }
        Log.d(COMPAT_TAG, "HlsRuntimeCompat.isHlsSupported=$supported")
        supported
    }
}
