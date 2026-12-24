package com.example.data.model

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

enum class FbAccountType(val wireValue: String, val displayLabel: String) {
    PUBLIC("public", "Public Profile"),
    RESTRICTED("restricted", "Restricted / Limited")
}

enum class FbErrorReason(val wireValue: String, val userTitle: String, val userMessage: String) {
    INVALID_URL(
        "invalid_url",
        "Invalid Facebook Link",
        "Please paste a valid facebook.com profile link (/share/, username, or profile.php?id=) or a numeric user ID."
    ),
    NOT_FOUND(
        "not_found",
        "Profile Not Found",
        "This profile may have been removed, deactivated, or the link is incorrect."
    ),
    LOGIN_REQUIRED(
        "login_required",
        "Login Required by Facebook",
        "Facebook requires a session to view this profile. You can supply your own cookie in Advanced Options (or configure your HTTPS backend server) to view what is visible to your account."
    ),
    RATE_LIMITED(
        "rate_limited",
        "Rate Limited",
        "Too many requests right now. Please wait a few minutes and try again."
    ),
    COOKIE_INVALID(
        "cookie_invalid",
        "Cookie Expired or Invalid",
        "Your optional session cookie was rejected or expired. Please clear it or re-enter a valid cookie."
    ),
    TIMEOUT(
        "timeout",
        "Request Timed Out",
        "The server took too long to respond after retrying. Check your connection and try again."
    ),
    FETCH_FAILED(
        "fetch_failed",
        "Could Not Fetch Profile",
        "Unable to retrieve public data from Facebook right now. Please try again later."
    ),
    NETWORK_ERROR(
        "network_error",
        "Network Error",
        "Could not connect. Check your internet connection and HTTPS backend URL."
    ),
    BACKEND_UNCONFIGURED(
        "backend_unconfigured",
        "Backend Server Required",
        "Enter your deployed HTTPS FastAPI backend URL in Server Settings for full extraction, or use Direct Public Preview."
    );

    companion object {
        fun fromWire(value: String?): FbErrorReason = when (value?.trim()?.lowercase(Locale.US)) {
            "invalid_url" -> INVALID_URL
            "not_found" -> NOT_FOUND
            "login_required" -> LOGIN_REQUIRED
            "rate_limited" -> RATE_LIMITED
            "cookie_invalid" -> COOKIE_INVALID
            "timeout" -> TIMEOUT
            "fetch_failed" -> FETCH_FAILED
            "network_error" -> NETWORK_ERROR
            else -> FETCH_FAILED
        }
    }
}

data class FbFavorites(
    val music: String? = null,
    val movies: String? = null,
    val tvShows: String? = null,
    val books: String? = null,
    val sports: String? = null,
    val games: String? = null
) {
    fun nonNullEntries(): List<Pair<String, String>> = buildList {
        music?.takeIf { it.isNotBlank() }?.let { add("Music" to it) }
        movies?.takeIf { it.isNotBlank() }?.let { add("Movies" to it) }
        tvShows?.takeIf { it.isNotBlank() }?.let { add("TV Shows" to it) }
        books?.takeIf { it.isNotBlank() }?.let { add("Books" to it) }
        sports?.takeIf { it.isNotBlank() }?.let { add("Sports" to it) }
        games?.takeIf { it.isNotBlank() }?.let { add("Games" to it) }
    }
}

data class FbWorkItem(
    val employer: String,
    val position: String = ""
)

data class FbEducationItem(
    val school: String,
    val degree: String = "",
    val concentration: String = ""
)

data class FbProfileMeta(
    val fetchedAt: String = "",
    val usedCookie: Boolean = false,
    val cached: Boolean = false,
    val source: String = "backend_api"
)

