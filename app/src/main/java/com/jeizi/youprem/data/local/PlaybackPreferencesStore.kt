package com.jeizi.youprem.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local-first persistence for playback preferences (background audio playback toggle).
 */
class PlaybackPreferencesStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _backgroundPlaybackEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_BACKGROUND_PLAYBACK_ENABLED, true)
    )
    val backgroundPlaybackEnabled: StateFlow<Boolean> = _backgroundPlaybackEnabled.asStateFlow()

    fun setBackgroundPlaybackEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BACKGROUND_PLAYBACK_ENABLED, enabled).apply()
        _backgroundPlaybackEnabled.value = enabled
    }

    companion object {
        private const val PREFS_NAME = "yipyip_playback_prefs"
        private const val KEY_BACKGROUND_PLAYBACK_ENABLED = "background_playback_enabled"
    }
}
