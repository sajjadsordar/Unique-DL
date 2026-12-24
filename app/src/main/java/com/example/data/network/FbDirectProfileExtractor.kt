package com.example.data.network

import com.example.data.model.FbAccountType
import com.example.data.model.FbEducationItem
import com.example.data.model.FbErrorReason
import com.example.data.model.FbFavorites
import com.example.data.model.FbInputValidator
import com.example.data.model.FbProfileData
import com.example.data.model.FbProfileMeta
import com.example.data.model.FbProfileResponse
import com.example.data.model.FbWorkItem
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * Direct on-device multi-source Facebook public profile extractor.
 * Combines:
 *   1. `www.facebook.com` OpenGraph metadata (`facebookexternalhit/1.1`)
 *   2. `www.facebook.com` desktop HTML + embedded Relay JSON (HD avatar, nested cover_photo, bio, photos, ID)
 *   3. `www.facebook.com` `/photos_by`, `/photos`, and `/about` tabs (embedded Relay photo & About nodes)
 *   4. `mbasic.facebook.com` public About table & public photos tab (with `photo.php?fbid=` fallback)
 *   5. `m.facebook.com` fallback for sparse mobile markup
 *
 * Strictly respects privacy settings: returns ONLY publicly visible fields (or fields visible
 * to an optional user-supplied session cookie). Never hardcodes or logs cookies.
 */
object FbDirectProfileExtractor {

    private const val CRAWLER_UA = "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"
    private const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    private const val MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val allowedFbHosts = setOf(
        "facebook.com", "www.facebook.com", "m.facebook.com",
        "mbasic.facebook.com", "web.facebook.com", "fb.com", "www.fb.com"
    )

