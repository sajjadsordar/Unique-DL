package com.example.data.model

import android.graphics.Color
import android.net.Uri
import com.example.util.NewsCardFontStyle

/**
 * Output aspect ratios matching viral Facebook Movie Explanation framed cards.
 */
enum class VideoFrameRatio(
    val label: String,
    val bengaliHint: String,
    val widthPx: Int,
    val heightPx: Int
) {
    VIRAL_FB_5_4(
        label = "FB Viral 5:4",
        bengaliHint = "ফুটেজের গায়ে চিকন ফ্রেম",
        widthPx = 1080,
        heightPx = 864
    ),
    SQUARE_1_1(
        label = "1:1 Square",
        bengaliHint = "ফেসবুক স্কয়ার ফ্রেম",
        widthPx = 1080,
        heightPx = 1080
    ),
    PORTRAIT_4_5(
        label = "4:5 Feed",
        bengaliHint = "ফেসবুক লম্বা ফিড",
        widthPx = 1080,
        heightPx = 1350
    ),
    REELS_9_16(
        label = "9:16 Reels",
        bengaliHint = "রিলস ও শর্টস ফ্রেম",
        widthPx = 1080,
        heightPx = 1920
    ),
    ORIGINAL_NO_FRAME(
        label = "Original",
        bengaliHint = "ফ্রেম ছাড়া ক্লিন কাট",
        widthPx = 0,
        heightPx = 0
    )
}

enum class VideoSplitMode(
    val label: String,
    val targetSeconds: Int
) {
    AUTO_BALANCE_3_4("Auto 3–4m", 210),
    FIXED_3_MIN("3 Min", 180),
    FIXED_3_5_MIN("3.5 Min", 210),
    FIXED_4_MIN("4 Min", 240),
    CUSTOM("Custom", 210)
}

enum class BannerBgStyle(
    val label: String,
    val bengaliName: String
) {
    SOLID("Solid", "সলিড কালার"),
    GRADIENT("Gradient", "গ্রেডিয়েন্ট"),
    CINEMA_PATTERN("Pattern", "সিনেমা প্যাটার্ন")
}

enum class FrameDividerStyle(
    val label: String,
    val lineColor: Int
) {
    NONE("None", Color.TRANSPARENT),
    GOLD_LINE("Gold", Color.parseColor("#EAB308")),
    SILVER_GLOW("Silver", Color.parseColor("#CBD5E1")),
    CRIMSON_LINE("Crimson", Color.parseColor("#E11D2E")),
    WHITE_LINE("White", Color.WHITE)
}

enum class WatermarkCorner(val label: String) {
    TOP_RIGHT("উপর-ডান"),
    TOP_LEFT("উপর-বাম"),
    BOTTOM_CENTER("নিচ-মাঝখান"),
    BOTTOM_RIGHT("নিচ-ডান"),
    CENTER_OVERLAY("মাঝখানে ওভারলে"),
    HIDDEN("লুকান")
}

/**
 * 8 viral Facebook Movie Explanation frame presets inspired directly by top Bangla recap pages.
 */
