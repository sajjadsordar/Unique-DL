package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import androidx.annotation.FontRes
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.util.IslamicBackdropPainter.darkenColor
import com.example.util.IslamicBackdropPainter.withAlpha
import kotlin.math.abs

/**
 * 8 curated Islamic & Editorial Color Themes spanning dark jewel tones and crisp daylight parchment.
 */
enum class NewsCardColorTheme(
    val bengaliName: String,
    val englishName: String,
    val isLight: Boolean,
    val bgTop: Int,
    val bgMid: Int,
    val bgBottom: Int,
    val cardSurface: Int,
    val accent: Int,
    val accentSecondary: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val pillText: Int,
    val sceneSkyTop: Int,
    val sceneSkyMid: Int,
    val sceneSkyHorizon: Int,
    val photoMoodHint: String
) {
    EMERALD_GOLD(
        bengaliName = "মসজিদ সবুজ",
        englishName = "Emerald Gold",
        isLight = false,
        bgTop = Color.parseColor("#041F17"),
        bgMid = Color.parseColor("#0A3327"),
        bgBottom = Color.parseColor("#031510"),
        cardSurface = Color.parseColor("#0C3A2C"),
        accent = Color.parseColor("#EAB308"),
        accentSecondary = Color.parseColor("#34D399"),
        textPrimary = Color.parseColor("#F8FAFC"),
        textSecondary = Color.parseColor("#CBD5E1"),
        pillText = Color.parseColor("#052119"),
        sceneSkyTop = Color.parseColor("#041B15"),
        sceneSkyMid = Color.parseColor("#0D3B2E"),
        sceneSkyHorizon = Color.parseColor("#B58122"),
        photoMoodHint = "deep emerald twilight sky, warm golden lantern light, serene Islamic elegance"
    ),
    MIDNIGHT_SAPPHIRE(
        bengaliName = "রাতের নীল",
        englishName = "Midnight Blue",
        isLight = false,
        bgTop = Color.parseColor("#091326"),
        bgMid = Color.parseColor("#13264A"),
        bgBottom = Color.parseColor("#060D1A"),
        cardSurface = Color.parseColor("#122342"),
        accent = Color.parseColor("#FBBF24"),
        accentSecondary = Color.parseColor("#60A5FA"),
        textPrimary = Color.parseColor("#F8FAFC"),
        textSecondary = Color.parseColor("#CBD5E1"),
        pillText = Color.parseColor("#091326"),
        sceneSkyTop = Color.parseColor("#071022"),
        sceneSkyMid = Color.parseColor("#18325E"),
        sceneSkyHorizon = Color.parseColor("#C78B36"),
        photoMoodHint = "starry royal sapphire night sky, luminous crescent moon glow, calm peaceful atmosphere"
    ),
    WARM_PARCHMENT(
        bengaliName = "ক্রিম পার্সমেন্ট",
        englishName = "Warm Ivory",
        isLight = true,
        bgTop = Color.parseColor("#FAF6EE"),
        bgMid = Color.parseColor("#F1E8D8"),
        bgBottom = Color.parseColor("#E7DAC4"),
        cardSurface = Color.parseColor("#FFFDF9"),
        accent = Color.parseColor("#0F513D"),
        accentSecondary = Color.parseColor("#B45309"),
        textPrimary = Color.parseColor("#1C1917"),
        textSecondary = Color.parseColor("#57534E"),
        pillText = Color.parseColor("#FFFFFF"),
        sceneSkyTop = Color.parseColor("#2A4D43"),
        sceneSkyMid = Color.parseColor("#7D8A74"),
        sceneSkyHorizon = Color.parseColor("#E6BA7A"),
        photoMoodHint = "soft warm golden morning sunlight, sunlit cream stone arches, peaceful ivory daylight glow"
    ),
    DESERT_AMBER(
        bengaliName = "সোনালী গোধূলি",
        englishName = "Desert Amber",
        isLight = false,
        bgTop = Color.parseColor("#1E1108"),
        bgMid = Color.parseColor("#351D0E"),
        bgBottom = Color.parseColor("#140B05"),
        cardSurface = Color.parseColor("#2B170B"),
        accent = Color.parseColor("#F59E0B"),
        accentSecondary = Color.parseColor("#FDE68A"),
        textPrimary = Color.parseColor("#FFFBEB"),
        textSecondary = Color.parseColor("#E7D5B9"),
        pillText = Color.parseColor("#1E1108"),
        sceneSkyTop = Color.parseColor("#22120B"),
        sceneSkyMid = Color.parseColor("#6E3219"),
        sceneSkyHorizon = Color.parseColor("#E89B3C"),
        photoMoodHint = "warm golden-hour desert sunset, amber sunlight rays, tranquil bronze twilight"
    ),
    PEARL_SAGE(
        bengaliName = "সফট সেইজ",
        englishName = "Pearl Sage",
        isLight = true,
        bgTop = Color.parseColor("#EFF5F1"),
        bgMid = Color.parseColor("#E1ECE5"),
        bgBottom = Color.parseColor("#D4E4DA"),
        cardSurface = Color.parseColor("#FBFDFC"),
        accent = Color.parseColor("#0E4F52"),
        accentSecondary = Color.parseColor("#B45309"),
        textPrimary = Color.parseColor("#0F2421"),
        textSecondary = Color.parseColor("#47625D"),
        pillText = Color.parseColor("#FFFFFF"),
        sceneSkyTop = Color.parseColor("#1B4347"),
        sceneSkyMid = Color.parseColor("#4D7C79"),
        sceneSkyHorizon = Color.parseColor("#D9B882"),
        photoMoodHint = "serene misty green valley at dawn, gentle pastel morning light, calm nature photography"
    ),
    ROYAL_MAROON(
        bengaliName = "রয়্যাল মেরুন",
        englishName = "Royal Maroon",
        isLight = false,
        bgTop = Color.parseColor("#200912"),
        bgMid = Color.parseColor("#3A1120"),
        bgBottom = Color.parseColor("#14050B"),
        cardSurface = Color.parseColor("#2E0D19"),
        accent = Color.parseColor("#F3C668"),
        accentSecondary = Color.parseColor("#FB7185"),
        textPrimary = Color.parseColor("#FFF5F7"),
        textSecondary = Color.parseColor("#E5C7CF"),
        pillText = Color.parseColor("#200912"),
        sceneSkyTop = Color.parseColor("#1F0812"),
        sceneSkyMid = Color.parseColor("#54192C"),
        sceneSkyHorizon = Color.parseColor("#D69148"),
        photoMoodHint = "rich burgundy dusk sky, warm champagne gold lantern lighting, regal architectural mood"
    ),
    TEAL_OASIS(
        bengaliName = "টিল ওয়েসিস",
        englishName = "Teal Oasis",
        isLight = false,
        bgTop = Color.parseColor("#061E24"),
        bgMid = Color.parseColor("#0E3640"),
        bgBottom = Color.parseColor("#041418"),
        cardSurface = Color.parseColor("#0B2E36"),
        accent = Color.parseColor("#5EEAD4"),
        accentSecondary = Color.parseColor("#FCD34D"),
        textPrimary = Color.parseColor("#F0FDFA"),
        textSecondary = Color.parseColor("#BAE6E0"),
        pillText = Color.parseColor("#041E24"),
        sceneSkyTop = Color.parseColor("#051C24"),
        sceneSkyMid = Color.parseColor("#114B57"),
        sceneSkyHorizon = Color.parseColor("#D4A558"),
        photoMoodHint = "deep turquoise ocean twilight, soft golden horizon light, peaceful Islamic sanctuary"
    ),
    OBSIDIAN_CRIMSON(
        bengaliName = "অবসিডিয়ান",
        englishName = "Obsidian Red",
        isLight = false,
        bgTop = Color.parseColor("#0A0C12"),
        bgMid = Color.parseColor("#161A26"),
        bgBottom = Color.parseColor("#07080D"),
        cardSurface = Color.parseColor("#141926"),
        accent = Color.parseColor("#E11D2E"),
        accentSecondary = Color.parseColor("#FCD34D"),
        textPrimary = Color.parseColor("#F8FAFC"),
        textSecondary = Color.parseColor("#CBD5E1"),
        pillText = Color.parseColor("#FFFFFF"),
        sceneSkyTop = Color.parseColor("#0C1020"),
        sceneSkyMid = Color.parseColor("#2B1626"),
        sceneSkyHorizon = Color.parseColor("#C7632E"),
        photoMoodHint = "dramatic obsidian twilight sky, soft amber sunset clouds, luxury editorial photography"
    );

    companion object {
        fun fromIndex(index: Int): NewsCardColorTheme =
            entries[abs(index) % entries.size]
    }
}

