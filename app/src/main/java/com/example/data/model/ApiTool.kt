package com.example.data.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AccentFacebook
import com.example.ui.theme.AccentInstagram
import com.example.ui.theme.AccentNumberInfo
import com.example.ui.theme.AccentPinterest
import com.example.ui.theme.AccentTikTok
import com.example.ui.theme.AccentXTwitter
import com.example.ui.theme.AccentYouTube

enum class ToolCategory(val displayName: String) {
    YOUTUBE("YouTube"),
    SOCIAL("Social DL"),
    UTILITIES("Number Info")
}

enum class ApiToolId(val routeKey: String) {
    YT_VIDEO_DL("yt_video_dl"),
    YT_THUMBNAIL("yt_thumbnail"),
    YT_BANNER("yt_banner"),
    YT_LIVE_SUBS("yt_live_subs"),
    YT_MONETIZATION("yt_monetization"),
    YT_TITLE_DESC("yt_title_desc"),
    TIKTOK_DL("tiktok_dl"),
    FACEBOOK_DL("facebook_dl"),
    INSTAGRAM_DL("instagram_dl"),
    PINTEREST_DL("pinterest_dl"),
    X_TWITTER_DL("x_twitter_dl"),
    NUMBER_INFO("number_info");

    companion object {
        fun fromRouteKey(key: String?): ApiToolId =
            entries.firstOrNull { it.routeKey == key } ?: YT_VIDEO_DL
    }
}

data class ApiToolSpec(
    val id: ApiToolId,
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val category: ToolCategory,
    val endpointLabel: String,
    val methodBadge: String,
    val inputLabel: String,
    val inputPlaceholder: String,
    val actionLabel: String,
    val accentColor: Color,
    val supportsLiveRefresh: Boolean = false,
    val extraParamLabel: String? = null,
    val defaultExtraParam: String? = null
)

enum class MediaType {
    VIDEO, IMAGE, AUDIO, LINK
}

data class MediaLink(
    val label: String,
    val url: String,
    val quality: String = "",
    val type: MediaType = MediaType.LINK
)

data class KeyValueInfo(
    val key: String,
    val value: String,
    val isHighlighted: Boolean = false
)

data class ToolResponseResult(
    val toolId: ApiToolId,
    val httpStatus: Int,
    val latencyMs: Long,
    val headline: String? = null,
    val descriptionText: String? = null,
    val badgeStatus: String? = null,
    val badgePositive: Boolean? = null,
    val heroMetricValue: String? = null,
    val heroMetricLabel: String? = null,
    val imageUrls: List<String> = emptyList(),
    val imageBytes: ByteArray? = null,
    val mediaLinks: List<MediaLink> = emptyList(),
    val infoFields: List<KeyValueInfo> = emptyList(),
    val rawResponse: String = "",
    val showRawInspector: Boolean = false,
    val resolvedPhoneNumber: String? = null,
    val authorName: String? = null,
    val captionText: String? = null,
    val likesCount: String? = null,
    val commentsCount: String? = null,
    val sharesCount: String? = null,
    val viewsCount: String? = null,
    val durationText: String? = null,
    val serverLabel: String? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ToolResponseResult) return false
        return toolId == other.toolId &&
            httpStatus == other.httpStatus &&
            latencyMs == other.latencyMs &&
            headline == other.headline &&
            descriptionText == other.descriptionText &&
            badgeStatus == other.badgeStatus &&
            badgePositive == other.badgePositive &&
            heroMetricValue == other.heroMetricValue &&
            heroMetricLabel == other.heroMetricLabel &&
            imageUrls == other.imageUrls &&
            (imageBytes contentEquals other.imageBytes) &&
            mediaLinks == other.mediaLinks &&
            infoFields == other.infoFields &&
            rawResponse == other.rawResponse &&
            showRawInspector == other.showRawInspector &&
            resolvedPhoneNumber == other.resolvedPhoneNumber &&
            authorName == other.authorName &&
            captionText == other.captionText &&
            likesCount == other.likesCount &&
            commentsCount == other.commentsCount &&
            sharesCount == other.sharesCount &&
            viewsCount == other.viewsCount &&
            durationText == other.durationText &&
            serverLabel == other.serverLabel
    }

    override fun hashCode(): Int {
        var result = toolId.hashCode()
        result = 31 * result + httpStatus
        result = 31 * result + latencyMs.hashCode()
        result = 31 * result + (headline?.hashCode() ?: 0)
        result = 31 * result + (likesCount?.hashCode() ?: 0)
        result = 31 * result + (commentsCount?.hashCode() ?: 0)
        result = 31 * result + (sharesCount?.hashCode() ?: 0)
        result = 31 * result + rawResponse.hashCode()
        result = 31 * result + (imageBytes?.contentHashCode() ?: 0)
        result = 31 * result + showRawInspector.hashCode()
        return result
    }
}

