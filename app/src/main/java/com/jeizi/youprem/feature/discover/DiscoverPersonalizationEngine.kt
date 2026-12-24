package com.jeizi.youprem.feature.discover

import com.jeizi.youprem.data.local.InterestPreferences
import com.jeizi.youprem.data.local.WatchHistoryEntry
import com.jeizi.youprem.data.model.FollowedCreator
import com.jeizi.youprem.data.model.InterestCatalog
import com.jeizi.youprem.data.model.VideoSummary

data class InterestShelfPlan(
    val interestId: String,
    val title: String,
    val subtitle: String?,
    val query: String
)

data class RankedVideoCandidate(
    val video: VideoSummary,
    val sourceGroup: String,
    val isFromFollowedCreator: Boolean = false,
    val matchedInterestId: String? = null,
    val matchedSubtopic: Boolean = false,
    val localScore: Double = 0.0
)

/**
 * Pure local-first query mapping and deterministic ranking helpers for Discover.
 *
 * Ranking weights (starting weights, computed strictly locally — never claimed
 * to come from YouTube):
 * - Followed creator relevance: 40%
 * - Interest & subtopic relevance: 30%
 * - Local viewing preferences (history affinity / unwatched bonus): 20%
 * - General discovery & diversity: 10%
 */
object DiscoverPersonalizationEngine {

    private const val WEIGHT_FOLLOWED_CREATOR = 0.40
    private const val WEIGHT_INTEREST_RELEVANCE = 0.30
    private const val WEIGHT_LOCAL_HISTORY = 0.20
    private const val WEIGHT_DISCOVERY_DIVERSITY = 0.10

    fun canonicalKey(video: VideoSummary): String {
        val id = video.id.trim()
        if (id.isNotEmpty() && !id.startsWith("http")) return id
        val vParam = Regex("[?&]v=([A-Za-z0-9_-]{6,})").find(video.url)?.groupValues?.getOrNull(1)
        if (!vParam.isNullOrBlank()) return vParam
        val shortMatch = Regex("youtu\\.be/([A-Za-z0-9_-]{6,})").find(video.url)?.groupValues?.getOrNull(1)
        if (!shortMatch.isNullOrBlank()) return shortMatch
        return video.url.trim()
    }

    /**
     * Converts saved interest IDs and subtopic IDs into dynamic Discover shelf plans.
     * Never hardcodes a particular user's choices.
     */
    fun buildInterestShelfPlans(preferences: InterestPreferences): List<InterestShelfPlan> {
        if (preferences.selectedInterestIds.isEmpty()) return emptyList()

        return InterestCatalog.ALL_INTERESTS
            .filter { it.id in preferences.selectedInterestIds }
            .map { category ->
                val selectedSubtopics = category.subtopics.filter {
                    it.id in preferences.selectedSubtopicIds
                }
                val customTopics = preferences.customTopicsFor(category.id)
                val primaryQuery = when {
                    customTopics.isNotEmpty() -> {
                        val subHint = selectedSubtopics.firstOrNull()?.label
                        val lead = customTopics.take(2).joinToString(" ")
                        if (!subHint.isNullOrBlank()) "$lead $subHint" else "${category.label} $lead"
                    }
                    selectedSubtopics.isNotEmpty() -> {
                        val subtopicTerms = selectedSubtopics.take(2).joinToString(" ") { it.label }
                        "${category.label} $subtopicTerms"
                    }
                    else -> defaultQueryForInterest(category.id, category.label)
                }
                val title = shelfTitleForInterest(category.id, category.label)
                val subtitleTerms = (customTopics + selectedSubtopics.map { it.label }).take(3)
                val subtitle = subtitleTerms.takeIf { it.isNotEmpty() }?.joinToString(" · ")
                InterestShelfPlan(
                    interestId = category.id,
                    title = title,
                    subtitle = subtitle,
                    query = primaryQuery
                )
            }
    }

    /**
     * Builds dynamic category pills prioritizing saved interests when present,
     * otherwise returning the default public Discover categories.
     */
    fun buildCategoryPills(preferences: InterestPreferences): List<DiscoverCategory> {
        if (preferences.selectedInterestIds.isEmpty()) return DISCOVER_CATEGORIES

        val selectedCategories = InterestCatalog.ALL_INTERESTS
            .filter { it.id in preferences.selectedInterestIds }
            .map { category ->
                DiscoverCategory(
                    id = category.id,
                    label = category.label,
                    searchQuery = defaultQueryForInterest(category.id, category.label)
                )
            }

        val extras = DISCOVER_CATEGORIES.filterNot { fallback ->
            selectedCategories.any { it.id == fallback.id || it.label.equals(fallback.label, ignoreCase = true) }
        }.take(2)

        return selectedCategories + extras
    }

