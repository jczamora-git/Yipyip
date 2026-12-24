package com.jeizi.youprem.feature.channel

import com.jeizi.youprem.data.model.VideoSummary
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

data class VideoTimeSection(
    val key: String,
    val title: String,
    val sortKey: Int,
    val videos: List<VideoSummary>
)

/**
 * Groups real channel uploads chronologically using structured upload timestamps.
 * Never fabricates dates or parses ambiguous relative strings into fake months.
 */
object ChannelVideoGrouper {

    fun groupVideos(
        videos: List<VideoSummary>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault()
    ): List<VideoTimeSection> {
        if (videos.isEmpty()) return emptyList()

        val currentYm = YearMonth.from(today)
        val prevYm1 = currentYm.minusMonths(1)
        val prevYm2 = currentYm.minusMonths(2)

        val buckets = linkedMapOf<String, Triple<String, Int, MutableList<VideoSummary>>>()
        val seenKeys = mutableSetOf<String>()

        for (video in videos) {
            val canonicalId = video.id.ifBlank { video.url }.trim()
            if (canonicalId.isBlank() || !seenKeys.add(canonicalId)) continue

            val timestamp = video.uploadTimestampMs
            val (key, title, sortKey) = if (timestamp == null || timestamp <= 0L) {
                Triple("other", "Other Uploads", Int.MIN_VALUE)
            } else {
                val date = Instant.ofEpochMilli(timestamp).atZone(zoneId).toLocalDate()
                val ym = YearMonth.from(date)
                val numericYm = ym.year * 100 + ym.monthValue
                when {
                    ym == currentYm -> Triple("this_month", "This Month", numericYm)
                    ym == prevYm1 -> Triple(
                        "ym_${ym.year}_${ym.monthValue}",
                        "${ym.month.getDisplayName(TextStyle.FULL, locale)} ${ym.year}",
                        numericYm
                    )
                    ym == prevYm2 -> Triple(
                        "ym_${ym.year}_${ym.monthValue}",
                        "${ym.month.getDisplayName(TextStyle.FULL, locale)} ${ym.year}",
                        numericYm
                    )
                    ym.year == currentYm.year -> Triple(
                        "earlier_${currentYm.year}",
                        "Earlier This Year",
                        ym.year * 100
                    )
                    else -> Triple(
                        "year_${ym.year}",
                        ym.year.toString(),
                        ym.year * 100
                    )
                }
            }

            val entry = buckets.getOrPut(key) { Triple(title, sortKey, mutableListOf()) }
            entry.third.add(video)
        }

        return buckets.entries
            .map { (key, triple) ->
                VideoTimeSection(
                    key = key,
                    title = triple.first,
                    sortKey = triple.second,
                    videos = triple.third
                )
            }
            .filter { it.videos.isNotEmpty() }
            .sortedByDescending { it.sortKey }
    }
}
