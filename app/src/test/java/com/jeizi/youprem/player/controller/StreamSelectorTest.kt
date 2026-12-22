package com.jeizi.youprem.player.controller

import com.jeizi.youprem.data.model.AudioStreamFormat
import com.jeizi.youprem.data.model.PlaybackSource
import com.jeizi.youprem.data.model.VideoDetails
import com.jeizi.youprem.data.model.VideoStreamFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.stream.AudioTrackType
import java.util.Locale

class StreamSelectorTest {

    private fun baseDetails(
        isLive: Boolean = false,
        dashManifestUrl: String? = null,
        hlsManifestUrl: String? = null,
        muxedStreams: List<VideoStreamFormat> = emptyList(),
        videoOnlyStreams: List<VideoStreamFormat> = emptyList(),
        audioStreams: List<AudioStreamFormat> = emptyList()
    ) = VideoDetails(
        id = "abc123",
        url = "https://www.youtube.com/watch?v=abc123",
        title = "Sample",
        channelName = "Channel",
        channelUrl = null,
        channelAvatarUrl = null,
        thumbnailUrl = null,
        description = "",
        durationSeconds = 120,
        viewCount = 1000,
        uploadDateText = null,
        isLive = isLive,
        dashManifestUrl = dashManifestUrl,
        hlsManifestUrl = hlsManifestUrl,
        muxedStreams = muxedStreams,
        videoOnlyStreams = videoOnlyStreams,
        audioStreams = audioStreams
    )

    private val defaultVideo = VideoStreamFormat(
        url = "https://v/1080",
        formatName = "MPEG_4",
        mimeType = "video/mp4",
        resolution = "1080p",
        isVideoOnly = true,
        width = 1920,
        height = 1080,
        fps = 30
    )

    @Test
    fun selectsHlsForLiveStream() {
        val details = baseDetails(
            isLive = true,
            hlsManifestUrl = "https://example.com/live.m3u8",
            dashManifestUrl = "https://example.com/live.mpd"
        )
        val source = StreamSelector.selectBestPlaybackSource(details)
        assertTrue(source is PlaybackSource.Hls)
        assertEquals("https://example.com/live.m3u8", (source as PlaybackSource.Hls).manifestUrl)
    }

    @Test
    fun prefersAdaptiveMergedStreamsCappedAt1080p() {
        val details = baseDetails(
            videoOnlyStreams = listOf(
                VideoStreamFormat("https://v/2160", "WEBM", "video/webm", "2160p", true, 3840, 2160, 30),
                VideoStreamFormat("https://v/1080", "MPEG_4", "video/mp4", "1080p", true, 1920, 1080, 60),
                VideoStreamFormat("https://v/720", "MPEG_4", "video/mp4", "720p", true, 1280, 720, 30)
            ),
            audioStreams = listOf(
                AudioStreamFormat("https://a/opus", "WEBMA_OPUS", "audio/webm", 160),
                AudioStreamFormat("https://a/m4a", "M4A", "audio/mp4", 128)
            )
        )
        val source = StreamSelector.selectBestPlaybackSource(details, preferredLanguage = Locale.US)
        assertTrue(source is PlaybackSource.AdaptiveMerged)
        val merged = source as PlaybackSource.AdaptiveMerged
        assertEquals("https://v/1080", merged.videoUrl)
        assertEquals("https://a/m4a", merged.audioUrl)
    }

    @Test
    fun prioritizesOriginalOverDubbedRegardlessOfBitrateCodecOrOrder() {
        val details = baseDetails(
            videoOnlyStreams = listOf(defaultVideo),
            audioStreams = listOf(
                AudioStreamFormat(
                    url = "https://a/dubbed-en-mp4-high",
                    formatName = "M4A",
                    mimeType = "audio/mp4",
                    averageBitrateKbps = 256,
                    audioTrackType = AudioTrackType.DUBBED,
                    audioLocale = Locale.US,
                    audioTrackName = "English",
                    audioTrackId = "en.4"
                ),
                AudioStreamFormat(
                    url = "https://a/original-ja-opus-low",
                    formatName = "WEBMA_OPUS",
                    mimeType = "audio/webm",
                    averageBitrateKbps = 96,
                    audioTrackType = AudioTrackType.ORIGINAL,
                    audioLocale = Locale.JAPANESE,
                    audioTrackName = "Japanese original",
                    audioTrackId = "ja.10"
                )
            )
        )

        val source = StreamSelector.selectBestPlaybackSource(details, preferredLanguage = Locale.US)
        assertTrue(source is PlaybackSource.AdaptiveMerged)
        val merged = source as PlaybackSource.AdaptiveMerged
        assertEquals("https://v/1080", merged.videoUrl)
        assertEquals("https://a/original-ja-opus-low", merged.audioUrl)
        assertTrue(merged.label.contains("Japanese original"))
    }

    @Test
    fun picksHighestQualityCompatibleOriginalWhenMultipleOriginalStreamsExist() {
        val streams = listOf(
            AudioStreamFormat(
                url = "https://a/orig-opus-160",
                formatName = "WEBMA_OPUS",
                mimeType = "audio/webm",
                averageBitrateKbps = 160,
                audioTrackType = AudioTrackType.ORIGINAL,
                audioLocale = Locale.KOREAN,
                audioTrackName = "Korean original",
                audioTrackId = "ko.10"
            ),
            AudioStreamFormat(
                url = "https://a/orig-m4a-128",
                formatName = "M4A",
                mimeType = "audio/mp4",
                averageBitrateKbps = 128,
                audioTrackType = AudioTrackType.ORIGINAL,
                audioLocale = Locale.KOREAN,
                audioTrackName = "Korean original",
                audioTrackId = "ko.10"
            ),
            AudioStreamFormat(
                url = "https://a/dubbed-en-m4a-256",
                formatName = "M4A",
                mimeType = "audio/mp4",
                averageBitrateKbps = 256,
                audioTrackType = AudioTrackType.DUBBED,
                audioLocale = Locale.US,
                audioTrackName = "English",
                audioTrackId = "en.4"
            )
        )

        val selected = StreamSelector.pickBestAudioStream(streams, preferredLanguage = Locale.US)
        assertEquals("https://a/orig-m4a-128", selected?.url)
    }

