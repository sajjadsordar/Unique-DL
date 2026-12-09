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
import com.example.data.model.ThumbnailLayoutStyle
import com.example.data.model.ThumbnailStudioConfig
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * High-precision 16:9 YouTube Thumbnail Canvas renderer (1280x720 HD export & 640x360 fast preview).
 * Accurately reproduces split dual-color strips, flush stacked dual-bars, horror calligraphy hero titles,
 * 3D crimson bevel text, crisp yellow outer frames, corner category stamps, and translucent watermarks.
 */
object ThumbnailStudioRenderer {

    const val EXPORT_WIDTH = 1280
    const val EXPORT_HEIGHT = 720
    const val PREVIEW_WIDTH = 640
    const val PREVIEW_HEIGHT = 360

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

        // 1. Background Photo (or stylish dark cinema studio backdrop before user uploads a photo)
        if (sourcePhoto != null && !sourcePhoto.isRecycled) {
            drawEnhancedPhoto(canvas, sourcePhoto, config, width, height)
        } else {
            drawStudioPlaceholderBackdrop(canvas, config, width, height)
        }

        // 2. Cinematic Vignette / Readability Scrim
        if (config.vignetteIntensity > 0.01f) {
            drawCinematicVignette(canvas, config, width, height)
        }

        // 3. Resolve Primary & Hero Typefaces (supporting both 16 built-in Bengali styles and imported .ttf/.otf)
        val mainTypeface = resolveTypeface(context, config.font, config.customFontPath)
        val kickerTypeface = if (!config.customFontPath.isNullOrBlank()) {
            mainTypeface
        } else {
            resolveTypeface(context, config.kickerFont, null)
        }

        // 4. Layout-specific viral text composition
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

        // 5. Optional Corner Category Stamp (e.g., "থাই / হরর")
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

        // 6. Optional Translucent Channel Watermark
        if (config.watermarkText.isNotBlank()) {
            drawWatermark(canvas, config, kickerTypeface, width, height, scale)
        }

        // 7. Crisp Outer Frame Border (on top of edges just like viral YouTube thumbnails)
        if (config.borderEnabled && config.borderThickness > 0.01f && Color.alpha(config.borderColor) > 0) {
            drawOuterFrameBorder(canvas, config, width, height, scale)
        }

