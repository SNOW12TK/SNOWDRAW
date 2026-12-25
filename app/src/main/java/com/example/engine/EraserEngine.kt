package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.BrushPreset
import com.example.model.CanvasPoint
import com.example.model.EraserMode
import com.example.model.EraserSettings
import com.example.model.VectorEraserSubMode
import com.example.model.VectorStroke
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Advanced 11-mode eraser engine:
 * 1. Hard Pixel (crisp sharp unfeathered DST_OUT)
 * 2. Soft (feathered radial alpha falloff, pressure sensitive — cached stamp bitmap for 0 GC lag)
 * 3. Hard Round (exact sharp circular cutouts)
 * 4. Soft Round (feathered circular shading cleanup)
 * 5. Brush-Shaped (runs active BrushEngine in DST_OUT mode!)
 * 6. Vector (whole stroke / up to intersection / touched segment)
 * 7. Precision (ultra-fine controllable tip)
 * 8. Selection (clips strictly inside active selection path)
 * 9. Area (flood-erases enclosed colour region)
 * 10. Transparent Colour Mode (active brush acts as transparent eraser)
 * 11. Instant Stroke (single-stroke removal in ViewModel + fast local bounded fallback)
 */
object EraserEngine {

    private val dstOutXfer = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    private val sharpErasePaint = Paint(0).apply {
        color = Color.BLACK
        xfermode = dstOutXfer
    }
    private val smoothErasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        xfermode = dstOutXfer
    }
    private val stampErasePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = dstOutXfer
    }
    private val scratchPath = Path()
    private val scratchRect = RectF()
    private val softStampCache = mutableMapOf<Int, Bitmap>()

    private fun getSoftStamp(hardStop: Float): Bitmap {
        val bucket = (hardStop * 20f).roundToInt().coerceIn(1, 18)
        softStampCache[bucket]?.let { if (!it.isRecycled) return it }
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = size * 0.5f
        val stop = bucket / 20f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                r, r, r,
                intArrayOf(Color.argb(255, 0, 0, 0), Color.argb(128, 0, 0, 0), Color.argb(0, 0, 0, 0)),
                floatArrayOf(0f, stop, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(r, r, r, p)
        softStampCache[bucket] = bmp
        return bmp
    }

    fun eraseRasterStroke(
        targetBitmap: Bitmap,
        points: List<CanvasPoint>,
        settings: EraserSettings,
        activeBrush: BrushPreset,
        selectionClip: Path? = null,
        panelClip: Path? = null,
        overrideCanvas: Canvas? = null
    ) {
        if (points.isEmpty() || targetBitmap.isRecycled) return
        val canvas = overrideCanvas ?: Canvas(targetBitmap)
        val savePanel = if (panelClip != null) canvas.save().also { canvas.clipPath(panelClip) } else -1
        val saveSel = if (settings.mode == EraserMode.SELECTION && selectionClip != null) {
            canvas.save().also { canvas.clipPath(selectionClip) }
        } else -1

        when (settings.mode) {
            EraserMode.HARD_PIXEL -> {
                sharpErasePaint.alpha = (settings.opacity * 255f).toInt().coerceIn(1, 255)
                sharpErasePaint.style = Paint.Style.STROKE
                sharpErasePaint.strokeCap = Paint.Cap.SQUARE
                sharpErasePaint.strokeJoin = Paint.Join.MITER
                sharpErasePaint.strokeWidth = max(1f, settings.sizePx)
                drawSharpPath(canvas, points, sharpErasePaint)
            }

            EraserMode.HARD_ROUND, EraserMode.PRECISION -> {
                val sz = if (settings.mode == EraserMode.PRECISION) min(settings.sizePx, 10f).coerceAtLeast(1f) else settings.sizePx
                smoothErasePaint.alpha = (settings.opacity * 255f).toInt().coerceIn(1, 255)
                smoothErasePaint.style = Paint.Style.STROKE
                smoothErasePaint.strokeCap = Paint.Cap.ROUND
                smoothErasePaint.strokeJoin = Paint.Join.ROUND
                smoothErasePaint.strokeWidth = max(1f, sz)
                if (points.size == 1) {
                    smoothErasePaint.style = Paint.Style.FILL
                    canvas.drawCircle(points[0].x, points[0].y, sz * 0.5f, smoothErasePaint)
                } else {
                    drawSmoothPath(canvas, points, smoothErasePaint)
                }
            }

            EraserMode.SOFT, EraserMode.SOFT_ROUND, EraserMode.SELECTION -> {
                val step = max(2.2f, settings.sizePx * 0.24f)
                val hardStop = if (settings.mode == EraserMode.SOFT_ROUND) 0.42f else (settings.hardness * 0.65f).coerceIn(0.05f, 0.72f)
                val stamp = getSoftStamp(hardStop)
                val alphaFactor = if (settings.mode == EraserMode.SOFT) 0.48f else 0.74f
                for (i in 0 until points.size) {
                    val cur = points[i]
                    val prev = if (i == 0) cur else points[i - 1]
                    val dist = hypot(cur.x - prev.x, cur.y - prev.y)
                    val steps = max(1, (dist / step).toInt())
                    for (s in 0..steps) {
                        val u = s.toFloat() / steps
                        val x = prev.x + (cur.x - prev.x) * u
                        val y = prev.y + (cur.y - prev.y) * u
                        val p = if (settings.pressureSize) (prev.pressure + (cur.pressure - prev.pressure) * u).coerceIn(0.15f, 1.2f) else 1f
                        val r = max(2f, settings.sizePx * 0.55f * p)
                        stampErasePaint.alpha = (settings.opacity * (if (settings.mode == EraserMode.SOFT) alphaFactor * p else alphaFactor) * 255f)
                            .toInt().coerceIn(8, 255)
                        scratchRect.set(x - r, y - r, x + r, y + r)
                        canvas.drawBitmap(stamp, null, scratchRect, stampErasePaint)
                    }
                }
            }

            EraserMode.BRUSH_SHAPED, EraserMode.TRANSPARENT_MODE -> {
                BrushEngine.renderStroke(
                    canvas = canvas,
                    rawPoints = points,
                    brush = activeBrush,
                    colorArgb = 0xFF000000L,
                    overrideSizePx = settings.sizePx,
                    overrideOpacity = settings.opacity,
                    eraseMode = true,
                    clipPath = if (selectionClip != null) selectionClip else null
                )
            }

            EraserMode.AREA -> {
                val p = points.first()
                FillAndSelectionEngine.floodEraseArea(
                    target = targetBitmap,
                    startX = p.x.toInt(),
                    startY = p.y.toInt(),
                    tolerance = settings.areaTolerance
                )
            }

            EraserMode.INSTANT_STROKE -> {
                val p = points.last()
                FillAndSelectionEngine.instantEraseStroke(
                    target = targetBitmap,
                    tapX = p.x.toInt(),
                    tapY = p.y.toInt(),
                    tapRadiusPx = max(12f, settings.sizePx * 0.55f).toInt(),
                    tolerance = settings.areaTolerance.coerceIn(4, 100)
                )
            }

            EraserMode.VECTOR -> {
                // Vector eraser operates directly on vector strokes, fallback soft raster erase if used on raster layer
                smoothErasePaint.alpha = (settings.opacity * 255f).toInt().coerceIn(1, 255)
                smoothErasePaint.style = Paint.Style.STROKE
                smoothErasePaint.strokeCap = Paint.Cap.ROUND
                smoothErasePaint.strokeJoin = Paint.Join.ROUND
                smoothErasePaint.strokeWidth = max(2f, settings.sizePx)
                drawSmoothPath(canvas, points, smoothErasePaint)
            }
        }

        if (saveSel >= 0) canvas.restoreToCount(saveSel)
        if (savePanel >= 0) canvas.restoreToCount(savePanel)
    }

    /**
     * Genuine geometric vector eraser for Vector layers.
     * Supports: Whole Stroke, Erase to Intersection, and Touched Segment.
     */
    fun eraseVectorStrokes(
        strokes: List<VectorStroke>,
        layerId: String,
        eraserPoints: List<CanvasPoint>,
        radius: Float,
        subMode: VectorEraserSubMode
    ): List<VectorStroke> {
        if (eraserPoints.isEmpty()) return strokes
        val result = mutableListOf<VectorStroke>()
        val targetLayerStrokes = strokes.filter { it.layerId == layerId }

        for (stroke in strokes) {
            if (stroke.layerId != layerId) {
                result.add(stroke)
                continue
            }
            val hitIndices = stroke.points.indices.filter { idx ->
                val pt = stroke.points[idx]
                eraserPoints.any { e -> hypot(pt.x - e.x, pt.y - e.y) <= radius + stroke.sizePx * 0.5f }
            }
            if (hitIndices.isEmpty()) {
                result.add(stroke)
                continue
            }

            when (subMode) {
                VectorEraserSubMode.WHOLE_STROKE -> {
                    // Entire stroke removed!
                }

                VectorEraserSubMode.SEGMENT -> {
                    // Remove touched points and split remaining clean segments
                    val hitSet = hitIndices.toSet()
                    val current = mutableListOf<CanvasPoint>()
                    var partIdx = 0
                    for (i in stroke.points.indices) {
                        if (i !in hitSet) {
                            current.add(stroke.points[i])
                        } else if (current.size >= 2) {
                            result.add(stroke.copy(id = "${stroke.id}_seg${partIdx++}", points = current.toList()))
                            current.clear()
                        } else {
                            current.clear()
                        }
                    }
                    if (current.size >= 2) {
                        result.add(stroke.copy(id = "${stroke.id}_seg${partIdx}", points = current.toList()))
                    }
                }

                VectorEraserSubMode.TO_INTERSECTION -> {
                    // Find point indices where this stroke intersects any OTHER stroke on the same layer
                    val otherStrokes = targetLayerStrokes.filter { it.id != stroke.id }
                    val intersectionIndices = mutableListOf<Int>()
                    for (i in 0 until stroke.points.size - 1) {
                        val a1 = stroke.points[i]
                        val a2 = stroke.points[i + 1]
                        outer@ for (other in otherStrokes) {
                            for (j in 0 until other.points.size - 1) {
                                if (segmentsIntersect(a1, a2, other.points[j], other.points[j + 1])) {
                                    intersectionIndices.add(i)
                                    break@outer
                                }
                            }
                        }
                    }
                    val midHit = hitIndices.first()
                    val leftCut = intersectionIndices.filter { it <= midHit }.maxOrNull() ?: -1
                    val rightCut = intersectionIndices.filter { it >= midHit }.minOrNull() ?: stroke.points.size
                    val leftPart = if (leftCut >= 1) stroke.points.subList(0, leftCut + 1) else emptyList()
                    val rightPart = if (rightCut < stroke.points.size - 1) stroke.points.subList(rightCut, stroke.points.size) else emptyList()
                    if (leftPart.size >= 2) result.add(stroke.copy(id = "${stroke.id}_L", points = leftPart.toList()))
                    if (rightPart.size >= 2) result.add(stroke.copy(id = "${stroke.id}_R", points = rightPart.toList()))
                }
            }
        }
        return result
    }

    private fun drawSharpPath(canvas: Canvas, pts: List<CanvasPoint>, paint: Paint) {
        if (pts.size == 1) {
            paint.style = Paint.Style.FILL
            val h = paint.strokeWidth * 0.5f
            canvas.drawRect(pts[0].x - h, pts[0].y - h, pts[0].x + h, pts[0].y + h, paint)
            return
        }
        scratchPath.reset()
        scratchPath.moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) scratchPath.lineTo(pts[i].x, pts[i].y)
        canvas.drawPath(scratchPath, paint)
    }

    private fun drawSmoothPath(canvas: Canvas, pts: List<CanvasPoint>, paint: Paint) {
        scratchPath.reset()
        scratchPath.moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size - 1) {
            val mx = (pts[i].x + pts[i + 1].x) * 0.5f
            val my = (pts[i].y + pts[i + 1].y) * 0.5f
            scratchPath.quadTo(pts[i].x, pts[i].y, mx, my)
        }
        scratchPath.lineTo(pts.last().x, pts.last().y)
        canvas.drawPath(scratchPath, paint)
    }

    private fun segmentsIntersect(a: CanvasPoint, b: CanvasPoint, c: CanvasPoint, d: CanvasPoint): Boolean {
        val d1 = cross(c, d, a)
        val d2 = cross(c, d, b)
        val d3 = cross(a, b, c)
        val d4 = cross(a, b, d)
        return ((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0)) &&
            ((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0))
    }

    private fun cross(a: CanvasPoint, b: CanvasPoint, c: CanvasPoint): Float =
        (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)

    /**
     * Render visual preview swatch demonstrating each eraser's real behaviour.
     */
    fun renderPreview(canvas: Canvas, width: Float, height: Float, mode: EraserMode, activeBrush: BrushPreset) {
        if (mode == EraserMode.INSTANT_STROKE) {
            // Show two shapes: left ring intact, right ring cleanly vanished with a tap crosshair
            val cy = height * 0.5f
            val r = height * 0.28f
            val solid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D8DBE6")
                style = Paint.Style.STROKE
                strokeWidth = 4f
            }
            val dashed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#7C6AF6")
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                pathEffect = android.graphics.DashPathEffect(floatArrayOf(6f, 5f), 0f)
            }
            canvas.drawCircle(width * 0.30f, cy, r, solid)
            canvas.drawCircle(width * 0.70f, cy, r, dashed)
            val tapX = width * 0.70f + r * 0.7f
            val tapY = cy - r * 0.7f
            canvas.drawLine(tapX - 6f, tapY, tapX + 6f, tapY, dashed)
            canvas.drawLine(tapX, tapY - 6f, tapX, tapY + 6f, dashed)
            return
        }
        val bg = Bitmap.createBitmap(width.toInt().coerceAtLeast(16), height.toInt().coerceAtLeast(16), Bitmap.Config.ARGB_8888)
        val bgC = Canvas(bg)
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D8DBE6") }
        bgC.drawRect(0f, height * 0.16f, width, height * 0.84f, barPaint)
        val samplePts = listOf(
            CanvasPoint(width * 0.15f, height * 0.65f, 0.4f),
            CanvasPoint(width * 0.4f, height * 0.42f, 0.85f),
            CanvasPoint(width * 0.65f, height * 0.56f, 0.9f),
            CanvasPoint(width * 0.85f, height * 0.36f, 0.5f)
        )
        eraseRasterStroke(
            targetBitmap = bg,
            points = samplePts,
            settings = EraserSettings(mode = mode, sizePx = height * 0.36f, hardness = 0.25f),
            activeBrush = activeBrush
        )
        canvas.drawBitmap(bg, 0f, 0f, null)
        bg.recycle()
    }
}
