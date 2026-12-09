package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.data.model.ThumbnailBanglaFont
import com.example.data.model.ThumbnailExtraTextLayer
import com.example.data.model.ThumbnailLayoutStyle
import com.example.data.model.ThumbnailStudioConfig
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pixel-calibrated 16:9 YouTube Thumbnail Canvas renderer (1280x720 HD export & 640x360 fast preview).
 * Uses real visible Bengali glyph bounds (getTextBounds) for optical height normalization & vertical
 * centering so bar heights, margins, and letter proportions match the reference thumbnails identically
 * across ALL 16 Bengali fonts and imported custom .TTF/.OTF fonts without jumping big or small.
 */
object ThumbnailStudioRenderer {

    const val EXPORT_WIDTH = 1280
    const val EXPORT_HEIGHT = 720
    const val PREVIEW_WIDTH = 640
    const val PREVIEW_HEIGHT = 360

    // Core Bengali consonants with matra used to calibrate true optical letter height across any font
    private const val BENGALI_OPTICAL_PROBE = "কবগহমর"

    fun render(
        context: Context,
        sourcePhoto: Bitmap?,
        config: ThumbnailStudioConfig,
        width: Int = EXPORT_WIDTH,
        height: Int = EXPORT_HEIGHT
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scale = width / 1280f

        // 1. Background Photo (100% original natural color by default unless user adjusts contrast/sat)
        if (sourcePhoto != null && !sourcePhoto.isRecycled) {
            drawEnhancedPhoto(canvas, sourcePhoto, config, width, height)
        } else {
            drawStudioPlaceholderBackdrop(canvas, config, width, height)
        }

        // 2. Optional Cinematic Vignette
        if (config.vignetteIntensity > 0.01f) {
            drawCinematicVignette(canvas, config, width, height)
        }

        // 3. Resolve Primary & Kicker Typefaces
        val mainTypeface = resolveTypeface(context, config.font, config.customFontPath)
        val kickerTypeface = if (!config.customFontPath.isNullOrBlank()) {
            mainTypeface
        } else {
            resolveTypeface(context, config.kickerFont, null)
        }

        // 4. Layout-specific pixel-calibrated text composition
        when (config.layout) {
            ThumbnailLayoutStyle.SPLIT_BAR_BOTTOM -> drawSplitDualBar(
                canvas = canvas,
                config = config,
                typeface = mainTypeface,
                width = width,
                height = height,
                scale = scale
            )

            ThumbnailLayoutStyle.STACKED_BAR_BOTTOM_LEFT,
            ThumbnailLayoutStyle.STACKED_BAR_TOP_LEFT -> drawStackedDualBars(
                canvas = canvas,
                config = config,
                typeface = mainTypeface,
                width = width,
                height = height,
                scale = scale
            )

            ThumbnailLayoutStyle.HORROR_HERO_LEFT,
            ThumbnailLayoutStyle.HORROR_HERO_RIGHT -> drawHorrorHeroTypography(
                canvas = canvas,
                config = config,
                kickerTypeface = kickerTypeface,
                heroTypeface = mainTypeface,
                width = width,
                height = height,
                scale = scale
            )

            ThumbnailLayoutStyle.CINEMA_DUAL_BOTTOM -> drawCinemaDualBottom(
                canvas = canvas,
                config = config,
                kickerTypeface = kickerTypeface,
                heroTypeface = mainTypeface,
                width = width,
                height = height,
                scale = scale
            )
        }

        // 5. Custom Extra Text Layers (works on Horror & every template!)
        if (config.extraTextLayers.isNotEmpty()) {
            drawExtraTextLayers(
                context = context,
                canvas = canvas,
                config = config,
                width = width,
                height = height,
                scale = scale
            )
        }

        // 6. Optional Top-Right Corner Category Stamp (e.g., "থাই / হরর")
        if (config.showCornerBadge &&
            (config.cornerBadgeTop.isNotBlank() || config.cornerBadgeBottom.isNotBlank())
        ) {
            drawCornerCategoryStamp(
                canvas = canvas,
                config = config,
                typeface = mainTypeface,
                width = width,
                height = height,
                scale = scale
            )
        }

        // 7. Optional Translucent Channel Watermark
        if (config.watermarkText.isNotBlank()) {
            drawWatermark(canvas, config, kickerTypeface, width, height, scale)
        }

        // 8. Crisp Outer Frame Border (exact 4px..22px calibrated width on 1280x720)
        if (config.borderEnabled && config.borderThickness > 0.01f && Color.alpha(config.borderColor) > 0) {
            drawOuterFrameBorder(canvas, config, width, height, scale)
        }

        return bitmap
    }

    /**
     * Calibrates Paint.textSize so that core Bengali glyphs have an EXACT visible pixel height
     * regardless of which Bengali font (or custom .TTF) is active. Eliminates size jumps!
     */
    private fun textSizeForOpticalHeight(paint: TextPaint, targetCoreGlyphHeightPx: Float): Float {
        val probe = TextPaint(paint).apply { textSize = 100f }
        val bounds = Rect()
        probe.getTextBounds(BENGALI_OPTICAL_PROBE, 0, BENGALI_OPTICAL_PROBE.length, bounds)
        val measuredH = bounds.height().toFloat().coerceAtLeast(32f)
        return (targetCoreGlyphHeightPx * (100f / measuredH)).coerceAtLeast(10f)
    }

    /**
     * Computes exact baseline Y so Bengali letters sit optically dead-centered inside [topY..bottomY],
     * matching the tight top/bottom padding in the reference thumbnails.
     */
    private fun opticalCenterBaselineY(
        paint: TextPaint,
        sampleText: String,
        topY: Float,
        bottomY: Float
    ): Float {
        val coreBounds = Rect()
        paint.getTextBounds(BENGALI_OPTICAL_PROBE, 0, BENGALI_OPTICAL_PROBE.length, coreBounds)
        val textBounds = Rect()
        val clean = sampleText.trim().ifEmpty { BENGALI_OPTICAL_PROBE }
        paint.getTextBounds(clean, 0, clean.length, textBounds)

        // Blend core consonant box (75%) with full vowel-sign box (25%) for natural optical centering
        val opticalTop = coreBounds.top * 0.75f + textBounds.top * 0.25f
        val opticalBottom = coreBounds.bottom * 0.75f + textBounds.bottom * 0.25f
        val centerY = (topY + bottomY) * 0.5f
        return centerY - (opticalTop + opticalBottom) * 0.5f
    }

