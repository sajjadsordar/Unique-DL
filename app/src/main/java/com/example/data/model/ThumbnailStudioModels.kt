package com.example.data.model

import android.graphics.Color
import androidx.annotation.FontRes
import com.example.R

enum class ThumbnailFontCategory(val bengaliLabel: String) {
    ALL("সবগুলো (২৬)"),
    VIRAL_BOLD("ভাইরাল বোল্ড"),
    HORROR_THRILLER("হরর ও থ্রিলার"),
    CALLIGRAPHY("ক্যালিগ্রাফি")
}

/**
 * 26 authentic, locally bundled Unicode Bengali fonts (true Bold / ExtraBold / Black / Poster /
 * Horror / Calligraphy weights — NO fake-bold smearing!).
 */
enum class ThumbnailBanglaFont(
    val bengaliName: String,
    val styleTag: String,
    val category: ThumbnailFontCategory,
    @FontRes val fontRes: Int,
    val forceBold: Boolean = false,
    val fakeBold: Boolean = false,
    val scaleX: Float = 1.0f,
    val skewX: Float = 0.0f
) {
    // --- VIRAL YOUTUBE BOLD & HEADLINE ---
    HIND_SILIGURI_BOLD("হিন্দ সিলিগুড়ি বোল্ড", "Ref Bold", ThumbnailFontCategory.VIRAL_BOLD, R.font.hind_siliguri_bold),
    KOHINOOR_BOLD("কোহিনূর বাংলা বোল্ড", "YT Viral", ThumbnailFontCategory.VIRAL_BOLD, R.font.kohinoor_bangla_bold),
    BALOO_EXTRABOLD("বালু দা এক্সট্রাবোল্ড", "Chunky Pro", ThumbnailFontCategory.VIRAL_BOLD, R.font.baloo_da_2_extrabold),
    ANEK_EXTRABOLD("অনেক বাংলা বোল্ড", "Modern Bold", ThumbnailFontCategory.VIRAL_BOLD, R.font.anek_bangla_extrabold),
    NOTO_SANS_BLACK("নোটো স্যান্স ব্ল্যাক", "Ultra Black", ThumbnailFontCategory.VIRAL_BOLD, R.font.noto_sans_bengali_black),
    POTRO_SANS_BOLD("পত্র স্যান্স বোল্ড", "News Bold", ThumbnailFontCategory.VIRAL_BOLD, R.font.potro_sans_bold),
    MAHFUJ_HEADLINE_BOLD("মাহফুজ হেডলাইন", "Tall Poster", ThumbnailFontCategory.VIRAL_BOLD, R.font.mahfuj_headline_bold),
    SHORIF_JONOTA("শরীফ জনতা", "Bangla Pro", ThumbnailFontCategory.VIRAL_BOLD, R.font.shorif_jonota),
    MINA_BOLD("মিনা বোল্ড", "Soft Bold", ThumbnailFontCategory.VIRAL_BOLD, R.font.mina_bold),
    NOTO_SERIF_EXTRABOLD("নোটো সেরিফ বোল্ড", "Movie Serif", ThumbnailFontCategory.VIRAL_BOLD, R.font.noto_serif_bengali_extrabold),

    // --- HORROR & THRILLER DISPLAY ---
    SHORIF_ADOR("শরীফ আদর", "Horror Hero", ThumbnailFontCategory.HORROR_THRILLER, R.font.shorif_ador),
    SEISMIC_SHOCK_BOLD("সিসমিক শক", "Shatter Horror", ThumbnailFontCategory.HORROR_THRILLER, R.font.seismic_shock_bold),
    EKUSHEY_ALOUCIK("একুশে অলৌকিক", "Supernatural", ThumbnailFontCategory.HORROR_THRILLER, R.font.ekushey_aloucik),
    AGNI_HORROR("অগ্নি হরর", "Fiery Horror", ThumbnailFontCategory.HORROR_THRILLER, R.font.agni_horror),
    LI_ADOR_ISPAT("লি আদর ইস্পাত", "Heavy Block", ThumbnailFontCategory.HORROR_THRILLER, R.font.li_ador_ispat),
    ALKATRA_BOLD("আলকাতরা বোল্ড", "Dark Thriller", ThumbnailFontCategory.HORROR_THRILLER, R.font.alkatra_bold),
    ATMA_BOLD("আত্মা ব্রাশ বোল্ড", "Brush Horror", ThumbnailFontCategory.HORROR_THRILLER, R.font.atma_bold),
    HARAPPA_LIPI("হরপ্পা লিপি", "Ancient Dark", ThumbnailFontCategory.HORROR_THRILLER, R.font.harappa_lipi),

    // --- CALLIGRAPHY & CINEMA SCRIPT ---
    CHARU_CHANDAN_BOLD("চারু চন্দন বোল্ড", "Poster Calli", ThumbnailFontCategory.CALLIGRAPHY, R.font.charu_chandan_bold),
    LI_SHAMIM_CHOLONTIKA("লি শামীম চলন্তিকা", "Lipighor Calli", ThumbnailFontCategory.CALLIGRAPHY, R.font.li_shamim_cholontika),
    LI_BADHON_BOLD("লি বাঁধন বর্ণশৈলী", "Bold Calli", ThumbnailFontCategory.CALLIGRAPHY, R.font.li_badhon_bold),
    LI_ZAHIR_RAYHAN("লি জহির রায়হান", "Cinema Script", ThumbnailFontCategory.CALLIGRAPHY, R.font.li_zahir_rayhan),
    SHORIF_SANDWIP("শরীফ সন্দ্বীপ", "Stylish Calli", ThumbnailFontCategory.CALLIGRAPHY, R.font.shorif_sandwip),
    BANGLA_KOLOM_BOLD("বাংলা কলম বোল্ড", "Pen Brush", ThumbnailFontCategory.CALLIGRAPHY, R.font.bangla_kolom_bold),
    GALADA_CALLIGRAPHY("গালাদা ক্যালিগ্রাফি", "Classic Calli", ThumbnailFontCategory.CALLIGRAPHY, R.font.galada),
    TIRO_BANGLA("তিরো বাংলা", "Book Serif", ThumbnailFontCategory.CALLIGRAPHY, R.font.tiro_bangla)
}

