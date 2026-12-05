package com.jarvis.assistant

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal object ChatStorage {
    private const val PREFS = "jarvis_chat_storage"
    private const val KEY_CHATS = "saved_chats"

    fun load(context: Context): List<ChatSession> {
        return try {
            val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_CHATS, "[]") ?: "[]"
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val messagesJson = item.optJSONArray("messages") ?: JSONArray()
                    val messages = buildList {
                        for (j in 0 until messagesJson.length()) {
                            val message = messagesJson.optJSONObject(j) ?: continue
                            add(ChatMessage(message.optString("text"), message.optBoolean("fromUser")))
                        }
                    }
                    add(ChatSession(item.optString("id"), item.optString("title", "New chat"), item.optLong("updatedAt"), messages))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(context: Context, chats: List<ChatSession>) {
        try {
            val array = JSONArray()
            chats.sortedByDescending { it.updatedAt }.take(100).forEach { chat ->
                val item = JSONObject()
                item.put("id", chat.id)
                item.put("title", chat.title)
                item.put("updatedAt", chat.updatedAt)
                val messages = JSONArray()
                chat.messages.forEach { message ->
                    messages.put(JSONObject().put("text", message.text).put("fromUser", message.fromUser))
                }
                item.put("messages", messages)
                array.put(item)
            }
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_CHATS, array.toString()).apply()
        } catch (_: Exception) {
            // Keep chat UI usable if local storage is temporarily unavailable.
        }
    }
}
