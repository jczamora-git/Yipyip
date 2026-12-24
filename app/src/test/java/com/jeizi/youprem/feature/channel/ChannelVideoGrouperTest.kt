package com.jeizi.youprem.feature.channel

import com.jeizi.youprem.data.model.VideoSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

class ChannelVideoGrouperTest {

    private fun video(id: String, date: LocalDate?): VideoSummary = VideoSummary(
        id = id,
        url = "https://www.youtube.com/watch?v=$id",
        title = "Video $id",
        channelName = "Creator",
        channelUrl = "https://www.youtube.com/channel/UC1",
        thumbnailUrl = null,
        durationSeconds = 120L,
        viewCount = 1000L,
        uploadedText = date?.toString(),
        isLive = false,
        uploadTimestampMs = date?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
    )

    @Test
    fun groupsCurrentPreviousTwoMonthsEarlierAndYearsDynamically() {
        val today = LocalDate.of(2026, 12, 24)
        val input = listOf(
            video("dec1", LocalDate.of(2026, 12, 10)),
            video("nov1", LocalDate.of(2026, 11, 20)),
            video("oct1", LocalDate.of(2026, 10, 5)),
            video("jun1", LocalDate.of(2026, 6, 1)),
            video("y2025", LocalDate.of(2025, 8, 12)),
            video("unknown", null)
        )

        val sections = ChannelVideoGrouper.groupVideos(
            videos = input,
            today = today,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US
        )

        assertEquals(
            listOf("This Month", "November 2026", "October 2026", "Earlier This Year", "2025", "Other Uploads"),
            sections.map { it.title }
        )
    }

    @Test
    fun handlesJanuaryYearBoundaryCorrectly() {
        val today = LocalDate.of(2027, 1, 15)
        val input = listOf(
            video("jan27", LocalDate.of(2027, 1, 3)),
            video("dec26", LocalDate.of(2026, 12, 20)),
            video("nov26", LocalDate.of(2026, 11, 11)),
            video("may26", LocalDate.of(2026, 5, 2)),
            video("y2025", LocalDate.of(2025, 3, 1))
        )

        val sections = ChannelVideoGrouper.groupVideos(
            videos = input,
            today = today,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US
        )

        assertEquals(
            listOf("This Month", "December 2026", "November 2026", "2026", "2025"),
            sections.map { it.title }
        )
    }

    @Test
    fun deduplicatesVideosByStableId() {
        val today = LocalDate.of(2026, 12, 24)
        val input = listOf(
            video("dup1", LocalDate.of(2026, 12, 10)),
            video("dup1", LocalDate.of(2026, 12, 10)),
            video("uniq", LocalDate.of(2026, 12, 8))
        )
        val sections = ChannelVideoGrouper.groupVideos(input, today, ZoneOffset.UTC, Locale.US)
        assertEquals(1, sections.size)
        assertEquals(2, sections.first().videos.size)
    }

    @Test
    fun returnsEmptyWhenNoVideosProvided() {
        assertTrue(ChannelVideoGrouper.groupVideos(emptyList()).isEmpty())
    }
}
