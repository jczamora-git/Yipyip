package com.jeizi.youprem.player.controller

import com.jeizi.youprem.data.model.AudioStreamFormat
import com.jeizi.youprem.data.model.PlaybackSource
import com.jeizi.youprem.data.model.VideoDetails
import com.jeizi.youprem.data.model.VideoStreamFormat
import org.schabi.newpipe.extractor.stream.AudioTrackType
import java.util.Locale

/**
 * Pure selection logic that maps extracted stream formats into a [PlaybackSource]
 * for Media3 ExoPlayer without assuming every stream contains both audio and video.
 */
object StreamSelector {
    private const val PREFERRED_MAX_HEIGHT = 1080

    fun selectBestPlaybackSource(
        details: VideoDetails,
        preferredLanguage: Locale? = Locale.getDefault(),
        avoidHls: Boolean = !HlsRuntimeCompat.isHlsSupported
    ): PlaybackSource? {
        if (details.isLive) {
            if (avoidHls) {
                details.dashManifestUrl?.takeIf { it.isNotBlank() }?.let {
                    return PlaybackSource.Dash(manifestUrl = it, label = "DASH Live")
                }
            } else {
                details.hlsManifestUrl?.takeIf { it.isNotBlank() }?.let {
                    return PlaybackSource.Hls(manifestUrl = it, label = "HLS Live")
                }
                details.dashManifestUrl?.takeIf { it.isNotBlank() }?.let {
                    return PlaybackSource.Dash(manifestUrl = it, label = "DASH Live")
                }
            }
        }

        val bestVideoOnly = pickBestVideoStream(details.videoOnlyStreams)
        val bestAudio = pickBestAudioStream(details.audioStreams, preferredLanguage)
        if (bestVideoOnly != null && bestAudio != null) {
            return buildAdaptiveSource(bestVideoOnly, bestAudio)
        }

        val bestMuxed = pickBestVideoStream(details.muxedStreams)
        if (bestMuxed != null) {
            return PlaybackSource.ProgressiveMuxed(
                videoUrl = bestMuxed.url,
                mimeType = bestMuxed.mimeType,
                label = "${bestMuxed.resolution} ${bestMuxed.formatName}"
            )
        }

        // Prefer DASH over HLS when both exist to reduce exposure to HLS chunk incompatibilities.
        details.dashManifestUrl?.takeIf { it.isNotBlank() }?.let {
            return PlaybackSource.Dash(manifestUrl = it, label = "DASH")
        }

        if (!avoidHls) {
            details.hlsManifestUrl?.takeIf { it.isNotBlank() }?.let {
                return PlaybackSource.Hls(manifestUrl = it, label = "HLS")
            }
        }

        return null
    }

    /**
     * Selects one distinct, supported fallback [PlaybackSource] from [details] while
     * excluding every URL in [rejectedUrls]. Preserves [preferredAudio] (or original
     * audio track priority) when falling back to another adaptive video-only stream.
     */
    fun selectFallbackPlaybackSource(
        details: VideoDetails,
        rejectedUrls: Set<String>,
        preferredAudio: AudioStreamFormat? = null,
        preferredLanguage: Locale? = Locale.getDefault(),
        avoidHls: Boolean = !HlsRuntimeCompat.isHlsSupported
    ): PlaybackSource? {
        val validAudio = preferredAudio?.takeIf { it.url.isNotBlank() && it.url !in rejectedUrls }
            ?: pickBestAudioStream(
                details.audioStreams.filter { it.url.isNotBlank() && it.url !in rejectedUrls },
                preferredLanguage
            )

        // 1. Try a distinct adaptive video-only stream (prefer different resolution/codec).
        if (validAudio != null) {
            val alternateVideoOnly = details.videoOnlyStreams
                .filter { it.url.isNotBlank() && it.url !in rejectedUrls }
                .sortedWith(
                    compareByDescending<VideoStreamFormat> { it.height in 1..PREFERRED_MAX_HEIGHT }
                        .thenByDescending { it.mimeType.contains("mp4", ignoreCase = true) }
                        .thenByDescending { it.height }
                        .thenByDescending { it.fps }
                )
                .firstOrNull()
            if (alternateVideoOnly != null) {
                return buildAdaptiveSource(alternateVideoOnly, validAudio)
            }
        }

        // 2. Try a distinct progressive muxed stream.
        val alternateMuxed = details.muxedStreams
            .filter { it.url.isNotBlank() && it.url !in rejectedUrls }
            .let(::pickBestVideoStream)
        if (alternateMuxed != null) {
            return PlaybackSource.ProgressiveMuxed(
                videoUrl = alternateMuxed.url,
                mimeType = alternateMuxed.mimeType,
                label = "${alternateMuxed.resolution} ${alternateMuxed.formatName}"
            )
        }

        // 3. Try a distinct DASH manifest.
        details.dashManifestUrl
            ?.takeIf { it.isNotBlank() && it !in rejectedUrls }
            ?.let { return PlaybackSource.Dash(manifestUrl = it, label = "DASH") }

        // 4. Try a distinct HLS manifest if runtime supports HLS.
        if (!avoidHls) {
            details.hlsManifestUrl
                ?.takeIf { it.isNotBlank() && it !in rejectedUrls }
                ?.let { return PlaybackSource.Hls(manifestUrl = it, label = "HLS") }
        }

        return null
    }