enum class VideoFramePreset(
    val bengaliName: String,
    val englishName: String,
    val topBarColor: Int,
    val bottomBarColor: Int,
    val topTextColor: Int,
    val bottomTextColor: Int,
    val bgStyle: BannerBgStyle,
    val dividerStyle: FrameDividerStyle,
    val textOutline: Boolean,
    val defaultFont: NewsCardFontStyle
) {
    ROYAL_NAVY_GOLD(
        bengaliName = "রয়েল নেভি ও ব্ল্যাক",
        englishName = "Navy Gold",
        topBarColor = Color.parseColor("#10275C"),
        bottomBarColor = Color.parseColor("#0A0B0E"),
        topTextColor = Color.parseColor("#F8FAFC"),
        bottomTextColor = Color.parseColor("#C084FC"),
        bgStyle = BannerBgStyle.CINEMA_PATTERN,
        dividerStyle = FrameDividerStyle.GOLD_LINE,
        textOutline = false,
        defaultFont = NewsCardFontStyle.HIND_SILIGURI
    ),
    MAGENTA_CINEMA(
        bengaliName = "ম্যাজেন্টা সিনেমা",
        englishName = "Magenta Pop",
        topBarColor = Color.parseColor("#B80F5E"),
        bottomBarColor = Color.parseColor("#B80F5E"),
        topTextColor = Color.WHITE,
        bottomTextColor = Color.WHITE,
        bgStyle = BannerBgStyle.SOLID,
        dividerStyle = FrameDividerStyle.NONE,
        textOutline = false,
        defaultFont = NewsCardFontStyle.ANEK_BANGLA
    ),
    MIDNIGHT_BLUE_GLOW(
        bengaliName = "মিডনাইট ব্লু গ্লো",
        englishName = "Midnight Blue",
        topBarColor = Color.parseColor("#092256"),
        bottomBarColor = Color.parseColor("#092256"),
        topTextColor = Color.WHITE,
        bottomTextColor = Color.WHITE,
        bgStyle = BannerBgStyle.GRADIENT,
        dividerStyle = FrameDividerStyle.SILVER_GLOW,
        textOutline = true,
        defaultFont = NewsCardFontStyle.ANEK_BANGLA
    ),
    MAGENTA_TEAL_DUO(
        bengaliName = "ম্যাজেন্টা ও টিল",
        englishName = "Magenta Teal",
        topBarColor = Color.parseColor("#B00E5B"),
        bottomBarColor = Color.parseColor("#0B5A52"),
        topTextColor = Color.WHITE,
        bottomTextColor = Color.WHITE,
        bgStyle = BannerBgStyle.SOLID,
        dividerStyle = FrameDividerStyle.NONE,
        textOutline = false,
        defaultFont = NewsCardFontStyle.HIND_SILIGURI
    ),
    CRIMSON_OBSIDIAN(
        bengaliName = "ক্রিমসন ও ব্ল্যাক",
        englishName = "Crimson Pro",
        topBarColor = Color.parseColor("#9F1239"),
        bottomBarColor = Color.parseColor("#0F1117"),
        topTextColor = Color.WHITE,
        bottomTextColor = Color.parseColor("#FDE047"),
        bgStyle = BannerBgStyle.GRADIENT,
        dividerStyle = FrameDividerStyle.GOLD_LINE,
        textOutline = true,
        defaultFont = NewsCardFontStyle.NOTO_SERIF
    ),
    YELLOW_HYPE(
        bengaliName = "ইয়েলো হাইপ",
        englishName = "Gold Hype",
        topBarColor = Color.parseColor("#FACC15"),
        bottomBarColor = Color.parseColor("#111318"),
        topTextColor = Color.parseColor("#0A0B0E"),
        bottomTextColor = Color.WHITE,
        bgStyle = BannerBgStyle.SOLID,
        dividerStyle = FrameDividerStyle.CRIMSON_LINE,
        textOutline = false,
        defaultFont = NewsCardFontStyle.ANEK_BANGLA
    ),
    EMERALD_THRILLER(
        bengaliName = "পান্না ও ডার্ক",
        englishName = "Emerald Dark",
        topBarColor = Color.parseColor("#065F46"),
        bottomBarColor = Color.parseColor("#0B1120"),
        topTextColor = Color.WHITE,
        bottomTextColor = Color.parseColor("#6EE7B7"),
        bgStyle = BannerBgStyle.CINEMA_PATTERN,
        dividerStyle = FrameDividerStyle.SILVER_GLOW,
        textOutline = false,
        defaultFont = NewsCardFontStyle.MINA
    ),
    PURPLE_SUSPENSE(
        bengaliName = "পার্পল সাসপেন্স",
        englishName = "Royal Purple",
        topBarColor = Color.parseColor("#581C87"),
        bottomBarColor = Color.parseColor("#1E1B4B"),
        topTextColor = Color.parseColor("#FEF08A"),
        bottomTextColor = Color.WHITE,
        bgStyle = BannerBgStyle.GRADIENT,
        dividerStyle = FrameDividerStyle.WHITE_LINE,
        textOutline = true,
        defaultFont = NewsCardFontStyle.TIRO_BANGLA
    )
}

object VideoFramePalettes {
    val barColors: List<Pair<String, Int>> = listOf(
        "Magenta" to Color.parseColor("#B80F5E"),
        "Deep Teal" to Color.parseColor("#0B5A52"),
        "Royal Navy" to Color.parseColor("#10275C"),
        "Midnight Blue" to Color.parseColor("#092256"),
        "Crimson" to Color.parseColor("#B91C1C"),
        "Obsidian" to Color.parseColor("#0A0B0E"),
        "Gold Yellow" to Color.parseColor("#FACC15"),
        "Emerald" to Color.parseColor("#065F46"),
        "Royal Purple" to Color.parseColor("#581C87"),
        "Burnt Orange" to Color.parseColor("#C2410C"),
        "Dark Slate" to Color.parseColor("#1E293B"),
        "Pure White" to Color.parseColor("#F8FAFC")
    )

