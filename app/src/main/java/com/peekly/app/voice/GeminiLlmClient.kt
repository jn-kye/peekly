package com.peekly.app.voice

import com.peekly.app.data.preferences.UserPreferencesRepository
import com.peekly.app.domain.repository.LlmClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GeminiLlmClient @Inject constructor(
    private val prefsRepo: UserPreferencesRepository
) : LlmClient {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun generateStructuredJson(
        systemPrompt: String,
        userPrompt: String,
        jsonSchema: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = prefsRepo.getGeminiApiKey()
            ?.takeIf { it.isNotBlank() }
            ?: return@withContext Result.failure(IllegalStateException("Gemini API key not set"))

        val schemaElement = runCatching { json.parseToJsonElement(jsonSchema) }
            .getOrElse { return@withContext Result.failure(it) }

        val payload = buildJsonObject {
            putJsonObject("systemInstruction") {
                putJsonArray("parts") {
                    addJsonObject { put("text", systemPrompt) }
                }
            }
            putJsonArray("contents") {
                addJsonObject {
                    put("role", "user")
                    putJsonArray("parts") {
                        addJsonObject { put("text", userPrompt) }
                    }
                }
            }
            putJsonObject("generationConfig") {
                put("responseMimeType", "application/json")
                put("responseSchema", schemaElement)
                put("temperature", 0.2)
            }
        }.toString()

        var connection: HttpURLConnection? = null
        try {
            val url = URL(ENDPOINT)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("x-goog-api-key", apiKey)
            }

            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(payload)
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Gemini HTTP $code"))
            }

            val root = json.parseToJsonElement(body).jsonObject
            val text = root["candidates"]
                ?.jsonArray
                ?.firstOrNull()
                ?.jsonObject
                ?.get("content")
                ?.jsonObject
                ?.get("parts")
                ?.jsonArray
                ?.firstOrNull()
                ?.jsonObject
                ?.get("text")
                ?.jsonPrimitive
                ?.content
                ?.takeIf { it.isNotBlank() }
                ?: return@withContext Result.failure(IllegalStateException("Empty Gemini response"))

            Result.success(text)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            connection?.disconnect()
        }
    }

    private companion object {
        const val ENDPOINT =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"
    }
}
