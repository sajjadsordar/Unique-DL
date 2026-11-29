package com.example.data.network

import com.example.data.model.ApiToolId
import com.example.data.model.KeyValueInfo
import com.example.data.model.MediaLink
import com.example.data.model.MediaType
import com.example.data.model.ToolResponseResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class MasterApiRepository {

    private val cookieJar = InMemoryCookieJar()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    companion object {
        private const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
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
            // Specialized multi-stage resilient execution for YouTube Video & Audio Downloader
            if (toolId == ApiToolId.YT_VIDEO_DL) {
                return@withContext executeYouTubeDownload(trimmedInput, extraParam?.trim(), startTime)
            }

            val initialRequest = buildRequest(toolId, trimmedInput, extraParam?.trim())
            executeSingleRequest(toolId, initialRequest, trimmedInput, startTime)
        } catch (e: Exception) {
            Result.failure(
                IOException(e.localizedMessage ?: "Network error. Check your internet connection.", e)
            )
        }
    }

    /**
     * 4-stage resilient YouTube Video & Audio download pipeline:
     * 1. Primary requested API: youtubedownloader.com.in/api.php?action=resolve (multipart + session cookie)
     * 2. Direct YouTube InnerTube player API (ANDROID_VR & IOS clients) — runs from device IP, fast & zero-key
     * 3. OceanSaver / Loader.to public resolver (adds HD 720p MP4 with audio & MP3 320kbps)
     * 4. SnapYT with dynamically scraped fresh WordPress security nonce
     */
    private suspend fun executeYouTubeDownload(
        ytUrl: String,
        extraMode: String?,
        startTime: Long
    ): Result<ToolResponseResult> {
        val mode = if (extraMode.equals("audio", ignoreCase = true)) "audio" else "video"
        val videoId = ResponseParser.extractYouTubeVideoId(ytUrl)
        val hasValidVideoId = videoId.matches(Regex("^[a-zA-Z0-9_-]{11}$"))
        val canonicalWatchUrl = if (hasValidVideoId) {
            "https://www.youtube.com/watch?v=$videoId"
        } else {
            ytUrl
        }
        val fallbackThumb = if (hasValidVideoId) {
            "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        } else {
            null
        }

        // Stage 1A: Primary exact multipart POST to youtubedownloader.com.in/api.php?action=resolve
        val primaryAttempt = runCatching {
            val req = buildYouTubeResolveRequest(ytUrl, mode)
            executeSingleRequest(ApiToolId.YT_VIDEO_DL, req, ytUrl, startTime, modeHint = mode)
        }.getOrNull()
        if (primaryAttempt != null && !hasNoDownloadableMedia(primaryAttempt)) {
            return ensureYouTubeThumbnail(primaryAttempt, fallbackThumb)
        }

        // Stage 1B: Warm up PHP session cookie on homepage and retry with canonical watch?v= URL
        val secondaryPrimaryAttempt = runCatching {
            warmUpSession("https://www.youtubedownloader.com.in/")
            val req = buildYouTubeResolveRequest(canonicalWatchUrl, mode)
            executeSingleRequest(ApiToolId.YT_VIDEO_DL, req, canonicalWatchUrl, startTime, modeHint = mode)
        }.getOrNull()
        if (secondaryPrimaryAttempt != null && !hasNoDownloadableMedia(secondaryPrimaryAttempt)) {
            return ensureYouTubeThumbnail(secondaryPrimaryAttempt, fallbackThumb)
        }

        // Stage 2: Direct YouTube InnerTube Player API (ANDROID_VR -> IOS) — instant & device-IP matched
        var innerTubeResult: ToolResponseResult? = null
        if (hasValidVideoId) {
            innerTubeResult = resolveViaYouTubeInnerTube(videoId, mode, startTime)
        }

        // Check if InnerTube already gave us an HD video (720p+) or if we should enrich with OceanSaver (720p/MP3)
        val hasHdVideoFromInnerTube = innerTubeResult?.mediaLinks?.any {
            it.type == MediaType.VIDEO &&
                (it.quality.contains("720", true) || it.quality.contains("1080", true)) &&
                !it.label.contains("Video Only", true)
        } == true

        val shouldQueryOceanSaver = innerTubeResult == null ||
            (mode == "audio") ||
            (mode == "video" && !hasHdVideoFromInnerTube)

        // Stage 3: OceanSaver / Loader.to public HD MP4 & MP3 resolver
        val oceanSaverResult = if (shouldQueryOceanSaver) {
            resolveViaOceanSaver(canonicalWatchUrl, mode, fallbackThumb, startTime)
        } else {
            null
        }

        if (oceanSaverResult != null && innerTubeResult != null) {
            val mergedLinks = (oceanSaverResult.mediaLinks + innerTubeResult.mediaLinks)
                .distinctBy { it.url }
            val mergedThumbs = (oceanSaverResult.imageUrls + innerTubeResult.imageUrls)
                .ifEmpty { listOfNotNull(fallbackThumb) }
                .distinct()
            return Result.success(
                innerTubeResult.copy(
                    headline = innerTubeResult.headline ?: oceanSaverResult.headline,
                    imageUrls = mergedThumbs,
                    mediaLinks = mergedLinks,
                    badgeStatus = "${mergedLinks.size} DOWNLOAD READY",
                    badgePositive = true,
                    latencyMs = System.currentTimeMillis() - startTime
                )
            )
        }

        if (oceanSaverResult != null && oceanSaverResult.mediaLinks.isNotEmpty()) {
            return Result.success(oceanSaverResult)
        }

        if (innerTubeResult != null && innerTubeResult.mediaLinks.isNotEmpty()) {
            return Result.success(innerTubeResult)
        }

        // Stage 4: SnapYT with freshly scraped live WordPress nonce
        val snapAttempt = runCatching {
            val liveNonce = fetchFreshSnapYtNonce() ?: "6a6b32605f"
            val snapReq = buildSnapYtFallbackRequest(canonicalWatchUrl, liveNonce)
            executeSingleRequest(ApiToolId.YT_VIDEO_DL, snapReq, canonicalWatchUrl, startTime, modeHint = mode)
        }.getOrNull()
        if (snapAttempt != null && !hasNoDownloadableMedia(snapAttempt)) {
            return ensureYouTubeThumbnail(snapAttempt, fallbackThumb)
        }

        return Result.failure(
            IOException("Unable to fetch downloadable streams for this YouTube video. Make sure the video is public and try again.")
        )
    }

    private fun ensureYouTubeThumbnail(
        outcome: Result<ToolResponseResult>,
        fallbackThumb: String?
    ): Result<ToolResponseResult> {
        if (fallbackThumb.isNullOrBlank()) return outcome
        return outcome.map { res ->
            if (res.imageUrls.isEmpty()) res.copy(imageUrls = listOf(fallbackThumb)) else res
        }
    }

    /**
     * Resolves direct googlevideo.com streams directly via YouTube InnerTube API
     * using ANDROID_VR and IOS clients (which return direct non-ciphered stream URLs).
     */
    private fun resolveViaYouTubeInnerTube(
        videoId: String,
        mode: String,
        startTime: Long
    ): ToolResponseResult? {
        val clients = listOf(
            Triple(
                "ANDROID_VR",
                "1.56.21",
                "com.google.android.apps.youtube.vr.oculus/1.56.21 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
            ),
            Triple(
                "IOS",
                "19.29.1",
                "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X;)"
            )
        )

        for ((clientName, clientVersion, userAgent) in clients) {
            val parsed = runCatching {
                val clientObj = JSONObject().apply {
                    put("clientName", clientName)
                    put("clientVersion", clientVersion)
                    put("hl", "en")
                    put("gl", "US")
                    if (clientName == "ANDROID_VR") {
                        put("deviceMake", "Oculus")
                        put("deviceModel", "Quest 3")
                        put("osName", "Android")
                        put("osVersion", "12L")
                        put("androidSdkVersion", 32)
                    } else {
                        put("deviceMake", "Apple")
                        put("deviceModel", "iPhone16,2")
                        put("osName", "iPhone")
                        put("osVersion", "17.5.1.21F90")
                    }
                }
                val bodyJson = JSONObject().apply {
                    put("videoId", videoId)
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                    put("context", JSONObject().put("client", clientObj))
                }

                val req = Request.Builder()
                    .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                    .header("User-Agent", userAgent)
                    .header("Content-Type", "application/json")
                    .header("Origin", "https://www.youtube.com")
                    .header("X-YouTube-Client-Name", if (clientName == "ANDROID_VR") "28" else "5")
                    .header("X-YouTube-Client-Version", clientVersion)
                    .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val raw = resp.body?.string().orEmpty()
                    if (raw.isBlank()) return@use null
                    parseInnerTubePlayerJson(raw, videoId, mode, startTime)
                }
            }.getOrNull()

            if (parsed != null && parsed.mediaLinks.isNotEmpty()) {
                return parsed
            }
        }
        return null
    }

    private fun parseInnerTubePlayerJson(
        rawJson: String,
        videoId: String,
        mode: String,
        startTime: Long
    ): ToolResponseResult? {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        val streamingData = root.optJSONObject("streamingData") ?: return null
        val videoDetails = root.optJSONObject("videoDetails")

        val title = videoDetails?.optString("title", "")?.takeIf { it.isNotBlank() } ?: "YouTube Video"
        val author = videoDetails?.optString("author", "")?.takeIf { it.isNotBlank() }
        val shortDesc = videoDetails?.optString("shortDescription", "")?.trim()?.takeIf { it.isNotBlank() }
        val viewCountRaw = videoDetails?.optString("viewCount", "")?.takeIf { it.isNotBlank() }
        val lengthSecRaw = videoDetails?.optString("lengthSeconds", "")?.toLongOrNull()
        val safeFilename = sanitizeFilenameForQuery(title)

        val thumbUrl = run {
            val thumbs = videoDetails?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
            val best = if (thumbs != null && thumbs.length() > 0) {
                thumbs.optJSONObject(thumbs.length() - 1)?.optString("url", "")
            } else null
            best?.takeIf { it.startsWith("http") } ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        }

        val muxedVideos = mutableListOf<Pair<Int, MediaLink>>()
        val audioTracks = mutableListOf<Pair<Int, MediaLink>>()

        // 1. Muxed formats (Video + Audio combined — ready to play anywhere)
        val formats = streamingData.optJSONArray("formats")
        if (formats != null) {
            for (i in 0 until formats.length()) {
                val item = formats.optJSONObject(i) ?: continue
                val directUrl = item.optString("url", "").trim()
                if (!directUrl.startsWith("http")) continue
                val height = item.optInt("height", 0)
                val qLabel = item.optString("qualityLabel", "").ifBlank {
                    if (height > 0) "${height}p" else "SD"
                }
                val mime = item.optString("mimeType", "").lowercase(Locale.US)
                val ext = if (mime.contains("webm")) "WebM" else "MP4"
                val sizeLabel = formatBytes(item.optString("contentLength", "").toLongOrNull())
                val chromeDlUrl = appendDownloadTitleParam(directUrl, safeFilename)

                val qualityDesc = listOfNotNull(
                    "$qLabel $ext",
                    sizeLabel
                ).joinToString(" • ")

                muxedVideos.add(
                    height to MediaLink(
                        label = if (height >= 720) "HD Video ($qLabel)" else "Video ($qLabel)",
                        url = chromeDlUrl,
                        quality = qualityDesc,
                        type = MediaType.VIDEO
                    )
                )
            }
        }

        // 2. Adaptive audio tracks (High-quality M4A / WebM Audio)
        val adaptive = streamingData.optJSONArray("adaptiveFormats")
        if (adaptive != null) {
            for (i in 0 until adaptive.length()) {
                val item = adaptive.optJSONObject(i) ?: continue
                val directUrl = item.optString("url", "").trim()
                if (!directUrl.startsWith("http")) continue
                val mime = item.optString("mimeType", "").lowercase(Locale.US)
                if (!mime.startsWith("audio/")) continue

                val isM4a = mime.contains("mp4") || mime.contains("m4a")
                val ext = if (isM4a) "M4A" else "WebM"
                val bitrate = item.optInt("averageBitrate", item.optInt("bitrate", 0))
                val kbps = if (bitrate > 0) "${bitrate / 1000} kbps" else "HQ"
                val sizeLabel = formatBytes(item.optString("contentLength", "").toLongOrNull())
                val chromeDlUrl = appendDownloadTitleParam(directUrl, safeFilename)

                val score = (if (isM4a) 1_000_000 else 0) + bitrate
                val qualityDesc = listOfNotNull("$ext • $kbps", sizeLabel).joinToString(" • ")

                audioTracks.add(
                    score to MediaLink(
                        label = if (isM4a) "Audio ($kbps M4A)" else "Audio ($kbps WebM)",
                        url = chromeDlUrl,
                        quality = qualityDesc,
                        type = MediaType.AUDIO
                    )
                )
            }
        }

        val sortedVideos = muxedVideos
            .sortedByDescending { it.first }
            .map { it.second }
            .distinctBy { it.label }
        val sortedAudios = audioTracks
            .sortedByDescending { it.first }
            .map { it.second }
            .distinctBy { it.label }
            .take(3)

        val finalLinks = if (mode == "audio") {
            sortedAudios + sortedVideos.take(1)
        } else {
            sortedVideos + sortedAudios.take(2)
        }

        if (finalLinks.isEmpty()) return null

        val info = mutableListOf<KeyValueInfo>()
        if (!author.isNullOrBlank()) {
            info.add(KeyValueInfo("Channel", author, isHighlighted = true))
        }

        return ToolResponseResult(
            toolId = ApiToolId.YT_VIDEO_DL,
            httpStatus = 200,
            latencyMs = System.currentTimeMillis() - startTime,
            headline = title,
            badgeStatus = "${finalLinks.size} DOWNLOAD READY",
            badgePositive = true,
            imageUrls = listOf(thumbUrl),
            mediaLinks = finalLinks,
            infoFields = info,
            showRawInspector = false,
            authorName = author,
            captionText = shortDesc?.take(600),
            viewsCount = ResponseParser.formatMetricCount(viewCountRaw),
            durationText = ResponseParser.formatDurationSeconds(lengthSecRaw)
        )
    }

    /**
     * Public HD MP4 / MP3 resolver via OceanSaver (Loader.to backend) — supports 720p HD muxed & MP3.
     */
    private suspend fun resolveViaOceanSaver(
        watchUrl: String,
        mode: String,
        fallbackThumb: String?,
        startTime: Long
    ): ToolResponseResult? {
        return runCatching {
            val fmt = if (mode == "audio") "mp3" else "720"
            val encoded = URLEncoder.encode(watchUrl, "UTF-8")
            val initUrl = "https://p.oceansaver.in/ajax/download.php?copyright=0&format=$fmt&url=$encoded&api=dfcb6d76f2f6a9894gjkege8a4ab232222"

            val initReq = Request.Builder()
                .url(initUrl)
                .header("User-Agent", BROWSER_USER_AGENT)
                .header("Accept", "application/json, */*")
                .get()
                .build()

            val initBody = client.newCall(initReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string().orEmpty()
            } ?: return@runCatching null

            val initJson = runCatching { JSONObject(initBody) }.getOrNull() ?: return@runCatching null
            if (!initJson.optBoolean("success", false)) return@runCatching null

            val jobId = initJson.optString("id", "").trim()
            val infoObj = initJson.optJSONObject("info")
            val title = initJson.optString("title", "")
                .ifBlank { infoObj?.optString("title", "").orEmpty() }
                .ifBlank { "YouTube Video" }
            val thumb = infoObj?.optString("image", "")?.takeIf { it.startsWith("http") } ?: fallbackThumb

            if (jobId.isBlank()) return@runCatching null

            // Poll progress up to 10 times (~11 seconds max)
            var directDownloadUrl: String? = null
            for (attempt in 0 until 10) {
                if (attempt > 0) delay(1_100L)
                val pollReq = Request.Builder()
                    .url("https://p.oceansaver.in/ajax/progress.php?id=$jobId")
                    .header("User-Agent", BROWSER_USER_AGENT)
                    .header("Accept", "application/json, */*")
                    .get()
                    .build()

                val pollBody = client.newCall(pollReq).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    resp.body?.string().orEmpty()
                } ?: continue

                val pollJson = runCatching { JSONObject(pollBody) }.getOrNull() ?: continue
                val dl = pollJson.optString("download_url", "").trim()
                if (dl.startsWith("http://", true) || dl.startsWith("https://", true)) {
                    directDownloadUrl = dl
                    break
                }
                val textStatus = pollJson.optString("text", "").lowercase(Locale.US)
                if (textStatus.contains("error") || textStatus.contains("failed")) {
                    break
                }
            }

            val finalDl = directDownloadUrl ?: return@runCatching null
            val mediaLink = if (mode == "audio") {
                MediaLink(
                    label = "Audio MP3 (High Quality)",
                    url = finalDl,
                    quality = "MP3 • 320 kbps",
                    type = MediaType.AUDIO
                )
            } else {
                MediaLink(
                    label = "HD Video (720p MP4)",
                    url = finalDl,
                    quality = "720p HD • MP4",
                    type = MediaType.VIDEO
                )
            }

            ToolResponseResult(
                toolId = ApiToolId.YT_VIDEO_DL,
                httpStatus = 200,
                latencyMs = System.currentTimeMillis() - startTime,
                headline = title,
                badgeStatus = "1 DOWNLOAD READY",
                badgePositive = true,
                imageUrls = listOfNotNull(thumb),
                mediaLinks = listOf(mediaLink),
                showRawInspector = false
            )
        }.getOrNull()
    }

    private fun appendDownloadTitleParam(url: String, safeFilename: String): String {
        if (safeFilename.isBlank() || url.contains("title=", ignoreCase = true)) return url
        val separator = if (url.contains("?")) "&" else "?"
        val encoded = runCatching { URLEncoder.encode(safeFilename, "UTF-8") }.getOrDefault(safeFilename)
        return "$url${separator}title=$encoded"
    }

    private fun sanitizeFilenameForQuery(title: String): String {
        return title
            .replace(Regex("[^a-zA-Z0-9\\s_-]"), "")
            .replace(Regex("\\s+"), "_")
            .trim('_')
            .take(55)
            .ifBlank { "UniqueDL_Video" }
    }

    private fun formatBytes(bytes: Long?): String? {
        if (bytes == null || bytes <= 0L) return null
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            String.format(Locale.US, "%d KB", (bytes / 1024L).coerceAtLeast(1L))
        }
    }

    private fun warmUpSession(url: String) {
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", BROWSER_USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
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
            .header("Accept", "*/*")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Origin", "https://www.youtubedownloader.com.in")
            .header("Referer", "https://www.youtubedownloader.com.in/")
            .header("Sec-Fetch-Dest", "empty")
            .header("Sec-Fetch-Mode", "cors")
            .header("Sec-Fetch-Site", "same-origin")
            .post(multipart)
            .build()
    }

    private fun fetchFreshSnapYtNonce(): String? {
        return runCatching {
            val req = Request.Builder()
                .url("https://www.snapyt.app/")
                .header("User-Agent", BROWSER_USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,*/*")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val html = resp.body?.string().orEmpty()
                val patterns = listOf(
                    Regex("""["']security["']\s*[:=]\s*["']([a-zA-Z0-9_-]{8,32})["']"""),
                    Regex("""["']nonce["']\s*[:=]\s*["']([a-zA-Z0-9_-]{8,32})["']"""),
                    Regex("""name=["']security["'][^>]*value=["']([a-zA-Z0-9_-]{8,32})["']""")
                )
                patterns.firstNotNullOfOrNull { p -> p.find(html)?.groupValues?.getOrNull(1) }
            }
        }.getOrNull()
    }

    private fun buildSnapYtFallbackRequest(inputUrl: String, nonce: String): Request {
        val formBody = FormBody.Builder()
            .add("action", "process_video_url")
            .add("video_url", inputUrl)
            .add("security", nonce)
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

            // TikTok Video Download API (tools.trendsee.io — JSON)
            ApiToolId.TIKTOK_DL -> {
                val payload = JSONObject().put("url", input).toString()
                baseHeaders
                    .url("https://tools.trendsee.io/api/tiktok/download")
                    .header("Origin", "https://tools.trendsee.io")
                    .header("Referer", "https://tools.trendsee.io/")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            }

            // Facebook Video Download API (fdown.isuru.eu.org — JSON url + quality)
            ApiToolId.FACEBOOK_DL -> {
                val payload = JSONObject()
                    .put("url", input)
                    .put("quality", "best")
                    .toString()
                baseHeaders
                    .url("https://fdown.isuru.eu.org/download")
                    .header("Origin", "https://fdown.isuru.eu.org")
                    .header("Referer", "https://fdown.isuru.eu.org/")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            }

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

            // YT Title & Description Copy API (reloop.so — JSON {"ids":["<videoId>"]})
            ApiToolId.YT_TITLE_DESC -> {
                val videoId = ResponseParser.extractYouTubeVideoId(input)
                val payload = JSONObject()
                    .put("ids", JSONArray().put(videoId))
                    .toString()
                baseHeaders
                    .url("https://reloop.so/api/tools/youtube-description/")
                    .header("Origin", "https://reloop.so")
                    .header("Referer", "https://reloop.so/")
                    .header("Accept", "application/json, text/plain, */*")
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
