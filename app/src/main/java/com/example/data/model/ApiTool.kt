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
    YT_BANNER("yt_banner"),
    YT_THUMBNAIL("yt_thumbnail"),
    YT_LIVE_SUBS("yt_live_subs"),
    YT_VIDEO_DL("yt_video_dl"),
    YT_MONETIZATION("yt_monetization"),
    YT_TITLE_DESC("yt_title_desc"),
    TIKTOK_DL("tiktok_dl"),
    INSTAGRAM_DL("instagram_dl"),
    FACEBOOK_DL("facebook_dl"),
    PINTEREST_DL("pinterest_dl"),
    X_TWITTER_DL("x_twitter_dl"),
    NUMBER_INFO("number_info");

    companion object {
        fun fromRouteKey(key: String?): ApiToolId =
            entries.firstOrNull { it.routeKey == key } ?: YT_BANNER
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
    val sampleInput: String,
    val actionLabel: String,
    val accentColor: Color,
    val supportsLiveRefresh: Boolean = false,
    val extraParamLabel: String? = null,
    val defaultExtraParam: String? = null,
    val quickSamples: List<String> = emptyList()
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
    val showRawInspector: Boolean = true,
    val resolvedPhoneNumber: String? = null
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
            resolvedPhoneNumber == other.resolvedPhoneNumber
    }

    override fun hashCode(): Int {
        var result = toolId.hashCode()
        result = 31 * result + httpStatus
        result = 31 * result + latencyMs.hashCode()
        result = 31 * result + (headline?.hashCode() ?: 0)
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

object ApiToolCatalog {
    val allTools: List<ApiToolSpec> = listOf(
        ApiToolSpec(
            id = ApiToolId.YT_BANNER,
            title = "YouTube Banner Downloader",
            shortTitle = "YT Banner",
            subtitle = "Extract channel cover art in full resolution",
            category = ToolCategory.YOUTUBE,
            endpointLabel = "tubepilot.ai • yt_banner_download",
            methodBadge = "POST FORM",
            inputLabel = "YouTube Channel or Video URL",
            inputPlaceholder = "https://youtu.be/...",
            sampleInput = "https://youtu.be/bijJR2b4xKs?si=gcNmo5MfD6SSX04R",
            actionLabel = "Fetch Channel Banner",
            accentColor = AccentYouTube
        ),
        ApiToolSpec(
            id = ApiToolId.YT_THUMBNAIL,
            title = "YouTube Thumbnail Downloader",
            shortTitle = "YT Thumbnail",
            subtitle = "Grab HD, SD & MaxRes video thumbnails",
            category = ToolCategory.YOUTUBE,
            endpointLabel = "tubepilot.ai • yt_img_download",
            methodBadge = "POST FORM",
            inputLabel = "YouTube Video URL",
            inputPlaceholder = "https://youtu.be/...",
            sampleInput = "https://youtu.be/bijJR2b4xKs?si=gcNmo5MfD6SSX04R",
            actionLabel = "Get Thumbnails",
            accentColor = AccentYouTube
        ),
        ApiToolSpec(
            id = ApiToolId.YT_LIVE_SUBS,
            title = "YouTube Live Sub Counter",
            shortTitle = "Live Subs",
            subtitle = "Real-time channel subscriber count checker",
            category = ToolCategory.YOUTUBE,
            endpointLabel = "tubepilot.ai • yt_subs_counter",
            methodBadge = "POST FORM",
            inputLabel = "YouTube Video or Channel URL",
            inputPlaceholder = "https://youtu.be/...",
            sampleInput = "https://youtu.be/bijJR2b4xKs?si=gcNmo5MfD6SSX04R",
            actionLabel = "Check Live Subs",
            accentColor = AccentYouTube,
            supportsLiveRefresh = true,
            extraParamLabel = "Nonce Token",
            defaultExtraParam = "50bdc1c3f9"
        ),
        ApiToolSpec(
            id = ApiToolId.YT_VIDEO_DL,
            title = "YouTube Video Downloader",
            shortTitle = "YT Video DL",
            subtitle = "Download Shorts & YouTube videos directly",
            category = ToolCategory.YOUTUBE,
            endpointLabel = "snapyt.app • process_video_url",
            methodBadge = "POST FORM",
            inputLabel = "YouTube Video / Shorts URL",
            inputPlaceholder = "https://youtube.com/shorts/...",
            sampleInput = "https://youtube.com/shorts/NZaRgDtkga0?si=PbGvS6Sb__lj3K8x",
            actionLabel = "Process Video",
            accentColor = AccentYouTube,
            extraParamLabel = "Security Token",
            defaultExtraParam = "6a6b32605f"
        ),
        ApiToolSpec(
            id = ApiToolId.YT_MONETIZATION,
            title = "YouTube Monetization Checker",
            shortTitle = "Monetization",
            subtitle = "Verify if a channel or video is monetized",
            category = ToolCategory.YOUTUBE,
            endpointLabel = "tubepilot.ai • yt_monetization",
            methodBadge = "MULTIPART",
            inputLabel = "YouTube Video URL",
            inputPlaceholder = "https://youtu.be/...",
            sampleInput = "https://youtu.be/EoehLYkn0lU?si=-RtRXszUlPiXHaIr",
            actionLabel = "Check Monetization",
            accentColor = AccentYouTube
        ),
        ApiToolSpec(
            id = ApiToolId.YT_TITLE_DESC,
            title = "Title & Description Extractor",
            shortTitle = "Title & Desc",
            subtitle = "Copy full video title and description text",
            category = ToolCategory.YOUTUBE,
            endpointLabel = "toolsoverflow.com • extractor",
            methodBadge = "POST JSON",
            inputLabel = "YouTube Video URL or Video ID",
            inputPlaceholder = "EoehLYkn0lU or https://youtu.be/...",
            sampleInput = "EoehLYkn0lU",
            actionLabel = "Extract Title & Desc",
            accentColor = AccentYouTube
        ),
        ApiToolSpec(
            id = ApiToolId.TIKTOK_DL,
            title = "TikTok Video Downloader",
            shortTitle = "TikTok DL",
            subtitle = "Fetch HD TikTok videos & audio streams",
            category = ToolCategory.SOCIAL,
            endpointLabel = "tiksnap.es • /api/search",
            methodBadge = "POST JSON",
            inputLabel = "TikTok Video Link",
            inputPlaceholder = "https://vt.tiktok.com/...",
            sampleInput = "https://vt.tiktok.com/ZSsL6yBKp/",
            actionLabel = "Fetch TikTok Video",
            accentColor = AccentTikTok
        ),
        ApiToolSpec(
            id = ApiToolId.INSTAGRAM_DL,
            title = "Instagram Video Downloader",
            shortTitle = "Instagram DL",
            subtitle = "Download Reels, posts & IGTV media",
            category = ToolCategory.SOCIAL,
            endpointLabel = "instadl.org • /api/download",
            methodBadge = "POST JSON",
            inputLabel = "Instagram Reel or Post URL",
            inputPlaceholder = "https://www.instagram.com/reel/...",
            sampleInput = "https://www.instagram.com/reel/DgEugI9BCrI/?gwpx=NHd2YXNtMzcxNXV2",
            actionLabel = "Fetch Instagram Media",
            accentColor = AccentInstagram
        ),
        ApiToolSpec(
            id = ApiToolId.FACEBOOK_DL,
            title = "Facebook Video Downloader",
            shortTitle = "Facebook DL",
            subtitle = "Extract Facebook Reels & HD video links",
            category = ToolCategory.SOCIAL,
            endpointLabel = "fdownloader.vn • /api/download",
            methodBadge = "POST JSON",
            inputLabel = "Facebook Video / Reel Link",
            inputPlaceholder = "https://www.facebook.com/share/r/...",
            sampleInput = "https://www.facebook.com/share/r/1GmKrVTGPG/",
            actionLabel = "Fetch Facebook Video",
            accentColor = AccentFacebook
        ),
        ApiToolSpec(
            id = ApiToolId.PINTEREST_DL,
            title = "Pinterest Video Downloader",
            shortTitle = "Pinterest DL",
            subtitle = "Save Pinterest video pins & high-res art",
            category = ToolCategory.SOCIAL,
            endpointLabel = "printdwn.com • POST url",
            methodBadge = "POST FORM",
            inputLabel = "Pinterest Pin URL",
            inputPlaceholder = "https://pin.it/...",
            sampleInput = "https://pin.it/3qXQzzmJr",
            actionLabel = "Fetch Pinterest Pin",
            accentColor = AccentPinterest
        ),
        ApiToolSpec(
            id = ApiToolId.X_TWITTER_DL,
            title = "X (Twitter) Video Downloader",
            shortTitle = "X / Twitter DL",
            subtitle = "Download X / Twitter videos in MP4 quality",
            category = ToolCategory.SOCIAL,
            endpointLabel = "twmate.com • /en2/?",
            methodBadge = "POST FORM",
            inputLabel = "X / Twitter Post URL",
            inputPlaceholder = "https://x.com/.../status/...",
            sampleInput = "https://x.com/ccxxrree__1/status/2124109538454651316/video/1?a=6BWPhN5VCedJbce65Ys&s=19",
            actionLabel = "Fetch X Video",
            accentColor = AccentXTwitter
        ),
        ApiToolSpec(
            id = ApiToolId.NUMBER_INFO,
            title = "Number Info Lookup",
            shortTitle = "Number Info",
            subtitle = "Check caller name, SIM company, WhatsApp & Telegram",
            category = ToolCategory.UTILITIES,
            endpointLabel = "Caller & SIM Lookup",
            methodBadge = "GET JSON",
            inputLabel = "Phone Number",
            inputPlaceholder = "e.g. 01985614196",
            sampleInput = "01985614196",
            actionLabel = "Lookup Number",
            accentColor = AccentNumberInfo
        )
    )

    fun getSpec(id: ApiToolId): ApiToolSpec = allTools.first { it.id == id }

    fun byCategory(category: ToolCategory): List<ApiToolSpec> =
        allTools.filter { it.category == category }
}
