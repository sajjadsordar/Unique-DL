package com.example.data.network

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class GeminiTurn(
    val role: String,
    val text: String
)

class GeminiHttpException(
    val statusCode: Int,
    override val message: String
) : IOException(message)

/**
 * Direct Gemini REST API streaming client using BuildConfig.GEMINI_API_KEY
 * via Server-Sent Events (SSE) — works on any sideloaded Android device without Firebase App Check.
 */
class GeminiDirectClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    companion object {
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
        private const val PLACEHOLDER_KEY = "YOUR_GEMINI_API_KEY"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    fun hasValidApiKey(): Boolean {
        val key = BuildConfig.GEMINI_API_KEY.trim()
        return key.isNotEmpty() &&
            !key.equals(PLACEHOLDER_KEY, ignoreCase = true) &&
            !key.startsWith("YOUR_", ignoreCase = true)
    }

    fun streamGenerateContent(
        modelName: String,
        systemInstruction: String,
        history: List<GeminiTurn>,
        prompt: String,
        thinkingLevel: String? = null
    ): Flow<String> = flow {
        val apiKey = BuildConfig.GEMINI_API_KEY.trim()
        if (!hasValidApiKey()) {
            throw GeminiHttpException(
                statusCode = 401,
                message = "GEMINI_API_KEY is missing or still set to its placeholder value."
            )
        }

        val contentsArray = JSONArray()
        for (turn in history) {
            if (turn.text.isBlank()) continue
            contentsArray.put(
                JSONObject().apply {
                    put("role", turn.role)
                    put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", turn.text))
                    )
                }
            )
        }
        contentsArray.put(
            JSONObject().apply {
                put("role", "user")
                put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", prompt))
                )
            }
        )

        val generationConfigObj = JSONObject().apply {
            put("temperature", 0.7)
            put("maxOutputTokens", 4096)
            if (!thinkingLevel.isNullOrBlank()) {
                put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevel))
            }
        }

        val payload = JSONObject().apply {
            if (systemInstruction.isNotBlank()) {
                put(
                    "system_instruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemInstruction))
                    )
                )
            }
            put("contents", contentsArray)
            put("generationConfig", generationConfigObj)
        }

        val cleanModel = modelName.removePrefix("models/")
        val request = Request.Builder()
            .url("$BASE_URL/$cleanModel:streamGenerateContent?alt=sse")
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .header("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(request).awaitResponse().use { response ->
            if (!response.isSuccessful) {
                val rawErr = response.body?.string().orEmpty()
                val parsedMsg = extractApiErrorMessage(rawErr, response.code)
                throw GeminiHttpException(response.code, parsedMsg)
            }

            val body = response.body
                ?: throw IOException("Empty response stream from Gemini API.")

            val reader = body.charStream().buffered()
            val eventData = StringBuilder()

            while (true) {
                currentCoroutineContext().ensureActive()
                val line = reader.readLine() ?: break
                when {
                    line.startsWith("data:") -> {
                        val content = line.removePrefix("data:").trim()
                        if (content.isNotEmpty() && content != "[DONE]") {
                            eventData.append(content)
                        }
                    }
                    line.isBlank() && eventData.isNotEmpty() -> {
                        val chunkText = extractTextFromChunk(eventData.toString())
                        eventData.setLength(0)
                        if (!chunkText.isNullOrEmpty()) {
                            emit(chunkText)
                        }
                    }
                }
            }

            if (eventData.isNotEmpty()) {
                val tailText = extractTextFromChunk(eventData.toString())
                if (!tailText.isNullOrEmpty()) {
                    emit(tailText)
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun extractTextFromChunk(jsonChunk: String): String? {
        val root = runCatching { JSONObject(jsonChunk) }.getOrNull() ?: return null
        val candidates = root.optJSONArray("candidates") ?: return null
        if (candidates.length() == 0) return null
        val content = candidates.optJSONObject(0)?.optJSONObject("content") ?: return null
        val parts = content.optJSONArray("parts") ?: return null

        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            // Skip internal reasoning/thought blocks when present
            if (part.optBoolean("thought", false)) continue
            val text = part.optString("text", "")
            if (text.isNotEmpty()) {
                sb.append(text)
            }
        }
        return sb.toString().takeIf { it.isNotEmpty() }
    }

    private fun extractApiErrorMessage(rawBody: String, httpCode: Int): String {
        val root = runCatching { JSONObject(rawBody) }.getOrNull()
        val msg = root?.optJSONObject("error")?.optString("message", "").orEmpty().trim()
        return if (msg.isNotBlank()) {
            "HTTP $httpCode: $msg"
        } else {
            "Gemini API request failed (HTTP $httpCode)."
        }
    }

    suspend fun discoverFallbackFlashModel(): String? = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY.trim()
        if (!hasValidApiKey()) return@withContext null
        val req = Request.Builder()
            .url(BASE_URL)
            .header("Accept", "application/json")
            .header("x-goog-api-key", apiKey)
            .get()
            .build()
        runCatching {
            client.newCall(req).awaitResponse().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                val models = JSONObject(body).optJSONArray("models") ?: return@use null
                val candidates = mutableListOf<String>()
                for (i in 0 until models.length()) {
                    val item = models.optJSONObject(i) ?: continue
                    val name = item.optString("name", "").removePrefix("models/")
                    val methods = item.optJSONArray("supportedGenerationMethods") ?: continue
                    var supportsGen = false
                    for (m in 0 until methods.length()) {
                        if (methods.optString(m) == "generateContent") {
                            supportsGen = true
                            break
                        }
                    }
                    if (supportsGen && name.startsWith("gemini-", ignoreCase = true) &&
                        !name.contains("embedding", ignoreCase = true) &&
                        !name.contains("image", ignoreCase = true) &&
                        !name.contains("tts", ignoreCase = true)
                    ) {
                        candidates.add(name)
                    }
                }
                candidates.firstOrNull { it.contains("flash", ignoreCase = true) && !it.contains("lite", ignoreCase = true) }
                    ?: candidates.firstOrNull { it.contains("flash", ignoreCase = true) }
                    ?: candidates.firstOrNull()
            }
        }.getOrNull()
    }

    private suspend fun Call.awaitResponse(): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation {
            runCatching { cancel() }
        }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) {
                    cont.resumeWithException(e)
                }
            }

            override fun onResponse(call: Call, response: Response) {
                if (cont.isActive) {
                    cont.resume(response)
                } else {
                    response.close()
                }
            }
        })
    }
}
