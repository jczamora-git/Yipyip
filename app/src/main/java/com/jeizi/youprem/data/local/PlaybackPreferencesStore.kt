package com.jeizi.youprem.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local-first persistence for playback preferences (background audio playback and PiP toggles).
 */
class PlaybackPreferencesStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _backgroundPlaybackEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_BACKGROUND_PLAYBACK_ENABLED, true)
    )
    val backgroundPlaybackEnabled: StateFlow<Boolean> = _backgroundPlaybackEnabled.asStateFlow()

    private val _pipEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_PIP_ENABLED, true)
    )
    val pipEnabled: StateFlow<Boolean> = _pipEnabled.asStateFlow()

    fun setBackgroundPlaybackEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BACKGROUND_PLAYBACK_ENABLED, enabled).apply()
        _backgroundPlaybackEnabled.value = enabled
    }

    fun setPipEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PIP_ENABLED, enabled).apply()
        _pipEnabled.value = enabled
    }

    companion object {
        private const val PREFS_NAME = "yipyip_playback_prefs"
        private const val KEY_BACKGROUND_PLAYBACK_ENABLED = "background_playback_enabled"
        private const val KEY_PIP_ENABLED = "pip_enabled"
    }
}