    @Test
    fun fallsBackToPreferredLanguageWhenOriginalUnavailable() {
        val streams = listOf(
            AudioStreamFormat(
                url = "https://a/fr-dubbed",
                formatName = "M4A",
                mimeType = "audio/mp4",
                averageBitrateKbps = 256,
                audioTrackType = AudioTrackType.DUBBED,
                audioLocale = Locale.FRENCH,
                audioTrackName = "French",
                audioTrackId = "fr.4"
            ),
            AudioStreamFormat(
                url = "https://a/en-us-descriptive",
                formatName = "M4A",
                mimeType = "audio/mp4",
                averageBitrateKbps = 256,
                audioTrackType = AudioTrackType.DESCRIPTIVE,
                audioLocale = Locale.US,
                audioTrackName = "English (descriptive)",
                audioTrackId = "en-US.2"
            ),
            AudioStreamFormat(
                url = "https://a/en-us-dubbed",
                formatName = "M4A",
                mimeType = "audio/mp4",
                averageBitrateKbps = 128,
                audioTrackType = AudioTrackType.DUBBED,
                audioLocale = Locale.US,
                audioTrackName = "English (US)",
                audioTrackId = "en-US.4"
            ),
            AudioStreamFormat(
                url = "https://a/es-dubbed",
                formatName = "M4A",
                mimeType = "audio/mp4",
                averageBitrateKbps = 192,
                audioTrackType = AudioTrackType.DUBBED,
                audioLocale = Locale("es"),
                audioTrackName = "Spanish",
                audioTrackId = "es.4"
            )
        )

        val selected = StreamSelector.pickBestAudioStream(streams, preferredLanguage = Locale.US)
        assertEquals("https://a/en-us-dubbed", selected?.url)
    }

    @Test
    fun handlesMissingAndNullMetadataSafely() {
        val streams = listOf(
            AudioStreamFormat(
                url = "https://a/unknown-opus-160",
                formatName = "WEBMA_OPUS",
                mimeType = "audio/webm",
                averageBitrateKbps = 160,
                audioTrackType = null,
                audioLocale = null,
                audioTrackName = null,
                audioTrackId = null
            ),
            AudioStreamFormat(
                url = "https://a/unknown-m4a-128",
                formatName = "M4A",
                mimeType = "audio/mp4",
                averageBitrateKbps = 128,
                audioTrackType = null,
                audioLocale = null,
                audioTrackName = null,
                audioTrackId = null
            ),
            AudioStreamFormat(
                url = "https://a/descriptive-m4a-256",
                formatName = "M4A",
                mimeType = "audio/mp4",
                averageBitrateKbps = 256,
                audioTrackType = AudioTrackType.DESCRIPTIVE,
                audioLocale = null,
                audioTrackName = "",
                audioTrackId = ""
            )
        )

        val selected = StreamSelector.pickBestAudioStream(streams, preferredLanguage = Locale.JAPAN)
        assertEquals("https://a/unknown-m4a-128", selected?.url)
    }

    @Test
    fun prefersSecondaryOrUntypedOverDubbedWhenNoOriginalOrLocaleMatch() {
        val streams = listOf(
            AudioStreamFormat(
                url = "https://a/dubbed-de",
                formatName = "M4A",
                mimeType = "audio/mp4",
                averageBitrateKbps = 256,
                audioTrackType = AudioTrackType.DUBBED,
                audioLocale = Locale.GERMAN,
                audioTrackName = "German",
                audioTrackId = "de.4"
            ),
            AudioStreamFormat(
                url = "https://a/secondary-it",
                formatName = "M4A",
                mimeType = "audio/mp4",
                averageBitrateKbps = 128,
                audioTrackType = AudioTrackType.SECONDARY,
                audioLocale = Locale.ITALIAN,
                audioTrackName = "Italian",
                audioTrackId = "it.1"
            )
        )

        val selected = StreamSelector.pickBestAudioStream(streams, preferredLanguage = Locale.JAPAN)
        assertEquals("https://a/secondary-it", selected?.url)
    }

    @Test
    fun fallsBackToProgressiveMuxedWhenNoAudioOnlyAvailable() {
        val details = baseDetails(
            videoOnlyStreams = listOf(
                VideoStreamFormat("https://v/1080", "MPEG_4", "video/mp4", "1080p", true, 1920, 1080, 30)
            ),
            muxedStreams = listOf(
                VideoStreamFormat("https://m/720", "MPEG_4", "video/mp4", "720p", false, 1280, 720, 30)
            )
        )
        val source = StreamSelector.selectBestPlaybackSource(details)
        assertTrue(source is PlaybackSource.ProgressiveMuxed)
        assertEquals("https://m/720", (source as PlaybackSource.ProgressiveMuxed).videoUrl)
    }

    @Test
    fun returnsNullWhenNoPlayableStreamExists() {
        val details = baseDetails()
        assertNull(StreamSelector.selectBestPlaybackSource(details))
    }
}
