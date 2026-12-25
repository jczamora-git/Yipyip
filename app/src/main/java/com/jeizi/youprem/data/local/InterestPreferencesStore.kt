package com.jeizi.youprem.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class OnboardingStatus {
    NOT_STARTED,
    COMPLETED,
    SKIPPED
}

data class InterestPreferences(
    val selectedInterestIds: Set<String> = emptySet(),
    val selectedSubtopicIds: Set<String> = emptySet(),
    val customTopicsByInterest: Map<String, List<String>> = emptyMap(),
    val onboardingStatus: OnboardingStatus = OnboardingStatus.NOT_STARTED,
    val appIntroCompleted: Boolean = false,
    val useActivityForRecommendations: Boolean = true,
    val lastUpdatedMs: Long = 0L
) {
    fun customTopicsFor(interestId: String): List<String> =
        customTopicsByInterest[interestId].orEmpty()

    val totalCustomTopicsCount: Int
        get() = customTopicsByInterest.values.sumOf { it.size }
}

/**
 * Local-first persistence for user interests, subtopics, custom specific topics,
 * and onboarding status. Completely independent from Followed Creators, Saved Videos,
 * and Watch History. Preserves existing saved subtopics across upgrades.
 */
class InterestPreferencesStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(loadPreferences())
    val preferences: StateFlow<InterestPreferences> = _preferences.asStateFlow()

    val shouldShowAppIntro: Boolean
        get() = !_preferences.value.appIntroCompleted &&
            _preferences.value.onboardingStatus == OnboardingStatus.NOT_STARTED

    val shouldOfferOnboarding: Boolean
        get() = _preferences.value.onboardingStatus == OnboardingStatus.NOT_STARTED

    fun markAppIntroCompleted() {
        update {
            it.copy(
                appIntroCompleted = true,
                lastUpdatedMs = System.currentTimeMillis()
            )
        }
    }

    fun setUseActivityForRecommendations(enabled: Boolean) {
        update {
            it.copy(
                useActivityForRecommendations = enabled,
                lastUpdatedMs = System.currentTimeMillis()
            )
        }
    }

    fun saveSelections(
        interestIds: Set<String>,
        subtopicIds: Set<String>,
        customTopicsByInterest: Map<String, List<String>> = _preferences.value.customTopicsByInterest
    ) {
        update {
            it.copy(
                selectedInterestIds = interestIds,
                selectedSubtopicIds = subtopicIds,
                customTopicsByInterest = sanitizeCustomTopicsMap(customTopicsByInterest),
                lastUpdatedMs = System.currentTimeMillis()
            )
        }
    }

    fun markCompleted(
        interestIds: Set<String>,
        subtopicIds: Set<String>,
        customTopicsByInterest: Map<String, List<String>> = _preferences.value.customTopicsByInterest
    ) {
        update {
            it.copy(
                selectedInterestIds = interestIds,
                selectedSubtopicIds = subtopicIds,
                customTopicsByInterest = sanitizeCustomTopicsMap(customTopicsByInterest),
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
                customTopicsByInterest = emptyMap(),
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
        val storedIntroDone = prefs.getBoolean(KEY_APP_INTRO_COMPLETED, false)
        // Existing users who already completed/skipped Personalization must never be forced
        // through the new App Introduction after updating.
        val introCompleted = storedIntroDone || status != OnboardingStatus.NOT_STARTED
        if (introCompleted && !storedIntroDone) {
            prefs.edit().putBoolean(KEY_APP_INTRO_COMPLETED, true).apply()
        }
        return InterestPreferences(
            selectedInterestIds = readStringSet(KEY_INTEREST_IDS),
            selectedSubtopicIds = readStringSet(KEY_SUBTOPIC_IDS),
            customTopicsByInterest = readCustomTopicsMap(KEY_CUSTOM_TOPICS),
            onboardingStatus = status,
            appIntroCompleted = introCompleted,
            useActivityForRecommendations = prefs.getBoolean(KEY_USE_ACTIVITY_RECOMMENDATIONS, true),
            lastUpdatedMs = prefs.getLong(KEY_LAST_UPDATED, 0L)
        )
    }

    private fun persistPreferences(data: InterestPreferences) {
        prefs.edit()
            .putString(KEY_INTEREST_IDS, writeStringSet(data.selectedInterestIds))
            .putString(KEY_SUBTOPIC_IDS, writeStringSet(data.selectedSubtopicIds))
            .putString(KEY_CUSTOM_TOPICS, writeCustomTopicsMap(data.customTopicsByInterest))
            .putString(KEY_ONBOARDING_STATUS, data.onboardingStatus.name)
            .putBoolean(KEY_APP_INTRO_COMPLETED, data.appIntroCompleted)
            .putBoolean(KEY_USE_ACTIVITY_RECOMMENDATIONS, data.useActivityForRecommendations)
            .putLong(KEY_LAST_UPDATED, data.lastUpdatedMs)
            .apply()
    }

    private fun sanitizeCustomTopicsMap(
        raw: Map<String, List<String>>
    ): Map<String, List<String>> {
        val result = linkedMapOf<String, List<String>>()
        raw.forEach { (interestId, topics) ->
            val key = interestId.trim()
            if (key.isEmpty()) return@forEach
            val seen = mutableSetOf<String>()
            val cleaned = buildList {
                topics.forEach { topic ->
                    val trimmed = topic.trim().take(MAX_TOPIC_LENGTH)
                    if (trimmed.isNotEmpty() && seen.add(trimmed.lowercase())) {
                        add(trimmed)
                    }
                    if (size >= MAX_CUSTOM_TOPICS_PER_INTEREST) return@forEach
                }
            }
            if (cleaned.isNotEmpty()) {
                result[key] = cleaned
            }
        }
        return result
    }

    private fun readCustomTopicsMap(key: String): Map<String, List<String>> {
        val raw = prefs.getString(key, null).orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = linkedMapOf<String, List<String>>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val interestId = keys.next()
                val arr = obj.optJSONArray(interestId) ?: continue
                val topics = buildList {
                    for (i in 0 until arr.length()) {
                        val value = arr.optString(i).trim()
                        if (value.isNotEmpty()) add(value)
                    }
                }
                if (topics.isNotEmpty()) {
                    result[interestId] = topics
                }
            }
            sanitizeCustomTopicsMap(result)
        }.getOrDefault(emptyMap())
    }

    private fun writeCustomTopicsMap(values: Map<String, List<String>>): String {
        val obj = JSONObject()
        values.forEach { (interestId, topics) ->
            val arr = JSONArray()
            topics.forEach { arr.put(it) }
            obj.put(interestId, arr)
        }
        return obj.toString()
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
        private const val KEY_CUSTOM_TOPICS = "custom_topics_by_interest_json"
        private const val KEY_ONBOARDING_STATUS = "onboarding_status"
        private const val KEY_APP_INTRO_COMPLETED = "app_intro_completed_v1"
        private const val KEY_USE_ACTIVITY_RECOMMENDATIONS = "use_activity_recommendations"
        private const val KEY_LAST_UPDATED = "last_updated_ms"
        const val MAX_TOPIC_LENGTH = 40
        const val MAX_CUSTOM_TOPICS_PER_INTEREST = 8
    }
}
