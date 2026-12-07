package com.jarvis.assistant

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal object GeminiClient {
    private const val MODEL = "gemini-2.5-flash"

    fun generate(
        apiKey: String,
        history: List<ChatMessage>,
        preferredLanguage: String,
        savedMemories: List<String>
    ): String {
        val contents = JSONArray()
        history.takeLast(30).forEach { message ->
            val parts = JSONArray().put(JSONObject().put("text", message.text))
            contents.put(JSONObject()
                .put("role", if (message.fromUser) "user" else "model")
                .put("parts", parts))
        }

        val languageInstruction = when (preferredLanguage) {
            "Hindi" -> "Reply in natural Hindi (Devanagari), unless the user asks otherwise."
            "English" -> "Reply in clear, natural English, unless the user asks otherwise."
            "Bengali" -> "Reply in natural Bengali, unless the user asks otherwise."
            "Spanish" -> "Reply in natural Spanish, unless the user asks otherwise."
            "French" -> "Reply in natural French, unless the user asks otherwise."
            "German" -> "Reply in natural German, unless the user asks otherwise."
            "Japanese" -> "Reply in natural Japanese, unless the user asks otherwise."
            "Arabic" -> "Reply in natural Arabic, unless the user asks otherwise."
            else -> "Automatically detect the language of the user's latest message and reply in that same language. Support Hindi, English, Bengali, Spanish, French, German, Japanese, Arabic, and other languages."
        }
        val memoryContext = savedMemories.takeLast(30).joinToString("\\n") { "- $it" }
        val contextInstruction = buildString {
            append("You are Jarvis, a helpful assistant. Use the recent conversation to understand references such as 'it', 'that', and follow-up requests. Do not ask the user to repeat details already present in the conversation. Be consistent with previous decisions. ")
            if (memoryContext.isNotBlank()) append("\\nRelevant user-saved memory (use only when relevant):\\n").append(memoryContext)
        }
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", "$contextInstruction\\n$languageInstruction"))))
            .put("contents", contents)
            .put("generationConfig", JSONObject().put("maxOutputTokens", 512).put("thinkingConfig", JSONObject().put("thinkingBudget", 0)))
        val connection = (URL("https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent").openConnection() as HttpURLConnection)
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 20000
            connection.readTimeout = 60000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("x-goog-api-key", apiKey)
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream.bufferedReader().use { it.readText() }
            val json = JSONObject(responseText)
            if (code !in 200..299) {
                val message = json.optJSONObject("error")?.optString("message")
                throw IllegalStateException(message?.takeIf { it.isNotBlank() } ?: "Request failed (HTTP $code).")
            }
            val candidates = json.optJSONArray("candidates")
                ?: throw IllegalStateException("Gemini returned no answer.")
            val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                ?: throw IllegalStateException("Gemini returned an empty answer.")
            val answer = buildString {
                for (i in 0 until parts.length()) {
                    val text = parts.optJSONObject(i)?.optString("text").orEmpty()
                    if (text.isNotBlank()) append(text)
                }
            }.trim()
            if (answer.isBlank()) throw IllegalStateException("Gemini returned an empty answer.")
            return answer
        } finally {
            connection.disconnect()
        }
    }
}
