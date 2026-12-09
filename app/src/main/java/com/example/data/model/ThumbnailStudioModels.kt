package com.example.data.model

import android.graphics.Color
import androidx.annotation.FontRes
import com.example.R

/**
 * 16 distinct Bengali display typography styles built on all 10 locally bundled Bengali Google Fonts,
 * including condensed poster, heavy horror, calligraphy slant, and wide cinema treatments.
 */
enum class ThumbnailBanglaFont(
    val bengaliName: String,
    val styleTag: String,
    @FontRes val fontRes: Int,
    val forceBold: Boolean = true,
    val fakeBold: Boolean = false,
    val scaleX: Float = 1.0f,
    val skewX: Float = 0.0f
) {
    BALOO_POSTER("বালু দা পোস্টার", "Heavy Viral", R.font.baloo_da_2, true, true, 1.0f, 0f),
    ANEK_BOLD("অনেক বাংলা", "YT Bold", R.font.anek_bangla, true, true, 1.0f, 0f),
    HIND_SHARP("হিন্দ সিলিগুড়ি", "Sharp News", R.font.hind_siliguri, true, true, 1.0f, 0f),
    NOTO_SANS_BLACK("নোটো ব্ল্যাক", "Ultra Clean", R.font.noto_sans_bengali, true, true, 1.02f, 0f),
    ALKATRA_HORROR("আলকাতরা হরর", "Horror Display", R.font.alkatra, true, true, 1.0f, 0f),
    GALADA_CALLIGRAPHY("গালাদা", "Calligraphy", R.font.galada, false, true, 1.02f, 0f),
    ATMA_BRUSH("আত্মা ব্রাশ", "Horror Brush", R.font.atma, true, true, 1.0f, 0f),
    NOTO_SERIF_CINEMA("নোটো সেরিফ", "Movie Serif", R.font.noto_serif_bengali, true, true, 1.0f, 0f),
    TIRO_BANGLA("তিরো বাংলা", "Classic Book", R.font.tiro_bangla, false, true, 1.0f, 0f),
    MINA_ROUND("মিনা রাউন্ড", "Soft Bold", R.font.mina, true, true, 1.0f, 0f),
    POSTER_CONDENSED("পোস্টার টল", "Condensed", R.font.anek_bangla, true, true, 0.86f, 0f),
    HORROR_SLANT("হরর স্ল্যান্ট", "Dark Italic", R.font.alkatra, true, true, 0.96f, -0.18f),
    THRILLER_WIDE("থ্রিলার ওয়াইড", "Cinema Wide", R.font.baloo_da_2, true, true, 1.13f, 0f),
    BLOOD_BRUSH_SLANT("ব্লাড ব্রাশ", "Action Slant", R.font.atma, true, true, 0.95f, -0.15f),
    CALLIGRAPHY_TALL("ক্যালিগ্রাফি প্রো", "Tall Script", R.font.galada, false, true, 0.90f, -0.10f),
    NEWS_CONDENSED("নিউজ হেডলাইন", "Compact Bold", R.font.hind_siliguri, true, true, 0.88f, 0f)
}

/**
 * 6 replica-accurate YouTube Movie Explanation thumbnail layouts (16:9 1280x720).
 */
enum class ThumbnailLayoutStyle(
    val bengaliName: String,
    val englishHint: String,
    val usesSolidBoxes: Boolean,
    val defaultX: Float,
    val defaultY: Float
) {
    SPLIT_BAR_BOTTOM(
        bengaliName = "স্প্লিট বার",
        englishHint = "পাশাপাশি ২ কালার বার",
        usesSolidBoxes = true,
        defaultX = 0.50f,
        defaultY = 0.88f
    ),
    STACKED_BAR_BOTTOM_LEFT(
        bengaliName = "নিচ-বাম ২ বার",
        englishHint = "উপর-নিচ ২ কালার বার",
        usesSolidBoxes = true,
        defaultX = 0.045f,
        defaultY = 0.84f
    ),
    STACKED_BAR_TOP_LEFT(
        bengaliName = "উপর-বাম ২ বার",
        englishHint = "উপরে ২ কালার বার",
        usesSolidBoxes = true,
        defaultX = 0.045f,
        defaultY = 0.14f
    ),
    HORROR_HERO_LEFT(
        bengaliName = "হরর বাম",
        englishHint = "বড় হরর টাইটেল বামে",
        usesSolidBoxes = false,
        defaultX = 0.24f,
        defaultY = 0.52f
    ),
    HORROR_HERO_RIGHT(
        bengaliName = "হরর ডান",
        englishHint = "বড় হরর টাইটেল ডানে",
        usesSolidBoxes = false,
        defaultX = 0.76f,
        defaultY = 0.52f
    ),
    CINEMA_DUAL_BOTTOM(
        bengaliName = "সিনেমা হেডলাইন",
        englishHint = "নিচে বড় ২ রঙের লেখা",
        usesSolidBoxes = false,
        defaultX = 0.50f,
        defaultY = 0.83f
    )
}

