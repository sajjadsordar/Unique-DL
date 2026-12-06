package com.example.data.network

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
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

data class NewsCardCopy(
    val headline: String,
    val subtext: String,
    val categoryTag: String,
    val highlightWord: String,
    val imagePrompt: String,
    val suggestedLayoutIndex: Int
)

class GeminiHttpException(
    val statusCode: Int,
    override val message: String
) : IOException(message)

/**
 * Direct Gemini REST API client using BuildConfig.GEMINI_API_KEY
 * for SSE chat streaming, structured Bengali News Card copywriting, and faceless cartoon illustration generation.
 */
class GeminiDirectClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    companion object {
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
        private const val PLACEHOLDER_KEY = "YOUR_GEMINI_API_KEY"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private val TEXT_MODELS: List<Pair<String, String?>> = listOf(
            "gemini-3.8-flash" to "LOW",
            "gemini-4-hydrogen" to "LOW",
            "gemini-3.5-flash-lite" to "MINIMAL"
        )

        private val IMAGE_MODELS = listOf(
            "gemini-nano-banana-2.1",
            "gemini-3-pro-image"
        )

        private const val ISLAMIC_SCENIC_PHOTO_GUARD =
            "Visual rules: Ultra-high-resolution, serene, realistic scenic photography and architectural aesthetic background " +
                "suitable for a premium Islamic Bengali postcard. " +
                "Focus purely on peaceful landscapes, mosque domes and minarets, glowing brass Islamic lanterns (fanous), " +
                "crescent moon and starry night sky, misty mountain sunrise, tranquil ocean horizon, golden desert dunes, " +
                "or sunlit marble arches with soft volumetric light and bokeh. " +
                "STRICTLY NO cartoons, NO illustrations, NO humans, NO people, NO silhouettes of people, NO hands, " +
                "NO faces, NO animals or living creatures whatsoever. " +
                "ABSOLUTELY ZERO text, Arabic/Bengali/English letters, numbers, captions, or watermarks inside the image."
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

    /**
     * Generates structured Bengali Islamic Postcard copy + scenic photo background prompt
     * tailored for the "Jodi Sotti Hoto – যদি সত্যি হতো" page.
     */
    suspend fun generateNewsCardCopy(
        userInput: String,
        isTopicMode: Boolean
    ): NewsCardCopy = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY.trim()
        if (!hasValidApiKey()) {
            throw GeminiHttpException(
                statusCode = 401,
                message = "GEMINI_API_KEY সেট করা নেই। AI Studio Secrets-এ API key যোগ করুন।"
            )
        }

        val systemInstruction = """
            You are a senior Bengali Islamic editorial designer and writer for the page "Jodi Sotti Hoto – যদি সত্যি হতো".
            The page creates deeply moving, serene, high-craft Bengali Islamic postcards—reminders about faith (ইমান), patience (সবর), gratitude (শুকরিয়া), prayer (নামাজ/দোয়া), trust in Allah (তাওয়াক্কুল), kindness, akhirah, and heartfelt spiritual reflections.

            Respond ONLY with a valid JSON object matching this exact schema (no markdown fences, no commentary):
            {
              "headline": "Heartfelt, dignified, crisp Bengali headline or Islamic reminder (35 to 105 chars)",
              "subtext": "1 to 2 serene Bengali lines adding reflection, dua, or spiritual depth (45 to 145 chars)",
              "categoryTag": "Short 1-2 word Bengali Islamic tag like ইসলামিক বাণী, সবর ও তাওয়াক্কুল, ইমান, দোয়া, জুমআ মুবারক, জীবন ও আখিরাত, শুকরিয়া, যদি সত্যি হতো",
              "highlightWord": "1 or 2 impactful Bengali words verbatim from headline to accent in gold/emerald",
              "imagePrompt": "Rich English photography description for a serene, realistic scenic or Islamic architectural background photo (such as glowing mosque domes at Fajr dawn, brass lantern with warm bokeh, misty mountain sunrise, starry desert night with crescent moon, tranquil ocean dusk, sunlit marble arches). STRICTLY NO cartoons, NO humans, NO people, NO faces, NO animals, ZERO text inside the image.",
              "suggestedLayoutIndex": 0
            }

            Rules:
            - suggestedLayoutIndex must be an integer 0 to 7.
            - In EXACT_TEXT mode: preserve the user's exact Bengali wording cleanly in headline (and subtext if multi-sentence) without altering their message, while choosing a fitting Bengali categoryTag, verbatim highlightWord, and serene scenic photo imagePrompt.
            - In TOPIC mode: write a deeply touching, authentic, respectful Bengali Islamic postcard message on that topic. Never invent fabricated Hadith references; keep reflections authentic and dignified.
            - Never include English words in headline/subtext unless the user wrote them.
        """.trimIndent()