    // Deliberately excludes HttpLoggingInterceptor so optional session cookies never leak to logs.
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    suspend fun extract(
        rawUrl: String,
        optionalCookie: String? = null
    ): FbProfileResponse = withContext(Dispatchers.IO) {
        val normalizedUrl = FbInputValidator.normalizeProfileUrl(rawUrl)
            ?: return@withContext err(FbErrorReason.INVALID_URL)
        val cleanCookie = sanitizeCookieHeader(optionalCookie)

        var name: String? = null
        var username: String? = null
        var userId: String? = null
        var canonicalUrl: String = normalizedUrl
        var bio: String? = null
        var category: String? = null
        var gender: String? = null
        var followers: String? = null
        var likes: String? = null
        var following: String? = null
        var talkingAbout: String? = null
        var birthday: String? = null
        var religion: String? = null
        var politicalViews: String? = null
        val languages = linkedSetOf<String>()
        var quotes: String? = null
        val otherNames = linkedSetOf<String>()
        var music: String? = null
        var movies: String? = null
        var tvShows: String? = null
        var books: String? = null
        var sports: String? = null
        var games: String? = null
        val work = mutableListOf<FbWorkItem>()
        val education = mutableListOf<FbEducationItem>()
        var currentCity: String? = null
        var hometown: String? = null
        var address: String? = null
        var relationshipStatus: String? = null
        var website: String? = null
        var email: String? = null
        var phone: String? = null
        var joinedDate: String? = null
        var verified = false
        val extraPublicInfo = linkedSetOf<String>()
        val profilePicFbids = linkedSetOf<String>()
        var ogAvatar: String? = null
        var hdProfilePic: String? = null
        var hdCoverPhoto: String? = null

        // Deduplicated map: assetKey -> best (highest resolution) photo URL
        val bestPhotosByAsset = LinkedHashMap<String, PhotoCandidate>()

        fun addPhotoCandidate(url: String?, declaredWidth: Int = 0) {
            val cleaned = cleanFbUrl(url) ?: return
            if (!isValidPhotoUrl(cleaned) || isTinyOrAssetUrl(cleaned)) return
            val assetKey = extractPhotoAssetKey(cleaned)
            val score = declaredWidth.takeIf { it > 0 } ?: estimateResolutionScore(cleaned)
            val existing = bestPhotosByAsset[assetKey]
            if (existing == null || score > existing.score) {
                bestPhotosByAsset[assetKey] = PhotoCandidate(cleaned, score)
            }
        }

        fun absorbRelayAbout(html: String) {
            if (category.isNullOrBlank()) {
                extractJsonString(html, listOf("category_name", "category"))
                    ?.takeIf { it.length in 2..60 && !it.equals("Profile", true) }
                    ?.let { category = it }
            }
            extractBestBioFromJson(html)?.let { jsonBio ->
                if (bio.isNullOrBlank() || (jsonBio.length > (bio?.length ?: 0) && jsonBio.length < 400)) {
                    bio = jsonBio
                }
            }
            // Extract intro / directory About strings embedded in Relay JSON
            if (currentCity.isNullOrBlank()) {
                extractCityFromJson(html, "current_city")?.let { currentCity = it }
                extractIntroMatch(html, Regex("""Lives in\s+([A-Za-z0-9 ,.'-]{2,60})""", RegexOption.IGNORE_CASE))
                    ?.let { currentCity = it }
            }
            if (hometown.isNullOrBlank()) {
                extractCityFromJson(html, "hometown")?.let { hometown = it }
                extractIntroMatch(html, Regex("""From\s+([A-Za-z0-9 ,.'-]{2,60})""", RegexOption.IGNORE_CASE))
                    ?.let { hometown = it }
            }
            if (relationshipStatus.isNullOrBlank()) {
                extractIntroMatch(
                    html,
                    Regex("""\b(Single|In a relationship|Engaged|Married|It's complicated|In an open relationship|Widowed|Separated|Divorced)\b""", RegexOption.IGNORE_CASE)
                )?.let { status ->
                    // Only accept when near relationship context
                    if (html.contains("relationship", ignoreCase = true)) {
                        relationshipStatus = status
                    }
                }
            }
            if (work.isEmpty()) {
                Regex("""(?:Works at|Worked at|Founder at|CEO at|Owner at)\s+([A-Za-z0-9 &.,'-]{2,70})""", RegexOption.IGNORE_CASE)
                    .findAll(html).take(3).forEach { m ->
                        val emp = normalizeSpaces(m.groupValues[1]).trimEnd('.', ',', '"', '\\')
                        if (emp.length in 2..70 && work.none { it.employer.equals(emp, true) }) {
                            work.add(FbWorkItem(employer = emp))
                        }
                    }
            }
            if (education.isEmpty()) {
                Regex("""(?:Studied\s+[^"<]{2,40}\s+at|Studies at|Went to)\s+([A-Za-z0-9 &.,'-]{2,80})""", RegexOption.IGNORE_CASE)
                    .findAll(html).take(3).forEach { m ->
                        val school = normalizeSpaces(m.groupValues[1]).trimEnd('.', ',', '"', '\\')
                        if (school.length in 2..80 && education.none { it.school.equals(school, true) }) {
                            education.add(FbEducationItem(school = school))
                        }
                    }
            }
            if (website.isNullOrBlank()) {
                Regex(""""external_url"\s*:\s*"(https?:[^"]{5,160})"""").find(html)
                    ?.groupValues?.getOrNull(1)?.let(::cleanFbUrl)
                    ?.takeIf { !it.contains("facebook.com") && !it.contains("fbcdn.net") }
                    ?.let { website = it }
            }
            if (!verified) {
                if (Regex(""""(?:is_verified|is_verified_badge_enabled|show_verified_badge)"\s*:\s*true""").containsMatchIn(html)) {
                    verified = true
                }
            }
            if (joinedDate.isNullOrBlank()) {
                Regex("""\bJoined\s+([A-Z][a-z]+\s+\d{4})\b""").find(html)
                    ?.groupValues?.getOrNull(1)
                    ?.let { joinedDate = it }
            }
            extractProfilePhotoFbids(html).forEach { profilePicFbids.add(it) }

            // Parse Relay timeline_context_items / profile_tile_items / intro_card_items
            parseRelayContextItems(html).forEach { item ->
                val cleaned = normalizeSpaces(item).trim()
                if (cleaned.length !in 3..120) return@forEach
                val lower = cleaned.lowercase(Locale.US)
                when {
                    lower.startsWith("lives in ") -> {
                        if (currentCity.isNullOrBlank()) currentCity = cleaned.substring(9).trim()
                    }
                    lower.startsWith("from ") -> {
                        if (hometown.isNullOrBlank()) hometown = cleaned.substring(5).trim()
                    }
                    lower.startsWith("joined ") -> {
                        if (joinedDate.isNullOrBlank()) joinedDate = cleaned.substring(7).trim()
                    }
                    lower.startsWith("followed by ") -> {
                        if (followers.isNullOrBlank()) {
                            Regex("""Followed by\s+([0-9,.]+[KMBkmb]?)""", RegexOption.IGNORE_CASE)
                                .find(cleaned)?.groupValues?.getOrNull(1)?.let { followers = it }
                        }
                    }
                    lower.startsWith("works at ") || lower.startsWith("worked at ") -> {
                        val emp = cleaned.substringAfter(" at ").trim()
                        if (emp.length in 2..80 && work.none { it.employer.equals(emp, true) }) {
                            work.add(FbWorkItem(employer = emp))
                        }
                    }
                    lower.startsWith("studies at ") || lower.startsWith("went to ") -> {
                        val school = cleaned.replace(Regex("^(?:studies at|went to)\\s+", RegexOption.IGNORE_CASE), "").trim()
                        if (school.length in 2..80 && education.none { it.school.equals(school, true) }) {
                            education.add(FbEducationItem(school = school))
                        }
                    }
                    lower.startsWith("studied ") && lower.contains(" at ") -> {
                        val school = cleaned.substringAfter(" at ").trim()
                        if (school.length in 2..80 && education.none { it.school.equals(school, true) }) {
                            education.add(FbEducationItem(school = school))
                        }
                    }
                    lower in setOf(
                        "single", "in a relationship", "engaged", "married",
                        "it's complicated", "in an open relationship", "widowed",
                        "separated", "divorced"
                    ) -> {
                        if (relationshipStatus.isNullOrBlank()) relationshipStatus = cleaned
                    }
                    !isNoisyContextText(lower) -> {
                        if (extraPublicInfo.size < 12) extraPublicInfo.add(cleaned)
                    }
                }
            }
        }

        var sawLoginWall = false
        var saw404 = false
        var saw429 = false
        var networkFailed = false
        var timedOut = false

        // ── Source 1: OpenGraph (`facebookexternalhit/1.1`) ───────────────────
        val ogResp = safeGet(normalizedUrl, CRAWLER_UA, cookie = null, isDocument = true)
        when (ogResp.code) {
            404 -> saw404 = true
            429 -> saw429 = true
            -1 -> timedOut = true
            -2 -> networkFailed = true
            in 200..299 -> {
                val html = ogResp.body
                if (ogResp.finalUrl.contains("/login", ignoreCase = true) && !html.contains("og:title", ignoreCase = true)) {
                    sawLoginWall = true
                }
                val ogTitle = (extractMetaContent(html, "og:title") ?: extractMetaContent(html, "twitter:title"))
                    ?.let(::decodeEntities)?.let(::normalizeSpaces)
                val ogDesc = (extractMetaContent(html, "og:description") ?: extractMetaContent(html, "twitter:description"))
                    ?.let(::decodeEntities)
                val ogImg = (extractMetaContent(html, "og:image") ?: extractMetaContent(html, "twitter:image"))
                    ?.let(::cleanFbUrl)?.takeIf { isValidPhotoUrl(it) && !isSilhouetteUrl(it) }
                val ogUrl = extractMetaContent(html, "og:url")?.let(::cleanFbUrl)
                    ?.takeIf { FbInputValidator.isSafeDisplayUrl(it) }

                if (!ogUrl.isNullOrBlank()) canonicalUrl = ogUrl

                ogTitle
                    ?.replace(Regex("\\s*\\|\\s*Facebook\\s*$", RegexOption.IGNORE_CASE), "")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() && !isGenericFbTitle(it) }
                    ?.let { name = it }

                if (!ogDesc.isNullOrBlank()) {
                    val parsedDesc = parseOgDescription(ogDesc, name)
                    if (followers == null) followers = parsedDesc.followers
                    if (likes == null) likes = parsedDesc.likes
                    if (following == null) following = parsedDesc.following
                    if (talkingAbout == null) talkingAbout = parsedDesc.talkingAbout
                    if (bio == null && !parsedDesc.bio.isNullOrBlank()) bio = parsedDesc.bio
                }

                if (!ogImg.isNullOrBlank()) ogAvatar = ogImg

                extractUserId(html, canonicalUrl)?.let { userId = it }
                extractUsername(canonicalUrl)?.let { username = it }
            }
        }

        // ── Source 2: Desktop WWW Profile HTML + Embedded Relay JSON ──────────
        val wwwResp = safeGet(normalizedUrl, DESKTOP_UA, cookie = cleanCookie, isDocument = true)
        if (wwwResp.code in 200..299 && wwwResp.body.isNotBlank()) {
            val html = wwwResp.body
            if (userId == null) extractUserId(html, wwwResp.finalUrl)?.let { userId = it }
            if (username == null) extractUsername(wwwResp.finalUrl)?.let { username = it }

            extractJsonLd(html)?.let { ld ->
                if (name.isNullOrBlank()) ld.name?.let { name = it }
                if (bio.isNullOrBlank()) ld.description?.let { bio = it }
                if (hdProfilePic.isNullOrBlank()) ld.image?.let { hdProfilePic = it }
            }

            extractHdProfilePic(html)?.let { hdProfilePic = preferBetterImage(hdProfilePic, it) }
            extractHdCoverPhoto(html)?.let { hdCoverPhoto = preferBetterImage(hdCoverPhoto, it) }
            absorbRelayAbout(html)
            extractContentPhotos(html).forEach { addPhotoCandidate(it.url, it.score) }
        } else if (wwwResp.code == 404 && name == null) {
            saw404 = true
        }

        // Build canonical tab URLs using username or numeric ID
        val wwwBase = when {
            !userId.isNullOrBlank() -> "https://www.facebook.com/profile.php?id=$userId"
            !username.isNullOrBlank() -> "https://www.facebook.com/$username"
            else -> canonicalUrl
        }
        fun wwwTabUrl(sk: String, slug: String): String =
            if (wwwBase.contains("profile.php")) "$wwwBase&sk=$sk" else "${wwwBase.trimEnd('/')}/$slug"

        // ── Source 3: Desktop WWW photos & About sub-tabs ──────────────────────
        val photoTabUrls = listOf(
            wwwTabUrl("photos_by", "photos_by"),
            wwwTabUrl("photos", "photos"),
            wwwTabUrl("photos_all", "photos_all"),
            wwwTabUrl("photos_of", "photos_of")
        )
        val aboutTabUrls = listOf(
            wwwTabUrl("about", "about"),
            wwwTabUrl("about_overview", "about_overview"),
            wwwTabUrl("about_work_and_education", "about_work_and_education"),
            wwwTabUrl("about_places", "about_places"),
            wwwTabUrl("about_contact_and_basic_info", "about_contact_and_basic_info"),
            wwwTabUrl("about_details", "about_details")
        )

        var photoLoginWallHit = false
        for (tabUrl in photoTabUrls) {
            if (photoLoginWallHit && cleanCookie == null) break
            if (tabUrl.contains("photos_all") && bestPhotosByAsset.size >= 12) continue
            if (tabUrl.contains("photos_of") && bestPhotosByAsset.size >= 12) continue
            val tabResp = safeGet(tabUrl, DESKTOP_UA, cookie = cleanCookie, isDocument = true)
            if (tabResp.code in 200..299 && tabResp.body.isNotBlank() && !isLoginPage(tabResp.body)) {
                val html = tabResp.body
                if (userId == null) extractUserId(html, tabResp.finalUrl)?.let { userId = it }
                if (hdProfilePic.isNullOrBlank() || !hdProfilePic!!.contains("fbcdn.net")) {
                    extractHdProfilePic(html)?.let { hdProfilePic = preferBetterImage(hdProfilePic, it) }
                }
                if (hdCoverPhoto.isNullOrBlank() || !hdCoverPhoto!!.contains("fbcdn.net")) {
                    extractHdCoverPhoto(html)?.let { hdCoverPhoto = preferBetterImage(hdCoverPhoto, it) }
                }
                extractProfilePhotoFbids(html).forEach { profilePicFbids.add(it) }
                extractContentPhotos(html).forEach { addPhotoCandidate(it.url, it.score) }
            } else if (isLoginPage(tabResp.body)) {
                photoLoginWallHit = true
            }
        }

        var aboutLoginWallHit = false
        for (tabUrl in aboutTabUrls) {
            if (aboutLoginWallHit && cleanCookie == null) break
            val tabResp = safeGet(tabUrl, DESKTOP_UA, cookie = cleanCookie, isDocument = true)
            if (tabResp.code in 200..299 && tabResp.body.isNotBlank() && !isLoginPage(tabResp.body)) {
                val html = tabResp.body
                if (userId == null) extractUserId(html, tabResp.finalUrl)?.let { userId = it }
                absorbRelayAbout(html)
                if (hdProfilePic.isNullOrBlank() || !hdProfilePic!!.contains("fbcdn.net")) {
                    extractHdProfilePic(html)?.let { hdProfilePic = preferBetterImage(hdProfilePic, it) }
                }
                if (hdCoverPhoto.isNullOrBlank() || !hdCoverPhoto!!.contains("fbcdn.net")) {
                    extractHdCoverPhoto(html)?.let { hdCoverPhoto = preferBetterImage(hdCoverPhoto, it) }
                }
            } else if (isLoginPage(tabResp.body)) {
                aboutLoginWallHit = true
            }
        }

        // ── Source 4: mbasic About & Public Photos (legacy HTML table fallback) ─
        val mbasicBaseUrl = when {
            !userId.isNullOrBlank() -> "https://mbasic.facebook.com/profile.php?id=$userId"
            !username.isNullOrBlank() -> "https://mbasic.facebook.com/$username"
            else -> normalizedUrl.replace("://www.facebook.com", "://mbasic.facebook.com")
        }
        val mbasicAboutUrl = if (mbasicBaseUrl.contains("profile.php")) {
            "$mbasicBaseUrl&v=info"
        } else {
            "${mbasicBaseUrl.trimEnd('/')}/about"
        }

        val mbasicResp = safeGet(mbasicAboutUrl, MOBILE_UA, cookie = cleanCookie, isDocument = true)
        if (mbasicResp.code in 200..299 && mbasicResp.body.isNotBlank() && !isLoginPage(mbasicResp.body)) {
            val mHtml = mbasicResp.body
            if (userId == null) extractUserId(mHtml, mbasicResp.finalUrl)?.let { userId = it }
            if (name.isNullOrBlank()) {
                extractHtmlTitle(mHtml)
                    ?.replace(Regex("\\s*\\|\\s*Facebook\\s*$", RegexOption.IGNORE_CASE), "")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() && !isGenericFbTitle(it) }
                    ?.let { name = it }
            }
            val parsedAbout = parseMbasicAbout(mHtml)
            if (gender == null) gender = parsedAbout.gender
            if (birthday == null) birthday = parsedAbout.birthday
            if (religion == null) religion = parsedAbout.religion
            if (politicalViews == null) politicalViews = parsedAbout.politicalViews
            languages.addAll(parsedAbout.languages)
            if (quotes == null) quotes = parsedAbout.quotes
            otherNames.addAll(parsedAbout.otherNames)
            if (music == null) music = parsedAbout.music
            if (movies == null) movies = parsedAbout.movies
            if (tvShows == null) tvShows = parsedAbout.tvShows
            if (books == null) books = parsedAbout.books
            if (sports == null) sports = parsedAbout.sports
            if (games == null) games = parsedAbout.games
            if (work.isEmpty()) work.addAll(parsedAbout.work)
            if (education.isEmpty()) education.addAll(parsedAbout.education)
            if (currentCity == null) currentCity = parsedAbout.currentCity
            if (hometown == null) hometown = parsedAbout.hometown
            if (address == null) address = parsedAbout.address
            if (relationshipStatus == null) relationshipStatus = parsedAbout.relationshipStatus
            if (website == null) website = parsedAbout.website
            if (email == null) email = parsedAbout.email
            if (phone == null) phone = parsedAbout.phone

            extractMbasicAvatar(mHtml)?.let { hdProfilePic = preferBetterImage(hdProfilePic, it) }
            extractMbasicCover(mHtml)?.let { hdCoverPhoto = preferBetterImage(hdCoverPhoto, it) }
            extractContentPhotos(mHtml).forEach { addPhotoCandidate(it.url, it.score) }
        }