/**
 * 9 1-tap presets replicating Bangladeshi viral YouTube Movie Recap & Horror thumbnails.
 */
enum class ThumbnailPreset(
    val bengaliName: String,
    val shortBadge: String,
    val layout: ThumbnailLayoutStyle,
    val sampleLine1: String,
    val sampleLine2: String,
    val box1BgColor: Int,
    val box1TextColor: Int,
    val box2BgColor: Int,
    val box2TextColor: Int,
    val borderEnabled: Boolean,
    val borderColor: Int,
    val borderThickness: Float,
    val font: ThumbnailBanglaFont,
    val kickerFont: ThumbnailBanglaFont,
    val textOutlineEnabled: Boolean,
    val textOutlineColor: Int,
    val glossy3DEffect: Boolean,
    val shadowIntensity: Float,
    val showCornerBadge: Boolean = false,
    val cornerBadgeTop: String = "থাই",
    val cornerBadgeBottom: String = "হরর",
    val vignetteIntensity: Float = 0.16f
) {
    YELLOW_BLACK_SPLIT(
        bengaliName = "ইয়েলো + ব্ল্যাক",
        shortBadge = "Split Pro",
        layout = ThumbnailLayoutStyle.SPLIT_BAR_BOTTOM,
        sampleLine1 = "শহরে চলে এল",
        sampleLine2 = "ভয়ানক দানবেরা",
        box1BgColor = Color.parseColor("#FFE600"),
        box1TextColor = Color.parseColor("#0A0A0A"),
        box2BgColor = Color.parseColor("#08080A"),
        box2TextColor = Color.WHITE,
        borderEnabled = true,
        borderColor = Color.parseColor("#FFE600"),
        borderThickness = 0.42f,
        font = ThumbnailBanglaFont.BALOO_POSTER,
        kickerFont = ThumbnailBanglaFont.BALOO_POSTER,
        textOutlineEnabled = false,
        textOutlineColor = Color.BLACK,
        glossy3DEffect = false,
        shadowIntensity = 0.35f,
        vignetteIntensity = 0.10f
    ),
    YELLOW_BLUE_SPLIT(
        bengaliName = "ইয়েলো + নীল",
        shortBadge = "Split Blue",
        layout = ThumbnailLayoutStyle.SPLIT_BAR_BOTTOM,
        sampleLine1 = "এক রাতেই পুরো বাড়ি",
        sampleLine2 = "কালো দেয়ালে বন্ধ!",
        box1BgColor = Color.parseColor("#FFEB00"),
        box1TextColor = Color.parseColor("#0A0A0A"),
        box2BgColor = Color.parseColor("#0D47A1"),
        box2TextColor = Color.WHITE,
        borderEnabled = true,
        borderColor = Color.parseColor("#FFEB00"),
        borderThickness = 0.28f,
        font = ThumbnailBanglaFont.ANEK_BOLD,
        kickerFont = ThumbnailBanglaFont.ANEK_BOLD,
        textOutlineEnabled = false,
        textOutlineColor = Color.BLACK,
        glossy3DEffect = false,
        shadowIntensity = 0.35f,
        vignetteIntensity = 0.10f
    ),
    STACKED_BOTTOM_LEFT(
        bengaliName = "২ লাইন নিচে",
        shortBadge = "Stack BL",
        layout = ThumbnailLayoutStyle.STACKED_BAR_BOTTOM_LEFT,
        sampleLine1 = "এক রাতেই কোটি টাকার মালিক!",
        sampleLine2 = "কিন্তু ভাগ্যে ছিল ভয়ংকর কিছু!",
        box1BgColor = Color.parseColor("#FFEB00"),
        box1TextColor = Color.parseColor("#0A0A0A"),
        box2BgColor = Color.parseColor("#0D47A1"),
        box2TextColor = Color.WHITE,
        borderEnabled = true,
        borderColor = Color.parseColor("#FFEB00"),
        borderThickness = 0.25f,
        font = ThumbnailBanglaFont.ANEK_BOLD,
        kickerFont = ThumbnailBanglaFont.ANEK_BOLD,
        textOutlineEnabled = false,
        textOutlineColor = Color.BLACK,
        glossy3DEffect = false,
        shadowIntensity = 0.35f,
        vignetteIntensity = 0.10f
    ),
    STACKED_TOP_LEFT(
        bengaliName = "২ লাইন উপরে",
        shortBadge = "Stack TL",
        layout = ThumbnailLayoutStyle.STACKED_BAR_TOP_LEFT,
        sampleLine1 = "মেয়েটিকে বাঁচাতে গিয়ে,",
        sampleLine2 = "প্রেমিক নিজেই পড়ল কুমিরের মুখে!",
        box1BgColor = Color.parseColor("#FFEB00"),
        box1TextColor = Color.parseColor("#0A0A0A"),
        box2BgColor = Color.parseColor("#0D47A1"),
        box2TextColor = Color.WHITE,
        borderEnabled = true,
        borderColor = Color.parseColor("#FFEB00"),
        borderThickness = 0.25f,
        font = ThumbnailBanglaFont.ANEK_BOLD,
        kickerFont = ThumbnailBanglaFont.ANEK_BOLD,
        textOutlineEnabled = false,
        textOutlineColor = Color.BLACK,
        glossy3DEffect = false,
        shadowIntensity = 0.35f,
        vignetteIntensity = 0.08f
    ),
    HORROR_BLOOD_3D(
        bengaliName = "ব্লাড ৩ডি হরর",
        shortBadge = "3D Crimson",
        layout = ThumbnailLayoutStyle.HORROR_HERO_LEFT,
        sampleLine1 = "নয়া ব্রিজের",
        sampleLine2 = "বলি",
        box1BgColor = Color.TRANSPARENT,
        box1TextColor = Color.parseColor("#0D0D0F"),
        box2BgColor = Color.TRANSPARENT,
        box2TextColor = Color.parseColor("#C00000"),
        borderEnabled = false,
        borderColor = Color.parseColor("#C00000"),
        borderThickness = 0.25f,
        font = ThumbnailBanglaFont.ALKATRA_HORROR,
        kickerFont = ThumbnailBanglaFont.GALADA_CALLIGRAPHY,
        textOutlineEnabled = false,
        textOutlineColor = Color.WHITE,
        glossy3DEffect = true,
        shadowIntensity = 0.55f,
        vignetteIntensity = 0.14f
    ),
    HORROR_NEON_GRAM(
        bengaliName = "নিয়ন হরর গ্রাম",
        shortBadge = "Neon Yellow",
        layout = ThumbnailLayoutStyle.HORROR_HERO_LEFT,
        sampleLine1 = "দেতি\nকালোজাদু",
        sampleLine2 = "গ্রাম",
        box1BgColor = Color.TRANSPARENT,
        box1TextColor = Color.WHITE,
        box2BgColor = Color.TRANSPARENT,
        box2TextColor = Color.parseColor("#EEFF00"),
        borderEnabled = false,
        borderColor = Color.parseColor("#EEFF00"),
        borderThickness = 0.25f,
        font = ThumbnailBanglaFont.ATMA_BRUSH,
        kickerFont = ThumbnailBanglaFont.GALADA_CALLIGRAPHY,
        textOutlineEnabled = true,
        textOutlineColor = Color.parseColor("#0A0A0A"),
        glossy3DEffect = false,
        shadowIntensity = 0.85f,
        vignetteIntensity = 0.36f
    ),
    HORROR_WHITE_THAI(
        bengaliName = "থাই হরর স্ট্যাম্প",
        shortBadge = "Hero + Tag",
        layout = ThumbnailLayoutStyle.HORROR_HERO_LEFT,
        sampleLine1 = "বুদ্দো পাহাড়ের",
        sampleLine2 = "জীন",
        box1BgColor = Color.TRANSPARENT,
        box1TextColor = Color.parseColor("#FFEA00"),
        box2BgColor = Color.TRANSPARENT,
        box2TextColor = Color.WHITE,
        borderEnabled = false,
        borderColor = Color.parseColor("#FFEA00"),
        borderThickness = 0.25f,
        font = ThumbnailBanglaFont.GALADA_CALLIGRAPHY,
        kickerFont = ThumbnailBanglaFont.BALOO_POSTER,
        textOutlineEnabled = true,
        textOutlineColor = Color.parseColor("#0A0A0A"),
        glossy3DEffect = false,
        shadowIntensity = 0.90f,
        showCornerBadge = true,
        cornerBadgeTop = "থাই",
        cornerBadgeBottom = "হরর",
        vignetteIntensity = 0.32f
    ),
    RED_BLACK_THRILLER(
        bengaliName = "লাল + ব্ল্যাক",
        shortBadge = "Thriller",
        layout = ThumbnailLayoutStyle.SPLIT_BAR_BOTTOM,
        sampleLine1 = "এই ঘরে ঢুকলে",
        sampleLine2 = "কেউ আর ফেরে না!",
        box1BgColor = Color.parseColor("#DC2626"),
        box1TextColor = Color.WHITE,
        box2BgColor = Color.parseColor("#0A0A0D"),
        box2TextColor = Color.parseColor("#FFE600"),
        borderEnabled = true,
        borderColor = Color.parseColor("#DC2626"),
        borderThickness = 0.36f,
        font = ThumbnailBanglaFont.BALOO_POSTER,
        kickerFont = ThumbnailBanglaFont.BALOO_POSTER,
        textOutlineEnabled = false,
        textOutlineColor = Color.BLACK,
        glossy3DEffect = false,
        shadowIntensity = 0.45f,
        vignetteIntensity = 0.16f
    ),
    CINEMA_GOLD_GLOW(
        bengaliName = "সিনেমা গোল্ড",
        shortBadge = "Cinema Glow",
        layout = ThumbnailLayoutStyle.CINEMA_DUAL_BOTTOM,
        sampleLine1 = "অভিশপ্ত বাড়ির",
        sampleLine2 = "ভয়ংকর গোপন রহস্য!",
        box1BgColor = Color.TRANSPARENT,
        box1TextColor = Color.WHITE,
        box2BgColor = Color.TRANSPARENT,
        box2TextColor = Color.parseColor("#FFE600"),
        borderEnabled = true,
        borderColor = Color.parseColor("#F59E0B"),
        borderThickness = 0.22f,
        font = ThumbnailBanglaFont.BALOO_POSTER,
        kickerFont = ThumbnailBanglaFont.HIND_SHARP,
        textOutlineEnabled = true,
        textOutlineColor = Color.parseColor("#08080A"),
        glossy3DEffect = false,
        shadowIntensity = 0.85f,
        vignetteIntensity = 0.48f
    )
}