data class FbProfileData(
    val name: String? = null,
    val username: String? = null,
    val userId: String? = null,
    val profileUrl: String = "",
    val bio: String? = null,
    val category: String? = null,
    val gender: String? = null,
    val followers: String? = null,
    val likes: String? = null,
    val following: String? = null,
    val talkingAbout: String? = null,
    val birthday: String? = null,
    val religion: String? = null,
    val politicalViews: String? = null,
    val languages: List<String> = emptyList(),
    val quotes: String? = null,
    val otherNames: List<String> = emptyList(),
    val favorites: FbFavorites = FbFavorites(),
    val work: List<FbWorkItem> = emptyList(),
    val education: List<FbEducationItem> = emptyList(),
    val currentCity: String? = null,
    val hometown: String? = null,
    val address: String? = null,
    val relationshipStatus: String? = null,
    val website: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val joinedDate: String? = null,
    val verified: Boolean = false,
    val extraPublicInfo: List<String> = emptyList(),
    val profilePic: String? = null,
    val coverPhoto: String? = null,
    val totalUploadedFound: Int = 0,
    val latest5Uploaded: List<String> = emptyList(),
    val first5Uploaded: List<String> = emptyList(),
    val selectedUploadedPhotos: List<String> = emptyList()
) {
    /**
     * Tracks the 16 canonical About fields so the UI can cleanly distinguish
     * populated public details from restricted / unset fields (>60% null => limited banner).
     */
    fun aboutNullRatio(): Float {
        val checks = listOf(
            bio != null,
            gender != null,
            birthday != null,
            religion != null,
            politicalViews != null,
            languages.isNotEmpty(),
            quotes != null,
            otherNames.isNotEmpty(),
            favorites.nonNullEntries().isNotEmpty(),
            work.isNotEmpty(),
            education.isNotEmpty(),
            currentCity != null,
            hometown != null,
            address != null,
            relationshipStatus != null,
            website != null || email != null || phone != null
        )
        val nullCount = checks.count { !it }
        return nullCount.toFloat() / checks.size.toFloat()
    }

    fun hasAnyStats(): Boolean =
        !followers.isNullOrBlank() ||
            !following.isNullOrBlank() ||
            !likes.isNullOrBlank() ||
            !talkingAbout.isNullOrBlank()

    fun hasAnyPhotos(): Boolean =
        !profilePic.isNullOrBlank() ||
            !coverPhoto.isNullOrBlank() ||
            selectedUploadedPhotos.isNotEmpty() ||
            latest5Uploaded.isNotEmpty() ||
            first5Uploaded.isNotEmpty()
}

data class FbProfileResponse(
    val success: Boolean,
    val accountType: FbAccountType = FbAccountType.RESTRICTED,
    val data: FbProfileData? = null,
    val restrictedFields: List<String> = emptyList(),
    val meta: FbProfileMeta = FbProfileMeta(),
    val errorReason: FbErrorReason? = null,
    val errorMessage: String? = null
) {
    /**
     * True when the UI should render State B ("Restricted / Limited info") banner.
     * Triggered when account_type is "restricted" OR >60% of About fields are null.
     */
    val isLimitedInfoState: Boolean
        get() = accountType == FbAccountType.RESTRICTED || (data?.aboutNullRatio() ?: 1f) > 0.60f
}

data class FbBatchResultItem(
    val url: String,
    val result: FbProfileResponse
)

data class FbBatchResponse(
    val success: Boolean,
    val results: List<FbBatchResultItem> = emptyList(),
    val total: Int = 0,
    val errorReason: FbErrorReason? = null,
    val errorMessage: String? = null
)

data class FbHealthResult(
    val isHealthy: Boolean,
    val message: String,
    val latencyMs: Long = 0L,
    val serverCookieConfigured: Boolean = false
)

object FbInputValidator {
    private val allowedFacebookHosts = setOf(
        "facebook.com",
        "www.facebook.com",
        "m.facebook.com",
        "mbasic.facebook.com",
        "web.facebook.com",
        "fb.com",
        "www.fb.com"
    )

    private val trackingParams = setOf(
        "rdid", "share_url", "mibextid", "fbclid", "ref", "refsrc",
        "paipv", "eav", "_rdr", "sfnsn", "wtsid"
    )

    private val numericIdRegex = Regex("^\\d{5,20}$")

    /**
     * Validates a Facebook profile link or numeric user ID, strips tracking parameters
     * (`rdid`, `share_url`, `mibextid`, etc.), and enforces HTTPS.
     * Returns null if invalid.
     */
    fun normalizeProfileUrl(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        // Pure numeric user ID (e.g. 100001234567890)
        if (numericIdRegex.matches(trimmed)) {
            return "https://www.facebook.com/profile.php?id=$trimmed"
        }

        val withScheme = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
            trimmed.startsWith("facebook.com", ignoreCase = true) ||
                trimmed.startsWith("www.facebook.com", ignoreCase = true) ||
                trimmed.startsWith("m.facebook.com", ignoreCase = true) ||
                trimmed.startsWith("mbasic.facebook.com", ignoreCase = true) ||
                trimmed.startsWith("web.facebook.com", ignoreCase = true) ||
                trimmed.startsWith("fb.com", ignoreCase = true) -> "https://$trimmed"
            else -> return null
        }

        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        val host = uri.host?.lowercase(Locale.US) ?: return null
        if (host !in allowedFacebookHosts) return null

