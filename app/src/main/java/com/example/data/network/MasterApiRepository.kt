package com.example.data.network

import com.example.data.model.ApiToolId
import com.example.data.model.MediaLink
import com.example.data.model.MediaType
import com.example.data.model.ToolResponseResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class MasterApiRepository {

    private val cookieJar = InMemoryCookieJar()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(55, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    companion object {
        private const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val DEFAULT_GETFVIDO_TOKEN =
            "06a6d1a813079b04b7fa934badfd752ac4fa57776e9ada6580609dad2436ddfe"
    }

    suspend fun executeTool(
        toolId: ApiToolId,
        input: String,
        extraParam: String? = null
    ): Result<ToolResponseResult> = withContext(Dispatchers.IO) {
        val rawTrimmed = input.trim()
        if (rawTrimmed.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Please paste a valid link or number first.")
            )
        }
        val trimmedInput = if (toolId == ApiToolId.NUMBER_INFO) {
            rawTrimmed
        } else {
            ResponseParser.extractFirstUrl(rawTrimmed) ?: rawTrimmed
        }

        val startTime = System.currentTimeMillis()
        try {
            // Specialized resilient execution for YouTube Video Downloader
            if (toolId == ApiToolId.YT_VIDEO_DL) {
                return@withContext executeYouTubeDownload(trimmedInput, extraParam?.trim(), startTime)
            }

            val initialRequest = buildRequest(toolId, trimmedInput, extraParam?.trim())
            val firstOutcome = executeSingleRequest(toolId, initialRequest, trimmedInput, startTime)

            // For getfvido.com (WordPress aio-dl): auto-refresh page CSRF token + session cookie if needed
            if (toolId == ApiToolId.FACEBOOK_DL && hasNoDownloadableMedia(firstOutcome)) {
                val freshToken = fetchFreshGetfvidoToken()
                if (!freshToken.isNullOrBlank()) {
                    val retryRequest = buildFacebookRequest(trimmedInput, freshToken)
                    return@withContext executeSingleRequest(toolId, retryRequest, trimmedInput, startTime)
                }
            }

            firstOutcome
        } catch (e: Exception) {
            Result.failure(
                IOException(e.localizedMessage ?: "Network error. Check your internet connection.", e)
            )
        }
    }

    private fun executeYouTubeDownload(
        ytUrl: String,
        extraMode: String?,
        startTime: Long
    ): Result<ToolResponseResult> {
        val mode = if (extraMode.equals("audio", ignoreCase = true)) "audio" else "video"

        // 1. Primary call: exact multipart POST to youtubedownloader.com.in/api.php?action=resolve
        val primaryReq = buildYouTubeResolveRequest(ytUrl, mode)
        val firstAttempt = executeSingleRequest(ApiToolId.YT_VIDEO_DL, primaryReq, ytUrl, startTime, modeHint = mode)
        if (!hasNoDownloadableMedia(firstAttempt)) {
            return firstAttempt
        }

        // 2. Warm up PHP session cookie on homepage and retry (handles PHPSESSID/cookie-gated resolves)
        warmUpSession("https://www.youtubedownloader.com.in/")
        val videoId = ResponseParser.extractYouTubeVideoId(ytUrl)
        val canonicalWatchUrl = if (videoId.matches(Regex("^[a-zA-Z0-9_-]{11}$"))) {
            "https://www.youtube.com/watch?v=$videoId"
        } else {
            ytUrl
        }

        val retryUrl = if (!canonicalWatchUrl.equals(ytUrl, ignoreCase = true)) canonicalWatchUrl else ytUrl
        val secondReq = buildYouTubeResolveRequest(retryUrl, mode)
        val secondAttempt = executeSingleRequest(ApiToolId.YT_VIDEO_DL, secondReq, retryUrl, startTime, modeHint = mode)
        if (!hasNoDownloadableMedia(secondAttempt)) {
            return secondAttempt
        }

        // 3. Seamless fallback to snapyt.app if primary YouTube resolve endpoint returned 0 download links
        val snapReq = buildSnapYtFallbackRequest(ytUrl)
        val fallbackAttempt = runCatching {
            executeSingleRequest(ApiToolId.YT_VIDEO_DL, snapReq, ytUrl, startTime, modeHint = mode)
        }.getOrNull()
        if (fallbackAttempt != null && !hasNoDownloadableMedia(fallbackAttempt)) {
            return fallbackAttempt
        }

        // 4. Secondary fallback via getfvido.com aio-dl (supports YouTube & already proven reliable)
        val aioAttempt = runCatching {
            val freshToken = fetchFreshGetfvidoToken() ?: DEFAULT_GETFVIDO_TOKEN
            val aioReq = buildFacebookRequest(canonicalWatchUrl, freshToken)
            executeSingleRequest(ApiToolId.YT_VIDEO_DL, aioReq, canonicalWatchUrl, startTime, modeHint = mode)
        }.getOrNull()
        if (aioAttempt != null && !hasNoDownloadableMedia(aioAttempt)) {
            return aioAttempt
        }

        return if (secondAttempt.isSuccess) secondAttempt else firstAttempt
    }

    private fun warmUpSession(url: String) {
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", BROWSER_USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .get()
                .build()
            client.newCall(req).execute().use { it.body?.close() }
        }
    }

    private fun buildYouTubeResolveRequest(inputUrl: String, mode: String): Request {
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("url", inputUrl)
            .addFormDataPart("mode", mode)
            .build()
        return Request.Builder()
            .url("https://www.youtubedownloader.com.in/api.php?action=resolve")
            .header("User-Agent", BROWSER_USER_AGENT)
            .header("Accept", "application/json, text/plain, */*")
            .header("Origin", "https://www.youtubedownloader.com.in")
            .header("Referer", "https://www.youtubedownloader.com.in/")
            .header("X-Requested-With", "XMLHttpRequest")
            .post(multipart)
            .build()
    }

    private fun buildSnapYtFallbackRequest(inputUrl: String): Request {
        val formBody = FormBody.Builder()
            .add("action", "process_video_url")
            .add("video_url", inputUrl)
            .add("security", "6a6b32605f")
            .build()
        return Request.Builder()
            .url("https://www.snapyt.app/wp-admin/admin-ajax.php")
            .header("User-Agent", BROWSER_USER_AGENT)
            .header("Accept", "application/json, text/plain, */*")
            .header("Origin", "https://www.snapyt.app")
            .header("Referer", "https://www.snapyt.app/")
            .header("X-Requested-With", "XMLHttpRequest")
            .post(formBody)
            .build()
    }

    private fun hasNoDownloadableMedia(outcome: Result<ToolResponseResult>): Boolean {
        if (outcome.isFailure) return true
        val res = outcome.getOrNull() ?: return true
        return res.mediaLinks.none { it.type != MediaType.IMAGE }
    }

    private fun fetchFreshGetfvidoToken(): String? {
        return runCatching {
            val pageReq = Request.Builder()
                .url("https://getfvido.com/")
                .header("User-Agent", BROWSER_USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,*/*")
                .get()
                .build()
            client.newCall(pageReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val html = resp.body?.string().orEmpty()
                val patterns = listOf(
                    Regex("""name=["']token["'][^>]*value=["']([a-zA-Z0-9_-]{16,128})["']""", RegexOption.IGNORE_CASE),
                    Regex("""value=["']([a-zA-Z0-9_-]{16,128})["'][^>]*name=["']token["']""", RegexOption.IGNORE_CASE),
                    Regex("""id=["']token["'][^>]*value=["']([a-zA-Z0-9_-]{16,128})["']""", RegexOption.IGNORE_CASE)
                )
                patterns.firstNotNullOfOrNull { p -> p.find(html)?.groupValues?.getOrNull(1) }
            }
        }.getOrNull()
    }

    private fun executeSingleRequest(
        toolId: ApiToolId,
        request: Request,
        trimmedInput: String,
        startTime: Long,
        modeHint: String = "video"
    ): Result<ToolResponseResult> {
        client.newCall(request).execute().use { response ->
            val latencyMs = System.currentTimeMillis() - startTime
            val contentType = response.header("Content-Type").orEmpty().lowercase()
            val finalUrl = response.request.url.toString()

            if (contentType.startsWith("video/") ||
                contentType.startsWith("audio/") ||
                contentType.startsWith("application/octet-stream")
            ) {
                val mediaType = if (contentType.startsWith("audio/")) MediaType.AUDIO else MediaType.VIDEO
                val label = if (mediaType == MediaType.AUDIO) "Audio Download" else "Video Download"
                return Result.success(
                    ToolResponseResult(
                        toolId = toolId,
                        httpStatus = response.code,
                        latencyMs = latencyMs,
                        headline = "Ready to Download",
                        badgeStatus = "READY",
                        badgePositive = true,
                        mediaLinks = listOf(
                            MediaLink(
                                label = label,
                                url = finalUrl,
                                quality = if (mediaType == MediaType.AUDIO) "MP3" else "HD MP4",
                                type = mediaType
                            )
                        )
                    )
                )
            }

            if (contentType.startsWith("image/")) {
                return Result.success(
                    ToolResponseResult(
                        toolId = toolId,
                        httpStatus = response.code,
                        latencyMs = latencyMs,
                        headline = "Image Ready",
                        badgeStatus = "READY",
                        badgePositive = true,
                        imageUrls = listOf(finalUrl)
                    )
                )
            }

            val bodyText = response.body?.string().orEmpty()
            if (!response.isSuccessful && bodyText.isBlank()) {
                return Result.failure(
                    IOException("Server returned HTTP ${response.code}. Please try again.")
                )
            }

            val parsed = ResponseParser.parseTextResponse(
                toolId = toolId,
                httpStatus = response.code,
                latencyMs = latencyMs,
                rawBody = bodyText,
                originalInput = trimmedInput,
                baseUrl = finalUrl,
                modeHint = modeHint
            )

            if (parsed.mediaLinks.isEmpty() &&
                parsed.imageUrls.isEmpty() &&
                parsed.badgePositive == false &&
                !parsed.descriptionText.isNullOrBlank() &&
                toolId != ApiToolId.YT_MONETIZATION &&
                toolId != ApiToolId.NUMBER_INFO
            ) {
                return Result.failure(IOException(parsed.descriptionText))
            }

            return Result.success(parsed)
        }
    }

    private fun buildFacebookRequest(input: String, token: String): Request {
        val formBody = FormBody.Builder()
            .add("url", input)
            .add("token", token)
            .build()
        return Request.Builder()
            .url("https://getfvido.com/wp-json/aio-dl/video-data/")
            .header("User-Agent", BROWSER_USER_AGENT)
            .header("Accept", "application/json, text/plain, */*")
            .header("Origin", "https://getfvido.com")
            .header("Referer", "https://getfvido.com/")
            .header("X-Requested-With", "XMLHttpRequest")
            .post(formBody)
            .build()
    }

    private fun buildRequest(toolId: ApiToolId, input: String, extraParam: String?): Request {
        val baseHeaders = Request.Builder()
            .header("User-Agent", BROWSER_USER_AGENT)
            .header("Accept", "application/json, text/plain, text/html, */*")

        return when (toolId) {
            ApiToolId.YT_VIDEO_DL -> {
                val mode = if (extraParam.equals("audio", ignoreCase = true)) "audio" else "video"
                buildYouTubeResolveRequest(input, mode)
            }

            // TikTok Video Download API (tiksnap.es — JSON)
            ApiToolId.TIKTOK_DL -> {
                val payload = JSONObject().put("url", input).toString()
                baseHeaders
                    .url("https://www.tiksnap.es/api/search")
                    .header("Origin", "https://www.tiksnap.es")
                    .header("Referer", "https://www.tiksnap.es/")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            }

            // Facebook Video Download API (getfvido.com — Form url + token)
            ApiToolId.FACEBOOK_DL -> buildFacebookRequest(input, DEFAULT_GETFVIDO_TOKEN)

            // Instagram Video Download API
            ApiToolId.INSTAGRAM_DL -> {
                val payload = JSONObject().put("url", input).toString()
                baseHeaders
                    .url("https://www.instadl.org/api/download")
                    .header("Origin", "https://www.instadl.org")
                    .header("Referer", "https://www.instadl.org/")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            }

            // YT Banner Download API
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

            // YT Video Thumbnail Download API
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

            // YT Subscribe Live Count API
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

            // YouTube Monetization Checker API (multipart/form-data)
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

            // YT Title & Description Copy API (JSON array ["<videoId>"])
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

            // Pinterest Video Downloader API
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

            // X (Twitter) Video Downloader API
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

            // Number Info API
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

    private class InMemoryCookieJar : CookieJar {
        private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val host = url.host.lowercase()
            val list = store.getOrPut(host) { mutableListOf() }
            synchronized(list) {
                for (cookie in cookies) {
                    list.removeAll { it.name == cookie.name && it.path == cookie.path }
                    if (cookie.expiresAt > System.currentTimeMillis()) {
                        list.add(cookie)
                    }
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val host = url.host.lowercase()
            val now = System.currentTimeMillis()
            val list = store[host] ?: return emptyList()
            synchronized(list) {
                list.removeAll { it.expiresAt <= now }
                return list.filter { it.matches(url) }
            }
        }
    }
}
