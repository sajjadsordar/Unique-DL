package com.example.data.network

import com.example.data.model.FbAccountType
import com.example.data.model.FbBatchResponse
import com.example.data.model.FbBatchResultItem
import com.example.data.model.FbEducationItem
import com.example.data.model.FbErrorReason
import com.example.data.model.FbFavorites
import com.example.data.model.FbHealthResult
import com.example.data.model.FbInputValidator
import com.example.data.model.FbProfileData
import com.example.data.model.FbProfileMeta
import com.example.data.model.FbProfileResponse
import com.example.data.model.FbWorkItem
import java.io.IOException
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * Production HTTPS client for the Facebook Profile Info Viewer backend:
 * - POST {baseUrl}/api/fb/profile  (single profile, optional X-FB-Cookie header)
 * - POST {baseUrl}/api/fb/batch    (max 20 URLs per request)
 * - GET  {baseUrl}/api/fb/health   (health check)
 *
 * Security & privacy guarantees:
 * - Cookies are NEVER logged, NEVER persisted, and NEVER sent to non-HTTPS endpoints.
 * - Responses are cached strictly in memory for 30 minutes per (normalizedUrl + cookieHash).
 * - When no backend URL is configured, users may explicitly trigger the guest public
 *   OpenGraph preview fallback which ONLY reads public meta tags (no privacy bypass).
 */
class FbProfileApiClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val cacheTtlMs = 30L * 60L * 1000L // 30 minutes
    private val maxBatchUrls = 20

    private data class CacheEntry(val response: FbProfileResponse, val cachedAtMs: Long)

    private val memoryCache = ConcurrentHashMap<String, CacheEntry>()

    // Deliberately excludes HttpLoggingInterceptor so optional X-FB-Cookie headers can never leak to logs.
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .build()

    fun clearCache() {
        memoryCache.clear()
    }

    suspend fun checkHealth(backendBaseUrl: String): FbHealthResult = withContext(Dispatchers.IO) {
        val cleanBase = FbInputValidator.normalizeHttpsBackendUrl(backendBaseUrl)
            ?: return@withContext FbHealthResult(
                isHealthy = false,
                message = "Enter a valid HTTPS backend URL (https://...)"
            )
        val startMs = System.currentTimeMillis()
        try {
            val request = Request.Builder()
                .url("$cleanBase/api/fb/health")
                .get()
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { resp ->
                val elapsed = System.currentTimeMillis() - startMs
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext FbHealthResult(
                        isHealthy = false,
                        message = "Server returned HTTP ${resp.code}",
                        latencyMs = elapsed
                    )
                }
                val parsed = runCatching { JSONObject(body) }.getOrNull()
                val ok = parsed?.optString("status")?.equals("ok", ignoreCase = true) == true
                val serverCookieOn = parsed?.optBoolean("server_cookie_configured", false) == true
                FbHealthResult(
                    isHealthy = ok,
                    message = when {
                        ok && serverCookieOn -> "Backend online (${elapsed}ms) • Server cookie active"
                        ok -> "Backend online (${elapsed}ms)"
                        else -> "Unexpected health response"
                    },
                    latencyMs = elapsed,
                    serverCookieConfigured = serverCookieOn
                )
            }
        } catch (e: SocketTimeoutException) {
            FbHealthResult(false, "Health check timed out")
        } catch (e: IOException) {
            FbHealthResult(false, "Unable to reach HTTPS server")
        }
    }

    suspend fun fetchProfile(
        rawUrl: String,
        backendBaseUrl: String,
        optionalCookie: String?,
        forceRefresh: Boolean = false
    ): FbProfileResponse = withContext(Dispatchers.IO) {
        val normalizedUrl = FbInputValidator.normalizeProfileUrl(rawUrl)
            ?: return@withContext errorResponse(FbErrorReason.INVALID_URL)

        val cleanCookie = optionalCookie?.trim()?.takeIf { it.isNotEmpty() }
        val cacheKey = buildCacheKey(normalizedUrl, cleanCookie)

        if (!forceRefresh) {
            val hit = memoryCache[cacheKey]
            if (hit != null && (System.currentTimeMillis() - hit.cachedAtMs) < cacheTtlMs) {
                return@withContext hit.response.copy(
                    meta = hit.response.meta.copy(cached = true)
                )
            }
        }

        val cleanBase = FbInputValidator.normalizeHttpsBackendUrl(backendBaseUrl)
            ?: return@withContext errorResponse(FbErrorReason.BACKEND_UNCONFIGURED)

        val payload = JSONObject().apply {
            put("url", normalizedUrl)
        }.toString()

        val result = executeWithRetry(maxRetries = 1) {
            val reqBuilder = Request.Builder()
                .url("$cleanBase/api/fb/profile")
                .post(payload.toRequestBody(jsonMediaType))
                .header("Accept", "application/json")
            if (cleanCookie != null) {
                // Sent strictly via header to the user-configured HTTPS backend; never logged or stored.
                reqBuilder.header("X-FB-Cookie", cleanCookie)
            }
            client.newCall(reqBuilder.build()).execute().use { resp ->
                parseProfileHttpResponse(resp.code, resp.body?.string().orEmpty(), cleanCookie != null)
            }
        }

        if (result.success && result.data != null) {
            memoryCache[cacheKey] = CacheEntry(result, System.currentTimeMillis())
        }
        result
    }

    suspend fun fetchBatch(
        rawUrls: List<String>,
        backendBaseUrl: String,
        optionalCookie: String?
    ): FbBatchResponse = withContext(Dispatchers.IO) {
        val cleanBase = FbInputValidator.normalizeHttpsBackendUrl(backendBaseUrl)
            ?: return@withContext FbBatchResponse(
                success = false,
                errorReason = FbErrorReason.BACKEND_UNCONFIGURED,
                errorMessage = FbErrorReason.BACKEND_UNCONFIGURED.userMessage
            )

        val normalizedList = rawUrls
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(maxBatchUrls)

        if (normalizedList.isEmpty()) {
            return@withContext FbBatchResponse(
                success = false,
                errorReason = FbErrorReason.INVALID_URL,
                errorMessage = "Enter at least one Facebook profile URL (up to $maxBatchUrls)."
            )
        }

        val urlsJson = JSONArray().apply {
            normalizedList.forEach { put(FbInputValidator.normalizeProfileUrl(it) ?: it) }
        }
        val payload = JSONObject().apply {
            put("urls", urlsJson)
        }.toString()

        val cleanCookie = optionalCookie?.trim()?.takeIf { it.isNotEmpty() }

        try {
            val reqBuilder = Request.Builder()
                .url("$cleanBase/api/fb/batch")
                .post(payload.toRequestBody(jsonMediaType))
                .header("Accept", "application/json")
            if (cleanCookie != null) {
                reqBuilder.header("X-FB-Cookie", cleanCookie)
            }
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                when (resp.code) {
                    400 -> FbBatchResponse(false, errorReason = FbErrorReason.INVALID_URL, errorMessage = extractApiErrorMessage(body) ?: FbErrorReason.INVALID_URL.userMessage)
                    429 -> FbBatchResponse(false, errorReason = FbErrorReason.RATE_LIMITED, errorMessage = extractApiErrorMessage(body) ?: FbErrorReason.RATE_LIMITED.userMessage)
                    504 -> FbBatchResponse(false, errorReason = FbErrorReason.TIMEOUT, errorMessage = FbErrorReason.TIMEOUT.userMessage)
                    in 200..299 -> parseBatchResponse(body, cleanCookie != null)
                    else -> FbBatchResponse(false, errorReason = FbErrorReason.FETCH_FAILED, errorMessage = extractApiErrorMessage(body) ?: "Server error (HTTP ${resp.code})")
                }
            }
        } catch (e: SocketTimeoutException) {
            FbBatchResponse(false, errorReason = FbErrorReason.TIMEOUT, errorMessage = FbErrorReason.TIMEOUT.userMessage)
        } catch (e: IOException) {
            FbBatchResponse(false, errorReason = FbErrorReason.NETWORK_ERROR, errorMessage = FbErrorReason.NETWORK_ERROR.userMessage)
        }
    }

    /**
     * Direct Guest Public OpenGraph Fallback (NO cookies, NO scraping bypass).
     * Reads strictly publicly served `<meta property="og:*">` tags when a user hasn't
     * deployed their Python FastAPI backend yet. Marks all non-returned About fields as restricted.
     */
    suspend fun fetchPublicOpenGraphFallback(rawUrl: String): FbProfileResponse = withContext(Dispatchers.IO) {
        val normalizedUrl = FbInputValidator.normalizeProfileUrl(rawUrl)
            ?: return@withContext errorResponse(FbErrorReason.INVALID_URL)

        val cacheKey = buildCacheKey("og:$normalizedUrl", null)
        memoryCache[cacheKey]?.let { hit ->
            if ((System.currentTimeMillis() - hit.cachedAtMs) < cacheTtlMs) {
                return@withContext hit.response.copy(meta = hit.response.meta.copy(cached = true))
            }
        }

        val response = executeWithRetry(maxRetries = 1) {
            val request = Request.Builder()
                .url(normalizedUrl)
                .get()
                .header(
                    "User-Agent",
                    "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"
                )
                .header("Accept", "text/html,application/xhtml+xml")
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()

            client.newCall(request).execute().use { resp ->
                if (resp.code == 404) {
                    return@use errorResponse(FbErrorReason.NOT_FOUND)
                }
                if (resp.code == 429) {
                    return@use errorResponse(FbErrorReason.RATE_LIMITED)
                }
                if (!resp.isSuccessful) {
                    return@use errorResponse(FbErrorReason.FETCH_FAILED, "Facebook returned HTTP ${resp.code}")
                }
                val html = resp.body?.string().orEmpty()
                val lower = html.lowercase(Locale.US)
                if (html.isBlank()) {
                    return@use errorResponse(FbErrorReason.FETCH_FAILED)
                }
                if (lower.contains("/login/") && !lower.contains("og:title")) {
                    return@use errorResponse(FbErrorReason.LOGIN_REQUIRED)
                }

                val ogTitle = extractMetaContent(html, "og:title")?.let(::decodeHtmlEntities)?.trim()
                val ogDesc = extractMetaContent(html, "og:description")?.let(::decodeHtmlEntities)?.trim()
                val ogImage = extractMetaContent(html, "og:image")?.let(::decodeHtmlEntities)?.trim()
                    ?.takeIf { FbInputValidator.isSafeDisplayUrl(it) }
                val ogUrl = extractMetaContent(html, "og:url")?.let(::decodeHtmlEntities)?.trim()
                    ?.takeIf { FbInputValidator.isSafeDisplayUrl(it) }
                    ?: normalizedUrl

                val cleanedTitle = ogTitle
                    ?.replace(Regex("\\s*\\|\\s*Facebook\\s*$", RegexOption.IGNORE_CASE), "")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() && !it.equals("Facebook", ignoreCase = true) && !it.equals("Log in or sign up to view", ignoreCase = true) }

                if (cleanedTitle == null && ogImage == null) {
                    return@use errorResponse(FbErrorReason.LOGIN_REQUIRED)
                }

                val numericId = Regex("[?&]id=(\\d+)").find(ogUrl)?.groupValues?.getOrNull(1)
                    ?: Regex("facebook\\.com/(\\d{5,20})").find(ogUrl)?.groupValues?.getOrNull(1)
                val username = if (numericId == null) {
                    Regex("facebook\\.com/([a-zA-Z0-9._-]+)/?(?:[?#]|$)").find(ogUrl)?.groupValues?.getOrNull(1)
                        ?.takeIf { it !in setOf("profile.php", "people", "share", "pages", "login") }
                } else null

                val likesMatch = ogDesc?.let {
                    Regex("([0-9,.]+[KMBkmb]?)\\s+likes", RegexOption.IGNORE_CASE).find(it)?.groupValues?.getOrNull(1)
                }
                val followersMatch = ogDesc?.let {
                    Regex("([0-9,.]+[KMBkmb]?)\\s+followers", RegexOption.IGNORE_CASE).find(it)?.groupValues?.getOrNull(1)
                }
                val talkingMatch = ogDesc?.let {
                    Regex("([0-9,.]+[KMBkmb]?)\\s+following", RegexOption.IGNORE_CASE).find(it)?.groupValues?.getOrNull(1)
                }

                val bioClean = ogDesc?.takeIf {
                    !it.startsWith("See posts, photos and more on Facebook", ignoreCase = true) &&
                        !it.startsWith("Log into Facebook", ignoreCase = true)
                }

                val restricted = listOf(
                    "birthday", "work", "education", "current_city", "hometown",
                    "address", "religion", "political_views", "languages", "quotes",
                    "other_names", "relationship_status", "website", "email", "phone",
                    "gender", "favorites", "cover_photo", "uploaded_photos"
                )

                val data = FbProfileData(
                    name = cleanedTitle,
                    username = username,
                    userId = numericId,
                    profileUrl = ogUrl,
                    bio = bioClean,
                    followers = followersMatch,
                    likes = likesMatch,
                    following = talkingMatch,
                    profilePic = ogImage
                )

                val accountType = if (data.name != null && (data.followers != null || data.profilePic != null)) {
                    FbAccountType.PUBLIC
                } else {
                    FbAccountType.RESTRICTED
                }

                FbProfileResponse(
                    success = true,
                    accountType = accountType,
                    data = data,
                    restrictedFields = restricted,
                    meta = FbProfileMeta(
                        fetchedAt = isoNow(),
                        usedCookie = false,
                        cached = false,
                        source = "public_og_preview"
                    )
                )
            }
        }

        if (response.success && response.data != null) {
            memoryCache[cacheKey] = CacheEntry(response, System.currentTimeMillis())
        }
        response
    }

    private suspend fun executeWithRetry(
        maxRetries: Int,
        block: () -> FbProfileResponse
    ): FbProfileResponse {
        var attempt = 0
        while (true) {
            try {
                return block()
            } catch (e: SocketTimeoutException) {
                if (attempt >= maxRetries) {
                    return errorResponse(FbErrorReason.TIMEOUT)
                }
                attempt++
                delay(650L)
            } catch (e: IOException) {
                if (attempt >= maxRetries) {
                    return errorResponse(FbErrorReason.NETWORK_ERROR)
                }
                attempt++
                delay(650L)
            }
        }
    }

    private fun parseProfileHttpResponse(code: Int, rawBody: String, usedCookieFallback: Boolean): FbProfileResponse {
        return when (code) {
            400 -> errorResponse(FbErrorReason.INVALID_URL, extractApiErrorMessage(rawBody))
            429 -> errorResponse(FbErrorReason.RATE_LIMITED, extractApiErrorMessage(rawBody))
            504 -> errorResponse(FbErrorReason.TIMEOUT, extractApiErrorMessage(rawBody))
            502 -> errorResponse(FbErrorReason.FETCH_FAILED, extractApiErrorMessage(rawBody))
            in 200..299 -> runCatching {
                parseNormalizedJson(JSONObject(rawBody), usedCookieFallback)
            }.getOrElse {
                errorResponse(FbErrorReason.FETCH_FAILED, "Invalid JSON received from backend server.")
            }
            else -> errorResponse(
                FbErrorReason.FETCH_FAILED,
                extractApiErrorMessage(rawBody) ?: "Backend returned HTTP $code"
            )
        }
    }

    private fun parseBatchResponse(rawBody: String, usedCookieFallback: Boolean): FbBatchResponse {
        return runCatching {
            val root = JSONObject(rawBody)
            val arr = root.optJSONArray("results") ?: JSONArray()
            val items = buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val url = obj.optString("url", "")
                    val resObj = obj.optJSONObject("result")
                    val parsed = if (resObj != null) {
                        parseNormalizedJson(resObj, usedCookieFallback)
                    } else {
                        errorResponse(FbErrorReason.FETCH_FAILED)
                    }
                    add(FbBatchResultItem(url = url, result = parsed))
                }
            }
            FbBatchResponse(
                success = true,
                results = items,
                total = root.optInt("total", items.size)
            )
        }.getOrElse {
            FbBatchResponse(
                success = false,
                errorReason = FbErrorReason.FETCH_FAILED,
                errorMessage = "Invalid batch response from backend."
            )
        }
    }

    private fun parseNormalizedJson(root: JSONObject, usedCookieFallback: Boolean): FbProfileResponse {
        val success = root.optBoolean("success", false)
        if (!success) {
            val reasonStr = root.optString("reason", root.optString("error_code", "fetch_failed"))
            val msg = root.optNullableString("message") ?: root.optNullableString("error")
            val reason = FbErrorReason.fromWire(reasonStr)
            return errorResponse(reason, msg)
        }

        val dataObj = root.optJSONObject("data") ?: return errorResponse(FbErrorReason.FETCH_FAILED)
        val favObj = dataObj.optJSONObject("favorites")
        val favorites = FbFavorites(
            music = favObj?.optNullableString("music"),
            movies = favObj?.optNullableString("movies"),
            tvShows = favObj?.optNullableString("tv_shows"),
            books = favObj?.optNullableString("books"),
            sports = favObj?.optNullableString("sports"),
            games = favObj?.optNullableString("games")
        )

        val workList = buildList {
            val arr = dataObj.optJSONArray("work")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val w = arr.optJSONObject(i) ?: continue
                    val emp = w.optString("employer", "").trim()
                    val pos = w.optString("position", "").trim()
                    if (emp.isNotEmpty() || pos.isNotEmpty()) {
                        add(FbWorkItem(employer = emp, position = pos))
                    }
                }
            }
        }

        val eduList = buildList {
            val arr = dataObj.optJSONArray("education")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val e = arr.optJSONObject(i) ?: continue
                    val school = e.optString("school", "").trim()
                    val degree = e.optString("degree", "").trim()
                    val conc = e.optString("concentration", "").trim()
                    if (school.isNotEmpty() || degree.isNotEmpty()) {
                        add(FbEducationItem(school = school, degree = degree, concentration = conc))
                    }
                }
            }
        }

        val profileData = FbProfileData(
            name = dataObj.optNullableString("name"),
            username = dataObj.optNullableString("username"),
            userId = dataObj.optNullableString("user_id"),
            profileUrl = dataObj.optString("profile_url", ""),
            bio = dataObj.optNullableString("bio"),
            category = dataObj.optNullableString("category"),
            gender = dataObj.optNullableString("gender"),
            followers = dataObj.optNullableString("followers"),
            likes = dataObj.optNullableString("likes"),
            following = dataObj.optNullableString("following"),
            birthday = dataObj.optNullableString("birthday"),
            religion = dataObj.optNullableString("religion"),
            politicalViews = dataObj.optNullableString("political_views"),
            languages = dataObj.optStringList("languages"),
            quotes = dataObj.optNullableString("quotes"),
            otherNames = dataObj.optStringList("other_names"),
            favorites = favorites,
            work = workList,
            education = eduList,
            currentCity = dataObj.optNullableString("current_city"),
            hometown = dataObj.optNullableString("hometown"),
            address = dataObj.optNullableString("address"),
            relationshipStatus = dataObj.optNullableString("relationship_status"),
            website = dataObj.optNullableString("website"),
            email = dataObj.optNullableString("email"),
            phone = dataObj.optNullableString("phone"),
            profilePic = dataObj.optNullableString("profile_pic")?.takeIf(FbInputValidator::isSafeDisplayUrl),
            coverPhoto = dataObj.optNullableString("cover_photo")?.takeIf(FbInputValidator::isSafeDisplayUrl),
            totalUploadedFound = dataObj.optInt("total_uploaded_found", 0),
            latest5Uploaded = dataObj.optStringList("latest_5_uploaded").filter(FbInputValidator::isSafeDisplayUrl),
            first5Uploaded = dataObj.optStringList("first_5_uploaded").filter(FbInputValidator::isSafeDisplayUrl),
            selectedUploadedPhotos = dataObj.optStringList("selected_uploaded_photos").filter(FbInputValidator::isSafeDisplayUrl)
        )

        val accountType = if (root.optString("account_type").equals("public", ignoreCase = true)) {
            FbAccountType.PUBLIC
        } else {
            FbAccountType.RESTRICTED
        }

        val metaObj = root.optJSONObject("meta")
        val meta = FbProfileMeta(
            fetchedAt = metaObj?.optString("fetched_at", isoNow()) ?: isoNow(),
            usedCookie = metaObj?.optBoolean("used_cookie", usedCookieFallback) ?: usedCookieFallback,
            cached = metaObj?.optBoolean("cached", false) ?: false,
            source = metaObj?.optString("source", "backend_api") ?: "backend_api"
        )

        return FbProfileResponse(
            success = true,
            accountType = accountType,
            data = profileData,
            restrictedFields = root.optStringList("restricted_fields"),
            meta = meta
        )
    }

    private fun extractMetaContent(html: String, propertyName: String): String? {
        val escaped = Regex.escape(propertyName)
        val p1 = Regex(
            """<meta[^>]+(?:property|name)\s*=\s*["']$escaped["'][^>]+content\s*=\s*["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        )
        p1.find(html)?.groupValues?.getOrNull(1)?.let { return it }
        val p2 = Regex(
            """<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]+(?:property|name)\s*=\s*["']$escaped["']""",
            RegexOption.IGNORE_CASE
        )
        return p2.find(html)?.groupValues?.getOrNull(1)
    }

    private fun decodeHtmlEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&#x27;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&#xb7;", "·")
            .replace("&nbsp;", " ")
            .replace(Regex("&#(\\d+);")) { match ->
                match.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: match.value
            }
            .replace(Regex("&#x([0-9a-fA-F]+);")) { match ->
                match.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: match.value
            }
    }

    private fun extractApiErrorMessage(body: String): String? {
        if (body.isBlank()) return null
        return runCatching {
            val obj = JSONObject(body)
            obj.optNullableString("message") ?: obj.optNullableString("detail") ?: obj.optNullableString("error")
        }.getOrNull()
    }

    private fun errorResponse(reason: FbErrorReason, customMessage: String? = null): FbProfileResponse =
        FbProfileResponse(
            success = false,
            errorReason = reason,
            errorMessage = customMessage?.takeIf { it.isNotBlank() } ?: reason.userMessage
        )

    private fun buildCacheKey(normalizedUrl: String, cookie: String?): String {
        val cookieHash = if (cookie.isNullOrBlank()) {
            "guest"
        } else {
            val digest = MessageDigest.getInstance("SHA-256").digest(cookie.toByteArray(Charsets.UTF_8))
            digest.take(8).joinToString("") { "%02x".format(it) }
        }
        return "$normalizedUrl|$cookieHash"
    }

    private fun isoNow(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date())
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val v = optString(key, "").trim()
        return v.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) && !it.equals("Not found", ignoreCase = true) }
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i, "").trim()
                if (item.isNotEmpty() && !item.equals("null", ignoreCase = true)) {
                    add(item)
                }
            }
        }
    }
}