    val textColors: List<Pair<String, Int>> = listOf(
        "White" to Color.WHITE,
        "Bright Gold" to Color.parseColor("#FDE047"),
        "Lavender" to Color.parseColor("#C084FC"),
        "Cyan Glow" to Color.parseColor("#67E8F9"),
        "Mint" to Color.parseColor("#6EE7B7"),
        "Coral Red" to Color.parseColor("#FDA4AF"),
        "Pure Black" to Color.parseColor("#0A0B0E"),
        "Deep Navy" to Color.parseColor("#0F172A")
    )

    val watermarkColors: List<Pair<String, Int>> = listOf(
        "White" to Color.WHITE,
        "Bright Gold" to Color.parseColor("#FDE047"),
        "Cyan Glow" to Color.parseColor("#38BDF8"),
        "Crimson Red" to Color.parseColor("#FB7185"),
        "Lavender" to Color.parseColor("#C084FC"),
        "Emerald Mint" to Color.parseColor("#34D399"),
        "Warm Amber" to Color.parseColor("#FBBF24"),
        "Silver Mist" to Color.parseColor("#CBD5E1"),
        "Obsidian" to Color.parseColor("#0A0B0E")
    )
}

data class CustomFontItem(
    val displayName: String,
    val filePath: String
)

object ViralBengaliHooks {
    val templates: List<Pair<String, String>> = listOf(
        "রহস্যময় এই শহরে একবার ঢুকলে—" to "জীবন নিয়ে বের হওয়া অসম্ভব!",
        "মেয়েটি জানতেই পারেনি—যে মানুষটিকে" to "বিশ্বাস করেছিল সেই-ই আসল শত্রু!",
        "একটি ছোট্ট ভুলেই বদলে গেল" to "পুরো পরিবারের ভাগ্য! কিন্তু তারপর...",
        "অন্যের বাড়ির গোপন ঘরে লুকিয়ে শোনা—" to "এক সত্য যা সবাইকে চমকে দিল!",
        "হঠাৎ মাঝরাতে দরজায় কড়া নাড়তেই" to "সামনে যা দেখল বিশ্বাস করতে পারল না!",
        "সবাই যাকে বোকা ভাবত—সেই ছেলেটি" to "এক রাতেই বদলে দিল পুরো খেলা!"
    )
}

data class VideoFrameStyleConfig(
    val ratio: VideoFrameRatio = VideoFrameRatio.VIRAL_FB_5_4,
    val preset: VideoFramePreset = VideoFramePreset.MAGENTA_TEAL_DUO,
    val topBarColor: Int = preset.topBarColor,
    val bottomBarColor: Int = preset.bottomBarColor,
    val topTextColor: Int = preset.topTextColor,
    val bottomTextColor: Int = preset.bottomTextColor,
    val bgStyle: BannerBgStyle = preset.bgStyle,
    val dividerStyle: FrameDividerStyle = preset.dividerStyle,
    val textOutlineEnabled: Boolean = preset.textOutline,
    val fontStyle: NewsCardFontStyle = NewsCardFontStyle.BALOO_DA_2,
    val customFontPath: String? = null,
    val barHeightScale: Float = 1.0f,
    val textScale: Float = 1.0f,
    val videoZoom: Float = 1.0f,
    val pageWatermark: String = "",
    val watermarkCorner: WatermarkCorner = WatermarkCorner.TOP_RIGHT,
    val watermarkColor: Int = Color.WHITE,
    val watermarkAlpha: Float = 0.55f,
    val showPartBadge: Boolean = true,
    val partBadgeX: Float = 0.03f,
    val partBadgeY: Float = 0.21f
)

sealed interface PartExportState {
    data object Idle : PartExportState
    data class Exporting(val progressPercent: Int) : PartExportState
    data class Saved(val uri: Uri, val fileName: String) : PartExportState
    data class Error(val message: String) : PartExportState
}

data class VideoPartPlan(
    val partIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val hookEnabled: Boolean = true,
    val hookStartMs: Long = startMs,
    val hookDurationMs: Long = 8_000L,
    val hookReasonBn: String = "ড্রামা ও অডিও পিক অনুযায়ী নির্বাচিত",
    val isAiSuggested: Boolean = false,
    val topText: String = "",
    val bottomText: String = "",
    val thumbnailPath: String? = null,
    val exportState: PartExportState = PartExportState.Idle
) {
    val mainDurationMs: Long get() = (endMs - startMs).coerceAtLeast(1_000L)
    val totalOutputDurationMs: Long
        get() = mainDurationMs + if (hookEnabled) hookDurationMs else 0L
}

data class SourceVideoMetadata(
    val uri: Uri,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int
)

data class AiPartHookSuggestion(
    val hookStartSec: Double,
    val hookReasonBn: String,
    val topHeadlineBn: String,
    val bottomHeadlineBn: String
)