    /**
     * Returns deduplicated real video quality options (highest resolution first),
     * preferring MP4-compatible streams when multiple codecs exist for the same height.
     */
    fun availableVideoQualities(details: VideoDetails): List<VideoStreamFormat> {
        val pool = if (details.videoOnlyStreams.isNotEmpty() && details.audioStreams.isNotEmpty()) {
            details.videoOnlyStreams
        } else {
            details.muxedStreams
        }
        return pool
            .sortedWith(
                compareByDescending<VideoStreamFormat> { it.height }
                    .thenByDescending { it.mimeType.contains("mp4", ignoreCase = true) }
                    .thenByDescending { it.fps }
            )
            .distinctBy { it.height to (it.fps >= 50) }
    }

    /**
     * Returns deduplicated real audio tracks sorted with [AudioTrackType.ORIGINAL] first.
     */
    fun availableAudioTracks(
        details: VideoDetails,
        preferredLanguage: Locale? = Locale.getDefault()
    ): List<AudioStreamFormat> {
        if (details.audioStreams.isEmpty()) return emptyList()
        val targetLang = preferredLanguage?.language?.takeIf { it.isNotBlank() }?.lowercase(Locale.ROOT)
        val targetCountry = preferredLanguage?.country?.takeIf { it.isNotBlank() }?.lowercase(Locale.ROOT)

        return details.audioStreams
            .sortedWith(
                compareBy<AudioStreamFormat> { audioTierRank(it, targetLang, targetCountry) }
                    .thenByDescending { it.mimeType.contains("mp4", ignoreCase = true) }
                    .thenByDescending { it.averageBitrateKbps }
            )
            .distinctBy { stream ->
                val trackKey = stream.audioTrackId?.takeIf { it.isNotBlank() }
                    ?: "${stream.audioTrackType?.name ?: "UNKNOWN"}:${stream.audioLocale?.toLanguageTag() ?: "none"}:${stream.audioTrackName.orEmpty()}"
                trackKey
            }
    }

    fun buildSourceForSelection(
        details: VideoDetails,
        videoStream: VideoStreamFormat?,
        audioStream: AudioStreamFormat?,
        preferredLanguage: Locale? = Locale.getDefault()
    ): PlaybackSource? {
        if (videoStream != null && !videoStream.isVideoOnly) {
            return PlaybackSource.ProgressiveMuxed(
                videoUrl = videoStream.url,
                mimeType = videoStream.mimeType,
                label = "${videoStream.resolution} ${videoStream.formatName}"
            )
        }
        val resolvedVideo = videoStream ?: pickBestVideoStream(details.videoOnlyStreams)
        val resolvedAudio = audioStream ?: pickBestAudioStream(details.audioStreams, preferredLanguage)
        if (resolvedVideo != null && resolvedAudio != null) {
            return buildAdaptiveSource(resolvedVideo, resolvedAudio)
        }
        return selectBestPlaybackSource(details, preferredLanguage)
    }

    private fun buildAdaptiveSource(
        video: VideoStreamFormat,
        audio: AudioStreamFormat
    ): PlaybackSource.AdaptiveMerged {
        val audioLabel = formatAudioLabel(audio)
        return PlaybackSource.AdaptiveMerged(
            videoUrl = video.url,
            videoMimeType = video.mimeType,
            audioUrl = audio.url,
            audioMimeType = audio.mimeType,
            label = "${video.resolution} ${video.formatName} + $audioLabel"
        )
    }

