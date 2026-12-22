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
                val primaryQuery = if (selectedSubtopics.isNotEmpty()) {
                    val subtopicTerms = selectedSubtopics.take(2).joinToString(" ") { it.label }
                    "${category.label} $subtopicTerms"
                } else {
                    defaultQueryForInterest(category.id, category.label)
                }
                val title = shelfTitleForInterest(category.id, category.label)
                val subtitle = if (selectedSubtopics.isNotEmpty()) {
                    selectedSubtopics.take(3).joinToString(" · ") { it.label }
                } else {
                    null
                }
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
     * deterministic local scoring. Deduplicates by canonical video ID/URL.
     */
    fun selectFeaturedVideos(
        followedVideos: List<VideoSummary>,
        interestVideosById: Map<String, List<VideoSummary>>,
        generalVideos: List<VideoSummary>,
        followedCreators: List<FollowedCreator>,
        preferences: InterestPreferences,
        watchHistory: List<WatchHistoryEntry>,
        maxCount: Int = 5
    ): List<VideoSummary> {
        val followedUrls = followedCreators.mapTo(mutableSetOf()) { it.url.trim().lowercase() }
        val followedNames = followedCreators.mapTo(mutableSetOf()) { it.name.trim().lowercase() }
        val watchedIds = watchHistory.mapTo(mutableSetOf()) {
            it.id.ifBlank { canonicalKey(it.toVideoSummary()) }
        }
        val historyChannelAffinity = watchHistory
            .map { it.channelName.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()

        val selectedSubtopicKeywords = InterestCatalog.ALL_INTERESTS
            .filter { it.id in preferences.selectedInterestIds }
            .flatMap { it.subtopics }
            .filter { it.id in preferences.selectedSubtopicIds }
            .flatMap { it.label.lowercase().split(" ", "&", "/").filter { t -> t.length >= 3 } }
            .toSet()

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
            // Avoid already-known live streams in Featured carousel when non-live options exist.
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
                interestId != null -> 0.78
                matchedSubtopic -> 0.45
                else -> 0.0
            }
            val isWatched = key in watchedIds
            val channelHistoryCount = historyChannelAffinity[channelLower] ?: 0
            val historySignal = when {
                isWatched -> 0.15 // Prefer unwatched featured videos
                channelHistoryCount > 0 -> 1.0
                else -> 0.55
            }
            val multiSourceBonus = if ((sourceMembership[key]?.size ?: 1) > 1) 0.25 else 0.0
            val nonLiveBonus = if (!video.isLive) 0.35 else 0.0
            val popularityBonus = when {
                video.viewCount >= 1_000_000L -> 0.40
                video.viewCount >= 100_000L -> 0.28
                video.viewCount >= 10_000L -> 0.16
                else -> 0.05
            }
            val discoverySignal = (multiSourceBonus + nonLiveBonus + popularityBonus).coerceIn(0.0, 1.0)

            val score = (followedSignal * WEIGHT_FOLLOWED_CREATOR) +
                (interestSignal * WEIGHT_INTEREST_RELEVANCE) +
                (historySignal * WEIGHT_LOCAL_HISTORY) +
                (discoverySignal * WEIGHT_DISCOVERY_DIVERSITY)

            candidatesByKey[key] = RankedVideoCandidate(
                video = video,
                sourceGroup = sourceGroup,
                isFromFollowedCreator = isFollowed,
                matchedInterestId = interestId,
                matchedSubtopic = matchedSubtopic,
                localScore = score
            )
        }

        followedVideos.take(16).forEach { addCandidate(it, "followed", true, null) }
        interestVideosById.forEach { (interestId, videos) ->
            videos.take(12).forEach { addCandidate(it, "interest_$interestId", false, interestId) }
        }
        generalVideos.take(14).forEach { addCandidate(it, "general", false, null) }

        val sorted = candidatesByKey.values.sortedByDescending { it.localScore }
        val result = mutableListOf<VideoSummary>()
        val usedChannels = mutableSetOf<String>()
        val usedGroups = mutableMapOf<String, Int>()

        // Pass 1: maximize diversity across source groups and channels.
        for (candidate in sorted) {
            if (result.size >= maxCount) break
            val channelKey = candidate.video.channelName.trim().lowercase()
            val groupCount = usedGroups[candidate.sourceGroup] ?: 0
            val maxPerGroup = if (interestVideosById.size <= 1 && followedVideos.isEmpty()) 3 else 2
            if (channelKey.isNotEmpty() && channelKey in usedChannels) continue
            if (groupCount >= maxPerGroup) continue
            result.add(candidate.video)
            if (channelKey.isNotEmpty()) usedChannels.add(channelKey)
            usedGroups[candidate.sourceGroup] = groupCount + 1
        }

        // Pass 2: fill remaining slots if diversity constraints were too strict.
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
