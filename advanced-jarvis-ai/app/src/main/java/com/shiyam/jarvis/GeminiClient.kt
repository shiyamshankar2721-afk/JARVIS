package com.shiyam.jarvis

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GeminiClient {
    private val http = OkHttpClient.Builder()
        .callTimeout(45, TimeUnit.SECONDS)
        .build()

    suspend fun ask(apiKey: String, prompt: String): String = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "Add your Gemini API key in Settings first." }
        val body = JSONObject().apply {
            put("contents", org.json.JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("parts", org.json.JSONArray().put(JSONObject().put("text", prompt)))
            }))
            put("systemInstruction", JSONObject().put("parts", org.json.JSONArray().put(
                JSONObject().put("text", "You are JARVIS, a helpful, concise, polite personal AI assistant. Never claim to control phone functions unless the app actually performs that action.")
            )))
            put("generationConfig", JSONObject().put("temperature", 0.7).put("maxOutputTokens", 1200))
        }
        val request = Request.Builder()
             .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent")
            .addHeader("x-goog-api-key", apiKey)
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        http.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching { JSONObject(raw).getJSONObject("error").getString("message") }.getOrDefault("HTTP ${response.code}")
                throw IllegalStateException(message)
            }
            val json = JSONObject(raw)
            json.optJSONArray("candidates")?.optJSONObject(0)
                ?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)
                ?.optString("text")?.takeIf { it.isNotBlank() }
                ?: "I couldn't generate a response. Please try again."
        }
    }
}