    /**
     * Selects the best audio stream using strict priority:
     * 1. [AudioTrackType.ORIGINAL] (over bitrate, codec, or stream order)
     * 2. Tracks matching [preferredLanguage] (when no original track exists)
     * 3. Non-dubbed/non-descriptive tracks (untyped or secondary) before dubbed/descriptive
     * Within the same priority tier, prefer MP4-compatible MIME type, then highest bitrate.
     */
    internal fun pickBestAudioStream(
        streams: List<AudioStreamFormat>,
        preferredLanguage: Locale? = null
    ): AudioStreamFormat? {
        if (streams.isEmpty()) return null

        val targetLang = preferredLanguage?.language?.takeIf { it.isNotBlank() }?.lowercase(Locale.ROOT)
        val targetCountry = preferredLanguage?.country?.takeIf { it.isNotBlank() }?.lowercase(Locale.ROOT)

        return streams.sortedWith(
            compareBy<AudioStreamFormat> { audioTierRank(it, targetLang, targetCountry) }
                .thenByDescending { it.mimeType.contains("mp4", ignoreCase = true) }
                .thenByDescending { it.averageBitrateKbps }
        ).firstOrNull()
    }

    private fun audioTierRank(
        stream: AudioStreamFormat,
        targetLang: String?,
        targetCountry: String?
    ): Int {
        if (stream.audioTrackType == AudioTrackType.ORIGINAL) {
            return 0
        }

        val streamLang = stream.audioLocale?.language?.takeIf { it.isNotBlank() }?.lowercase(Locale.ROOT)
        val streamCountry = stream.audioLocale?.country?.takeIf { it.isNotBlank() }?.lowercase(Locale.ROOT)
        val matchesLanguage = targetLang != null && streamLang == targetLang
        val matchesExactLocale = matchesLanguage && targetCountry != null && streamCountry == targetCountry

        if (matchesExactLocale) {
            return when (stream.audioTrackType) {
                AudioTrackType.DESCRIPTIVE -> 2
                else -> 1
            }
        }

        if (matchesLanguage) {
            return when (stream.audioTrackType) {
                AudioTrackType.DESCRIPTIVE -> 4
                else -> 3
            }
        }

        return when (stream.audioTrackType) {
            null, AudioTrackType.SECONDARY -> 5
            AudioTrackType.DUBBED -> 6
            AudioTrackType.DESCRIPTIVE -> 7
            AudioTrackType.ORIGINAL -> 0
        }
    }

    fun formatAudioLabel(audio: AudioStreamFormat): String {
        val trackInfo = audio.audioTrackName?.takeIf { it.isNotBlank() }
            ?: audio.audioLocale?.takeIf { it.language.isNotBlank() }?.displayLanguage
                ?.takeIf { it.isNotBlank() }
        val typeSuffix = when (audio.audioTrackType) {
            AudioTrackType.ORIGINAL -> "Original"
            AudioTrackType.DUBBED -> "Dubbed"
            AudioTrackType.DESCRIPTIVE -> "Descriptive"
            AudioTrackType.SECONDARY -> "Secondary"
            null -> null
        }
        val descriptor = when {
            trackInfo != null && typeSuffix != null && !trackInfo.contains(typeSuffix, ignoreCase = true) ->
                "$trackInfo • $typeSuffix"
            trackInfo != null -> trackInfo
            typeSuffix != null -> typeSuffix
            else -> null
        }
        return if (descriptor != null) {
            "${audio.formatName} ($descriptor)"
        } else {
            audio.formatName
        }
    }

    private fun pickBestVideoStream(streams: List<VideoStreamFormat>): VideoStreamFormat? {
        if (streams.isEmpty()) return null
        val withinCap = streams.filter { it.height in 1..PREFERRED_MAX_HEIGHT }
        val candidates = if (withinCap.isNotEmpty()) withinCap else streams

        return candidates.sortedWith(
            compareByDescending<VideoStreamFormat> { it.mimeType.contains("mp4", ignoreCase = true) }
                .thenByDescending { it.height }
                .thenByDescending { it.fps }
        ).firstOrNull()
    }
}