        val path = uri.rawPath?.takeIf { it.isNotBlank() } ?: "/"
        val keptParams = mutableListOf<String>()
        val rawQuery = uri.rawQuery
        if (!rawQuery.isNullOrBlank()) {
            rawQuery.split('&').forEach { pair ->
                if (pair.isBlank()) return@forEach
                val idx = pair.indexOf('=')
                val key = if (idx >= 0) pair.substring(0, idx) else pair
                val decodedKey = runCatching {
                    URLDecoder.decode(key, StandardCharsets.UTF_8.name())
                }.getOrDefault(key).lowercase(Locale.US)
                if (decodedKey !in trackingParams) {
                    if (idx >= 0) {
                        val value = pair.substring(idx + 1)
                        keptParams.add("${URLEncoder.encode(decodedKey, StandardCharsets.UTF_8.name())}=$value")
                    } else {
                        keptParams.add(URLEncoder.encode(decodedKey, StandardCharsets.UTF_8.name()))
                    }
                }
            }
        }

        val cleanHost = if (host == "fb.com" || host == "www.fb.com") "www.facebook.com" else host
        val queryPart = if (keptParams.isNotEmpty()) "?${keptParams.joinToString("&")}" else ""
        return "https://$cleanHost$path$queryPart"
    }

    /**
     * Validates that a custom backend API base URL uses HTTPS strictly (never plaintext HTTP).
     */
    fun normalizeHttpsBackendUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (!"https".equals(uri.scheme, ignoreCase = true)) return null
        val host = uri.host?.lowercase(Locale.US) ?: return null
        if (host.isBlank()) return null
        return trimmed
    }

    /**
     * Masks a Facebook cookie string for safe display in UI (ONLY last 4 characters of `xs`).
     * Never logs or exposes full session tokens.
     */
    fun maskCookieForDisplay(rawCookie: String): String {
        val trimmed = rawCookie.trim()
        if (trimmed.isEmpty()) return "Guest mode (no cookie)"
        val xsMatch = Regex("(?:^|;\\s*)xs=([^;]+)").find(trimmed)
        val xsVal = xsMatch?.groupValues?.getOrNull(1)?.trim()
        val hasCUser = Regex("(?:^|;\\s*)c_user=\\d+").containsMatchIn(trimmed)
        return when {
            !xsVal.isNullOrEmpty() && xsVal.length > 4 ->
                "${if (hasCUser) "c_user=••••; " else ""}xs=••••${xsVal.takeLast(4)}"
            !xsVal.isNullOrEmpty() -> "xs=••••"
            hasCUser -> "c_user=•••• (xs missing)"
            else -> "Cookie set (masked)"
        }
    }

    fun isSafeDisplayUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(Locale.US)
        return scheme == "https" || scheme == "http"
    }

    fun prettifyRestrictedField(field: String): String = when (field.lowercase(Locale.US)) {
        "birthday" -> "Birthday"
        "work" -> "Work"
        "education" -> "Education"
        "current_city" -> "Current City"
        "hometown" -> "Hometown"
        "address" -> "Address"
        "religion" -> "Religion"
        "political_views" -> "Political Views"
        "languages" -> "Languages"
        "quotes" -> "Quotes"
        "other_names" -> "Other Names"
        "relationship_status" -> "Relationship"
        "website" -> "Website"
        "email" -> "Email"
        "phone" -> "Phone"
        "bio" -> "Bio"
        "gender" -> "Gender"
        "favorites" -> "Favorites"
        "followers" -> "Followers"
        "following" -> "Following"
        "likes" -> "Likes"
        "cover_photo" -> "Cover Photo"
        "uploaded_photos" -> "Uploaded Photos"
        else -> field.replace('_', ' ').replaceFirstChar { it.titlecase(Locale.US) }
    }
}
