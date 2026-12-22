package com.jeizi.youprem.data.local

import android.content.Context
import android.content.SharedPreferences
import com.jeizi.youprem.data.model.ChannelDetails
import com.jeizi.youprem.data.model.CreatorSummary
import com.jeizi.youprem.data.model.FollowedCreator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local-first Followed Creators repository.
 * Does NOT require or modify Google/YouTube account subscriptions.
 */
class FollowingStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _followed = MutableStateFlow(loadCreators())
    val followed: StateFlow<List<FollowedCreator>> = _followed.asStateFlow()

    private val _followedUrls = MutableStateFlow(_followed.value.mapTo(mutableSetOf()) { it.url }.toSet())
    val followedUrls: StateFlow<Set<String>> = _followedUrls.asStateFlow()

    fun isFollowing(url: String): Boolean = url in _followedUrls.value

    fun toggleFollow(creator: CreatorSummary): Boolean {
        val current = _followed.value.toMutableList()
        val existingIndex = current.indexOfFirst {
            it.url == creator.url || (creator.id.isNotBlank() && it.id == creator.id)
        }
        val nowFollowing = if (existingIndex >= 0) {
            current.removeAt(existingIndex)
            false
        } else {
            current.add(
                0,
                FollowedCreator(
                    id = creator.id,
                    url = creator.url,
                    name = creator.name,
                    avatarUrl = creator.avatarUrl,
                    subscriberCount = creator.subscriberCount,
                    description = creator.description,
                    followedAtMs = System.currentTimeMillis()
                )
            )
            true
        }
        persistCreators(current)
        _followed.value = current
        _followedUrls.value = current.mapTo(mutableSetOf()) { it.url }.toSet()
        return nowFollowing
    }

    fun toggleFollow(channel: ChannelDetails): Boolean = toggleFollow(
        CreatorSummary(
            id = channel.id,
            url = channel.url,
            name = channel.name,
            avatarUrl = channel.avatarUrl,
            subscriberCount = channel.subscriberCount,
            description = channel.description
        )
    )

    fun unfollow(url: String) {
        val updated = _followed.value.filterNot { it.url == url }
        persistCreators(updated)
        _followed.value = updated
        _followedUrls.value = updated.mapTo(mutableSetOf()) { it.url }.toSet()
    }

    private fun loadCreators(): List<FollowedCreator> {
        val raw = prefs.getString(KEY_FOLLOWED, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val url = obj.optString("url")
                    if (url.isBlank()) continue
                    add(
                        FollowedCreator(
                            id = obj.optString("id"),
                            url = url,
                            name = obj.optString("name"),
                            avatarUrl = obj.optString("avatarUrl").takeIf { it.isNotBlank() },
                            subscriberCount = obj.optLong("subscriberCount", -1L),
                            description = obj.optString("description").takeIf { it.isNotBlank() },
                            followedAtMs = obj.optLong("followedAtMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun persistCreators(list: List<FollowedCreator>) {
        val array = JSONArray()
        list.forEach { creator ->
            val obj = JSONObject().apply {
                put("id", creator.id)
                put("url", creator.url)
                put("name", creator.name)
                put("avatarUrl", creator.avatarUrl.orEmpty())
                put("subscriberCount", creator.subscriberCount)
                put("description", creator.description.orEmpty())
                put("followedAtMs", creator.followedAtMs)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_FOLLOWED, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "youprem_following"
        private const val KEY_FOLLOWED = "followed_creators_json"
    }
}
