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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Renders the pixel-perfect ARGB_8888 Facebook Movie Explanation frame overlay (opaque top & bottom
 * styled Bengali headline banners + transparent center video window + divider + watermark + part pill).
 *
 * Used identically for both live Compose preview AND Media3 Transformer GPU BitmapOverlay export.
 */
object VideoFrameOverlayRenderer {

    fun renderOverlayBitmap(
        context: Context,
        style: VideoFrameStyleConfig,
        topText: String,
        bottomText: String,
        partIndex: Int,
        totalParts: Int,
        scaleFactor: Float = 1f
    ): Bitmap? {
        if (style.ratio == VideoFrameRatio.ORIGINAL_NO_FRAME) return null

        val width = (style.ratio.widthPx * scaleFactor).roundToInt().coerceAtLeast(360)
        val height = (style.ratio.heightPx * scaleFactor).roundToInt().coerceAtLeast(360)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val topBarH = (height * style.ratio.topBarFraction).roundToInt().toFloat()
        val bottomBarH = (height * style.ratio.bottomBarFraction).roundToInt().toFloat()
        val bottomBarTop = height - bottomBarH

        val typeface = loadTypeface(context, style.fontStyle)

        // 1. Draw Top Banner Bar
        drawStyledBar(
            canvas = canvas,
            rect = RectF(0f, 0f, width.toFloat(), topBarH),
            baseColor = style.topBarColor,
            bgStyle = style.bgStyle,
            isTop = true
        )

        // 2. Draw Bottom Banner Bar
        drawStyledBar(
            canvas = canvas,
            rect = RectF(0f, bottomBarTop, width.toFloat(), height.toFloat()),
            baseColor = style.bottomBarColor,
            bgStyle = style.bgStyle,
            isTop = false
        )

        // 3. Draw Divider Lines between Video Viewport and Top/Bottom Bars
        if (style.dividerStyle != FrameDividerStyle.NONE) {
            val lineThickness = max(4f, width * 0.0065f)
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
            canvas.drawRect(0f, topBarH - lineThickness, width.toFloat(), topBarH, dividerPaint)
            canvas.drawRect(0f, bottomBarTop, width.toFloat(), bottomBarTop + lineThickness, dividerPaint)
        }

        // 4. Draw Auto-Fitted Bengali Headlines in Top & Bottom Bars
        val safeTopText = topText.trim().ifEmpty { "রহস্যময় এই গল্পের শুরুটা দেখুন—" }
        val safeBottomText = bottomText.trim().ifEmpty { "শেষ পর্যন্ত দেখলে চমকে যাবেন!" }

        drawFittedBengaliBannerText(
            canvas = canvas,
            text = safeTopText,
            barRect = RectF(0f, 0f, width.toFloat(), topBarH),
            textColor = style.topTextColor,
            typeface = typeface,
            preferBold = style.fontStyle.preferBoldHeadline,
            outlineEnabled = style.textOutlineEnabled,
            textScale = style.textScale
        )

        drawFittedBengaliBannerText(
            canvas = canvas,
            text = safeBottomText,
            barRect = RectF(0f, bottomBarTop, width.toFloat(), height.toFloat()),
            textColor = style.bottomTextColor,
            typeface = typeface,
            preferBold = style.fontStyle.preferBoldHeadline,
            outlineEnabled = style.textOutlineEnabled,
            textScale = style.textScale
        )

        // 5. Draw Optional Part Badge inside Top-Left of Video Window
        if (style.showPartBadge && totalParts > 0) {
            drawPartBadge(
                canvas = canvas,
                label = "পর্ব ${toBengaliDigits(partIndex)}",
                left = width * 0.032f,
                top = topBarH + width * 0.028f,
                canvasWidth = width.toFloat(),
                typeface = typeface
            )
        }

        // 6. Draw Optional Page Watermark inside Video Window (like "সিনেগল্প" / "Cine Recaps BD")
        val cleanWatermark = style.pageWatermark.trim()
        if (cleanWatermark.isNotEmpty() && style.watermarkCorner != WatermarkCorner.HIDDEN) {
            drawPageWatermark(
                canvas = canvas,
                text = cleanWatermark,
                corner = style.watermarkCorner,
                videoTop = topBarH,
                videoBottom = bottomBarTop,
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

                // Subtle cinema geometric micro-pattern inspired by Viral Recap banners
                canvas.save()
                canvas.clipRect(rect)
                val patternPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(1.5f, rect.width() * 0.0022f)
                    color = if (isLightColor(baseColor)) {
                        withAlpha(Color.BLACK, 20)
                    } else {
                        withAlpha(Color.WHITE, 24)
                    }
                }
                val step = max(36f, rect.width() * 0.068f)
                var x = -step
                var col = 0
                while (x < rect.width() + step) {
                    var y = rect.top - step * 0.5f
                    var row = 0
                    while (y < rect.bottom + step) {
                        val cx = x + if (row % 2 == 1) step * 0.5f else 0f
                        val cy = y
                        if ((col + row) % 3 == 0) {
                            canvas.drawCircle(cx, cy, step * 0.22f, patternPaint)
                        } else if ((col + row) % 3 == 1) {
                            val half = step * 0.18f
                            val diamond = Path().apply {
                                moveTo(cx, cy - half)
                                lineTo(cx + half, cy)
                                lineTo(cx, cy + half)
                                lineTo(cx - half, cy)
                                close()
                            }
                            canvas.drawPath(diamond, patternPaint)
                        } else {
                            canvas.drawCircle(cx, cy, step * 0.07f, patternPaint)
                        }
                        y += step * 0.78f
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
        val horizontalPad = barRect.width() * 0.045f
        val verticalPad = barRect.height() * 0.12f
        val maxTextWidth = (barRect.width() - horizontalPad * 2f).roundToInt().coerceAtLeast(100)
        val maxTextHeight = (barRect.height() - verticalPad * 2f).coerceAtLeast(40f)

        val baseSize = (barRect.width() * 0.064f * textScale).coerceIn(24f, barRect.height() * 0.56f)
        val minSize = (barRect.width() * 0.032f).coerceAtLeast(16f)

        val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            color = textColor
            isFakeBoldText = preferBold
            if (!outlineEnabled) {
                setShadowLayer(
                    max(3f, barRect.width() * 0.005f),
                    0f,
                    max(2f, barRect.width() * 0.003f),
                    withAlpha(Color.BLACK, 130)
                )
            }
        }

        var chosenSize = baseSize
        var layout = buildStaticLayout(text, fillPaint, chosenSize, maxTextWidth)
        while ((layout.height > maxTextHeight || layout.lineCount > 2) && chosenSize > minSize) {
            chosenSize -= 2f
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
                strokeWidth = max(5f, chosenSize * 0.15f)
                color = if (isLightColor(textColor)) Color.parseColor("#04060A") else Color.WHITE
                setShadowLayer(
                    max(4f, chosenSize * 0.12f),
                    0f,
                    max(2f, chosenSize * 0.06f),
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
            .setLineSpacing(0f, 1.06f)
            .setIncludePad(false)
            .build()
    }

    private fun drawPartBadge(
        canvas: Canvas,
        label: String,
        left: Float,
        top: Float,
        canvasWidth: Float,
        typeface: Typeface
    ) {
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            color = Color.WHITE
            textSize = canvasWidth * 0.032f
            isFakeBoldText = true
        }
        val textW = textPaint.measureText(label)
        val fm = textPaint.fontMetrics
        val textH = fm.descent - fm.ascent
        val padX = canvasWidth * 0.022f
        val padY = canvasWidth * 0.010f

        val pillRect = RectF(left, top, left + textW + padX * 2f, top + textH + padY * 2f)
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
        videoTop: Float,
        videoBottom: Float,
        canvasWidth: Float,
        typeface: Typeface
    ) {
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            color = withAlpha(Color.WHITE, 215)
            textSize = canvasWidth * 0.031f
            isFakeBoldText = true
            setShadowLayer(
                max(4f, canvasWidth * 0.006f),
                0f,
                max(2f, canvasWidth * 0.003f),
                withAlpha(Color.BLACK, 190)
            )
        }
        val textW = textPaint.measureText(text)
        val fm = textPaint.fontMetrics
        val margin = canvasWidth * 0.032f

        when (corner) {
            WatermarkCorner.TOP_RIGHT -> {
                val x = canvasWidth - margin - textW
                val y = videoTop + margin - fm.ascent
                canvas.drawText(text, x, y, textPaint)
            }
            WatermarkCorner.BOTTOM_CENTER -> {
                val x = (canvasWidth - textW) * 0.5f
                val y = videoBottom - margin - fm.descent
                canvas.drawText(text, x, y, textPaint)
            }
            WatermarkCorner.HIDDEN -> Unit
        }
    }

    private fun loadTypeface(context: Context, fontStyle: NewsCardFontStyle): Typeface {
        return runCatching {
            ResourcesCompat.getFont(context, fontStyle.fontRes)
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