    private fun resolveTypeface(
        context: Context,
        font: ThumbnailBanglaFont,
        customFontPath: String?
    ): Typeface {
        if (!customFontPath.isNullOrBlank()) {
            val file = File(customFontPath)
            if (file.exists() && file.isFile) {
                val custom = runCatching { Typeface.createFromFile(file) }.getOrNull()
                if (custom != null) {
                    return if (font.forceBold) Typeface.create(custom, Typeface.BOLD) else custom
                }
            }
        }
        val base = ResourcesCompat.getFont(context, font.fontRes) ?: Typeface.SANS_SERIF
        return if (font.forceBold) Typeface.create(base, Typeface.BOLD) else base
    }

    private fun configureTextPaint(
        paint: TextPaint,
        typeface: Typeface,
        font: ThumbnailBanglaFont,
        hasCustomFont: Boolean
    ) {
        paint.typeface = typeface
        paint.isAntiAlias = true
        paint.isSubpixelText = true
        paint.isFakeBoldText = font.fakeBold
        paint.textScaleX = if (hasCustomFont) 1.0f else font.scaleX
        paint.textSkewX = if (hasCustomFont) 0.0f else font.skewX
    }

    private fun drawEnhancedPhoto(
        canvas: Canvas,
        photo: Bitmap,
        config: ThumbnailStudioConfig,
        width: Int,
        height: Int
    ) {
        val srcW = photo.width.toFloat().coerceAtLeast(1f)
        val srcH = photo.height.toFloat().coerceAtLeast(1f)
        val targetAspect = width.toFloat() / height.toFloat()
        val srcAspect = srcW / srcH

        val baseCropW: Float
        val baseCropH: Float
        if (srcAspect > targetAspect) {
            baseCropH = srcH
            baseCropW = srcH * targetAspect
        } else {
            baseCropW = srcW
            baseCropH = srcW / targetAspect
        }

        val zoom = config.photoZoom.coerceIn(1.0f, 2.0f)
        val cropW = baseCropW / zoom
        val cropH = baseCropH / zoom

        val maxOffsetX = (srcW - cropW).coerceAtLeast(0f)
        val maxOffsetY = (srcH - cropH).coerceAtLeast(0f)
        val cropLeft = maxOffsetX * config.photoOffsetX.coerceIn(0f, 1f)
        val cropTop = maxOffsetY * config.photoOffsetY.coerceIn(0f, 1f)

        val srcRect = Rect(
            cropLeft.roundToInt().coerceIn(0, photo.width - 1),
            cropTop.roundToInt().coerceIn(0, photo.height - 1),
            (cropLeft + cropW).roundToInt().coerceIn(1, photo.width),
            (cropTop + cropH).roundToInt().coerceIn(1, photo.height)
        )
        val dstRect = RectF(0f, 0f, width.toFloat(), height.toFloat())

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val contrast = config.photoContrast.coerceIn(0.8f, 1.5f)
        val saturation = config.photoSaturation.coerceIn(0.4f, 1.6f)
        if (abs(contrast - 1f) > 0.01f || abs(saturation - 1f) > 0.01f) {
            val cm = ColorMatrix()
            cm.setSaturation(saturation)
            val translate = (-0.5f * contrast + 0.5f) * 255f
            val contrastMatrix = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            cm.postConcat(contrastMatrix)
            paint.colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(photo, srcRect, dstRect, paint)
    }

    private fun drawStudioPlaceholderBackdrop(
        canvas: Canvas,
        config: ThumbnailStudioConfig,
        width: Int,
        height: Int
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(
                    Color.parseColor("#111622"),
                    Color.parseColor("#1D2638"),
                    Color.parseColor("#0B0E14")
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val glowColor = if (config.layout == ThumbnailLayoutStyle.HORROR_HERO_LEFT ||
            config.layout == ThumbnailLayoutStyle.HORROR_HERO_RIGHT
        ) {
            Color.argb(65, 220, 38, 38)
        } else {
            Color.argb(55, 250, 204, 21)
        }
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.65f, height * 0.40f, width * 0.45f,
                intArrayOf(glowColor, Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glow)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(18, 255, 255, 255)
            strokeWidth = 1f
        }
        val step = width / 12f
        var x = step
        while (x < width) {
            canvas.drawLine(x, 0f, x, height.toFloat(), gridPaint)
            x += step
        }
        var y = step
        while (y < height) {
            canvas.drawLine(0f, y, width.toFloat(), y, gridPaint)
            y += step
        }
    }

    private fun drawCinematicVignette(
        canvas: Canvas,
        config: ThumbnailStudioConfig,
        width: Int,
        height: Int
    ) {
        val alphaMax = (config.vignetteIntensity.coerceIn(0f, 0.85f) * 235).roundToInt()
        when (config.layout) {
            ThumbnailLayoutStyle.HORROR_HERO_LEFT -> {
                val sideFade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, width * 0.60f, 0f,
                        intArrayOf(Color.argb(alphaMax, 0, 0, 0), Color.TRANSPARENT),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width * 0.60f, height.toFloat(), sideFade)
            }

            ThumbnailLayoutStyle.HORROR_HERO_RIGHT -> {
                val sideFade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        width.toFloat(), 0f, width * 0.40f, 0f,
                        intArrayOf(Color.argb(alphaMax, 0, 0, 0), Color.TRANSPARENT),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(width * 0.40f, 0f, width.toFloat(), height.toFloat(), sideFade)
            }

            else -> {
                val bottomFade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, height * 0.45f, 0f, height.toFloat(),
                        intArrayOf(Color.TRANSPARENT, Color.argb(alphaMax, 0, 0, 0)),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, height * 0.45f, width.toFloat(), height.toFloat(), bottomFade)
            }
        }
    }

    private fun borderStrokePx(config: ThumbnailStudioConfig, scale: Float): Float {
        if (!config.borderEnabled || config.borderThickness <= 0.01f) return 0f
        // Maps 0.17 -> 7px (thin yellow refs), 0.65 -> 16px (bold yellow-black refs), 1.0 -> 23px
        return (4f + config.borderThickness.coerceIn(0f, 1f) * 19f) * scale
    }

    private fun drawOuterFrameBorder(
        canvas: Canvas,
        config: ThumbnailStudioConfig,
        width: Int,
        height: Int,
        scale: Float
    ) {
        val strokePx = borderStrokePx(config, scale)
        if (strokePx <= 0.5f) return
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.borderColor
            style = Paint.Style.STROKE
            strokeWidth = strokePx
        }
        val half = strokePx / 2f
        canvas.drawRect(half, half, width - half, height - half, borderPaint)
    }

    /**
     * LAYOUT 1: SPLIT_BAR_BOTTOM (Pixel-calibrated to all 6 Split Bar references!)
     * - Reference Yellow+Black (`20260729`..`20261209`): crisp 84px tall bar, 46px optical glyph height,
     *   tight 18px horizontal padding, zero vertical seam, zero box shadow, ~64-78% width centered.
     * - Reference Yellow+Blue (`এক রাতেই পুরো বাড়ি | কালো দেয়ালে বন্ধ!`): crisp 92px tall bar, 0.895f Y.
     */
    private fun drawSplitDualBar(
        canvas: Canvas,
        config: ThumbnailStudioConfig,
        typeface: Typeface,
        width: Int,
        height: Int,
        scale: Float
    ) {
        val leftText = config.primaryText.replace('\n', ' ').trim()
        val rightText = config.secondaryText.replace('\n', ' ').trim()
        if (leftText.isEmpty() && rightText.isEmpty()) return

        val hasCustomFont = !config.customFontPath.isNullOrBlank()
        val borderPx = borderStrokePx(config, scale)
        val safeSideMargin = borderPx + 24f * scale
        val maxTotalWidth = if (config.boxAutoFit) {
            (width - safeSideMargin * 2f).coerceAtMost(width * 0.90f)
        } else {
            (width - safeSideMargin * 2f)
        }

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        configureTextPaint(paint, typeface, config.font, hasCustomFont)

        // Exact calibrated optical core Bengali letter height = 47px on 1280x720 at textScale = 1.0f
        var opticalCoreH = 47f * config.textScale.coerceIn(0.65f, 1.45f) * scale
        val minOpticalCoreH = 22f * scale
        val padScale = config.boxPaddingScale.coerceIn(0.55f, 1.85f)
        val heightScale = config.boxHeightScale.coerceIn(0.72f, 1.55f)

        val fitLimitWidth = if (config.boxAutoFit) {
            maxTotalWidth
        } else {
            (maxTotalWidth * config.manualBoxWidthRatio.coerceIn(0.30f, 0.98f)).coerceAtLeast(160f * scale)
        }

        var padH = (opticalCoreH * 0.44f * padScale)
        var textSizePx = textSizeForOpticalHeight(paint, opticalCoreH)

        // Shrink smoothly only if user types an unusually long sentence
        while (opticalCoreH > minOpticalCoreH) {
            paint.textSize = textSizePx
            padH = opticalCoreH * 0.44f * padScale
            val w1 = if (leftText.isNotEmpty()) paint.measureText(leftText) + padH * 2f else 0f
            val w2 = if (rightText.isNotEmpty()) paint.measureText(rightText) + padH * 2f else 0f
            if (w1 + w2 <= fitLimitWidth) break
            opticalCoreH -= 1.5f * scale
            textSizePx = textSizeForOpticalHeight(paint, opticalCoreH)
        }

        paint.textSize = textSizePx
        // Reference bar height is strictly ~1.84x core consonant height (~86px on 1280x720 — sleek & tight!)
        val barHeight = opticalCoreH * 1.84f * heightScale
        val textW1 = if (leftText.isNotEmpty()) paint.measureText(leftText) else 0f
        val textW2 = if (rightText.isNotEmpty()) paint.measureText(rightText) else 0f
        val autoLeftW = if (leftText.isNotEmpty()) textW1 + padH * 2f else 0f
        val autoRightW = if (rightText.isNotEmpty()) textW2 + padH * 2f else 0f
        val autoTotalW = autoLeftW + autoRightW

        val leftW: Float
        val rightW: Float
        if (config.boxAutoFit || autoTotalW >= fitLimitWidth) {
            leftW = autoLeftW
            rightW = autoRightW
        } else {
            // Manual width mode: stretch both boxes smoothly to exact manualBoxWidthRatio while centering text
            val extra = fitLimitWidth - autoTotalW
            if (leftText.isNotEmpty() && rightText.isNotEmpty()) {
                val leftShare = autoLeftW / autoTotalW.coerceAtLeast(1f)
                leftW = autoLeftW + extra * leftShare
                rightW = autoRightW + extra * (1f - leftShare)
            } else if (leftText.isNotEmpty()) {
                leftW = fitLimitWidth
                rightW = 0f
            } else {
                leftW = 0f
                rightW = fitLimitWidth
            }
        }
        val totalW = leftW + rightW

        val safeTopBottom = borderPx + 10f * scale
        val centerX = (width * config.textBlockX.coerceIn(0.05f, 0.95f))
            .coerceIn(safeSideMargin + totalW / 2f, width - safeSideMargin - totalW / 2f)
        val centerY = (height * config.textBlockY.coerceIn(0.08f, 0.94f))
            .coerceIn(safeTopBottom + barHeight / 2f, height - safeTopBottom - barHeight / 2f)

        val startX = centerX - totalW / 2f
        val topY = centerY - barHeight / 2f
        val bottomY = topY + barHeight
        val cornerPx = config.boxCornerRadius.coerceIn(0f, 22f) * scale

        // Only draw box shadow if user explicitly increased shadowIntensity > 0
        if (config.shadowIntensity > 0.05f &&
            (Color.alpha(config.box1BgColor) > 0 || Color.alpha(config.box2BgColor) > 0)
        ) {
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((config.shadowIntensity * 125).roundToInt(), 0, 0, 0)
            }
            val off = 5f * scale
            canvas.drawRoundRect(
                RectF(startX + off, topY + off, startX + totalW + off, bottomY + off),
                cornerPx, cornerPx, shadowPaint
            )
        }

        val leftRect = RectF(startX, topY, startX + leftW, bottomY)
        val rightRect = RectF(startX + leftW, topY, startX + totalW, bottomY)

        // Flush dual solid bars (0px gap between left and right halves!)
        if (leftText.isNotEmpty() && Color.alpha(config.box1BgColor) > 0) {
            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = config.box1BgColor }
            if (cornerPx <= 0.5f || rightText.isEmpty()) {
                canvas.drawRoundRect(leftRect, cornerPx, cornerPx, boxPaint)
            } else {
                canvas.drawRoundRect(leftRect, cornerPx, cornerPx, boxPaint)
                canvas.drawRect(leftRect.right - cornerPx, leftRect.top, leftRect.right, leftRect.bottom, boxPaint)
            }
        }
        if (rightText.isNotEmpty() && Color.alpha(config.box2BgColor) > 0) {
            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = config.box2BgColor }
            if (cornerPx <= 0.5f || leftText.isEmpty()) {
                canvas.drawRoundRect(rightRect, cornerPx, cornerPx, boxPaint)
            } else {
                canvas.drawRoundRect(rightRect, cornerPx, cornerPx, boxPaint)
                canvas.drawRect(rightRect.left, rightRect.top, rightRect.left + cornerPx, rightRect.bottom, boxPaint)
            }
        }

        // Single shared optical baseline so the Bengali matra aligns in ONE razor-straight horizontal line!
        val baselineY = opticalCenterBaselineY(paint, "$leftText $rightText", topY, bottomY)

        if (leftText.isNotEmpty()) {
            val leftTextX = leftRect.left + (leftW - textW1) * 0.5f
            drawStyledTextLine(
                canvas = canvas,
                text = leftText,
                x = leftTextX,
                baselineY = baselineY,
                paint = paint,
                fillColor = config.box1TextColor,
                config = config,
                scale = scale,
                apply3D = false,
                forceShadow = Color.alpha(config.box1BgColor) == 0
            )
        }
        if (rightText.isNotEmpty()) {
            val rightTextX = rightRect.left + (rightW - textW2) * 0.5f
            drawStyledTextLine(
                canvas = canvas,
                text = rightText,
                x = rightTextX,
                baselineY = baselineY,
                paint = paint,
                fillColor = config.box2TextColor,
                config = config,
                scale = scale,
                apply3D = false,
                forceShadow = Color.alpha(config.box2BgColor) == 0
            )
        }
    }

    /**
     * LAYOUT 2 & 3: STACKED_BAR_BOTTOM_LEFT / STACKED_BAR_TOP_LEFT (Images 4, 7, 8)
     * Exact pixel-match:
     * - Each bar ~96px tall on 1280x720, optical glyph height ~50px, 0px vertical gap between rows!
     * - Each bar hugs its own line width tightly (+20px padding left/right), left edges perfectly flush.
     */
    private fun drawStackedDualBars(
        canvas: Canvas,
        config: ThumbnailStudioConfig,
        typeface: Typeface,
        width: Int,
        height: Int,
        scale: Float
    ) {
        val line1 = config.primaryText.replace('\n', ' ').trim()
        val line2 = config.secondaryText.replace('\n', ' ').trim()
        if (line1.isEmpty() && line2.isEmpty()) return

        val hasCustomFont = !config.customFontPath.isNullOrBlank()
        val borderPx = borderStrokePx(config, scale)
        val safeMargin = borderPx + 24f * scale
        val maxBoxWidth = width - safeMargin * 2f

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        configureTextPaint(paint, typeface, config.font, hasCustomFont)

        // Exact optical core glyph height = 50px on 1280x720 -> produces exact ~96px tall bars!
        var opticalCoreH = 50f * config.textScale.coerceIn(0.65f, 1.45f) * scale
        val minOpticalCoreH = 24f * scale
        val padScale = config.boxPaddingScale.coerceIn(0.55f, 1.85f)
        val heightScale = config.boxHeightScale.coerceIn(0.72f, 1.55f)
        val targetMaxBoxW = if (config.boxAutoFit) {
            maxBoxWidth
        } else {
            (maxBoxWidth * config.manualBoxWidthRatio.coerceIn(0.30f, 0.98f)).coerceAtLeast(160f * scale)
        }

        var padH = opticalCoreH * 0.42f * padScale
        var textSizePx = textSizeForOpticalHeight(paint, opticalCoreH)

        while (opticalCoreH > minOpticalCoreH) {
            paint.textSize = textSizePx
            padH = opticalCoreH * 0.42f * padScale
            val w1 = if (line1.isNotEmpty()) paint.measureText(line1) + padH * 2f else 0f
            val w2 = if (line2.isNotEmpty()) paint.measureText(line2) + padH * 2f else 0f
            if (max(w1, w2) <= targetMaxBoxW) break
            opticalCoreH -= 1.5f * scale
            textSizePx = textSizeForOpticalHeight(paint, opticalCoreH)
        }

        paint.textSize = textSizePx
        val rowHeight = opticalCoreH * 1.92f * heightScale
        val naturalW1 = if (line1.isNotEmpty()) paint.measureText(line1) + padH * 2f else 0f
        val naturalW2 = if (line2.isNotEmpty()) paint.measureText(line2) + padH * 2f else 0f
        val w1 = if (line1.isEmpty()) 0f else if (config.boxAutoFit) naturalW1 else max(naturalW1, targetMaxBoxW)
        val w2 = if (line2.isEmpty()) 0f else if (config.boxAutoFit) naturalW2 else max(naturalW2, targetMaxBoxW)
        val maxW = max(w1, w2)
        val totalH = (if (line1.isNotEmpty()) rowHeight else 0f) + (if (line2.isNotEmpty()) rowHeight else 0f)

        val safeY = borderPx + 14f * scale
        val anchorLeft = (width * config.textBlockX.coerceIn(0.015f, 0.90f))
            .coerceIn(safeMargin, (width - safeMargin - maxW).coerceAtLeast(safeMargin))
        val centerY = (height * config.textBlockY.coerceIn(0.08f, 0.92f))
            .coerceIn(safeY + totalH / 2f, height - safeY - totalH / 2f)
        var currentTop = centerY - totalH / 2f
        val cornerPx = config.boxCornerRadius.coerceIn(0f, 20f) * scale

        fun drawSingleRow(text: String, boxW: Float, bgColor: Int, textColor: Int) {
            if (text.isEmpty()) return
            val rowBottom = currentTop + rowHeight
            val rect = RectF(anchorLeft, currentTop, anchorLeft + boxW, rowBottom)
            if (Color.alpha(bgColor) > 0) {
                if (config.shadowIntensity > 0.05f) {
                    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb((config.shadowIntensity * 115).roundToInt(), 0, 0, 0)
                    }
                    val off = 5f * scale
                    canvas.drawRoundRect(
                        RectF(rect.left + off, rect.top + off, rect.right + off, rect.bottom + off),
                        cornerPx, cornerPx, shadowPaint
                    )
                }
                val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
                canvas.drawRoundRect(rect, cornerPx, cornerPx, boxPaint)
            }
            val baselineY = opticalCenterBaselineY(paint, text, currentTop, rowBottom)
            drawStyledTextLine(
                canvas = canvas,
                text = text,
                x = rect.left + padH,
                baselineY = baselineY,
                paint = paint,
                fillColor = textColor,
                config = config,
                scale = scale,
                apply3D = false,
                forceShadow = Color.alpha(bgColor) == 0
            )
            currentTop = rowBottom // Exact 0px seam between Yellow top bar and Royal Blue bottom bar!
        }

        drawSingleRow(line1, w1, config.box1BgColor, config.box1TextColor)
        drawSingleRow(line2, w2, config.box2BgColor, config.box2TextColor)
    }

    /**
     * LAYOUT 4 & 5: HORROR_HERO_LEFT / HORROR_HERO_RIGHT (Images 1, 2, 3, 5)
     * Uses real glyph bounds so kicker line(s) sit SUPER TIGHT directly above the MASSIVE 3x hero word
     * with exact left-zone poster proportions ("অভিশপ্ত / কবর", "দেতি কালোজাদু / গ্রাম", "বুদ্দো পাহাড়ের / জীন", "নয়া ব্রিজের / বলি").
     */
    private fun drawHorrorHeroTypography(
        canvas: Canvas,
        config: ThumbnailStudioConfig,
        kickerTypeface: Typeface,
        heroTypeface: Typeface,
        width: Int,
        height: Int,
        scale: Float
    ) {
        val kickerLines = config.primaryText
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val heroText = config.secondaryText.replace('\n', ' ').trim()
        if (kickerLines.isEmpty() && heroText.isEmpty()) return

        val hasCustomFont = !config.customFontPath.isNullOrBlank()
        val maxColWidth = width * 0.48f
        val margin = 36f * scale

        val kickerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        configureTextPaint(kickerPaint, kickerTypeface, config.kickerFont, hasCustomFont)

        // Exact optical kicker glyph height = 48px on 1280x720
        var kickerOpticalH = 48f * config.textScale.coerceIn(0.65f, 1.45f) * scale
        val minKickerOpticalH = 22f * scale
        var kickerSizePx = textSizeForOpticalHeight(kickerPaint, kickerOpticalH)
        if (kickerLines.isNotEmpty()) {
            while (kickerOpticalH > minKickerOpticalH) {
                kickerPaint.textSize = kickerSizePx
                val widest = kickerLines.maxOf { kickerPaint.measureText(it) }
                if (widest <= maxColWidth) break
                kickerOpticalH -= 1.5f * scale
                kickerSizePx = textSizeForOpticalHeight(kickerPaint, kickerOpticalH)
            }
            kickerPaint.textSize = kickerSizePx
        }

        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        configureTextPaint(heroPaint, heroTypeface, config.font, hasCustomFont)
        // Massive hero optical height = ~3.0x kicker (~144px core body, ~195px with ascenders/descenders!)
        var heroOpticalH = (kickerOpticalH * config.heroWordScale.coerceIn(1.5f, 3.4f))
            .coerceAtMost(185f * scale)
        val minHeroOpticalH = 48f * scale
        var heroSizePx = textSizeForOpticalHeight(heroPaint, heroOpticalH)
        if (heroText.isNotEmpty()) {
            while (heroOpticalH > minHeroOpticalH) {
                heroPaint.textSize = heroSizePx
                if (heroPaint.measureText(heroText) <= maxColWidth) break
                heroOpticalH -= 3f * scale
                heroSizePx = textSizeForOpticalHeight(heroPaint, heroOpticalH)
            }
            heroPaint.textSize = heroSizePx
        }

        // Measure REAL visual bounds of every kicker line & the hero word so vertical gaps stay razor-tight!
        val kickerLineRects = kickerLines.map { line ->
            Rect().also { kickerPaint.getTextBounds(line, 0, line.length, it) }
        }
        val heroRect = Rect()
        if (heroText.isNotEmpty()) {
            heroPaint.getTextBounds(heroText, 0, heroText.length, heroRect)
        }

        val kickerGap = 10f * scale
        val kickerToHeroGap = 10f * scale
        val kickerBlockH = if (kickerLineRects.isEmpty()) 0f else {
            kickerLineRects.sumOf { it.height() }.toFloat() + kickerGap * (kickerLineRects.size - 1)
        }
        val heroVisualH = if (heroText.isNotEmpty()) heroRect.height().toFloat() else 0f
        val totalVisualH = kickerBlockH +
            (if (kickerLines.isNotEmpty() && heroText.isNotEmpty()) kickerToHeroGap else 0f) +
            heroVisualH

        val kickerMaxW = kickerLines.maxOfOrNull { kickerPaint.measureText(it) } ?: 0f
        val heroW = if (heroText.isNotEmpty()) heroPaint.measureText(heroText) else 0f
        val blockW = max(kickerMaxW, heroW)

        val centerX = (width * config.textBlockX.coerceIn(0.08f, 0.92f))
            .coerceIn(margin + blockW / 2f, width - margin - blockW / 2f)
        val centerY = (height * config.textBlockY.coerceIn(0.12f, 0.88f))
            .coerceIn(margin + totalVisualH / 2f, height - margin - totalVisualH / 2f)

        var yTop = centerY - totalVisualH / 2f

        kickerLines.forEachIndexed { idx, line ->
            val rect = kickerLineRects[idx]
            val lw = kickerPaint.measureText(line)
            val x = when {
                kickerLines.size > 1 && idx == 0 -> centerX - blockW * 0.44f
                kickerLines.size > 1 -> centerX - lw * 0.34f
                else -> centerX - blockW * 0.48f
            }.coerceIn(margin, width - margin - lw)
            val baseline = yTop - rect.top

            if (Color.alpha(config.box1BgColor) > 0) {
                val padH = 14f * scale
                val padV = 6f * scale
                val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = config.box1BgColor }
                canvas.drawRoundRect(
                    RectF(x - padH, yTop - padV, x + lw + padH, yTop + rect.height() + padV),
                    config.boxCornerRadius * scale, config.boxCornerRadius * scale, bp
                )
            }

            drawStyledTextLine(
                canvas = canvas,
                text = line,
                x = x,
                baselineY = baseline,
                paint = kickerPaint,
                fillColor = config.box1TextColor,
                config = config,
                scale = scale,
                apply3D = false,
                forceShadow = config.shadowIntensity > 0.08f
            )
            yTop += rect.height() + kickerGap
        }

        if (heroText.isNotEmpty()) {
            if (kickerLines.isNotEmpty()) {
                yTop += (kickerToHeroGap - kickerGap)
            }
            val heroX = (centerX - heroW / 2f).coerceIn(margin, width - margin - heroW)
            val heroBaseline = yTop - heroRect.top

            if (Color.alpha(config.box2BgColor) > 0) {
                val padH = 18f * scale
                val padV = 8f * scale
                val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = config.box2BgColor }
                canvas.drawRoundRect(
                    RectF(heroX - padH, yTop - padV, heroX + heroW + padH, yTop + heroVisualH + padV),
                    config.boxCornerRadius * scale, config.boxCornerRadius * scale, bp
                )
            }

            drawStyledTextLine(
                canvas = canvas,
                text = heroText,
                x = heroX,
                baselineY = heroBaseline,
                paint = heroPaint,
                fillColor = config.box2TextColor,
                config = config,
                scale = scale,
                apply3D = config.glossy3DEffect,
                forceShadow = config.shadowIntensity > 0.08f
            )
        }
    }

    /**
     * LAYOUT 6: CINEMA_DUAL_BOTTOM
     */
    private fun drawCinemaDualBottom(
        canvas: Canvas,
        config: ThumbnailStudioConfig,
        kickerTypeface: Typeface,
        heroTypeface: Typeface,
        width: Int,
        height: Int,
        scale: Float
    ) {
        val line1 = config.primaryText.replace('\n', ' ').trim()
        val line2 = config.secondaryText.replace('\n', ' ').trim()
        if (line1.isEmpty() && line2.isEmpty()) return

        val hasCustomFont = !config.customFontPath.isNullOrBlank()
        val margin = borderStrokePx(config, scale) + 32f * scale
        val maxW = width - margin * 2f

        val p1 = TextPaint(Paint.ANTI_ALIAS_FLAG)
        configureTextPaint(p1, kickerTypeface, config.kickerFont, hasCustomFont)
        var opt1 = 42f * config.textScale.coerceIn(0.65f, 1.45f) * scale
        var s1 = textSizeForOpticalHeight(p1, opt1)
        if (line1.isNotEmpty()) {
            while (opt1 > 20f * scale) {
                p1.textSize = s1
                if (p1.measureText(line1) <= maxW) break
                opt1 -= 1.5f * scale
                s1 = textSizeForOpticalHeight(p1, opt1)
            }
            p1.textSize = s1
        }

        val p2 = TextPaint(Paint.ANTI_ALIAS_FLAG)
        configureTextPaint(p2, heroTypeface, config.font, hasCustomFont)
        var opt2 = 62f * config.textScale.coerceIn(0.65f, 1.45f) * scale
        var s2 = textSizeForOpticalHeight(p2, opt2)
        if (line2.isNotEmpty()) {
            while (opt2 > 26f * scale) {
                p2.textSize = s2
                if (p2.measureText(line2) <= maxW) break
                opt2 -= 2f * scale
                s2 = textSizeForOpticalHeight(p2, opt2)
            }
            p2.textSize = s2
        }

        val r1 = Rect().also { if (line1.isNotEmpty()) p1.getTextBounds(line1, 0, line1.length, it) }
        val r2 = Rect().also { if (line2.isNotEmpty()) p2.getTextBounds(line2, 0, line2.length, it) }
        val gap = if (line1.isNotEmpty() && line2.isNotEmpty()) 14f * scale else 0f
        val totalH = r1.height() + r2.height() + gap

        val centerX = width * config.textBlockX.coerceIn(0.15f, 0.85f)
        val centerY = (height * config.textBlockY.coerceIn(0.14f, 0.90f))
            .coerceIn(margin + totalH / 2f, height - margin - totalH / 2f)
        var yTop = centerY - totalH / 2f

        if (line1.isNotEmpty()) {
            val w1 = p1.measureText(line1)
            val x1 = (centerX - w1 / 2f).coerceIn(margin, width - margin - w1)
            if (Color.alpha(config.box1BgColor) > 0) {
                val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = config.box1BgColor }
                canvas.drawRoundRect(
                    RectF(x1 - 18f * scale, yTop - 8f * scale, x1 + w1 + 18f * scale, yTop + r1.height() + 8f * scale),
                    config.boxCornerRadius * scale, config.boxCornerRadius * scale, bp
                )
            }
            drawStyledTextLine(
                canvas, line1, x1, yTop - r1.top, p1, config.box1TextColor,
                config, scale, apply3D = false, forceShadow = true
            )
            yTop += r1.height() + gap
        }
        if (line2.isNotEmpty()) {
            val w2 = p2.measureText(line2)
            val x2 = (centerX - w2 / 2f).coerceIn(margin, width - margin - w2)
            if (Color.alpha(config.box2BgColor) > 0) {
                val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = config.box2BgColor }
                canvas.drawRoundRect(
                    RectF(x2 - 20f * scale, yTop - 10f * scale, x2 + w2 + 20f * scale, yTop + r2.height() + 10f * scale),
                    config.boxCornerRadius * scale, config.boxCornerRadius * scale, bp
                )
            }
            drawStyledTextLine(
                canvas, line2, x2, yTop - r2.top, p2, config.box2TextColor,
                config, scale, apply3D = config.glossy3DEffect, forceShadow = true
            )
        }
    }

    private fun drawStyledTextLine(
        canvas: Canvas,
        text: String,
        x: Float,
        baselineY: Float,
        paint: TextPaint,
        fillColor: Int,
        config: ThumbnailStudioConfig,
        scale: Float,
        apply3D: Boolean,
        forceShadow: Boolean
    ) {
        val shadowStrength = config.shadowIntensity.coerceIn(0f, 1f)

        if (forceShadow && shadowStrength > 0.05f) {
            val shadowPaint = TextPaint(paint).apply {
                style = Paint.Style.FILL
                color = Color.argb((shadowStrength * 220).roundToInt(), 0, 0, 0)
                setShadowLayer(
                    (14f * shadowStrength + 4f) * scale,
                    4f * scale,
                    6f * scale,
                    Color.argb((shadowStrength * 235).roundToInt(), 0, 0, 0)
                )
            }
            canvas.drawText(text, x + 2f * scale, baselineY + 3f * scale, shadowPaint)
        }

        if (config.textOutlineEnabled) {
            val strokePaint = TextPaint(paint).apply {
                style = Paint.Style.STROKE
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                strokeWidth = (paint.textSize * 0.09f).coerceIn(3f * scale, 15f * scale)
                color = config.textOutlineColor
            }
            canvas.drawText(text, x, baselineY, strokePaint)
        }

        if (apply3D) {
            val rect = Rect()
            paint.getTextBounds(text, 0, text.length, rect)
            val topY = baselineY + rect.top
            val botY = baselineY + rect.bottom

            val depthPaint = TextPaint(paint).apply {
                style = Paint.Style.FILL
                color = darkenColor(fillColor, 0.42f)
            }
            canvas.drawText(text, x + 4f * scale, baselineY + 5f * scale, depthPaint)

            val gradPaint = TextPaint(paint).apply {
                style = Paint.Style.FILL
                shader = LinearGradient(
                    0f, topY, 0f, botY,
                    intArrayOf(
                        lightenColor(fillColor, 0.28f),
                        fillColor,
                        darkenColor(fillColor, 0.65f)
                    ),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawText(text, x, baselineY, gradPaint)

            val bevelPaint = TextPaint(paint).apply {
                style = Paint.Style.STROKE
                strokeWidth = (paint.textSize * 0.016f).coerceAtLeast(1.4f * scale)
                color = Color.argb(125, 255, 255, 255)
            }
            canvas.drawText(text, x - 1f * scale, baselineY - 1.5f * scale, bevelPaint)
        } else {
            val fillPaint = TextPaint(paint).apply {
                style = Paint.Style.FILL
                color = fillColor
            }
            canvas.drawText(text, x, baselineY, fillPaint)
        }
    }

    /**
     * Exact match to Image 3 top-right corner stacked stamp ("থাই" bright yellow over "হরর" white).
     */
    private fun drawCornerCategoryStamp(
        canvas: Canvas,
        config: ThumbnailStudioConfig,
        typeface: Typeface,
        width: Int,
        height: Int,
        scale: Float
    ) {
        val topWord = config.cornerBadgeTop.trim()
        val bottomWord = config.cornerBadgeBottom.trim()
        val borderPx = borderStrokePx(config, scale)
        val marginRight = borderPx + 24f * scale
        val marginTop = borderPx + 22f * scale

        val topPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            isFakeBoldText = true
        }
        topPaint.textSize = textSizeForOpticalHeight(topPaint, 58f * scale)

        val botPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            isFakeBoldText = true
        }
        botPaint.textSize = textSizeForOpticalHeight(botPaint, 34f * scale)

        val topW = if (topWord.isNotEmpty()) topPaint.measureText(topWord) else 0f
        val botW = if (bottomWord.isNotEmpty()) botPaint.measureText(bottomWord) else 0f
        val blockW = max(topW, botW)
        val centerX = width - marginRight - blockW / 2f

        var yTop = marginTop
        if (topWord.isNotEmpty()) {
            val r = Rect().also { topPaint.getTextBounds(topWord, 0, topWord.length, it) }
            val baseline = yTop - r.top
            drawStampWord(canvas, topWord, centerX - topW / 2f, baseline, topPaint, config.cornerBadgeTopColor, scale)
            yTop += r.height() + 6f * scale
        }
        if (bottomWord.isNotEmpty()) {
            val r = Rect().also { botPaint.getTextBounds(bottomWord, 0, bottomWord.length, it) }
            val baseline = yTop - r.top
            drawStampWord(canvas, bottomWord, centerX - botW / 2f, baseline, botPaint, config.cornerBadgeBottomColor, scale)
        }
    }

    private fun drawStampWord(
        canvas: Canvas,
        text: String,
        x: Float,
        baseline: Float,
        paint: TextPaint,
        fillColor: Int,
        scale: Float
    ) {
        val stroke = TextPaint(paint).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeWidth = (paint.textSize * 0.13f).coerceAtLeast(3.5f * scale)
            color = Color.argb(235, 0, 0, 0)
            setShadowLayer(10f * scale, 3f * scale, 4f * scale, Color.argb(215, 0, 0, 0))
        }
        canvas.drawText(text, x, baseline, stroke)

        val fill = TextPaint(paint).apply {
            style = Paint.Style.FILL
            color = fillColor
        }
        canvas.drawText(text, x, baseline, fill)
    }

    private fun drawWatermark(
        canvas: Canvas,
        config: ThumbnailStudioConfig,
        typeface: Typeface,
        width: Int,
        height: Int,
        scale: Float
    ) {
        val text = config.watermarkText.trim()
        if (text.isEmpty()) return

        val alphaByte = (config.watermarkAlpha.coerceIn(0.15f, 1.0f) * 255).roundToInt()
        val wmColor = Color.argb(
            alphaByte,
            Color.red(config.watermarkColor),
            Color.green(config.watermarkColor),
            Color.blue(config.watermarkColor)
        )
        val strokeAlpha = (alphaByte * 0.45f).roundToInt()

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            textSize = 26f * scale
            color = wmColor
        }
        val tw = paint.measureText(text)
        val borderPx = borderStrokePx(config, scale)
        val x = width - borderPx - 24f * scale - tw
        val y = borderPx + 36f * scale + (if (config.showCornerBadge) 115f * scale else 0f)

        val strokePaint = TextPaint(paint).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f * scale
            color = Color.argb(strokeAlpha, 0, 0, 0)
        }
        canvas.drawText(text, x, y, strokePaint)
        canvas.drawText(text, x, y, paint)
    }

    /**
     * Renders user-added free extra Bengali text layers (great for Horror badges, secondary titles,
     * Episode/Part labels, or custom highlights on any template).
     */
    private fun drawExtraTextLayers(
        context: Context,
        canvas: Canvas,
        config: ThumbnailStudioConfig,
        width: Int,
        height: Int,
        scale: Float
    ) {
        val borderPx = borderStrokePx(config, scale)
        val margin = borderPx + 18f * scale
        val maxLayerWidth = (width - margin * 2f).coerceAtLeast(120f * scale)

        config.extraTextLayers.forEach { layer ->
            val lines = layer.text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) return@forEach

            val hasCustom = !layer.customFontPath.isNullOrBlank()
            val tf = resolveTypeface(context, layer.font, layer.customFontPath)
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
            configureTextPaint(paint, tf, layer.font, hasCustom)

            var opticalH = 54f * layer.sizeScale.coerceIn(0.45f, 2.60f) * scale
            val minOpticalH = 18f * scale
            var sizePx = textSizeForOpticalHeight(paint, opticalH)
            while (opticalH > minOpticalH) {
                paint.textSize = sizePx
                val widest = lines.maxOf { paint.measureText(it) }
                if (widest + opticalH * 0.8f <= maxLayerWidth) break
                opticalH -= 2f * scale
                sizePx = textSizeForOpticalHeight(paint, opticalH)
            }
            paint.textSize = sizePx

            val rects = lines.map { line ->
                Rect().also { paint.getTextBounds(line, 0, line.length, it) }
            }
            val lineGap = (opticalH * 0.24f).coerceAtLeast(6f * scale)
            val totalTextH = rects.sumOf { it.height() }.toFloat() + lineGap * (rects.size - 1)
            val widestW = lines.maxOf { paint.measureText(it) }
            val padH = opticalH * 0.38f
            val padV = opticalH * 0.28f

            val centerX = (width * layer.x.coerceIn(0.05f, 0.95f))
                .coerceIn(margin + widestW / 2f, width - margin - widestW / 2f)
            val centerY = (height * layer.y.coerceIn(0.06f, 0.94f))
                .coerceIn(margin + totalTextH / 2f, height - margin - totalTextH / 2f)

            canvas.save()
            if (abs(layer.rotationDeg) > 0.2f) {
                canvas.rotate(layer.rotationDeg.coerceIn(-30f, 30f), centerX, centerY)
            }

            // Optional auto-fit background box behind the extra text layer
            if (Color.alpha(layer.bgColor) > 0) {
                val boxRect = RectF(
                    centerX - widestW / 2f - padH,
                    centerY - totalTextH / 2f - padV,
                    centerX + widestW / 2f + padH,
                    centerY + totalTextH / 2f + padV
                )
                val radius = (config.boxCornerRadius.coerceAtLeast(6f)) * scale
                if (layer.shadowIntensity > 0.05f) {
                    val shPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb((layer.shadowIntensity * 130).roundToInt(), 0, 0, 0)
                    }
                    canvas.drawRoundRect(
                        RectF(boxRect.left + 4f * scale, boxRect.top + 5f * scale, boxRect.right + 4f * scale, boxRect.bottom + 5f * scale),
                        radius, radius, shPaint
                    )
                }
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = layer.bgColor }
                canvas.drawRoundRect(boxRect, radius, radius, bgPaint)
            }

            var yTop = centerY - totalTextH / 2f
            lines.forEachIndexed { idx, line ->
                val r = rects[idx]
                val lw = paint.measureText(line)
                val x = centerX - lw / 2f
                val baseline = yTop - r.top

                if (layer.shadowIntensity > 0.05f && Color.alpha(layer.bgColor) == 0) {
                    val shadowP = TextPaint(paint).apply {
                        style = Paint.Style.FILL
                        color = Color.argb((layer.shadowIntensity * 225).roundToInt(), 0, 0, 0)
                        setShadowLayer(
                            (12f * layer.shadowIntensity + 3f) * scale,
                            3f * scale,
                            5f * scale,
                            Color.argb((layer.shadowIntensity * 235).roundToInt(), 0, 0, 0)
                        )
                    }
                    canvas.drawText(line, x + 2f * scale, baseline + 2.5f * scale, shadowP)
                }

                if (layer.outlineEnabled) {
                    val strokeP = TextPaint(paint).apply {
                        style = Paint.Style.STROKE
                        strokeJoin = Paint.Join.ROUND
                        strokeCap = Paint.Cap.ROUND
                        strokeWidth = (paint.textSize * 0.10f).coerceIn(3f * scale, 14f * scale)
                        color = layer.outlineColor
                    }
                    canvas.drawText(line, x, baseline, strokeP)
                }

                val fillP = TextPaint(paint).apply {
                    style = Paint.Style.FILL
                    color = layer.textColor
                }
                canvas.drawText(line, x, baseline, fillP)
                yTop += r.height() + lineGap
            }

            canvas.restore()
        }
    }

    private fun darkenColor(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).roundToInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).roundToInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), r, g, b)
    }

    private fun lightenColor(color: Int, ratio: Float): Int {
        val r = (Color.red(color) + (255 - Color.red(color)) * ratio).roundToInt().coerceIn(0, 255)
        val g = (Color.green(color) + (255 - Color.green(color)) * ratio).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(color) + (255 - Color.blue(color)) * ratio).roundToInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), r, g, b)
    }
}
