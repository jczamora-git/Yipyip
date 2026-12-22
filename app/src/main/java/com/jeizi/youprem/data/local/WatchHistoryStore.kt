package com.jeizi.youprem.data.local

import android.content.Context
import android.content.SharedPreferences
import com.jeizi.youprem.data.model.VideoDetails
import com.jeizi.youprem.data.model.VideoSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class WatchHistoryEntry(
    val id: String,
    val url: String,
    val title: String,
    val thumbnailUrl: String?,
    val channelName: String,
    val durationSeconds: Long,
    val lastWatchedAtMs: Long,
    val lastPositionMs: Long,
    val completed: Boolean,
    val isLive: Boolean = false
) {
    val progressFraction: Float
        get() {
            if (isLive) return 0f
            if (completed) return 1f
            val durationMs = durationSeconds * 1000L
            if (durationMs <= 0L) return 0f
            return (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        }

    val shouldResume: Boolean
        get() {
            if (isLive || completed) return false
            if (lastPositionMs < MIN_RESUME_POSITION_MS) return false
            val durationMs = durationSeconds * 1000L
            return durationMs <= 0L || lastPositionMs < (durationMs - END_MARGIN_MS)
        }

    val isUnfinishedForContinueWatching: Boolean
        get() = !isLive && !completed && lastPositionMs >= MIN_CONTINUE_WATCHING_MS &&
            (durationSeconds <= 0L || progressFraction in 0.03f..0.91f)

    fun toVideoSummary(): VideoSummary = VideoSummary(
        id = id,
        url = url,
        title = title,
        channelName = channelName,
        channelUrl = null,
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds,
        viewCount = -1L,
        uploadedText = null,
        isLive = isLive
    )

    companion object {
        const val MIN_RESUME_POSITION_MS = 5_000L
        const val MIN_CONTINUE_WATCHING_MS = 10_000L
        const val END_MARGIN_MS = 10_000L
    }
}

/**
 * Local-first watch history persisted separately from Saved Videos and Search History
 * using SharedPreferences + JSON serialization (zero extra dependencies).
 */
class WatchHistoryStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _entries = MutableStateFlow(loadEntries())
    val entries: StateFlow<List<WatchHistoryEntry>> = _entries.asStateFlow()

    fun getResumePositionMs(url: String, videoId: String? = null): Long {
        val entry = findEntry(url = url, videoId = videoId) ?: return 0L
        return if (entry.shouldResume) entry.lastPositionMs else 0L
    }

    /**
     * Records a video once meaningful playback has started.
     * Moves re-watched videos to the top and prevents duplicate entries.
     */
    fun recordPlaybackStart(details: VideoDetails, positionMs: Long = 0L) {
        if (details.url.isBlank() && details.id.isBlank()) return
        val current = _entries.value.toMutableList()
        val existingIndex = current.indexOfFirst {
            matchesEntry(it, url = details.url, videoId = details.id)
        }
        val existing = if (existingIndex >= 0) current.removeAt(existingIndex) else null

        val durationMs = details.durationSeconds * 1000L
        val safePosition = when {
            details.isLive -> 0L
            positionMs >= WatchHistoryEntry.MIN_RESUME_POSITION_MS -> positionMs
            existing != null && existing.shouldResume -> existing.lastPositionMs
            else -> positionMs.coerceAtLeast(0L)
        }
        val clampedPosition = if (!details.isLive && durationMs > 0L) {
            safePosition.coerceAtMost(durationMs)
        } else {
            safePosition
        }

        current.add(
            0,
            WatchHistoryEntry(
                id = details.id.ifBlank { extractVideoId(details.url) },
                url = details.url,
                title = details.title,
                thumbnailUrl = details.thumbnailUrl,
                channelName = details.channelName,
                durationSeconds = if (details.isLive) 0L else details.durationSeconds,
                lastWatchedAtMs = System.currentTimeMillis(),
                lastPositionMs = clampedPosition,
                completed = false,
                isLive = details.isLive
            )
        )

        val capped = current.take(MAX_ENTRIES)
        persistEntries(capped)
        _entries.value = capped
    }

    /**
     * Updates the saved playback position and completion flag for an active history item.
     */
    fun updatePosition(
        url: String,
        positionMs: Long,
        durationMs: Long,
        ended: Boolean = false,
        videoId: String? = null
    ) {
        if (url.isBlank() && videoId.isNullOrBlank()) return
        val current = _entries.value.toMutableList()
        val index = current.indexOfFirst {
            matchesEntry(it, url = url, videoId = videoId)
        }
        if (index < 0) return

        val existing = current[index]
        val resolvedDurationSeconds = when {
            existing.isLive -> 0L
            durationMs > 0L -> durationMs / 1000L
            else -> existing.durationSeconds
        }
        val isCompleted = !existing.isLive && (
            ended || (durationMs > 0L && positionMs >= (durationMs * 0.92).toLong())
        )
        val updated = existing.copy(
            durationSeconds = resolvedDurationSeconds,
            lastWatchedAtMs = System.currentTimeMillis(),
            lastPositionMs = when {
                existing.isLive -> 0L
                isCompleted && durationMs > 0L -> durationMs
                else -> positionMs.coerceAtLeast(0L)
            },
            completed = isCompleted
        )
        current[index] = updated
        persistEntries(current)
        _entries.value = current
    }

    fun removeEntry(url: String) {
        val updated = _entries.value.filterNot { matchesEntry(it, url = url, videoId = null) }
        persistEntries(updated)
        _entries.value = updated
    }

    fun clearAll() {
        persistEntries(emptyList())
        _entries.value = emptyList()
    }

    private fun findEntry(url: String, videoId: String?): WatchHistoryEntry? {
        return _entries.value.firstOrNull { matchesEntry(it, url = url, videoId = videoId) }
    }

    private fun matchesEntry(entry: WatchHistoryEntry, url: String, videoId: String?): Boolean {
        if (url.isNotBlank() && entry.url == url) return true
        val targetId = videoId?.takeIf { it.isNotBlank() } ?: extractVideoId(url)
        val entryId = entry.id.takeIf { it.isNotBlank() } ?: extractVideoId(entry.url)
        return targetId.isNotBlank() && entryId.isNotBlank() && targetId == entryId
    }

    private fun extractVideoId(url: String): String {
        val vParam = Regex("[?&]v=([A-Za-z0-9_-]{6,})").find(url)?.groupValues?.getOrNull(1)
        if (!vParam.isNullOrBlank()) return vParam
        val shortMatch = Regex("youtu\\.be/([A-Za-z0-9_-]{6,})").find(url)?.groupValues?.getOrNull(1)
        return shortMatch.orEmpty()
    }

    private fun loadEntries(): List<WatchHistoryEntry> {
        val raw = prefs.getString(KEY_WATCH_HISTORY, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val url = obj.optString("url")
                    if (url.isBlank()) continue
                    add(
                        WatchHistoryEntry(
                            id = obj.optString("id"),
                            url = url,
                            title = obj.optString("title"),
                            thumbnailUrl = obj.optString("thumbnailUrl").takeIf { it.isNotBlank() },
                            channelName = obj.optString("channelName"),
                            durationSeconds = obj.optLong("durationSeconds", 0L),
                            lastWatchedAtMs = obj.optLong("lastWatchedAtMs", 0L),
                            lastPositionMs = obj.optLong("lastPositionMs", 0L),
                            completed = obj.optBoolean("completed", false),
                            isLive = obj.optBoolean("isLive", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun persistEntries(entries: List<WatchHistoryEntry>) {
        val array = JSONArray()
        entries.forEach { entry ->
            val obj = JSONObject().apply {
                put("id", entry.id)
                put("url", entry.url)
                put("title", entry.title)
                put("thumbnailUrl", entry.thumbnailUrl.orEmpty())
                put("channelName", entry.channelName)
                put("durationSeconds", entry.durationSeconds)
                put("lastWatchedAtMs", entry.lastWatchedAtMs)
                put("lastPositionMs", entry.lastPositionMs)
                put("completed", entry.completed)
                put("isLive", entry.isLive)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_WATCH_HISTORY, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "youprem_watch_history"
        private const val KEY_WATCH_HISTORY = "watch_history_json"
        private const val MAX_ENTRIES = 50
    }
}
