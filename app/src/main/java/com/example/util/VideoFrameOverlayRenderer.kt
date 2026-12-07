package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.data.model.BannerBgStyle
import com.example.data.model.FrameDividerStyle
import com.example.data.model.VideoFrameRatio
import com.example.data.model.VideoFrameStyleConfig
import com.example.data.model.WatermarkCorner
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Renders the pixel-perfect ARGB_8888 Facebook Movie Explanation frame overlay.
 *
 * Computes the exact vertical bounds of the centered video footage inside the output canvas so the
 * slim Top & Bottom Bengali headline bars hug the footage edge-to-edge with ZERO black gap—matching
 * viral Bangla Movie Recap pages across 5:4, 1:1, 4:5, and 9:16 ratios.
 */
object VideoFrameOverlayRenderer {

    fun computeEffectiveAspect(width: Int, height: Int, rotationDegrees: Int): Float {
        if (width <= 0 || height <= 0) return 16f / 9f
        val rotated = rotationDegrees % 180 != 0
        val w = if (rotated) height.toFloat() else width.toFloat()
        val h = if (rotated) width.toFloat() else height.toFloat()
        return (w / h).coerceIn(0.45f, 2.6f)
    }

    fun renderOverlayBitmap(
        context: Context,
        style: VideoFrameStyleConfig,
        topText: String,
        bottomText: String,
        partIndex: Int,
        totalParts: Int,
        sourceVideoAspect: Float = 16f / 9f,
        scaleFactor: Float = 1f
    ): Bitmap? {
        if (style.ratio == VideoFrameRatio.ORIGINAL_NO_FRAME) return null

        val width = (style.ratio.widthPx * scaleFactor).roundToInt().coerceAtLeast(360)
        val height = (style.ratio.heightPx * scaleFactor).roundToInt().coerceAtLeast(320)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Exact centered video viewport height placed by Media3 Presentation(LAYOUT_SCALE_TO_FIT)
        val safeAspect = sourceVideoAspect.coerceIn(0.45f, 2.6f)
        val fittedVideoH = min(height.toFloat(), width.toFloat() / safeAspect)
        val videoTop = ((height - fittedVideoH) * 0.5f).coerceAtLeast(0f)
        val videoBottom = (videoTop + fittedVideoH).coerceAtMost(height.toFloat())

        // Sleek, slim banner bar height proportional to WIDTH (so 5:4, 1:1, 4:5 & 9:16 stay identically crisp!)
        val desiredBarH = (width * 0.112f * style.barHeightScale)
            .coerceIn(width * 0.078f, width * 0.170f)

        // Anchor top & bottom bars FLUSH against the actual footage edge (0px gap!)
        val topBarBottom: Float
        val topBarTop: Float
        if (videoTop >= desiredBarH) {
            topBarBottom = videoTop + 2f
            topBarTop = (videoTop - desiredBarH).coerceAtLeast(0f)
        } else {
            topBarTop = 0f
            topBarBottom = desiredBarH
        }

        val bottomBarTop: Float
        val bottomBarBottom: Float
        if (height - videoBottom >= desiredBarH) {
            bottomBarTop = videoBottom - 2f
            bottomBarBottom = (videoBottom + desiredBarH).coerceAtMost(height.toFloat())
        } else {
            bottomBarBottom = height.toFloat()
            bottomBarTop = height - desiredBarH
        }

        // Fill outer letterbox areas above topBar & below bottomBar with pure cinema black (for 1:1 / 4:5 / 9:16)
        val outerBlackPaint = Paint().apply { color = Color.BLACK }
        if (topBarTop > 0.5f) {
            canvas.drawRect(0f, 0f, width.toFloat(), topBarTop, outerBlackPaint)
        }
        if (bottomBarBottom < height - 0.5f) {
            canvas.drawRect(0f, bottomBarBottom, width.toFloat(), height.toFloat(), outerBlackPaint)
        }

        val topBarRect = RectF(0f, topBarTop, width.toFloat(), topBarBottom)
        val bottomBarRect = RectF(0f, bottomBarTop, width.toFloat(), bottomBarBottom)

        val typeface = loadTypeface(context, style)
        val preferBold = if (style.customFontPath != null) false else style.fontStyle.preferBoldHeadline

        // 1. Draw Slim Top Banner Bar directly above footage
        drawStyledBar(
            canvas = canvas,
            rect = topBarRect,
            baseColor = style.topBarColor,
            bgStyle = style.bgStyle,
            isTop = true
        )

        // 2. Draw Slim Bottom Banner Bar directly below footage
        drawStyledBar(
            canvas = canvas,
            rect = bottomBarRect,
            baseColor = style.bottomBarColor,
            bgStyle = style.bgStyle,
            isTop = false
        )

        // 3. Draw Crisp Divider Line right along the exact footage seam
        if (style.dividerStyle != FrameDividerStyle.NONE) {
            val lineThickness = max(3.5f, width * 0.0055f)
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.dividerStyle.lineColor
                if (style.dividerStyle == FrameDividerStyle.SILVER_GLOW) {
                    shader = LinearGradient(
                        0f, 0f, width.toFloat(), 0f,
                        intArrayOf(
                            withAlpha(Color.WHITE, 90),
                            Color.parseColor("#E2E8F0"),
                            Color.WHITE,
                            Color.parseColor("#E2E8F0"),
                            withAlpha(Color.WHITE, 90)
                        ),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
            }
            canvas.drawRect(0f, topBarBottom - lineThickness, width.toFloat(), topBarBottom, dividerPaint)
            canvas.drawRect(0f, bottomBarTop, width.toFloat(), bottomBarTop + lineThickness, dividerPaint)
        }

        // 4. Draw Auto-Fitted Bold Bengali Headlines centered vertically inside the slim bars
        val safeTopText = topText.trim().ifEmpty { "রহস্যময় এই গল্পের শুরুটা দেখুন—" }
        val safeBottomText = bottomText.trim().ifEmpty { "শেষ পর্যন্ত দেখলে চমকে যাবেন!" }

        drawFittedBengaliBannerText(
            canvas = canvas,
            text = safeTopText,
            barRect = topBarRect,
            textColor = style.topTextColor,
            typeface = typeface,
            preferBold = preferBold,
            outlineEnabled = style.textOutlineEnabled,
            textScale = style.textScale
        )

        drawFittedBengaliBannerText(
            canvas = canvas,
            text = safeBottomText,
            barRect = bottomBarRect,
            textColor = style.bottomTextColor,
            typeface = typeface,
            preferBold = preferBold,
            outlineEnabled = style.textOutlineEnabled,
            textScale = style.textScale
        )

        // 5. Draw Optional Part Badge at user's exact free X/Y position (left/right/top/bottom anywhere!)
        val visibleVideoTop = max(videoTop, topBarBottom)
        val visibleVideoBottom = min(videoBottom, bottomBarTop)

        if (style.showPartBadge && totalParts > 0) {
            drawPartBadge(
                canvas = canvas,
                label = "পর্ব ${toBengaliDigits(partIndex)}",
                normX = style.partBadgeX,
                normY = style.partBadgeY,
                canvasWidth = width.toFloat(),
                canvasHeight = height.toFloat(),
                typeface = typeface
            )
        }

        // 6. Draw Optional Custom Page Watermark with chosen color & translucent overlay effect
        val cleanWatermark = style.pageWatermark.trim()
        if (cleanWatermark.isNotEmpty() && style.watermarkCorner != WatermarkCorner.HIDDEN &&
            visibleVideoBottom - visibleVideoTop > 80f
        ) {
            drawPageWatermark(
                canvas = canvas,
                text = cleanWatermark,
                corner = style.watermarkCorner,
                watermarkColor = style.watermarkColor,
                watermarkAlpha = style.watermarkAlpha,
                videoTop = visibleVideoTop,
                videoBottom = visibleVideoBottom,
                canvasWidth = width.toFloat(),
                typeface = typeface
            )
        }

        return bitmap
    }

    private fun drawStyledBar(
        canvas: Canvas,
        rect: RectF,
        baseColor: Int,
        bgStyle: BannerBgStyle,
        isTop: Boolean
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (bgStyle) {
            BannerBgStyle.SOLID -> {
                paint.color = baseColor
                canvas.drawRect(rect, paint)
            }
            BannerBgStyle.GRADIENT -> {
                val darker = darkenColor(baseColor, 0.62f)
                val brighter = lightenColor(baseColor, 1.18f)
                paint.shader = LinearGradient(
                    rect.left,
                    rect.top,
                    rect.right,
                    rect.bottom,
                    if (isTop) intArrayOf(darker, brighter, darker) else intArrayOf(darker, baseColor, brighter),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(rect, paint)
            }
            BannerBgStyle.CINEMA_PATTERN -> {
                val darker = darkenColor(baseColor, 0.78f)
                paint.shader = LinearGradient(
                    rect.left, rect.top, rect.left, rect.bottom,
                    intArrayOf(baseColor, darker),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(rect, paint)

                canvas.save()
                canvas.clipRect(rect)
                val patternPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(1.4f, rect.width() * 0.002f)
                    color = if (isLightColor(baseColor)) {
                        withAlpha(Color.BLACK, 18)
                    } else {
                        withAlpha(Color.WHITE, 22)
                    }
                }
                val step = max(32f, rect.width() * 0.06f)
                var x = -step
                var col = 0
                while (x < rect.width() + step) {
                    var y = rect.top - step * 0.3f
                    var row = 0
                    while (y < rect.bottom + step) {
                        val cx = x + if (row % 2 == 1) step * 0.5f else 0f
                        val cy = y
                        if ((col + row) % 3 == 0) {
                            canvas.drawCircle(cx, cy, step * 0.20f, patternPaint)
                        } else if ((col + row) % 3 == 1) {
                            val half = step * 0.16f
                            val diamond = Path().apply {
                                moveTo(cx, cy - half)
                                lineTo(cx + half, cy)
                                lineTo(cx, cy + half)
                                lineTo(cx - half, cy)
                                close()
                            }
                            canvas.drawPath(diamond, patternPaint)
                        } else {
                            canvas.drawCircle(cx, cy, step * 0.06f, patternPaint)
                        }
                        y += step * 0.72f
                        row++
                    }
                    x += step
                    col++
                }
                canvas.restore()
            }
        }
    }

    private fun drawFittedBengaliBannerText(
        canvas: Canvas,
        text: String,
        barRect: RectF,
        textColor: Int,
        typeface: Typeface,
        preferBold: Boolean,
        outlineEnabled: Boolean,
        textScale: Float
    ) {
        val horizontalPad = barRect.width() * 0.036f
        val verticalPad = barRect.height() * 0.12f
        val maxTextWidth = (barRect.width() - horizontalPad * 2f).roundToInt().coerceAtLeast(100)
        val maxTextHeight = (barRect.height() - verticalPad * 2f).coerceAtLeast(28f)

        // Start sized specifically for a sleek single-line punchy Bengali title, shrinking gracefully if 2 lines needed
        val baseSize = (barRect.height() * 0.56f * textScale).coerceIn(22f, barRect.height() * 0.74f)
        val minSize = (barRect.width() * 0.028f).coerceAtLeast(15f)

        val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            color = textColor
            isFakeBoldText = preferBold
            if (!outlineEnabled) {
                setShadowLayer(
                    max(2.5f, barRect.width() * 0.0045f),
                    0f,
                    max(1.5f, barRect.width() * 0.0025f),
                    withAlpha(Color.BLACK, 130)
                )
            }
        }

        var chosenSize = baseSize
        var layout = buildStaticLayout(text, fillPaint, chosenSize, maxTextWidth)
        while ((layout.height > maxTextHeight || layout.lineCount > 2) && chosenSize > minSize) {
            chosenSize -= 1.5f
            layout = buildStaticLayout(text, fillPaint, chosenSize, maxTextWidth)
        }

        val drawX = horizontalPad
        val drawY = barRect.top + (barRect.height() - layout.height) * 0.5f

        canvas.save()
        canvas.translate(drawX, drawY)

        if (outlineEnabled) {
            val strokePaint = TextPaint(fillPaint).apply {
                style = Paint.Style.STROKE
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                strokeWidth = max(4.5f, chosenSize * 0.15f)
                color = if (isLightColor(textColor)) Color.parseColor("#04060A") else Color.WHITE
                setShadowLayer(
                    max(3.5f, chosenSize * 0.10f),
                    0f,
                    max(2f, chosenSize * 0.05f),
                    withAlpha(Color.BLACK, 165)
                )
            }
            val strokeLayout = buildStaticLayout(text, strokePaint, chosenSize, maxTextWidth)
            strokeLayout.draw(canvas)
        }

        layout.draw(canvas)
        canvas.restore()
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        sizePx: Float,
        maxWidth: Int
    ): StaticLayout {
        paint.textSize = sizePx
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, maxWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.04f)
            .setIncludePad(false)
            .build()
    }