/**
 * 10 locally bundled Bengali Google Fonts for live typography switching.
 */
enum class NewsCardFontStyle(
    val bengaliName: String,
    val englishName: String,
    @FontRes val fontRes: Int,
    val preferBoldHeadline: Boolean = true
) {
    BALOO_DA_2("বালু দা বোল্ড", "Viral Chunky", R.font.baloo_da_2, true),
    HIND_SILIGURI("হিন্দ সিলিগুড়ি", "Clean Sans", R.font.hind_siliguri, true),
    ANEK_BANGLA("অনেক বাংলা", "Modern Bold", R.font.anek_bangla, true),
    NOTO_SANS("নোটো স্যান্স", "Sharp Bold", R.font.noto_sans_bengali, true),
    NOTO_SERIF("নোটো সেরিফ", "Classic Serif", R.font.noto_serif_bengali, true),
    ALKATRA("আলকাতরা", "Thriller Style", R.font.alkatra, true),
    ATMA("আত্মা ব্রাশ", "Brush Display", R.font.atma, true),
    TIRO_BANGLA("তিরো বাংলা", "Book Literary", R.font.tiro_bangla, false),
    GALADA("গালাদা", "Calligraphy", R.font.galada, false),
    MINA("মিনা", "Soft Rounded", R.font.mina, true)
}

/**
 * Toggle between Scenic Islamic/Nature Photography vs Pure Luxury Geometric Background (no photo).
 */
enum class NewsCardVisualMode(
    val bengaliLabel: String
) {
    SCENIC_PHOTO("ন্যাচারাল ফটো"),
    PURE_BACKGROUND("পিওর ব্যাকগ্রাউন্ড")
}

/**
 * 8 distinct, high-craft Islamic & Editorial Postcard layouts.
 */
enum class NewsCardLayoutStyle(
    val displayName: String,
    val bengaliName: String
) {
    MIHRAB_ARCH("Mihrab Arch", "মিহরাব আর্চ"),
    EDITORIAL_SPOTLIGHT("Spotlight", "স্পটলাইট"),
    GOLDEN_RIBBON("Islamic Card", "ইসলামিক কার্ড"),
    CALLIGRAPHY_POSTCARD("Minimal Card", "মিনিমাল পোস্টকার্ড"),
    SPLIT_CINEMA("Cinema", "সিনেমা ফ্রেম"),
    MAGAZINE_QUOTE("Quote Card", "কোট কার্ড"),
    BREAKING_FRAME("Editorial", "নিউজ ফ্রেম"),
    MIDNIGHT_POSTER("Luxury Poster", "লাক্সারি পোস্টার");

    companion object {
        fun fromIndex(index: Int): NewsCardLayoutStyle =
            entries[abs(index) % entries.size]
    }
}

enum class NewsCardAspectRatio(
    val label: String,
    val widthPx: Int,
    val heightPx: Int
) {
    PORTRAIT_4_5("4:5 Feed", 1080, 1350),
    SQUARE_1_1("1:1 Square", 1080, 1080)
}

data class NewsCardRenderSpec(
    val headline: String,
    val subtext: String,
    val categoryTag: String,
    val highlightWord: String,
    val brandName: String = DEFAULT_BRAND_NAME,
    val layoutStyle: NewsCardLayoutStyle = NewsCardLayoutStyle.MIHRAB_ARCH,
    val colorTheme: NewsCardColorTheme = NewsCardColorTheme.EMERALD_GOLD,
    val fontStyle: NewsCardFontStyle = NewsCardFontStyle.NOTO_SERIF,
    val visualMode: NewsCardVisualMode = NewsCardVisualMode.SCENIC_PHOTO,
    val aspectRatio: NewsCardAspectRatio = NewsCardAspectRatio.PORTRAIT_4_5,
    val artBitmap: Bitmap? = null,
    val artworkSeed: Int = 0
) {
    companion object {
        const val DEFAULT_BRAND_NAME = "Jodi Sotti Hoto – যদি সত্যি হতো"
    }
}

/**
 * High-resolution Android Canvas renderer for Bengali Islamic Postcards & Editorial News Cards
 * supporting 8 color themes, 8 layouts, 6 switchable Bengali fonts, and Scenic Photo / Pure Background modes.
 */
object NewsCardRenderer {

