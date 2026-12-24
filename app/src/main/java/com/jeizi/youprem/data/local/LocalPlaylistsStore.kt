package com.jeizi.youprem.data.local

import android.content.Context
import android.content.SharedPreferences
import com.jeizi.youprem.data.model.VideoSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class LocalPlaylist(
    val id: String,
    val name: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val isDefault: Boolean = false
)

data class PlaylistMembership(
    val playlistId: String,
    val videoKey: String,
    val videoUrl: String,
    val addedAtMs: Long
)

data class StoredVideoMetadata(
    val key: String,
    val id: String,
    val url: String,
    val title: String,
    val thumbnailUrl: String?,
    val channelName: String,
    val durationSeconds: Long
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
 * Local-first Yipyip playlists persisted via SharedPreferences + JSON.
 * Preserves existing [SavedVideosStore] records under the default "Watch Later" playlist.
 */
class LocalPlaylistsStore(
    context: Context,
    private val savedVideosStore: SavedVideosStore
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _playlists = MutableStateFlow(loadPlaylistsWithDefault())
    val playlists: StateFlow<List<LocalPlaylist>> = _playlists.asStateFlow()

    private val _memberships = MutableStateFlow(loadMembershipsAndMigrateSaved())
    val memberships: StateFlow<List<PlaylistMembership>> = _memberships.asStateFlow()

    private val videoMetaCache = mutableMapOf<String, StoredVideoMetadata>().apply {
        putAll(loadVideoMetadata())
        savedVideosStore.savedEntries.value.forEach { entry ->
            val key = canonicalKey(entry.url, entry.id)
            putIfAbsent(
                key,
                StoredVideoMetadata(
                    key = key,
                    id = entry.id,
                    url = entry.url,
                    title = entry.title,
                    thumbnailUrl = entry.thumbnailUrl,
                    channelName = entry.channelName,
                    durationSeconds = entry.durationSeconds
                )
            )
        }
    }

    fun canonicalKey(url: String, id: String? = null): String {
        val cleanId = id?.trim().orEmpty()
        if (cleanId.isNotEmpty() && !cleanId.startsWith("http")) return cleanId
        val vParam = Regex("[?&]v=([A-Za-z0-9_-]{6,})").find(url)?.groupValues?.getOrNull(1)
        if (!vParam.isNullOrBlank()) return vParam
        val shortMatch = Regex("youtu\\.be/([A-Za-z0-9_-]{6,})").find(url)?.groupValues?.getOrNull(1)
        if (!shortMatch.isNullOrBlank()) return shortMatch
        return url.trim()
    }

    fun createPlaylist(rawName: String): Result<LocalPlaylist> {
        val name = rawName.trim()
        if (name.isEmpty()) return Result.failure(IllegalArgumentException("Playlist name cannot be empty."))
        if (name.length > MAX_NAME_LENGTH) {
            return Result.failure(IllegalArgumentException("Keep the name under $MAX_NAME_LENGTH characters."))
        }
        if (_playlists.value.any { it.name.equals(name, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("A playlist named \"$name\" already exists."))
        }
        val now = System.currentTimeMillis()
        val created = LocalPlaylist(
            id = "pl_${UUID.randomUUID().toString().take(8)}",
            name = name,
            createdAtMs = now,
            updatedAtMs = now,
            isDefault = false
        )
        val updated = _playlists.value + created
        persistPlaylists(updated)
        _playlists.value = updated
        return Result.success(created)
    }

    fun renamePlaylist(playlistId: String, rawName: String): Result<Unit> {
        if (playlistId == WATCH_LATER_ID) {
            return Result.failure(IllegalArgumentException("Watch Later cannot be renamed."))
        }
        val name = rawName.trim()
        if (name.isEmpty()) return Result.failure(IllegalArgumentException("Playlist name cannot be empty."))
        if (name.length > MAX_NAME_LENGTH) {
            return Result.failure(IllegalArgumentException("Keep the name under $MAX_NAME_LENGTH characters."))
        }
        if (_playlists.value.any { it.id != playlistId && it.name.equals(name, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("A playlist named \"$name\" already exists."))
        }
        val now = System.currentTimeMillis()
        val updated = _playlists.value.map {
            if (it.id == playlistId) it.copy(name = name, updatedAtMs = now) else it
        }
        persistPlaylists(updated)
        _playlists.value = updated
        return Result.success(Unit)
    }

    fun deletePlaylist(playlistId: String) {
        if (playlistId == WATCH_LATER_ID) return
        val updatedPlaylists = _playlists.value.filterNot { it.id == playlistId }
        val updatedMemberships = _memberships.value.filterNot { it.playlistId == playlistId }
        persistPlaylists(updatedPlaylists)
        persistMemberships(updatedMemberships)
        _playlists.value = updatedPlaylists
        _memberships.value = updatedMemberships
    }

    fun playlistIdsForVideo(url: String, id: String? = null): Set<String> {
        val key = canonicalKey(url, id)
        val result = _memberships.value
            .filter { it.videoKey == key || it.videoUrl == url }
            .mapTo(mutableSetOf()) { it.playlistId }
        if (savedVideosStore.isSaved(url)) {
            result.add(WATCH_LATER_ID)
        }
        return result
    }

    fun videosForPlaylist(playlistId: String): List<VideoSummary> {
        if (playlistId == WATCH_LATER_ID) {
            return savedVideosStore.savedEntries.value.map { it.toVideoSummary() }
        }
        val entries = _memberships.value
            .filter { it.playlistId == playlistId }
            .sortedByDescending { it.addedAtMs }

        return entries.mapNotNull { m ->
            val savedMatch = savedVideosStore.savedEntries.value.firstOrNull {
                canonicalKey(it.url, it.id) == m.videoKey || it.url == m.videoUrl
            }
            savedMatch?.toVideoSummary() ?: videoMetaCache[m.videoKey]?.toVideoSummary()
        }
    }

    fun videoCountForPlaylist(playlistId: String): Int {
        return if (playlistId == WATCH_LATER_ID) {
            savedVideosStore.savedEntries.value.size
        } else {
            _memberships.value.count { it.playlistId == playlistId }
        }
    }

    fun coverThumbnailForPlaylist(playlistId: String): String? {
        return videosForPlaylist(playlistId).firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
    }

    fun setMembershipsForVideo(video: VideoSummary, selectedPlaylistIds: Set<String>) {
        val key = canonicalKey(video.url, video.id)
        val now = System.currentTimeMillis()

        // Cache video metadata so custom playlists retain info even if not in Watch Later.
        videoMetaCache[key] = StoredVideoMetadata(
            key = key,
            id = video.id.ifBlank { key },
            url = video.url,
            title = video.title,
            thumbnailUrl = video.thumbnailUrl,
            channelName = video.channelName,
            durationSeconds = video.durationSeconds
        )
        persistVideoMetadata(videoMetaCache)

        // Keep Watch Later strictly synchronized with SavedVideosStore.
        val wantsWatchLater = WATCH_LATER_ID in selectedPlaylistIds
        val isCurrentlySaved = savedVideosStore.isSaved(video.url)
        if (wantsWatchLater != isCurrentlySaved) {
            savedVideosStore.toggleSaveSummary(video)
        }

        val retained = _memberships.value.filterNot {
            (it.videoKey == key || it.videoUrl == video.url) && it.playlistId !in selectedPlaylistIds
        }.toMutableList()

        selectedPlaylistIds.forEach { playlistId ->
            val exists = retained.any {
                it.playlistId == playlistId && (it.videoKey == key || it.videoUrl == video.url)
            }
            if (!exists) {
                retained.add(
                    0,
                    PlaylistMembership(
                        playlistId = playlistId,
                        videoKey = key,
                        videoUrl = video.url,
                        addedAtMs = now
                    )
                )
            }
        }

        persistMemberships(retained)
        _memberships.value = retained
    }

    fun removeVideoFromPlaylist(playlistId: String, video: VideoSummary) {
        val key = canonicalKey(video.url, video.id)
        if (playlistId == WATCH_LATER_ID && savedVideosStore.isSaved(video.url)) {
            savedVideosStore.toggleSaveSummary(video)
        }
        val updated = _memberships.value.filterNot {
            it.playlistId == playlistId && (it.videoKey == key || it.videoUrl == video.url)
        }
        persistMemberships(updated)
        _memberships.value = updated
    }

    private fun loadPlaylistsWithDefault(): List<LocalPlaylist> {
        val raw = prefs.getString(KEY_PLAYLISTS, null).orEmpty()
        val loaded = if (raw.isBlank()) {
            emptyList()
        } else {
            runCatching {
                val array = JSONArray(raw)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optString("id")
                        val name = obj.optString("name")
                        if (id.isBlank() || name.isBlank()) continue
                        add(
                            LocalPlaylist(
                                id = id,
                                name = name,
                                createdAtMs = obj.optLong("createdAtMs", 0L),
                                updatedAtMs = obj.optLong("updatedAtMs", 0L),
                                isDefault = obj.optBoolean("isDefault", id == WATCH_LATER_ID)
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
        val watchLater = loaded.firstOrNull { it.id == WATCH_LATER_ID } ?: LocalPlaylist(
            id = WATCH_LATER_ID,
            name = "Watch Later",
            createdAtMs = 0L,
            updatedAtMs = 0L,
            isDefault = true
        )
        return listOf(watchLater) + loaded.filterNot { it.id == WATCH_LATER_ID }
    }

    private fun loadMembershipsAndMigrateSaved(): List<PlaylistMembership> {
        val raw = prefs.getString(KEY_MEMBERSHIPS, null).orEmpty()
        val loaded = if (raw.isBlank()) {
            mutableListOf()
        } else {
            runCatching {
                val array = JSONArray(raw)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val pid = obj.optString("playlistId")
                        val key = obj.optString("videoKey")
                        val url = obj.optString("videoUrl")
                        if (pid.isBlank() || key.isBlank()) continue
                        add(
                            PlaylistMembership(
                                playlistId = pid,
                                videoKey = key,
                                videoUrl = url,
                                addedAtMs = obj.optLong("addedAtMs", 0L)
                            )
                        )
                    }
                }.toMutableList()
            }.getOrDefault(mutableListOf())
        }

        // Idempotent migration: ensure every existing SavedVideosStore entry is in Watch Later.
        var migrated = false
        savedVideosStore.savedEntries.value.forEach { entry ->
            val key = canonicalKey(entry.url, entry.id)
            val exists = loaded.any {
                it.playlistId == WATCH_LATER_ID && (it.videoKey == key || it.videoUrl == entry.url)
            }
            if (!exists) {
                loaded.add(
                    PlaylistMembership(
                        playlistId = WATCH_LATER_ID,
                        videoKey = key,
                        videoUrl = entry.url,
                        addedAtMs = entry.savedAtMs
                    )
                )
                migrated = true
            }
        }
        if (migrated) persistMemberships(loaded)
        return loaded
    }

    private fun loadVideoMetadata(): Map<String, StoredVideoMetadata> {
        val raw = prefs.getString(KEY_VIDEO_META, null).orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val array = JSONArray(raw)
            buildMap {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val key = obj.optString("key")
                    val url = obj.optString("url")
                    if (key.isBlank() || url.isBlank()) continue
                    put(
                        key,
                        StoredVideoMetadata(
                            key = key,
                            id = obj.optString("id"),
                            url = url,
                            title = obj.optString("title"),
                            thumbnailUrl = obj.optString("thumbnailUrl").takeIf { it.isNotBlank() },
                            channelName = obj.optString("channelName"),
                            durationSeconds = obj.optLong("durationSeconds", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun persistPlaylists(list: List<LocalPlaylist>) {
        val array = JSONArray()
        list.forEach { pl ->
            array.put(JSONObject().apply {
                put("id", pl.id)
                put("name", pl.name)
                put("createdAtMs", pl.createdAtMs)
                put("updatedAtMs", pl.updatedAtMs)
                put("isDefault", pl.isDefault)
            })
        }
        prefs.edit().putString(KEY_PLAYLISTS, array.toString()).apply()
    }

    private fun persistMemberships(list: List<PlaylistMembership>) {
        val array = JSONArray()
        list.forEach { m ->
            array.put(JSONObject().apply {
                put("playlistId", m.playlistId)
                put("videoKey", m.videoKey)
                put("videoUrl", m.videoUrl)
                put("addedAtMs", m.addedAtMs)
            })
        }
        prefs.edit().putString(KEY_MEMBERSHIPS, array.toString()).apply()
    }

    private fun persistVideoMetadata(map: Map<String, StoredVideoMetadata>) {
        val array = JSONArray()
        map.values.forEach { meta ->
            array.put(JSONObject().apply {
                put("key", meta.key)
                put("id", meta.id)
                put("url", meta.url)
                put("title", meta.title)
                put("thumbnailUrl", meta.thumbnailUrl.orEmpty())
                put("channelName", meta.channelName)
                put("durationSeconds", meta.durationSeconds)
            })
        }
        prefs.edit().putString(KEY_VIDEO_META, array.toString()).apply()
    }

    companion object {
        const val WATCH_LATER_ID = "watch_later"
        const val MAX_NAME_LENGTH = 40
        private const val PREFS_NAME = "yipyip_local_playlists"
        private const val KEY_PLAYLISTS = "playlists_json"
        private const val KEY_MEMBERSHIPS = "memberships_json"
        private const val KEY_VIDEO_META = "video_metadata_json"
    }
}