        return bitmap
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
        if (kotlin.math.abs(contrast - 1f) > 0.01f || kotlin.math.abs(saturation - 1f) > 0.01f) {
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

        // Subtle atmospheric spotlight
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

        // Subtle grid lines to suggest a 16:9 canvas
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
                        0f, 0f, width * 0.62f, 0f,
                        intArrayOf(Color.argb(alphaMax, 0, 0, 0), Color.TRANSPARENT),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width * 0.62f, height.toFloat(), sideFade)
            }

            ThumbnailLayoutStyle.HORROR_HERO_RIGHT -> {
                val sideFade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        width.toFloat(), 0f, width * 0.38f, 0f,
                        intArrayOf(Color.argb(alphaMax, 0, 0, 0), Color.TRANSPARENT),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(width * 0.38f, 0f, width.toFloat(), height.toFloat(), sideFade)
            }

            else -> {
                val bottomFade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, height * 0.42f, 0f, height.toFloat(),
                        intArrayOf(Color.TRANSPARENT, Color.argb(alphaMax, 0, 0, 0)),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, height * 0.42f, width.toFloat(), height.toFloat(), bottomFade)
            }
        }
    }

    private fun drawOuterFrameBorder(
        canvas: Canvas,
        config: ThumbnailStudioConfig,
        width: Int,
        height: Int,
        scale: Float
    ) {
        // Maps 0..1 thickness to crisp 4px..22px on 1280x720
        val strokePx = (4f + config.borderThickness.coerceIn(0f, 1f) * 18f) * scale
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = config.borderColor
            style = Paint.Style.STROKE
            strokeWidth = strokePx
        }
        val half = strokePx / 2f
        canvas.drawRect(half, half, width - half, height - half, borderPaint)
    }

    /**
     * LAYOUT 1: SPLIT_BAR_BOTTOM (Images 6, 9, 10, 11, 12, 13)
     * Flush side-by-side dual-color rectangle strip: [Left Box: Yellow+Black][Right Box: Black/Blue+White].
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
        val borderMargin = if (config.borderEnabled) (26f * scale) else (20f * scale)
        val maxTotalWidth = width - borderMargin * 2f

        val padH = (24f * config.boxPaddingScale.coerceIn(0.65f, 1.45f)) * scale
        val padV = (14f * config.boxPaddingScale.coerceIn(0.65f, 1.45f)) * scale

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        configureTextPaint(paint, typeface, config.font, hasCustomFont)

        var textSizePx = 68f * config.textScale.coerceIn(0.6f, 1.5f) * scale
        val minTextSizePx = 28f * scale

        // Fit both side-by-side segments cleanly within available thumbnail width
        while (textSizePx > minTextSizePx) {
            paint.textSize = textSizePx
            val w1 = if (leftText.isNotEmpty()) paint.measureText(leftText) + padH * 2f else 0f
            val w2 = if (rightText.isNotEmpty()) paint.measureText(rightText) + padH * 2f else 0f
            if (w1 + w2 <= maxTotalWidth) break
            textSizePx -= 2f * scale
        }

        paint.textSize = textSizePx
        val fm = paint.fontMetrics
        val textVisualH = fm.descent - fm.ascent
        val barHeight = textVisualH + padV * 2f

        val leftW = if (leftText.isNotEmpty()) paint.measureText(leftText) + padH * 2f else 0f
        val rightW = if (rightText.isNotEmpty()) paint.measureText(rightText) + padH * 2f else 0f
        val totalW = leftW + rightW

        // Position freely using normalized textBlockX (center X) and textBlockY (center Y)
        val centerX = (width * config.textBlockX.coerceIn(0.05f, 0.95f))
            .coerceIn(borderMargin + totalW / 2f, width - borderMargin - totalW / 2f)
        val centerY = (height * config.textBlockY.coerceIn(0.08f, 0.94f))
            .coerceIn(borderMargin + barHeight / 2f, height - borderMargin - barHeight / 2f)

        val startX = centerX - totalW / 2f
        val topY = centerY - barHeight / 2f
        val bottomY = topY + barHeight
        val cornerPx = config.boxCornerRadius.coerceIn(0f, 24f) * scale

        // Subtle elevation shadow behind the entire split bar
        if (config.shadowIntensity > 0.05f &&
            (Color.alpha(config.box1BgColor) > 0 || Color.alpha(config.box2BgColor) > 0)
        ) {
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((config.shadowIntensity * 130).roundToInt(), 0, 0, 0)
            }
            val off = 6f * scale
            canvas.drawRoundRect(
                RectF(startX + off, topY + off, startX + totalW + off, bottomY + off),
                cornerPx, cornerPx, shadowPaint
            )
        }

        val leftRect = RectF(startX, topY, startX + leftW, bottomY)
        val rightRect = RectF(startX + leftW, topY, startX + totalW, bottomY)

        // Draw boxes flush together (0px gap between left and right halves!)
        if (leftText.isNotEmpty() && Color.alpha(config.box1BgColor) > 0) {
            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = config.box1BgColor }
            if (cornerPx <= 0.5f || rightText.isEmpty()) {
                canvas.drawRoundRect(leftRect, cornerPx, cornerPx, boxPaint)
            } else {
                canvas.drawRoundRect(leftRect, cornerPx, cornerPx, boxPaint)
                // Square off the inner seam
                canvas.drawRect(leftRect.right - cornerPx, leftRect.top, leftRect.right, leftRect.bottom, boxPaint)
            }
        }
        if (rightText.isNotEmpty() && Color.alpha(config.box2BgColor) > 0) {
            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = config.box2BgColor }
            if (cornerPx <= 0.5f || leftText.isEmpty()) {
                canvas.drawRoundRect(rightRect, cornerPx, cornerPx, boxPaint)
            } else {
                canvas.drawRoundRect(rightRect, cornerPx, cornerPx, boxPaint)
                // Square off the inner seam
                canvas.drawRect(rightRect.left, rightRect.top, rightRect.left + cornerPx, rightRect.bottom, boxPaint)
            }
        }

        val baselineY = topY + padV - fm.ascent
        if (leftText.isNotEmpty()) {
            drawStyledTextLine(
                canvas = canvas,
                text = leftText,
                x = leftRect.left + padH,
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
            drawStyledTextLine(
                canvas = canvas,
                text = rightText,
                x = rightRect.left + padH,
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
     * Two flush vertically-stacked boxes where EACH box tightly wraps its own Bengali line width.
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
        val borderMargin = if (config.borderEnabled) (28f * scale) else (22f * scale)
        val maxBoxWidth = width - borderMargin * 2f

        val padH = (22f * config.boxPaddingScale.coerceIn(0.65f, 1.45f)) * scale
        val padV = (13f * config.boxPaddingScale.coerceIn(0.65f, 1.45f)) * scale

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        configureTextPaint(paint, typeface, config.font, hasCustomFont)

        var textSizePx = 68f * config.textScale.coerceIn(0.6f, 1.5f) * scale
        val minTextSizePx = 28f * scale

        while (textSizePx > minTextSizePx) {
            paint.textSize = textSizePx
            val w1 = if (line1.isNotEmpty()) paint.measureText(line1) + padH * 2f else 0f
            val w2 = if (line2.isNotEmpty()) paint.measureText(line2) + padH * 2f else 0f
            if (max(w1, w2) <= maxBoxWidth) break
            textSizePx -= 2f * scale
        }

        paint.textSize = textSizePx
        val fm = paint.fontMetrics
        val rowHeight = (fm.descent - fm.ascent) + padV * 2f
        val w1 = if (line1.isNotEmpty()) paint.measureText(line1) + padH * 2f else 0f
        val w2 = if (line2.isNotEmpty()) paint.measureText(line2) + padH * 2f else 0f
        val maxW = max(w1, w2)
        val totalH = (if (line1.isNotEmpty()) rowHeight else 0f) + (if (line2.isNotEmpty()) rowHeight else 0f)

        // Left-edge anchored horizontally using textBlockX so user can slide left/right seamlessly
        val anchorLeft = (width * config.textBlockX.coerceIn(0.02f, 0.90f))
            .coerceIn(borderMargin, (width - borderMargin - maxW).coerceAtLeast(borderMargin))
        val centerY = (height * config.textBlockY.coerceIn(0.08f, 0.92f))
            .coerceIn(borderMargin + totalH / 2f, height - borderMargin - totalH / 2f)
        var currentTop = centerY - totalH / 2f
        val cornerPx = config.boxCornerRadius.coerceIn(0f, 20f) * scale

        fun drawSingleRow(text: String, boxW: Float, bgColor: Int, textColor: Int) {
            if (text.isEmpty()) return
            val rect = RectF(anchorLeft, currentTop, anchorLeft + boxW, currentTop + rowHeight)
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
            val baselineY = currentTop + padV - fm.ascent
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
            currentTop += rowHeight
        }

        drawSingleRow(line1, w1, config.box1BgColor, config.box1TextColor)
        drawSingleRow(line2, w2, config.box2BgColor, config.box2TextColor)
    }

    /**
     * LAYOUT 4 & 5: HORROR_HERO_LEFT / HORROR_HERO_RIGHT (Images 1, 2, 3, 5)
     * Dramatic small kicker line(s) stacked tightly over a MASSIVE hero Bengali word with optional 3D glossy bevel.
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
        val maxColWidth = width * 0.56f
        val margin = 34f * scale

        val kickerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        configureTextPaint(kickerPaint, kickerTypeface, config.kickerFont, hasCustomFont)
        var kickerSize = 68f * config.textScale.coerceIn(0.6f, 1.5f) * scale
        val minKickerSize = 28f * scale
        if (kickerLines.isNotEmpty()) {
            while (kickerSize > minKickerSize) {
                kickerPaint.textSize = kickerSize
                val widest = kickerLines.maxOf { kickerPaint.measureText(it) }
                if (widest <= maxColWidth) break
                kickerSize -= 2f * scale
            }
            kickerPaint.textSize = kickerSize
        }

        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        configureTextPaint(heroPaint, heroTypeface, config.font, hasCustomFont)
        val desiredHeroSize = kickerSize * config.heroWordScale.coerceIn(1.5f, 3.2f)
        var heroSize = desiredHeroSize.coerceAtMost(265f * scale)
        val minHeroSize = 58f * scale
        if (heroText.isNotEmpty()) {
            while (heroSize > minHeroSize) {
                heroPaint.textSize = heroSize
                if (heroPaint.measureText(heroText) <= maxColWidth) break
                heroSize -= 4f * scale
            }
            heroPaint.textSize = heroSize
        }

        val kickerFm = kickerPaint.fontMetrics
        val kickerLineH = (kickerFm.descent - kickerFm.ascent) * 0.92f
        val kickerBlockH = kickerLines.size * kickerLineH
        val heroFm = heroPaint.fontMetrics
        val heroBlockH = if (heroText.isNotEmpty()) (heroFm.descent - heroFm.ascent) * 0.90f else 0f
        val totalH = kickerBlockH + heroBlockH

        val kickerMaxW = kickerLines.maxOfOrNull { kickerPaint.measureText(it) } ?: 0f
        val heroW = if (heroText.isNotEmpty()) heroPaint.measureText(heroText) else 0f
        val blockW = max(kickerMaxW, heroW)

        val centerX = (width * config.textBlockX.coerceIn(0.10f, 0.90f))
            .coerceIn(margin + blockW / 2f, width - margin - blockW / 2f)
        val centerY = (height * config.textBlockY.coerceIn(0.12f, 0.88f))
            .coerceIn(margin + totalH / 2f, height - margin - totalH / 2f)

        var yCursor = centerY - totalH / 2f

        // Draw kicker line(s) cleanly aligned
        kickerLines.forEachIndexed { idx, line ->
            val lw = kickerPaint.measureText(line)
            val x = when {
                kickerLines.size > 1 && idx == 0 -> centerX - blockW * 0.44f
                kickerLines.size > 1 -> centerX - lw * 0.38f
                else -> centerX - lw * 0.54f
            }.coerceIn(margin, width - margin - lw)
            val baseline = yCursor - kickerFm.ascent * 0.90f

            // Optional box behind kicker if user picked a non-transparent box1BgColor
            if (Color.alpha(config.box1BgColor) > 0) {
                val padH = 16f * scale
                val padV = 6f * scale
                val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = config.box1BgColor }
                canvas.drawRoundRect(
                    RectF(x - padH, yCursor - padV, x + lw + padH, yCursor + kickerLineH + padV),
                    config.boxCornerRadius * scale, config.boxCornerRadius * scale, boxPaint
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
                forceShadow = true
            )
            yCursor += kickerLineH
        }

        // Draw MASSIVE Hero Word
        if (heroText.isNotEmpty()) {
            val heroX = (centerX - heroW / 2f).coerceIn(margin, width - margin - heroW)
            val heroBaseline = yCursor - heroFm.ascent * 0.86f

            if (Color.alpha(config.box2BgColor) > 0) {
                val padH = 22f * scale
                val padV = 10f * scale
                val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = config.box2BgColor }
                canvas.drawRoundRect(
                    RectF(heroX - padH, yCursor - padV, heroX + heroW + padH, yCursor + heroBlockH + padV),
                    config.boxCornerRadius * scale, config.boxCornerRadius * scale, boxPaint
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
                forceShadow = true
            )
        }
    }

    /**
     * LAYOUT 6: CINEMA_DUAL_BOTTOM
     * Full-width centered two-line dramatic cinema typography with optional boxes or outline/shadow.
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
        val margin = 40f * scale
        val maxW = width - margin * 2f

        val p1 = TextPaint(Paint.ANTI_ALIAS_FLAG)
        configureTextPaint(p1, kickerTypeface, config.kickerFont, hasCustomFont)
        var s1 = 56f * config.textScale.coerceIn(0.6f, 1.5f) * scale
        if (line1.isNotEmpty()) {
            while (s1 > 26f * scale) {
                p1.textSize = s1
                if (p1.measureText(line1) <= maxW) break
                s1 -= 2f * scale
            }
            p1.textSize = s1
        }

        val p2 = TextPaint(Paint.ANTI_ALIAS_FLAG)
        configureTextPaint(p2, heroTypeface, config.font, hasCustomFont)
        var s2 = 84f * config.textScale.coerceIn(0.6f, 1.5f) * scale
        if (line2.isNotEmpty()) {
            while (s2 > 34f * scale) {
                p2.textSize = s2
                if (p2.measureText(line2) <= maxW) break
                s2 -= 3f * scale
            }
            p2.textSize = s2
        }

        val fm1 = p1.fontMetrics
        val fm2 = p2.fontMetrics
        val h1 = if (line1.isNotEmpty()) (fm1.descent - fm1.ascent) else 0f
        val h2 = if (line2.isNotEmpty()) (fm2.descent - fm2.ascent) else 0f
        val gap = if (line1.isNotEmpty() && line2.isNotEmpty()) 8f * scale else 0f
        val totalH = h1 + h2 + gap

        val centerX = width * config.textBlockX.coerceIn(0.15f, 0.85f)
        val centerY = (height * config.textBlockY.coerceIn(0.14f, 0.90f))
            .coerceIn(margin + totalH / 2f, height - margin - totalH / 2f)
        var yCursor = centerY - totalH / 2f

        if (line1.isNotEmpty()) {
            val w1 = p1.measureText(line1)
            val x1 = (centerX - w1 / 2f).coerceIn(margin, width - margin - w1)
            if (Color.alpha(config.box1BgColor) > 0) {
                val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = config.box1BgColor }
                canvas.drawRoundRect(
                    RectF(x1 - 18f * scale, yCursor - 6f * scale, x1 + w1 + 18f * scale, yCursor + h1 + 6f * scale),
                    config.boxCornerRadius * scale, config.boxCornerRadius * scale, bp
                )
            }
            drawStyledTextLine(
                canvas, line1, x1, yCursor - fm1.ascent, p1, config.box1TextColor,
                config, scale, apply3D = false, forceShadow = true
            )
            yCursor += h1 + gap
        }
        if (line2.isNotEmpty()) {
            val w2 = p2.measureText(line2)
            val x2 = (centerX - w2 / 2f).coerceIn(margin, width - margin - w2)
            if (Color.alpha(config.box2BgColor) > 0) {
                val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = config.box2BgColor }
                canvas.drawRoundRect(
                    RectF(x2 - 20f * scale, yCursor - 8f * scale, x2 + w2 + 20f * scale, yCursor + h2 + 8f * scale),
                    config.boxCornerRadius * scale, config.boxCornerRadius * scale, bp
                )
            }
            drawStyledTextLine(
                canvas, line2, x2, yCursor - fm2.ascent, p2, config.box2TextColor,
                config, scale, apply3D = config.glossy3DEffect, forceShadow = true
            )
        }
    }

    /**
     * Draws a crisp Bengali text line with optional dark drop shadow, clean outer stroke outline,
     * and optional 3D glossy bevel highlight (recreating the "বলি" glossy red look).
     */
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

        // 1. Deep Drop Shadow (for horror / non-boxed readability)
        if (forceShadow && shadowStrength > 0.05f) {
            val shadowPaint = TextPaint(paint).apply {
                style = Paint.Style.FILL
                color = Color.argb((shadowStrength * 220).roundToInt(), 0, 0, 0)
                setShadowLayer(
                    (14f * shadowStrength + 4f) * scale,
                    5f * scale,
                    7f * scale,
                    Color.argb((shadowStrength * 235).roundToInt(), 0, 0, 0)
                )
            }
            canvas.drawText(text, x + 2f * scale, baselineY + 3f * scale, shadowPaint)
        }

        // 2. Crisp Stroke Outline if enabled
        if (config.textOutlineEnabled) {
            val strokePaint = TextPaint(paint).apply {
                style = Paint.Style.STROKE
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                strokeWidth = (paint.textSize * 0.095f).coerceIn(3f * scale, 16f * scale)
                color = config.textOutlineColor
            }
            canvas.drawText(text, x, baselineY, strokePaint)
        }

        // 3. 3D Glossy Bevel Fill vs Solid Clean Fill
        if (apply3D) {
            val fm = paint.fontMetrics
            val topY = baselineY + fm.ascent
            val botY = baselineY + fm.descent

            // Extruded dark 3D depth edge
            val depthPaint = TextPaint(paint).apply {
                style = Paint.Style.FILL
                color = darkenColor(fillColor, 0.42f)
            }
            canvas.drawText(text, x + 4f * scale, baselineY + 5f * scale, depthPaint)

            // Rich vertical glossy gradient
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

            // Subtle upper specular bevel rim
            val bevelPaint = TextPaint(paint).apply {
                style = Paint.Style.STROKE
                strokeWidth = (paint.textSize * 0.018f).coerceAtLeast(1.5f * scale)
                color = Color.argb(120, 255, 255, 255)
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
     * Top-right corner stacked category stamp matching Image 3 ("থাই" yellow over "হরর" white).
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
        val marginRight = (if (config.borderEnabled) 40f else 32f) * scale
        val marginTop = (if (config.borderEnabled) 36f else 28f) * scale

        val topPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            isFakeBoldText = true
            textSize = 72f * scale
        }
        val botPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            isFakeBoldText = true
            textSize = 44f * scale
        }

        val topW = if (topWord.isNotEmpty()) topPaint.measureText(topWord) else 0f
        val botW = if (bottomWord.isNotEmpty()) botPaint.measureText(bottomWord) else 0f
        val blockW = max(topW, botW)
        val centerX = width - marginRight - blockW / 2f

        var yCursor = marginTop
        if (topWord.isNotEmpty()) {
            val fm = topPaint.fontMetrics
            val baseline = yCursor - fm.ascent
            val x = centerX - topW / 2f
            drawStampWord(canvas, topWord, x, baseline, topPaint, config.cornerBadgeTopColor, scale)
            yCursor += (fm.descent - fm.ascent) * 0.80f
        }
        if (bottomWord.isNotEmpty()) {
            val fm = botPaint.fontMetrics
            val baseline = yCursor - fm.ascent
            val x = centerX - botW / 2f
            drawStampWord(canvas, bottomWord, x, baseline, botPaint, config.cornerBadgeBottomColor, scale)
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
            strokeWidth = (paint.textSize * 0.14f).coerceAtLeast(4f * scale)
            color = Color.argb(235, 0, 0, 0)
            setShadowLayer(10f * scale, 3f * scale, 4f * scale, Color.argb(210, 0, 0, 0))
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
        val x = width - (if (config.borderEnabled) 32f else 24f) * scale - tw
        val y = (if (config.borderEnabled) 46f else 36f) * scale +
            (if (config.showCornerBadge) 115f * scale else 0f)

        val strokePaint = TextPaint(paint).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f * scale
            color = Color.argb(strokeAlpha, 0, 0, 0)
        }
        canvas.drawText(text, x, y, strokePaint)
        canvas.drawText(text, x, y, paint)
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