    fun render(context: Context, spec: NewsCardRenderSpec): Bitmap {
        val w = spec.aspectRatio.widthPx
        val h = spec.aspectRatio.heightPx
        val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val chosenBase = ResourcesCompat.getFont(context, spec.fontStyle.fontRes) ?: Typeface.SANS_SERIF
        val headlineTypeface = if (spec.fontStyle.preferBoldHeadline) {
            Typeface.create(chosenBase, Typeface.BOLD)
        } else {
            chosenBase
        }
        val bodyBase = ResourcesCompat.getFont(context, R.font.hind_siliguri) ?: chosenBase
        val bodyBold = Typeface.create(bodyBase, Typeface.BOLD)

        val brand = spec.brandName.trim().ifBlank { NewsCardRenderSpec.DEFAULT_BRAND_NAME }
        val category = spec.categoryTag.trim().ifBlank { "ইসলামিক বাণী" }
        val headline = spec.headline.trim().ifBlank { "আল্লাহর উপর পূর্ণ ভরসা রাখুন।" }
        val subtext = spec.subtext.trim()
        val theme = spec.colorTheme
        val effectivePhoto = if (spec.visualMode == NewsCardVisualMode.SCENIC_PHOTO) spec.artBitmap else null

        when (spec.layoutStyle) {
            NewsCardLayoutStyle.MIHRAB_ARCH -> drawMihrabArch(
                canvas, w, h, headline, subtext, category, spec.highlightWord, brand,
                theme, spec.visualMode, effectivePhoto, spec.artworkSeed,
                headlineTypeface, bodyBase, bodyBold
            )

            NewsCardLayoutStyle.EDITORIAL_SPOTLIGHT -> drawEditorialSpotlight(
                canvas, w, h, headline, subtext, category, spec.highlightWord, brand,
                theme, spec.visualMode, effectivePhoto, spec.artworkSeed,
                headlineTypeface, bodyBase, bodyBold
            )

            NewsCardLayoutStyle.GOLDEN_RIBBON -> drawGoldenRibbonCard(
                canvas, w, h, headline, subtext, category, spec.highlightWord, brand,
                theme, spec.visualMode, effectivePhoto, spec.artworkSeed,
                headlineTypeface, bodyBase, bodyBold
            )

            NewsCardLayoutStyle.CALLIGRAPHY_POSTCARD -> drawCalligraphyPostcard(
                canvas, w, h, headline, subtext, category, spec.highlightWord, brand,
                theme, spec.artworkSeed, headlineTypeface, bodyBase, bodyBold
            )

            NewsCardLayoutStyle.SPLIT_CINEMA -> drawSplitCinema(
                canvas, w, h, headline, subtext, category, spec.highlightWord, brand,
                theme, spec.visualMode, effectivePhoto, spec.artworkSeed,
                headlineTypeface, bodyBase, bodyBold
            )

            NewsCardLayoutStyle.MAGAZINE_QUOTE -> drawMagazineQuote(
                canvas, w, h, headline, subtext, category, spec.highlightWord, brand,
                theme, spec.visualMode, effectivePhoto, spec.artworkSeed,
                headlineTypeface, bodyBase, bodyBold
            )

            NewsCardLayoutStyle.BREAKING_FRAME -> drawBreakingFrame(
                canvas, w, h, headline, subtext, category, spec.highlightWord, brand,
                theme, spec.visualMode, effectivePhoto, spec.artworkSeed,
                headlineTypeface, bodyBase, bodyBold
            )

            NewsCardLayoutStyle.MIDNIGHT_POSTER -> drawMidnightPoster(
                canvas, w, h, headline, subtext, category, spec.highlightWord, brand,
                theme, spec.visualMode, effectivePhoto, spec.artworkSeed,
                headlineTypeface, bodyBase, bodyBold
            )
        }

        return output
    }

    // -----------------------------------------------------------------------------------------
    // LAYOUT 1: MIHRAB ARCH — Signature Islamic pointed arch showcase + serene editorial text
    // -----------------------------------------------------------------------------------------
    private fun drawMihrabArch(
        canvas: Canvas,
        w: Int,
        h: Int,
        headline: String,
        subtext: String,
        category: String,
        highlightWord: String,
        brand: String,
        theme: NewsCardColorTheme,
        visualMode: NewsCardVisualMode,
        artBitmap: Bitmap?,
        seed: Int,
        headlineTypeface: Typeface,
        bodyRegular: Typeface,
        bodyBold: Typeface
    ) {
        IslamicBackdropPainter.drawGeometricAuraBackdrop(
            canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), theme, seed, subtle = true
        )

        // Outer luxury double border
        drawDoubleFrameBorder(canvas, w, h, theme)

        // Top subtle category pill
        val catW = measurePillWidth(category, bodyBold, 25f, 26f)
        drawPillBadge(
            canvas = canvas,
            text = category,
            x = (w - catW) / 2f,
            y = 58f,
            bgColor = withAlpha(theme.accent, if (theme.isLight) 28 else 40),
            textColor = if (theme.isLight) theme.accent else theme.accentSecondary,
            typeface = bodyBold,
            textSizePx = 25f,
            padH = 26f,
            padV = 10f,
            borderColor = withAlpha(theme.accent, 140)
        )

        // Graceful Pointed Islamic Arch Window
        val archW = w * 0.64f
        val archH = if (h > w) h * 0.40f else h * 0.38f
        val archLeft = (w - archW) / 2f
        val archTop = 132f
        val archRect = RectF(archLeft, archTop, archLeft + archW, archTop + archH)
        val archPath = IslamicBackdropPainter.createPointedArchPath(archRect)

        // Soft ambient glow behind arch
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                archRect.centerX(), archRect.centerY(), archW * 0.68f,
                intArrayOf(withAlpha(theme.accent, if (theme.isLight) 42 else 75), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(archRect.centerX(), archRect.centerY(), archW * 0.68f, glow)

        canvas.save()
        canvas.clipPath(archPath)
        drawSlotArtwork(canvas, archRect, theme, visualMode, artBitmap, seed)
        canvas.restore()

        // Double gold architectural outline on Mihrab arch
        val archStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = theme.accent
        }
        canvas.drawPath(archPath, archStroke)

