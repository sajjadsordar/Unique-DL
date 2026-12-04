package com.example.util

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders serene, human-free, cartoon-free Islamic architectural, natural scenic, and geometric
 * luxury backdrops harmonized with any NewsCardColorTheme.
 */
object IslamicBackdropPainter {

    fun drawScenicFallback(
        canvas: Canvas,
        dest: RectF,
        theme: NewsCardColorTheme,
        seed: Int
    ) {
        when (abs(seed) % 6) {
            0 -> drawMosqueTwilightScene(canvas, dest, theme, seed)
            1 -> drawHangingLanternsScene(canvas, dest, theme, seed)
            2 -> drawMountainSunriseScene(canvas, dest, theme, seed)
            3 -> drawDesertCrescentScene(canvas, dest, theme, seed)
            4 -> drawArchitecturalArchesScene(canvas, dest, theme, seed)
            else -> drawGeometricAuraBackdrop(canvas, dest, theme, seed, subtle = false)
        }
    }

    /**
     * Pure luxury Islamic geometric & radial glow background (used for Pure Background mode
     * and minimal calligraphy postcards with zero photo clutter).
     */
    fun drawGeometricAuraBackdrop(
        canvas: Canvas,
        dest: RectF,
        theme: NewsCardColorTheme,
        seed: Int,
        subtle: Boolean = true
    ) {
        val w = dest.width()
        val h = dest.height()
        val left = dest.left
        val top = dest.top

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                left, top, left + w * 0.85f, top + h,
                intArrayOf(theme.bgTop, theme.bgMid, theme.bgBottom),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(dest, bgPaint)

        // Soft ambient radial glow
        val glowX = left + w * (if (seed % 2 == 0) 0.5f else 0.72f)
        val glowY = top + h * (if (subtle) 0.24f else 0.38f)
        val glowR = min(w, h) * 0.72f
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                glowX, glowY, glowR,
                intArrayOf(
                    withAlpha(theme.accent, if (theme.isLight) 42 else 68),
                    withAlpha(theme.accentSecondary, if (theme.isLight) 18 else 26),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(glowX, glowY, glowR, glowPaint)

        // Subtle tiled 8-point Islamic star geometric pattern (Rub el Hizb)
        val patternAlpha = if (theme.isLight) (if (subtle) 22 else 34) else (if (subtle) 18 else 30)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            color = withAlpha(theme.accent, patternAlpha)
        }

        val cell = min(w, h) * 0.20f
        var cy = top + cell * 0.5f
        var row = 0
        while (cy < top + h + cell) {
            var cx = left + (if (row % 2 == 0) 0f else cell * 0.5f)
            while (cx < left + w + cell) {
                drawEightPointStar(canvas, cx, cy, cell * 0.28f, strokePaint)
                cx += cell
            }
            cy += cell * 0.86f
            row++
        }

        // Large central decorative rosette watermark
        val centerRosettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f
            color = withAlpha(theme.accent, if (theme.isLight) 32 else 38)
        }
        val rCenter = min(w, h) * 0.32f
        drawEightPointStar(canvas, left + w * 0.5f, top + h * 0.34f, rCenter, centerRosettePaint)
        drawEightPointStar(canvas, left + w * 0.5f, top + h * 0.34f, rCenter * 0.68f, centerRosettePaint)
    }

    /**
     * Draws a small refined Islamic crescent + star ornament divider.
     */
    fun drawIslamicOrnamentDivider(
        canvas: Canvas,
        centerX: Float,
        centerY: Float,
        totalWidth: Float,
        color: Int
    ) {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 2.2f
            shader = LinearGradient(
                centerX - totalWidth * 0.5f, centerY,
                centerX + totalWidth * 0.5f, centerY,
                intArrayOf(Color.TRANSPARENT, color, Color.TRANSPARENT),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawLine(centerX - totalWidth * 0.5f, centerY, centerX - 24f, centerY, linePaint)
        canvas.drawLine(centerX + 24f, centerY, centerX + totalWidth * 0.5f, centerY, linePaint)

        val diamondPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        val d = 9f
        val diamond = Path().apply {
            moveTo(centerX, centerY - d)
            lineTo(centerX + d, centerY)
            lineTo(centerX, centerY + d)
            lineTo(centerX - d, centerY)
            close()
        }
        canvas.drawPath(diamond, diamondPaint)
        canvas.drawCircle(centerX - 18f, centerY, 3f, diamondPaint)
        canvas.drawCircle(centerX + 18f, centerY, 3f, diamondPaint)
    }

    /**
     * Draws a crisp Islamic crescent moon with tiny companion star.
     */
    fun drawCrescentEmblem(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        color: Int,
        cutoutColor: Int
    ) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val cut = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = cutoutColor }
        canvas.drawCircle(cx, cy, radius, fill)
        canvas.drawCircle(cx + radius * 0.38f, cy - radius * 0.16f, radius * 0.84f, cut)

        // Small 4-point star inside crescent curve
        val starX = cx + radius * 0.52f
        val starY = cy - radius * 0.12f
        val sr = radius * 0.24f
        val starPath = Path().apply {
            moveTo(starX, starY - sr)
            quadTo(starX, starY, starX + sr, starY)
            quadTo(starX, starY, starX, starY + sr)
            quadTo(starX, starY, starX - sr, starY)
            quadTo(starX, starY, starX, starY - sr)
            close()
        }
        canvas.drawPath(starPath, fill)
    }

    // -----------------------------------------------------------------------------------------
    // SCENIC BACKDROP 1: Mosque Domes & Twin Minarets under Starlit Crescent Sky
    // -----------------------------------------------------------------------------------------
    private fun drawMosqueTwilightScene(
        canvas: Canvas,
        dest: RectF,
        theme: NewsCardColorTheme,
        seed: Int
    ) {
        val w = dest.width()
        val h = dest.height()
        val left = dest.left
        val top = dest.top

        val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                left, top, left, top + h,
                intArrayOf(theme.sceneSkyTop, theme.sceneSkyMid, theme.sceneSkyHorizon),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(dest, skyPaint)

        // Ambient twilight glow behind central dome
        val glowR = min(w, h) * 0.55f
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                left + w * 0.5f, top + h * 0.68f, glowR,
                intArrayOf(withAlpha(theme.accent, 115), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(left + w * 0.5f, top + h * 0.68f, glowR, glowPaint)

        // Stars
        drawSoftStars(canvas, dest, seed, count = 28, color = withAlpha(Color.WHITE, 175))

        // Crescent moon in upper sky
        val moonX = left + w * 0.74f
        val moonY = top + h * 0.24f
        val moonR = min(w, h) * 0.085f
        val moonGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                moonX, moonY, moonR * 3f,
                intArrayOf(withAlpha(theme.accent, 95), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(moonX, moonY, moonR * 3f, moonGlow)
        drawCrescentEmblem(canvas, moonX, moonY, moonR, Color.parseColor("#FEF3C7"), theme.sceneSkyTop)

        // Mosque architectural silhouette (central dome + side domes + twin minarets)
        val silColor = darkenColor(theme.bgTop, 0.58f)
        val silPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = silColor }
        val baseY = top + h * 0.86f
        val cx = left + w * 0.5f

        // Base plinth
        canvas.drawRect(left, baseY, left + w, top + h, silPaint)

        // Central grand dome (onion/pointed arch profile)
        val domeW = w * 0.28f
        val domeH = h * 0.26f
        val domePath = Path().apply {
            moveTo(cx - domeW * 0.5f, baseY)
            cubicTo(
                cx - domeW * 0.52f, baseY - domeH * 0.62f,
                cx - domeW * 0.14f, baseY - domeH * 0.86f,
                cx, baseY - domeH
            )
            cubicTo(
                cx + domeW * 0.14f, baseY - domeH * 0.86f,
                cx + domeW * 0.52f, baseY - domeH * 0.62f,
                cx + domeW * 0.5f, baseY
            )
            close()
        }
        canvas.drawPath(domePath, silPaint)

        // Finial spire atop central dome
        val spirePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = silColor
            strokeWidth = 4f
        }
        canvas.drawLine(cx, baseY - domeH, cx, baseY - domeH - 26f, spirePaint)
        canvas.drawCircle(cx, baseY - domeH - 14f, 4.5f, silPaint)

        // Side domes
        for (dir in listOf(-1f, 1f)) {
            val sx = cx + dir * domeW * 0.68f
            val sw = domeW * 0.56f
            val sh = domeH * 0.54f
            val sideDome = Path().apply {
                moveTo(sx - sw * 0.5f, baseY)
                cubicTo(sx - sw * 0.45f, baseY - sh * 0.7f, sx - sw * 0.1f, baseY - sh, sx, baseY - sh)
                cubicTo(sx + sw * 0.1f, baseY - sh, sx + sw * 0.45f, baseY - sh * 0.7f, sx + sw * 0.5f, baseY)
                close()
            }
            canvas.drawPath(sideDome, silPaint)
        }

        // Twin slender minarets
        for (dir in listOf(-1f, 1f)) {
            val mx = cx + dir * w * 0.32f
            val mw = w * 0.026f
            val mh = h * 0.36f
            canvas.drawRect(mx - mw * 0.5f, baseY - mh, mx + mw * 0.5f, baseY, silPaint)
            // Minaret balcony
            canvas.drawRoundRect(
                RectF(mx - mw * 0.9f, baseY - mh * 0.72f, mx + mw * 0.9f, baseY - mh * 0.68f),
                3f, 3f, silPaint
            )
            // Pointed minaret cap
            val cap = Path().apply {
                moveTo(mx - mw * 0.55f, baseY - mh)
                lineTo(mx, baseY - mh - h * 0.065f)
                lineTo(mx + mw * 0.55f, baseY - mh)
                close()
            }
            canvas.drawPath(cap, silPaint)
        }

        // Warm lit arched windows along mosque facade
        val winPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(theme.accent, 185) }
        for (i in -3..3) {
            val wx = cx + i * (w * 0.055f)
            val wy = baseY - 22f
            canvas.drawRoundRect(RectF(wx - 7f, wy - 16f, wx + 7f, wy + 4f), 7f, 7f, winPaint)
        }
    }

    // -----------------------------------------------------------------------------------------
    // SCENIC BACKDROP 2: Hanging Golden Islamic Lanterns (ফানুস) & Warm Bokeh
    // -----------------------------------------------------------------------------------------
    private fun drawHangingLanternsScene(
        canvas: Canvas,
        dest: RectF,
        theme: NewsCardColorTheme,
        seed: Int
    ) {
        val w = dest.width()
        val h = dest.height()
        val left = dest.left
        val top = dest.top

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                left, top, left + w, top + h,
                intArrayOf(theme.sceneSkyTop, theme.sceneSkyMid, theme.sceneSkyHorizon),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(dest, bgPaint)

        // Dreamy floating warm bokeh lights
        for (i in 0 until 18) {
            val bx = left + ((abs((seed + 5) * 97 + i * 173) % 90) + 5) / 100f * w
            val by = top + ((abs((seed + 11) * 67 + i * 149) % 80) + 10) / 100f * h
            val br = ((i % 4) + 1) * (min(w, h) * 0.018f)
            val bokehPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    bx, by, br,
                    intArrayOf(withAlpha(theme.accent, 75), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(bx, by, br, bokehPaint)
        }

        // Three ornate hanging Islamic lanterns at balanced heights
        val lanterns = listOf(
            Triple(left + w * 0.24f, top + h * 0.34f, min(w, h) * 0.068f),
            Triple(left + w * 0.52f, top + h * 0.24f, min(w, h) * 0.088f),
            Triple(left + w * 0.78f, top + h * 0.39f, min(w, h) * 0.062f)
        )

        val cordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(theme.accent, 190)
            strokeWidth = 2.6f
        }
        val frameColor = darkenColor(theme.bgTop, 0.55f)
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = frameColor }
        val trimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accent
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }

        lanterns.forEach { (lx, ly, lr) ->
            // Hanging chain/cord
            canvas.drawLine(lx, top, lx, ly - lr * 1.15f, cordPaint)

            // Warm lantern radial glow aura
            val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    lx, ly, lr * 3.4f,
                    intArrayOf(withAlpha(Color.parseColor("#FEF08A"), 145), withAlpha(theme.accent, 55), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(lx, ly, lr * 3.4f, glow)

            // Lantern glowing glass core
            val coreRect = RectF(lx - lr * 0.62f, ly - lr * 0.72f, lx + lr * 0.62f, ly + lr * 0.72f)
            val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    lx, coreRect.top, lx, coreRect.bottom,
                    Color.parseColor("#FFFBEB"), theme.accent, Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(coreRect, lr * 0.25f, lr * 0.25f, glassPaint)
            canvas.drawRoundRect(coreRect, lr * 0.25f, lr * 0.25f, trimPaint)

            // Lantern pointed dome cap
            val cap = Path().apply {
                moveTo(lx - lr * 0.75f, coreRect.top + 4f)
                quadTo(lx, coreRect.top - lr * 0.75f, lx + lr * 0.75f, coreRect.top + 4f)
                close()
            }
            canvas.drawPath(cap, framePaint)

            // Lantern base finial
            val base = Path().apply {
                moveTo(lx - lr * 0.68f, coreRect.bottom - 2f)
                lineTo(lx, coreRect.bottom + lr * 0.45f)
                lineTo(lx + lr * 0.68f, coreRect.bottom - 2f)
                close()
            }
            canvas.drawPath(base, framePaint)
        }
    }

    // -----------------------------------------------------------------------------------------
    // SCENIC BACKDROP 3: Misty Mountain Sunrise & Tranquil Water Reflection
    // -----------------------------------------------------------------------------------------
    private fun drawMountainSunriseScene(
        canvas: Canvas,
        dest: RectF,
        theme: NewsCardColorTheme,
        seed: Int
    ) {
        val w = dest.width()
        val h = dest.height()
        val left = dest.left
        val top = dest.top

        val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                left, top, left, top + h * 0.75f,
                intArrayOf(theme.sceneSkyTop, theme.sceneSkyMid, theme.sceneSkyHorizon),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(dest, skyPaint)

        // Radiant dawn sun peeking above horizon
        val sunX = left + w * 0.5f
        val sunY = top + h * 0.56f
        val sunR = min(w, h) * 0.14f
        val sunHalo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                sunX, sunY, sunR * 3.2f,
                intArrayOf(Color.argb(170, 254, 243, 199), withAlpha(theme.accent, 85), Color.TRANSPARENT),
                floatArrayOf(0f, 0.42f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(sunX, sunY, sunR * 3.2f, sunHalo)

        val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FEF9C3") }
        canvas.drawCircle(sunX, sunY, sunR * 0.72f, sunPaint)

        // Layered misty mountain ranges
        val range1 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(theme.bgMid, 175) }
        val p1 = Path().apply {
            moveTo(left, top + h * 0.76f)
            lineTo(left, top + h * 0.62f)
            lineTo(left + w * 0.24f, top + h * 0.44f)
            lineTo(left + w * 0.48f, top + h * 0.58f)
            lineTo(left + w * 0.76f, top + h * 0.40f)
            lineTo(left + w, top + h * 0.56f)
            lineTo(left + w, top + h * 0.76f)
            close()
        }
        canvas.drawPath(p1, range1)

        val range2 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darkenColor(theme.bgTop, 0.74f) }
        val p2 = Path().apply {
            moveTo(left, top + h * 0.78f)
            lineTo(left, top + h * 0.66f)
            lineTo(left + w * 0.34f, top + h * 0.54f)
            lineTo(left + w * 0.62f, top + h * 0.66f)
            lineTo(left + w * 0.88f, top + h * 0.52f)
            lineTo(left + w, top + h * 0.62f)
            lineTo(left + w, top + h * 0.78f)
            close()
        }
        canvas.drawPath(p2, range2)

        // Tranquil reflective water plane at bottom
        val waterTop = top + h * 0.74f
        val waterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                left, waterTop, left, top + h,
                darkenColor(theme.sceneSkyHorizon, 0.65f), darkenColor(theme.bgTop, 0.6f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(left, waterTop, left + w, top + h, waterPaint)

        // Shimmering sunlight reflection ripples
        val shimmerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(Color.parseColor("#FEF3C7"), 115)
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 7) {
            val ry = waterTop + 14f + i * ((top + h - waterTop - 22f) / 7f)
            val rw = (w * 0.24f) * (1f - i * 0.11f)
            shimmerPaint.strokeWidth = 3.5f - i * 0.3f
            canvas.drawLine(sunX - rw * 0.5f, ry, sunX + rw * 0.5f, ry, shimmerPaint)
        }
    }

    // -----------------------------------------------------------------------------------------
    // SCENIC BACKDROP 4: Starlit Desert Dunes & Luminous Crescent
    // -----------------------------------------------------------------------------------------
    private fun drawDesertCrescentScene(
        canvas: Canvas,
        dest: RectF,
        theme: NewsCardColorTheme,
        seed: Int
    ) {
        val w = dest.width()
        val h = dest.height()
        val left = dest.left
        val top = dest.top

        val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                left, top, left, top + h,
                intArrayOf(theme.sceneSkyTop, theme.sceneSkyMid, theme.sceneSkyHorizon),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(dest, skyPaint)

        drawSoftStars(canvas, dest, seed + 17, count = 34, color = withAlpha(Color.WHITE, 190))

        val moonX = left + w * 0.28f
        val moonY = top + h * 0.26f
        val moonR = min(w, h) * 0.082f
        drawCrescentEmblem(canvas, moonX, moonY, moonR, Color.parseColor("#FEF3C7"), theme.sceneSkyTop)

        // Sweeping smooth desert dunes
        val farDune = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(theme.bgMid, 215) }
        val d1 = Path().apply {
            moveTo(left, top + h)
            lineTo(left, top + h * 0.68f)
            cubicTo(left + w * 0.28f, top + h * 0.54f, left + w * 0.62f, top + h * 0.74f, left + w, top + h * 0.60f)
            lineTo(left + w, top + h)
            close()
        }
        canvas.drawPath(d1, farDune)

        val nearDune = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darkenColor(theme.bgTop, 0.72f) }
        val d2 = Path().apply {
            moveTo(left, top + h)
            lineTo(left, top + h * 0.78f)
            cubicTo(left + w * 0.36f, top + h * 0.70f, left + w * 0.66f, top + h * 0.86f, left + w, top + h * 0.72f)
            lineTo(left + w, top + h)
            close()
        }
        canvas.drawPath(d2, nearDune)
    }

    // -----------------------------------------------------------------------------------------
    // SCENIC BACKDROP 5: Sunlit Andalusian Architectural Arches
    // -----------------------------------------------------------------------------------------
    private fun drawArchitecturalArchesScene(
        canvas: Canvas,
        dest: RectF,
        theme: NewsCardColorTheme,
        seed: Int
    ) {
        val w = dest.width()
        val h = dest.height()
        val left = dest.left
        val top = dest.top

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                left, top, left + w, top + h,
                intArrayOf(theme.sceneSkyTop, theme.sceneSkyMid, theme.sceneSkyHorizon),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(dest, bgPaint)

        // Soft diagonal golden morning sunbeams
        val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                left + w * 0.15f, top, left + w * 0.75f, top + h,
                intArrayOf(withAlpha(theme.accent, 85), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        val beam = Path().apply {
            moveTo(left + w * 0.12f, top)
            lineTo(left + w * 0.44f, top)
            lineTo(left + w * 0.92f, top + h)
            lineTo(left + w * 0.48f, top + h)
            close()
        }
        canvas.drawPath(beam, beamPaint)

        // Receding nested pointed Islamic arches
        val archStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = withAlpha(theme.accent, 110)
        }
        for (i in 0 until 4) {
            val insetX = w * (0.10f + i * 0.085f)
            val insetTop = h * (0.12f + i * 0.075f)
            archStroke.strokeWidth = 4f - i * 0.6f
            val archRect = RectF(left + insetX, top + insetTop, left + w - insetX, top + h)
            canvas.drawPath(createPointedArchPath(archRect), archStroke)
        }
    }

    /**
     * Reusable graceful pointed Islamic Mihrab arch Path fitting any RectF.
     */
    fun createPointedArchPath(rect: RectF): Path {
        val cx = rect.centerX()
        val shoulderY = rect.top + rect.height() * 0.34f
        return Path().apply {
            moveTo(rect.left, rect.bottom)
            lineTo(rect.left, shoulderY)
            cubicTo(
                rect.left, rect.top + rect.height() * 0.14f,
                cx - rect.width() * 0.12f, rect.top + rect.height() * 0.06f,
                cx, rect.top
            )
            cubicTo(
                cx + rect.width() * 0.12f, rect.top + rect.height() * 0.06f,
                rect.right, rect.top + rect.height() * 0.14f,
                rect.right, shoulderY
            )
            lineTo(rect.right, rect.bottom)
            close()
        }
    }

    private fun drawEightPointStar(canvas: Canvas, cx: Float, cy: Float, radius: Float, paint: Paint) {
        val r = radius * 0.72f
        canvas.save()
        canvas.translate(cx, cy)
        canvas.drawRect(-r, -r, r, r, paint)
        canvas.rotate(45f)
        canvas.drawRect(-r, -r, r, r, paint)
        canvas.restore()
    }

    private fun drawSoftStars(canvas: Canvas, dest: RectF, seed: Int, count: Int, color: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val w = dest.width()
        val h = dest.height()
        for (i in 0 until count) {
            val sx = dest.left + ((abs((seed + 19) * 83 + i * 199) % 92) + 4) / 100f * w
            val sy = dest.top + ((abs((seed + 11) * 59 + i * 137) % 58) + 4) / 100f * h
            val sr = if (i % 5 == 0) 3.2f else 1.7f
            canvas.drawCircle(sx, sy, sr, paint)
        }
    }

    fun withAlpha(color: Int, alpha: Int): Int {
        val clamped = alpha.coerceIn(0, 255)
        return Color.argb(clamped, Color.red(color), Color.green(color), Color.blue(color))
    }

    fun darkenColor(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    @Suppress("unused")
    private fun angleOffset(deg: Double): Double = deg * PI / 180.0 + cos(0.0) * 0.0 + sin(0.0) * 0.0
}