sealed interface ToolExecutionState {
    data object Idle : ToolExecutionState
    data object Loading : ToolExecutionState
    data class Success(val result: ToolResponseResult) : ToolExecutionState
    data class Error(val message: String, val rawSnippet: String? = null) : ToolExecutionState
}

data class RecentRunItem(
    val id: Long,
    val toolId: ApiToolId,
    val inputPreview: String,
    val statusLabel: String,
    val isSuccess: Boolean
)

data class ApiServerOption(
    val id: String,
    val label: String,
    val shortName: String
)

object ApiServerCatalog {
    const val AUTO_SERVER_ID = "auto"

    private val tiktokServers = listOf(
        ApiServerOption(AUTO_SERVER_ID, "Auto (Fastest)", "Auto"),
        ApiServerOption("postowl", "Server 1 • PostOwl+", "PostOwl+"),
        ApiServerOption("tikwm", "Server 2 • TikWM HD", "TikWM HD"),
        ApiServerOption("tikdown", "Server 3 • TikDown+", "TikDown+")
    )

    private val facebookServers = listOf(
        ApiServerOption(AUTO_SERVER_ID, "Auto (Fastest)", "Auto"),
        ApiServerOption("fbsave", "Server 1 • FbSave", "FbSave"),
        ApiServerOption("fbdown", "Server 2 • FbDown", "FbDown"),
        ApiServerOption("fdown", "Server 3 • Fdown", "Fdown")
    )

    private val instagramServers = listOf(
        ApiServerOption(AUTO_SERVER_ID, "Auto (Fastest)", "Auto"),
        ApiServerOption("getinsaver", "Server 1 • Insaver", "Insaver"),
        ApiServerOption("instadl", "Server 2 • InstaDL", "InstaDL")
    )

    fun optionsFor(toolId: ApiToolId): List<ApiServerOption> = when (toolId) {
        ApiToolId.TIKTOK_DL -> tiktokServers
        ApiToolId.FACEBOOK_DL -> facebookServers
        ApiToolId.INSTAGRAM_DL -> instagramServers
        else -> emptyList()
    }
}

