package com.jeizi.youprem.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/**
 * Lightweight local persistence for recent search queries using SharedPreferences.
 */
class SearchHistoryStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _recentQueries = MutableStateFlow(loadQueries())
    val recentQueries: StateFlow<List<String>> = _recentQueries.asStateFlow()

    fun addQuery(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isEmpty()) return
        val updated = _recentQueries.value
            .filterNot { it.equals(query, ignoreCase = true) }
            .toMutableList()
            .apply { add(0, query) }
            .take(MAX_QUERIES)
        persistQueries(updated)
        _recentQueries.value = updated
    }

    fun removeQuery(query: String) {
        val updated = _recentQueries.value.filterNot { it.equals(query, ignoreCase = true) }
        persistQueries(updated)
        _recentQueries.value = updated
    }

    fun clearAll() {
        persistQueries(emptyList())
        _recentQueries.value = emptyList()
    }

    private fun loadQueries(): List<String> {
        val raw = prefs.getString(KEY_QUERIES, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun persistQueries(queries: List<String>) {
        val array = JSONArray()
        queries.forEach { array.put(it) }
        prefs.edit().putString(KEY_QUERIES, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "youprem_search_history"
        private const val KEY_QUERIES = "recent_queries_json"
        private const val MAX_QUERIES = 15
    }
}