/**
 * Curated free online Bangladeshi Unicode fonts available for 1-tap direct download into custom_fonts/.
 */
data class OnlineBanglaFontItem(
    val id: String,
    val bengaliName: String,
    val styleHint: String,
    val fileName: String,
    val downloadUrl: String
)

object OnlineBanglaFontCatalog {
    private const val FAHIM_RAW = "https://raw.githubusercontent.com/fahimscirex/bangla-fonts/main/fonts/Unicode"
    private const val MOAZZEM_RAW = "https://raw.githubusercontent.com/hmoazzem/bangla-fonts/master"

    val fonts: List<OnlineBanglaFontItem> = listOf(
        OnlineBanglaFontItem(
            id = "srabon_brush",
            bengaliName = "শ্রাবণ সজীব ব্রাশ",
            styleHint = "হরর ব্রাশ",
            fileName = "Srabon_Sazib_Brush.ttf",
            downloadUrl = "$FAHIM_RAW/Srabon%20Sajib%20Brush/Srabon%20Sazib%20Brush.ttf"
        ),
        OnlineBanglaFontItem(
            id = "neon_bangla",
            bengaliName = "নিয়ন বাংলা",
            styleHint = "নিয়ন ডিসপ্লে",
            fileName = "Neon_Bangla.otf",
            downloadUrl = "$FAHIM_RAW/Neon%20Bangla/Neon%20Bangla.otf"
        ),
        OnlineBanglaFontItem(
            id = "ekushey_durga_bold",
            bengaliName = "একুশে দুর্গা বোল্ড",
            styleHint = "পোস্টার বোল্ড",
            fileName = "Ekushey_Durga_Bold.ttf",
            downloadUrl = "$FAHIM_RAW/Ekushey%20Durga/Durga_Bold-04-09-2012.ttf"
        ),
        OnlineBanglaFontItem(
            id = "boshonto_bold",
            bengaliName = "বসন্ত বোল্ড",
            styleHint = "ক্লাসিক বোল্ড",
            fileName = "Boshonto_Bold.ttf",
            downloadUrl = "$FAHIM_RAW/Boshonto/Boshonto%20Bold.ttf"
        ),
        OnlineBanglaFontItem(
            id = "bornomala_vintage",
            bengaliName = "বর্ণমালা ভিন্টেজ",
            styleHint = "হরর ভিন্টেজ",
            fileName = "Bornomala_Vintage.ttf",
            downloadUrl = "$FAHIM_RAW/Bornomala%20Vintage/BornomalaVintage.ttf"
        ),
        OnlineBanglaFontItem(
            id = "li_al_quds",
            bengaliName = "লি আল কুদস",
            styleHint = "লিপিঘর স্টাইল",
            fileName = "Li_Al_Quds.ttf",
            downloadUrl = "$FAHIM_RAW/Li%20Al%20Quds/Li%20Al%20Quds.ttf"
        ),
        OnlineBanglaFontItem(
            id = "fn_shorif_lalon",
            bengaliName = "শরীফ লালন",
            styleHint = "ফন্টবিডি ক্যালি",
            fileName = "FN_Shorif_Lalon.ttf",
            downloadUrl = "$FAHIM_RAW/FN%20Shorif%20Lalon/FN%20Shorif%20Lalon.ttf"
        ),
        OnlineBanglaFontItem(
            id = "fn_shorif_bijoy",
            bengaliName = "শরীফ বিজয়",
            styleHint = "হেডলাইন বোল্ড",
            fileName = "FN_Shorif_Bijoy.otf",
            downloadUrl = "$FAHIM_RAW/FN%20Shorif%20Bijoy/FN%20Shorif%20Bijoy%20Reguler.otf"
        ),
        OnlineBanglaFontItem(
            id = "fn_shorif_shadhin",
            bengaliName = "শরীফ স্বাধীন",
            styleHint = "পোস্টার স্টাইল",
            fileName = "FN_Shorif_Shadhin.otf",
            downloadUrl = "$FAHIM_RAW/FN%20Shorif%20Shadhin/FN%20Shorif%20Shadhin%20Uni%20%26%20BE.otf"
        ),
        OnlineBanglaFontItem(
            id = "shorif_suborno",
            bengaliName = "শরীফ সুবর্ণ",
            styleHint = "মডার্ন বোল্ড",
            fileName = "Shorif_Suborno.ttf",
            downloadUrl = "$FAHIM_RAW/Shorif%20Suborno/Shorif%20Suborno.ttf"
        ),
        OnlineBanglaFontItem(
            id = "shorif_boisakhi",
            bengaliName = "শরীফ বৈশাখী",
            styleHint = "ডেকোরেটিভ",
            fileName = "Shorif_Boisakhi.ttf",
            downloadUrl = "$FAHIM_RAW/Shorif%20Boisakhi/Shorif-Boisakhi.ttf"
        ),
        OnlineBanglaFontItem(
            id = "shorif_mitali",
            bengaliName = "শরীফ মিতালী",
            styleHint = "ক্লিন হেডলাইন",
            fileName = "Shorif_Mitali.ttf",
            downloadUrl = "$FAHIM_RAW/Shorif%20Mitali/Shorif%20Mitali%20Regular.ttf"
        ),
        OnlineBanglaFontItem(
            id = "ekushey_amar_desh",
            bengaliName = "একুশে আমার দেশ",
            styleHint = "স্টাইলিশ নিউজ",
            fileName = "Ekushey_Amar_Desh.ttf",
            downloadUrl = "$FAHIM_RAW/Ekushey%20Amar%20Desh/Amar_Desh_31-08-2012.ttf"
        ),
        OnlineBanglaFontItem(
            id = "solaimanlipi",
            bengaliName = "সোলাইমান লিপি",
            styleHint = "ক্লাসিক বাংলা",
            fileName = "SolaimanLipi.ttf",
            downloadUrl = "$MOAZZEM_RAW/SolaimanLipi_20-04-07.ttf"
        ),
        OnlineBanglaFontItem(
            id = "kalpurush",
            bengaliName = "কালপুরুষ",
            styleHint = "স্ট্যান্ডার্ড বাংলা",
            fileName = "Kalpurush.ttf",
            downloadUrl = "$MOAZZEM_RAW/kalpurush.ttf"
        ),
        OnlineBanglaFontItem(
            id = "bensen_handwriting",
            bengaliName = "বেনসেন হ্যান্ডরাইটিং",
            styleHint = "হাতের লেখা",
            fileName = "BenSenHandwriting.ttf",
            downloadUrl = "$MOAZZEM_RAW/BenSenHandwriting.ttf"
        )
    )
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
        defaultY = 0.81f
    ),
    STACKED_BAR_BOTTOM_LEFT(
        bengaliName = "নিচ-বাম ২ বার",
        englishHint = "উপর-নিচ ২ কালার বার",
        usesSolidBoxes = true,
        defaultX = 0.036f,
        defaultY = 0.822f
    ),
    STACKED_BAR_TOP_LEFT(
        bengaliName = "উপর-বাম ২ বার",
        englishHint = "উপরে ২ কালার বার",
        usesSolidBoxes = true,
        defaultX = 0.031f,
        defaultY = 0.172f
    ),
    HORROR_HERO_LEFT(
        bengaliName = "হরর বাম",
        englishHint = "বড় হরর টাইটেল বামে",
        usesSolidBoxes = false,
        defaultX = 0.24f,
        defaultY = 0.50f
    ),
    HORROR_HERO_RIGHT(
        bengaliName = "হরর ডান",
        englishHint = "বড় হরর টাইটেল ডানে",
        usesSolidBoxes = false,
        defaultX = 0.76f,
        defaultY = 0.50f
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
 * 10 exact 1-tap presets pixel-calibrated to all 13 Bangladeshi viral YouTube reference thumbnails,
 * paired with their closest authentic Bold / Kohinoor / Calligraphy / Horror Bengali fonts.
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
    val defaultX: Float,
    val defaultY: Float,
    val defaultTextScale: Float = 1.0f,
    val defaultHeroScale: Float = 2.95f,
    val textOutlineEnabled: Boolean = false,
    val textOutlineColor: Int = Color.BLACK,
    val glossy3DEffect: Boolean = false,
    val shadowIntensity: Float = 0.0f,
    val showCornerBadge: Boolean = false,
    val cornerBadgeTop: String = "থাই",
    val cornerBadgeBottom: String = "হরর",
    val vignetteIntensity: Float = 0.0f
) {
    // Exact match to 20260729, 20260827, 20260902, 20261209_093709, 20261209_094427
    YELLOW_BLACK_SPLIT(
        bengaliName = "ইয়েলো + ব্ল্যাক",
        shortBadge = "Exact Ref",
        layout = ThumbnailLayoutStyle.SPLIT_BAR_BOTTOM,
        sampleLine1 = "শহরে চলে এল",
        sampleLine2 = "ভয়ানক দানবেরা",
        box1BgColor = Color.parseColor("#FFEB00"),
        box1TextColor = Color.parseColor("#000000"),
        box2BgColor = Color.parseColor("#000000"),
        box2TextColor = Color.WHITE,
        borderEnabled = true,
        borderColor = Color.parseColor("#FFEB00"),
        borderThickness = 0.65f,
        font = ThumbnailBanglaFont.HIND_SILIGURI_BOLD,
        kickerFont = ThumbnailBanglaFont.HIND_SILIGURI_BOLD,
        defaultX = 0.50f,
        defaultY = 0.81f,
        defaultTextScale = 1.0f,
        shadowIntensity = 0.0f,
        vignetteIntensity = 0.0f
    ),
    // Exact match to maxresdefault (3) (12): "এক রাতেই পুরো বাড়ি | কালো দেয়ালে বন্ধ!"
    YELLOW_BLUE_SPLIT(
        bengaliName = "ইয়েলো + নীল",
        shortBadge = "Split Blue",
        layout = ThumbnailLayoutStyle.SPLIT_BAR_BOTTOM,
        sampleLine1 = "এক রাতেই পুরো বাড়ি",
        sampleLine2 = "কালো দেয়ালে বন্ধ!",
        box1BgColor = Color.parseColor("#FFEB00"),
        box1TextColor = Color.parseColor("#000000"),
        box2BgColor = Color.parseColor("#0B4399"),
        box2TextColor = Color.WHITE,
        borderEnabled = true,
        borderColor = Color.parseColor("#FFEB00"),
        borderThickness = 0.17f,
        font = ThumbnailBanglaFont.KOHINOOR_BOLD,
        kickerFont = ThumbnailBanglaFont.KOHINOOR_BOLD,
        defaultX = 0.50f,
        defaultY = 0.895f,
        defaultTextScale = 1.04f,
        shadowIntensity = 0.0f,
        vignetteIntensity = 0.0f
    ),
    // Exact match to maxresdefault (3) (9) & (10): bottom-left 2 stacked bars
    STACKED_BOTTOM_LEFT(
        bengaliName = "২ লাইন নিচে",
        shortBadge = "Stack BL",
        layout = ThumbnailLayoutStyle.STACKED_BAR_BOTTOM_LEFT,
        sampleLine1 = "এক রাতেই কোটি টাকার মালিক!",
        sampleLine2 = "কিন্তু ভাগ্যে ছিল ভয়ংকর কিছু!",
        box1BgColor = Color.parseColor("#FFEB00"),
        box1TextColor = Color.parseColor("#000000"),
        box2BgColor = Color.parseColor("#0B4399"),
        box2TextColor = Color.WHITE,
        borderEnabled = true,
        borderColor = Color.parseColor("#FFEB00"),
        borderThickness = 0.17f,
        font = ThumbnailBanglaFont.KOHINOOR_BOLD,
        kickerFont = ThumbnailBanglaFont.KOHINOOR_BOLD,
        defaultX = 0.036f,
        defaultY = 0.822f,
        defaultTextScale = 1.0f,
        shadowIntensity = 0.0f,
        vignetteIntensity = 0.0f
    ),
    // Exact match to maxresdefault (3) (11): top-left 2 stacked bars
    STACKED_TOP_LEFT(
        bengaliName = "২ লাইন উপরে",
        shortBadge = "Stack TL",
        layout = ThumbnailLayoutStyle.STACKED_BAR_TOP_LEFT,
        sampleLine1 = "মেয়েটিকে বাঁচাতে গিয়ে,",
        sampleLine2 = "প্রেমিক নিজেই পড়ল কুমিরের মুখে!",
        box1BgColor = Color.parseColor("#FFEB00"),
        box1TextColor = Color.parseColor("#000000"),
        box2BgColor = Color.parseColor("#0B4399"),
        box2TextColor = Color.WHITE,
        borderEnabled = true,
        borderColor = Color.parseColor("#FFEB00"),
        borderThickness = 0.17f,
        font = ThumbnailBanglaFont.KOHINOOR_BOLD,
        kickerFont = ThumbnailBanglaFont.KOHINOOR_BOLD,
        defaultX = 0.031f,
        defaultY = 0.172f,
        defaultTextScale = 1.0f,
        shadowIntensity = 0.0f,
        vignetteIntensity = 0.0f
    ),
    // Exact match to maxresdefault (3) (13): "অভিশপ্ত" (Black) / "কবর" (Deep Crimson)
    HORROR_KABAR_CRIMSON(
        bengaliName = "অভিশপ্ত কবর",
        shortBadge = "Horror Red",
        layout = ThumbnailLayoutStyle.HORROR_HERO_LEFT,
        sampleLine1 = "অভিশপ্ত",
        sampleLine2 = "কবর",
        box1BgColor = Color.TRANSPARENT,
        box1TextColor = Color.parseColor("#0A0A0C"),
        box2BgColor = Color.TRANSPARENT,
        box2TextColor = Color.parseColor("#9C0808"),
        borderEnabled = false,
        borderColor = Color.parseColor("#9C0808"),
        borderThickness = 0.20f,
        font = ThumbnailBanglaFont.SHORIF_ADOR,
        kickerFont = ThumbnailBanglaFont.LI_SHAMIM_CHOLONTIKA,
        defaultX = 0.29f,
        defaultY = 0.50f,
        defaultTextScale = 1.0f,
        defaultHeroScale = 3.05f,
        textOutlineEnabled = false,
        glossy3DEffect = false,
        shadowIntensity = 0.18f,
        vignetteIntensity = 0.0f
    ),
    // Exact match to maxresdefault (3) (15): "নয়া ব্রিজের" (Black) / "বলি" (3D Glossy Crimson)
    HORROR_BLOOD_3D(
        bengaliName = "ব্লাড ৩ডি হরর",
        shortBadge = "3D Crimson",
        layout = ThumbnailLayoutStyle.HORROR_HERO_LEFT,
        sampleLine1 = "নয়া\nব্রিজের",
        sampleLine2 = "বলি",
        box1BgColor = Color.TRANSPARENT,
        box1TextColor = Color.parseColor("#0A0A0C"),
        box2BgColor = Color.TRANSPARENT,
        box2TextColor = Color.parseColor("#B80000"),
        borderEnabled = false,
        borderColor = Color.parseColor("#B80000"),
        borderThickness = 0.20f,
        font = ThumbnailBanglaFont.CHARU_CHANDAN_BOLD,
        kickerFont = ThumbnailBanglaFont.LI_ZAHIR_RAYHAN,
        defaultX = 0.21f,
        defaultY = 0.50f,
        defaultTextScale = 1.0f,
        defaultHeroScale = 3.10f,
        textOutlineEnabled = false,
        glossy3DEffect = true,
        shadowIntensity = 0.35f,
        vignetteIntensity = 0.0f
    ),
    // Exact match to maxresdefault (3) (16): "দেতি / কালোজাদু" (White) / "গ্রাম" (Neon Yellow)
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
        borderThickness = 0.20f,
        font = ThumbnailBanglaFont.SEISMIC_SHOCK_BOLD,
        kickerFont = ThumbnailBanglaFont.LI_SHAMIM_CHOLONTIKA,
        defaultX = 0.21f,
        defaultY = 0.50f,
        defaultTextScale = 1.0f,
        defaultHeroScale = 2.95f,
        textOutlineEnabled = false,
        textOutlineColor = Color.parseColor("#0A0A0A"),
        glossy3DEffect = false,
        shadowIntensity = 0.72f,
        vignetteIntensity = 0.24f
    ),
    // Exact match to maxresdefault (3) (14): "বুদ্দো পাহাড়ের" (Yellow) / "জীন" (White) + "থাই হরর"
    HORROR_WHITE_THAI(
        bengaliName = "থাই হরর স্ট্যাম্প",
        shortBadge = "Hero + Tag",
        layout = ThumbnailLayoutStyle.HORROR_HERO_LEFT,
        sampleLine1 = "বুদ্দো\nপাহাড়ের",
        sampleLine2 = "জীন",
        box1BgColor = Color.TRANSPARENT,
        box1TextColor = Color.parseColor("#FFEA00"),
        box2BgColor = Color.TRANSPARENT,
        box2TextColor = Color.WHITE,
        borderEnabled = false,
        borderColor = Color.parseColor("#FFEA00"),
        borderThickness = 0.20f,
        font = ThumbnailBanglaFont.SHORIF_ADOR,
        kickerFont = ThumbnailBanglaFont.BALOO_EXTRABOLD,
        defaultX = 0.20f,
        defaultY = 0.50f,
        defaultTextScale = 0.96f,
        defaultHeroScale = 3.10f,
        textOutlineEnabled = false,
        textOutlineColor = Color.parseColor("#0A0A0A"),
        glossy3DEffect = false,
        shadowIntensity = 0.80f,
        showCornerBadge = true,
        cornerBadgeTop = "থাই",
        cornerBadgeBottom = "হরর",
        vignetteIntensity = 0.20f
    ),
    RED_BLACK_THRILLER(
        bengaliName = "লাল + ব্ল্যাক",
        shortBadge = "Thriller",
        layout = ThumbnailLayoutStyle.SPLIT_BAR_BOTTOM,
        sampleLine1 = "এই ঘরে ঢুকলে",
        sampleLine2 = "কেউ আর ফেরে না!",
        box1BgColor = Color.parseColor("#DC2626"),
        box1TextColor = Color.WHITE,
        box2BgColor = Color.parseColor("#000000"),
        box2TextColor = Color.parseColor("#FFEB00"),
        borderEnabled = true,
        borderColor = Color.parseColor("#DC2626"),
        borderThickness = 0.55f,
        font = ThumbnailBanglaFont.BALOO_EXTRABOLD,
        kickerFont = ThumbnailBanglaFont.BALOO_EXTRABOLD,
        defaultX = 0.50f,
        defaultY = 0.81f,
        defaultTextScale = 1.0f,
        shadowIntensity = 0.0f,
        vignetteIntensity = 0.0f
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
        box2TextColor = Color.parseColor("#FFEB00"),
        borderEnabled = true,
        borderColor = Color.parseColor("#F59E0B"),
        borderThickness = 0.20f,
        font = ThumbnailBanglaFont.NOTO_SANS_BLACK,
        kickerFont = ThumbnailBanglaFont.HIND_SILIGURI_BOLD,
        defaultX = 0.50f,
        defaultY = 0.83f,
        defaultTextScale = 1.0f,
        textOutlineEnabled = true,
        textOutlineColor = Color.parseColor("#08080A"),
        shadowIntensity = 0.80f,
        vignetteIntensity = 0.40f
    )
}