        val prompt = if (isTopicMode) {
            "MODE: TOPIC\nUser Topic: $userInput\nCreate a serene, heartfelt Bengali Islamic postcard in 'Jodi Sotti Hoto – যদি সত্যি হতো' style."
        } else {
            "MODE: EXACT_TEXT\nUser Bengali Text: $userInput\nKeep the user's exact Bengali text cleanly formatted as headline (and subtext if needed), pick a verbatim highlightWord from the headline, and write a serene human-free Islamic scenic photo imagePrompt."
        }

        val modelsToTry = TEXT_MODELS.toMutableList()
        var lastError: Throwable? = null
        var discoveredAdded = false

        var idx = 0
        while (idx < modelsToTry.size) {
            val (modelName, thinkingLevel) = modelsToTry[idx]
            idx++
            try {
                val rawJsonText = executeJsonGenerateContent(
                    apiKey = apiKey,
                    modelName = modelName,
                    systemInstruction = systemInstruction,
                    prompt = prompt,
                    thinkingLevel = thinkingLevel
                )
                return@withContext parseNewsCardCopy(rawJsonText, userInput, isTopicMode)
            } catch (e: GeminiHttpException) {
                lastError = e
                if (e.statusCode == 400 && thinkingLevel != null) {
                    try {
                        val rawJsonText = executeJsonGenerateContent(
                            apiKey = apiKey,
                            modelName = modelName,
                            systemInstruction = systemInstruction,
                            prompt = prompt,
                            thinkingLevel = null
                        )
                        return@withContext parseNewsCardCopy(rawJsonText, userInput, isTopicMode)
                    } catch (retryErr: Throwable) {
                        lastError = retryErr
                    }
                }
                if (e.statusCode == 404 && !discoveredAdded) {
                    discoveredAdded = true
                    val discovered = discoverFallbackFlashModel()
                    if (!discovered.isNullOrBlank() && modelsToTry.none { it.first == discovered }) {
                        modelsToTry.add(discovered to null)
                    }
                }
                if (e.statusCode == 401 || e.statusCode == 403) {
                    throw e
                }
            } catch (e: Throwable) {
                lastError = e
            }
        }

