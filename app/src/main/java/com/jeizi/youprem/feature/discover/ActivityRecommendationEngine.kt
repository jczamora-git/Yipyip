package com.jeizi.youprem.feature.discover

import com.jeizi.youprem.data.local.WatchHistoryEntry
import com.jeizi.youprem.data.model.VideoSummary
import java.util.Locale
import kotlin.math.exp

data class ScoredWatchSeed(
    val entry: WatchHistoryEntry,
    val score: Double
)

data class ScoredSearchSeed(
    val query: String,
    val frequency: Int,
    val score: Double
)

data class ActivityCandidate(
    val video: VideoSummary,
    val seedKey: String,
    val seedScore: Double
)

/**
 * Pure Kotlin local-first activity recommendation ranker.
 * Treats watch and search history as soft, optional signals only — never mutates
 * explicit user interests, followed creators, or pinned creators.
 */
object ActivityRecommendationEngine {
    const val ACTIVITY_WINDOW_MS = 30L * 24L * 60L * 60L * 1000L
    const val MIN_MEANINGFUL_WATCH_MS = 20_000L
    const val MIN_MEANINGFUL_PROGRESS = 0.15f
    const val MAX_WATCH_SEEDS = 3
    const val MAX_SEARCH_SEEDS = 3
    const val MAX_SHELF_VIDEOS = 12
    const val MAX_PER_CHANNEL = 2
    const val MAX_PER_SEED = 4

    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "that", "this", "from", "your", "you", "are",
        "was", "were", "have", "has", "had", "not", "but", "how", "what", "why",
        "official", "video", "full", "episode", "new", "best", "live", "part"
    )

    fun canonicalVideoKey(id: String?, url: String?): String {
        val cleanId = id?.trim().orEmpty()
        if (cleanId.isNotEmpty()) return cleanId
        val cleanUrl = url?.trim().orEmpty()
        if (cleanUrl.isEmpty()) return ""
        val vParam = Regex("[?&]v=([A-Za-z0-9_-]{6,})").find(cleanUrl)?.groupValues?.getOrNull(1)
        if (!vParam.isNullOrBlank()) return vParam
        val shortMatch = Regex("youtu\\.be/([A-Za-z0-9_-]{6,})").find(cleanUrl)?.groupValues?.getOrNull(1)
        return shortMatch?.takeIf { it.isNotBlank() } ?: cleanUrl
    }

    /**
     * Selects up to [maxSeeds] meaningful recent watch-history seeds within the last 30 days.
     * Brief accidental opens are ignored so they do not skew recommendations.
     */
    fun selectWatchSeeds(
        entries: List<WatchHistoryEntry>,
        nowMs: Long = System.currentTimeMillis(),
        maxSeeds: Int = MAX_WATCH_SEEDS
    ): List<ScoredWatchSeed> {
        if (entries.isEmpty() || maxSeeds <= 0) return emptyList()

        val recentMeaningful = entries.filter { entry ->
            val withinWindow = entry.lastWatchedAtMs > 0L && (nowMs - entry.lastWatchedAtMs) in 0L..ACTIVITY_WINDOW_MS
            val hasIdentity = entry.url.isNotBlank() && entry.title.isNotBlank()
            val meaningfulEngagement = entry.completed ||
                entry.lastPositionMs >= MIN_MEANINGFUL_WATCH_MS ||
                entry.progressFraction >= MIN_MEANINGFUL_PROGRESS
            withinWindow && hasIdentity && meaningfulEngagement
        }
        if (recentMeaningful.isEmpty()) return emptyList()

        val channelCounts = recentMeaningful
            .map { it.channelName.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()

        val topicCounts = mutableMapOf<String, Int>()
        recentMeaningful.forEach { entry ->
            extractTopicTokens(entry.title).forEach { token ->
                topicCounts[token] = (topicCounts[token] ?: 0) + 1
            }
        }

        val scored = recentMeaningful.map { entry ->
            val ageDays = ((nowMs - entry.lastWatchedAtMs).coerceAtLeast(0L)) / (24.0 * 60.0 * 60.0 * 1000.0)
            val recencyWeight = exp(-ageDays / 10.0)
            val engagementWeight = when {
                entry.completed -> 1.4
                entry.progressFraction >= 0.5f -> 1.2
                entry.progressFraction >= 0.25f -> 0.95
                else -> 0.7
            }
            val channelKey = entry.channelName.trim().lowercase(Locale.ROOT)
            val repeatedChannelBonus = ((channelCounts[channelKey] ?: 1) - 1).coerceAtMost(3) * 0.25
            val maxTopicFreq = extractTopicTokens(entry.title).maxOfOrNull { topicCounts[it] ?: 1 } ?: 1
            val repeatedTopicBonus = (maxTopicFreq - 1).coerceAtMost(3) * 0.2

            val total = (engagementWeight + repeatedChannelBonus + repeatedTopicBonus) * recencyWeight
            ScoredWatchSeed(entry = entry, score = total)
        }.sortedByDescending { it.score }

        val result = mutableListOf<ScoredWatchSeed>()
        val usedChannels = mutableSetOf<String>()
        val usedKeys = mutableSetOf<String>()

        // Pass 1: maximize uploader diversity.
        for (item in scored) {
            if (result.size >= maxSeeds) break
            val key = canonicalVideoKey(item.entry.id, item.entry.url)
            if (key.isEmpty() || key in usedKeys) continue
            val channel = item.entry.channelName.trim().lowercase(Locale.ROOT)
            if (channel.isNotEmpty() && !usedChannels.add(channel)) continue
            usedKeys.add(key)
            result.add(item)
        }

        // Pass 2: fill remaining slots if user mostly watched one creator.
        if (result.size < maxSeeds) {
            for (item in scored) {
                if (result.size >= maxSeeds) break
                val key = canonicalVideoKey(item.entry.id, item.entry.url)
                if (key.isEmpty() || !usedKeys.add(key)) continue
                result.add(item)
            }
        }

        return result
    }

    /**
     * Selects up to [maxSeeds] completed search-query seeds prioritizing repeated
     * topics and recency so a single unusual search cannot dominate recommendations.
     */
    fun selectSearchSeeds(
        recentQueries: List<String>,
        maxSeeds: Int = MAX_SEARCH_SEEDS
    ): List<ScoredSearchSeed> {
        if (recentQueries.isEmpty() || maxSeeds <= 0) return emptyList()

        data class QueryAggregate(
            val displayQuery: String,
            var count: Int,
            var bestRecencyIndex: Int
        )

        val aggregates = linkedMapOf<String, QueryAggregate>()
        recentQueries.forEachIndexed { index, raw ->
            val trimmed = raw.trim()
            if (trimmed.length < 2) return@forEachIndexed
            val norm = trimmed.lowercase(Locale.ROOT)
            val existing = aggregates[norm]
            if (existing == null) {
                aggregates[norm] = QueryAggregate(trimmed, count = 1, bestRecencyIndex = index)
            } else {
                existing.count++
                if (index < existing.bestRecencyIndex) {
                    existing.bestRecencyIndex = index
                }
            }
        }

        return aggregates.values.map { agg ->
            val recencyWeight = 1.0 / (1.0 + (agg.bestRecencyIndex * 0.22))
            val frequencyWeight = 1.0 + ((agg.count - 1).coerceAtMost(4) * 0.65)
            ScoredSearchSeed(
                query = agg.displayQuery,
                frequency = agg.count,
                score = frequencyWeight * recencyWeight
            )
        }.sortedByDescending { it.score }
            .take(maxSeeds)
    }

    /**
     * Ranks, deduplicates, filters already-watched videos, and enforces creator/seed
     * diversity so a single topic never dominates the shelf.
     */
    fun rankCandidates(
        candidates: List<ActivityCandidate>,
        watchedVideoKeys: Set<String>,
        maxItems: Int = MAX_SHELF_VIDEOS,
        maxPerChannel: Int = MAX_PER_CHANNEL,
        maxPerSeed: Int = MAX_PER_SEED
    ): List<VideoSummary> {
        if (candidates.isEmpty() || maxItems <= 0) return emptyList()

        val seenVideoKeys = mutableSetOf<String>()
        val channelCounts = mutableMapOf<String, Int>()
        val seedCounts = mutableMapOf<String, Int>()

        val sorted = candidates.sortedByDescending { it.seedScore }
        val output = mutableListOf<VideoSummary>()

        for (candidate in sorted) {
            if (output.size >= maxItems) break
            val video = candidate.video
            val key = canonicalVideoKey(video.id, video.url)
            if (key.isEmpty() || key in watchedVideoKeys || key in seenVideoKeys) continue

            val seedUsed = seedCounts[candidate.seedKey] ?: 0
            if (seedUsed >= maxPerSeed) continue

            val channelKey = video.channelName.trim().lowercase(Locale.ROOT)
            if (channelKey.isNotEmpty() && (channelCounts[channelKey] ?: 0) >= maxPerChannel) {
                continue
            }

            seenVideoKeys.add(key)
            seedCounts[candidate.seedKey] = seedUsed + 1
            if (channelKey.isNotEmpty()) {
                channelCounts[channelKey] = (channelCounts[channelKey] ?: 0) + 1
            }
            output.add(video)
        }

        return output
    }

    fun buildWatchFallbackQuery(entry: WatchHistoryEntry): String {
        val tokens = extractTopicTokens(entry.title).take(4)
        return when {
            tokens.isNotEmpty() -> tokens.joinToString(" ")
            entry.channelName.isNotBlank() -> entry.channelName.trim()
            else -> entry.title.trim().take(48)
        }
    }

    private fun extractTopicTokens(text: String): List<String> {
        return text.lowercase(Locale.ROOT)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && it !in STOP_WORDS }
            .distinct()
    }
}