object ThumbnailColorPalettes {
    val boxColors: List<Pair<String, Int>> = listOf(
        "Viral Yellow" to Color.parseColor("#FFEB00"),
        "Gold Yellow" to Color.parseColor("#FFE600"),
        "Pure Black" to Color.parseColor("#000000"),
        "Royal Blue" to Color.parseColor("#0B4399"),
        "Deep Navy" to Color.parseColor("#092256"),
        "Crimson Red" to Color.parseColor("#DC2626"),
        "Blood Maroon" to Color.parseColor("#9C0808"),
        "Pure White" to Color.WHITE,
        "Emerald" to Color.parseColor("#047857"),
        "Hot Magenta" to Color.parseColor("#BE185D"),
        "Flame Orange" to Color.parseColor("#EA580C"),
        "Royal Purple" to Color.parseColor("#6D28D9"),
        "Electric Cyan" to Color.parseColor("#0284C7"),
        "No Box" to Color.TRANSPARENT
    )

    val textColors: List<Pair<String, Int>> = listOf(
        "Pure Black" to Color.parseColor("#000000"),
        "Pure White" to Color.WHITE,
        "Viral Yellow" to Color.parseColor("#FFEB00"),
        "Neon Lime" to Color.parseColor("#EEFF00"),
        "Blood Red" to Color.parseColor("#B80000"),
        "Deep Crimson" to Color.parseColor("#9C0808"),
        "Gold Amber" to Color.parseColor("#FBBF24"),
        "Cyan Glow" to Color.parseColor("#38BDF8"),
        "Royal Blue" to Color.parseColor("#0B4399"),
        "Mint Glow" to Color.parseColor("#34D399"),
        "Coral Pink" to Color.parseColor("#FB7185"),
        "Lavender" to Color.parseColor("#D8B4FE")
    )

