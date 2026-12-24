package com.jeizi.youprem.feature.personalization

import com.jeizi.youprem.data.model.CreatorSummary
import com.jeizi.youprem.data.model.VideoSummary

data class ScoredCreatorCandidate(
    val creator: CreatorSummary,
    val score: Double
)

/**
 * Deterministic multi-signal relevance scorer for creator discovery.
 *
 * Weights (bounded, local-only, never exposed as fake percentages):
 * - Specific topic match (name/description/video title evidence): high
 * - Relevant video upload evidence count: high
 * - Selected subtopic match: medium-high
 * - Broad interest match: medium
 * - Channel description relevance: medium
 * - Fresh upload timestamp bonus: small (only when reliable)
 * - Subscriber count: small secondary tie-breaker (small creators remain eligible)
 */
object CreatorDiscoveryScorer {

    fun canonicalChannelKey(url: String, id: String = ""): String {
        val rawUrl = url.trim().lowercase()
            .substringBefore("?")
            .substringBefore("#")
            .trimEnd('/')
        if (rawUrl.isNotEmpty()) {
            val channelId = Regex("/channel/(uc[a-z0-9_-]{10,})").find(rawUrl)?.groupValues?.getOrNull(1)
            if (!channelId.isNullOrBlank()) return "ch:$channelId"
            val handle = Regex("/@([^/]+)").find(rawUrl)?.groupValues?.getOrNull(1)
            if (!handle.isNullOrBlank()) return "h:$handle"
            val custom = Regex("/(?:c|user)/([^/]+)").find(rawUrl)?.groupValues?.getOrNull(1)
            if (!custom.isNullOrBlank()) return "u:$custom"
            return "url:$rawUrl"
        }
        val cleanId = id.trim().lowercase()
        return if (cleanId.isNotEmpty()) "id:$cleanId" else ""
    }

    fun rank(
        creators: List<CreatorSummary>,
        videoEvidenceByChannelKey: Map<String, List<VideoSummary>>,
        specificTopics: List<String>,
        subtopicLabels: List<String>,
        broadInterestLabel: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<CreatorSummary> {
        if (creators.isEmpty()) return emptyList()

        val topicTerms = specificTopics.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val subtopicTokens = subtopicLabels
            .flatMap { it.lowercase().split(" ", "&", "/", "-") }
            .filter { it.length >= 3 }
            .toSet()
        val interestToken = broadInterestLabel.trim().lowercase()

        val seen = mutableSetOf<String>()
        val scored = buildList {
            creators.forEach { creator ->
                val key = canonicalChannelKey(creator.url, creator.id)
                if (key.isBlank() || !seen.add(key)) return@forEach

                val nameLower = creator.name.lowercase()
                val descLower = creator.description.orEmpty().lowercase()
                val evidence = videoEvidenceByChannelKey[key].orEmpty()
                val evidenceTitlesLower = evidence.joinToString(" ") { it.title.lowercase() }

                var score = 0.0

                // 1. Specific topic match (high weight)
                if (topicTerms.isNotEmpty()) {
                    val matchedInName = topicTerms.count { it in nameLower }
                    val matchedInDesc = topicTerms.count { it in descLower }
                    val matchedInVideos = topicTerms.count { it in evidenceTitlesLower }
                    score += (matchedInName * 28.0).coerceAtMost(42.0)
                    score += (matchedInVideos * 30.0).coerceAtMost(48.0)
                    score += (matchedInDesc * 16.0).coerceAtMost(24.0)
                }

                // 2. Video upload evidence count (high weight)
                if (evidence.isNotEmpty()) {
                    score += (evidence.size.coerceAtMost(4) * 11.0)
                }

                // 3. Selected subtopic match (medium-high)
                if (subtopicTokens.isNotEmpty()) {
                    val nameOrDescHits = subtopicTokens.count { it in nameLower || it in descLower }
                    val videoHits = subtopicTokens.count { it in evidenceTitlesLower }
                    score += (nameOrDescHits * 7.0).coerceAtMost(18.0)
                    score += (videoHits * 6.0).coerceAtMost(18.0)
                }

                // 4. Broad interest match (medium)
                if (interestToken.isNotEmpty()) {
                    if (interestToken in nameLower) score += 8.0
                    if (interestToken in descLower) score += 10.0
                    if (interestToken in evidenceTitlesLower) score += 6.0
                }

                // 5. Channel description quality signal (small-medium)
                if (descLower.length >= 24) {
                    score += 4.0
                }

                // 6. Fresh upload bonus when timestamps are reliable
                val newestTs = evidence.mapNotNull { it.uploadTimestampMs }.maxOrNull()
                if (newestTs != null && newestTs > 0L) {
                    val ageDays = ((nowMs - newestTs) / (24L * 60L * 60L * 1000L)).coerceAtLeast(0L)
                    score += when {
                        ageDays <= 14L -> 8.0
                        ageDays <= 60L -> 5.0
                        ageDays <= 180L -> 2.0
                        else -> 0.0
                    }
                }

                // 7. Small secondary tie-breaker for subscriber count (small creators remain eligible)
                score += when {
                    creator.subscriberCount >= 1_000_000L -> 4.0
                    creator.subscriberCount >= 100_000L -> 3.0
                    creator.subscriberCount >= 10_000L -> 2.0
                    creator.subscriberCount >= 1_000L -> 1.0
                    else -> 0.0
                }

                // Downrank overly generic boilerplate names like "Gaming Creators" when no topic evidence exists.
                if (evidence.isEmpty() && nameLower.endsWith(" creators")) {
                    score -= 10.0
                }

                add(ScoredCreatorCandidate(creator = creator, score = score))
            }
        }

        return scored
            .sortedWith(
                compareByDescending<ScoredCreatorCandidate> { it.score }
                    .thenBy { it.creator.name.lowercase() }
                    .thenBy { it.creator.url }
            )
            .map { it.creator }
    }
}
