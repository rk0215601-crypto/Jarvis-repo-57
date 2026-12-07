package com.jarvis.assistant

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal object GeminiClient {
    private const val MODEL = "gemini-2.5-flash"

    fun generate(apiKey: String, history: List<ChatMessage>, preferredLanguage: String): String {
        val contents = JSONArray()
        history.takeLast(20).forEach { message ->
            val parts = JSONArray().put(JSONObject().put("text", message.text))
            contents.put(JSONObject()
                .put("role", if (message.fromUser) "user" else "model")
                .put("parts", parts))
        }

        val languageInstruction = if (preferredLanguage == "English") {
            "You are Jarvis. Reply in clear, natural English unless the user explicitly asks for another language."
        } else {
            "You are Jarvis. Reply in natural Hindi (Devanagari) unless the user explicitly asks for another language. Keep technical terms in English when helpful."
        }
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", languageInstruction))))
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