        // ── Source 5: mbasic public photos tab + `photo.php?fbid=` resolution ─
        if (bestPhotosByAsset.size < 10) {
            val mbasicPhotosUrl = if (mbasicBaseUrl.contains("profile.php")) {
                "$mbasicBaseUrl&v=photos"
            } else {
                "${mbasicBaseUrl.trimEnd('/')}/photos"
            }
            val photosResp = safeGet(mbasicPhotosUrl, MOBILE_UA, cookie = cleanCookie, isDocument = true)
            if (photosResp.code in 200..299 && photosResp.body.isNotBlank() && !isLoginPage(photosResp.body)) {
                val pHtml = photosResp.body
                extractMbasicCover(pHtml)?.let { hdCoverPhoto = preferBetterImage(hdCoverPhoto, it) }
                extractContentPhotos(pHtml).forEach { addPhotoCandidate(it.url, it.score) }

                // If embedded thumbnails were empty, resolve individual photo pages for HD URLs
                if (bestPhotosByAsset.size < 6) {
                    val photoPageLinks = extractPhotoPageLinks(pHtml).take(12)
                    for (fbidUrl in photoPageLinks) {
                        val pr = safeGet(fbidUrl, MOBILE_UA, cookie = cleanCookie, isDocument = true)
                        if (pr.code in 200..299 && pr.body.isNotBlank() && !isLoginPage(pr.body)) {
                            extractContentPhotos(pr.body)
                                .maxByOrNull { it.score }
                                ?.let { addPhotoCandidate(it.url, it.score) }
                        }
                    }
                }
            }
        }

