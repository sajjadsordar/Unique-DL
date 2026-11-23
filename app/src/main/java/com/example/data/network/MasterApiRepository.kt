package com.example.data.network

import com.example.data.model.ApiToolId
import com.example.data.model.KeyValueInfo
import com.example.data.model.ToolResponseResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class MasterApiRepository {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    companion object {
        private const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    suspend fun executeTool(
        toolId: ApiToolId,
        input: String,
        extraParam: String? = null
    ): Result<ToolResponseResult> = withContext(Dispatchers.IO) {
        val trimmedInput = input.trim()
        if (trimmedInput.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter a valid input first."))
        }

        val startTime = System.currentTimeMillis()
        try {
            val request = buildRequest(toolId, trimmedInput, extraParam?.trim())
            client.newCall(request).execute().use { response ->
                val latencyMs = System.currentTimeMillis() - startTime
                val contentType = response.header("Content-Type").orEmpty().lowercase()

                // Handle direct binary image responses (e.g., AI Image Generator API)
                if (contentType.startsWith("image/")) {
                    val bytes = response.body?.bytes()
                    if (bytes != null && bytes.isNotEmpty()) {
                        return@withContext Result.success(
                            ToolResponseResult(
                                toolId = toolId,
                                httpStatus = response.code,
                                latencyMs = latencyMs,
                                headline = "Generated AI Artwork",
                                badgeStatus = "IMAGE READY",
                                badgePositive = true,
                                imageBytes = bytes,
                                infoFields = listOf(
                                    KeyValueInfo("Prompt", trimmedInput, isHighlighted = true),
                                    KeyValueInfo("Format", contentType),
                                    KeyValueInfo("Size", "${bytes.size / 1024} KB")
                                ),
                                rawResponse = "Binary image stream ($contentType, ${bytes.size} bytes)\nEndpoint: ${request.url}"
                            )
                        )
                    }
                }

                val bodyText = response.body?.string().orEmpty()
                if (!response.isSuccessful && bodyText.isBlank()) {
                    return@withContext Result.failure(
                        IOException("Server returned HTTP ${response.code} (${response.message})")
                    )
                }

                val parsed = ResponseParser.parseTextResponse(
                    toolId = toolId,
                    httpStatus = response.code,
                    latencyMs = latencyMs,
                    rawBody = bodyText,
                    originalInput = trimmedInput
                )
                Result.success(parsed)
            }
        } catch (e: Exception) {
            Result.failure(
                IOException(e.localizedMessage ?: "Network request failed. Please check your connection.", e)
            )
        }
    }

    private fun buildRequest(toolId: ApiToolId, input: String, extraParam: String?): Request {
        val baseHeaders = Request.Builder()
            .header("User-Agent", BROWSER_USER_AGENT)
            .header("Accept", "application/json, text/plain, text/html, */*")

        return when (toolId) {
            // 1. YT Banner Download API
            ApiToolId.YT_BANNER -> {
                val formBody = FormBody.Builder()
                    .add("action", "yt_banner_download")
                    .add("yt_url", input)
                    .build()
                baseHeaders
                    .url("https://tubepilot.ai/wp-admin/admin-ajax.php")
                    .header("Origin", "https://tubepilot.ai")
                    .header("Referer", "https://tubepilot.ai/")
                    .header("X-Requested-With", "XMLHttpRequest")
                    .post(formBody)
                    .build()
            }

            // 2. YT Video Thumbnail Download API
            ApiToolId.YT_THUMBNAIL -> {
                val formBody = FormBody.Builder()
                    .add("action", "yt_img_download")
                    .add("yt_url", input)
                    .build()
                baseHeaders
                    .url("https://tubepilot.ai/wp-admin/admin-ajax.php")
                    .header("Origin", "https://tubepilot.ai")
                    .header("Referer", "https://tubepilot.ai/")
                    .header("X-Requested-With", "XMLHttpRequest")
                    .post(formBody)
                    .build()
            }

            // 3. YT Subscribe Live Count API
            ApiToolId.YT_LIVE_SUBS -> {
                val nonce = extraParam.takeUnless { it.isNullOrBlank() } ?: "50bdc1c3f9"
                val formBody = FormBody.Builder()
                    .add("action", "yt_subs_counter")
                    .add("yt_url", input)
                    .add("nonce", nonce)
                    .build()
                baseHeaders
                    .url("https://tubepilot.ai/wp-admin/admin-ajax.php")
                    .header("Origin", "https://tubepilot.ai")
                    .header("Referer", "https://tubepilot.ai/")
                    .header("X-Requested-With", "XMLHttpRequest")
                    .post(formBody)
                    .build()
            }

            // 4. YT Video Download API
            ApiToolId.YT_VIDEO_DL -> {
                val security = extraParam.takeUnless { it.isNullOrBlank() } ?: "6a6b32605f"
                val formBody = FormBody.Builder()
                    .add("action", "process_video_url")
                    .add("video_url", input)
                    .add("security", security)
                    .build()
                baseHeaders
                    .url("https://www.snapyt.app/wp-admin/admin-ajax.php")
                    .header("Origin", "https://www.snapyt.app")
                    .header("Referer", "https://www.snapyt.app/")
                    .header("X-Requested-With", "XMLHttpRequest")
                    .post(formBody)
                    .build()
            }

            // 5. YouTube Monetized Checker API (multipart/form-data)
            ApiToolId.YT_MONETIZATION -> {
                val multipart = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("action", "yt_monetization")
                    .addFormDataPart("url", input)
                    .build()
                baseHeaders
                    .url("https://tubepilot.ai/wp-admin/admin-ajax.php")
                    .header("Origin", "https://tubepilot.ai")
                    .header("Referer", "https://tubepilot.ai/")
                    .header("X-Requested-With", "XMLHttpRequest")
                    .post(multipart)
                    .build()
            }

            // 6. YT Title & Description Copy API (JSON array ["<videoId>"])
            ApiToolId.YT_TITLE_DESC -> {
                val videoId = ResponseParser.extractYouTubeVideoId(input)
                val payload = JSONArray().put(videoId).toString()
                baseHeaders
                    .url("https://www.toolsoverflow.com/youtube/youtube-title-description-extractor")
                    .header("Origin", "https://www.toolsoverflow.com")
                    .header("Referer", "https://www.toolsoverflow.com/youtube/youtube-title-description-extractor")
                    .header("Accept", "text/x-component, application/json, */*")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            }

            // 7. TikTok Video Downloader API
            ApiToolId.TIKTOK_DL -> {
                val payload = JSONObject().put("url", input).toString()
                baseHeaders
                    .url("https://www.tiksnap.es/api/search")
                    .header("Origin", "https://www.tiksnap.es")
                    .header("Referer", "https://www.tiksnap.es/")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            }

            // 8. Instagram Video Downloader API
            ApiToolId.INSTAGRAM_DL -> {
                val payload = JSONObject().put("url", input).toString()
                baseHeaders
                    .url("https://www.instadl.org/api/download")
                    .header("Origin", "https://www.instadl.org")
                    .header("Referer", "https://www.instadl.org/")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            }

            // 9. Facebook Video Downloader API
            ApiToolId.FACEBOOK_DL -> {
                val payload = JSONObject().put("url", input).toString()
                baseHeaders
                    .url("https://fdownloader.vn/api/download")
                    .header("Origin", "https://fdownloader.vn")
                    .header("Referer", "https://fdownloader.vn/")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            }

            // 10. Pinterest Video Downloader API
            ApiToolId.PINTEREST_DL -> {
                val formBody = FormBody.Builder()
                    .add("url", input)
                    .build()
                baseHeaders
                    .url("https://www.printdwn.com/")
                    .header("Origin", "https://www.printdwn.com")
                    .header("Referer", "https://www.printdwn.com/")
                    .post(formBody)
                    .build()
            }

            // 11. X (Twitter) Video Downloader API
            ApiToolId.X_TWITTER_DL -> {
                val formBody = FormBody.Builder()
                    .add("page", input)
                    .add("ftype", "all")
                    .add("ajax", "1")
                    .build()
                baseHeaders
                    .url("https://twmate.com/en2/?")
                    .header("Origin", "https://twmate.com")
                    .header("Referer", "https://twmate.com/en2/")
                    .header("X-Requested-With", "XMLHttpRequest")
                    .post(formBody)
                    .build()
            }

            // 12. Number Info API
            ApiToolId.NUMBER_INFO -> {
                val cleanNumber = input.replace(Regex("[\\s\\-()]"), "")
                val httpUrl = "https://truecaller.lmnx9.workers.dev/".toHttpUrl()
                    .newBuilder()
                    .addQueryParameter("number", cleanNumber)
                    .build()
                baseHeaders
                    .url(httpUrl)
                    .get()
                    .build()
            }
        }
    }
}
