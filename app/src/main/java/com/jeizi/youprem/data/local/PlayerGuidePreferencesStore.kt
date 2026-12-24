package com.jeizi.youprem.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlayerGuidePreferences(
    val guideSeenV1: Boolean = false,
    val repeatEnabled: Boolean = false
) {
    val shouldAutoShow: Boolean
        get() = !guideSeenV1 || repeatEnabled
}

/**
 * Local-first persistence for the fullscreen Player Gesture Guide.
 * Uses SharedPreferences matching existing Yipyip stores with no new database.
 */
class PlayerGuidePreferencesStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(load())
    val preferences: StateFlow<PlayerGuidePreferences> = _preferences.asStateFlow()

    fun shouldAutoShow(): Boolean = load().shouldAutoShow

    fun commitDismissal(repeatEnabled: Boolean) {
        val next = PlayerGuidePreferences(
            guideSeenV1 = true,
            repeatEnabled = repeatEnabled
        )
        prefs.edit()
            .putBoolean(KEY_GUIDE_SEEN_V1, next.guideSeenV1)
            .putBoolean(KEY_REPEAT_ENABLED, next.repeatEnabled)
            .apply()
        _preferences.value = next
    }

    private fun load(): PlayerGuidePreferences = PlayerGuidePreferences(
        guideSeenV1 = prefs.getBoolean(KEY_GUIDE_SEEN_V1, false),
        repeatEnabled = prefs.getBoolean(KEY_REPEAT_ENABLED, false)
    )

    companion object {
        private const val PREFS_NAME = "yipyip_player_guide"
        private const val KEY_GUIDE_SEEN_V1 = "fullscreen_player_guide_seen_v1"
        private const val KEY_REPEAT_ENABLED = "fullscreen_player_guide_repeat_enabled"
    }
}