        val outerArchRect = RectF(archRect.left - 12f, archRect.top - 12f, archRect.right + 12f, archRect.bottom + 8f)
        val outerArchStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            color = withAlpha(theme.accent, 120)
        }
        canvas.drawPath(IslamicBackdropPainter.createPointedArchPath(outerArchRect), outerArchStroke)

        // Ornament divider below arch
        val dividerY = archRect.bottom + 36f
        IslamicBackdropPainter.drawIslamicOrnamentDivider(canvas, w * 0.5f, dividerY, w * 0.42f, theme.accent)

        // Centered Bengali typography below arch
        val textTop = dividerY + 26f
        val brandY = h - 78f
        val availH = (brandY - 38f - textTop).coerceAtLeast(160f)
        val textW = (w - 156).coerceAtLeast(300)

        drawCenteredTextStack(
            canvas = canvas,
            w = w,
            textWidth = textW,
            areaTop = textTop,
            areaHeight = availH,
            headline = headline,
            subtext = subtext,
            highlightWord = highlightWord,
            headlineTypeface = headlineTypeface,
            bodyRegular = bodyRegular,
            theme = theme,
            startSize = if (h > w) 54f else 46f
        )

        drawCenteredBrandPill(canvas, w, h - 70f, brand, bodyBold, theme)
    }

    // -----------------------------------------------------------------------------------------
    // LAYOUT 2: EDITORIAL SPOTLIGHT — Full-bleed scenic top fading smoothly into themed canvas
    // -----------------------------------------------------------------------------------------
    private fun drawEditorialSpotlight(
        canvas: Canvas,
        w: Int,
        h: Int,
        headline: String,
        subtext: String,
        category: String,
        highlightWord: String,
        brand: String,
        theme: NewsCardColorTheme,
        visualMode: NewsCardVisualMode,
        artBitmap: Bitmap?,
        seed: Int,
        headlineTypeface: Typeface,
        bodyRegular: Typeface,
        bodyBold: Typeface
    ) {
        canvas.drawColor(theme.bgBottom)

        val artHeight = h * 0.62f
        val artRect = RectF(0f, 0f, w.toFloat(), artHeight)
        drawSlotArtwork(canvas, artRect, theme, visualMode, artBitmap, seed + 1)

        // Smooth multi-stop fade into theme.bgBottom
        val fadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, artHeight * 0.30f, 0f, artHeight + 48f,
                intArrayOf(
                    Color.TRANSPARENT,
                    withAlpha(theme.bgBottom, 165),
                    withAlpha(theme.bgBottom, 244),
                    theme.bgBottom
                ),
                floatArrayOf(0f, 0.52f, 0.82f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, artHeight * 0.28f, w.toFloat(), artHeight + 52f, fadePaint)

        // Top scrim for crisp badge visibility
        val topScrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, 200f,
                intArrayOf(Color.argb(150, 0, 0, 0), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), 200f, topScrim)

        drawPillBadge(
            canvas = canvas,
            text = category,
            x = 64f,
            y = 58f,
            bgColor = theme.accent,
            textColor = theme.pillText,
            typeface = bodyBold,
            textSizePx = 27f,
            padH = 26f,
            padV = 11f
        )

        val footerHeight = 112f
        val footerTop = h - footerHeight
        val textLeft = 96f
        val textWidth = (w - 160).coerceAtLeast(300)
        val availableTextTop = h * 0.51f
        val availableTextHeight = (footerTop - availableTextTop - 34f).coerceAtLeast(180f)

        val highlightColor = if (theme.isLight) theme.accent else theme.accentSecondary
        val headlineLayout = fitTextLayout(
            text = buildHighlightedSpan(headline, highlightWord, highlightColor),
            width = textWidth,
            maxHeight = if (subtext.isNotBlank()) availableTextHeight * 0.64f else availableTextHeight * 0.9f,
            typeface = headlineTypeface,
            textColor = theme.textPrimary,
            startSizePx = if (h > w) 58f else 50f,
            minSizePx = 34f,
            alignment = Layout.Alignment.ALIGN_NORMAL,
            lineSpacingMult = 1.18f
        )

        val subtextLayout = if (subtext.isNotBlank()) {
            fitTextLayout(
                text = subtext,
                width = textWidth,
                maxHeight = availableTextHeight * 0.32f,
                typeface = bodyRegular,
                textColor = theme.textSecondary,
                startSizePx = 31f,
                minSizePx = 23f,
                alignment = Layout.Alignment.ALIGN_NORMAL,
                lineSpacingMult = 1.25f
            )
        } else null

        val blockHeight = headlineLayout.height + (subtextLayout?.let { it.height + 24 } ?: 0)
        val blockTop = (footerTop - 42f - blockHeight).coerceAtLeast(availableTextTop)

        val accentBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, blockTop, 0f, blockTop + headlineLayout.height.toFloat(),
                theme.accent, theme.accentSecondary, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(
            RectF(64f, blockTop + 8f, 74f, blockTop + headlineLayout.height - 6f),
            5f, 5f, accentBarPaint
        )

        canvas.save()
        canvas.translate(textLeft, blockTop)
        headlineLayout.draw(canvas)
        if (subtextLayout != null) {
            canvas.translate(0f, headlineLayout.height + 24f)
            subtextLayout.draw(canvas)
        }
        canvas.restore()

        drawBrandFooterBar(canvas, w, footerTop, footerHeight, brand, bodyBold, bodyRegular, theme)
    }

    // -----------------------------------------------------------------------------------------
    // LAYOUT 3: GOLDEN RIBBON — Scenic top band + elevated overlapping framed Islamic card
    // -----------------------------------------------------------------------------------------
    private fun drawGoldenRibbonCard(
        canvas: Canvas,
        w: Int,
        h: Int,
        headline: String,
        subtext: String,
        category: String,
        highlightWord: String,
        brand: String,
        theme: NewsCardColorTheme,
        visualMode: NewsCardVisualMode,
        artBitmap: Bitmap?,
        seed: Int,
        headlineTypeface: Typeface,
        bodyRegular: Typeface,
        bodyBold: Typeface
    ) {
        IslamicBackdropPainter.drawGeometricAuraBackdrop(
            canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), theme, seed + 2, subtle = true
        )

        // Top scenic banner band
        val bannerH = h * 0.42f
        val bannerRect = RectF(0f, 0f, w.toFloat(), bannerH)
        drawSlotArtwork(canvas, bannerRect, theme, visualMode, artBitmap, seed + 2)

        // Subtle gradient bottom edge on banner
        val fade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, bannerH * 0.65f, 0f, bannerH,
                Color.TRANSPARENT, withAlpha(theme.bgTop, 200), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, bannerH * 0.65f, w.toFloat(), bannerH, fade)

        // Elevated overlapping luxury card
        val cardMargin = 56f
        val cardTop = bannerH - 86f
        val cardBottom = h - 56f
        val cardRect = RectF(cardMargin, cardTop, w - cardMargin, cardBottom)

        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.cardSurface }
        canvas.drawRoundRect(cardRect, 32f, 32f, cardBg)

        val outerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = withAlpha(theme.accent, 180)
        }
        canvas.drawRoundRect(cardRect, 32f, 32f, outerStroke)

        val innerRect = RectF(cardRect.left + 14f, cardRect.top + 14f, cardRect.right - 14f, cardRect.bottom - 14f)
        val innerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
            color = withAlpha(theme.accent, 80)
        }
        canvas.drawRoundRect(innerRect, 22f, 22f, innerStroke)

        // Overlapping ribbon badge centered on top edge of card
        val pillW = measurePillWidth(category, bodyBold, 26f, 30f)
        drawPillBadge(
            canvas = canvas,
            text = category,
            x = (w - pillW) / 2f,
            y = cardTop - 26f,
            bgColor = theme.accent,
            textColor = theme.pillText,
            typeface = bodyBold,
            textSizePx = 26f,
            padH = 30f,
            padV = 11f
        )

        // Centered text content inside card
        val contentTop = cardTop + 56f
        val contentBottom = cardBottom - 110f
        val textW = (cardRect.width() - 120f).toInt().coerceAtLeast(300)

        drawCenteredTextStack(
            canvas = canvas,
            w = w,
            textWidth = textW,
            areaTop = contentTop,
            areaHeight = (contentBottom - contentTop).coerceAtLeast(180f),
            headline = headline,
            subtext = subtext,
            highlightWord = highlightWord,
            headlineTypeface = headlineTypeface,
            bodyRegular = bodyRegular,
            theme = theme,
            startSize = if (h > w) 55f else 48f
        )

        IslamicBackdropPainter.drawIslamicOrnamentDivider(
            canvas, w * 0.5f, cardBottom - 96f, cardRect.width() * 0.45f, theme.accent
        )

        // Signature brand name centered near bottom of card
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textPrimary
            typeface = bodyBold
            textSize = 27f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(brand, w * 0.5f, cardBottom - 44f, brandPaint)
    }

    // -----------------------------------------------------------------------------------------
    // LAYOUT 4: CALLIGRAPHY POSTCARD — Pure museum-grade typographic Islamic postcard (zero clutter)
    // -----------------------------------------------------------------------------------------
    private fun drawCalligraphyPostcard(
        canvas: Canvas,
        w: Int,
        h: Int,
        headline: String,
        subtext: String,
        category: String,
        highlightWord: String,
        brand: String,
        theme: NewsCardColorTheme,
        seed: Int,
        headlineTypeface: Typeface,
        bodyRegular: Typeface,
        bodyBold: Typeface
    ) {
        IslamicBackdropPainter.drawGeometricAuraBackdrop(
            canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), theme, seed + 3, subtle = false
        )

        drawDoubleFrameBorder(canvas, w, h, theme)

        // Top glowing crescent emblem
        val emblemY = h * 0.14f
        val emblemR = 36f
        val emblemGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f, emblemY, emblemR * 2.8f,
                intArrayOf(withAlpha(theme.accent, if (theme.isLight) 45 else 85), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(w * 0.5f, emblemY, emblemR * 2.8f, emblemGlow)
        IslamicBackdropPainter.drawCrescentEmblem(
            canvas = canvas,
            cx = w * 0.5f,
            cy = emblemY,
            radius = emblemR,
            color = theme.accent,
            cutoutColor = theme.bgTop
        )

        // Category pill under crescent
        val catW = measurePillWidth(category, bodyBold, 26f, 28f)
        drawPillBadge(
            canvas = canvas,
            text = category,
            x = (w - catW) / 2f,
            y = emblemY + 56f,
            bgColor = withAlpha(theme.accent, if (theme.isLight) 24 else 38),
            textColor = if (theme.isLight) theme.accent else theme.accentSecondary,
            typeface = bodyBold,
            textSizePx = 26f,
            padH = 28f,
            padV = 10f,
            borderColor = withAlpha(theme.accent, 145)
        )

        // Large majestic centered Bengali typography in the heart of the postcard
        val textTop = emblemY + 148f
        val dividerY = h - 188f
        val availH = (dividerY - 32f - textTop).coerceAtLeast(240f)
        val textW = (w - 176).coerceAtLeast(300)

        drawCenteredTextStack(
            canvas = canvas,
            w = w,
            textWidth = textW,
            areaTop = textTop,
            areaHeight = availH,
            headline = headline,
            subtext = subtext,
            highlightWord = highlightWord,
            headlineTypeface = headlineTypeface,
            bodyRegular = bodyRegular,
            theme = theme,
            startSize = if (h > w) 66f else 56f
        )

        IslamicBackdropPainter.drawIslamicOrnamentDivider(canvas, w * 0.5f, dividerY, w * 0.44f, theme.accent)

        drawCenteredBrandPill(canvas, w, h - 104f, brand, bodyBold, theme)
    }

    // -----------------------------------------------------------------------------------------
    // LAYOUT 5: SPLIT CINEMA — Widescreen framed photo on top + literary editorial below
    // -----------------------------------------------------------------------------------------
    private fun drawSplitCinema(
        canvas: Canvas,
        w: Int,
        h: Int,
        headline: String,
        subtext: String,
        category: String,
        highlightWord: String,
        brand: String,
        theme: NewsCardColorTheme,
        visualMode: NewsCardVisualMode,
        artBitmap: Bitmap?,
        seed: Int,
        headlineTypeface: Typeface,
        bodyRegular: Typeface,
        bodyBold: Typeface
    ) {
        IslamicBackdropPainter.drawGeometricAuraBackdrop(
            canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), theme, seed + 4, subtle = true
        )

        val margin = 56f
        val artTop = 58f
        val artBottom = h * 0.49f
        val artRect = RectF(margin, artTop, w - margin, artBottom)

        val clipPath = Path().apply { addRoundRect(artRect, 30f, 30f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)
        drawSlotArtwork(canvas, artRect, theme, visualMode, artBitmap, seed + 4)
        canvas.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = withAlpha(theme.accent, 165)
        }
        canvas.drawRoundRect(artRect, 30f, 30f, borderPaint)

        val pillWidth = measurePillWidth(category, bodyBold, 26f, 28f)
        drawPillBadge(
            canvas = canvas,
            text = category,
            x = (w - pillWidth) / 2f,
            y = artBottom - 26f,
            bgColor = theme.accent,
            textColor = theme.pillText,
            typeface = bodyBold,
            textSizePx = 26f,
            padH = 28f,
            padV = 11f
        )

        val contentTop = artBottom + 54f
        val footerAreaBottom = h - 118f
        val availableH = (footerAreaBottom - contentTop).coerceAtLeast(180f)
        val textWidth = (w - 140).coerceAtLeast(300)

        drawCenteredTextStack(
            canvas = canvas,
            w = w,
            textWidth = textWidth,
            areaTop = contentTop,
            areaHeight = availableH,
            headline = headline,
            subtext = subtext,
            highlightWord = highlightWord,
            headlineTypeface = headlineTypeface,
            bodyRegular = bodyRegular,
            theme = theme,
            startSize = if (h > w) 55f else 47f,
            drawRuleBetween = true
        )

        drawCenteredBrandPill(canvas, w, h - 64f, brand, bodyBold, theme)
    }

    // -----------------------------------------------------------------------------------------
    // LAYOUT 6: MAGAZINE QUOTE — Full-bleed scenic photo + floating glassmorphic quote card
    // -----------------------------------------------------------------------------------------
    private fun drawMagazineQuote(
        canvas: Canvas,
        w: Int,
        h: Int,
        headline: String,
        subtext: String,
        category: String,
        highlightWord: String,
        brand: String,
        theme: NewsCardColorTheme,
        visualMode: NewsCardVisualMode,
        artBitmap: Bitmap?,
        seed: Int,
        headlineTypeface: Typeface,
        bodyRegular: Typeface,
        bodyBold: Typeface
    ) {
        val fullRect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        drawSlotArtwork(canvas, fullRect, theme, visualMode, artBitmap, seed + 5)

        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(
                    withAlpha(theme.bgTop, if (theme.isLight) 90 else 135),
                    withAlpha(theme.bgTop, if (theme.isLight) 40 else 85),
                    withAlpha(theme.bgBottom, if (theme.isLight) 165 else 210),
                    withAlpha(theme.bgBottom, if (theme.isLight) 220 else 242)
                ),
                floatArrayOf(0f, 0.36f, 0.74f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(fullRect, scrimPaint)

        drawCenteredBrandPill(canvas, w, 76f, brand, bodyBold, theme)

        val cardMargin = 56f
        val cardBottom = h - 68f
        val maxCardHeight = h * 0.50f
        val innerPadH = 52f
        val textWidth = (w - (cardMargin + innerPadH) * 2).toInt().coerceAtLeast(300)

        val highlightColor = if (theme.isLight) theme.accent else theme.accentSecondary
        val headlineLayout = fitTextLayout(
            text = buildHighlightedSpan(headline, highlightWord, highlightColor),
            width = textWidth,
            maxHeight = maxCardHeight * 0.58f,
            typeface = headlineTypeface,
            textColor = theme.textPrimary,
            startSizePx = if (h > w) 52f else 46f,
            minSizePx = 33f,
            alignment = Layout.Alignment.ALIGN_NORMAL,
            lineSpacingMult = 1.18f
        )

        val subtextLayout = if (subtext.isNotBlank()) {
            fitTextLayout(
                text = subtext,
                width = textWidth,
                maxHeight = maxCardHeight * 0.25f,
                typeface = bodyRegular,
                textColor = theme.textSecondary,
                startSizePx = 29f,
                minSizePx = 22f,
                alignment = Layout.Alignment.ALIGN_NORMAL,
                lineSpacingMult = 1.25f
            )
        } else null

        val contentH = 74f + headlineLayout.height + (subtextLayout?.let { it.height + 24f } ?: 0f) + 64f
        val cardTop = (cardBottom - contentH).coerceAtLeast(h * 0.42f)
        val cardRect = RectF(cardMargin, cardTop, w - cardMargin, cardBottom)

        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(theme.cardSurface, if (theme.isLight) 238 else 224)
        }
        canvas.drawRoundRect(cardRect, 34f, 34f, cardFill)

        val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            color = withAlpha(theme.accent, 170)
        }
        canvas.drawRoundRect(cardRect, 34f, 34f, cardStroke)

        val quotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accent
            typeface = Typeface.SERIF
            textSize = 108f
        }
        canvas.drawText("“", cardRect.left + innerPadH - 6f, cardRect.top + 94f, quotePaint)

        val catW = measurePillWidth(category, bodyBold, 24f, 22f)
        drawPillBadge(
            canvas = canvas,
            text = category,
            x = cardRect.right - innerPadH - catW,
            y = cardRect.top + 32f,
            bgColor = withAlpha(theme.accent, 42),
            textColor = if (theme.isLight) theme.accent else theme.accentSecondary,
            typeface = bodyBold,
            textSizePx = 24f,
            padH = 22f,
            padV = 9f,
            borderColor = withAlpha(theme.accent, 140)
        )

        canvas.save()
        canvas.translate(cardRect.left + innerPadH, cardRect.top + 96f)
        headlineLayout.draw(canvas)
        if (subtextLayout != null) {
            canvas.translate(0f, headlineLayout.height + 24f)
            subtextLayout.draw(canvas)
        }
        canvas.restore()

        val accentLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cardRect.left + innerPadH, 0f, cardRect.left + innerPadH + 170f, 0f,
                theme.accent, theme.accentSecondary, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(
            RectF(cardRect.left + innerPadH, cardRect.bottom - 34f, cardRect.left + innerPadH + 170f, cardRect.bottom - 27f),
            4f, 4f, accentLine
        )
    }

    // -----------------------------------------------------------------------------------------
    // LAYOUT 7: BREAKING FRAME — Structured masthead header + framed photo + bottom panel
    // -----------------------------------------------------------------------------------------
    private fun drawBreakingFrame(
        canvas: Canvas,
        w: Int,
        h: Int,
        headline: String,
        subtext: String,
        category: String,
        highlightWord: String,
        brand: String,
        theme: NewsCardColorTheme,
        visualMode: NewsCardVisualMode,
        artBitmap: Bitmap?,
        seed: Int,
        headlineTypeface: Typeface,
        bodyRegular: Typeface,
        bodyBold: Typeface
    ) {
        canvas.drawColor(theme.bgMid)

        val mastheadH = 112f
        val mastheadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.bgTop }
        canvas.drawRect(0f, 0f, w.toFloat(), mastheadH, mastheadPaint)

        val mastLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, mastheadH, w.toFloat(), mastheadH,
                intArrayOf(theme.accent, theme.accentSecondary, theme.accent),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, mastheadH - 4f, w.toFloat(), mastheadH, mastLine)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.accent }
        canvas.drawRoundRect(RectF(52f, 38f, 84f, 70f), 9f, 9f, dotPaint)
        val innerDot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.pillText }
        canvas.drawCircle(68f, 54f, 6f, innerDot)

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textPrimary
            typeface = bodyBold
            textSize = 29f
        }
        val catW = measurePillWidth(category, bodyBold, 24f, 22f)
        val maxBrandW = w - 104f - catW - 76f
        val fittedBrand = truncateTextToWidth(brand, brandPaint, maxBrandW)
        val brandY = 54f - (brandPaint.descent() + brandPaint.ascent()) / 2f
        canvas.drawText(fittedBrand, 100f, brandY, brandPaint)

        drawPillBadge(
            canvas = canvas,
            text = category,
            x = w - 52f - catW,
            y = 31f,
            bgColor = theme.accent,
            textColor = theme.pillText,
            typeface = bodyBold,
            textSizePx = 24f,
            padH = 22f,
            padV = 10f
        )

        val artTop = mastheadH + 34f
        val artBottom = h * 0.56f
        val artRect = RectF(46f, artTop, w - 46f, artBottom)
        val artPath = Path().apply { addRoundRect(artRect, 24f, 24f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(artPath)
        drawSlotArtwork(canvas, artRect, theme, visualMode, artBitmap, seed + 6)
        canvas.restore()

        val artBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f
            color = withAlpha(theme.accent, 100)
        }
        canvas.drawRoundRect(artRect, 24f, 24f, artBorder)

        val panelTop = artBottom + 28f
        val panelRect = RectF(46f, panelTop, w - 46f, h - 46f)
        val panelFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.cardSurface }
        canvas.drawRoundRect(panelRect, 26f, 26f, panelFill)

        val stripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                panelRect.left + 42f, 0f, panelRect.left + 210f, 0f,
                theme.accent, theme.accentSecondary, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(
            RectF(panelRect.left + 42f, panelRect.top + 28f, panelRect.left + 210f, panelRect.top + 36f),
            4f, 4f, stripPaint
        )

        val innerPad = 42f
        val textWidth = (panelRect.width() - innerPad * 2).toInt().coerceAtLeast(300)
        val availableTextH = (panelRect.height() - 96f).coerceAtLeast(160f)

        val highlightColor = if (theme.isLight) theme.accent else theme.accentSecondary
        val headlineLayout = fitTextLayout(
            text = buildHighlightedSpan(headline, highlightWord, highlightColor),
            width = textWidth,
            maxHeight = if (subtext.isNotBlank()) availableTextH * 0.64f else availableTextH * 0.90f,
            typeface = headlineTypeface,
            textColor = theme.textPrimary,
            startSizePx = if (h > w) 54f else 46f,
            minSizePx = 32f,
            alignment = Layout.Alignment.ALIGN_NORMAL,
            lineSpacingMult = 1.18f
        )

        val subtextLayout = if (subtext.isNotBlank()) {
            fitTextLayout(
                text = subtext,
                width = textWidth,
                maxHeight = availableTextH * 0.30f,
                typeface = bodyRegular,
                textColor = theme.textSecondary,
                startSizePx = 29f,
                minSizePx = 22f,
                alignment = Layout.Alignment.ALIGN_NORMAL,
                lineSpacingMult = 1.25f
            )
        } else null

        val contentH = headlineLayout.height + (subtextLayout?.let { it.height + 20 } ?: 0)
        val contentY = panelRect.top + 54f + ((availableTextH - contentH).coerceAtLeast(0f) * 0.35f)

        canvas.save()
        canvas.translate(panelRect.left + innerPad, contentY)
        headlineLayout.draw(canvas)
        if (subtextLayout != null) {
            canvas.translate(0f, headlineLayout.height + 20f)
            subtextLayout.draw(canvas)
        }
        canvas.restore()

        val panelStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = withAlpha(theme.accent, 85)
        }
        canvas.drawRoundRect(panelRect, 26f, 26f, panelStroke)
    }

    // -----------------------------------------------------------------------------------------
    // LAYOUT 8: LUXURY POSTER — Minimalist poster frame with halo artwork & refined signature
    // -----------------------------------------------------------------------------------------
    private fun drawMidnightPoster(
        canvas: Canvas,
        w: Int,
        h: Int,
        headline: String,
        subtext: String,
        category: String,
        highlightWord: String,
        brand: String,
        theme: NewsCardColorTheme,
        visualMode: NewsCardVisualMode,
        artBitmap: Bitmap?,
        seed: Int,
        headlineTypeface: Typeface,
        bodyRegular: Typeface,
        bodyBold: Typeface
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f, h * 0.34f, w * 0.82f,
                intArrayOf(theme.bgMid, theme.bgTop, theme.bgBottom),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        drawDoubleFrameBorder(canvas, w, h, theme)

        val kickerText = "✦  $category  ✦"
        val kickerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (theme.isLight) theme.accent else theme.accentSecondary
            typeface = bodyBold
            textSize = 27f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(kickerText, w * 0.5f, 94f, kickerPaint)

        val artSideW = w * 0.74f
        val artSideH = if (h > w) h * 0.39f else h * 0.40f
        val artLeft = (w - artSideW) / 2f
        val artTop = 128f
        val artRect = RectF(artLeft, artTop, artLeft + artSideW, artTop + artSideH)

        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                artRect.centerX(), artRect.centerY(), artSideW * 0.62f,
                intArrayOf(withAlpha(theme.accent, if (theme.isLight) 42 else 82), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(artRect.centerX(), artRect.centerY(), artSideW * 0.62f, haloPaint)

        val artPath = Path().apply { addRoundRect(artRect, 28f, 28f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(artPath)
        drawSlotArtwork(canvas, artRect, theme, visualMode, artBitmap, seed + 7)
        canvas.restore()

        val artBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = withAlpha(theme.accent, 160)
        }
        canvas.drawRoundRect(artRect, 28f, 28f, artBorder)

        val textTop = artRect.bottom + 42f
        val brandY = h - 78f
        val availableH = (brandY - 44f - textTop).coerceAtLeast(160f)
        val textWidth = (w - 150).coerceAtLeast(300)

        drawCenteredTextStack(
            canvas = canvas,
            w = w,
            textWidth = textWidth,
            areaTop = textTop,
            areaHeight = availableH,
            headline = headline,
            subtext = subtext,
            highlightWord = highlightWord,
            headlineTypeface = headlineTypeface,
            bodyRegular = bodyRegular,
            theme = theme,
            startSize = if (h > w) 55f else 47f
        )

        val sigPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textSecondary
            typeface = bodyBold
            textSize = 27f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("—  $brand  —", w * 0.5f, brandY, sigPaint)
    }

    // -----------------------------------------------------------------------------------------
    // SHARED RENDERING HELPERS
    // -----------------------------------------------------------------------------------------
    private fun drawSlotArtwork(
        canvas: Canvas,
        dest: RectF,
        theme: NewsCardColorTheme,
        visualMode: NewsCardVisualMode,
        artBitmap: Bitmap?,
        seed: Int
    ) {
        if (visualMode == NewsCardVisualMode.PURE_BACKGROUND) {
            IslamicBackdropPainter.drawGeometricAuraBackdrop(canvas, dest, theme, seed, subtle = false)
            return
        }
        if (artBitmap != null && !artBitmap.isRecycled) {
            drawCenterCropBitmap(canvas, artBitmap, dest)
            return
        }
        IslamicBackdropPainter.drawScenicFallback(canvas, dest, theme, seed)
    }

    private fun drawCenterCropBitmap(canvas: Canvas, bitmap: Bitmap, dest: RectF) {
        val srcW = bitmap.width.toFloat()
        val srcH = bitmap.height.toFloat()
        val dstW = dest.width()
        val dstH = dest.height()
        if (srcW <= 0f || srcH <= 0f || dstW <= 0f || dstH <= 0f) return

        val srcAspect = srcW / srcH
        val dstAspect = dstW / dstH

        val srcRect = if (srcAspect > dstAspect) {
            val cropW = srcH * dstAspect
            val left = ((srcW - cropW) / 2f).toInt()
            Rect(left, 0, (left + cropW).toInt(), bitmap.height)
        } else {
            val cropH = srcW / dstAspect
            val top = ((srcH - cropH) / 2f).toInt()
            Rect(0, top, bitmap.width, (top + cropH).toInt())
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, srcRect, dest, paint)
    }

    private fun drawDoubleFrameBorder(canvas: Canvas, w: Int, h: Int, theme: NewsCardColorTheme) {
        val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            color = withAlpha(theme.accent, if (theme.isLight) 115 else 95)
        }
        canvas.drawRoundRect(RectF(26f, 26f, w - 26f, h - 26f), 26f, 26f, outerPaint)

        val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
            color = withAlpha(theme.accent, if (theme.isLight) 65 else 48)
        }
        canvas.drawRoundRect(RectF(38f, 38f, w - 38f, h - 38f), 20f, 20f, innerPaint)
    }

    private fun drawCenteredTextStack(
        canvas: Canvas,
        w: Int,
        textWidth: Int,
        areaTop: Float,
        areaHeight: Float,
        headline: String,
        subtext: String,
        highlightWord: String,
        headlineTypeface: Typeface,
        bodyRegular: Typeface,
        theme: NewsCardColorTheme,
        startSize: Float,
        drawRuleBetween: Boolean = false
    ) {
        val highlightColor = if (theme.isLight) theme.accent else theme.accentSecondary
        val headlineLayout = fitTextLayout(
            text = buildHighlightedSpan(headline, highlightWord, highlightColor),
            width = textWidth,
            maxHeight = if (subtext.isNotBlank()) areaHeight * 0.62f else areaHeight * 0.88f,
            typeface = headlineTypeface,
            textColor = theme.textPrimary,
            startSizePx = startSize,
            minSizePx = 32f,
            alignment = Layout.Alignment.ALIGN_CENTER,
            lineSpacingMult = 1.20f
        )

        val subtextLayout = if (subtext.isNotBlank()) {
            fitTextLayout(
                text = subtext,
                width = textWidth,
                maxHeight = areaHeight * 0.30f,
                typeface = bodyRegular,
                textColor = theme.textSecondary,
                startSizePx = 30f,
                minSizePx = 22f,
                alignment = Layout.Alignment.ALIGN_CENTER,
                lineSpacingMult = 1.26f
            )
        } else null

        val gap = if (drawRuleBetween) 44f else 24f
        val blockH = headlineLayout.height + (subtextLayout?.let { it.height + gap } ?: 0f)
        val blockStart = areaTop + ((areaHeight - blockH).coerceAtLeast(0f) * 0.45f)

        canvas.save()
        canvas.translate((w - textWidth) / 2f, blockStart)
        headlineLayout.draw(canvas)
        canvas.restore()

        if (subtextLayout != null) {
            if (drawRuleBetween) {
                val ruleY = blockStart + headlineLayout.height + 20f
                val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        w * 0.34f, ruleY, w * 0.66f, ruleY,
                        intArrayOf(Color.TRANSPARENT, theme.accent, Color.TRANSPARENT),
                        null,
                        Shader.TileMode.CLAMP
                    )
                    strokeWidth = 3f
                }
                canvas.drawLine(w * 0.34f, ruleY, w * 0.66f, ruleY, rulePaint)
            }
            canvas.save()
            canvas.translate((w - textWidth) / 2f, blockStart + headlineLayout.height + gap)
            subtextLayout.draw(canvas)
            canvas.restore()
        }
    }

    private fun drawBrandFooterBar(
        canvas: Canvas,
        w: Int,
        footerTop: Float,
        footerHeight: Float,
        brand: String,
        typefaceBold: Typeface,
        typefaceReg: Typeface,
        theme: NewsCardColorTheme
    ) {
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                64f, footerTop, w - 64f, footerTop,
                intArrayOf(theme.accent, withAlpha(theme.textSecondary, 90), Color.TRANSPARENT),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            strokeWidth = 2f
        }
        canvas.drawLine(64f, footerTop, w - 64f, footerTop, dividerPaint)

        val centerY = footerTop + footerHeight * 0.52f
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.accent }
        canvas.drawCircle(76f, centerY, 9f, dotPaint)

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textPrimary
            typeface = typefaceBold
            textSize = 30f
        }
        val baseline = centerY - (brandPaint.descent() + brandPaint.ascent()) / 2f
        canvas.drawText(truncateTextToWidth(brand, brandPaint, w - 280f), 100f, baseline, brandPaint)

        val tagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textSecondary
            typeface = typefaceReg
            textSize = 21f
            textAlign = Paint.Align.RIGHT
        }
        val tagBaseline = centerY - (tagPaint.descent() + tagPaint.ascent()) / 2f
        canvas.drawText("ISLAMIC POSTCARD", w - 64f, tagBaseline, tagPaint)
    }

    private fun drawCenteredBrandPill(
        canvas: Canvas,
        w: Int,
        centerY: Float,
        brand: String,
        typeface: Typeface,
        theme: NewsCardColorTheme
    ) {
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textPrimary
            this.typeface = typeface
            textSize = 26f
        }
        val fitted = truncateTextToWidth(brand, textPaint, w - 180f)
        val actualW = textPaint.measureText(fitted)
        val pillW = actualW + 76f
        val pillH = 54f
        val rect = RectF((w - pillW) / 2f, centerY - pillH / 2f, (w + pillW) / 2f, centerY + pillH / 2f)

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(theme.cardSurface, if (theme.isLight) 240 else 220)
        }
        canvas.drawRoundRect(rect, 99f, 99f, fill)

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = withAlpha(theme.accent, 155)
        }
        canvas.drawRoundRect(rect, 99f, 99f, stroke)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.accent }
        canvas.drawCircle(rect.left + 26f, centerY, 6.5f, dotPaint)

        val baseline = centerY - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(fitted, rect.left + 44f, baseline, textPaint)
    }

    private fun drawPillBadge(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        bgColor: Int,
        textColor: Int,
        typeface: Typeface,
        textSizePx: Float,
        padH: Float,
        padV: Float,
        borderColor: Int? = null
    ) {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            this.typeface = typeface
            textSize = textSizePx
        }
        val tw = paint.measureText(text)
        val fm = paint.fontMetrics
        val th = fm.descent - fm.ascent
        val rect = RectF(x, y, x + tw + padH * 2f, y + th + padV * 2f)

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        canvas.drawRoundRect(rect, 99f, 99f, bg)

        if (borderColor != null) {
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = borderColor
            }
            canvas.drawRoundRect(rect, 99f, 99f, stroke)
        }

        val baseline = rect.centerY() - (fm.descent + fm.ascent) / 2f
        canvas.drawText(text, x + padH, baseline, paint)
    }

    private fun measurePillWidth(
        text: String,
        typeface: Typeface,
        textSizePx: Float,
        padH: Float
    ): Float {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = textSizePx
        }
        return paint.measureText(text) + padH * 2f
    }

    private fun buildHighlightedSpan(
        fullText: String,
        highlightWord: String,
        highlightColor: Int
    ): CharSequence {
        val word = highlightWord.trim()
        if (word.isBlank()) return fullText
        val idx = fullText.indexOf(word, ignoreCase = true)
        if (idx < 0) return fullText
        return SpannableString(fullText).apply {
            setSpan(
                ForegroundColorSpan(highlightColor),
                idx,
                (idx + word.length).coerceAtMost(fullText.length),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
    }

    private fun fitTextLayout(
        text: CharSequence,
        width: Int,
        maxHeight: Float,
        typeface: Typeface,
        textColor: Int,
        startSizePx: Float,
        minSizePx: Float,
        alignment: Layout.Alignment,
        lineSpacingMult: Float
    ): StaticLayout {
        var currentSize = startSizePx
        while (currentSize >= minSizePx) {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                this.typeface = typeface
                textSize = currentSize
            }
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(alignment)
                .setLineSpacing(0f, lineSpacingMult)
                .setIncludePad(false)
                .build()
            if (layout.height <= maxHeight || currentSize <= minSizePx) {
                return layout
            }
            currentSize -= 3f
        }
        val fallbackPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            this.typeface = typeface
            textSize = minSizePx
        }
        return StaticLayout.Builder.obtain(text, 0, text.length, fallbackPaint, width)
            .setAlignment(alignment)
            .setLineSpacing(0f, lineSpacingMult)
            .setIncludePad(false)
            .build()
    }

    private fun truncateTextToWidth(text: String, paint: TextPaint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 3 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + "…"
    }

    @Suppress("unused")
    private fun unusedHelperRef(c: Int) = darkenColor(c, 0.9f)
}