    private fun drawPartBadge(
        canvas: Canvas,
        label: String,
        normX: Float,
        normY: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        typeface: Typeface
    ) {
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            color = Color.WHITE
            textSize = canvasWidth * 0.029f
            isFakeBoldText = true
        }
        val textW = textPaint.measureText(label)
        val fm = textPaint.fontMetrics
        val textH = fm.descent - fm.ascent
        val padX = canvasWidth * 0.020f
        val padY = canvasWidth * 0.008f
        val badgeW = textW + padX * 2f
        val badgeH = textH + padY * 2f

        val marginX = canvasWidth * 0.022f
        val marginY = canvasHeight * 0.022f
        val minLeft = marginX
        val maxLeft = (canvasWidth - badgeW - marginX).coerceAtLeast(minLeft)
        val minTop = marginY
        val maxTop = (canvasHeight - badgeH - marginY).coerceAtLeast(minTop)

        val left = minLeft + (maxLeft - minLeft) * normX.coerceIn(0f, 1f)
        val top = minTop + (maxTop - minTop) * normY.coerceIn(0f, 1f)

        val pillRect = RectF(left, top, left + badgeW, top + badgeH)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(Color.parseColor("#0A0B0E"), 185)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.5f, canvasWidth * 0.002f)
            color = withAlpha(Color.parseColor("#E11D2E"), 220)
        }
        val radius = pillRect.height() * 0.5f
        canvas.drawRoundRect(pillRect, radius, radius, bgPaint)
        canvas.drawRoundRect(pillRect, radius, radius, borderPaint)
        canvas.drawText(label, left + padX, top + padY - fm.ascent, textPaint)
    }

    private fun drawPageWatermark(
        canvas: Canvas,
        text: String,
        corner: WatermarkCorner,
        watermarkColor: Int,
        watermarkAlpha: Float,
        videoTop: Float,
        videoBottom: Float,
        canvasWidth: Float,
        typeface: Typeface
    ) {
        val clampedAlpha = watermarkAlpha.coerceIn(0.15f, 1.0f)
        val fillAlpha = (clampedAlpha * 255f).roundToInt().coerceIn(38, 255)
        val shadowAlpha = (clampedAlpha * 130f).roundToInt().coerceIn(20, 165)
        val strokeAlpha = (clampedAlpha * 75f).roundToInt().coerceIn(14, 110)

        val isCenterOverlay = corner == WatermarkCorner.CENTER_OVERLAY
        val sizePx = if (isCenterOverlay) canvasWidth * 0.044f else canvasWidth * 0.030f

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            color = withAlpha(watermarkColor, fillAlpha)
            textSize = sizePx
            isFakeBoldText = true
            letterSpacing = if (isCenterOverlay) 0.06f else 0.02f
            setShadowLayer(
                max(3.5f, canvasWidth * 0.0055f),
                0f,
                max(1.8f, canvasWidth * 0.0028f),
                withAlpha(if (isLightColor(watermarkColor)) Color.BLACK else Color.WHITE, shadowAlpha)
            )
        }

        // Subtle translucent glass-edge outline so colored transparent watermarks pop gently on any footage
        val edgePaint = TextPaint(textPaint).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            strokeWidth = max(1.6f, sizePx * 0.045f)
            color = withAlpha(if (isLightColor(watermarkColor)) Color.BLACK else Color.WHITE, strokeAlpha)
            clearShadowLayer()
        }

        val textW = textPaint.measureText(text)
        val fm = textPaint.fontMetrics
        val margin = canvasWidth * 0.028f

        val drawCoords: Pair<Float, Float>? = when (corner) {
            WatermarkCorner.TOP_RIGHT -> {
                (canvasWidth - margin - textW) to (videoTop + margin - fm.ascent)
            }
            WatermarkCorner.TOP_LEFT -> {
                margin to (videoTop + margin - fm.ascent)
            }
            WatermarkCorner.BOTTOM_CENTER -> {
                ((canvasWidth - textW) * 0.5f) to (videoBottom - margin - fm.descent)
            }
            WatermarkCorner.BOTTOM_RIGHT -> {
                (canvasWidth - margin - textW) to (videoBottom - margin - fm.descent)
            }
            WatermarkCorner.CENTER_OVERLAY -> {
                val centerY = (videoTop + videoBottom) * 0.5f - (fm.ascent + fm.descent) * 0.5f
                ((canvasWidth - textW) * 0.5f) to centerY
            }
            WatermarkCorner.HIDDEN -> null
        }

        if (drawCoords != null) {
            val (x, y) = drawCoords
            canvas.drawText(text, x, y, edgePaint)
            canvas.drawText(text, x, y, textPaint)
        }
    }

    private fun loadTypeface(context: Context, style: VideoFrameStyleConfig): Typeface {
        val customPath = style.customFontPath
        if (!customPath.isNullOrBlank()) {
            val file = File(customPath)
            if (file.exists()) {
                val loaded = runCatching { Typeface.createFromFile(file) }.getOrNull()
                if (loaded != null) return loaded
            }
        }
        return runCatching {
            ResourcesCompat.getFont(context, style.fontStyle.fontRes)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD
    }

    private fun toBengaliDigits(number: Int): String {
        val bn = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        return number.toString().map { ch ->
            if (ch in '0'..'9') bn[ch - '0'] else ch
        }.joinToString("")
    }

    private fun darkenColor(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).roundToInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).roundToInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), r, g, b)
    }

    private fun lightenColor(color: Int, factor: Float): Int {
        val r = min(255, (Color.red(color) * factor).roundToInt())
        val g = min(255, (Color.green(color) * factor).roundToInt())
        val b = min(255, (Color.blue(color) * factor).roundToInt())
        return Color.argb(Color.alpha(color), r, g, b)
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun isLightColor(color: Int): Boolean {
        val luminance = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0
        return luminance > 0.62
    }
}