object ThumbnailColorPalettes {
    val boxColors: List<Pair<String, Int>> = listOf(
        "Viral Yellow" to Color.parseColor("#FFE600"),
        "Bright Lemon" to Color.parseColor("#FFEB00"),
        "Pure Black" to Color.parseColor("#08080A"),
        "Royal Blue" to Color.parseColor("#0D47A1"),
        "Deep Navy" to Color.parseColor("#092256"),
        "Crimson Red" to Color.parseColor("#DC2626"),
        "Blood Maroon" to Color.parseColor("#990000"),
        "Pure White" to Color.WHITE,
        "Emerald" to Color.parseColor("#047857"),
        "Hot Magenta" to Color.parseColor("#BE185D"),
        "Flame Orange" to Color.parseColor("#EA580C"),
        "Royal Purple" to Color.parseColor("#6D28D9"),
        "Electric Cyan" to Color.parseColor("#0284C7"),
        "No Box" to Color.TRANSPARENT
    )

    val textColors: List<Pair<String, Int>> = listOf(
        "Pure Black" to Color.parseColor("#08080A"),
        "Pure White" to Color.WHITE,
        "Viral Yellow" to Color.parseColor("#FFE600"),
        "Neon Lime" to Color.parseColor("#EEFF00"),
        "Blood Red" to Color.parseColor("#C00000"),
        "Bright Red" to Color.parseColor("#FF1E2D"),
        "Gold Amber" to Color.parseColor("#FBBF24"),
        "Cyan Glow" to Color.parseColor("#38BDF8"),
        "Royal Blue" to Color.parseColor("#1D4ED8"),
        "Mint Glow" to Color.parseColor("#34D399"),
        "Coral Pink" to Color.parseColor("#FB7185"),
        "Lavender" to Color.parseColor("#D8B4FE")
    )