object ApiToolCatalog {
    val allTools: List<ApiToolSpec> = listOf(
        ApiToolSpec(
            id = ApiToolId.YT_VIDEO_DL,
            title = "YouTube Video Downloader",
            shortTitle = "YouTube DL",
            subtitle = "Download HD YouTube videos & Shorts via Chrome",
            category = ToolCategory.YOUTUBE,
            endpointLabel = "HD Video & Shorts Engine",
            methodBadge = "HD VIDEO",
            inputLabel = "YouTube Video / Shorts URL",
            inputPlaceholder = "Paste YouTube link here...",
            actionLabel = "Get Video Links",
            accentColor = AccentYouTube
        ),
        ApiToolSpec(
            id = ApiToolId.TIKTOK_DL,
            title = "TikTok Video Downloader",
            shortTitle = "TikTok DL",
            subtitle = "Download watermark-free HD TikTok videos & audio",
            category = ToolCategory.SOCIAL,
            endpointLabel = "No-Watermark HD Engine",
            methodBadge = "NO WM",
            inputLabel = "TikTok Video Link",
            inputPlaceholder = "Paste TikTok link here...",
            actionLabel = "Fetch TikTok Video",
            accentColor = AccentTikTok
        ),
        ApiToolSpec(
            id = ApiToolId.FACEBOOK_DL,
            title = "Facebook Video Downloader",
            shortTitle = "Facebook DL",
            subtitle = "Save Facebook Reels, Watch & HD videos cleanly",
            category = ToolCategory.SOCIAL,
            endpointLabel = "HD Reels & Video Engine",
            methodBadge = "HD / SD",
            inputLabel = "Facebook Video / Reel Link",
            inputPlaceholder = "Paste Facebook link here...",
            actionLabel = "Fetch Facebook Video",
            accentColor = AccentFacebook
        ),
        ApiToolSpec(
            id = ApiToolId.INSTAGRAM_DL,
            title = "Instagram Video Downloader",
            shortTitle = "Instagram DL",
            subtitle = "Download Instagram Reels, posts & IGTV media",
            category = ToolCategory.SOCIAL,
            endpointLabel = "Reels & Media Engine",
            methodBadge = "REELS",
            inputLabel = "Instagram Reel or Post URL",
            inputPlaceholder = "Paste Instagram link here...",
            actionLabel = "Fetch Instagram Media",
            accentColor = AccentInstagram
        ),
        ApiToolSpec(
            id = ApiToolId.PINTEREST_DL,
            title = "Pinterest Video Downloader",
            shortTitle = "Pinterest DL",
            subtitle = "Save Pinterest video pins & high-res artwork",
            category = ToolCategory.SOCIAL,
            endpointLabel = "Pin Media Extractor",
            methodBadge = "PIN DL",
            inputLabel = "Pinterest Pin URL",
            inputPlaceholder = "Paste Pinterest link here...",
            actionLabel = "Fetch Pinterest Pin",
            accentColor = AccentPinterest
        ),
        ApiToolSpec(
            id = ApiToolId.X_TWITTER_DL,
            title = "X (Twitter) Video Downloader",
            shortTitle = "X / Twitter DL",
            subtitle = "Download X / Twitter videos in MP4 quality",
            category = ToolCategory.SOCIAL,
            endpointLabel = "MP4 Stream Extractor",
            methodBadge = "MP4",
            inputLabel = "X / Twitter Post URL",
            inputPlaceholder = "Paste X / Twitter link here...",
            actionLabel = "Fetch X Video",
            accentColor = AccentXTwitter
        ),
        ApiToolSpec(
            id = ApiToolId.YT_THUMBNAIL,
            title = "YouTube Thumbnail Downloader",
            shortTitle = "YT Thumbnail",
            subtitle = "Grab HD, SD & MaxRes video thumbnails",
            category = ToolCategory.YOUTUBE,
            endpointLabel = "MaxRes Thumbnail Studio",
            methodBadge = "HD IMG",
            inputLabel = "YouTube Video URL",
            inputPlaceholder = "Paste YouTube link here...",
            actionLabel = "Get Thumbnails",
            accentColor = AccentYouTube
        ),
        ApiToolSpec(
            id = ApiToolId.YT_BANNER,
            title = "YouTube Banner Downloader",
            shortTitle = "YT Banner",
            subtitle = "Extract channel cover art in full resolution",
            category = ToolCategory.YOUTUBE,
            endpointLabel = "Channel Art Extractor",
            methodBadge = "BANNER",
            inputLabel = "YouTube Channel or Video URL",
            inputPlaceholder = "Paste YouTube link here...",
            actionLabel = "Fetch Channel Banner",
            accentColor = AccentYouTube
        ),
        ApiToolSpec(
            id = ApiToolId.YT_LIVE_SUBS,
            title = "YouTube Live Sub Counter",
            shortTitle = "Live Subs",
            subtitle = "Real-time channel subscriber count checker",
            category = ToolCategory.YOUTUBE,
            endpointLabel = "Live Subscriber Monitor",
            methodBadge = "LIVE",
            inputLabel = "YouTube Video or Channel URL",
            inputPlaceholder = "Paste YouTube link here...",
            actionLabel = "Check Live Subs",
            accentColor = AccentYouTube,
            supportsLiveRefresh = true,
            extraParamLabel = "Nonce Token",
            defaultExtraParam = "50bdc1c3f9"
        ),
        ApiToolSpec(
            id = ApiToolId.YT_MONETIZATION,
            title = "YouTube Monetization Checker",
            shortTitle = "Monetization",
            subtitle = "Verify if a channel or video is monetized",
            category = ToolCategory.YOUTUBE,
            endpointLabel = "Monetization Analyzer",
            methodBadge = "CHECK",
            inputLabel = "YouTube Video URL",
            inputPlaceholder = "Paste YouTube link here...",
            actionLabel = "Check Monetization",
            accentColor = AccentYouTube
        ),
        ApiToolSpec(
            id = ApiToolId.YT_TITLE_DESC,
            title = "Title & Description Extractor",
            shortTitle = "Title & Desc",
            subtitle = "Copy full video title and description text",
            category = ToolCategory.YOUTUBE,
            endpointLabel = "Metadata Extractor",
            methodBadge = "COPY",
            inputLabel = "YouTube Video URL or Video ID",
            inputPlaceholder = "Paste YouTube URL or Video ID...",
            actionLabel = "Extract Title & Desc",
            accentColor = AccentYouTube
        ),
        ApiToolSpec(
            id = ApiToolId.NUMBER_INFO,
            title = "Number Info Lookup",
            shortTitle = "Number Info",
            subtitle = "Check caller name, SIM company, WhatsApp & Telegram",
            category = ToolCategory.UTILITIES,
            endpointLabel = "Caller & SIM Lookup",
            methodBadge = "SIM INFO",
            inputLabel = "Phone Number",
            inputPlaceholder = "",
            actionLabel = "Lookup Number",
            accentColor = AccentNumberInfo
        )
    )

    fun getSpec(id: ApiToolId): ApiToolSpec = allTools.first { it.id == id }

    fun byCategory(category: ToolCategory): List<ApiToolSpec> =
        allTools.filter { it.category == category }
}