    val borderColors: List<Pair<String, Int>> = listOf(
        "Viral Yellow" to Color.parseColor("#FFEB00"),
        "Crimson Red" to Color.parseColor("#E11D2E"),
        "Pure White" to Color.WHITE,
        "Royal Blue" to Color.parseColor("#0B4399"),
        "Gold" to Color.parseColor("#F59E0B"),
        "Neon Lime" to Color.parseColor("#A3E635"),
        "Cyan" to Color.parseColor("#06B6D4"),
        "Hot Pink" to Color.parseColor("#EC4899"),
        "Pure Black" to Color.parseColor("#000000")
    )

    val quickBanglaSamples: List<Pair<String, String>> = listOf(
        "শহরে চলে এল" to "ভয়ানক দানবেরা",
        "এই দানব থেকে" to "কেউ রক্ষা পায় না",
        "এই দানব থেকে" to "পালানো অসম্ভব",
        "জীবন্ত হয়ে গেল" to "অভিশপ্ত পুতুল",
        "এক রাতেই পুরো বাড়ি" to "কালো দেয়ালে বন্ধ!",
        "এক রাতেই কোটি টাকার মালিক!" to "কিন্তু ভাগ্যে ছিল ভয়ংকর কিছু!",
        "মেয়েটিকে বাঁচাতে গিয়ে," to "প্রেমিক নিজেই পড়ল কুমিরের মুখে!",
        "অভিশপ্ত" to "কবর",
        "নয়া\nব্রিজের" to "বলি",
        "বুদ্দো\nপাহাড়ের" to "জীন"
    )
}