        // ── Source 6: Mobile `m.facebook.com` fallback ────────────────────────
        if (hdProfilePic.isNullOrBlank() || hdCoverPhoto.isNullOrBlank() || bestPhotosByAsset.isEmpty()) {
            val mobileUrl = normalizedUrl.replace("://www.facebook.com", "://m.facebook.com")
            val mResp = safeGet(mobileUrl, MOBILE_UA, cookie = cleanCookie, isDocument = true)
            if (mResp.code in 200..299 && mResp.body.isNotBlank() && !isLoginPage(mResp.body)) {
                val mHtml = mResp.body
                if (name.isNullOrBlank()) {
                    extractMetaContent(mHtml, "og:title")
                        ?.let(::decodeEntities)
                        ?.replace(Regex("\\s*\\|\\s*Facebook\\s*$", RegexOption.IGNORE_CASE), "")
                        ?.trim()
                        ?.takeIf { it.isNotBlank() && !isGenericFbTitle(it) }
                        ?.let { name = it }
                }
                extractHdProfilePic(mHtml)?.let { hdProfilePic = preferBetterImage(hdProfilePic, it) }
                extractHdCoverPhoto(mHtml)?.let { hdCoverPhoto = preferBetterImage(hdCoverPhoto, it) }
                extractContentPhotos(mHtml).forEach { addPhotoCandidate(it.url, it.score) }
            }
        }

        // ── Source 7: HD Profile Picture upgrade (Graph public & fbid page) ──
        if (!userId.isNullOrBlank()) {
            fetchGraphPublicPicture(userId!!)?.let { graphPic ->
                hdProfilePic = preferBetterImage(hdProfilePic, graphPic)
            }
        }
        for (fbid in profilePicFbids.take(2)) {
            val pr = safeGet("https://www.facebook.com/photo/?fbid=$fbid", DESKTOP_UA, cookie = cleanCookie, isDocument = true)
            if (pr.code in 200..299 && pr.body.isNotBlank() && !isLoginPage(pr.body)) {
                extractContentPhotos(pr.body)
                    .filterNot { isSilhouetteUrl(it.url) }
                    .maxByOrNull { it.score }
                    ?.let { hdProfilePic = preferBetterImage(hdProfilePic, it.url) }
            }
        }

        val finalProfilePic = hdProfilePic?.takeIf { isValidPhotoUrl(it) && !isSilhouetteUrl(it) }
            ?: ogAvatar?.takeIf { isValidPhotoUrl(it) && !isSilhouetteUrl(it) }
        val finalCoverPhoto = hdCoverPhoto?.takeIf { isValidPhotoUrl(it) && !isSilhouetteUrl(it) }

        val avatarKey = finalProfilePic?.let(::extractPhotoAssetKey)
        val coverKey = finalCoverPhoto?.let(::extractPhotoAssetKey)
        val photoList = bestPhotosByAsset
            .filterKeys { k -> k != avatarKey && k != coverKey }
            .values
            .map { it.url }

        if (name.isNullOrBlank() && finalProfilePic.isNullOrBlank() && userId.isNullOrBlank()) {
            return@withContext when {
                saw404 -> err(FbErrorReason.NOT_FOUND)
                saw429 -> err(FbErrorReason.RATE_LIMITED)
                sawLoginWall && cleanCookie != null -> err(FbErrorReason.COOKIE_INVALID)
                sawLoginWall -> err(FbErrorReason.LOGIN_REQUIRED)
                timedOut -> err(FbErrorReason.TIMEOUT)
                networkFailed -> err(FbErrorReason.NETWORK_ERROR)
                else -> err(FbErrorReason.LOGIN_REQUIRED)
            }
        }

        // Exact photo rule: >10 -> Latest 5 + First (Oldest) 5; <=10 -> All
        val totalFound = photoList.size
        val latest5 = if (totalFound > 10) photoList.take(5) else emptyList()
        val first5 = if (totalFound > 10) photoList.takeLast(5) else emptyList()
        val selected = if (totalFound <= 10) photoList else emptyList()

        val favorites = FbFavorites(
            music = music,
            movies = movies,
            tvShows = tvShows,
            books = books,
            sports = sports,
            games = games
        )

        val data = FbProfileData(
            name = name,
            username = username,
            userId = userId,
            profileUrl = canonicalUrl,
            bio = bio,
            category = category,
            gender = gender,
            followers = followers,
            likes = likes,
            following = following,
            talkingAbout = talkingAbout,
            birthday = birthday,
            religion = religion,
            politicalViews = politicalViews,
            languages = languages.toList(),
            quotes = quotes,
            otherNames = otherNames.toList(),
            favorites = favorites,
            work = work,
            education = education,
            currentCity = currentCity,
            hometown = hometown,
            address = address,
            relationshipStatus = relationshipStatus,
            website = website,
            email = email,
            phone = phone,
            joinedDate = joinedDate,
            verified = verified,
            extraPublicInfo = extraPublicInfo.toList(),
            profilePic = finalProfilePic,
            coverPhoto = finalCoverPhoto,
            totalUploadedFound = totalFound,
            latest5Uploaded = latest5,
            first5Uploaded = first5,
            selectedUploadedPhotos = selected
        )

        val restricted = buildList {
            if (bio.isNullOrBlank()) add("bio")
            if (gender.isNullOrBlank()) add("gender")
            if (birthday.isNullOrBlank()) add("birthday")
            if (religion.isNullOrBlank()) add("religion")
            if (politicalViews.isNullOrBlank()) add("political_views")
            if (languages.isEmpty()) add("languages")
            if (quotes.isNullOrBlank()) add("quotes")
            if (otherNames.isEmpty()) add("other_names")
            if (favorites.nonNullEntries().isEmpty()) add("favorites")
            if (work.isEmpty()) add("work")
            if (education.isEmpty()) add("education")
            if (currentCity.isNullOrBlank()) add("current_city")
            if (hometown.isNullOrBlank()) add("hometown")
            if (address.isNullOrBlank()) add("address")
            if (relationshipStatus.isNullOrBlank()) add("relationship_status")
            if (website.isNullOrBlank()) add("website")
            if (email.isNullOrBlank()) add("email")
            if (phone.isNullOrBlank()) add("phone")
            if (finalCoverPhoto.isNullOrBlank()) add("cover_photo")
            if (totalFound == 0) add("uploaded_photos")
        }

