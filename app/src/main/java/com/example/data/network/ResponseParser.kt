package com.example.data.network

import com.example.data.model.ApiToolId
import com.example.data.model.KeyValueInfo
import com.example.data.model.MediaLink
import com.example.data.model.MediaType
import com.example.data.model.ToolResponseResult
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.Locale

object ResponseParser {

    private val urlRegex = Regex("""https?://[^\s"'<>\\)\]}]+""", RegexOption.IGNORE_CASE)
    private val hrefRegex = Regex("""href\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val imgSrcRegex = Regex("""<img[^>]+src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val videoSrcRegex = Regex("""<(?:video|source)[^>]+src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)

    // Strictly skip only promotional API-author metadata keys (NEVER skip video download URLs!)
    private val promoKeys = setOf(
        "developer", "dev", "website", "site", "telegram", "tg",
        "credit", "credits", "powered_by", "api_owner", "channel_link", "support"
    )

    // Non-downloadable page/profile links often echoed by downloader APIs
    private val nonDownloadUrlKeys = setOf(
        "author_url", "channel_url", "profile_url", "webpage_url", "original_url",
        "source_url", "permalink", "share_url", "short_url", "page_url", "uploader_url",
        "avatar", "author_avatar", "profile_pic", "avatar_thumb", "avatar_medium", "avatar_larger"
    )

    // Noise keys inside nested format objects that shouldn't clutter user-facing details
    private val technicalNoiseKeys = setOf(
        "itag", "mime", "mimetype", "mime_type", "width", "height", "fps", "bitrate",
        "averagebitrate", "contentlength", "approx_duration_ms", "initrange", "indexrange",
        "lastmodified", "projectiontype", "audiosampleRate", "audiochannels", "loudnessdb",
        "codec", "vcodec", "acodec", "hasvideo", "hasaudio", "is_audio", "is_video",
        "success", "status", "ok", "code", "statuscode", "cached", "expires", "expire"
    )

    fun extractFirstUrl(text: String): String? {
        val match = urlRegex.find(text) ?: return null
        return sanitizeUrl(match.value)
    }

    /**
     * Extracts a phone number from free-form chat messages (e.g. "01712345678",
     * "+880 1812-345678", "এই নাম্বারের তথ্য দাও 01912345678") while avoiding
     * false matches on short counts or URLs.
     */
    fun extractPhoneNumber(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return null

        // Convert Bengali digits (০-৯) to ASCII digits (0-9) so Bangla numbers also work seamlessly
        val normalized = buildString(trimmed.length) {
            for (ch in trimmed) {
                if (ch in '\u09E6'..'\u09EF') {
                    append(('0'.code + (ch.code - '\u09E6'.code)).toChar())
                } else {
                    append(ch)
                }
            }
        }

        // 1. Direct Bangladesh mobile number pattern anywhere in message
        val bdRegex = Regex("""(?<!\d)(?:\+?88[\s\-]?)?01[3-9][\s\-]?\d{4}[\s\-]?\d{4}(?!\d)""")
        bdRegex.find(normalized)?.let { match ->
            val cleaned = match.value.filter { it.isDigit() || it == '+' }
            if (cleaned.count { it.isDigit() } in 11..13) return cleaned
        }

        // 2. Explicit international format with '+' prefix (e.g. +14155552671, +91 98765 43210)
        val intlRegex = Regex("""(?<!\d)\+[1-9](?:[\s\-()]?\d){7,14}(?!\d)""")
        intlRegex.find(normalized)?.let { match ->
            val cleaned = match.value.filter { it.isDigit() || it == '+' }
            if (cleaned.count { it.isDigit() } in 8..15) return cleaned
        }

        // 3. Pure standalone phone number message (8-15 digits)
        val strippedWhole = normalized.replace(Regex("[\\s\\-().]"), "")
        if (strippedWhole.matches(Regex("^\\+?[0-9]{8,15}$"))) {
            return strippedWhole
        }

        // 4. Embedded 10-15 digit sequence when message expresses number-lookup intent
        val lower = normalized.lowercase(Locale.US)
        val hasLookupIntent = listOf(
            "number", "num", "phone", "sim", "caller", "lookup", "check", "info", "details", "track", "who",
            "নাম্বার", "নম্বর", "সিম", "তথ্য", "চেক", "কার", "ফোন", "কলার"
        ).any { lower.contains(it) }
        if (hasLookupIntent) {
            val genericRegex = Regex("""(?<!\d)\+?[0-9](?:[\s\-]?[0-9]){9,14}(?!\d)""")
            genericRegex.find(normalized)?.let { match ->
                val cleaned = match.value.filter { it.isDigit() || it == '+' }
                if (cleaned.count { it.isDigit() } in 10..15) return cleaned
            }
        }

        return null
    }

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
            lower.contains("youtube.com") || lower.contains("youtu.be") -> ApiToolId.YT_VIDEO_DL
            extractPhoneNumber(raw) != null && !lower.contains("http") -> ApiToolId.NUMBER_INFO
            else -> null
        }
    }

    fun detectSimOperator(rawNumber: String, countryCode: String? = null): String {
        val digits = rawNumber.filter { it.isDigit() }
        val localBd = when {
            digits.startsWith("8801") && digits.length >= 13 -> digits.substring(2)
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
        originalInput: String = "",
        baseUrl: String = "",
        modeHint: String = "video"
    ): ToolResponseResult {
        val cleanRaw = rawBody.trim().removePrefix("\uFEFF")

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
        var explicitErrorMessage: String? = null

        val jsonCandidates = extractJsonCandidates(cleanRaw)
        val videoMeta = VideoMetaCollector()
        for (candidate in jsonCandidates) {
            when (candidate) {
                is JSONObject -> {
                    val isExplicitFail = (candidate.has("success") && !candidate.optBoolean("success", true)) ||
                        (candidate.has("status") && candidate.optString("status", "").equals("error", true)) ||
                        (candidate.has("status") && candidate.optString("status", "").equals("false", true)) ||
                        (candidate.has("ok") && !candidate.optBoolean("ok", true)) ||
                        (candidate.has("code") && candidate.optInt("code", 0) < 0)
                    if (isExplicitFail) {
                        explicitErrorMessage = candidate.optString("message", "")
                            .ifBlank { candidate.optString("error", "") }
                            .ifBlank { candidate.optString("msg", "") }
                            .takeIf { it.isNotBlank() }
                    }
                    collectVideoMetadata(candidate, "", videoMeta)
                    walkJsonObject(
                        obj = candidate,
                        prefix = "",
                        toolId = toolId,
                        baseUrl = baseUrl,
                        infoList = infoList,
                        imageUrls = imageUrls,
                        mediaLinks = mediaLinks
                    )
                }
                is JSONArray -> {
                    collectVideoMetadataFromArray(candidate, "", videoMeta)
                    walkJsonArray(
                        arr = candidate,
                        prefix = "media",
                        toolId = toolId,
                        baseUrl = baseUrl,
                        infoList = infoList,
                        imageUrls = imageUrls,
                        mediaLinks = mediaLinks
                    )
                }
            }
        }

        val unescapedRaw = unescapePayload(cleanRaw)
        extractHtmlMedia(unescapedRaw, baseUrl, imageUrls, mediaLinks)

        // Fallback URL scanner in case the API returned plain text or non-standard JSON
        if (mediaLinks.isEmpty()) {
            urlRegex.findAll(unescapedRaw).forEach { match ->
                val url = sanitizeUrl(match.value, baseUrl)
                if (isUsefulMediaUrl(url) && !isOriginalInputUrl(url, originalInput)) {
                    classifyUrl(url, inferLabelFromUrl(url), imageUrls, mediaLinks, toolId)
                }
            }
        }

        // Handle two-step YouTube resolve APIs that return format_id/itag entries without inline direct URLs
        if (toolId == ApiToolId.YT_VIDEO_DL && mediaLinks.values.none { it.type != MediaType.IMAGE }) {
            buildTwoStepYouTubeDownloadLinks(
                jsonCandidates = jsonCandidates,
                baseUrl = baseUrl,
                originalInput = originalInput,
                modeHint = modeHint,
                mediaLinks = mediaLinks
            )
        }

        // Remove the user's own pasted source URL if the API echoed it back in JSON (e.g. "original_url": "...")
        mediaLinks.keys.removeAll { candidateUrl -> isOriginalInputUrl(candidateUrl, originalInput) }

        // Sort media links so HD / No-Watermark / MP4 videos appear first, Audio next, other links last
        val sortedLinks = mediaLinks.values.sortedWith(
            compareBy<MediaLink>(
                {
                    when (it.type) {
                        MediaType.VIDEO -> 0
                        MediaType.AUDIO -> 1
                        MediaType.LINK -> 2
                        MediaType.IMAGE -> 3
                    }
                },
                {
                    val q = "${it.label} ${it.quality}".lowercase(Locale.US)
                    when {
                        q.contains("no watermark") || q.contains("nowm") -> 0
                        q.contains("4k") || q.contains("2160") -> 1
                        q.contains("1080") -> 2
                        q.contains("hd") || q.contains("720") -> 3
                        q.contains("480") -> 4
                        q.contains("sd") || q.contains("360") -> 5
                        else -> 6
                    }
                }
            )
        ).take(16)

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
                        headline = "Channel / Video Is Monetized"
                    }
                    monetizedField?.value?.equals("false", ignoreCase = true) == true ||
                        lowerBody.contains("not monetized") ||
                        lowerBody.contains("\"monetized\":false") ||
                        lowerBody.contains("\"is_monetized\":false") -> {
                        badgeStatus = "NOT MONETIZED"
                        badgePositive = false
                        headline = "Not Monetized"
                    }
                    else -> {
                        badgeStatus = if (httpStatus in 200..299) "CHECKED" else "HTTP $httpStatus"
                        badgePositive = httpStatus in 200..299
                        headline = infoList.firstOrNull {
                            it.key.contains("title", true) || it.key.contains("channel", true)
                        }?.value ?: "Monetization Report"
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
                headline = videoMeta.title ?: infoList.firstOrNull {
                    it.key.equals("title", true) || it.key.endsWith("title", true)
                }?.value
                descriptionText = videoMeta.caption ?: infoList.firstOrNull {
                    it.key.contains("description", true) || it.key.equals("desc", true)
                }?.value
                badgeStatus = if (headline != null || descriptionText != null) "EXTRACTED" else "READY"
                badgePositive = headline != null || descriptionText != null
            }

            ApiToolId.YT_BANNER, ApiToolId.YT_THUMBNAIL -> {
                headline = videoMeta.title ?: infoList.firstOrNull {
                    it.key.contains("title", true) || it.key.contains("channel", true)
                }?.value ?: if (toolId == ApiToolId.YT_BANNER) "Channel Banner" else "Video Thumbnails"
                badgeStatus = if (imageUrls.isNotEmpty()) "${imageUrls.size} READY" else "NO IMAGE FOUND"
                badgePositive = imageUrls.isNotEmpty()
            }

            else -> {
                headline = videoMeta.title
                    ?: videoMeta.caption?.take(140)
                    ?: infoList.firstOrNull {
                        it.key.equals("title", true) ||
                            it.key.endsWith("title", true) ||
                            it.key.contains("caption", true) ||
                            it.key.contains("author", true) ||
                            it.key.contains("channel", true)
                    }?.value
                val downloadableCount = sortedLinks.count { it.type != MediaType.IMAGE }
                badgeStatus = when {
                    downloadableCount > 0 -> "$downloadableCount DOWNLOAD READY"
                    imageUrls.isNotEmpty() -> "${imageUrls.size} MEDIA READY"
                    explicitErrorMessage != null -> "FAILED"
                    else -> "NO LINKS FOUND"
                }
                badgePositive = downloadableCount > 0 || imageUrls.isNotEmpty()
                if (!badgePositive && explicitErrorMessage != null) {
                    descriptionText = explicitErrorMessage
                }
            }
        }

        if (infoList.isEmpty() && imageUrls.isEmpty() && sortedLinks.isEmpty() && descriptionText == null) {
            val plain = stripHtmlTags(unescapedRaw).take(500).trim()
            if (plain.isNotEmpty()) {
                descriptionText = plain
            }
        }

        val showRaw = sortedLinks.isEmpty() && imageUrls.isEmpty() &&
            headline == null && descriptionText == null && toolId != ApiToolId.NUMBER_INFO

        val distinctCaption = videoMeta.caption?.takeIf { cap ->
            cap.isNotBlank() && !cap.equals(headline?.trim(), ignoreCase = true)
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
            imageUrls = imageUrls.toList().take(10),
            imageBytes = null,
            mediaLinks = sortedLinks,
            infoFields = infoList
                .filterNot { it.key.lowercase(Locale.US) in technicalNoiseKeys }
                .distinctBy { "${it.key}:${it.value}" }
                .take(12),
            rawResponse = if (showRaw) formatRawForInspector(cleanRaw) else "",
            showRawInspector = showRaw,
            authorName = videoMeta.author,
            captionText = distinctCaption,
            likesCount = formatMetricCount(videoMeta.likes),
            commentsCount = formatMetricCount(videoMeta.comments),
            sharesCount = formatMetricCount(videoMeta.shares),
            viewsCount = formatMetricCount(videoMeta.views),
            durationText = videoMeta.duration
        )
    }

    private class VideoMetaCollector {
        var title: String? = null
        var caption: String? = null
        var author: String? = null
        var likes: String? = null
        var comments: String? = null
        var shares: String? = null
        var views: String? = null
        var duration: String? = null
    }

    private fun collectVideoMetadata(obj: JSONObject, parentKey: String, out: VideoMetaCollector) {
        val parentLower = parentKey.lowercase(Locale.US)
        val isAuthorObj = parentLower.contains("author") || parentLower.contains("creator") ||
            parentLower.contains("owner") || parentLower.contains("channel") || parentLower.contains("user")
        val isMusicObj = parentLower.contains("music") || parentLower.contains("sound")

        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val lower = key.lowercase(Locale.US)
            if (lower in promoKeys) continue
            val value = obj.opt(key) ?: continue
            if (value == JSONObject.NULL) continue

            when (value) {
                is JSONObject -> collectVideoMetadata(value, key, out)
                is JSONArray -> collectVideoMetadataFromArray(value, key, out)
                else -> {
                    val str = value.toString().trim()
                    if (str.isEmpty() || str.equals("null", true) || looksLikeUrl(str)) continue

                    when {
                        // Author / Creator
                        (isAuthorObj && lower in setOf("nickname", "name", "unique_id", "uniqueid", "username", "title")) ||
                            lower in setOf(
                                "author", "author_name", "authorname", "creator", "nickname",
                                "username", "unique_id", "uniqueid", "uploader", "channel_title",
                                "channeltitle", "channel_name", "channelname"
                            ) -> {
                            if (out.author == null && !isMusicObj && str.length <= 80) {
                                out.author = str
                            }
                        }

                        // Title (skip music track title if we haven't checked main video title)
                        lower in setOf("title", "video_title", "videotitle", "headline", "name") &&
                            !isAuthorObj && !isMusicObj -> {
                            if (out.title == null && str.length <= 400) {
                                out.title = str
                            }
                        }

                        // Caption / Description
                        lower in setOf(
                            "caption", "desc", "description", "video_description", "short_description",
                            "shortdescription", "video_caption", "post_caption", "text", "summary"
                        ) && !isAuthorObj && !isMusicObj -> {
                            if (out.caption == null && str.length <= 4000) {
                                out.caption = str
                            }
                        }

                        // Likes
                        lower in setOf(
                            "likes", "like_count", "likecount", "digg_count", "diggcount",
                            "heart", "hearts", "hearts_count", "favorite_count", "favoritecount",
                            "reactions", "reaction_count"
                        ) -> {
                            if (out.likes == null) out.likes = str
                        }

                        // Comments
                        lower in setOf(
                            "comments", "comment_count", "commentcount", "reply_count", "replies"
                        ) -> {
                            if (out.comments == null) out.comments = str
                        }

                        // Shares
                        lower in setOf(
                            "shares", "share_count", "sharecount", "repost_count", "reposts", "forward_count"
                        ) -> {
                            if (out.shares == null) out.shares = str
                        }

                        // Views / Plays
                        lower in setOf(
                            "views", "view_count", "viewcount", "plays", "play_count", "playcount", "watch_count"
                        ) -> {
                            if (out.views == null) out.views = str
                        }

                        // Duration
                        lower in setOf("duration", "video_duration", "lengthseconds", "length_seconds") &&
                            !isMusicObj -> {
                            if (out.duration == null) {
                                val numericSec = str.toDoubleOrNull()?.toLong()
                                out.duration = if (numericSec != null && numericSec > 0) {
                                    formatDurationSeconds(numericSec)
                                } else if (str.contains(":")) {
                                    str
                                } else null
                            }
                        }
                    }
                }
            }
        }
    }

    private fun collectVideoMetadataFromArray(arr: JSONArray, parentKey: String, out: VideoMetaCollector) {
        for (i in 0 until minOf(arr.length(), 10)) {
            val item = arr.opt(i) ?: continue
            if (item is JSONObject) {
                collectVideoMetadata(item, parentKey, out)
            }
        }
    }

    fun formatMetricCount(raw: String?): String? {
        val cleaned = raw?.trim()?.replace(",", "") ?: return null
        if (cleaned.isEmpty()) return null
        // Already formatted like "12.4K" or "1.2M"
        if (cleaned.matches(Regex("^\\d+(\\.\\d+)?[KMBkmb]$"))) {
            return cleaned.uppercase(Locale.US)
        }
        val num = cleaned.toDoubleOrNull() ?: return null
        if (num < 0) return null
        return when {
            num >= 1_000_000_000 -> String.format(Locale.US, "%.1fB", num / 1_000_000_000.0).removeSuffix(".0B").let { if (it.endsWith("B")) it else "${it}B" }
            num >= 1_000_000 -> String.format(Locale.US, "%.1fM", num / 1_000_000.0).replace(".0M", "M")
            num >= 1_000 -> String.format(Locale.US, "%.1fK", num / 1_000.0).replace(".0K", "K")
            else -> num.toLong().toString()
        }
    }

    fun formatDurationSeconds(seconds: Long?): String? {
        if (seconds == null || seconds <= 0L) return null
        val hrs = seconds / 3600
        val mins = (seconds % 3600) / 60
        val secs = seconds % 60
        return if (hrs > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%d:%02d", mins, secs)
        }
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
                value = whatsappRaw ?: "Check directly via WhatsApp",
                isHighlighted = whatsappRaw != null
            )
        )
        fields.add(
            KeyValueInfo(
                key = "Telegram",
                value = "Check directly via Telegram"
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
            badgeStatus = if (httpStatus in 200..299) "FOUND" else "HTTP $httpStatus",
            badgePositive = httpStatus in 200..299,
            heroMetricValue = simCompany,
            heroMetricLabel = "SIM Company",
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
        val cleaned = raw.trim().removePrefix("\uFEFF")
        if (cleaned.startsWith("{")) {
            runCatching { JSONObject(cleaned) }.getOrNull()?.let { list.add(it); return list }
        }
        if (cleaned.startsWith("[")) {
            runCatching { JSONArray(cleaned) }.getOrNull()?.let { list.add(it); return list }
        }
        // Handle PHP notices/warnings printed before a JSON payload
        val firstObj = cleaned.indexOf('{')
        val lastObj = cleaned.lastIndexOf('}')
        if (firstObj >= 0 && lastObj > firstObj) {
            runCatching { JSONObject(cleaned.substring(firstObj, lastObj + 1)) }
                .getOrNull()?.let { list.add(it); return list }
        }
        cleaned.lines().forEach { line ->
            val trimmed = line.trim()
            val braceIdx = trimmed.indexOf('{')
            if (braceIdx in 0..12) {
                val sub = trimmed.substring(braceIdx)
                runCatching { JSONObject(sub) }.getOrNull()?.let { list.add(it) }
            }
        }
        return list
    }

    private fun buildTwoStepYouTubeDownloadLinks(
        jsonCandidates: List<Any>,
        baseUrl: String,
        originalInput: String,
        modeHint: String,
        mediaLinks: MutableMap<String, MediaLink>
    ) {
        if (!baseUrl.contains("youtubedownloader.com.in", ignoreCase = true)) return
        val encodedUrl = runCatching { java.net.URLEncoder.encode(originalInput, "UTF-8") }.getOrDefault(originalInput)
        val rootObj = jsonCandidates.filterIsInstance<JSONObject>().firstOrNull() ?: return
        val dataObj = rootObj.optJSONObject("data") ?: rootObj

        val token = dataObj.optString("token", "")
            .ifBlank { rootObj.optString("token", "") }
            .ifBlank { dataObj.optString("key", "") }
            .ifBlank { dataObj.optString("job_id", "") }

        val formatArrays = listOf(
            "formats", "video_formats", "audio_formats", "qualities",
            "streams", "videos", "audios", "options", "items", "links", "downloads"
        ).mapNotNull { key -> dataObj.optJSONArray(key) ?: rootObj.optJSONArray(key) }

        for (arr in formatArrays) {
            for (i in 0 until minOf(arr.length(), 12)) {
                val item = arr.optJSONObject(i) ?: continue
                val fmtId = item.optString("format_id", "")
                    .ifBlank { item.optString("itag", "") }
                    .ifBlank { item.optString("id", "") }
                    .ifBlank { item.optString("format", "") }
                if (fmtId.isBlank()) continue

                val quality = item.optString("qualityLabel", "")
                    .ifBlank { item.optString("quality", "") }
                    .ifBlank { item.optString("resolution", "") }
                    .ifBlank { item.optString("label", "") }
                    .ifBlank { fmtId }
                val ext = item.optString("ext", "").ifBlank { if (modeHint == "audio") "mp3" else "mp4" }
                val isAudio = modeHint == "audio" || ext.equals("mp3", true) || ext.equals("m4a", true) ||
                    item.optString("type", "").contains("audio", true)

                val dlUrl = buildString {
                    append("https://www.youtubedownloader.com.in/api.php?action=download")
                    append("&url=").append(encodedUrl)
                    append("&mode=").append(if (isAudio) "audio" else "video")
                    append("&format_id=").append(java.net.URLEncoder.encode(fmtId, "UTF-8"))
                    if (token.isNotBlank()) {
                        append("&token=").append(java.net.URLEncoder.encode(token, "UTF-8"))
                    }
                }
                val label = if (isAudio) "Audio ($quality)" else "Video ($quality)"
                mediaLinks.putIfAbsent(
                    dlUrl,
                    MediaLink(
                        label = label,
                        url = dlUrl,
                        quality = ext.uppercase(Locale.US),
                        type = if (isAudio) MediaType.AUDIO else MediaType.VIDEO
                    )
                )
            }
        }
    }

    private fun walkJsonObject(
        obj: JSONObject,
        prefix: String,
        toolId: ApiToolId,
        baseUrl: String,
        infoList: MutableList<KeyValueInfo>,
        imageUrls: MutableSet<String>,
        mediaLinks: MutableMap<String, MediaLink>
    ) {
        // Prioritize explicit download/stream URL keys before generic "url" so echoed source links never shadow real download URLs
        val directUrlKeys = listOf(
            "noWatermark", "no_watermark", "nowatermark", "nwm_video_url", "no_wm_link",
            "hd_link", "hdplay", "download_url", "downloadUrl", "direct_url", "directUrl",
            "proxy_url", "proxyUrl", "dlink", "dl_url", "dlUrl", "dl", "download_link",
            "downloadLink", "download", "video_url", "videoUrl", "audio_url", "audioUrl",
            "audio_link", "media_url", "mediaUrl", "stream_url", "stream", "file_url",
            "fileUrl", "play_url", "play", "wmplay", "wm_video_url", "wm_link", "watermark",
            "hd_url", "sd_url", "hd", "sd", "mp4", "mp3", "href", "src", "link", "file",
            "path", "video", "audio", "url"
        )
        val directUrlRaw = directUrlKeys.firstNotNullOfOrNull { k ->
            val v = obj.opt(k)
            if (v is String && looksLikeUrlOrRelativeDownload(v, k)) k to v else null
        }

        if (directUrlRaw != null) {
            val (matchedKey, rawUrl) = directUrlRaw
            val cleanUrl = sanitizeUrl(rawUrl, baseUrl)
            if (isUsefulMediaUrl(cleanUrl)) {
                val typeHint = obj.optString("type", "")
                    .ifBlank { obj.optString("mimeType", "") }
                    .ifBlank { obj.optString("mime", "") }
                    .ifBlank { obj.optString("ext", "") }
                    .ifBlank { obj.optString("extension", "") }
                val isMusicContext = prefix.contains("music", true) || prefix.contains("audio", true)
                val isAudioObj = isMusicContext ||
                    typeHint.contains("audio", true) ||
                    typeHint.equals("mp3", true) ||
                    typeHint.equals("m4a", true) ||
                    obj.optBoolean("is_audio", false) ||
                    (obj.has("hasVideo") && !obj.optBoolean("hasVideo", true) && obj.optBoolean("hasAudio", false)) ||
                    (obj.has("videoAvailable") && !obj.optBoolean("videoAvailable", true) && obj.optBoolean("audioAvailable", false))
                val quality = obj.optString("qualityLabel", "")
                    .ifBlank { obj.optString("quality", "") }
                    .ifBlank { obj.optString("resolution", "") }
                    .ifBlank { obj.optString("res", "") }
                    .ifBlank { obj.optString("format", "") }
                    .ifBlank { obj.optString("ext", "") }
                    .ifBlank { obj.optString("extension", "") }
                    .ifBlank { obj.optString("type", "") }
                val rawSize = obj.optString("formattedSize", "")
                    .ifBlank { obj.optString("size", "") }
                    .ifBlank { obj.optString("filesize", "") }
                val sizeStr = formatOptionalSize(rawSize)
                val baseLabel = obj.optString("label", "")
                    .ifBlank { obj.optString("name", "") }
                    .ifBlank {
                        if (isAudioObj) {
                            if (quality.isNotBlank()) "Audio ($quality)" else "Audio (MP3)"
                        } else {
                            friendlyMediaLabel(matchedKey, quality, cleanUrl)
                        }
                    }
                val finalQuality = listOf(quality, sizeStr).filter { it.isNotBlank() }.joinToString(" • ")
                classifyUrl(cleanUrl, baseLabel, imageUrls, mediaLinks, toolId, explicitQuality = finalQuality)
            }
        }

        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val lowerKey = key.lowercase(Locale.US)
            if (lowerKey in promoKeys) continue

            val value = obj.opt(key) ?: continue
            if (value == JSONObject.NULL) continue
            val fullKey = if (prefix.isEmpty()) key else "$prefix.$key"

            when (value) {
                is JSONObject -> {
                    walkJsonObject(value, fullKey, toolId, baseUrl, infoList, imageUrls, mediaLinks)
                }
                is JSONArray -> {
                    walkJsonArray(value, fullKey, toolId, baseUrl, infoList, imageUrls, mediaLinks)
                }
                else -> {
                    val str = value.toString().trim()
                    if (str.isEmpty() || str.equals("null", true)) continue
                    if (str.contains("<a ", true) || str.contains("<img ", true) || str.contains("<video", true)) {
                        extractHtmlMedia(unescapePayload(str), baseUrl, imageUrls, mediaLinks)
                        val stripped = stripHtmlTags(str).trim()
                        if (stripped.isNotEmpty() && stripped.length < 300) {
                            infoList.add(KeyValueInfo(formatReadableKey(key), stripped))
                        }
                    } else if (looksLikeUrlOrRelativeDownload(str, lowerKey)) {
                        if (lowerKey in nonDownloadUrlKeys) continue
                        val cleanUrl = sanitizeUrl(str, baseUrl)
                        if (isUsefulMediaUrl(cleanUrl)) {
                            val labelKey = if (prefix.contains("music", true) || prefix.contains("audio", true)) {
                                "music_$key"
                            } else {
                                key
                            }
                            val label = friendlyMediaLabel(labelKey, "", cleanUrl)
                            classifyUrl(cleanUrl, label, imageUrls, mediaLinks, toolId)
                        }
                    } else if (str.length <= 4000 && lowerKey !in technicalNoiseKeys) {
                        if (str.equals("DARK LMNx9", true) || str.startsWith("@x_LMNx9", true)) continue
                        val highlight = lowerKey.contains("sub") ||
                            lowerKey.contains("monetiz") ||
                            lowerKey.contains("title") ||
                            lowerKey.contains("author") ||
                            lowerKey.contains("channel")
                        infoList.add(KeyValueInfo(formatReadableKey(key), str, highlight))
                    }
                }
            }
        }
    }

    private fun walkJsonArray(
        arr: JSONArray,
        prefix: String,
        toolId: ApiToolId,
        baseUrl: String,
        infoList: MutableList<KeyValueInfo>,
        imageUrls: MutableSet<String>,
        mediaLinks: MutableMap<String, MediaLink>
    ) {
        for (i in 0 until minOf(arr.length(), 30)) {
            val item = arr.opt(i) ?: continue
            when (item) {
                is JSONObject -> walkJsonObject(item, prefix, toolId, baseUrl, infoList, imageUrls, mediaLinks)
                is JSONArray -> walkJsonArray(item, prefix, toolId, baseUrl, infoList, imageUrls, mediaLinks)
                else -> {
                    val str = item.toString().trim()
                    if (looksLikeUrl(str)) {
                        val clean = sanitizeUrl(str, baseUrl)
                        if (isUsefulMediaUrl(clean)) {
                            classifyUrl(clean, friendlyMediaLabel(prefix, "", clean), imageUrls, mediaLinks, toolId)
                        }
                    } else if (str.isNotEmpty() && str.length < 300) {
                        infoList.add(KeyValueInfo(formatReadableKey(prefix), str))
                    }
                }
            }
        }
    }

    private fun extractHtmlMedia(
        html: String,
        baseUrl: String,
        imageUrls: MutableSet<String>,
        mediaLinks: MutableMap<String, MediaLink>
    ) {
        imgSrcRegex.findAll(html).forEach { m ->
            val url = sanitizeUrl(m.groupValues[1], baseUrl)
            if (looksLikeUrl(url) && isUsefulMediaUrl(url)) {
                imageUrls.add(url)
            }
        }
        videoSrcRegex.findAll(html).forEach { m ->
            val url = sanitizeUrl(m.groupValues[1], baseUrl)
            if (looksLikeUrl(url) && isUsefulMediaUrl(url)) {
                mediaLinks.putIfAbsent(
                    url,
                    MediaLink(label = "Video Download", url = url, quality = inferQuality(url).ifBlank { "MP4" }, type = MediaType.VIDEO)
                )
            }
        }
        hrefRegex.findAll(html).forEach { m ->
            val url = sanitizeUrl(m.groupValues[1], baseUrl)
            if (looksLikeUrl(url) && isUsefulDownloadHref(url)) {
                classifyUrl(url, inferLabelFromUrl(url), imageUrls, mediaLinks, null)
            }
        }
    }

    private fun classifyUrl(
        url: String,
        rawLabel: String,
        imageUrls: MutableSet<String>,
        mediaLinks: MutableMap<String, MediaLink>,
        toolId: ApiToolId?,
        explicitQuality: String = ""
    ) {
        val lowerUrl = url.lowercase(Locale.US)
        val lowerLabel = rawLabel.lowercase(Locale.US)
        val quality = explicitQuality.ifBlank { inferQuality("$rawLabel $url") }

        val isThumbnailKey = lowerLabel.contains("thumb") || lowerLabel.contains("cover") ||
            lowerLabel.contains("poster") || lowerLabel.contains("avatar") ||
            lowerLabel.contains("banner") || lowerLabel.contains("picture") ||
            lowerLabel.contains("photo") || lowerLabel.contains("origin_cover") ||
            lowerLabel.contains("dynamic_cover")

        val isImageExt = lowerUrl.contains(".jpg") || lowerUrl.contains(".jpeg") ||
            lowerUrl.contains(".png") || lowerUrl.contains(".webp") ||
            lowerUrl.contains("ytimg.com") || lowerUrl.contains("ggpht.com") ||
            lowerUrl.contains("googleusercontent.com")

        val isAudio = lowerLabel.contains("audio") || lowerLabel.contains("music") ||
            lowerLabel.contains("mp3") || lowerLabel.contains("m4a") ||
            lowerUrl.contains(".mp3") || lowerUrl.contains(".m4a") || lowerUrl.contains("mime=audio")

        val isVideoTool = toolId in setOf(
            ApiToolId.YT_VIDEO_DL, ApiToolId.TIKTOK_DL, ApiToolId.FACEBOOK_DL,
            ApiToolId.INSTAGRAM_DL, ApiToolId.PINTEREST_DL, ApiToolId.X_TWITTER_DL
        )

        val isVideo = lowerLabel.contains("video") || lowerLabel.contains("mp4") ||
            lowerLabel.contains("hd") || lowerLabel.contains("sd") ||
            lowerLabel.contains("watermark") || lowerLabel.contains("nowm") ||
            lowerLabel.contains("play") || lowerLabel.contains("720") ||
            lowerLabel.contains("1080") || lowerLabel.contains("360") ||
            lowerLabel.contains("480") || lowerLabel.contains("download") ||
            lowerUrl.contains(".mp4") || lowerUrl.contains(".webm") ||
            lowerUrl.contains("videoplayback") || lowerUrl.contains("googlevideo") ||
            lowerUrl.contains("twimg.com") || lowerUrl.contains("tiktokcdn") ||
            lowerUrl.contains("tiktokv.com") || lowerUrl.contains("fbcdn") ||
            lowerUrl.contains("cdninstagram") || lowerUrl.contains("pinimg.com/videos")

        when {
            (isThumbnailKey || isImageExt) && !isAudio && (!isVideo || isThumbnailKey) -> {
                imageUrls.add(url)
                if (!isVideoTool) {
                    mediaLinks.putIfAbsent(
                        url,
                        MediaLink(label = rawLabel.ifBlank { "Image" }, url = url, quality = quality.ifBlank { "HD" }, type = MediaType.IMAGE)
                    )
                }
            }
            isAudio -> {
                mediaLinks.putIfAbsent(
                    url,
                    MediaLink(label = rawLabel.ifBlank { "Audio Track" }, url = url, quality = quality.ifBlank { "MP3" }, type = MediaType.AUDIO)
                )
            }
            isVideo || isVideoTool -> {
                mediaLinks.putIfAbsent(
                    url,
                    MediaLink(label = rawLabel.ifBlank { "Video Download" }, url = url, quality = quality.ifBlank { "MP4" }, type = MediaType.VIDEO)
                )
            }
            else -> {
                mediaLinks.putIfAbsent(
                    url,
                    MediaLink(label = rawLabel.ifBlank { "Download Media" }, url = url, quality = quality.ifBlank { "Direct" }, type = MediaType.LINK)
                )
            }
        }
    }

    private fun friendlyMediaLabel(key: String, quality: String, url: String): String {
        val k = key.lowercase(Locale.US)
        return when {
            k.contains("music") || k.contains("audio") || k.contains("mp3") -> "Audio (MP3)"
            k.contains("hdplay") || k == "hd" || k == "hd_url" || k == "hd_link" || k.contains("video_hd") -> "HD Video (No Watermark)"
            k == "sd" || k == "sd_url" || k.contains("video_sd") -> "SD Video"
            k.contains("nowatermark") || k.contains("no_watermark") || k.contains("nowm") ||
                k.contains("no_wm") || k.contains("nwm") || k == "play" -> "Video (No Watermark)"
            k.contains("wmplay") || k.contains("wm_") || k.contains("watermark") -> "Video (Watermark)"
            k.contains("thumb") || k.contains("cover") || k.contains("poster") -> "Thumbnail"
            k.contains("banner") -> "Channel Banner"
            quality.isNotBlank() -> "Video ($quality)"
            k in setOf("url", "link", "download", "download_url", "downloadurl", "dl", "dlink", "src", "video", "video_url", "mp4") ->
                inferLabelFromUrl(url)
            else -> formatReadableKey(key)
        }
    }

    private fun formatOptionalSize(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val bytes = trimmed.toLongOrNull() ?: return trimmed
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            String.format(Locale.US, "%d KB", (bytes / 1024L).coerceAtLeast(1L))
        }
    }

    private fun looksLikeUrl(value: String): Boolean {
        val t = value.trim()
        return t.startsWith("https://", true) || t.startsWith("http://", true) || t.startsWith("//")
    }

    private fun looksLikeUrlOrRelativeDownload(value: String, key: String): Boolean {
        val t = value.trim()
        if (looksLikeUrl(t)) return true
        val lowerKey = key.lowercase(Locale.US)
        val isUrlField = lowerKey.contains("url") || lowerKey.contains("link") ||
            lowerKey.contains("download") || lowerKey == "dl" || lowerKey == "dlink" ||
            lowerKey == "href" || lowerKey == "src" || lowerKey == "play" ||
            lowerKey == "hdplay" || lowerKey == "wmplay" || lowerKey == "nowatermark" ||
            lowerKey == "no_watermark" || lowerKey == "watermark" ||
            lowerKey == "file" || lowerKey == "stream" || lowerKey == "path" ||
            lowerKey == "video" || lowerKey == "audio" || lowerKey == "music" ||
            lowerKey == "hd" || lowerKey == "sd" || lowerKey == "mp4" || lowerKey == "mp3" ||
            lowerKey == "cover" || lowerKey == "origin_cover" || lowerKey == "thumbnail"
        if (!isUrlField || t.contains(' ') || t.length < 2) return false
        val lowerVal = t.lowercase(Locale.US)
        return t.startsWith("/") || t.startsWith("./") || t.startsWith("?") ||
            lowerVal.contains(".php") || lowerVal.contains(".mp4") ||
            lowerVal.contains(".mp3") || lowerVal.contains(".m4a") || lowerVal.contains(".webm") ||
            lowerVal.contains("/") ||
            lowerVal.startsWith("download") || lowerVal.startsWith("stream") ||
            lowerVal.startsWith("dl") || lowerVal.startsWith("media") ||
            lowerVal.startsWith("files") || lowerVal.startsWith("proxy") ||
            lowerVal.startsWith("get")
    }

    private fun isOriginalInputUrl(candidate: String, originalInput: String): Boolean {
        if (originalInput.isBlank()) return false
        val a = candidate.trim().trimEnd('/')
        val b = originalInput.trim().trimEnd('/')
        return a.equals(b, ignoreCase = true)
    }

    private fun isUsefulMediaUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false

        val uri = runCatching { URI(url) }.getOrNull()
        val host = uri?.host?.lowercase(Locale.US).orEmpty()
        val path = uri?.path.orEmpty().trimEnd('/')
        val downloaderHomeHosts = setOf(
            "lmnx9.shop", "tikwm.com", "www.tikwm.com", "tikdown.com", "www.tikdown.com",
            "postowl.io", "www.postowl.io", "fbsave.io", "www.fbsave.io",
            "fbdown.blog", "www.fbdown.blog", "getinsaver.com", "www.getinsaver.com",
            "instadl.org", "www.instadl.org", "fdown.isuru.eu.org"
        )
        if (host in downloaderHomeHosts && path.isEmpty() && uri?.query.isNullOrBlank()) {
            return false
        }
        if (host == "t.me" || host == "telegram.me") {
            return false
        }

        val blocked = listOf(
            "w3.org", "schema.org", "fonts.googleapis", "fonts.gstatic",
            "googletagmanager", "google-analytics", "doubleclick",
            ".css", ".js", "favicon", "wp-includes", "wp-content/plugins"
        )
        return blocked.none { lower.contains(it) }
    }

    private fun isUsefulDownloadHref(url: String): Boolean {
        if (!isUsefulMediaUrl(url)) return false
        val lower = url.lowercase(Locale.US)
        return lower.contains(".mp4") || lower.contains(".mp3") ||
            lower.contains(".jpg") || lower.contains(".png") || lower.contains(".webp") ||
            lower.contains("download") || lower.contains("dl=") || lower.contains("get.php") ||
            lower.contains("download-handler.php") || lower.contains("scontent") ||
            lower.contains("twimg.com") || lower.contains("pinimg.com") ||
            lower.contains("googlevideo") || lower.contains("fbcdn") ||
            lower.contains("tiktokcdn") || lower.contains("tiktokv.com") ||
            lower.contains("tikwm.com/video") || lower.contains("cdninstagram") ||
            lower.contains("ytimg") || lower.contains("googleusercontent")
    }

    private fun inferQuality(source: String): String {
        val lower = source.lowercase(Locale.US)
        return when {
            lower.contains("2160") || lower.contains("4k") -> "4K"
            lower.contains("1080") -> "1080p HD"
            lower.contains("720") -> "720p HD"
            lower.contains("480") -> "480p"
            lower.contains("360") -> "360p"
            lower.contains("maxres") -> "MaxRes"
            lower.contains("hqdefault") -> "HQ"
            lower.contains("sddefault") -> "SD"
            lower.contains("nowm") || lower.contains("no_watermark") || lower.contains("no watermark") -> "No WM"
            lower.contains("hd") -> "HD"
            lower.contains("sd") -> "SD"
            lower.contains("mp3") || lower.contains("audio") -> "MP3"
            else -> ""
        }
    }

    private fun inferLabelFromUrl(url: String): String {
        val lower = url.lowercase(Locale.US)
        return when {
            lower.contains("maxres") -> "MaxRes Thumbnail"
            lower.contains("hqdefault") -> "HQ Thumbnail"
            lower.contains("banner") || lower.contains("googleusercontent") -> "Channel Banner"
            lower.contains(".mp3") || lower.contains(".m4a") || lower.contains("audio") -> "Audio Download"
            lower.contains(".jpg") || lower.contains(".png") || lower.contains(".webp") -> "Image Download"
            else -> "Video Download"
        }
    }

    private fun sanitizeUrl(url: String, baseUrl: String = ""): String {
        val cleaned = url
            .replace("\\/", "/")
            .replace("\\u0026", "&")
            .replace("&amp;", "&")
            .trimEnd('"', '\'', ',', ';', ')', ']')
            .trim()
        return when {
            cleaned.startsWith("//") -> "https:$cleaned"
            cleaned.startsWith("http://", true) || cleaned.startsWith("https://", true) -> cleaned
            baseUrl.isNotBlank() && cleaned.isNotBlank() && !cleaned.contains(' ') -> {
                runCatching { URI(baseUrl).resolve(cleaned).toString() }.getOrDefault(cleaned)
            }
            else -> cleaned
        }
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
        return if (pretty.length > 4000) pretty.take(4000) + "\n… (truncated)" else pretty
    }
}