        throw lastError ?: IOException("ইসলামিক পোস্টকার্ড টেক্সট তৈরি করা যায়নি।")
    }

    private suspend fun executeJsonGenerateContent(
        apiKey: String,
        modelName: String,
        systemInstruction: String,
        prompt: String,
        thinkingLevel: String?
    ): String {
        val generationConfigObj = JSONObject().apply {
            put("temperature", 0.72)
            put("maxOutputTokens", 1200)
            put("responseMimeType", "application/json")
            if (!thinkingLevel.isNullOrBlank()) {
                put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevel))
            }
        }

        val payload = JSONObject().apply {
            put(
                "system_instruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemInstruction))
                )
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                    }
                )
            )
            put("generationConfig", generationConfigObj)
        }

        val cleanModel = modelName.removePrefix("models/")
        val request = Request.Builder()
            .url("$BASE_URL/$cleanModel:generateContent")
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(request).awaitResponse().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw GeminiHttpException(response.code, extractApiErrorMessage(rawBody, response.code))
            }
            val text = extractTextFromChunk(rawBody).orEmpty().trim()
            if (text.isBlank()) {
                throw IOException("Empty response from Gemini model $cleanModel.")
            }
            return text
        }
    }

    private fun parseNewsCardCopy(
        rawText: String,
        originalInput: String,
        isTopicMode: Boolean
    ): NewsCardCopy {
        val cleaned = rawText
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val jsonStart = cleaned.indexOf('{')
        val jsonEnd = cleaned.lastIndexOf('}')
        val slice = if (jsonStart >= 0 && jsonEnd > jsonStart) {
            cleaned.substring(jsonStart, jsonEnd + 1)
        } else {
            cleaned
        }

        val obj = runCatching { JSONObject(slice) }.getOrNull()
        val fallbackHeadline = originalInput.trim().take(130).ifBlank { "আল্লাহর উপর ভরসা রাখুন..." }

        val headline = obj?.optString("headline", "").orEmpty().trim()
            .ifBlank { fallbackHeadline }
        val subtext = obj?.optString("subtext", "").orEmpty().trim()
        val categoryTag = obj?.optString("categoryTag", "").orEmpty().trim()
            .ifBlank { if (isTopicMode) "ইসলামিক বাণী" else "যদি সত্যি হতো" }
        val highlightWord = obj?.optString("highlightWord", "").orEmpty().trim()
        val rawPrompt = obj?.optString("imagePrompt", "").orEmpty().trim()
            .ifBlank {
                "Serene golden-hour scenic photography of distant mosque domes silhouetted against a glowing twilight sky with soft clouds and delicate crescent moon."
            }
        val layoutIndex = (obj?.optInt("suggestedLayoutIndex", 0) ?: 0).coerceIn(0, 7)

        return NewsCardCopy(
            headline = headline,
            subtext = subtext,
            categoryTag = categoryTag,
            highlightWord = highlightWord,
            imagePrompt = "$rawPrompt $ISLAMIC_SCENIC_PHOTO_GUARD",
            suggestedLayoutIndex = layoutIndex
        )
    }

    /**
     * Generates a serene, realistic scenic/Islamic architectural background photo
     * (strictly zero cartoons, zero humans, zero animals, zero text).
     */
    suspend fun generateIslamicScenicBitmap(
        imagePrompt: String,
        colorMoodHint: String = ""
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY.trim()
        if (!hasValidApiKey()) {
            return@withContext Result.failure(
                GeminiHttpException(401, "GEMINI_API_KEY missing.")
            )
        }

        val enforcedPrompt = buildString {
            append(imagePrompt.trim())
            if (colorMoodHint.isNotBlank()) {
                append(" Color harmony and lighting mood: ")
                append(colorMoodHint.trim())
                append('.')
            }
            if (!imagePrompt.contains("STRICTLY NO cartoons", ignoreCase = true)) {
                append(' ')
                append(ISLAMIC_SCENIC_PHOTO_GUARD)
            }
        }

        val modelsToTry = IMAGE_MODELS.toMutableList()
        var discoveredAdded = false
        var lastError: Throwable? = null

        var i = 0
        while (i < modelsToTry.size) {
            val model = modelsToTry[i]
            i++
            val modalityVariants = listOf(
                listOf("TEXT", "IMAGE"),
                listOf("IMAGE")
            )
            var modelUnavailable = false
            for (modalities in modalityVariants) {
                try {
                    val bitmap = requestImageBitmap(apiKey, model, enforcedPrompt, modalities)
                    if (bitmap != null) {
                        return@withContext Result.success(bitmap)
                    }
                } catch (e: GeminiHttpException) {
                    lastError = e
                    if (e.statusCode == 404) {
                        modelUnavailable = true
                        break
                    }
                    if (e.statusCode == 401 || e.statusCode == 403 || e.statusCode == 429) {
                        break
                    }
                } catch (e: Throwable) {
                    lastError = e
                    break
                }
            }

            if (modelUnavailable && !discoveredAdded) {
                discoveredAdded = true
                val discovered = discoverFallbackImageModel()
                if (!discovered.isNullOrBlank() && modelsToTry.none { it == discovered }) {
                    modelsToTry.add(discovered)
                }
            }
        }

        Result.failure(lastError ?: IOException("Image generation unavailable for current API quota."))
    }

    private suspend fun requestImageBitmap(
        apiKey: String,
        modelName: String,
        prompt: String,
        modalities: List<String>
    ): Bitmap? {
        val modalitiesArray = JSONArray().apply {
            modalities.forEach { put(it) }
        }
        val payload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("responseModalities", modalitiesArray)
                }
            )
        }

        val cleanModel = modelName.removePrefix("models/")
        val request = Request.Builder()
            .url("$BASE_URL/$cleanModel:generateContent")
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(request).awaitResponse().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw GeminiHttpException(response.code, extractApiErrorMessage(rawBody, response.code))
            }
            return extractBitmapFromResponse(rawBody)
        }
    }

    private fun extractBitmapFromResponse(rawJson: String): Bitmap? {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        val candidates = root.optJSONArray("candidates") ?: return null
        for (c in 0 until candidates.length()) {
            val content = candidates.optJSONObject(c)?.optJSONObject("content") ?: continue
            val parts = content.optJSONArray("parts") ?: continue
            for (p in 0 until parts.length()) {
                val part = parts.optJSONObject(p) ?: continue
                val inlineData = part.optJSONObject("inlineData")
                    ?: part.optJSONObject("inline_data")
                    ?: continue
                val base64 = inlineData.optString("data", "").trim()
                if (base64.isNotEmpty()) {
                    val bytes = runCatching { Base64.decode(base64, Base64.DEFAULT) }.getOrNull()
                        ?: continue
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bmp != null) return bmp
                }
            }
        }
        return null
    }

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

    suspend fun discoverFallbackFlashModel(): String? = withContext(Dispatchers.IO) {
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
                        !name.contains("banana", ignoreCase = true) &&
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

    suspend fun discoverFallbackImageModel(): String? = withContext(Dispatchers.IO) {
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
                    if (supportsGen && (
                            name.contains("banana", ignoreCase = true) ||
                                name.contains("image", ignoreCase = true)
                            )
                    ) {
                        candidates.add(name)
                    }
                }
                candidates.firstOrNull { it.contains("banana", ignoreCase = true) }
                    ?: candidates.firstOrNull { it.contains("pro-image", ignoreCase = true) }
                    ?: candidates.firstOrNull()
            }
        }.getOrNull()
    }

    /**
     * Analyzes a 6-frame timestamped storyboard JPEG of a video part plus its audio drama peaks
     * using Gemini Vision to pick the strongest 6-10s Facebook Hook scene and viral Bengali Top/Bottom headlines.
     */
    suspend fun analyzeVideoPartHook(
        contactSheetJpeg: ByteArray,
        partIndex: Int,
        totalParts: Int,
        partStartSec: Double,
        partEndSec: Double,
        audioPeakSec: Double,
        movieHint: String = ""
    ): com.example.data.model.AiPartHookSuggestion = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY.trim()
        if (!hasValidApiKey()) {
            throw GeminiHttpException(401, "GEMINI_API_KEY is not configured.")
        }

        val imageB64 = Base64.encodeToString(contactSheetJpeg, Base64.NO_WRAP)
        val systemPrompt = """
            You are a viral Bangladeshi Facebook Movie Explanation editor.
            You receive a 3x2 contact sheet of 6 video frames from Part $partIndex of $totalParts of a movie recap video.
            Each frame has a yellow timestamp label (MM:SS) in its corner.
            Your job:
            1. Pick the single most dramatic, suspenseful, emotional, or curiosity-inducing scene timestamp (hookStartSec, in total seconds within [$partStartSec, ${(partEndSec - 8.0).coerceAtLeast(partStartSec)}]) that works best as an opening 6-10 second Facebook Hook Teaser.
               Audio drama peak is around ${audioPeakSec.toInt()}s; prefer strong visual tension/faces/action.
            2. Write a short natural Bengali reason (hookReasonBn, max 12 words) explaining why audiences will stop scrolling at this scene.
            3. Write a punchy viral Facebook TOP bar Bengali headline (topHeadlineBn, 4 to 7 Bengali words, suspenseful setup like "রহস্যময় এই শহরে একবার ঢুকলে" or "মেয়েটি জানতেই পারেনি—যে প্রতিবেশীকে").
            4. Write a matching viral Facebook BOTTOM bar Bengali punchline (bottomHeadlineBn, 4 to 7 Bengali words, dramatic cliffhanger like "জীবন নিয়ে বের হওয়া অসম্ভব!" or "একদিনেই হয়ে যায় কোটিপতি! কিন্তু তারপর...").
            Respond ONLY with valid JSON:
            {"hookStartSec": 125.0, "hookReasonBn": "...", "topHeadlineBn": "...", "bottomHeadlineBn": "..."}
        """.trimIndent()

        val userPrompt = buildString {
            append("Analyze this 6-frame storyboard for Part $partIndex/$totalParts ")
            append("(time range ${partStartSec.toInt()}s to ${partEndSec.toInt()}s, audio drama peak ~${audioPeakSec.toInt()}s).")
            if (movieHint.isNotBlank()) {
                append(" Video context: $movieHint.")
            }
            append(" Return strict JSON only.")
        }

        val partsArray = JSONArray().apply {
            put(
                JSONObject().put(
                    "inline_data",
                    JSONObject().apply {
                        put("mime_type", "image/jpeg")
                        put("data", imageB64)
                    }
                )
            )
            put(JSONObject().put("text", userPrompt))
        }

        val payload = JSONObject().apply {
            put(
                "system_instruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", partsArray)
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.65)
                    put("maxOutputTokens", 512)
                    put("responseMimeType", "application/json")
                }
            )
        }

        var lastError: Throwable? = null
        val modelsToTry = TEXT_MODELS.map { it.first }.toMutableList()
        for (modelName in modelsToTry) {
            try {
                val req = Request.Builder()
                    .url("$BASE_URL/$modelName:generateContent")
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                client.newCall(req).awaitResponse().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw GeminiHttpException(resp.code, extractApiErrorMessage(raw, resp.code))
                    }
                    val text = extractTextFromChunk(raw).orEmpty()
                        .trim()
                        .removePrefix("```json")
                        .removePrefix("```")
                        .removeSuffix("```")
                        .trim()
                    val obj = JSONObject(text)
                    val maxAllowed = (partEndSec - 6.0).coerceAtLeast(partStartSec)
                    val parsedSec = obj.optDouble("hookStartSec", audioPeakSec)
                        .coerceIn(partStartSec, maxAllowed)
                    return@withContext com.example.data.model.AiPartHookSuggestion(
                        hookStartSec = parsedSec,
                        hookReasonBn = obj.optString("hookReasonBn", "").trim()
                            .ifEmpty { "AI দৃশ্য ও সাসপেন্স বিশ্লেষণে সেরা হুক" },
                        topHeadlineBn = obj.optString("topHeadlineBn", "").trim(),
                        bottomHeadlineBn = obj.optString("bottomHeadlineBn", "").trim()
                    )
                }
            } catch (t: Throwable) {
                lastError = t
                if (t is GeminiHttpException && t.statusCode == 401) throw t
            }
        }
        throw lastError ?: IOException("AI Hook analysis failed.")
    }

    /**
     * Analyzes a numbered list of Bengali movie-explanation sentences and returns the smoothest
     * scene/time-transition cut start indices so each part lasts ~2:00–2:35 (strictly under 2:40)
     * and any slight AI TTS voice tone change between parts goes completely unnoticed.
     */
    suspend fun suggestBengaliScriptCutIndices(
        sentences: List<com.example.util.ScriptSentence>,
        pace: com.example.util.VoicePacePreset,
        targetWords: Int = com.example.util.ScriptSplitterEngine.DEFAULT_TARGET_WORDS,
        maxAllowedWords: Int = com.example.util.ScriptSplitterEngine.DEFAULT_MAX_WORDS
    ): List<com.example.util.AiCutDecision> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY.trim()
        if (!hasValidApiKey()) {
            throw GeminiHttpException(
                statusCode = 401,
                message = "GEMINI_API_KEY সেট করা নেই। অফলাইন স্মার্ট স্প্লিট ব্যবহার করুন অথবা Secrets-এ কী যোগ করুন।"
            )
        }

        val safeMaxWords = maxAllowedWords.coerceIn(320, 560)
        val minWords = (targetWords * 0.80).toInt().coerceAtLeast(240)
        val systemPrompt = """
            You are an expert Bangladeshi YouTube Movie Explanation script editor preparing parts for Google AI Studio TTS voiceover.
            The creator's verified speaking speed is ~${pace.wpm.toInt()} Bengali words/min (~410 words = 2 minutes 10 seconds).
            You will receive numbered Bengali sentences with their exact word count [idx | Xw | @TotalWords | P?].
            ("P" means a new paragraph starts at this sentence).

            Goal:
            Choose the sentence indices where Part 2, Part 3, Part 4... should START so that:
            1. Each part targets around $targetWords words (~2:05–2:10 min), and may range between $minWords and $safeMaxWords words (NEVER over $safeMaxWords words, NEVER near 3:00!).
            2. CRITICAL: Start each new part at a natural story/scene/time transition where a tiny voice tone shift feels 100% natural to listeners — for example starting with phrases like "এরপর", "কিছুক্ষণ পর", "ঠিক তখনই", "পরের দিন", "অন্যদিকে", "এদিকে", "তারপর", "হঠাৎ", "পরের দৃশ্যে", "সকালে", "রাতে", "একদিন", "অবশেষে", or a clear shift in scene, location, time, or character focus.
            3. NEVER start a new part in the middle of an active back-and-forth dialogue or continuous action beat if a cleaner scene transition exists within $minWords..$safeMaxWords words.
            4. Do NOT include index 0 (Part 1 always starts at 0).

            Respond ONLY with valid JSON:
            {"cuts":[{"startIndex":18,"reasonBn":"নতুন দৃশ্য ও সময় পরিবর্তন ('কিছুক্ষণ পর')"},{"startIndex":37,"reasonBn":"অন্য চরিত্রের দৃশ্যে পরিবর্তন ('অন্যদিকে')"}]}
        """.trimIndent()

        // Build compact word-count manifest so even 25-minute scripts fit comfortably in prompt budget
        val manifest = buildString {
            var cumWords = 0
            for (s in sentences) {
                cumWords += s.wordCount
                val snippet = if (s.text.length > 95) {
                    s.text.take(65) + " … " + s.text.takeLast(24)
                } else {
                    s.text
                }
                val pFlag = if (s.startsNewParagraph) "|P" else ""
                append("[${s.index}|${s.wordCount}w|@${cumWords}w$pFlag] $snippet\n")
            }
        }

        val prompt = "Target per part: ~$targetWords words (range $minWords..$safeMaxWords words, STRICT MAX $safeMaxWords words). Total sentences: ${sentences.size}.\n\n$manifest"

        val modelsToTry = TEXT_MODELS.toMutableList()
        var lastError: Throwable? = null
        var discoveredAdded = false
        var idx = 0

        while (idx < modelsToTry.size) {
            val (modelName, thinkingLevel) = modelsToTry[idx]
            idx++
            try {
                val rawJson = executeJsonGenerateContent(
                    apiKey = apiKey,
                    modelName = modelName,
                    systemInstruction = systemPrompt,
                    prompt = prompt,
                    thinkingLevel = thinkingLevel
                )
                return@withContext parseAiScriptCutDecisions(rawJson, sentences.size)
            } catch (e: GeminiHttpException) {
                lastError = e
                if (e.statusCode == 400 && thinkingLevel != null) {
                    try {
                        val rawJson = executeJsonGenerateContent(
                            apiKey = apiKey,
                            modelName = modelName,
                            systemInstruction = systemPrompt,
                            prompt = prompt,
                            thinkingLevel = null
                        )
                        return@withContext parseAiScriptCutDecisions(rawJson, sentences.size)
                    } catch (retryErr: Throwable) {
                        lastError = retryErr
                    }
                }
                if (e.statusCode == 404 && !discoveredAdded) {
                    discoveredAdded = true
                    val discovered = discoverFallbackFlashModel()
                    if (!discovered.isNullOrBlank() && modelsToTry.none { it.first == discovered }) {
                        modelsToTry.add(discovered to null)
                    }
                }
                if (e.statusCode == 401 || e.statusCode == 403) throw e
            } catch (t: Throwable) {
                lastError = t
            }
        }

        throw lastError ?: IOException("AI সিন-কাট বিশ্লেষণ ব্যর্থ হয়েছে।")
    }

    private fun parseAiScriptCutDecisions(
        rawText: String,
        sentenceCount: Int
    ): List<com.example.util.AiCutDecision> {
        val cleaned = rawText
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        val slice = if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
        val root = JSONObject(slice)
        val arr = root.optJSONArray("cuts") ?: return emptyList()
        val out = mutableListOf<com.example.util.AiCutDecision>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val cutIdx = item.optInt("startIndex", -1)
            if (cutIdx in 1 until sentenceCount) {
                val reason = item.optString("reasonBn", "").trim()
                    .ifEmpty { "গল্পের নতুন দৃশ্য থেকে স্মুথ শুরু" }
                out.add(com.example.util.AiCutDecision(cutIdx, reason))
            }
        }
        return out.distinctBy { it.startSentenceIndex }.sortedBy { it.startSentenceIndex }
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