        val accountType = if (data.aboutNullRatio() <= 0.60f || (data.name != null && finalCoverPhoto != null && totalFound > 0)) {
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
                usedCookie = cleanCookie != null,
                cached = false,
                source = "direct_multi_source"
            )
        )
    }

    /**
     * Merges missing fields/images from a direct extraction into a backend response so the UI
     * always displays the highest available quality photos and richest public details.
     */
    fun mergePreferRicher(primary: FbProfileResponse, secondary: FbProfileResponse): FbProfileResponse {
        val p = primary.data ?: return secondary
        val s = secondary.data ?: return primary
        val useSecondaryPhotos = p.totalUploadedFound == 0 && s.totalUploadedFound > 0
        val mergedPhotosCount = if (useSecondaryPhotos) s.totalUploadedFound else maxOf(p.totalUploadedFound, s.totalUploadedFound)

        val merged = p.copy(
            name = p.name ?: s.name,
            username = p.username ?: s.username,
            userId = p.userId ?: s.userId,
            bio = p.bio ?: s.bio,
            category = p.category ?: s.category,
            gender = p.gender ?: s.gender,
            followers = p.followers ?: s.followers,
            likes = p.likes ?: s.likes,
            following = p.following ?: s.following,
            talkingAbout = p.talkingAbout ?: s.talkingAbout,
            birthday = p.birthday ?: s.birthday,
            religion = p.religion ?: s.religion,
            politicalViews = p.politicalViews ?: s.politicalViews,
            languages = p.languages.ifEmpty { s.languages },
            quotes = p.quotes ?: s.quotes,
            otherNames = p.otherNames.ifEmpty { s.otherNames },
            favorites = FbFavorites(
                music = p.favorites.music ?: s.favorites.music,
                movies = p.favorites.movies ?: s.favorites.movies,
                tvShows = p.favorites.tvShows ?: s.favorites.tvShows,
                books = p.favorites.books ?: s.favorites.books,
                sports = p.favorites.sports ?: s.favorites.sports,
                games = p.favorites.games ?: s.favorites.games
            ),
            work = p.work.ifEmpty { s.work },
            education = p.education.ifEmpty { s.education },
            currentCity = p.currentCity ?: s.currentCity,
            hometown = p.hometown ?: s.hometown,
            address = p.address ?: s.address,
            relationshipStatus = p.relationshipStatus ?: s.relationshipStatus,
            website = p.website ?: s.website,
            email = p.email ?: s.email,
            phone = p.phone ?: s.phone,
            joinedDate = p.joinedDate ?: s.joinedDate,
            verified = p.verified || s.verified,
            extraPublicInfo = (p.extraPublicInfo + s.extraPublicInfo).distinct().take(12),
            profilePic = preferBetterImage(p.profilePic, s.profilePic),
            coverPhoto = preferBetterImage(p.coverPhoto, s.coverPhoto),
            totalUploadedFound = mergedPhotosCount,
            latest5Uploaded = if (useSecondaryPhotos) s.latest5Uploaded else p.latest5Uploaded,
            first5Uploaded = if (useSecondaryPhotos) s.first5Uploaded else p.first5Uploaded,
            selectedUploadedPhotos = if (useSecondaryPhotos) s.selectedUploadedPhotos else p.selectedUploadedPhotos
        )

        val stillRestricted = primary.restrictedFields.filterNot { field ->
            when (field) {
                "cover_photo" -> !merged.coverPhoto.isNullOrBlank()
                "uploaded_photos" -> merged.totalUploadedFound > 0
                "bio" -> !merged.bio.isNullOrBlank()
                "work" -> merged.work.isNotEmpty()
                "education" -> merged.education.isNotEmpty()
                "current_city" -> !merged.currentCity.isNullOrBlank()
                "hometown" -> !merged.hometown.isNullOrBlank()
                "birthday" -> !merged.birthday.isNullOrBlank()
                "gender" -> !merged.gender.isNullOrBlank()
                else -> false
            }
        }
        return primary.copy(
            data = merged,
            restrictedFields = stillRestricted,
            accountType = if (merged.aboutNullRatio() <= 0.60f || (!merged.coverPhoto.isNullOrBlank() && merged.totalUploadedFound > 0)) {
                FbAccountType.PUBLIC
            } else primary.accountType
        )
    }

    private fun sanitizeCookieHeader(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val pairs = trimmed.split(';', '\n', '\r')
            .map { it.trim() }
            .filter { part ->
                val idx = part.indexOf('=')
                if (idx <= 0 || idx >= part.length - 1) return@filter false
                val key = part.substring(0, idx).trim()
                key.matches(Regex("[A-Za-z0-9_.-]+"))
            }
        return pairs.takeIf { it.isNotEmpty() }?.joinToString("; ")
    }

    private data class PhotoCandidate(val url: String, val score: Int)

    private fun preferBetterImage(current: String?, candidate: String?): String? {
        if (candidate.isNullOrBlank() || !isValidPhotoUrl(candidate)) return current
        if (current.isNullOrBlank() || !isValidPhotoUrl(current)) return candidate
        val curScore = estimateResolutionScore(current)
        val candScore = estimateResolutionScore(candidate)
        return if (candScore > curScore) candidate else current
    }

    private fun estimateResolutionScore(url: String): Int {
        var score = 100
        if (url.contains("fbcdn.net", ignoreCase = true)) score += 500
        if (url.contains("lookaside.fbsbx.com", ignoreCase = true)) score -= 200
        val dimMatch = Regex("[sp](\\d{2,4})x(\\d{2,4})").find(url)
        if (dimMatch != null) {
            val w = dimMatch.groupValues[1].toIntOrNull() ?: 0
            val h = dimMatch.groupValues[2].toIntOrNull() ?: 0
            score += maxOf(w, h)
        } else if (url.contains("scontent", ignoreCase = true) && !url.contains("dst-jpg_p")) {
            // Original uncropped scontent URLs with no sWxH cap are usually full HD
            score += 1200
        }
        return score
    }

    private fun extractPhotoAssetKey(url: String): String {
        val filename = Regex("""/(\d{5,}_\d{5,}_\d+[^/?&]*)""").find(url)?.groupValues?.getOrNull(1)
        if (!filename.isNullOrBlank()) return filename
        val mediaId = Regex("""[?&]media_id=(\d+)""").find(url)?.groupValues?.getOrNull(1)
        if (!mediaId.isNullOrBlank()) return "media:$mediaId"
        return url.substringBefore('?')
    }

    private data class RawHttp(val code: Int, val finalUrl: String, val body: String)

    private fun safeGet(
        url: String,
        userAgent: String,
        cookie: String?,
        isDocument: Boolean
    ): RawHttp {
        val host = runCatching { URI(url).host?.lowercase(Locale.US) }.getOrNull() ?: return RawHttp(-2, url, "")
        if (host !in allowedFbHosts) return RawHttp(-2, url, "")
        val reqBuilder = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", userAgent)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
        if (isDocument && !userAgent.startsWith("facebookexternalhit")) {
            reqBuilder
                .header("Sec-Fetch-Dest", "document")
                .header("Sec-Fetch-Mode", "navigate")
                .header("Sec-Fetch-Site", "none")
                .header("Sec-Fetch-User", "?1")
                .header("Upgrade-Insecure-Requests", "1")
                .header("Cache-Control", "max-age=0")
        }
        if (!cookie.isNullOrBlank()) {
            reqBuilder.header("Cookie", cookie)
        }
        return try {
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                RawHttp(resp.code, resp.request.url.toString(), resp.body?.string().orEmpty())
            }
        } catch (_: SocketTimeoutException) {
            RawHttp(-1, url, "")
        } catch (_: IOException) {
            RawHttp(-2, url, "")
        }
    }

    private data class ParsedOgDesc(
        val followers: String? = null,
        val likes: String? = null,
        val following: String? = null,
        val talkingAbout: String? = null,
        val bio: String? = null
    )

    private fun parseOgDescription(raw: String, profileName: String?): ParsedOgDesc {
        val singleSpaced = normalizeSpaces(raw)
        val followers = Regex("([0-9,.]+[KMBkmb]?)\\s+followers", RegexOption.IGNORE_CASE)
            .find(singleSpaced)?.groupValues?.getOrNull(1)
        val likes = Regex("([0-9,.]+[KMBkmb]?)\\s+likes", RegexOption.IGNORE_CASE)
            .find(singleSpaced)?.groupValues?.getOrNull(1)
        val following = Regex("([0-9,.]+[KMBkmb]?)\\s+following", RegexOption.IGNORE_CASE)
            .find(singleSpaced)?.groupValues?.getOrNull(1)
        val talking = Regex("([0-9,.]+[KMBkmb]?)\\s+talking\\s+about\\s+this", RegexOption.IGNORE_CASE)
            .find(singleSpaced)?.groupValues?.getOrNull(1)

        var cleaned = singleSpaced
        if (!profileName.isNullOrBlank() && cleaned.startsWith(profileName, ignoreCase = true)) {
            cleaned = cleaned.substring(profileName.length).trimStart('.', ' ', '·', '•', '-', ':')
        }
        cleaned = cleaned.replace(
            Regex("^(?:[0-9,.]+[KMBkmb]?\\s+(?:likes|followers|following|talking\\s+about\\s+this|were\\s+here)\\s*[·•.,|]?\\s*)+", RegexOption.IGNORE_CASE),
            ""
        ).trim().trimStart('.', '·', '•', '-', ':').trim()

        val finalBio = cleaned.takeIf {
            it.isNotBlank() &&
                !it.startsWith("See posts, photos and more on Facebook", ignoreCase = true) &&
                !it.startsWith("Log into Facebook", ignoreCase = true) &&
                !it.startsWith("Join Facebook to connect", ignoreCase = true)
        }
        return ParsedOgDesc(followers, likes, following, talking, finalBio)
    }

    private data class JsonLdInfo(val name: String?, val description: String?, val image: String?)

    private fun extractJsonLd(html: String): JsonLdInfo? {
        val m = Regex(
            """<script[^>]+type=["']application/ld\+json["'][^>]*>(.*?)</script>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        ).find(html) ?: return null
        return runCatching {
            val obj = JSONObject(m.groupValues[1].trim())
            val nm = obj.optString("name").takeIf { it.isNotBlank() && !isGenericFbTitle(it) }
            val desc = obj.optString("description").let(::normalizeSpaces).takeIf { it.isNotBlank() }
            val img = obj.optString("image").let(::cleanFbUrl)?.takeIf(::isValidPhotoUrl)
            JsonLdInfo(nm, desc, img)
        }.getOrNull()
    }

    /**
     * Handles nested Relay JSON objects like:
     * `"profilePicLarge":{"uri":"..."}`, `"profile_picture":{"image":{"uri":"..."}}`, etc.
     */
    private fun extractHdProfilePic(html: String): String? {
        var best: String? = null
        val anchorRegex = Regex(""""(?:profilePicLarge|profilePicMedium|profile_picture|profile_pic_for_header|profile_pic)"\s*:""")
        anchorRegex.findAll(html).take(12).forEach { match ->
            val windowEnd = minOf(html.length, match.range.last + 700)
            val window = html.substring(match.range.last, windowEnd)
            val uriMatch = Regex(""""(?:uri|url|source)"\s*:\s*"(https:(?:\\/|/)[^"]+)"""").find(window)
            val url = uriMatch?.groupValues?.getOrNull(1)?.let(::cleanFbUrl)
            if (isValidPhotoUrl(url) && !isTinyOrAssetUrl(url!!)) {
                best = preferBetterImage(best, url)
            }
        }
        return best
    }

    /**
     * Handles nested Relay JSON objects like:
     * `"cover_photo":{"photo":{"image":{"uri":"..."}}}`, `"focused_cover_photo":{...}`, `"coverPhoto":{...}`
     */
    private fun extractHdCoverPhoto(html: String): String? {
        var best: String? = null
        val anchorRegex = Regex(""""(?:cover_photo|focused_cover_photo|coverPhoto|profile_cover_photo)"\s*:\s*\{""")
        anchorRegex.findAll(html).take(12).forEach { match ->
            val windowEnd = minOf(html.length, match.range.last + 1400)
            val window = html.substring(match.range.last, windowEnd)
            Regex(""""(?:uri|url|source)"\s*:\s*"(https:(?:\\/|/)[^"]*scontent[^"]+)"""").findAll(window).forEach { u ->
                val url = cleanFbUrl(u.groupValues[1])
                if (isValidPhotoUrl(url) && !isTinyOrAssetUrl(url!!)) {
                    best = preferBetterImage(best, url)
                }
            }
        }
        return best
    }

    private fun extractMbasicAvatar(html: String): String? {
        val m = Regex("""<img[^>]+src=["'](https://[^"']*(?:fbcdn|fbsbx)[^"']+)["'][^>]+alt=["'][^"']*profile\s*picture[^"']*["']""", RegexOption.IGNORE_CASE).find(html)
            ?: Regex("""<img[^>]+alt=["'][^"']*profile\s*picture[^"']*["'][^>]+src=["'](https://[^"']*(?:fbcdn|fbsbx)[^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
        return m?.groupValues?.getOrNull(1)?.let(::cleanFbUrl)?.takeIf(::isValidPhotoUrl)
    }

    private fun extractMbasicCover(html: String): String? {
        val m = Regex("""<img[^>]+src=["'](https://[^"']*(?:fbcdn|fbsbx)[^"']+)["'][^>]+alt=["'][^"']*cover[^"']*["']""", RegexOption.IGNORE_CASE).find(html)
            ?: Regex("""<img[^>]+alt=["'][^"']*cover[^"']*["'][^>]+src=["'](https://[^"']*(?:fbcdn|fbsbx)[^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
        return m?.groupValues?.getOrNull(1)?.let(::cleanFbUrl)?.takeIf(::isValidPhotoUrl)
    }

    /**
     * Extracts ALL high-res `scontent` image URLs across both JSON-escaped (`https:\/\/`)
     * and raw HTML (`https://`) forms, capturing declared `width` when present.
     */
    private fun extractContentPhotos(html: String): List<PhotoCandidate> {
        val out = mutableListOf<PhotoCandidate>()

        // 1) JSON image objects with explicit width/height: `"image":{"uri":"...","height":...,"width":...}`
        val objRegex = Regex(""""(?:photo_image|viewer_image|high_res_image|image|full_picture)"\s*:\s*\{[^{}]{0,600}?"uri"\s*:\s*"(https:(?:\\/|/)scontent[^"]+)"[^{}]{0,220}?(?:"width"\s*:\s*(\d{2,5}))?""")
        objRegex.findAll(html).forEach { m ->
            val u = cleanFbUrl(m.groupValues[1]) ?: return@forEach
            if (isValidPhotoUrl(u) && !isTinyOrAssetUrl(u)) {
                val w = m.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
                out.add(PhotoCandidate(u, if (w > 0) 500 + w else estimateResolutionScore(u)))
            }
        }

        // 2) Generic JSON `"uri":"https:\/\/scontent..."` or `"uri":"https://scontent..."`
        val uriRegex = Regex(""""(?:uri|url|src|source)"\s*:\s*"(https:(?:\\/|/)scontent[^"]+)"""")
        uriRegex.findAll(html).forEach { m ->
            val u = cleanFbUrl(m.groupValues[1]) ?: return@forEach
            if (isValidPhotoUrl(u) && !isTinyOrAssetUrl(u)) {
                out.add(PhotoCandidate(u, estimateResolutionScore(u)))
            }
        }

        // 3) Raw HTML `<img src="https://scontent...">`
        val imgRegex = Regex("""<img[^>]+src=["'](https://scontent[^"']+)["']""", RegexOption.IGNORE_CASE)
        imgRegex.findAll(html).forEach { m ->
            val u = cleanFbUrl(m.groupValues[1]) ?: return@forEach
            if (isValidPhotoUrl(u) && !isTinyOrAssetUrl(u)) {
                out.add(PhotoCandidate(u, estimateResolutionScore(u)))
            }
        }
        return out
    }

    private fun extractPhotoPageLinks(html: String): List<String> {
        val links = linkedSetOf<String>()
        Regex("""href=["'](/photo\.php\?[^"']*fbid=\d+[^"']*)["']""", RegexOption.IGNORE_CASE).findAll(html).forEach { m ->
            val rel = decodeEntities(m.groupValues[1])
            links.add("https://mbasic.facebook.com$rel")
        }
        Regex("""href=["'](/[A-Za-z0-9._-]+/photos/[^"']+)["']""", RegexOption.IGNORE_CASE).findAll(html).forEach { m ->
            val rel = decodeEntities(m.groupValues[1])
            links.add("https://mbasic.facebook.com$rel")
        }
        return links.toList()
    }

    private fun extractCityFromJson(html: String, key: String): String? {
        val m = Regex(""""$key"\s*:\s*\{[^{}]{0,260}?"name"\s*:\s*"([^"]{2,60})"""").find(html)
        return m?.groupValues?.getOrNull(1)?.let(::decodeJsonString)?.let(::normalizeSpaces)?.takeIf { it.isNotBlank() }
    }

    private fun extractIntroMatch(html: String, regex: Regex): String? =
        regex.find(html)?.groupValues?.getOrNull(1)
            ?.let(::normalizeSpaces)
            ?.trimEnd('.', ',', '"', '\\')
            ?.takeIf { it.length in 2..60 }

    private fun extractBestBioFromJson(html: String): String? {
        val p1 = Regex(""""best_description"\s*:\s*\{\s*"text"\s*:\s*"([^"]{2,400})"""")
        p1.find(html)?.groupValues?.getOrNull(1)?.let(::decodeJsonString)?.let(::normalizeSpaces)?.takeIf { it.isNotBlank() }?.let { return it }
        val p2 = Regex(""""bio_text"\s*:\s*\{\s*"text"\s*:\s*"([^"]{2,400})"""")
        p2.find(html)?.groupValues?.getOrNull(1)?.let(::decodeJsonString)?.let(::normalizeSpaces)?.takeIf { it.isNotBlank() }?.let { return it }
        return null
    }

    private fun extractJsonString(html: String, keys: List<String>): String? {
        for (k in keys) {
            val m = Regex(""""$k"\s*:\s*"([^"]{2,120})"""").find(html)
            if (m != null) return decodeJsonString(m.groupValues[1])?.let(::normalizeSpaces)
        }
        return null
    }

    private fun extractProfilePhotoFbids(html: String): List<String> {
        val ids = linkedSetOf<String>()
        Regex(""""profile_photo"\s*:\s*\{[^{}]{0,220}?"id"\s*:\s*"(\d{5,25})"""").findAll(html).take(3).forEach {
            ids.add(it.groupValues[1])
        }
        Regex(""""profile_pic_fbid"\s*:\s*"(\d{5,25})"""").findAll(html).take(3).forEach {
            ids.add(it.groupValues[1])
        }
        return ids.toList()
    }

    /**
     * Fetches the public Graph picture JSON endpoint for a numeric Facebook user ID.
     * Skips default silhouettes; respects Facebook's server-side lock/privacy rules.
     */
    private fun fetchGraphPublicPicture(userId: String): String? {
        if (!userId.matches(Regex("^\\d{5,22}$"))) return null
        val url = "https://graph.facebook.com/$userId/picture?width=2048&height=2048&redirect=false"
        val req = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", DESKTOP_UA)
            .header("Accept", "application/json")
            .build()
        return try {
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code !in 200..299) return null
                val body = resp.body?.string().orEmpty()
                val data = JSONObject(body).optJSONObject("data") ?: return null
                if (data.optBoolean("is_silhouette", false)) return null
                val picUrl = data.optString("url").takeIf { it.isNotBlank() }?.let(::cleanFbUrl)
                picUrl?.takeIf { isValidPhotoUrl(it) && !isSilhouetteUrl(it) }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseRelayContextItems(html: String): List<String> {
        val items = linkedSetOf<String>()
        val anchorRegex = Regex(""""(?:timeline_context_items|profile_tile_items|intro_card_items)"\s*:\s*""")
        anchorRegex.findAll(html).take(12).forEach { match ->
            val windowEnd = minOf(html.length, match.range.last + 2500)
            val window = html.substring(match.range.last, windowEnd)
            Regex(""""text"\s*:\s*\{\s*"text"\s*:\s*"([^"\\]{2,140}(?:\\.[^"\\]{0,60})*)"""").findAll(window).forEach { m ->
                val decoded = decodeJsonString(m.groupValues[1])?.let(::normalizeSpaces)
                if (!decoded.isNullOrBlank()) items.add(decoded)
            }
        }
        return items.toList()
    }

    private fun isNoisyContextText(lower: String): Boolean {
        if (lower.startsWith("http://") || lower.startsWith("https://")) return true
        val blocked = listOf(
            "see all", "edit ", "add ", "manage ", "learn more", "privacy",
            "report ", "block ", "log in", "sign up", "create new account",
            "forgot password", "more options", "loading", "photos", "videos",
            "friends", "posts", "about", "reels", "mentions", "check-ins",
            "message", "follow", "unfollow", "like", "share", "comment",
            "profile locked", "locked his profile", "locked her profile",
            "locked their profile", "you can't see", "only his friends",
            "only her friends", "only their friends"
        )
        return blocked.any { lower == it.trim() || lower.contains(it) }
    }

    private fun extractUserId(html: String, url: String): String? {
        Regex("[?&]id=(\\d{5,22})").find(url)?.groupValues?.getOrNull(1)?.let { return it }
        Regex("fb://profile/(\\d{5,22})").find(html)?.groupValues?.getOrNull(1)?.let { return it }
        Regex(""""userID"\s*:\s*"(\d{5,22})"""").find(html)?.groupValues?.getOrNull(1)?.let { return it }
        Regex(""""entity_id"\s*:\s*"(\d{5,22})"""").find(html)?.groupValues?.getOrNull(1)?.let { return it }
        Regex(""""pageID"\s*:\s*"(\d{5,22})"""").find(html)?.groupValues?.getOrNull(1)?.let { return it }
        return null
    }

    private fun extractUsername(url: String): String? {
        val seg = runCatching { URI(url).path?.trim('/')?.substringBefore('/') }.getOrNull().orEmpty()
        if (seg.isBlank()) return null
        if (seg.lowercase(Locale.US) in setOf("profile.php", "people", "share", "pages", "login", "groups", "watch")) return null
        if (Regex("^\\d+$").matches(seg)) return null
        return seg
    }

    private data class MbasicAboutResult(
        val gender: String? = null,
        val birthday: String? = null,
        val religion: String? = null,
        val politicalViews: String? = null,
        val languages: List<String> = emptyList(),
        val quotes: String? = null,
        val otherNames: List<String> = emptyList(),
        val music: String? = null,
        val movies: String? = null,
        val tvShows: String? = null,
        val books: String? = null,
        val sports: String? = null,
        val games: String? = null,
        val work: List<FbWorkItem> = emptyList(),
        val education: List<FbEducationItem> = emptyList(),
        val currentCity: String? = null,
        val hometown: String? = null,
        val address: String? = null,
        val relationshipStatus: String? = null,
        val website: String? = null,
        val email: String? = null,
        val phone: String? = null
    )

    private fun parseMbasicAbout(html: String): MbasicAboutResult {
        var gender: String? = null
        var birthday: String? = null
        var religion: String? = null
        var politicalViews: String? = null
        val languages = linkedSetOf<String>()
        var quotes: String? = null
        val otherNames = linkedSetOf<String>()
        var music: String? = null
        var movies: String? = null
        var tvShows: String? = null
        var books: String? = null
        var sports: String? = null
        var games: String? = null
        val work = mutableListOf<FbWorkItem>()
        val education = mutableListOf<FbEducationItem>()
        var currentCity: String? = null
        var hometown: String? = null
        var address: String? = null
        var relationshipStatus: String? = null
        var website: String? = null
        var email: String? = null
        var phone: String? = null

        val rowRegex = Regex("""<tr[^>]*>\s*<td[^>]*>(.*?)</td>\s*<td[^>]*>(.*?)</td>\s*</tr>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        rowRegex.findAll(html).forEach { m ->
            val label = stripTags(m.groupValues[1]).lowercase(Locale.US)
            val value = stripTags(m.groupValues[2])
            if (value.isBlank() || value.equals("none", true) || value.equals("not specified", true)) return@forEach
            when (label) {
                "gender" -> gender = value
                "birthday" -> birthday = value
                "religious views", "religion" -> religion = value
                "political views" -> politicalViews = value
                "languages" -> value.split(',').map { it.trim() }.filter { it.isNotEmpty() }.forEach { languages.add(it) }
                "relationship" -> relationshipStatus = value
                "current city" -> currentCity = value
                "hometown" -> hometown = value
                "address" -> address = value
                "website", "websites" -> website = value
                "email" -> email = value
                "mobile", "phone", "phones" -> phone = value
                "music" -> music = value
                "movies" -> movies = value
                "tv shows", "television" -> tvShows = value
                "books" -> books = value
                "sports" -> sports = value
                "games" -> games = value
            }
        }

        Regex("""id="work"[^>]*>(.*?)</div>\s*</div>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(html)?.groupValues?.getOrNull(1)?.let { block ->
                Regex("""<a[^>]*>([^<]{2,100})</a>""").findAll(block).forEach { a ->
                    val emp = decodeEntities(a.groupValues[1]).trim()
                    if (emp.isNotBlank() && !emp.equals("Edit", true)) {
                        work.add(FbWorkItem(employer = emp))
                    }
                }
            }
        Regex("""id="education"[^>]*>(.*?)</div>\s*</div>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(html)?.groupValues?.getOrNull(1)?.let { block ->
                Regex("""<a[^>]*>([^<]{2,120})</a>""").findAll(block).forEach { a ->
                    val school = decodeEntities(a.groupValues[1]).trim()
                    if (school.isNotBlank() && !school.equals("Edit", true)) {
                        education.add(FbEducationItem(school = school))
                    }
                }
            }
        Regex("""id="quote"[^>]*>(.*?)</div>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(html)?.groupValues?.getOrNull(1)?.let { block ->
                val txt = stripTags(block).replace(Regex("^Favorite quotes\\s*", RegexOption.IGNORE_CASE), "").trim()
                if (txt.isNotBlank()) quotes = txt
            }
        Regex("""id="nicknames"[^>]*>(.*?)</div>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(html)?.groupValues?.getOrNull(1)?.let { block ->
                stripTags(block).split(',').map { it.trim() }.filter { it.isNotBlank() }.forEach { otherNames.add(it) }
            }

        return MbasicAboutResult(
            gender, birthday, religion, politicalViews, languages.toList(), quotes, otherNames.toList(),
            music, movies, tvShows, books, sports, games,
            work.distinctBy { it.employer }, education.distinctBy { it.school },
            currentCity, hometown, address, relationshipStatus, website, email, phone
        )
    }

    private fun extractMetaContent(html: String, propertyName: String): String? {
        val esc = Regex.escape(propertyName)
        Regex("""<meta[^>]+(?:property|name)\s*=\s*["']$esc["'][^>]+content\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)?.let { return it }
        return Regex("""<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]+(?:property|name)\s*=\s*["']$esc["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)
    }

    private fun extractHtmlTitle(html: String): String? =
        Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(html)?.groupValues?.getOrNull(1)?.let(::stripTags)

    private fun stripTags(raw: String): String =
        normalizeSpaces(decodeEntities(raw.replace(Regex("<[^>]+>"), " ")))

    private fun normalizeSpaces(raw: String): String =
        raw.replace(Regex("[\\r\\n\\t]+"), " ").replace(Regex("\\s{2,}"), " ").trim()

    private fun cleanFbUrl(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return decodeEntities(
            raw.trim()
                .replace("\\/", "/")
                .replace("\\u0026", "&")
                .replace("\\u0025", "%")
                .replace("\\u003d", "=")
        )
    }

    private fun isValidPhotoUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        if (!url.startsWith("https://") && !url.startsWith("http://")) return false
        val host = runCatching { URI(url).host?.lowercase(Locale.US) }.getOrNull() ?: return false
        return host.endsWith("fbcdn.net") || host.endsWith("fbsbx.com") || host.endsWith("facebook.com")
    }

    private fun isSilhouetteUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        return lower.contains("10790484_") ||
            lower.contains("10354686_458448150919853_") ||
            lower.contains("silhouette")
    }

    private fun isTinyOrAssetUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        return isSilhouetteUrl(lower) ||
            lower.contains("rsrc.php") ||
            lower.contains("static.xx.fbcdn.net") ||
            lower.contains("/emoji/") ||
            lower.contains("t39.1997-6") || // sticker/icon CDN path
            lower.contains("p50x50") ||
            lower.contains("p40x40") ||
            lower.contains("p32x32") ||
            lower.contains("p60x60") ||
            lower.contains("s32x32") ||
            lower.contains("s40x40") ||
            lower.contains("s50x50") ||
            lower.contains("s60x60") ||
            lower.contains("s80x80") ||
            lower.contains("s100x100") ||
            lower.contains("s120x120") ||
            lower.contains("s130x130") ||
            lower.contains("cp0_")
    }

    private fun isGenericFbTitle(title: String): Boolean {
        val lower = title.lowercase(Locale.US)
        return lower == "facebook" ||
            lower.contains("log in or sign up") ||
            lower.contains("page not found") ||
            lower.contains("content isn't available")
    }

    private fun isLoginPage(html: String): Boolean {
        val lower = html.lowercase(Locale.US)
        return lower.contains("login_form") &&
            !lower.contains("v=info") &&
            !lower.contains("id=\"work\"") &&
            !lower.contains("scontent")
    }

    private fun decodeJsonString(raw: String): String? = runCatching {
        JSONObject("""{"v":"$raw"}""").optString("v")
    }.getOrNull()

    private fun decodeEntities(input: String): String = input
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#039;", "'")
        .replace("&#x27;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&#xb7;", "·")
        .replace("&middot;", "·")
        .replace("&nbsp;", " ")
        .replace(Regex("&#(\\d+);")) { m -> m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value }
        .replace(Regex("&#x([0-9a-fA-F]+);")) { m -> m.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: m.value }

    private fun err(reason: FbErrorReason, message: String? = null) = FbProfileResponse(
        success = false,
        errorReason = reason,
        errorMessage = message ?: reason.userMessage
    )

    private fun isoNow(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date())
    }
}