data class ThumbnailExtraTextLayer(
    val id: String = java.util.UUID.randomUUID().toString(),
    val text: String = "ভয়ংকর সত্য ঘটনা!",
    val x: Float = 0.50f,
    val y: Float = 0.24f,
    val font: ThumbnailBanglaFont = ThumbnailBanglaFont.SHORIF_ADOR,
    val customFontPath: String? = null,
    val sizeScale: Float = 1.0f,
    val textColor: Int = Color.parseColor("#FFEB00"),
    val bgColor: Int = Color.TRANSPARENT,
    val outlineEnabled: Boolean = true,
    val outlineColor: Int = Color.BLACK,
    val shadowIntensity: Float = 0.65f,
    val rotationDeg: Float = 0f
)

data class SavedThumbnailProject(
    val id: String,
    val title: String,
    val updatedAtMs: Long,
    val layoutName: String,
    val previewPath: String?,
    val hasPhoto: Boolean,
    val extraLayerCount: Int
)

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
    val textScale: Float = preset.defaultTextScale,
    val heroWordScale: Float = preset.defaultHeroScale,
    val boxAutoFit: Boolean = true,
    val manualBoxWidthRatio: Float = 0.78f,
    val boxHeightScale: Float = 1.0f,
    val boxCornerRadius: Float = 0f,
    val boxPaddingScale: Float = 1.0f,
    val textOutlineEnabled: Boolean = preset.textOutlineEnabled,
    val textOutlineColor: Int = preset.textOutlineColor,
    val shadowIntensity: Float = preset.shadowIntensity,
    val glossy3DEffect: Boolean = preset.glossy3DEffect,
    val textBlockX: Float = preset.defaultX,
    val textBlockY: Float = preset.defaultY,
    val showCornerBadge: Boolean = preset.showCornerBadge,
    val cornerBadgeTop: String = preset.cornerBadgeTop,
    val cornerBadgeBottom: String = preset.cornerBadgeBottom,
    val cornerBadgeTopColor: Int = Color.parseColor("#FFEA00"),
    val cornerBadgeBottomColor: Int = Color.WHITE,
    val photoZoom: Float = 1.0f,
    val photoOffsetX: Float = 0.5f,
    val photoOffsetY: Float = 0.5f,
    val photoContrast: Float = 1.0f,
    val photoSaturation: Float = 1.0f,
    val vignetteIntensity: Float = preset.vignetteIntensity,
    val watermarkText: String = "",
    val watermarkColor: Int = Color.WHITE,
    val watermarkAlpha: Float = 0.45f,
    val extraTextLayers: List<ThumbnailExtraTextLayer> = emptyList()
)