    val borderColors: List<Pair<String, Int>> = listOf(
        "Viral Yellow" to Color.parseColor("#FFE600"),
        "Crimson Red" to Color.parseColor("#E11D2E"),
        "Pure White" to Color.WHITE,
        "Royal Blue" to Color.parseColor("#1D4ED8"),
        "Gold" to Color.parseColor("#F59E0B"),
        "Neon Lime" to Color.parseColor("#A3E635"),
        "Cyan" to Color.parseColor("#06B6D4"),
        "Hot Pink" to Color.parseColor("#EC4899"),
        "Pure Black" to Color.parseColor("#0A0A0D")
    )

    val quickBanglaSamples: List<Pair<String, String>> = listOf(
        "শহরে চলে এল" to "ভয়ানক দানবেরা",
        "এই দানব থেকে" to "কেউ রক্ষা পায় না",
        "এক রাতেই পুরো বাড়ি" to "কালো দেয়ালে বন্ধ!",
        "এক রাতেই কোটি টাকার মালিক!" to "কিন্তু ভাগ্যে ছিল ভয়ংকর কিছু!",
        "মেয়েটিকে বাঁচাতে গিয়ে," to "প্রেমিক নিজেই পড়ল কুমিরের মুখে!",
        "অভিশপ্ত" to "কবর",
        "নয়া ব্রিজের" to "বলি",
        "বুদ্দো পাহাড়ের" to "জীন"
    )
}

