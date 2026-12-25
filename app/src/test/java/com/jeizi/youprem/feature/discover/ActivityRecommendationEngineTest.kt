package com.jeizi.youprem.feature.discover

import com.jeizi.youprem.data.local.WatchHistoryEntry
import com.jeizi.youprem.data.model.VideoSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityRecommendationEngineTest {

    private val now = 1_760_000_000_000L
    private val oneDayMs = 24L * 60L * 60L * 1000L

    private fun watchEntry(
        id: String,
        title: String,
        channel: String,
        ageDays: Long = 1L,
        durationSeconds: Long = 600L,
        lastPositionMs: Long = 300_000L,
        completed: Boolean = false
    ) = WatchHistoryEntry(
        id = id,
        url = "https://www.youtube.com/watch?v=$id",
        title = title,
        thumbnailUrl = null,
        channelName = channel,
        durationSeconds = durationSeconds,
        lastWatchedAtMs = now - (ageDays * oneDayMs),
        lastPositionMs = lastPositionMs,
        completed = completed,
        isLive = false
    )

    private fun video(id: String, channel: String) = VideoSummary(
        id = id,
        url = "https://www.youtube.com/watch?v=$id",
        title = "Video $id",
        channelName = channel,
        channelUrl = null,
        thumbnailUrl = null,
        durationSeconds = 300L,
        viewCount = 1000L,
        uploadedText = null,
        isLive = false
    )

    @Test
    fun excludesBriefAccidentalOpensAndEntriesOlderThan30Days() {
        val entries = listOf(
            watchEntry("accidental", "Accidental Tap", "ChanA", ageDays = 0L, lastPositionMs = 4_000L, completed = false),
            watchEntry("old", "Old Video", "ChanB", ageDays = 45L, lastPositionMs = 500_000L, completed = true),
            watchEntry("good", "Kotlin Coroutines Deep Dive", "ChanC", ageDays = 2L, lastPositionMs = 500_000L, completed = true)
        )

        val seeds = ActivityRecommendationEngine.selectWatchSeeds(entries, nowMs = now)
        assertEquals(1, seeds.size)
        assertEquals("good", seeds.first().entry.id)
    }

    @Test
    fun prioritizesRecencyAndCompletedWatches() {
        val entries = listOf(
            watchEntry("older", "Android Architecture", "ChanA", ageDays = 18L, lastPositionMs = 200_000L, completed = false),
            watchEntry("recentCompleted", "Compose Animations Guide", "ChanB", ageDays = 1L, lastPositionMs = 600_000L, completed = true)
        )

        val seeds = ActivityRecommendationEngine.selectWatchSeeds(entries, nowMs = now)
        assertEquals("recentCompleted", seeds.first().entry.id)
    }

    @Test
    fun boostsRepeatedSearchTopicsOverSingleSearches() {
        val queries = listOf(
            "random one off",
            "jetpack compose",
            "kotlin flow",
            "Jetpack Compose"
        )

        val seeds = ActivityRecommendationEngine.selectSearchSeeds(queries, maxSeeds = 3)
        assertEquals("jetpack compose", seeds.first().query.lowercase())
        assertEquals(2, seeds.first().frequency)
    }

    @Test
    fun deduplicatesExcludesWatchedAndEnforcesDiversity() {
        val candidates = listOf(
            ActivityCandidate(video("watched1", "ChanA"), "seed1", 10.0),
            ActivityCandidate(video("v1", "ChanA"), "seed1", 9.0),
            ActivityCandidate(video("v1", "ChanA"), "seed2", 8.5), // duplicate id
            ActivityCandidate(video("v2", "ChanA"), "seed1", 8.0),
            ActivityCandidate(video("v3", "ChanA"), "seed1", 7.5), // exceeds maxPerChannel=2
            ActivityCandidate(video("v4", "ChanB"), "seed2", 7.0)
        )

        val ranked = ActivityRecommendationEngine.rankCandidates(
            candidates = candidates,
            watchedVideoKeys = setOf("watched1"),
            maxItems = 10,
            maxPerChannel = 2,
            maxPerSeed = 4
        )

        val ids = ranked.map { it.id }
        assertFalse("watched1" in ids)
        assertEquals(listOf("v1", "v2", "v4"), ids)
    }

    @Test
    fun returnsEmptyListsWhenHistoriesAreEmpty() {
        assertTrue(ActivityRecommendationEngine.selectWatchSeeds(emptyList(), nowMs = now).isEmpty())
        assertTrue(ActivityRecommendationEngine.selectSearchSeeds(emptyList()).isEmpty())
        assertTrue(ActivityRecommendationEngine.rankCandidates(emptyList(), emptySet()).isEmpty())
    }
}
