package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.DefaultBrushes
import com.example.data.FontLibrary
import com.example.model.BlendModeType
import com.example.model.BrushPreset
import com.example.model.BubbleStyle
import com.example.model.CanvasBgMode
import com.example.model.CharacterGuideConfig
import com.example.model.GridType
import com.example.model.GuideConfig
import com.example.model.ImportedFont
import com.example.model.LayerMeta
import com.example.model.LayerType
import com.example.model.MangaPage
import com.example.model.MangaPanel
import com.example.model.PerspectiveMode
import com.example.model.RulerType
import com.example.model.SpeechBubble
import com.example.model.SymmetryMode
import com.example.model.TextAlignMode
import com.example.model.TextObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Full studio rendering compositor — optimized for mobile 60fps drawing:
 * - Reuses scratch offscreen bitmap buffer for clipped child layers (zero per-frame alloc churn)
 * - Reuses Paint & Matrix objects across passes
 * - Skips offscreen saveLayer() fast-path when layer has default opacity/blend mode
 */
object RenderCompositor {

    private var scratchClipBitmap: Bitmap? = null
    private var scratchClipCanvas: Canvas? = null
    private val layerPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bitmapDrawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    }
    private val reusableMatrix = Matrix()
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.MITER
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val selPanelDash = DashPathEffect(floatArrayOf(16f, 10f), 0f)
    private val selPanelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#7C6AF6")
        pathEffect = selPanelDash
    }
    private val checkerLight = Paint().apply { color = Color.parseColor("#E3E5EC") }
    private val checkerDark = Paint().apply { color = Color.parseColor("#C7CBD6") }

    private fun acquireScratchBuffer(width: Int, height: Int): Pair<Bitmap, Canvas> {
        val cur = scratchClipBitmap
        if (cur != null && !cur.isRecycled && cur.width == width && cur.height == height) {
            cur.eraseColor(Color.TRANSPARENT)
            return cur to (scratchClipCanvas ?: Canvas(cur).also { scratchClipCanvas = it })
        }
        cur?.let { if (!it.isRecycled) it.recycle() }
        val fresh = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(fresh)
        scratchClipBitmap = fresh
        scratchClipCanvas = c
        return fresh to c
    }

    fun releaseScratchBuffers() {
        scratchClipBitmap?.let { if (!it.isRecycled) it.recycle() }
        scratchClipBitmap = null
        scratchClipCanvas = null
    }

    fun buildPanelPath(panel: MangaPanel, canvasW: Float, canvasH: Float): Path {
        val path = Path()
        if (panel.vertices.isEmpty()) return path
        path.moveTo(panel.vertices[0].x * canvasW, panel.vertices[0].y * canvasH)
        for (i in 1 until panel.vertices.size) {
            path.lineTo(panel.vertices[i].x * canvasW, panel.vertices[i].y * canvasH)
        }
        path.close()
        return path
    }

    fun renderPage(
        context: Context,
        target: Canvas,
        width: Int,
        height: Int,
        page: MangaPage,
        layerBitmaps: Map<String, Bitmap>,
        allBrushes: List<BrushPreset>,
        importedFonts: List<ImportedFont>,
        guides: GuideConfig? = null,
        characterGuide: CharacterGuideConfig? = null,
        includeGuides: Boolean = false,
        includeTransparencyGrid: Boolean = true,
        transparentBgForExport: Boolean = false,
        activePanelId: String? = null,
        liveStrokeOverlay: ((Canvas) -> Unit)? = null,
        activeLayerId: String? = null,
        useScratchPool: Boolean = false
    ) {
        val wf = width.toFloat()
        val hf = height.toFloat()

        // 1. Background
        if (!transparentBgForExport) {
            when (page.canvasBgMode) {
                CanvasBgMode.WHITE -> target.drawColor(Color.WHITE)
                CanvasBgMode.CUSTOM -> target.drawColor(page.bgColorArgb.toInt())
                CanvasBgMode.TRANSPARENT -> if (includeTransparencyGrid) drawCheckerboard(target, width, height)
            }
        }

        // 2. Composite layers bottom -> top, respecting Group visibility, BlendMode & Clip-to-Below
        val visibleLayers = page.layers.filter { l ->
            l.visible && (l.groupId == null || page.layers.firstOrNull { g -> g.id == l.groupId }?.visible != false)
        }
        val brushesById = if (page.vectorStrokes.isNotEmpty()) allBrushes.associateBy { it.id } else emptyMap()
        val vectorByLayer = if (page.vectorStrokes.isNotEmpty()) page.vectorStrokes.groupBy { it.layerId } else emptyMap()

        var i = 0
        while (i < visibleLayers.size) {
            val baseLayer = visibleLayers[i]
            if (baseLayer.type == LayerType.GROUP) {
                i++
                continue
            }
            val clippedChildren = mutableListOf<LayerMeta>()
            var j = i + 1
            while (j < visibleLayers.size && visibleLayers[j].clipToBelow && visibleLayers[j].type != LayerType.GROUP) {
                clippedChildren.add(visibleLayers[j])
                j++
            }

            if (clippedChildren.isEmpty()) {
                drawSingleLayer(
                    target, baseLayer, vectorByLayer, layerBitmaps, brushesById, wf, hf,
                    liveStrokeOverlay = if (baseLayer.id == activeLayerId) liveStrokeOverlay else null
                )
            } else {
                val save = target.saveLayer(0f, 0f, wf, hf, null)
                drawSingleLayer(
                    target, baseLayer, vectorByLayer, layerBitmaps, brushesById, wf, hf,
                    liveStrokeOverlay = if (baseLayer.id == activeLayerId) liveStrokeOverlay else null
                )
                for (child in clippedChildren) {
                    val (childBmp, childCanvas) = if (useScratchPool) {
                        acquireScratchBuffer(width, height)
                    } else {
                        val b = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        b to Canvas(b)
                    }
                    drawSingleLayer(
                        childCanvas, child, vectorByLayer, layerBitmaps, brushesById, wf, hf,
                        liveStrokeOverlay = if (child.id == activeLayerId) liveStrokeOverlay else null
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        maskPaint.blendMode = BrushEngine.toAndroidBlendMode(child.blendMode)
                    }
                    maskPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
                    target.drawBitmap(childBmp, 0f, 0f, maskPaint)
                    if (!useScratchPool) childBmp.recycle()
                }
                target.restoreToCount(save)
            }
            i = j
        }

        // 3. Manga Panel Borders (separate layer above illustration)
        if (page.panels.isNotEmpty()) {
            page.panels.sortedBy { it.orderIndex }.forEach { panel ->
                val path = buildPanelPath(panel, wf, hf)
                if (Color.alpha(panel.fillColorArgb.toInt()) > 0) {
                    fillPaint.color = panel.fillColorArgb.toInt()
                    target.drawPath(path, fillPaint)
                }
                borderPaint.color = panel.borderColorArgb.toInt()
                borderPaint.strokeWidth = panel.borderWidthPx.coerceAtLeast(1f)
                target.drawPath(path, borderPaint)

                if (includeGuides && panel.id == activePanelId) {
                    selPanelPaint.strokeWidth = maxOf(4f, panel.borderWidthPx * 0.8f)
                    target.drawPath(path, selPanelPaint)
                }
            }
        }

        // 4. Speech Bubbles
        page.speechBubbles.forEach { bubble ->
            drawSpeechBubble(context, target, bubble, importedFonts)
        }

        // 5. Standalone Text & Manga Sound Effects (SFX)
        page.textObjects.forEach { textObj ->
            drawTextObject(context, target, textObj, importedFonts)
        }

        // 6. Optional Non-Destructive Guides
        if (includeGuides && guides != null) {
            drawGuides(target, wf, hf, guides, page.orderIndex + 1)
        }
        if (includeGuides && characterGuide != null && characterGuide.enabled && !characterGuide.editModeOnCanvas) {
            CharacterGuideEngine.drawCharacterGuide(target, wf, hf, characterGuide, showEditHandles = false)
        }
    }

    private fun drawSingleLayer(
        target: Canvas,
        layer: LayerMeta,
        vectorByLayer: Map<String, List<com.example.model.VectorStroke>>,
        layerBitmaps: Map<String, Bitmap>,
        brushesById: Map<String, BrushPreset>,
        wf: Float,
        hf: Float,
        liveStrokeOverlay: ((Canvas) -> Unit)?
    ) {
        val hasTransform = layer.offsetX != 0f || layer.offsetY != 0f ||
            layer.scaleX != 1f || layer.scaleY != 1f ||
            layer.rotationDeg != 0f || layer.skewX != 0f ||
            layer.flipH || layer.flipV

        val needsLayerSave = layer.opacity < 0.999f || layer.blendMode != BlendModeType.NORMAL
        val save = if (needsLayerSave) {
            layerPaint.reset()
            layerPaint.flags = Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG
            layerPaint.alpha = (layer.opacity.coerceIn(0f, 1f) * 255f).toInt()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                layerPaint.blendMode = BrushEngine.toAndroidBlendMode(layer.blendMode)
            } else if (layer.blendMode != BlendModeType.NORMAL) {
                BrushEngine.applyBlendMode(layerPaint, layer.blendMode)
            }
            target.saveLayer(0f, 0f, wf, hf, layerPaint)
        } else {
            target.save()
        }

        if (hasTransform) {
            reusableMatrix.reset()
            val cx = wf * 0.5f
            val cy = hf * 0.5f
            reusableMatrix.postTranslate(-cx, -cy)
            reusableMatrix.postScale(
                layer.scaleX * if (layer.flipH) -1f else 1f,
                layer.scaleY * if (layer.flipV) -1f else 1f
            )
            if (layer.skewX != 0f) reusableMatrix.postSkew(layer.skewX, 0f)
            reusableMatrix.postRotate(layer.rotationDeg)
            reusableMatrix.postTranslate(cx + layer.offsetX, cy + layer.offsetY)
            target.concat(reusableMatrix)
        }

        if (layer.type == LayerType.VECTOR) {
            vectorByLayer[layer.id]?.forEach { stroke ->
                val brush = brushesById[stroke.brushId] ?: DefaultBrushes.byId(stroke.brushId)
                BrushEngine.renderStroke(
                    canvas = target,
                    rawPoints = stroke.points,
                    brush = brush,
                    colorArgb = stroke.colorArgb,
                    overrideSizePx = stroke.sizePx,
                    overrideOpacity = stroke.opacity,
                    eraseMode = stroke.isEraser,
                    alphaLock = layer.alphaLock
                )
            }
        } else {
            layerBitmaps[layer.id]?.let { bmp ->
                if (!bmp.isRecycled) {
                    target.drawBitmap(bmp, 0f, 0f, bitmapDrawPaint)
                }
            }
        }

        liveStrokeOverlay?.invoke(target)
        target.restoreToCount(save)
    }

    private fun drawCheckerboard(canvas: Canvas, width: Int, height: Int) {
        val tile = 24
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), checkerLight)
        var y = 0
        while (y < height) {
            var x = if ((y / tile) % 2 == 0) tile else 0
            while (x < width) {
                canvas.drawRect(x.toFloat(), y.toFloat(), (x + tile).toFloat(), (y + tile).toFloat(), checkerDark)
                x += tile * 2
            }
            y += tile
        }
    }

    fun drawSpeechBubble(
        context: Context,
        canvas: Canvas,
        b: SpeechBubble,
        importedFonts: List<ImportedFont>
    ) {
        canvas.save()
        canvas.translate(b.x, b.y)
        canvas.rotate(b.rotationDeg)
        val hw = b.width * 0.5f
        val hh = b.height * 0.5f
        val rect = RectF(-hw, -hh, hw, hh)

        val bFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = b.fillColorArgb.toInt()
            alpha = (b.opacity * 255f).toInt().coerceIn(0, 255)
            style = Paint.Style.FILL
        }
        val bStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = b.outlineColorArgb.toInt()
            alpha = (b.opacity * 255f).toInt().coerceIn(0, 255)
            style = Paint.Style.STROKE
            strokeWidth = b.outlineWidthPx.coerceAtLeast(1f)
            strokeJoin = Paint.Join.ROUND
        }

        val path = Path()
        when (b.style) {
            BubbleStyle.NORMAL, BubbleStyle.WHISPER -> {
                path.addOval(rect, Path.Direction.CW)
                val tail = Path().apply {
                    moveTo(-14f, hh * 0.72f)
                    lineTo(b.tailTipX, b.tailTipY)
                    lineTo(18f, hh * 0.72f)
                    close()
                }
                path.op(tail, Path.Op.UNION)
                if (b.style == BubbleStyle.WHISPER) {
                    bStroke.pathEffect = DashPathEffect(floatArrayOf(12f, 9f), 0f)
                }
            }
            BubbleStyle.THOUGHT -> {
                buildCloudPath(path, hw, hh, 12, 0.14f)
                canvas.drawCircle(b.tailTipX * 0.45f, hh * 0.92f + (b.tailTipY - hh * 0.85f) * 0.35f, 12f, bFill)
                canvas.drawCircle(b.tailTipX * 0.45f, hh * 0.92f + (b.tailTipY - hh * 0.85f) * 0.35f, 12f, bStroke)
                canvas.drawCircle(b.tailTipX * 0.78f, hh * 0.92f + (b.tailTipY - hh * 0.85f) * 0.7f, 7f, bFill)
                canvas.drawCircle(b.tailTipX * 0.78f, hh * 0.92f + (b.tailTipY - hh * 0.85f) * 0.7f, 7f, bStroke)
            }
            BubbleStyle.SHOUT, BubbleStyle.EXPLOSION -> {
                val spikes = if (b.style == BubbleStyle.EXPLOSION) 18 else 14
                val innerRatio = if (b.style == BubbleStyle.EXPLOSION) 0.68f else 0.78f
                for (i in 0 until spikes * 2) {
                    val ang = (PI * i) / spikes
                    val r = if (i % 2 == 0) 1.08f else innerRatio
                    val px = cos(ang).toFloat() * hw * r
                    val py = sin(ang).toFloat() * hh * r
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }
            BubbleStyle.CLOUD -> buildCloudPath(path, hw, hh, 10, 0.18f)
            BubbleStyle.NARRATION, BubbleStyle.RECTANGLE -> path.addRect(rect, Path.Direction.CW)
            BubbleStyle.ROUNDED -> path.addRoundRect(rect, 28f, 28f, Path.Direction.CW)
            BubbleStyle.SFX_BANNER -> {
                path.moveTo(-hw, -hh * 0.8f)
                path.lineTo(hw, -hh)
                path.lineTo(hw * 0.92f, hh * 0.85f)
                path.lineTo(-hw * 0.94f, hh)
                path.close()
            }
        }

        canvas.drawPath(path, bFill)
        canvas.drawPath(path, bStroke)

        b.textObject?.let { textObj ->
            drawTextObject(
                context = context,
                canvas = canvas,
                t = textObj.copy(x = 0f, y = 0f, width = b.width * 0.78f, height = b.height * 0.72f),
                importedFonts = importedFonts
            )
        }
        canvas.restore()
    }

    private fun buildCloudPath(path: Path, hw: Float, hh: Float, bumps: Int, depth: Float) {
        val step = (2.0 * PI) / bumps
        for (i in 0 until bumps) {
            val a0 = i * step
            val aMid = a0 + step * 0.5
            val a1 = (i + 1) * step
            val x0 = cos(a0).toFloat() * hw * (1f - depth * 0.5f)
            val y0 = sin(a0).toFloat() * hh * (1f - depth * 0.5f)
            val cx = cos(aMid).toFloat() * hw * (1f + depth * 0.95f)
            val cy = sin(aMid).toFloat() * hh * (1f + depth * 0.95f)
            val x1 = cos(a1).toFloat() * hw * (1f - depth * 0.5f)
            val y1 = sin(a1).toFloat() * hh * (1f - depth * 0.5f)
            if (i == 0) path.moveTo(x0, y0)
            path.quadTo(cx, cy, x1, y1)
        }
        path.close()
    }

    fun drawTextObject(
        context: Context,
        canvas: Canvas,
        t: TextObject,
        importedFonts: List<ImportedFont>
    ) {
        if (t.text.isBlank()) return
        val typeface = FontLibrary.resolveTypeface(context, t.fontFamilyId, importedFonts, t.isBold, t.isItalic)
        val alphaInt = (t.opacity.coerceIn(0f, 1f) * 255f).toInt()
        val align = when (t.align) {
            TextAlignMode.LEFT -> Layout.Alignment.ALIGN_NORMAL
            TextAlignMode.CENTER -> Layout.Alignment.ALIGN_CENTER
            TextAlignMode.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }

        canvas.save()
        canvas.translate(t.x, t.y)
        canvas.rotate(t.rotationDeg)

        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = t.fontSizeSp * 1.35f
            letterSpacing = t.letterSpacing
            alpha = alphaInt
            if (t.shadowEnabled) setShadowLayer(8f, 4f, 5f, t.shadowColorArgb.toInt())
        }

        if (t.arcCurve != 0f && t.text.length <= 28) {
            val arcPath = Path().apply {
                val span = t.width * 1.05f
                moveTo(-span * 0.5f, 0f)
                quadTo(0f, -t.arcCurve * 160f, span * 0.5f, 0f)
            }
            tp.textAlign = Paint.Align.CENTER
            if (t.strokeWidthPx > 0f) {
                tp.style = Paint.Style.STROKE
                tp.strokeWidth = t.strokeWidthPx
                tp.color = t.strokeColorArgb.toInt()
                tp.strokeJoin = Paint.Join.ROUND
                canvas.drawTextOnPath(t.text, arcPath, 0f, 0f, tp)
            }
            tp.style = Paint.Style.FILL
            tp.color = t.colorArgb.toInt()
            canvas.drawTextOnPath(t.text, arcPath, 0f, 0f, tp)
        } else {
            val boxW = t.width.toInt().coerceAtLeast(48)
            if (t.strokeWidthPx > 0f) {
                tp.style = Paint.Style.STROKE
                tp.strokeWidth = t.strokeWidthPx
                tp.strokeJoin = Paint.Join.ROUND
                tp.color = t.strokeColorArgb.toInt()
                val slStroke = StaticLayout.Builder.obtain(t.text, 0, t.text.length, tp, boxW)
                    .setAlignment(align)
                    .setLineSpacing(0f, t.lineSpacing)
                    .build()
                canvas.save()
                canvas.translate(-boxW * 0.5f, -slStroke.height * 0.5f)
                slStroke.draw(canvas)
                canvas.restore()
            }
            tp.style = Paint.Style.FILL
            tp.color = t.colorArgb.toInt()
            val slFill = StaticLayout.Builder.obtain(t.text, 0, t.text.length, tp, boxW)
                .setAlignment(align)
                .setLineSpacing(0f, t.lineSpacing)
                .build()
            canvas.save()
            canvas.translate(-boxW * 0.5f, -slFill.height * 0.5f)
            slFill.draw(canvas)
            canvas.restore()
        }
        canvas.restore()
    }

    private fun drawGuides(canvas: Canvas, w: Float, h: Float, g: GuideConfig, pageNum: Int) {
        if (g.gridType != GridType.NONE) {
            val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = g.gridColorArgb.toInt()
                alpha = (g.gridOpacity * 255f).toInt().coerceIn(10, 220)
                strokeWidth = 1.4f
            }
            val step = g.gridSpacingPx.coerceAtLeast(16f)
            canvas.save()
            if (g.gridRotationDeg != 0f) canvas.rotate(g.gridRotationDeg, w * 0.5f, h * 0.5f)
            when (g.gridType) {
                GridType.SQUARE -> {
                    var x = 0f
                    while (x <= w) { canvas.drawLine(x, 0f, x, h, gp); x += step }
                    var y = 0f
                    while (y <= h) { canvas.drawLine(0f, y, w, y, gp); y += step }
                }
                GridType.DOT -> {
                    var y = step * 0.5f
                    while (y < h) {
                        var x = step * 0.5f
                        while (x < w) {
                            canvas.drawCircle(x, y, 2.2f, gp)
                            x += step
                        }
                        y += step
                    }
                }
                GridType.ISOMETRIC -> {
                    var d = -h
                    while (d <= w + h) {
                        canvas.drawLine(d, 0f, d + h * 1.732f, h, gp)
                        canvas.drawLine(d, 0f, d - h * 1.732f, h, gp)
                        d += step * 1.4f
                    }
                }
                GridType.NONE -> Unit
            }
            canvas.restore()
        }

        if (g.perspectiveMode != PerspectiveMode.NONE) {
            val pp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2EC5E6")
                alpha = 140
                strokeWidth = 1.5f
            }
            val hy = g.horizonY * h
            val horizonPaint = Paint(pp).apply {
                strokeWidth = 2.6f
                color = Color.parseColor("#F2A93B")
            }
            canvas.drawLine(0f, hy, w, hy, horizonPaint)
            val vps = mutableListOf(g.vp1X * w to hy)
            if (g.perspectiveMode == PerspectiveMode.TWO_POINT || g.perspectiveMode == PerspectiveMode.THREE_POINT) {
                vps.add(g.vp2X * w to hy)
            }
            if (g.perspectiveMode == PerspectiveMode.THREE_POINT) {
                vps.add(g.vp3X * w to g.vp3Y * h)
            }
            val lbl = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 22f }
            vps.forEachIndexed { idx, (vx, vy) ->
                for (r in 0 until 12) {
                    val ang = (2.0 * PI * r) / 12
                    canvas.drawLine(vx, vy, vx + cos(ang).toFloat() * w * 1.8f, vy + sin(ang).toFloat() * w * 1.8f, pp)
                }
                canvas.drawCircle(vx, vy, 10f, horizonPaint)
                canvas.drawText("VP${idx + 1}", vx + 14f, vy - 10f, lbl)
            }
        }

        if (g.symmetryMode != SymmetryMode.NONE) {
            val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E85670")
                alpha = 180
                strokeWidth = 2.2f
                pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
            }
            val cx = g.symmetryCenterX * w
            val cy = g.symmetryCenterY * h
            when (g.symmetryMode) {
                SymmetryMode.VERTICAL -> canvas.drawLine(cx, 0f, cx, h, sp)
                SymmetryMode.HORIZONTAL -> canvas.drawLine(0f, cy, w, cy, sp)
                SymmetryMode.FOUR_WAY -> {
                    canvas.drawLine(cx, 0f, cx, h, sp)
                    canvas.drawLine(0f, cy, w, cy, sp)
                }
                SymmetryMode.RADIAL -> {
                    val segs = g.radialSegments.coerceIn(3, 12)
                    for (k in 0 until segs) {
                        val a = (PI * k) / segs
                        canvas.drawLine(
                            cx - cos(a).toFloat() * w, cy - sin(a).toFloat() * w,
                            cx + cos(a).toFloat() * w, cy + sin(a).toFloat() * w, sp
                        )
                    }
                }
                SymmetryMode.NONE -> Unit
            }
        }

        if (g.rulerType != RulerType.NONE) {
            val rp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#7C6AF6")
                alpha = 195
                strokeWidth = 2.8f
                style = Paint.Style.STROKE
            }
            val rx = g.rulerX * w
            val ry = g.rulerY * h
            val rad = g.rulerRadius * min(w, h)
            when (g.rulerType) {
                RulerType.HORIZONTAL -> canvas.drawLine(0f, ry, w, ry, rp)
                RulerType.VERTICAL -> canvas.drawLine(rx, 0f, rx, h, rp)
                RulerType.STRAIGHT, RulerType.PARALLEL -> {
                    val ang = Math.toRadians(g.rulerAngleDeg.toDouble())
                    val ux = cos(ang).toFloat() * w
                    val uy = sin(ang).toFloat() * w
                    canvas.drawLine(rx - ux, ry - uy, rx + ux, ry + uy, rp)
                    if (g.rulerType == RulerType.PARALLEL) {
                        val nx = -sin(ang).toFloat() * 90f
                        val ny = cos(ang).toFloat() * 90f
                        canvas.drawLine(rx - ux + nx, ry - uy + ny, rx + ux + nx, ry + uy + ny, rp)
                        canvas.drawLine(rx - ux - nx, ry - uy - ny, rx + ux - nx, ry + uy - ny, rp)
                    }
                }
                RulerType.CIRCLE -> canvas.drawCircle(rx, ry, rad, rp)
                RulerType.ELLIPSE -> {
                    val r2 = rad * g.rulerEllipseRatio.coerceIn(0.2f, 1.5f)
                    canvas.drawOval(RectF(rx - rad, ry - r2, rx + rad, ry + r2), rp)
                }
                RulerType.CURVE -> {
                    val r2 = rad * 1.4f
                    canvas.drawArc(RectF(rx - r2, ry - r2, rx + r2, ry + r2), 200f, 140f, false, rp)
                }
                RulerType.NONE -> Unit
            }
        }

        if (g.showBleedGuides) {
            val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E85A5A")
                alpha = 140
                strokeWidth = 2f
                style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
            }
            val m = g.bleedMarginPx
            canvas.drawRect(m, m, w - m, h - m, bp)
        }
        if (g.showSafeArea) {
            val sfp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#3CC48A")
                alpha = 140
                strokeWidth = 2f
                style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
            }
            val m = g.safeMarginPx
            canvas.drawRect(m, m, w - m, h - m, sfp)
        }
        if (g.showPageNumber) {
            val np = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#555966")
                textSize = 26f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(pageNum.toString(), w * 0.5f, h - 20f, np)
        }
    }
}
