package com.jeizi.youprem.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

enum class OnboardingStatus {
    NOT_STARTED,
    COMPLETED,
    SKIPPED
}

data class InterestPreferences(
    val selectedInterestIds: Set<String> = emptySet(),
    val selectedSubtopicIds: Set<String> = emptySet(),
    val onboardingStatus: OnboardingStatus = OnboardingStatus.NOT_STARTED,
    val lastUpdatedMs: Long = 0L
)

/**
 * Local-first persistence for user interests, subtopics, and onboarding status.
 * Completely independent from Followed Creators, Saved Videos, and Watch History.
 */
class InterestPreferencesStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(loadPreferences())
    val preferences: StateFlow<InterestPreferences> = _preferences.asStateFlow()

    val shouldOfferOnboarding: Boolean
        get() = _preferences.value.onboardingStatus == OnboardingStatus.NOT_STARTED

    fun saveSelections(interestIds: Set<String>, subtopicIds: Set<String>) {
        update {
            it.copy(
                selectedInterestIds = interestIds,
                selectedSubtopicIds = subtopicIds,
                lastUpdatedMs = System.currentTimeMillis()
            )
        }
    }

    fun markCompleted(interestIds: Set<String>, subtopicIds: Set<String>) {
        update {
            it.copy(
                selectedInterestIds = interestIds,
                selectedSubtopicIds = subtopicIds,
                onboardingStatus = OnboardingStatus.COMPLETED,
                lastUpdatedMs = System.currentTimeMillis()
            )
        }
    }

    fun markSkipped() {
        update {
            it.copy(
                onboardingStatus = OnboardingStatus.SKIPPED,
                lastUpdatedMs = System.currentTimeMillis()
            )
        }
    }

    fun resetInterests() {
        update {
            it.copy(
                selectedInterestIds = emptySet(),
                selectedSubtopicIds = emptySet(),
                lastUpdatedMs = System.currentTimeMillis()
            )
        }
    }

    private fun update(transform: (InterestPreferences) -> InterestPreferences) {
        val next = transform(_preferences.value)
        persistPreferences(next)
        _preferences.value = next
    }

    private fun loadPreferences(): InterestPreferences {
        val statusRaw = prefs.getString(KEY_ONBOARDING_STATUS, OnboardingStatus.NOT_STARTED.name)
        val status = runCatching { OnboardingStatus.valueOf(statusRaw ?: OnboardingStatus.NOT_STARTED.name) }
            .getOrDefault(OnboardingStatus.NOT_STARTED)
        return InterestPreferences(
            selectedInterestIds = readStringSet(KEY_INTEREST_IDS),
            selectedSubtopicIds = readStringSet(KEY_SUBTOPIC_IDS),
            onboardingStatus = status,
            lastUpdatedMs = prefs.getLong(KEY_LAST_UPDATED, 0L)
        )
    }

    private fun persistPreferences(data: InterestPreferences) {
        prefs.edit()
            .putString(KEY_INTEREST_IDS, writeStringSet(data.selectedInterestIds))
            .putString(KEY_SUBTOPIC_IDS, writeStringSet(data.selectedSubtopicIds))
            .putString(KEY_ONBOARDING_STATUS, data.onboardingStatus.name)
            .putLong(KEY_LAST_UPDATED, data.lastUpdatedMs)
            .apply()
    }

    private fun readStringSet(key: String): Set<String> {
        val raw = prefs.getString(key, null).orEmpty()
        if (raw.isBlank()) return emptySet()
        return runCatching {
            val array = JSONArray(raw)
            buildSet {
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }.getOrDefault(emptySet())
    }

    private fun writeStringSet(values: Set<String>): String {
        val array = JSONArray()
        values.forEach { array.put(it) }
        return array.toString()
    }

    companion object {
        private const val PREFS_NAME = "youprem_personalization"
        private const val KEY_INTEREST_IDS = "selected_interest_ids"
        private const val KEY_SUBTOPIC_IDS = "selected_subtopic_ids"
        private const val KEY_ONBOARDING_STATUS = "onboarding_status"
        private const val KEY_LAST_UPDATED = "last_updated_ms"
    }
}