data class ThumbnailStudioConfig(
    val preset: ThumbnailPreset = ThumbnailPreset.YELLOW_BLACK_SPLIT,
    val layout: ThumbnailLayoutStyle = preset.layout,
    val primaryText: String = preset.sampleLine1,
    val secondaryText: String = preset.sampleLine2,
    val box1BgColor: Int = preset.box1BgColor,
    val box1TextColor: Int = preset.box1TextColor,
    val box2BgColor: Int = preset.box2BgColor,
    val box2TextColor: Int = preset.box2TextColor,
    val borderEnabled: Boolean = preset.borderEnabled,
    val borderColor: Int = preset.borderColor,
    val borderThickness: Float = preset.borderThickness,
    val font: ThumbnailBanglaFont = preset.font,
    val kickerFont: ThumbnailBanglaFont = preset.kickerFont,
    val customFontPath: String? = null,
    val textScale: Float = 1.0f,
    val heroWordScale: Float = 2.35f,
    val boxCornerRadius: Float = 0f,
    val boxPaddingScale: Float = 1.0f,
    val textOutlineEnabled: Boolean = preset.textOutlineEnabled,
    val textOutlineColor: Int = preset.textOutlineColor,
    val shadowIntensity: Float = preset.shadowIntensity,
    val glossy3DEffect: Boolean = preset.glossy3DEffect,
    val textBlockX: Float = preset.layout.defaultX,
    val textBlockY: Float = preset.layout.defaultY,
    val showCornerBadge: Boolean = preset.showCornerBadge,
    val cornerBadgeTop: String = preset.cornerBadgeTop,
    val cornerBadgeBottom: String = preset.cornerBadgeBottom,
    val cornerBadgeTopColor: Int = Color.parseColor("#FFEA00"),
    val cornerBadgeBottomColor: Int = Color.WHITE,
    val photoZoom: Float = 1.0f,
    val photoOffsetX: Float = 0.5f,
    val photoOffsetY: Float = 0.5f,
    val photoContrast: Float = 1.06f,
    val photoSaturation: Float = 1.08f,
    val vignetteIntensity: Float = preset.vignetteIntensity,
    val watermarkText: String = "",
    val watermarkColor: Int = Color.WHITE,
    val watermarkAlpha: Float = 0.45f
)
