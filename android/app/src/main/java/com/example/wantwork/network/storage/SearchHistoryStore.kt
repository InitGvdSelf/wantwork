package com.example.wantwork.storage

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray

/**
 * Простое хранилище истории поисков.
 * - Персистит список строк в SharedPreferences как JSON-массив.
 * - Держит StateFlow, чтобы UI обновлялся «на лету».
 */
object SearchHistoryStore {
    private const val PREFS = "search_history_prefs"
    private const val KEY_LIST = "history_list"
    private const val LIMIT = 10

    private lateinit var prefs: SharedPreferences

    private val _history = MutableStateFlow<List<String>>(emptyList())
    val history: StateFlow<List<String>> get() = _history

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _history.value = load()
    }

    fun add(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return

        val current = load().toMutableList()
        current.removeAll { it.equals(q, ignoreCase = true) } // убираем дубликат
        current.add(0, q)                                    // добавляем наверх
        if (current.size > LIMIT) current.subList(LIMIT, current.size).clear()
        save(current)
    }

    fun clear() = save(emptyList())
    
    fun lastOrNull(): String? = _history.value.firstOrNull()

    // --- внутреннее ---
    private fun load(): List<String> {
        val json = prefs.getString(KEY_LIST, "[]") ?: "[]"
        val arr = JSONArray(json)
        val list = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) list.add(arr.getString(i))
        return list
    }

    private fun save(list: List<String>) {
        prefs.edit().putString(KEY_LIST, JSONArray(list).toString()).apply()
        _history.value = list
    }
}