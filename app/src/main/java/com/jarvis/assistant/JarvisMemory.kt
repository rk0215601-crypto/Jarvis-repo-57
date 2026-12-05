package com.jarvis.assistant

import android.content.Context
import org.json.JSONArray

/** Explicit, user-controlled local memory. Nothing is uploaded or inferred from chats. */
internal object JarvisMemory {
    private const val PREFS = "jarvis_memory"
    private const val KEY_ITEMS = "memory_items"
    private const val MAX_ITEMS = 100

    fun load(context: Context): List<String> {
        return try {
            val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_ITEMS, "[]") ?: "[]"
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim()
                    if (value.isNotBlank()) add(value)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun remember(context: Context, note: String) {
        val clean = note.trim().take(300)
        if (clean.isBlank()) return
        val items = load(context).filterNot { it.equals(clean, ignoreCase = true) }
        val array = JSONArray()
        (listOf(clean) + items).take(MAX_ITEMS).forEach { array.put(it) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_ITEMS, array.toString()).apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY_ITEMS).apply()
    }
}
