package com.example.data.network

import com.example.data.model.ApiToolId
import com.example.data.model.KeyValueInfo
import com.example.data.model.MediaLink
import com.example.data.model.MediaType
import com.example.data.model.ToolResponseResult
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

object ResponseParser {

    private val urlRegex = Regex("""https?://[^\s"'<>\\)\]}]+""", RegexOption.IGNORE_CASE)
    private val hrefRegex = Regex("""href\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val imgSrcRegex = Regex("""<img[^>]+src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val videoSrcRegex = Regex("""<(?:video|source)[^>]+src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)

    fun extractYouTubeVideoId(input: String): String {
        val trimmed = input.trim()
        if (trimmed.matches(Regex("^[a-zA-Z0-9_-]{11}$"))) {
            return trimmed
        }
        val patterns = listOf(
            Regex("""youtu\.be/([a-zA-Z0-9_-]{11})"""),
            Regex("""[?&]v=([a-zA-Z0-9_-]{11})"""),
            Regex("""youtube\.com/shorts/([a-zA-Z0-9_-]{11})"""),
            Regex("""youtube\.com/embed/([a-zA-Z0-9_-]{11})"""),
            Regex("""youtube\.com/live/([a-zA-Z0-9_-]{11})""")
        )
        for (pattern in patterns) {
            val match = pattern.find(trimmed)
            if (match != null && match.groupValues.size > 1) {
                return match.groupValues[1]
            }
        }
        return trimmed
    }

    fun detectToolFromUrl(raw: String): ApiToolId? {
        val lower = raw.trim().lowercase(Locale.US)
        return when {
            lower.contains("tiktok.com") -> ApiToolId.TIKTOK_DL
            lower.contains("instagram.com") || lower.contains("instagr.am") -> ApiToolId.INSTAGRAM_DL
            lower.contains("facebook.com") || lower.contains("fb.watch") || lower.contains("fb.com") -> ApiToolId.FACEBOOK_DL
            lower.contains("pinterest.") || lower.contains("pin.it") -> ApiToolId.PINTEREST_DL
            lower.contains("x.com/") || lower.contains("twitter.com/") -> ApiToolId.X_TWITTER_DL
            lower.contains("youtube.com/shorts") -> ApiToolId.YT_VIDEO_DL
            lower.contains("youtube.com") || lower.contains("youtu.be") -> ApiToolId.YT_THUMBNAIL
            lower.replace(Regex("[\\s\\-()]"), "").matches(Regex("^\\+?[0-9]{7,15}$")) -> ApiToolId.NUMBER_INFO
            else -> null
        }
    }

    fun detectSimOperator(rawNumber: String, countryCode: String? = null): String {
        val digits = rawNumber.filter { it.isDigit() }
        val localBd = when {
            digits.startsWith("8801") && digits.length >= 13 -> digits.substring(2) // 01XXXXXXXXX
            digits.startsWith("01") && digits.length >= 11 -> digits
            digits.startsWith("1") && digits.length == 10 && countryCode.equals("BD", true) -> "0$digits"
            else -> null
        }
        if (localBd != null && localBd.length >= 3) {
            return when (localBd.substring(0, 3)) {
                "017", "013" -> "Grameenphone (GP)"
                "019", "014" -> "Banglalink"
                "018" -> "Robi"
                "016" -> "Airtel (Robi)"
                "015" -> "Teletalk"
                else -> "Bangladesh Mobile"
            }
        }
        return when {
            countryCode.equals("BD", true) -> "Bangladesh Telecom"
            !countryCode.isNullOrBlank() -> "$countryCode Mobile Network"
            else -> "Mobile Network"
        }
    }

    fun parseTextResponse(
        toolId: ApiToolId,
        httpStatus: Int,
        latencyMs: Long,
        rawBody: String,
        originalInput: String = ""
    ): ToolResponseResult {
        val cleanRaw = rawBody.trim()

        // Dedicated clean parser for Number Info: strips API developer/website/promo telegram credits
        if (toolId == ApiToolId.NUMBER_INFO) {
            return parseNumberInfoResponse(httpStatus, latencyMs, cleanRaw, originalInput)
        }

        val infoList = mutableListOf<KeyValueInfo>()
        val imageUrls = linkedSetOf<String>()
        val mediaLinks = linkedMapOf<String, MediaLink>()

        var headline: String? = null
        var descriptionText: String? = null
        var badgeStatus: String? = null
        var badgePositive: Boolean? = null
        var heroMetricValue: String? = null
        var heroMetricLabel: String? = null

        val jsonCandidates = extractJsonCandidates(cleanRaw)
        for (candidate in jsonCandidates) {
            when (candidate) {
                is JSONObject -> walkJsonObject(
                    obj = candidate,
                    prefix = "",
                    toolId = toolId,
                    infoList = infoList,
                    imageUrls = imageUrls,
                    mediaLinks = mediaLinks
                )
                is JSONArray -> walkJsonArray(
                    arr = candidate,
                    prefix = "item",
                    toolId = toolId,
                    infoList = infoList,
                    imageUrls = imageUrls,
                    mediaLinks = mediaLinks
                )
            }
        }

        val unescapedRaw = unescapePayload(cleanRaw)
        extractHtmlMedia(unescapedRaw, imageUrls, mediaLinks)

        if (mediaLinks.isEmpty() && imageUrls.isEmpty()) {
            urlRegex.findAll(unescapedRaw).forEach { match ->
                val url = sanitizeUrl(match.value)
                if (isUsefulMediaUrl(url)) {
                    classifyUrl(url, "Direct Link", imageUrls, mediaLinks)
                }
            }
        }

        when (toolId) {
            ApiToolId.YT_MONETIZATION -> {
                val monetizedField = infoList.firstOrNull {
                    it.key.contains("monetiz", ignoreCase = true) ||
                        it.key.contains("is_monetized", ignoreCase = true) ||
                        it.key.contains("status", ignoreCase = true)
                }
                val lowerBody = unescapedRaw.lowercase(Locale.US)
                when {
                    monetizedField?.value?.equals("true", ignoreCase = true) == true ||
                        lowerBody.contains("is monetized") ||
                        lowerBody.contains("\"monetized\":true") ||
                        lowerBody.contains("\"is_monetized\":true") -> {
                        badgeStatus = "MONETIZED"
                        badgePositive = true
                        headline = "Channel / Video Appears Monetized"
                    }
                    monetizedField?.value?.equals("false", ignoreCase = true) == true ||
                        lowerBody.contains("not monetized") ||
                        lowerBody.contains("\"monetized\":false") ||
                        lowerBody.contains("\"is_monetized\":false") -> {
                        badgeStatus = "NOT MONETIZED"
                        badgePositive = false
                        headline = "Monetization Not Detected"
                    }
                    else -> {
                        badgeStatus = if (httpStatus in 200..299) "CHECKED" else "HTTP $httpStatus"
                        badgePositive = httpStatus in 200..299
                        headline = infoList.firstOrNull {
                            it.key.contains("title", true) || it.key.contains("channel", true)
                        }?.value ?: "Monetization Report Ready"
                    }
                }
            }

            ApiToolId.YT_LIVE_SUBS -> {
                val subField = infoList.firstOrNull {
                    it.key.contains("sub", ignoreCase = true) ||
                        it.key.contains("count", ignoreCase = true)
                }
                heroMetricValue = subField?.value ?: Regex("""(\d[\d,\.]{1,12}\s*[KMBkmb]?)""")
                    .find(stripHtmlTags(unescapedRaw))?.groupValues?.getOrNull(1)
                heroMetricLabel = "Live Subscribers"
                headline = infoList.firstOrNull {
                    it.key.contains("name", true) || it.key.contains("channel", true) || it.key.contains("title", true)
                }?.value ?: "Channel Live Counter"
                badgeStatus = "LIVE"
                badgePositive = true
            }

            ApiToolId.YT_TITLE_DESC -> {
                headline = infoList.firstOrNull {
                    it.key.equals("title", true) || it.key.endsWith(".title", true)
                }?.value
                descriptionText = infoList.firstOrNull {
                    it.key.contains("description", true) || it.key.equals("desc", true)
                }?.value
                badgeStatus = if (headline != null || descriptionText != null) "EXTRACTED" else "RESPONSE READY"
                badgePositive = headline != null || descriptionText != null
            }

            ApiToolId.YT_BANNER, ApiToolId.YT_THUMBNAIL -> {
                headline = infoList.firstOrNull {
                    it.key.contains("title", true) || it.key.contains("channel", true)
                }?.value ?: if (toolId == ApiToolId.YT_BANNER) "Channel Banner Assets" else "Video Thumbnail Assets"
                badgeStatus = if (imageUrls.isNotEmpty()) "${imageUrls.size} IMAGE(S)" else "PROCESSED"
                badgePositive = imageUrls.isNotEmpty()
            }

            else -> {
                headline = infoList.firstOrNull {
                    it.key.equals("title", true) ||
                        it.key.endsWith(".title", true) ||
                        it.key.contains("author", true) ||
                        it.key.contains("caption", true)
                }?.value
                val totalLinks = mediaLinks.size + imageUrls.size
                badgeStatus = when {
                    totalLinks > 0 -> "$totalLinks MEDIA FOUND"
                    httpStatus in 200..299 -> "RESPONSE OK"
                    else -> "HTTP $httpStatus"
                }
                badgePositive = totalLinks > 0 || httpStatus in 200..299
            }
        }

        if (infoList.isEmpty() && imageUrls.isEmpty() && mediaLinks.isEmpty() && descriptionText == null) {
            val plain = stripHtmlTags(unescapedRaw).take(1200).trim()
            if (plain.isNotEmpty()) {
                descriptionText = plain
            }
        }

        return ToolResponseResult(
            toolId = toolId,
            httpStatus = httpStatus,
            latencyMs = latencyMs,
            headline = headline,
            descriptionText = descriptionText,
            badgeStatus = badgeStatus,
            badgePositive = badgePositive,
            heroMetricValue = heroMetricValue,
            heroMetricLabel = heroMetricLabel,
            imageUrls = imageUrls.toList().take(12),
            imageBytes = null,
            mediaLinks = mediaLinks.values.toList().take(15),
            infoFields = infoList.distinctBy { "${it.key}:${it.value}" }.take(24),
            rawResponse = formatRawForInspector(cleanRaw),
            showRawInspector = true
        )
    }

    private fun parseNumberInfoResponse(
        httpStatus: Int,
        latencyMs: Long,
        cleanRaw: String,
        originalInput: String
    ): ToolResponseResult {
        val json = runCatching { JSONObject(cleanRaw) }.getOrNull()

        fun JSONObject.optCleanString(key: String): String? {
            if (!has(key) || isNull(key)) return null
            val v = optString(key, "").trim()
            return v.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
        }

        val name = json?.optCleanString("name")
            ?: json?.optCleanString("caller_name")
            ?: "Unknown Caller"
        val number = json?.optCleanString("number")
            ?: originalInput.filter { it.isDigit() || it == '+' }.ifBlank { originalInput }
        val country = json?.optCleanString("country")
        val apiCarrier = json?.optCleanString("carrier") ?: json?.optCleanString("operator")
        val simCompany = apiCarrier ?: detectSimOperator(number, country)

        val whatsappRaw = json?.optCleanString("whatsapp")
        val facebookRaw = json?.optCleanString("facebook")

        // Normalize number to international digits for WhatsApp & Telegram direct checks
        val digitsOnly = number.filter { it.isDigit() }
        val intlDigits = when {
            digitsOnly.startsWith("01") && digitsOnly.length == 11 -> "88$digitsOnly"
            else -> digitsOnly
        }

        val countryDisplay = when {
            country.equals("BD", true) -> "Bangladesh (BD)"
            !country.isNullOrBlank() -> country
            intlDigits.startsWith("880") -> "Bangladesh (BD)"
            else -> null
        }

        // Only show requested caller details (never show website, developer, or API author's promo telegram!)
        val fields = mutableListOf<KeyValueInfo>()
        fields.add(KeyValueInfo("Name", name, isHighlighted = true))
        fields.add(KeyValueInfo("SIM Company", simCompany, isHighlighted = true))
        if (number.isNotBlank()) {
            fields.add(KeyValueInfo("Number", if (intlDigits.isNotBlank()) "+$intlDigits" else number))
        }
        if (!countryDisplay.isNullOrBlank()) {
            fields.add(KeyValueInfo("Country", countryDisplay))
        }
        fields.add(
            KeyValueInfo(
                key = "WhatsApp",
                value = whatsappRaw ?: "Tap WhatsApp button below to check",
                isHighlighted = whatsappRaw != null
            )
        )
        fields.add(
            KeyValueInfo(
                key = "Telegram",
                value = "Tap Telegram button below to check"
            )
        )
        if (!facebookRaw.isNullOrBlank()) {
            fields.add(KeyValueInfo("Facebook", facebookRaw, isHighlighted = true))
        }

        return ToolResponseResult(
            toolId = ApiToolId.NUMBER_INFO,
            httpStatus = httpStatus,
            latencyMs = latencyMs,
            headline = name,
            badgeStatus = if (httpStatus in 200..299) "VERIFIED PROFILE" else "HTTP $httpStatus",
            badgePositive = httpStatus in 200..299,
            heroMetricValue = simCompany,
            heroMetricLabel = "SIM Operator",
            imageUrls = emptyList(),
            mediaLinks = emptyList(),
            infoFields = fields,
            rawResponse = "",
            showRawInspector = false,
            resolvedPhoneNumber = intlDigits.ifBlank { number }
        )
    }

    private fun extractJsonCandidates(raw: String): List<Any> {
        val list = mutableListOf<Any>()
        if (raw.startsWith("{")) {
            runCatching { JSONObject(raw) }.getOrNull()?.let { list.add(it); return list }
        }
        if (raw.startsWith("[")) {
            runCatching { JSONArray(raw) }.getOrNull()?.let { list.add(it); return list }
        }
        raw.lines().forEach { line ->
            val trimmed = line.trim()
            val braceIdx = trimmed.indexOf('{')
            if (braceIdx in 0..8) {
                val sub = trimmed.substring(braceIdx)
                runCatching { JSONObject(sub) }.getOrNull()?.let { list.add(it) }
            }
        }
        return list
    }

    private fun walkJsonObject(
        obj: JSONObject,
        prefix: String,
        toolId: ApiToolId,
        infoList: MutableList<KeyValueInfo>,
        imageUrls: MutableSet<String>,
        mediaLinks: MutableMap<String, MediaLink>
    ) {
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val lowerKey = key.lowercase(Locale.US)
            if (lowerKey in setOf("developer", "website", "telegram", "credit", "credits", "channel_link", "powered_by", "api_owner")) {
                continue
            }
            val value = obj.opt(key) ?: continue
            if (value == JSONObject.NULL) continue
            val fullKey = if (prefix.isEmpty()) key else "$prefix.$key"

            when (value) {
                is JSONObject -> {
                    val directUrl = value.optString("url", "")
                        .ifBlank { value.optString("link", "") }
                        .ifBlank { value.optString("download_url", "") }
                        .ifBlank { value.optString("src", "") }
                        .ifBlank { value.optString("hd", "") }
                        .ifBlank { value.optString("sd", "") }
                    if (directUrl.startsWith("http", ignoreCase = true) && isUsefulMediaUrl(sanitizeUrl(directUrl))) {
                        val label = value.optString("quality", "")
                            .ifBlank { value.optString("resolution", "") }
                            .ifBlank { value.optString("label", "") }
                            .ifBlank { value.optString("type", "") }
                            .ifBlank { formatReadableKey(key) }
                        classifyUrl(sanitizeUrl(directUrl), label, imageUrls, mediaLinks)
                    }
                    walkJsonObject(value, fullKey, toolId, infoList, imageUrls, mediaLinks)
                }

                is JSONArray -> {
                    walkJsonArray(value, fullKey, toolId, infoList, imageUrls, mediaLinks)
                }

                else -> {
                    val str = value.toString().trim()
                    if (str.isEmpty() || str.equals("null", true)) continue
                    if (str.contains("lmnx9", true)) continue
                    if (str.contains("<a ", true) || str.contains("<img ", true) || str.contains("<video", true)) {
                        extractHtmlMedia(unescapePayload(str), imageUrls, mediaLinks)
                        val stripped = stripHtmlTags(str).trim()
                        if (stripped.isNotEmpty() && stripped.length < 300) {
                            infoList.add(KeyValueInfo(formatReadableKey(key), stripped))
                        }
                    } else if (str.startsWith("http://", true) || str.startsWith("https://", true)) {
                        val cleanUrl = sanitizeUrl(str)
                        if (isUsefulMediaUrl(cleanUrl)) {
                            classifyUrl(cleanUrl, formatReadableKey(key), imageUrls, mediaLinks)
                        }
                    } else if (str.length <= 4000) {
                        val highlight = key.contains("sub", true) ||
                            key.contains("monetiz", true) ||
                            key.contains("name", true) ||
                            key.contains("title", true)
                        infoList.add(KeyValueInfo(formatReadableKey(fullKey), str, highlight))
                    }
                }
            }
        }
    }

    private fun walkJsonArray(
        arr: JSONArray,
        prefix: String,
        toolId: ApiToolId,
        infoList: MutableList<KeyValueInfo>,
        imageUrls: MutableSet<String>,
        mediaLinks: MutableMap<String, MediaLink>
    ) {
        for (i in 0 until minOf(arr.length(), 30)) {
            val item = arr.opt(i) ?: continue
            when (item) {
                is JSONObject -> {
                    val directUrl = item.optString("url", "")
                        .ifBlank { item.optString("download_url", "") }
                        .ifBlank { item.optString("link", "") }
                        .ifBlank { item.optString("src", "") }
                    if (directUrl.startsWith("http", ignoreCase = true) && isUsefulMediaUrl(sanitizeUrl(directUrl))) {
                        val label = item.optString("quality", "")
                            .ifBlank { item.optString("resolution", "") }
                            .ifBlank { item.optString("format", "") }
                            .ifBlank { item.optString("label", "") }
                            .ifBlank { "Stream #${i + 1}" }
                        classifyUrl(sanitizeUrl(directUrl), label, imageUrls, mediaLinks)
                    }
                    walkJsonObject(item, prefix, toolId, infoList, imageUrls, mediaLinks)
                }

                is JSONArray -> walkJsonArray(item, prefix, toolId, infoList, imageUrls, mediaLinks)
                else -> {
                    val str = item.toString().trim()
                    if (str.startsWith("http://", true) || str.startsWith("https://", true)) {
                        val clean = sanitizeUrl(str)
                        if (isUsefulMediaUrl(clean)) {
                            classifyUrl(clean, "${formatReadableKey(prefix)} #${i + 1}", imageUrls, mediaLinks)
                        }
                    } else if (str.isNotEmpty() && str.length < 300 && !str.contains("lmnx9", true)) {
                        infoList.add(KeyValueInfo(formatReadableKey(prefix), str))
                    }
                }
            }
        }
    }

    private fun extractHtmlMedia(
        html: String,
        imageUrls: MutableSet<String>,
        mediaLinks: MutableMap<String, MediaLink>
    ) {
        imgSrcRegex.findAll(html).forEach { m ->
            val url = sanitizeUrl(m.groupValues[1])
            if (url.startsWith("http", true) && isUsefulMediaUrl(url)) {
                imageUrls.add(url)
            }
        }
        videoSrcRegex.findAll(html).forEach { m ->
            val url = sanitizeUrl(m.groupValues[1])
            if (url.startsWith("http", true)) {
                mediaLinks.putIfAbsent(
                    url,
                    MediaLink(label = "Video Stream", url = url, quality = inferQuality(url), type = MediaType.VIDEO)
                )
            }
        }
        hrefRegex.findAll(html).forEach { m ->
            val url = sanitizeUrl(m.groupValues[1])
            if (url.startsWith("http", true) && isUsefulDownloadHref(url)) {
                classifyUrl(url, inferLabelFromUrl(url), imageUrls, mediaLinks)
            }
        }
    }

    private fun classifyUrl(
        url: String,
        rawLabel: String,
        imageUrls: MutableSet<String>,
        mediaLinks: MutableMap<String, MediaLink>
    ) {
        val lower = url.lowercase(Locale.US)
        val label = rawLabel.ifBlank { inferLabelFromUrl(url) }
        val quality = inferQuality("$label $url")

        val isImage = lower.contains(".jpg") || lower.contains(".jpeg") ||
            lower.contains(".png") || lower.contains(".webp") ||
            lower.contains("ytimg.com") || lower.contains("ggpht.com") ||
            lower.contains("googleusercontent.com") ||
            label.contains("thumb", true) || label.contains("banner", true) ||
            label.contains("cover", true) || label.contains("avatar", true)

        val isAudio = lower.contains(".mp3") || lower.contains(".m4a") ||
            lower.contains("audio") || label.contains("music", true) || label.contains("audio", true)

        val isVideo = lower.contains(".mp4") || lower.contains(".webm") ||
            lower.contains("video") || lower.contains("googlevideo") ||
            lower.contains("twimg.com") || lower.contains("tiktokcdn") ||
            lower.contains("fbcdn") || lower.contains("cdninstagram") ||
            lower.contains("pinimg.com/videos") || lower.contains("download") ||
            label.contains("hd", true) || label.contains("sd", true) ||
            label.contains("play", true) || label.contains("video", true)

        when {
            isImage && !isVideo -> {
                imageUrls.add(url)
                mediaLinks.putIfAbsent(
                    url,
                    MediaLink(label = label, url = url, quality = quality.ifBlank { "Image" }, type = MediaType.IMAGE)
                )
            }
            isAudio -> {
                mediaLinks.putIfAbsent(
                    url,
                    MediaLink(label = label, url = url, quality = quality.ifBlank { "Audio" }, type = MediaType.AUDIO)
                )
            }
            isVideo -> {
                mediaLinks.putIfAbsent(
                    url,
                    MediaLink(label = label, url = url, quality = quality.ifBlank { "MP4" }, type = MediaType.VIDEO)
                )
            }
            else -> {
                mediaLinks.putIfAbsent(
                    url,
                    MediaLink(label = label, url = url, quality = quality.ifBlank { "Media" }, type = MediaType.LINK)
                )
            }
        }
    }

    private fun isUsefulMediaUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        if (!lower.startsWith("http")) return false
        val blocked = listOf(
            "w3.org", "schema.org", "fonts.googleapis", "fonts.gstatic",
            "googletagmanager", "google-analytics", "doubleclick",
            ".css", ".js", "favicon", "wp-includes", "wp-content/plugins",
            "lmnx9.shop", "t.me/x_lmnx9"
        )
        return blocked.none { lower.contains(it) }
    }

    private fun isUsefulDownloadHref(url: String): Boolean {
        if (!isUsefulMediaUrl(url)) return false
        val lower = url.lowercase(Locale.US)
        return lower.contains(".mp4") || lower.contains(".mp3") ||
            lower.contains(".jpg") || lower.contains(".png") || lower.contains(".webp") ||
            lower.contains("download") || lower.contains("dl=") ||
            lower.contains("twimg.com") || lower.contains("pinimg.com") ||
            lower.contains("googlevideo") || lower.contains("fbcdn") ||
            lower.contains("tiktokcdn") || lower.contains("cdninstagram") ||
            lower.contains("ytimg") || lower.contains("googleusercontent")
    }

    private fun inferQuality(source: String): String {
        val lower = source.lowercase(Locale.US)
        return when {
            lower.contains("2160") || lower.contains("4k") -> "4K UHD"
            lower.contains("1080") -> "1080p HD"
            lower.contains("720") -> "720p HD"
            lower.contains("480") -> "480p SD"
            lower.contains("360") -> "360p"
            lower.contains("maxres") -> "MaxRes HD"
            lower.contains("hqdefault") -> "HQ"
            lower.contains("sddefault") -> "SD"
            lower.contains("nowm") || lower.contains("no_watermark") || lower.contains("no watermark") -> "No Watermark"
            lower.contains("hd") -> "HD"
            lower.contains("sd") -> "SD"
            lower.contains("mp3") || lower.contains("audio") -> "Audio"
            else -> ""
        }
    }

    private fun inferLabelFromUrl(url: String): String {
        val lower = url.lowercase(Locale.US)
        return when {
            lower.contains("maxres") -> "MaxRes Thumbnail"
            lower.contains("hqdefault") -> "HQ Thumbnail"
            lower.contains("banner") || lower.contains("googleusercontent") -> "Channel Banner"
            lower.contains(".mp3") || lower.contains("audio") -> "Audio Download"
            lower.contains(".mp4") || lower.contains("video") -> "Video Download"
            lower.contains(".jpg") || lower.contains(".png") || lower.contains(".webp") -> "Image Asset"
            else -> "Download Media"
        }
    }

    private fun sanitizeUrl(url: String): String {
        return url
            .replace("\\/", "/")
            .replace("\\u0026", "&")
            .replace("&amp;", "&")
            .trimEnd('"', '\'', ',', ';', ')', ']')
            .trim()
    }

    private fun unescapePayload(raw: String): String {
        return raw
            .replace("\\/", "/")
            .replace("\\\"", "\"")
            .replace("\\n", "\n")
            .replace("\\u0026", "&")
            .replace("&amp;", "&")
    }

    private fun stripHtmlTags(html: String): String {
        return html
            .replace(Regex("<script[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<style[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<[^>]+>"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun formatReadableKey(rawKey: String): String {
        val leaf = rawKey.substringAfterLast('.')
        return leaf
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("([a-z])([A-Z])"), "$1 $2")
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { part ->
                part.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
                }
            }
    }

    private fun formatRawForInspector(raw: String): String {
        val trimmed = raw.trim()
        val pretty = when {
            trimmed.startsWith("{") -> runCatching { JSONObject(trimmed).toString(2) }.getOrDefault(trimmed)
            trimmed.startsWith("[") -> runCatching { JSONArray(trimmed).toString(2) }.getOrDefault(trimmed)
            else -> trimmed
        }
        return if (pretty.length > 6000) pretty.take(6000) + "\n… (truncated)" else pretty
    }
}
