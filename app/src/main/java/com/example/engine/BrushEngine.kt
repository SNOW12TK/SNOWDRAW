package com.example.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import com.example.model.BlendModeType
import com.example.model.BrushEngineType
import com.example.model.BrushPreset
import com.example.model.CanvasPoint
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Multi-engine real-time brush renderer supporting:
 * - Tapered pressure-sensitive G-Pen
 * - True multi-strand Anime Hair Pencil lock engine
 * - Cross-hatching & textured Anime Shading engines
 * - Watercolour bloom, Bristle paint, Airbrush falloff, Calligraphy nib
 * - Manga SFX brushes (Sparkles, Smoke, Speed Lines, Energy Glow)
 * - Custom imported PNG brush-tip bitmap stamping
 * - Transparent Colour erase mode & Alpha Lock preservation
 */
object BrushEngine {

    private val tipBitmapCache = ConcurrentHashMap<String, Bitmap>()

    fun clearTipCache() {
        tipBitmapCache.clear()
    }

    private fun loadTipBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        tipBitmapCache[path]?.let { if (!it.isRecycled) return it }
        val file = File(path)
        if (!file.exists()) return null
        val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        tipBitmapCache[path] = bmp
        return bmp
    }

    /**
     * Render a complete stroke onto [canvas] (works for live preview, commit to layer, and vector layers).
     */
    fun renderStroke(
        canvas: Canvas,
        rawPoints: List<CanvasPoint>,
        brush: BrushPreset,
        colorArgb: Long,
        overrideSizePx: Float = brush.sizePx,
        overrideOpacity: Float = brush.opacity,
        eraseMode: Boolean = false,
        alphaLock: Boolean = false,
        pressureMultiplier: Float = 1f,
        clipPath: Path? = null
    ) {
        if (rawPoints.isEmpty()) return

        val saveCount = if (clipPath != null) {
            canvas.save().also { canvas.clipPath(clipPath) }
        } else -1

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        val baseColor = colorArgb.toInt()
        paint.color = baseColor
        val alphaInt = ((Color.alpha(baseColor) / 255f) * overrideOpacity.coerceIn(0.01f, 1f) * 255f)
            .toInt().coerceIn(1, 255)
        paint.alpha = alphaInt

        when {
            eraseMode -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            alphaLock -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            else -> applyBlendMode(paint, brush.blendMode)
        }

        val points = smoothPoints(rawPoints, brush.stabilization)
        val seed = (rawPoints.first().x * 31f + rawPoints.first().y * 17f).toInt()
        val rng = Random(seed)

        when (brush.engineType) {
            BrushEngineType.ANIME_HAIR ->
                renderAnimeHair(canvas, points, brush, overrideSizePx, alphaInt, paint, pressureMultiplier, rng)

            BrushEngineType.CROSS_HATCH ->
                renderCrossHatch(canvas, points, brush, overrideSizePx, alphaInt, paint, pressureMultiplier, rng)

            BrushEngineType.GPEN_INK ->
                renderTaperedInk(canvas, points, brush, overrideSizePx, alphaInt, paint, pressureMultiplier, true, rng)

            BrushEngineType.HARD_SHADOW ->
                renderTaperedInk(canvas, points, brush, overrideSizePx, alphaInt, paint, pressureMultiplier, false, rng)

            BrushEngineType.ROUND_SMOOTH ->
                renderSmoothRibbon(canvas, points, brush, overrideSizePx, alphaInt, paint, pressureMultiplier)

            BrushEngineType.PENCIL_GRAIN ->
                renderPencilGrain(canvas, points, brush, overrideSizePx, alphaInt, paint, pressureMultiplier, rng)

            BrushEngineType.SHADING_SOFT ->
                renderSoftShading(canvas, points, brush, overrideSizePx, alphaInt, paint, pressureMultiplier, rng)

            BrushEngineType.CALLIGRAPHY ->
                renderCalligraphy(canvas, points, brush, overrideSizePx, alphaInt, paint, pressureMultiplier)

            BrushEngineType.WATERCOLOUR ->
                renderWatercolour(canvas, points, brush, overrideSizePx, alphaInt, baseColor, eraseMode, alphaLock, pressureMultiplier, rng)

            BrushEngineType.PAINT_BRISTLE ->
                renderPaintBristle(canvas, points, brush, overrideSizePx, alphaInt, paint, pressureMultiplier, rng)

            BrushEngineType.AIRBRUSH ->
                renderAirbrush(canvas, points, brush, overrideSizePx, alphaInt, baseColor, eraseMode, alphaLock, pressureMultiplier)

            BrushEngineType.TEXTURE_STAMP ->
                renderTextureStamp(canvas, points, brush, overrideSizePx, alphaInt, paint, pressureMultiplier, rng)

            BrushEngineType.SPARKLE ->
                renderSparkles(canvas, points, brush, overrideSizePx, alphaInt, paint, rng)

            BrushEngineType.SMOKE ->
                renderSmoke(canvas, points, brush, overrideSizePx, alphaInt, baseColor, eraseMode, alphaLock, rng)

            BrushEngineType.SPEED_LINE ->
                renderSpeedLines(canvas, points, brush, overrideSizePx, alphaInt, paint, pressureMultiplier, rng)

            BrushEngineType.ENERGY_GLOW ->
                renderEnergyGlow(canvas, points, brush, overrideSizePx, alphaInt, baseColor, eraseMode, alphaLock, pressureMultiplier)

            BrushEngineType.CUSTOM_TIP_PNG ->
                renderCustomTipPng(canvas, points, brush, overrideSizePx, alphaInt, baseColor, eraseMode, alphaLock, pressureMultiplier, rng)
        }

        if (saveCount >= 0) {
            canvas.restoreToCount(saveCount)
        }
    }

    /**
     * Render a realistic sample stroke preview for Brush Studio & Brush Popup UI.
     */
    fun renderPreviewStroke(
        canvas: Canvas,
        width: Float,
        height: Float,
        brush: BrushPreset,
        colorArgb: Long
    ) {
        val count = 44
        val pts = List(count) { i ->
            val t = i.toFloat() / (count - 1)
            val x = width * (0.08f + 0.84f * t)
            val wave = sin(t * PI * 1.9).toFloat() * height * 0.24f
            val y = height * 0.5f + wave
            val pressure = (sin(t * PI).toFloat() * 0.88f + 0.12f).coerceIn(0.12f, 1f)
            CanvasPoint(x, y, pressure)
        }
        val previewSize = (brush.sizePx * 0.7f).coerceIn(3f, height * 0.34f)
        renderStroke(
            canvas = canvas,
            rawPoints = pts,
            brush = brush,
            colorArgb = colorArgb,
            overrideSizePx = previewSize,
            overrideOpacity = brush.opacity
        )
    }

    private fun smoothPoints(raw: List<CanvasPoint>, stabilization: Float): List<CanvasPoint> {
        if (raw.size <= 2 || stabilization <= 0.05f) return raw
        val alpha = (1f - stabilization.coerceIn(0f, 0.92f) * 0.78f).coerceIn(0.18f, 1f)
        val out = ArrayList<CanvasPoint>(raw.size)
        var sx = raw.first().x
        var sy = raw.first().y
        var sp = raw.first().pressure
        out.add(raw.first())
        for (i in 1 until raw.size - 1) {
            val pt = raw[i]
            sx += (pt.x - sx) * alpha
            sy += (pt.y - sy) * alpha
            sp += (pt.pressure - sp) * 0.55f
            out.add(pt.copy(x = sx, y = sy, pressure = sp))
        }
        out.add(raw.last())
        return out
    }

    private fun pressureWidth(
        baseSize: Float,
        pressure: Float,
        t: Float,
        brush: BrushPreset,
        pressureMultiplier: Float
    ): Float {
        val adjP = (pressure * pressureMultiplier).coerceIn(0.08f, 1.35f)
        val pFactor = if (brush.pressureSize) {
            adjP.pow(brush.pressureResponse.coerceIn(0.35f, 2.5f))
        } else 1f
        val startFactor = if (brush.startTaper > 0f && t < 0.22f) {
            val k = (t / 0.22f).coerceIn(0f, 1f)
            (1f - brush.startTaper) + brush.startTaper * k
        } else 1f
        val endFactor = if (brush.endTaper > 0f && t > 0.76f) {
            val k = ((1f - t) / 0.24f).coerceIn(0f, 1f)
            (1f - brush.endTaper) + brush.endTaper * k
        } else 1f
        return max(0.8f, baseSize * pFactor * startFactor * endFactor)
    }

    // ─── ENGINE 1: TRUE MULTI-STRAND ANIME HAIR PENCIL ───
    private fun renderAnimeHair(
        canvas: Canvas,
        pts: List<CanvasPoint>,
        brush: BrushPreset,
        size: Float,
        baseAlpha: Int,
        paint: Paint,
        pMult: Float,
        rng: Random
    ) {
        if (pts.size < 2) {
            canvas.drawCircle(pts[0].x, pts[0].y, size * 0.25f, paint)
            return
        }
        val strandCount = brush.hairStrandDensity.coerceIn(2, 14)
        val n = pts.size
        // Precompute smooth unit normals along the spine
        val nx = FloatArray(n)
        val ny = FloatArray(n)
        for (i in 0 until n) {
            val prev = pts[max(0, i - 1)]
            val next = pts[min(n - 1, i + 1)]
            val dx = next.x - prev.x
            val dy = next.y - prev.y
            val len = max(0.001f, hypot(dx, dy))
            nx[i] = -dy / len
            ny[i] = dx / len
        }

        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND

        // Draw each individual converging hair strand inside the lock ribbon
        for (s in 0 until strandCount) {
            val normOffset = if (strandCount == 1) 0f else (s.toFloat() / (strandCount - 1)) * 2f - 1f
            val isEdgeStrand = abs(normOffset) > 0.72f
            val isCenterCore = abs(normOffset) < 0.25f
            val jitterPhase = rng.nextFloat() * 6.28f
            val strandAlphaRatio = when {
                isEdgeStrand -> 0.92f
                isCenterCore -> 0.78f
                else -> 0.45f + rng.nextFloat() * 0.35f
            }
            val strandWidthBase = when {
                isEdgeStrand -> max(1.0f, size * 0.13f)
                isCenterCore -> max(0.8f, size * 0.08f)
                else -> max(0.6f, size * (0.045f + brush.textureStrength * 0.04f))
            }

            // Divide into tapered sub-segments so pressure & taper flow gracefully to razor tips
            val segCount = max(1, n - 1)
            for (i in 0 until segCount) {
                val t0 = i.toFloat() / segCount
                val t1 = (i + 1).toFloat() / segCount
                val tMid = (t0 + t1) * 0.5f

                // Pinches neatly together at start & end tips (signature anime bang lock silhouette!)
                val ribbonEnvelope = sin(tMid * PI).toFloat().pow(0.58f + brush.endTaper * 0.45f)
                val p0 = (pts[i].pressure * pMult).coerceIn(0.15f, 1.3f)
                val p1 = (pts[i + 1].pressure * pMult).coerceIn(0.15f, 1.3f)
                val spread0 = size * brush.strandSpacing * 1.15f * p0 * sin(t0 * PI).toFloat().pow(0.6f)
                val spread1 = size * brush.strandSpacing * 1.15f * p1 * sin(t1 * PI).toFloat().pow(0.6f)

                val wave0 = sin(t0 * 8.5f + jitterPhase) * size * 0.04f * brush.textureStrength
                val wave1 = sin(t1 * 8.5f + jitterPhase) * size * 0.04f * brush.textureStrength

                val x0 = pts[i].x + nx[i] * (normOffset * spread0 + wave0)
                val y0 = pts[i].y + ny[i] * (normOffset * spread0 + wave0)
                val x1 = pts[i + 1].x + nx[i + 1] * (normOffset * spread1 + wave1)
                val y1 = pts[i + 1].y + ny[i + 1] * (normOffset * spread1 + wave1)

                val w = max(0.5f, strandWidthBase * ((p0 + p1) * 0.5f).pow(0.8f) * (0.15f + 0.85f * ribbonEnvelope))
                val aFactor = strandAlphaRatio * (if (brush.pressureOpacity) (0.35f + 0.65f * ((p0 + p1) * 0.5f)) else 1f)
                paint.strokeWidth = w
                paint.alpha = (baseAlpha * aFactor * (0.35f + 0.65f * ribbonEnvelope)).toInt().coerceIn(8, 255)
                canvas.drawLine(x0, y0, x1, y1, paint)
            }
        }
        paint.style = Paint.Style.FILL
    }

    // ─── ENGINE 2: CROSS-HATCHING MANGA SHADING PENCIL ───
    private fun renderCrossHatch(
        canvas: Canvas,
        pts: List<CanvasPoint>,
        brush: BrushPreset,
        size: Float,
        baseAlpha: Int,
        paint: Paint,
        pMult: Float,
        rng: Random
    ) {
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        val rad = Math.toRadians(brush.hatchAngleDeg.toDouble())
        val hx = cos(rad).toFloat()
        val hy = sin(rad).toFloat()
        val stepDist = max(4f, size * brush.spacing.coerceIn(0.14f, 0.45f))

        var carry = 0f
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            val dist = hypot(b.x - a.x, b.y - a.y)
            if (dist < 0.1f) continue
            var d = carry
            while (d <= dist) {
                val u = d / dist
                val cx = a.x + (b.x - a.x) * u
                val cy = a.y + (b.y - a.y) * u
                val p = ((a.pressure + (b.pressure - a.pressure) * u) * pMult).coerceIn(0.18f, 1.3f)
                val halfLen = size * 0.55f * p * (0.8f + rng.nextFloat() * 0.4f)
                val jitter = (rng.nextFloat() - 0.5f) * size * 0.14f
                paint.strokeWidth = max(0.8f, 1.1f + p * 1.4f)
                paint.alpha = (baseAlpha * (0.45f + 0.55f * p)).toInt().coerceIn(10, 255)
                canvas.drawLine(
                    cx - hx * halfLen + jitter,
                    cy - hy * halfLen,
                    cx + hx * halfLen + jitter,
                    cy + hy * halfLen,
                    paint
                )
                d += stepDist
            }
            carry = d - dist
        }
        paint.style = Paint.Style.FILL
    }

    // ─── ENGINE 3: G-PEN / HARD SHADOW TAPERED INK ───
    private fun renderTaperedInk(
        canvas: Canvas,
        pts: List<CanvasPoint>,
        brush: BrushPreset,
        size: Float,
        baseAlpha: Int,
        paint: Paint,
        pMult: Float,
        withInkTexture: Boolean,
        rng: Random
    ) {
        if (pts.size == 1) {
            canvas.drawCircle(pts[0].x, pts[0].y, size * 0.5f * pts[0].pressure, paint)
            return
        }
        paint.style = Paint.Style.FILL
        val n = pts.size
        for (i in 0 until n - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            val dist = hypot(b.x - a.x, b.y - a.y)
            val steps = max(1, (dist / max(1.0f, size * 0.12f)).toInt())
            for (s in 0..steps) {
                val u = s.toFloat() / steps
                val t = (i + u) / (n - 1)
                val x = a.x + (b.x - a.x) * u
                val y = a.y + (b.y - a.y) * u
                val p = a.pressure + (b.pressure - a.pressure) * u
                val w = pressureWidth(size, p, t, brush, pMult)
                val aFactor = if (brush.pressureOpacity) (0.3f + 0.7f * p).coerceIn(0.15f, 1f) else 1f
                paint.alpha = (baseAlpha * aFactor).toInt().coerceIn(4, 255)
                val jx = if (withInkTexture && brush.grainIntensity > 0f) (rng.nextFloat() - 0.5f) * brush.grainIntensity * 1.4f else 0f
                val jy = if (withInkTexture && brush.grainIntensity > 0f) (rng.nextFloat() - 0.5f) * brush.grainIntensity * 1.4f else 0f
                canvas.drawCircle(x + jx, y + jy, w * 0.5f, paint)
            }
        }
    }

    private fun renderSmoothRibbon(
        canvas: Canvas,
        pts: List<CanvasPoint>,
        brush: BrushPreset,
        size: Float,
        baseAlpha: Int,
        paint: Paint,
        pMult: Float
    ) {
        if (pts.size < 2) {
            canvas.drawCircle(pts[0].x, pts[0].y, size * 0.5f, paint)
            return
        }
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.alpha = baseAlpha
        if (!brush.pressureSize) {
            paint.strokeWidth = size
            val path = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 1 until pts.size - 1) {
                    val mx = (pts[i].x + pts[i + 1].x) * 0.5f
                    val my = (pts[i].y + pts[i + 1].y) * 0.5f
                    quadTo(pts[i].x, pts[i].y, mx, my)
                }
                lineTo(pts.last().x, pts.last().y)
            }
            canvas.drawPath(path, paint)
        } else {
            val n = pts.size
            for (i in 0 until n - 1) {
                val t = i.toFloat() / max(1, n - 1)
                val p = (pts[i].pressure + pts[i + 1].pressure) * 0.5f
                paint.strokeWidth = pressureWidth(size, p, t, brush, pMult)
                canvas.drawLine(pts[i].x, pts[i].y, pts[i + 1].x, pts[i + 1].y, paint)
            }
        }
        paint.style = Paint.Style.FILL
    }

    // ─── ENGINE 4: GRAPHITE PENCIL WITH PAPER GRAIN ───
    private fun renderPencilGrain(
        canvas: Canvas,
        pts: List<CanvasPoint>,
        brush: BrushPreset,
        size: Float,
        baseAlpha: Int,
        paint: Paint,
        pMult: Float,
        rng: Random
    ) {
        val grain = brush.grainIntensity.coerceIn(0.15f, 1f)
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            val dist = hypot(b.x - a.x, b.y - a.y)
            val steps = max(1, (dist / max(1.0f, size * 0.18f)).toInt())
            for (s in 0..steps) {
                val u = s.toFloat() / steps
                val t = (i + u) / max(1, pts.size - 1)
                val x = a.x + (b.x - a.x) * u
                val y = a.y + (b.y - a.y) * u
                val p = a.pressure + (b.pressure - a.pressure) * u
                val r = max(0.8f, pressureWidth(size, p, t, brush, pMult) * 0.5f)
                val scatterOffset = r * brush.scatter * 1.4f
                // Core graphite mark
                paint.alpha = (baseAlpha * (0.28f + 0.55f * p) * (1f - grain * 0.35f)).toInt().coerceIn(5, 255)
                canvas.drawCircle(
                    x + (rng.nextFloat() - 0.5f) * scatterOffset,
                    y + (rng.nextFloat() - 0.5f) * scatterOffset,
                    r * (0.85f + rng.nextFloat() * 0.25f),
                    paint
                )
                // Paper-tooth grain speckles
                val dots = (2 + grain * 5).toInt()
                repeat(dots) {
                    val ang = rng.nextFloat() * 6.283f
                    val rad = rng.nextFloat() * r * 1.1f
                    paint.alpha = (baseAlpha * rng.nextFloat() * 0.65f * p).toInt().coerceIn(4, 220)
                    canvas.drawCircle(
                        x + cos(ang) * rad,
                        y + sin(ang) * rad,
                        max(0.6f, r * (0.14f + rng.nextFloat() * 0.22f)),
                        paint
                    )
                }
            }
        }
    }

    // ─── ENGINE 5: SOFT SHADING PENCIL ───
    private fun renderSoftShading(
        canvas: Canvas,
        pts: List<CanvasPoint>,
        brush: BrushPreset,
        size: Float,
        baseAlpha: Int,
        paint: Paint,
        pMult: Float,
        rng: Random
    ) {
        val baseColor = paint.color
        val stepSize = max(2f, size * 0.16f)
        var carry = 0f
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            val dist = hypot(b.x - a.x, b.y - a.y)
            if (dist < 0.01f) continue
            var d = carry
            while (d <= dist) {
                val u = d / dist
                val x = a.x + (b.x - a.x) * u
                val y = a.y + (b.y - a.y) * u
                val p = ((a.pressure + (b.pressure - a.pressure) * u) * pMult).coerceIn(0.15f, 1.3f)
                val r = max(2f, size * 0.55f * p)
                val stampAlpha = (baseAlpha * 0.32f * (0.4f + 0.6f * p)).toInt().coerceIn(4, 180)
                val core = Color.argb(stampAlpha, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
                val edge = Color.argb(0, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
                paint.shader = RadialGradient(x, y, r, core, edge, Shader.TileMode.CLAMP)
                canvas.drawCircle(x, y, r, paint)
                paint.shader = null
                if (brush.grainIntensity > 0.05f) {
                    paint.color = baseColor
                    paint.alpha = (stampAlpha * brush.grainIntensity * 0.8f).toInt().coerceIn(3, 140)
                    repeat(3) {
                        val dx = (rng.nextFloat() - 0.5f) * r * 1.4f
                        val dy = (rng.nextFloat() - 0.5f) * r * 1.4f
                        canvas.drawCircle(x + dx, y + dy, max(0.8f, r * 0.09f), paint)
                    }
                }
                d += stepSize
            }
            carry = d - dist
        }
    }

    // ─── ENGINE 6: CALLIGRAPHY CHISEL NIB ───
    private fun renderCalligraphy(
        canvas: Canvas,
        pts: List<CanvasPoint>,
        brush: BrushPreset,
        size: Float,
        baseAlpha: Int,
        paint: Paint,
        pMult: Float
    ) {
        paint.alpha = baseAlpha
        val fixedRad = Math.toRadians(brush.angleDeg.toDouble())
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            val angle = if (brush.followStrokeAngle) atan2(b.y - a.y, b.x - a.x).toDouble() + PI / 2.0 else fixedRad
            val dx = (cos(angle) * size * 0.5f).toFloat()
            val dy = (sin(angle) * size * 0.5f).toFloat()
            val p0 = (a.pressure * pMult).coerceIn(0.25f, 1.3f)
            val p1 = (b.pressure * pMult).coerceIn(0.25f, 1.3f)
            val path = Path().apply {
                moveTo(a.x - dx * p0, a.y - dy * p0)
                lineTo(a.x + dx * p0, a.y + dy * p0)
                lineTo(b.x + dx * p1, b.y + dy * p1)
                lineTo(b.x - dx * p1, b.y - dy * p1)
                close()
            }
            canvas.drawPath(path, paint)
        }
    }

    // ─── ENGINE 7: WATERCOLOUR BLOOM ───
    private fun renderWatercolour(
        canvas: Canvas,
        pts: List<CanvasPoint>,
        brush: BrushPreset,
        size: Float,
        baseAlpha: Int,
        baseColor: Int,
        eraseMode: Boolean,
        alphaLock: Boolean,
        pMult: Float,
        rng: Random
    ) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.2f, size * 0.08f)
        }
        val mode = when {
            eraseMode -> PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            alphaLock -> PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            else -> null
        }
        if (mode != null) {
            fillPaint.xfermode = mode
            edgePaint.xfermode = mode
        }

        val rCol = Color.red(baseColor)
        val gCol = Color.green(baseColor)
        val bCol = Color.blue(baseColor)
        val darkR = (rCol * 0.72f).toInt()
        val darkG = (gCol * 0.72f).toInt()
        val darkB = (bCol * 0.72f).toInt()

        val step = max(4f, size * 0.24f)
        var carry = 0f
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            val dist = hypot(b.x - a.x, b.y - a.y)
            if (dist < 0.01f) continue
            var d = carry
            while (d <= dist) {
                val u = d / dist
                val x = a.x + (b.x - a.x) * u
                val y = a.y + (b.y - a.y) * u
                val p = ((a.pressure + (b.pressure - a.pressure) * u) * pMult).coerceIn(0.2f, 1.3f)
                val rad = max(3f, size * 0.56f * p * (0.9f + rng.nextFloat() * 0.25f))
                val coreA = (baseAlpha * 0.22f * p).toInt().coerceIn(3, 120)
                val rimA = (baseAlpha * 0.36f * p).toInt().coerceIn(4, 150)
                fillPaint.shader = RadialGradient(
                    x, y, rad,
                    intArrayOf(
                        Color.argb(coreA, rCol, gCol, bCol),
                        Color.argb((coreA * 1.1f).toInt().coerceAtMost(255), rCol, gCol, bCol),
                        Color.argb(0, darkR, darkG, darkB)
                    ),
                    floatArrayOf(0f, 0.72f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(x, y, rad, fillPaint)
                edgePaint.color = Color.argb(rimA / 2, darkR, darkG, darkB)
                canvas.drawCircle(x, y, rad * 0.86f, edgePaint)
                d += step
            }
            carry = d - dist
        }
    }

    // ─── ENGINE 8: PAINT BRISTLE IMPASTO ───
    private fun renderPaintBristle(
        canvas: Canvas,
        pts: List<CanvasPoint>,
        brush: BrushPreset,
        size: Float,
        baseAlpha: Int,
        paint: Paint,
        pMult: Float,
        rng: Random
    ) {
        if (pts.size < 2) return
        val bristles = 7
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        for (bIdx in 0 until bristles) {
            val offsetRatio = (bIdx.toFloat() / (bristles - 1)) - 0.5f
            val alphaJit = 0.55f + rng.nextFloat() * 0.45f
            paint.alpha = (baseAlpha * alphaJit).toInt().coerceIn(12, 255)
            paint.strokeWidth = max(1.2f, size * (0.14f + rng.nextFloat() * 0.08f))
            for (i in 0 until pts.size - 1) {
                val p0 = pts[i]
                val p1 = pts[i + 1]
                val dx = p1.x - p0.x
                val dy = p1.y - p0.y
                val len = max(0.01f, hypot(dx, dy))
                val nx = -dy / len
                val ny = dx / len
                val off = offsetRatio * size * 0.85f * (p0.pressure * pMult).coerceIn(0.3f, 1.2f)
                canvas.drawLine(p0.x + nx * off, p0.y + ny * off, p1.x + nx * off, p1.y + ny * off, paint)
            }
        }
        paint.style = Paint.Style.FILL
    }

    // ─── ENGINE 9: AIRBRUSH SOFT/HARD FALLOFF ───
    private fun renderAirbrush(
        canvas: Canvas,
        pts: List<CanvasPoint>,
        brush: BrushPreset,
        size: Float,
        baseAlpha: Int,
        baseColor: Int,
        eraseMode: Boolean,
        alphaLock: Boolean,
        pMult: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        when {
            eraseMode -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            alphaLock -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            else -> applyBlendMode(paint, brush.blendMode)
        }
        val rCol = Color.red(baseColor)
        val gCol = Color.green(baseColor)
        val bCol = Color.blue(baseColor)
        val softStop = (1f - brush.softness).coerceIn(0.05f, 0.75f)
        val step = max(2.5f, size * 0.14f)

        var carry = 0f
        if (pts.size == 1) {
            val rad = max(4f, size * 0.55f)
            paint.shader = RadialGradient(
                pts[0].x, pts[0].y, rad,
                intArrayOf(
                    Color.argb((baseAlpha * 0.3f).toInt().coerceIn(2, 180), rCol, gCol, bCol),
                    Color.argb((baseAlpha * 0.16f).toInt().coerceIn(1, 120), rCol, gCol, bCol),
                    Color.argb(0, rCol, gCol, bCol)
                ),
                floatArrayOf(0f, softStop, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(pts[0].x, pts[0].y, rad, paint)
            return
        }
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            val dist = hypot(b.x - a.x, b.y - a.y)
            if (dist < 0.01f) continue
            var d = carry
            while (d <= dist) {
                val u = d / dist
                val x = a.x + (b.x - a.x) * u
                val y = a.y + (b.y - a.y) * u
                val p = ((a.pressure + (b.pressure - a.pressure) * u) * pMult).coerceIn(0.15f, 1.3f)
                val rad = max(4f, size * 0.55f * (0.6f + 0.4f * p))
                val coreA = (baseAlpha * 0.24f * p).toInt().coerceIn(2, 140)
                paint.shader = RadialGradient(
                    x, y, rad,
                    intArrayOf(
                        Color.argb(coreA, rCol, gCol, bCol),
                        Color.argb((coreA * 0.45f).toInt(), rCol, gCol, bCol),
                        Color.argb(0, rCol, gCol, bCol)
                    ),
                    floatArrayOf(0f, softStop, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(x, y, rad, paint)
                d += step
            }
            carry = d - dist
        }
    }

    // ─── ENGINE 10: TEXTURE / NOISE / DUST STAMP ───
    private fun renderTextureStamp(
        canvas: Canvas,
        pts: List<CanvasPoint>,
        brush: BrushPreset,
        size: Float,
        baseAlpha: Int,
        paint: Paint,
        pMult: Float,
        rng: Random
    ) {
        val step = max(3f, size * max(0.14f, brush.spacing))
        var carry = 0f
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            val dist = hypot(b.x - a.x, b.y - a.y)
            if (dist < 0.01f) continue
            var d = carry
            while (d <= dist) {
                val u = d / dist
                val cx = a.x + (b.x - a.x) * u
                val cy = a.y + (b.y - a.y) * u
                val p = ((a.pressure + (b.pressure - a.pressure) * u) * pMult).coerceIn(0.2f, 1.25f)
                val spread = size * (0.5f + brush.scatter * 0.9f)
                val dots = (6 + brush.grainIntensity * 14).toInt()
                repeat(dots) {
                    val ang = rng.nextFloat() * 6.283f
                    val rad = rng.nextFloat().pow(0.75f) * spread * p
                    paint.alpha = (baseAlpha * (0.25f + rng.nextFloat() * 0.75f) * p).toInt().coerceIn(5, 240)
                    canvas.drawCircle(
                        cx + cos(ang) * rad,
                        cy + sin(ang) * rad,
                        max(0.7f, size * (0.025f + rng.nextFloat() * 0.065f)),
                        paint
                    )
                }
                d += step
            }
            carry = d - dist
        }
    }

    // ─── ENGINE 11: SHOJO SPARKLES ───
    private fun renderSparkles(
        canvas: Canvas,
        pts: List<CanvasPoint>,
        brush: BrushPreset,
        size: Float,
        baseAlpha: Int,
        paint: Paint,
        rng: Random
    ) {
        paint.alpha = baseAlpha
        val step = max(14f, size * brush.spacing.coerceAtLeast(0.45f))
        var carry = 0f
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            val dist = hypot(b.x - a.x, b.y - a.y)
            if (dist < 0.01f) continue
            var d = carry
            while (d <= dist) {
                val u = d / dist
                val sx = a.x + (b.x - a.x) * u + (rng.nextFloat() - 0.5f) * size * brush.scatter * 1.8f
                val sy = a.y + (b.y - a.y) * u + (rng.nextFloat() - 0.5f) * size * brush.scatter * 1.8f
                val sr = size * (0.26f + rng.nextFloat() * 0.48f)
                val inner = sr * 0.2f
                val path = Path().apply {
                    moveTo(sx, sy - sr)
                    quadTo(sx + inner, sy - inner, sx + sr, sy)
                    quadTo(sx + inner, sy + inner, sx, sy + sr)
                    quadTo(sx - inner, sy + inner, sx - sr, sy)
                    quadTo(sx - inner, sy - inner, sx, sy - sr)
                    close()
                }
                canvas.save()
                canvas.rotate(rng.nextFloat() * 45f, sx, sy)
                paint.alpha = (baseAlpha * (0.55f + rng.nextFloat() * 0.45f)).toInt().coerceIn(40, 255)
                canvas.drawPath(path, paint)
                canvas.restore()
                d += step
            }
            carry = d - dist
        }
    }

    // ─── ENGINE 12: SMOKE PLUMES ───
    private fun renderSmoke(
        canvas: Canvas,
        pts: List<CanvasPoint>,
        brush: BrushPreset,
        size: Float,
        baseAlpha: Int,
        baseColor: Int,
        eraseMode: Boolean,
        alphaLock: Boolean,
        rng: Random
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (eraseMode) paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        else if (alphaLock) paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        val step = max(6f, size * 0.28f)
        var carry = 0f
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            val dist = hypot(b.x - a.x, b.y - a.y)
            if (dist < 0.01f) continue
            var d = carry
            while (d <= dist) {
                val u = d / dist
                val cx = a.x + (b.x - a.x) * u + (rng.nextFloat() - 0.5f) * size * 0.5f
                val cy = a.y + (b.y - a.y) * u + (rng.nextFloat() - 0.5f) * size * 0.5f
                val rad = size * (0.45f + rng.nextFloat() * 0.45f)
                paint.shader = RadialGradient(
                    cx, cy, rad,
                    Color.argb((baseAlpha * 0.28f).toInt().coerceIn(4, 150), Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor)),
                    Color.argb(0, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor)),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx, cy, rad, paint)
                d += step
            }
            carry = d - dist
        }
    }

    // ─── ENGINE 13: MANGA ACTION SPEED LINES ───
    private fun renderSpeedLines(
        canvas: Canvas,
        pts: List<CanvasPoint>,
        brush: BrushPreset,
        size: Float,
        baseAlpha: Int,
        paint: Paint,
        pMult: Float,
        rng: Random
    ) {
        if (pts.size < 2) return
        val lines = 5
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        for (l in 0 until lines) {
            val offsetRatio = (l.toFloat() / (lines - 1)) * 2f - 1f
            val alpha = (baseAlpha * (0.65f + rng.nextFloat() * 0.35f)).toInt().coerceIn(30, 255)
            val baseW = max(1.0f, size * (0.04f + rng.nextFloat() * 0.06f))
            for (i in 0 until pts.size - 1) {
                val p0 = pts[i]
                val p1 = pts[i + 1]
                val t = i.toFloat() / max(1, pts.size - 1)
                val env = sin(t * PI).toFloat()
                val dx = p1.x - p0.x
                val dy = p1.y - p0.y
                val len = max(0.01f, hypot(dx, dy))
                val nx = -dy / len
                val ny = dx / len
                val off = offsetRatio * size * 0.45f
                paint.strokeWidth = max(0.6f, baseW * env * 1.4f * pMult)
                paint.alpha = (alpha * (0.25f + 0.75f * env)).toInt().coerceIn(10, 255)
                canvas.drawLine(p0.x + nx * off, p0.y + ny * off, p1.x + nx * off, p1.y + ny * off, paint)
            }
        }
        paint.style = Paint.Style.FILL
    }

    // ─── ENGINE 14: ENERGY GLOW ───
    private fun renderEnergyGlow(
        canvas: Canvas,
        pts: List<CanvasPoint>,
        brush: BrushPreset,
        size: Float,
        baseAlpha: Int,
        baseColor: Int,
        eraseMode: Boolean,
        alphaLock: Boolean,
        pMult: Float
    ) {
        if (pts.size < 2) return
        val path = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
        }
        val outer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = size * 1.25f * pMult.coerceIn(0.5f, 1.3f)
            color = Color.argb((baseAlpha * 0.30f).toInt().coerceIn(6, 120), Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
            if (eraseMode) xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            else if (alphaLock) xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            else applyBlendMode(this, BlendModeType.ADD_GLOW)
        }
        canvas.drawPath(path, outer)
        outer.strokeWidth = size * 0.55f
        outer.color = Color.argb((baseAlpha * 0.58f).toInt().coerceIn(12, 200), Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
        canvas.drawPath(path, outer)
        outer.strokeWidth = max(1.8f, size * 0.16f)
        outer.color = Color.argb(baseAlpha, 255, 255, 255)
        canvas.drawPath(path, outer)
    }

    // ─── ENGINE 15: CUSTOM IMPORTED PNG BRUSH TIP ───
    private fun renderCustomTipPng(
        canvas: Canvas,
        pts: List<CanvasPoint>,
        brush: BrushPreset,
        size: Float,
        baseAlpha: Int,
        baseColor: Int,
        eraseMode: Boolean,
        alphaLock: Boolean,
        pMult: Float,
        rng: Random
    ) {
        val tip = loadTipBitmap(brush.tipImagePath)
        if (tip == null) {
            // Graceful fallback to textured stamp if PNG was removed
            val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = baseColor }
            renderTaperedInk(canvas, pts, brush, size, baseAlpha, fallbackPaint, pMult, true, rng)
            return
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (!eraseMode) {
            paint.colorFilter = PorterDuffColorFilter(baseColor, PorterDuff.Mode.SRC_IN)
        }
        when {
            eraseMode -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            alphaLock -> paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            else -> applyBlendMode(paint, brush.blendMode)
        }

        val step = max(2f, size * brush.spacing.coerceIn(0.08f, 1.5f))
        val dst = RectF()
        var carry = 0f
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            val dist = hypot(b.x - a.x, b.y - a.y)
            if (dist < 0.01f) continue
            val strokeAngle = Math.toDegrees(atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble())).toFloat()
            var d = carry
            while (d <= dist) {
                val u = d / dist
                val p = ((a.pressure + (b.pressure - a.pressure) * u) * pMult).coerceIn(0.15f, 1.3f)
                val cx = a.x + (b.x - a.x) * u + (rng.nextFloat() - 0.5f) * size * brush.scatter
                val cy = a.y + (b.y - a.y) * u + (rng.nextFloat() - 0.5f) * size * brush.scatter
                val drawSize = max(2f, size * (if (brush.pressureSize) p else 1f))
                val half = drawSize * 0.5f
                dst.set(cx - half, cy - half, cx + half, cy + half)
                paint.alpha = (baseAlpha * (if (brush.pressureOpacity) p else 1f)).toInt().coerceIn(5, 255)
                val rot = brush.angleDeg + (if (brush.followStrokeAngle) strokeAngle else 0f)
                canvas.save()
                canvas.rotate(rot, cx, cy)
                canvas.drawBitmap(tip, null, dst, paint)
                canvas.restore()
                d += step
            }
            carry = d - dist
        }
    }

    fun applyBlendMode(paint: Paint, mode: BlendModeType) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            paint.blendMode = toAndroidBlendMode(mode)
        } else {
            paint.xfermode = when (mode) {
                BlendModeType.MULTIPLY -> PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
                BlendModeType.SCREEN -> PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                BlendModeType.OVERLAY -> PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
                BlendModeType.DARKEN -> PorterDuffXfermode(PorterDuff.Mode.DARKEN)
                BlendModeType.LIGHTEN -> PorterDuffXfermode(PorterDuff.Mode.LIGHTEN)
                BlendModeType.ADD_GLOW -> PorterDuffXfermode(PorterDuff.Mode.ADD)
                else -> null
            }
        }
    }

    fun toAndroidBlendMode(mode: BlendModeType): BlendMode = when (mode) {
        BlendModeType.NORMAL -> BlendMode.SRC_OVER
        BlendModeType.MULTIPLY -> BlendMode.MULTIPLY
        BlendModeType.SCREEN -> BlendMode.SCREEN
        BlendModeType.OVERLAY -> BlendMode.OVERLAY
        BlendModeType.SOFT_LIGHT -> BlendMode.SOFT_LIGHT
        BlendModeType.HARD_LIGHT -> BlendMode.HARD_LIGHT
        BlendModeType.ADD_GLOW -> BlendMode.PLUS
        BlendModeType.DARKEN -> BlendMode.DARKEN
        BlendModeType.LIGHTEN -> BlendMode.LIGHTEN
        BlendModeType.COLOR_DODGE -> BlendMode.COLOR_DODGE
        BlendModeType.COLOR_BURN -> BlendMode.COLOR_BURN
    }
}