    /**
     * Ranks and diversifies candidate videos for the Featured carousel using
     * deterministic local scoring with Phase 5D recent-featured rotation.
     * Deduplicates by canonical video ID/URL and never permanently blacklists videos.
     */
    fun selectFeaturedVideos(
        followedVideos: List<VideoSummary>,
        interestVideosById: Map<String, List<VideoSummary>>,
        generalVideos: List<VideoSummary>,
        followedCreators: List<FollowedCreator>,
        preferences: InterestPreferences,
        watchHistory: List<WatchHistoryEntry>,
        recentlyFeaturedIds: Set<String> = emptySet(),
        maxCount: Int = 5,
        nowMs: Long = System.currentTimeMillis()
    ): List<VideoSummary> {
        val followedUrls = followedCreators.mapTo(mutableSetOf()) { it.url.trim().lowercase() }
        val followedNames = followedCreators.mapTo(mutableSetOf()) { it.name.trim().lowercase() }
        val historyByKey = watchHistory.associateBy {
            it.id.ifBlank { canonicalKey(it.toVideoSummary()) }
        }
        val historyChannelAffinity = watchHistory
            .map { it.channelName.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()

        val selectedSubtopicKeywords = buildSet {
            InterestCatalog.ALL_INTERESTS
                .filter { it.id in preferences.selectedInterestIds }
                .forEach { category ->
                    category.subtopics
                        .filter { it.id in preferences.selectedSubtopicIds }
                        .flatMap { it.label.lowercase().split(" ", "&", "/").filter { t -> t.length >= 3 } }
                        .forEach(::add)
                    preferences.customTopicsFor(category.id)
                        .map { it.trim().lowercase() }
                        .filter { it.length >= 2 }
                        .forEach(::add)
                }
        }

        val sourceMembership = mutableMapOf<String, MutableSet<String>>()
        fun register(video: VideoSummary, source: String) {
            sourceMembership.getOrPut(canonicalKey(video)) { mutableSetOf() }.add(source)
        }
        followedVideos.forEach { register(it, "followed") }
        interestVideosById.forEach { (interestId, list) ->
            list.forEach { register(it, "interest_$interestId") }
        }
        generalVideos.forEach { register(it, "general") }

        val candidatesByKey = linkedMapOf<String, RankedVideoCandidate>()

        fun addCandidate(
            video: VideoSummary,
            sourceGroup: String,
            fromFollowed: Boolean,
            interestId: String?
        ) {
            val key = canonicalKey(video)
            if (key.isBlank() || video.url.isBlank() || video.title.isBlank()) return
            if (candidatesByKey.containsKey(key)) return

            val channelLower = video.channelName.trim().lowercase()
            val channelUrlLower = video.channelUrl?.trim()?.lowercase().orEmpty()
            val isFollowed = fromFollowed ||
                (channelUrlLower.isNotEmpty() && channelUrlLower in followedUrls) ||
                (channelLower.isNotEmpty() && channelLower in followedNames)

            val titleLower = video.title.lowercase()
            val matchedSubtopic = selectedSubtopicKeywords.any { keyword ->
                keyword in titleLower
            }

            val followedSignal = if (isFollowed) 1.0 else 0.0
            val interestSignal = when {
                interestId != null && matchedSubtopic -> 1.0
                interestId != null -> 0.80
                matchedSubtopic -> 0.45
                else -> 0.0
            }

            val historyEntry = historyByKey[key]
            val channelHistoryCount = historyChannelAffinity[channelLower] ?: 0
            val historySignal = when {
                historyEntry != null && historyEntry.completed -> {
                    val days = ((nowMs - historyEntry.lastWatchedAtMs) / (24L * 60L * 60L * 1000L)).coerceAtLeast(0L)
                    if (days <= 14L) 0.05 else 0.35
                }
                historyEntry != null -> 0.20
                channelHistoryCount > 0 -> 1.0
                else -> 0.55
            }

            val multiSourceBonus = if ((sourceMembership[key]?.size ?: 1) > 1) 0.20 else 0.0
            val nonLiveBonus = if (!video.isLive) 0.30 else 0.0
            val freshnessBonus = video.uploadTimestampMs?.takeIf { it > 0L }?.let { ts ->
                val ageDays = ((nowMs - ts) / (24L * 60L * 60L * 1000L)).coerceAtLeast(0L)
                when {
                    ageDays <= 3L -> 0.30
                    ageDays <= 14L -> 0.20
                    ageDays <= 45L -> 0.10
                    else -> 0.0
                }
            } ?: 0.0
            val popularityBonus = when {
                video.viewCount >= 1_000_000L -> 0.25
                video.viewCount >= 100_000L -> 0.18
                video.viewCount >= 10_000L -> 0.10
                else -> 0.04
            }
            val discoverySignal = (multiSourceBonus + nonLiveBonus + freshnessBonus + popularityBonus)
                .coerceIn(0.0, 1.0)

            val recentFeaturedPenalty = if (key in recentlyFeaturedIds) RECENTLY_FEATURED_PENALTY else 0.0

            val score = (followedSignal * WEIGHT_FOLLOWED_CREATOR) +
                (interestSignal * WEIGHT_INTEREST_RELEVANCE) +
                (historySignal * WEIGHT_LOCAL_HISTORY) +
                (discoverySignal * WEIGHT_DISCOVERY_DIVERSITY) -
                recentFeaturedPenalty

            candidatesByKey[key] = RankedVideoCandidate(
                video = video,
                sourceGroup = sourceGroup,
                isFromFollowedCreator = isFollowed,
                matchedInterestId = interestId,
                matchedSubtopic = matchedSubtopic,
                localScore = score
            )
        }

        // Expanded bounded candidate pools for meaningful rotation.
        followedVideos.take(24).forEach { addCandidate(it, "followed", true, null) }
        interestVideosById.forEach { (interestId, videos) ->
            videos.take(20).forEach { addCandidate(it, "interest_$interestId", false, interestId) }
        }
        generalVideos.take(20).forEach { addCandidate(it, "general", false, null) }

        val sorted = candidatesByKey.values.sortedByDescending { it.localScore }
        val result = mutableListOf<VideoSummary>()
        val channelCounts = mutableMapOf<String, Int>()
        val groupCounts = mutableMapOf<String, Int>()

        // Pass 1: maximize diversity (1 video per creator, balanced source groups).
        for (candidate in sorted) {
            if (result.size >= maxCount) break
            val channelKey = candidate.video.channelName.trim().lowercase()
            val groupCount = groupCounts[candidate.sourceGroup] ?: 0
            val maxPerGroup = if (interestVideosById.size <= 1 && followedVideos.isEmpty()) 3 else 2
            if (channelKey.isNotEmpty() && (channelCounts[channelKey] ?: 0) >= 1) continue
            if (groupCount >= maxPerGroup) continue
            result.add(candidate.video)
            if (channelKey.isNotEmpty()) channelCounts[channelKey] = 1
            groupCounts[candidate.sourceGroup] = groupCount + 1
        }

        // Pass 2: allow up to 2 videos per creator if still under maxCount.
        if (result.size < maxCount) {
            val resultKeys = result.mapTo(mutableSetOf()) { canonicalKey(it) }
            for (candidate in sorted) {
                if (result.size >= maxCount) break
                val key = canonicalKey(candidate.video)
                if (key in resultKeys) continue
                val channelKey = candidate.video.channelName.trim().lowercase()
                if (channelKey.isNotEmpty() && (channelCounts[channelKey] ?: 0) >= 2) continue
                result.add(candidate.video)
                resultKeys.add(key)
                if (channelKey.isNotEmpty()) {
                    channelCounts[channelKey] = (channelCounts[channelKey] ?: 0) + 1
                }
            }
        }

        // Pass 3: fill remaining slots without dropping valid candidates.
        if (result.size < maxCount) {
            val resultKeys = result.mapTo(mutableSetOf()) { canonicalKey(it) }
            for (candidate in sorted) {
                if (result.size >= maxCount) break
                val key = canonicalKey(candidate.video)
                if (key in resultKeys) continue
                result.add(candidate.video)
                resultKeys.add(key)
            }
        }

        return result
    }

    private const val RECENTLY_FEATURED_PENALTY = 0.38

    /**
     * Phase 5B deterministic local-first recommendation ranker.
     *
     * Scoring weights:
     * - Interest Match (category provenance): +30 pts
     * - Followed Creator Match: +35 pts
     * - Viewing Behavior Match (recently watched creators): +15 pts
     * - Freshness (structured upload timestamp): 0..15 pts
     * - Repeated Exposure Penalty: -30 pts (recently completed) / -15 pts (recently started)
     * - Popularity tie-breaker: 0..5 pts (real view count only)
     */
    fun rankCandidates(
        candidates: List<VideoSummary>,
        followedCreators: List<FollowedCreator>,
        preferences: InterestPreferences,
        watchHistory: List<WatchHistoryEntry>,
        matchesSelectedInterest: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): List<VideoSummary> {
        if (candidates.isEmpty()) return emptyList()

        val followedUrls = followedCreators.mapTo(mutableSetOf()) { it.url.trim().lowercase() }
        val followedNames = followedCreators.mapTo(mutableSetOf()) { it.name.trim().lowercase() }

        val historyByKey = watchHistory.associateBy {
            it.id.ifBlank { canonicalKey(it.toVideoSummary()) }
        }
        val watchedChannelScores = watchHistory
            .map { it.channelName.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()

        val selectedSubtopicKeywords = buildSet {
            InterestCatalog.ALL_INTERESTS
                .filter { it.id in preferences.selectedInterestIds }
                .forEach { category ->
                    category.subtopics
                        .filter { it.id in preferences.selectedSubtopicIds }
                        .flatMap { it.label.lowercase().split(" ", "&", "/").filter { t -> t.length >= 3 } }
                        .forEach(::add)
                    preferences.customTopicsFor(category.id)
                        .map { it.trim().lowercase() }
                        .filter { it.length >= 2 }
                        .forEach(::add)
                }
        }

        val scored = candidates.distinctBy(::canonicalKey).map { video ->
            val key = canonicalKey(video)
            val channelLower = video.channelName.trim().lowercase()
            val channelUrlLower = video.channelUrl?.trim()?.lowercase().orEmpty()
            val titleLower = video.title.lowercase()

            var score = 0.0

            // A. Interest match (+30) + small subtopic bonus (+5)
            if (matchesSelectedInterest) {
                score += 30.0
                if (selectedSubtopicKeywords.any { it in titleLower }) {
                    score += 5.0
                }
            }

            // B. Followed creator match (+35)
            val isFollowed = (channelUrlLower.isNotEmpty() && channelUrlLower in followedUrls) ||
                (channelLower.isNotEmpty() && channelLower in followedNames)
            if (isFollowed) {
                score += 35.0
            }

            // C. Local viewing behavior match (+15 max, cold-start safe)
            val channelWatchCount = watchedChannelScores[channelLower] ?: 0
            if (channelWatchCount > 0) {
                score += (channelWatchCount.coerceAtMost(3) / 3.0) * 15.0
            }

            // D. Freshness (0..15 pts, real uploadTimestampMs only)
            val ts = video.uploadTimestampMs
            if (ts != null && ts > 0L) {
                val ageDays = ((nowMs - ts) / (24L * 60L * 60L * 1000L)).coerceAtLeast(0L)
                score += when {
                    ageDays <= 3L -> 15.0
                    ageDays <= 7L -> 12.0
                    ageDays <= 30L -> 8.0
                    ageDays <= 90L -> 4.0
                    else -> 0.0
                }
            }

            // E. Repeated exposure penalty (-30 recently completed, -15 recently started)
            val historyEntry = historyByKey[key]
            if (historyEntry != null) {
                val daysSinceWatched = ((nowMs - historyEntry.lastWatchedAtMs) / (24L * 60L * 60L * 1000L))
                    .coerceAtLeast(0L)
                if (daysSinceWatched <= 14L) {
                    score -= if (historyEntry.completed) 30.0 else 15.0
                }
            }

            // F. Popularity tie-breaker (0..5 pts)
            score += when {
                video.viewCount >= 1_000_000L -> 5.0
                video.viewCount >= 100_000L -> 3.0
                video.viewCount >= 10_000L -> 1.5
                else -> 0.0
            }

            video to score
        }

        val sorted = scored.sortedByDescending { it.second }.map { it.first }
        return diversifyByCreator(sorted)
    }

    /**
     * Avoids consecutive videos from the same creator when other relevant candidates exist.
     */
    private fun diversifyByCreator(sorted: List<VideoSummary>): List<VideoSummary> {
        if (sorted.size <= 2) return sorted
        val remaining = sorted.toMutableList()
        val result = mutableListOf<VideoSummary>()
        var lastChannel = ""

        while (remaining.isNotEmpty()) {
            val pickIndex = remaining.indexOfFirst {
                val ch = it.channelName.trim().lowercase()
                ch.isEmpty() || ch != lastChannel
            }.takeIf { it >= 0 } ?: 0

            val chosen = remaining.removeAt(pickIndex)
            result.add(chosen)
            lastChannel = chosen.channelName.trim().lowercase()
        }
        return result
    }

    private fun shelfTitleForInterest(interestId: String, label: String): String = when (interestId) {
        "technology" -> "Technology Picks"
        "gaming" -> "Gaming Picks"
        "anime" -> "Anime & Reviews"
        "music" -> "Music & Live Sessions"
        "education" -> "Education & Explainers"
        "entertainment" -> "Entertainment Picks"
        "science" -> "Science & Space"
        "podcasts" -> "Podcasts & Interviews"
        "movies" -> "Movies & Essays"
        "sports" -> "Sports & Highlights"
        else -> "$label Picks"
    }

    private fun defaultQueryForInterest(interestId: String, label: String): String = when (interestId) {
        "technology" -> "technology reviews gadgets"
        "gaming" -> "gaming reviews gameplay"
        "anime" -> "anime review discussion"
        "music" -> "music live session"
        "education" -> "educational explainer video"
        "entertainment" -> "comedy entertainment commentary"
        "science" -> "science explained engineering"
        "podcasts" -> "video podcast interview"
        "movies" -> "movie review video essay"
        "sports" -> "sports highlights analysis"
        else -> "$label videos"
    }
}
