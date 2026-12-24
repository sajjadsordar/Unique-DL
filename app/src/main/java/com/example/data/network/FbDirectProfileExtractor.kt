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
 *   2. `www.facebook.com` desktop HTML + embedded Relay/JSON-LD payloads (HD avatar, cover, bio, photos, ID)
 *   3. `mbasic.facebook.com` public About table & public photos section (work, education, city, birthday, etc.)
 *   4. `m.facebook.com` fallback for sparse mobile markup
 *
 * Strictly respects privacy settings: returns ONLY publicly visible fields (or fields visible
 * to an optional user-supplied session cookie). Never logs cookies and never bypasses privacy locks.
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
        val cleanCookie = optionalCookie?.trim()?.takeIf { it.isNotEmpty() }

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
        var ogAvatar: String? = null
        var hdProfilePic: String? = null
        var hdCoverPhoto: String? = null
        val uploadedPhotos = linkedSetOf<String>()

        var sawLoginWall = false
        var saw404 = false
        var saw429 = false
        var networkFailed = false
        var timedOut = false

        // ── Source 1: OpenGraph (`facebookexternalhit/1.1`) ───────────────────
        val ogResp = safeGet(normalizedUrl, CRAWLER_UA, cookie = null)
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
                val ogTitle = extractMetaContent(html, "og:title")?.let(::decodeEntities)?.let(::normalizeSpaces)
                val ogDesc = extractMetaContent(html, "og:description")?.let(::decodeEntities)
                val ogImg = extractMetaContent(html, "og:image")?.let(::cleanFbUrl)
                    ?.takeIf(::isValidPhotoUrl)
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

                if (!ogImg.isNullOrBlank()) {
                    ogAvatar = ogImg
                }

                // Extract ID & username from og:url or HTML deep links
                extractUserId(html, canonicalUrl)?.let { userId = it }
                extractUsername(canonicalUrl)?.let { username = it }
            }
        }

        // ── Source 2: Desktop WWW HTML + Embedded JSON (HD avatar, cover, bio, photos) ─
        val wwwResp = safeGet(normalizedUrl, DESKTOP_UA, cookie = cleanCookie)
        if (wwwResp.code in 200..299 && wwwResp.body.isNotBlank()) {
            val html = wwwResp.body
            if (userId == null) extractUserId(html, wwwResp.finalUrl)?.let { userId = it }
            if (username == null) extractUsername(wwwResp.finalUrl)?.let { username = it }

            // JSON-LD block
            extractJsonLd(html)?.let { ld ->
                if (name.isNullOrBlank()) ld.name?.let { name = it }
                if (bio.isNullOrBlank()) ld.description?.let { bio = it }
                if (hdProfilePic.isNullOrBlank()) ld.image?.let { hdProfilePic = it }
            }

            // Embedded Relay / GraphQL HD profile picture candidates
            extractHdProfilePic(html)?.let { hdProfilePic = it }

            // Embedded Relay / GraphQL HD cover photo candidates
            extractHdCoverPhoto(html)?.let { hdCoverPhoto = it }

            // Bio / Intro / Category from embedded JSON
            if (category.isNullOrBlank()) {
                extractJsonString(html, listOf("category_name", "category")).takeIf {
                    !it.isNullOrBlank() && it.length in 2..60
                }?.let { category = it }
            }
            extractBestBioFromJson(html)?.let { jsonBio ->
                if (bio.isNullOrBlank() || jsonBio.length > (bio?.length ?: 0) && jsonBio.length < 400) {
                    bio = jsonBio
                }
            }

            // Extract public uploaded photo URLs (scontent full-res preferred)
            extractContentPhotos(html).forEach { photoUrl ->
                if (photoUrl != hdProfilePic && photoUrl != hdCoverPhoto) {
                    uploadedPhotos.add(photoUrl)
                }
            }
        } else if (wwwResp.code == 404 && name == null) {
            saw404 = true
        }

        // ── Source 3: mbasic About & Public Photos (with optional cookie) ────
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

        val mbasicResp = safeGet(mbasicAboutUrl, MOBILE_UA, cookie = cleanCookie)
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

            // Also check mbasic About page for HD avatar/cover if still missing
            if (hdProfilePic.isNullOrBlank()) {
                extractMbasicAvatar(mHtml)?.let { hdProfilePic = it }
            }
            if (hdCoverPhoto.isNullOrBlank()) {
                extractMbasicCover(mHtml)?.let { hdCoverPhoto = it }
            }
            extractContentPhotos(mHtml).forEach { photoUrl ->
                if (photoUrl != hdProfilePic && photoUrl != hdCoverPhoto) {
                    uploadedPhotos.add(photoUrl)
                }
            }
        }

        // ── Source 4: mbasic public photos tab (when uploaded photos are sparse) ─
        if (uploadedPhotos.size < 10) {
            val mbasicPhotosUrl = if (mbasicBaseUrl.contains("profile.php")) {
                "$mbasicBaseUrl&v=photos"
            } else {
                "${mbasicBaseUrl.trimEnd('/')}/photos"
            }
            val photosResp = safeGet(mbasicPhotosUrl, MOBILE_UA, cookie = cleanCookie)
            if (photosResp.code in 200..299 && photosResp.body.isNotBlank() && !isLoginPage(photosResp.body)) {
                if (hdCoverPhoto.isNullOrBlank()) {
                    extractMbasicCover(photosResp.body)?.let { hdCoverPhoto = it }
                }
                extractContentPhotos(photosResp.body).forEach { photoUrl ->
                    if (photoUrl != hdProfilePic && photoUrl != hdCoverPhoto) {
                        uploadedPhotos.add(photoUrl)
                    }
                }
            }
        }

        // ── Source 5: Mobile m.facebook.com fallback when key header fields are still empty ─
        if (hdProfilePic.isNullOrBlank() || hdCoverPhoto.isNullOrBlank() || name.isNullOrBlank()) {
            val mobileUrl = normalizedUrl.replace("://www.facebook.com", "://m.facebook.com")
            val mResp = safeGet(mobileUrl, MOBILE_UA, cookie = cleanCookie)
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
                if (hdProfilePic.isNullOrBlank()) extractHdProfilePic(mHtml)?.let { hdProfilePic = it }
                if (hdCoverPhoto.isNullOrBlank()) extractHdCoverPhoto(mHtml)?.let { hdCoverPhoto = it }
                extractContentPhotos(mHtml).forEach { photoUrl ->
                    if (photoUrl != hdProfilePic && photoUrl != hdCoverPhoto) {
                        uploadedPhotos.add(photoUrl)
                    }
                }
            }
        }

        val finalProfilePic = hdProfilePic?.takeIf(::isValidPhotoUrl) ?: ogAvatar?.takeIf(::isValidPhotoUrl)
        val finalCoverPhoto = hdCoverPhoto?.takeIf(::isValidPhotoUrl)

        // Ensure we got at least minimal public identity before returning success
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
        val photoList = uploadedPhotos.toList()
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
        val mergedPhotosCount = maxOf(p.totalUploadedFound, s.totalUploadedFound)
        val useSecondaryPhotos = p.totalUploadedFound == 0 && s.totalUploadedFound > 0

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
            profilePic = preferHigherResUrl(p.profilePic, s.profilePic),
            coverPhoto = preferHigherResUrl(p.coverPhoto, s.coverPhoto),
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

    private fun preferHigherResUrl(first: String?, second: String?): String? {
        if (first.isNullOrBlank()) return second
        if (second.isNullOrBlank()) return first
        // Prefer direct fbcdn.net scontent URLs over lookaside crawler redirect URLs
        val firstIsCdn = first.contains("fbcdn.net", ignoreCase = true)
        val secondIsCdn = second.contains("fbcdn.net", ignoreCase = true)
        return when {
            !firstIsCdn && secondIsCdn -> second
            else -> first
        }
    }

    private data class RawHttp(val code: Int, val finalUrl: String, val body: String)

    private fun safeGet(url: String, userAgent: String, cookie: String?): RawHttp {
        val host = runCatching { URI(url).host?.lowercase(Locale.US) }.getOrNull() ?: return RawHttp(-2, url, "")
        if (host !in allowedFbHosts) return RawHttp(-2, url, "")
        val reqBuilder = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", userAgent)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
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
        // Strip leading stat tokens like "2,399 followers · 52 talking about this."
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

        return ParsedOgDesc(
            followers = followers,
            likes = likes,
            following = following,
            talkingAbout = talking,
            bio = finalBio
        )
    }

    private data class JsonLdInfo(val name: String?, val description: String?, val image: String?)

    private fun extractJsonLd(html: String): JsonLdInfo? {
        val m = Regex("""<script[^>]+type=["']application/ld\+json["'][^>]*>(.*?)</script>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(html) ?: return null
        return runCatching {
            val obj = JSONObject(m.groupValues[1].trim())
            val nm = obj.optString("name").takeIf { it.isNotBlank() && !isGenericFbTitle(it) }
            val desc = obj.optString("description").let(::normalizeSpaces).takeIf { it.isNotBlank() }
            val img = obj.optString("image").let(::cleanFbUrl)?.takeIf(::isValidPhotoUrl)
            JsonLdInfo(nm, desc, img)
        }.getOrNull()
    }

    private fun extractHdProfilePic(html: String): String? {
        val patterns = listOf(
            Regex(""""profilePicLarge"\s*:\s*\{[^{}]{0,400}?"uri"\s*:\s*"(https:[^"]+)""""),
            Regex(""""profile_picture"\s*:\s*\{[^{}]{0,400}?"uri"\s*:\s*"(https:[^"]+)""""),
            Regex(""""profilePicMedium"\s*:\s*\{[^{}]{0,400}?"uri"\s*:\s*"(https:[^"]+)""""),
            Regex(""""profile_pic"\s*:\s*"(https:[^"]+)"""")
        )
        for (p in patterns) {
            p.findAll(html).forEach { match ->
                val url = cleanFbUrl(match.groupValues[1])
                if (isValidPhotoUrl(url)) return url
            }
        }
        return null
    }

    private fun extractHdCoverPhoto(html: String): String? {
        val patterns = listOf(
            Regex(""""coverPhoto"\s*:\s*\{[^{}]{0,800}?"uri"\s*:\s*"(https:[^"]+)""""),
            Regex(""""cover_photo"\s*:\s*\{[^{}]{0,800}?"uri"\s*:\s*"(https:[^"]+)""""),
            Regex(""""focused_cover_photo"\s*:\s*\{[^{}]{0,800}?"uri"\s*:\s*"(https:[^"]+)""""),
            Regex(""""cover"\s*:\s*\{[^{}]{0,500}?"source"\s*:\s*"(https:[^"]+)"""")
        )
        for (p in patterns) {
            p.findAll(html).forEach { match ->
                val url = cleanFbUrl(match.groupValues[1])
                if (isValidPhotoUrl(url)) return url
            }
        }
        return null
    }

    private fun extractMbasicAvatar(html: String): String? {
        val match = Regex("""<img[^>]+src=["'](https://[^"']*(?:fbcdn|fbsbx)[^"']+)["'][^>]+alt=["'][^"']*profile\s*picture[^"']*["']""", RegexOption.IGNORE_CASE).find(html)
            ?: Regex("""<img[^>]+alt=["'][^"']*profile\s*picture[^"']*["'][^>]+src=["'](https://[^"']*(?:fbcdn|fbsbx)[^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
        return match?.groupValues?.getOrNull(1)?.let(::cleanFbUrl)?.takeIf(::isValidPhotoUrl)
    }

    private fun extractMbasicCover(html: String): String? {
        val match = Regex("""<img[^>]+src=["'](https://[^"']*(?:fbcdn|fbsbx)[^"']+)["'][^>]+alt=["'][^"']*cover[^"']*["']""", RegexOption.IGNORE_CASE).find(html)
            ?: Regex("""<img[^>]+alt=["'][^"']*cover[^"']*["'][^>]+src=["'](https://[^"']*(?:fbcdn|fbsbx)[^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
        return match?.groupValues?.getOrNull(1)?.let(::cleanFbUrl)?.takeIf(::isValidPhotoUrl)
    }

    private fun extractContentPhotos(html: String): List<String> {
        val result = linkedSetOf<String>()
        val jsonUriRegex = Regex(""""uri"\s*:\s*"(https:\\/\\/scontent[^"]+)"""")
        jsonUriRegex.findAll(html).forEach { match ->
            val u = cleanFbUrl(match.groupValues[1])
            if (isValidPhotoUrl(u) && !isTinyOrAssetUrl(u!!)) result.add(u)
        }
        val imgSrcRegex = Regex("""src=["'](https://scontent[^"']+\.(?:jpg|jpeg|png|webp)[^"']*)["']""", RegexOption.IGNORE_CASE)
        imgSrcRegex.findAll(html).forEach { match ->
            val u = cleanFbUrl(match.groupValues[1])
            if (isValidPhotoUrl(u) && !isTinyOrAssetUrl(u!!)) result.add(u)
        }
        return result.toList()
    }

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

        // Parse work/education plain blocks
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
            gender = gender, birthday = birthday, religion = religion, politicalViews = politicalViews,
            languages = languages.toList(), quotes = quotes, otherNames = otherNames.toList(),
            music = music, movies = movies, tvShows = tvShows, books = books, sports = sports, games = games,
            work = work.distinctBy { it.employer },
            education = education.distinctBy { it.school },
            currentCity = currentCity, hometown = hometown, address = address,
            relationshipStatus = relationshipStatus, website = website, email = email, phone = phone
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

    private fun isTinyOrAssetUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        return lower.contains("rsrc.php") ||
            lower.contains("static.xx.fbcdn.net") ||
            lower.contains("/emoji/") ||
            lower.contains("p50x50") ||
            lower.contains("p40x40") ||
            lower.contains("p32x32") ||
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
        return lower.contains("login_form") && !lower.contains("v=info") && !lower.contains("id=\"work\"")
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
