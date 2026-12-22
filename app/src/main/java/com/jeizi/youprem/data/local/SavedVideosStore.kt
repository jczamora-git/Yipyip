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

data class SavedVideoEntry(
    val id: String,
    val url: String,
    val title: String,
    val thumbnailUrl: String?,
    val channelName: String,
    val durationSeconds: Long,
    val savedAtMs: Long
) {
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
        isLive = false
    )
}

/**
 * Lightweight local persistence for saved/bookmarked videos using SharedPreferences
 * and JSON serialization so no additional database dependencies are required.
 */
class SavedVideosStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _savedEntries = MutableStateFlow(loadSavedEntries())
    val savedEntries: StateFlow<List<SavedVideoEntry>> = _savedEntries.asStateFlow()

    private val _savedUrls = MutableStateFlow(_savedEntries.value.mapTo(mutableSetOf()) { it.url }.toSet())
    val savedUrls: StateFlow<Set<String>> = _savedUrls.asStateFlow()

    fun isSaved(url: String): Boolean = url in _savedUrls.value

    /**
     * Toggles saved state for [details] and returns the new saved status (`true` if saved).
     */
    fun toggleSave(details: VideoDetails): Boolean {
        return toggleEntry(
            SavedVideoEntry(
                id = details.id,
                url = details.url,
                title = details.title,
                thumbnailUrl = details.thumbnailUrl,
                channelName = details.channelName,
                durationSeconds = details.durationSeconds,
                savedAtMs = System.currentTimeMillis()
            )
        )
    }

    /**
     * Toggles saved state for a [VideoSummary] (used by Discover Featured Hero).
     */
    fun toggleSaveSummary(summary: VideoSummary): Boolean {
        return toggleEntry(
            SavedVideoEntry(
                id = summary.id,
                url = summary.url,
                title = summary.title,
                thumbnailUrl = summary.thumbnailUrl,
                channelName = summary.channelName,
                durationSeconds = summary.durationSeconds,
                savedAtMs = System.currentTimeMillis()
            )
        )
    }

    private fun toggleEntry(entry: SavedVideoEntry): Boolean {
        val current = _savedEntries.value.toMutableList()
        val existingIndex = current.indexOfFirst { it.url == entry.url || (entry.id.isNotBlank() && it.id == entry.id) }
        val nowSaved = if (existingIndex >= 0) {
            current.removeAt(existingIndex)
            false
        } else {
            current.add(0, entry)
            true
        }
        persistEntries(current)
        _savedEntries.value = current
        _savedUrls.value = current.mapTo(mutableSetOf()) { it.url }.toSet()
        return nowSaved
    }

    private fun loadSavedEntries(): List<SavedVideoEntry> {
        val raw = prefs.getString(KEY_SAVED_VIDEOS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val url = obj.optString("url")
                    if (url.isBlank()) continue
                    add(
                        SavedVideoEntry(
                            id = obj.optString("id"),
                            url = url,
                            title = obj.optString("title"),
                            thumbnailUrl = obj.optString("thumbnailUrl").takeIf { it.isNotBlank() },
                            channelName = obj.optString("channelName"),
                            durationSeconds = obj.optLong("durationSeconds", 0L),
                            savedAtMs = obj.optLong("savedAtMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun persistEntries(entries: List<SavedVideoEntry>) {
        val array = JSONArray()
        entries.forEach { entry ->
            val obj = JSONObject().apply {
                put("id", entry.id)
                put("url", entry.url)
                put("title", entry.title)
                put("thumbnailUrl", entry.thumbnailUrl.orEmpty())
                put("channelName", entry.channelName)
                put("durationSeconds", entry.durationSeconds)
                put("savedAtMs", entry.savedAtMs)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_SAVED_VIDEOS, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "youprem_saved_videos"
        private const val KEY_SAVED_VIDEOS = "saved_videos_json"
    }
}
