package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.engine.BrushEngine
import com.example.engine.CharacterGuideEngine
import com.example.engine.GuideEngine
import com.example.engine.RenderCompositor
import com.example.model.AppSettings
import com.example.model.BrushPreset
import com.example.model.CanvasPoint
import com.example.model.EraserMode
import com.example.model.EraserSettings
import com.example.model.ImportedFont
import com.example.model.MangaPage
import com.example.model.RulerType
import com.example.model.SelectionMode
import com.example.model.StudioProject
import com.example.model.ToolType
import com.example.viewmodel.StudioViewModel
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@Composable
fun DrawingCanvasView(
    project: StudioProject,
    page: MangaPage,
    layerBitmaps: Map<String, Bitmap>,
    allBrushes: List<BrushPreset>,
    importedFonts: List<ImportedFont>,
    activeBrush: BrushPreset,
    activeLayerId: String?,
    activeTool: ToolType,
    primaryColorArgb: Long,
    eraserSettings: EraserSettings,
    transparentColorMode: Boolean,
    selectionMode: SelectionMode,
    selectionRect: RectF?,
    selectionPathPoints: List<CanvasPoint>,
    zoomPercent: Float,
    rotationDeg: Float,
    flipH: Boolean,
    flipV: Boolean,
    pageLocked: Boolean,
    viewResetSignal: Int,
    canvasRevision: Int,
    settings: AppSettings,
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            StudioCanvasSurfaceView(ctx, viewModel)
        },
        update = { view ->
            view.syncState(
                project = project,
                page = page,
                layerBitmaps = layerBitmaps,
                allBrushes = allBrushes,
                importedFonts = importedFonts,
                activeBrush = activeBrush,
                activeLayerId = activeLayerId,
                activeTool = activeTool,
                primaryColorArgb = primaryColorArgb,
                eraserSettings = eraserSettings,
                transparentColorMode = transparentColorMode,
                selectionMode = selectionMode,
                selectionRect = selectionRect,
                selectionPathPoints = selectionPathPoints,
                zoomPercent = zoomPercent,
                rotationDeg = rotationDeg,
                flipH = flipH,
                flipV = flipV,
                pageLocked = pageLocked,
                viewResetSignal = viewResetSignal,
                revision = canvasRevision,
                settings = settings
            )
        }
    )
}

/**
 * Lag-free hardware-accelerated manga canvas view:
 * - Caches the full flattened scene (layers + blend modes + masks + panels + bubbles + text + guides)
 *   into an offscreen GPU-blitted Bitmap whenever [revision] changes.
 * - During active finger/stylus MOVE frames, onDraw() does 1 bitmap blit + ONLY the active stroke preview!
 * - Decimates sub-2px duplicate points while recording so long strokes stay ultra-fast & buttery smooth.
 * - Caches active panel & selection clip paths across frames.
 */
private class StudioCanvasSurfaceView(
    context: Context,
    private val viewModel: StudioViewModel
) : View(context) {

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
        isFocusable = true
        isFocusableInTouchMode = true
    }

    private var project: StudioProject? = null
    private var page: MangaPage? = null
    private var layerBitmaps: Map<String, Bitmap> = emptyMap()
    private var allBrushes: List<BrushPreset> = emptyList()
    private var importedFonts: List<ImportedFont> = emptyList()
    private var activeBrush: BrushPreset? = null
    private var activeLayerId: String? = null
    private var activeTool: ToolType = ToolType.PEN
    private var primaryColorArgb: Long = 0xFF14151CL
    private var eraserSettings: EraserSettings = EraserSettings()
    private var transparentColorMode: Boolean = false
    private var selectionMode: SelectionMode = SelectionMode.RECTANGLE
    private var selectionRect: RectF? = null
    private var selectionPathPoints: List<CanvasPoint> = emptyList()
    private var zoomScale: Float = 1f
    private var rotationDeg: Float = 0f
    private var flipH: Boolean = false
    private var flipV: Boolean = false
    private var pageLocked: Boolean = false
    private var lastViewResetSignal: Int = 0
    private var settings: AppSettings = AppSettings()

    // Cached offscreen scene bitmap (eliminates full-layer recompositing during live strokes!)
    private var cachedSceneBitmap: Bitmap? = null
    private var cachedSceneCanvas: Canvas? = null
    private var cachedRevision: Int = -1
    private var cachedPageId: String = ""
    private var sceneDirty: Boolean = true

    // Cached clip paths for the current stroke
    private var strokePanelClip: Path? = null
    private var strokeSelClip: Path? = null

    // Panning & viewport transform
    private var panX: Float = 0f
    private var panY: Float = 0f
    private val canvasToView = Matrix()
    private val viewToCanvas = Matrix()
    private val mapPointBuf = FloatArray(2)

    // Active stroke / gesture state
    private val activeStroke = mutableListOf<CanvasPoint>()
    private var isStylusEraser = false
    private var isMultiTouch = false
    private var prevSpan = 1f
    private var prevAngle = 0f
    private var prevFocusX = 0f
    private var prevFocusY = 0f
    private var multiTouchStartMs = 0L
    private var maxPointersInGesture = 0
    private var multiTouchMoved = false

    // Selection / Gradient / Drag state
    private var dragStartCanvas: CanvasPoint? = null
    private var dragCurCanvas: CanvasPoint? = null
    private var draggingObjectId: String? = null
    private var draggingIsBubble: Boolean = false
    private var dragObjOriginX = 0f
    private var dragObjOriginY = 0f

    // Live Character Guide interactive transform state (120fps finger move & pinch-resize)
    private var isEditingCharGuide = false
    private var charDragMode = 0 // 0=none, 1=move, 2=corner resize/rotate
    private var liveCharCx = 0.5f
    private var liveCharCy = 0.44f
    private var liveCharScale = 0.44f
    private var liveCharRot = 0f
    private var charDragStartX = 0f
    private var charDragStartY = 0f
    private var charOriginCx = 0.5f
    private var charOriginCy = 0.44f
    private var charOriginDist = 1f
    private var charOriginScale = 0.44f
    private var charOriginAngle = 0f
    private var charOriginRot = 0f

    // Active hovered stroke for live Instant Erase preview before finger release
    private var hoveredInstantErasePts: List<CanvasPoint>? = null
    private val previewStrokePath = Path()
    private var lastTotalScale = 1f

    // 2-finger 2.5-second hold to move/resize/rotate active construction tools ONLY
    private val toolHoldDurationMs = 2500L
    private val viewDensity = context.resources.displayMetrics.density
    private val holdMoveSlopPx = 22f * viewDensity
    private val holdHandler = Handler(Looper.getMainLooper())
    private var toolHoldPending = false
    private var toolHoldStartMs = 0L
    private var toolHoldProgress = 0f
    private var toolHoldOriginFx = 0f
    private var toolHoldOriginFy = 0f
    private var toolHoldOriginSpan = 0f
    private var isToolTransformMode = false
    private var toolTransformTarget = 0 // 0=none, 1=ruler, 2=characterGuide
    private var toolTransformDidChange = false
    private var liveRulerX = 0.5f
    private var liveRulerY = 0.5f
    private var liveRulerRadius = 0.25f
    private var liveRulerAngleDeg = 0f
    private var liveRulerEllipseRatio = 0.65f

    private val toolHoldTickRunnable = object : Runnable {
        override fun run() {
            if (!toolHoldPending) return
            val elapsed = SystemClock.uptimeMillis() - toolHoldStartMs
            toolHoldProgress = (elapsed.toFloat() / toolHoldDurationMs.toFloat()).coerceIn(0f, 1f)
            if (elapsed >= toolHoldDurationMs) {
                activateToolTransformMode()
            } else {
                invalidate()
                holdHandler.postDelayed(this, 16L)
            }
        }
    }

    // Reusable paints
    private val bgPaint = Paint().apply { color = Color.parseColor("#0D0E13") }
    private val blitPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val shadowPaint = Paint().apply { color = Color.argb(115, 0, 0, 0) }
    private val antsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.6f
        color = Color.parseColor("#7C6AF6")
        pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
    }
    private val gradPreviewPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.parseColor("#2EC5E6")
    }
    // High-contrast dual-ring eraser cursor (visible on both white & dark canvases!)
    private val eraserCursorFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(38, 255, 86, 112)
    }
    private val eraserCursorOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        color = Color.parseColor("#1A1D26")
    }
    private val eraserCursorInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f
        color = Color.parseColor("#FFFFFF")
    }
    private val instantCursorFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(34, 46, 197, 230)
    }
    private val instantTargetGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.argb(105, 255, 77, 109)
    }
    private val instantTargetCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.parseColor("#FF4D6D")
    }
    private val eraserTrailPreviewPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.argb(150, 255, 255, 255)
    }
    private val eraserTrailOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.argb(110, 255, 77, 109)
    }
    private val liveToolGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.argb(95, 46, 197, 230)
    }
    private val liveToolCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#2EC5E6")
    }
    private val liveToolHandleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(220, 46, 197, 230)
    }
    private val hudPillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(222, 19, 22, 32)
    }
    private val hudPillBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * viewDensity
        color = Color.argb(190, 46, 197, 230)
    }
    private val hudRingTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f * viewDensity
        color = Color.argb(90, 255, 255, 255)
    }
    private val hudRingFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 5f * viewDensity
        color = Color.parseColor("#2EC5E6")
    }
    private val hudTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 12.5f * viewDensity
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val hudSubTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#B5EBF8")
        textSize = 11f * viewDensity
        textAlign = Paint.Align.CENTER
    }
    private val tempRect = RectF()
    private val tempLassoPath = Path()
    private val hudRect = RectF()

    fun syncState(
        project: StudioProject,
        page: MangaPage,
        layerBitmaps: Map<String, Bitmap>,
        allBrushes: List<BrushPreset>,
        importedFonts: List<ImportedFont>,
        activeBrush: BrushPreset,
        activeLayerId: String?,
        activeTool: ToolType,
        primaryColorArgb: Long,
        eraserSettings: EraserSettings,
        transparentColorMode: Boolean,
        selectionMode: SelectionMode,
        selectionRect: RectF?,
        selectionPathPoints: List<CanvasPoint>,
        zoomPercent: Float,
        rotationDeg: Float,
        flipH: Boolean,
        flipV: Boolean,
        pageLocked: Boolean,
        viewResetSignal: Int,
        revision: Int,
        settings: AppSettings
    ) {
        this.project = project
        this.page = page
        this.layerBitmaps = layerBitmaps
        this.allBrushes = allBrushes
        this.importedFonts = importedFonts
        this.activeBrush = activeBrush
        this.activeLayerId = activeLayerId
        this.activeTool = activeTool
        this.primaryColorArgb = primaryColorArgb
        this.eraserSettings = eraserSettings
        this.transparentColorMode = transparentColorMode
        this.selectionMode = selectionMode
        this.selectionRect = selectionRect
        this.selectionPathPoints = selectionPathPoints
        this.pageLocked = pageLocked
        if (viewResetSignal != lastViewResetSignal) {
            lastViewResetSignal = viewResetSignal
            panX = 0f
            panY = 0f
            zoomScale = (zoomPercent / 100f).coerceIn(0.15f, 12f)
            this.rotationDeg = rotationDeg
        } else if (!isMultiTouch) {
            this.zoomScale = (zoomPercent / 100f).coerceIn(0.15f, 12f)
            this.rotationDeg = rotationDeg
        }
        this.flipH = flipH
        this.flipV = flipV
        this.settings = settings

        if (revision != cachedRevision || page.id != cachedPageId) {
            cachedRevision = revision
            cachedPageId = page.id
            sceneDirty = true
        }
        if (!isEditingCharGuide) {
            val cg = project.characterGuide
            liveCharCx = cg.centerX
            liveCharCy = cg.centerY
            liveCharScale = cg.scale
            liveCharRot = cg.rotationDeg
        }
        invalidate()
    }

    private fun rebuildSceneCacheIfNeeded(p: StudioProject, pg: MangaPage) {
        val cur = cachedSceneBitmap
        if (!sceneDirty && cur != null && !cur.isRecycled && cur.width == p.widthPx && cur.height == p.heightPx) {
            return
        }
        val targetBmp = if (cur != null && !cur.isRecycled && cur.width == p.widthPx && cur.height == p.heightPx) {
            cur.eraseColor(Color.TRANSPARENT)
            cur
        } else {
            cur?.let { if (!it.isRecycled) it.recycle() }
            Bitmap.createBitmap(p.widthPx, p.heightPx, Bitmap.Config.ARGB_8888).also {
                cachedSceneBitmap = it
                cachedSceneCanvas = Canvas(it)
            }
        }
        val targetCanvas = cachedSceneCanvas ?: Canvas(targetBmp).also { cachedSceneCanvas = it }
        val hideRulerForLiveDrag = isToolTransformMode && toolTransformTarget == 1
        val hideCharForLiveDrag = isToolTransformMode && toolTransformTarget == 2
        RenderCompositor.renderPage(
            context = context,
            target = targetCanvas,
            width = p.widthPx,
            height = p.heightPx,
            page = pg,
            layerBitmaps = layerBitmaps,
            allBrushes = allBrushes,
            importedFonts = importedFonts,
            guides = if (hideRulerForLiveDrag) p.guides.copy(rulerType = RulerType.NONE) else p.guides,
            characterGuide = if (hideCharForLiveDrag) p.characterGuide.copy(enabled = false) else p.characterGuide,
            includeGuides = true,
            includeTransparencyGrid = true,
            transparentBgForExport = false,
            activePanelId = pg.activePanelId,
            useScratchPool = true
        )
        sceneDirty = false
    }

    private fun hasHoldMovableTool(p: StudioProject): Boolean {
        val hasRuler = p.guides.rulerType != RulerType.NONE
        val hasCharGuide = p.characterGuide.enabled && !p.characterGuide.locked
        return hasRuler || hasCharGuide
    }

    private fun cancelToolHold() {
        toolHoldPending = false
        toolHoldProgress = 0f
        holdHandler.removeCallbacks(toolHoldTickRunnable)
    }

    private fun activateToolTransformMode() {
        val p = project ?: return
        toolHoldPending = false
        toolHoldProgress = 1f
        isToolTransformMode = true
        toolTransformDidChange = false
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        if (p.guides.rulerType != RulerType.NONE) {
            toolTransformTarget = 1
            liveRulerX = p.guides.rulerX
            liveRulerY = p.guides.rulerY
            liveRulerRadius = p.guides.rulerRadius
            liveRulerAngleDeg = p.guides.rulerAngleDeg
            liveRulerEllipseRatio = p.guides.rulerEllipseRatio
            sceneDirty = true
        } else if (p.characterGuide.enabled && !p.characterGuide.locked) {
            toolTransformTarget = 2
            liveCharCx = p.characterGuide.centerX
            liveCharCy = p.characterGuide.centerY
            liveCharScale = p.characterGuide.scale
            liveCharRot = p.characterGuide.rotationDeg
            isEditingCharGuide = true
            sceneDirty = true
        } else {
            isToolTransformMode = false
            toolTransformTarget = 0
        }
        invalidate()
    }

    private fun clampPan(p: StudioProject) {
        val vw = width.toFloat()
        val vh = height.toFloat()
        if (vw <= 1f || vh <= 1f) return
        val fitScale = min(vw / p.widthPx.toFloat(), vh / p.heightPx.toFloat()) * 0.90f
        val s = fitScale * zoomScale
        val rad = Math.toRadians(rotationDeg.toDouble())
        val ca = abs(cos(rad)).toFloat()
        val sa = abs(sin(rad)).toFloat()
        val hw = p.widthPx * 0.5f * s
        val hh = p.heightPx * 0.5f * s
        val extX = hw * ca + hh * sa
        val extY = hw * sa + hh * ca
        // Keep the entire page inside the touchable viewport when zoomed out,
        // and prevent pulling the page past 85% off-screen when zoomed in.
        val boundX = if (extX <= vw * 0.5f) (vw * 0.5f - extX) else (extX - vw * 0.15f)
        val boundY = if (extY <= vh * 0.5f) (vh * 0.5f - extY) else (extY - vh * 0.15f)
        panX = panX.coerceIn(-boundX, boundX)
        panY = panY.coerceIn(-boundY, boundY)
    }

    private fun buildCanvasMatrix(p: StudioProject, outMatrix: Matrix, px: Float, py: Float) {
        val vw = width.toFloat().coerceAtLeast(1f)
        val vh = height.toFloat().coerceAtLeast(1f)
        val fitScale = min(vw / p.widthPx.toFloat(), vh / p.heightPx.toFloat()) * 0.90f
        val totalScale = fitScale * zoomScale
        lastTotalScale = totalScale.coerceAtLeast(0.05f)

        outMatrix.reset()
        outMatrix.postTranslate(-p.widthPx * 0.5f, -p.heightPx * 0.5f)
        outMatrix.postScale(totalScale * if (flipH) -1f else 1f, totalScale * if (flipV) -1f else 1f)
        outMatrix.postRotate(rotationDeg)
        outMatrix.postTranslate(vw * 0.5f + px, vh * 0.5f + py)
    }

    private fun updateMatrices() {
        val p = project ?: return
        clampPan(p)
        buildCanvasMatrix(p, canvasToView, panX, panY)
        canvasToView.invert(viewToCanvas)
    }

    private fun toCanvasPoint(vx: Float, vy: Float, pressure: Float, tilt: Float = 0f, orient: Float = 0f): CanvasPoint {
        mapPointBuf[0] = vx
        mapPointBuf[1] = vy
        viewToCanvas.mapPoints(mapPointBuf)
        return CanvasPoint(mapPointBuf[0], mapPointBuf[1], pressure.coerceIn(0.08f, 1.35f), tilt, orient, System.currentTimeMillis())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val p = project ?: return
        val pg = page ?: return
        updateMatrices()
        rebuildSceneCacheIfNeeded(p, pg)

        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        canvas.save()
        canvas.concat(canvasToView)

        // Sheet drop shadow
        canvas.drawRect(10f, 14f, p.widthPx + 10f, p.heightPx + 14f, shadowPaint)

        // Single blazing-fast cached scene blit!
        cachedSceneBitmap?.let { bmp ->
            if (!bmp.isRecycled) canvas.drawBitmap(bmp, 0f, 0f, blitPaint)
        }

        // ONLY draw the active live stroke on top (no layer re-compositing!)
        if (activeStroke.isNotEmpty() && !isMultiTouch) {
            val brush = activeBrush
            val isErase = isStylusEraser || activeTool == ToolType.ERASER || transparentColorMode
            val sp = if (strokePanelClip != null) canvas.save().also { canvas.clipPath(strokePanelClip!!) } else -1
            val ss = if (strokeSelClip != null) canvas.save().also { canvas.clipPath(strokeSelClip!!) } else -1
            if (!isErase && brush != null) {
                val mirrored = GuideEngine.expandSymmetry(activeStroke, p.guides, p.widthPx.toFloat(), p.heightPx.toFloat())
                mirrored.forEach { pts ->
                    BrushEngine.renderStroke(
                        canvas = canvas,
                        rawPoints = pts,
                        brush = brush,
                        colorArgb = primaryColorArgb,
                        overrideSizePx = brush.sizePx,
                        overrideOpacity = brush.opacity,
                        pressureMultiplier = settings.pressureSensitivity
                    )
                }
            } else if (isErase) {
                val last = activeStroke.last()
                val uiPx = (1f / lastTotalScale).coerceIn(0.35f, 3.5f)
                if (!transparentColorMode && eraserSettings.mode == EraserMode.INSTANT_STROKE) {
                    // Highlight the EXACT stroke that will be deleted before lifting your finger!
                    hoveredInstantErasePts?.let { targetPts ->
                        if (targetPts.isNotEmpty()) {
                            val glowW = max(12f * uiPx, eraserSettings.sizePx * 0.65f)
                            val coreW = max(4f * uiPx, eraserSettings.sizePx * 0.22f)
                            instantTargetGlowPaint.strokeWidth = glowW
                            instantTargetCorePaint.strokeWidth = coreW
                            if (targetPts.size == 1) {
                                canvas.drawCircle(targetPts[0].x, targetPts[0].y, glowW * 0.5f, instantTargetGlowPaint)
                                canvas.drawCircle(targetPts[0].x, targetPts[0].y, coreW * 0.5f, instantTargetCorePaint)
                            } else {
                                previewStrokePath.reset()
                                previewStrokePath.moveTo(targetPts[0].x, targetPts[0].y)
                                for (i in 1 until targetPts.size) previewStrokePath.lineTo(targetPts[i].x, targetPts[i].y)
                                canvas.drawPath(previewStrokePath, instantTargetGlowPaint)
                                canvas.drawPath(previewStrokePath, instantTargetCorePaint)
                            }
                        }
                    }
                    // High-contrast dual-ring tap target crosshair
                    val r = max(14f, eraserSettings.sizePx * 0.55f)
                    eraserCursorOuterPaint.strokeWidth = 3.6f * uiPx
                    eraserCursorInnerPaint.strokeWidth = 1.8f * uiPx
                    canvas.drawCircle(last.x, last.y, r, instantCursorFillPaint)
                    canvas.drawCircle(last.x, last.y, r, eraserCursorOuterPaint)
                    canvas.drawCircle(last.x, last.y, r, eraserCursorInnerPaint)
                    val ch = r * 0.45f
                    canvas.drawLine(last.x - ch, last.y, last.x + ch, last.y, eraserCursorOuterPaint)
                    canvas.drawLine(last.x, last.y - ch, last.x, last.y + ch, eraserCursorOuterPaint)
                    canvas.drawLine(last.x - ch, last.y, last.x + ch, last.y, eraserCursorInnerPaint)
                    canvas.drawLine(last.x, last.y - ch, last.x, last.y + ch, eraserCursorInnerPaint)
                } else {
                    // Live translucent erase trail preview matching the active eraser's size & shape!
                    val isSquare = !transparentColorMode && eraserSettings.mode == EraserMode.HARD_PIXEL
                    val sz = when {
                        transparentColorMode -> (activeBrush?.sizePx ?: eraserSettings.sizePx)
                        eraserSettings.mode == EraserMode.PRECISION -> min(eraserSettings.sizePx, 10f).coerceAtLeast(1f)
                        else -> max(2f, eraserSettings.sizePx)
                    }
                    val cap = if (isSquare) Paint.Cap.SQUARE else Paint.Cap.ROUND
                    val join = if (isSquare) Paint.Join.MITER else Paint.Join.ROUND
                    eraserTrailPreviewPaint.strokeWidth = sz
                    eraserTrailPreviewPaint.strokeCap = cap
                    eraserTrailPreviewPaint.strokeJoin = join
                    eraserTrailOutlinePaint.strokeWidth = sz + 2.5f * uiPx
                    eraserTrailOutlinePaint.strokeCap = cap
                    eraserTrailOutlinePaint.strokeJoin = join
                    if (activeStroke.size >= 2) {
                        previewStrokePath.reset()
                        previewStrokePath.moveTo(activeStroke[0].x, activeStroke[0].y)
                        for (i in 1 until activeStroke.size - 1) {
                            val mx = (activeStroke[i].x + activeStroke[i + 1].x) * 0.5f
                            val my = (activeStroke[i].y + activeStroke[i + 1].y) * 0.5f
                            previewStrokePath.quadTo(activeStroke[i].x, activeStroke[i].y, mx, my)
                        }
                        previewStrokePath.lineTo(last.x, last.y)
                        canvas.drawPath(previewStrokePath, eraserTrailOutlinePaint)
                        canvas.drawPath(previewStrokePath, eraserTrailPreviewPaint)
                    }
                    // High-contrast dual-ring eraser cursor (clearly visible on white AND dark backgrounds)
                    val r = max(4f, sz * 0.5f)
                    eraserCursorOuterPaint.strokeWidth = 3.4f * uiPx
                    eraserCursorInnerPaint.strokeWidth = 1.8f * uiPx
                    canvas.drawCircle(last.x, last.y, r, eraserCursorFillPaint)
                    canvas.drawCircle(last.x, last.y, r, eraserCursorOuterPaint)
                    canvas.drawCircle(last.x, last.y, r, eraserCursorInnerPaint)
                }
            }
            if (ss >= 0) canvas.restoreToCount(ss)
            if (sp >= 0) canvas.restoreToCount(sp)
        }

        // Selection marching ants overlay
        selectionRect?.let { r ->
            if (selectionMode == SelectionMode.ELLIPSE) canvas.drawOval(r, antsPaint)
            else canvas.drawRect(r, antsPaint)
        }
        if (selectionPathPoints.size >= 2) {
            tempLassoPath.reset()
            tempLassoPath.moveTo(selectionPathPoints[0].x, selectionPathPoints[0].y)
            for (i in 1 until selectionPathPoints.size) {
                tempLassoPath.lineTo(selectionPathPoints[i].x, selectionPathPoints[i].y)
            }
            tempLassoPath.close()
            canvas.drawPath(tempLassoPath, antsPaint)
        }

        if (activeTool == ToolType.GRADIENT && dragStartCanvas != null && dragCurCanvas != null) {
            canvas.drawLine(dragStartCanvas!!.x, dragStartCanvas!!.y, dragCurCanvas!!.x, dragCurCanvas!!.y, gradPreviewPaint)
            canvas.drawCircle(dragStartCanvas!!.x, dragStartCanvas!!.y, 10f, gradPreviewPaint)
            canvas.drawCircle(dragCurCanvas!!.x, dragCurCanvas!!.y, 10f, gradPreviewPaint)
        }

        if (activeTool == ToolType.SELECT && dragStartCanvas != null && dragCurCanvas != null &&
            (selectionMode == SelectionMode.RECTANGLE || selectionMode == SelectionMode.ELLIPSE)
        ) {
            tempRect.set(
                min(dragStartCanvas!!.x, dragCurCanvas!!.x),
                min(dragStartCanvas!!.y, dragCurCanvas!!.y),
                max(dragStartCanvas!!.x, dragCurCanvas!!.x),
                max(dragStartCanvas!!.y, dragCurCanvas!!.y)
            )
            if (selectionMode == SelectionMode.ELLIPSE) canvas.drawOval(tempRect, antsPaint)
            else canvas.drawRect(tempRect, antsPaint)
        }

        // Live interactive Character Construction Guide overlay when in Move & Resize mode
        // or during 2-finger 2.5s hold transform mode
        val cg = p.characterGuide
        val drawLiveChar = (cg.enabled && cg.editModeOnCanvas) ||
            (isToolTransformMode && toolTransformTarget == 2)
        if (drawLiveChar) {
            val liveCfg = cg.copy(
                centerX = liveCharCx,
                centerY = liveCharCy,
                scale = liveCharScale,
                rotationDeg = liveCharRot
            )
            CharacterGuideEngine.drawCharacterGuide(
                canvas = canvas,
                canvasW = p.widthPx.toFloat(),
                canvasH = p.heightPx.toFloat(),
                cfg = liveCfg,
                showEditHandles = true
            )
        }

        // Live glowing Ruler overlay during 2-finger 2.5s hold transform mode
        if (isToolTransformMode && toolTransformTarget == 1 && p.guides.rulerType != RulerType.NONE) {
            drawLiveRulerOverlay(canvas, p.widthPx.toFloat(), p.heightPx.toFloat(), p.guides.rulerType)
        }

        canvas.restore()

        // Crisp screen-space HUD overlays (unaffected by canvas zoom/rotation)
        if (toolHoldPending && toolHoldProgress > 0.08f) {
            drawToolHoldProgressHud(canvas, p)
        } else if (isToolTransformMode) {
            drawActiveToolTransformHud(canvas, p)
        }
    }

    private fun drawLiveRulerOverlay(canvas: Canvas, w: Float, h: Float, rulerType: RulerType) {
        val uiPx = (1f / lastTotalScale).coerceIn(0.35f, 3.5f)
        liveToolGlowPaint.strokeWidth = 10f * uiPx
        liveToolCorePaint.strokeWidth = 3.5f * uiPx

        val rx = liveRulerX * w
        val ry = liveRulerY * h
        val rad = liveRulerRadius * min(w, h)

        when (rulerType) {
            RulerType.HORIZONTAL -> {
                canvas.drawLine(0f, ry, w, ry, liveToolGlowPaint)
                canvas.drawLine(0f, ry, w, ry, liveToolCorePaint)
            }
            RulerType.VERTICAL -> {
                canvas.drawLine(rx, 0f, rx, h, liveToolGlowPaint)
                canvas.drawLine(rx, 0f, rx, h, liveToolCorePaint)
            }
            RulerType.STRAIGHT, RulerType.PARALLEL -> {
                val ang = Math.toRadians(liveRulerAngleDeg.toDouble())
                val ux = cos(ang).toFloat() * w
                val uy = sin(ang).toFloat() * w
                canvas.drawLine(rx - ux, ry - uy, rx + ux, ry + uy, liveToolGlowPaint)
                canvas.drawLine(rx - ux, ry - uy, rx + ux, ry + uy, liveToolCorePaint)
                if (rulerType == RulerType.PARALLEL) {
                    val nx = -sin(ang).toFloat() * 90f
                    val ny = cos(ang).toFloat() * 90f
                    canvas.drawLine(rx - ux + nx, ry - uy + ny, rx + ux + nx, ry + uy + ny, liveToolCorePaint)
                    canvas.drawLine(rx - ux - nx, ry - uy - ny, rx + ux - nx, ry + uy - ny, liveToolCorePaint)
                }
            }
            RulerType.CIRCLE -> {
                canvas.drawCircle(rx, ry, rad, liveToolGlowPaint)
                canvas.drawCircle(rx, ry, rad, liveToolCorePaint)
            }
            RulerType.ELLIPSE -> {
                val r2 = rad * liveRulerEllipseRatio.coerceIn(0.2f, 1.5f)
                tempRect.set(rx - rad, ry - r2, rx + rad, ry + r2)
                canvas.drawOval(tempRect, liveToolGlowPaint)
                canvas.drawOval(tempRect, liveToolCorePaint)
            }
            RulerType.CURVE -> {
                val r2 = rad * 1.4f
                tempRect.set(rx - r2, ry - r2, rx + r2, ry + r2)
                canvas.drawArc(tempRect, 200f, 140f, false, liveToolGlowPaint)
                canvas.drawArc(tempRect, 200f, 140f, false, liveToolCorePaint)
            }
            RulerType.NONE -> Unit
        }
        // Center anchor handle crosshair
        val hr = 11f * uiPx
        canvas.drawCircle(rx, ry, hr, liveToolHandleFill)
        canvas.drawCircle(rx, ry, hr * 1.4f, liveToolCorePaint)
    }

    private fun drawToolHoldProgressHud(canvas: Canvas, p: StudioProject) {
        val labelName = if (p.guides.rulerType != RulerType.NONE) p.guides.rulerType.label else "Face Guide"
        val remainSec = max(0f, ((1f - toolHoldProgress) * toolHoldDurationMs) / 1000f)
        val cx = toolHoldOriginFx.coerceIn(80f * viewDensity, width - 80f * viewDensity)
        val cy = (toolHoldOriginFy - 58f * viewDensity).coerceIn(58f * viewDensity, height - 80f * viewDensity)
        val ringR = 26f * viewDensity
        hudRect.set(cx - ringR, cy - ringR, cx + ringR, cy + ringR)
        canvas.drawCircle(cx, cy, ringR + 6f * viewDensity, hudPillBgPaint)
        canvas.drawCircle(cx, cy, ringR, hudRingTrackPaint)
        canvas.drawArc(hudRect, -90f, 360f * toolHoldProgress, false, hudRingFillPaint)
        canvas.drawText(String.format(Locale.US, "%.1fs", remainSec), cx, cy + 4.5f * viewDensity, hudTextPaint)

        val pillText = "Hold to move $labelName"
        val tw = hudSubTextPaint.measureText(pillText) + 28f * viewDensity
        val py = cy + ringR + 14f * viewDensity
        hudRect.set(cx - tw * 0.5f, py, cx + tw * 0.5f, py + 26f * viewDensity)
        canvas.drawRoundRect(hudRect, 13f * viewDensity, 13f * viewDensity, hudPillBgPaint)
        canvas.drawRoundRect(hudRect, 13f * viewDensity, 13f * viewDensity, hudPillBorderPaint)
        canvas.drawText(pillText, cx, py + 17f * viewDensity, hudSubTextPaint)
    }

    private fun drawActiveToolTransformHud(canvas: Canvas, p: StudioProject) {
        val label = if (toolTransformTarget == 1) {
            val rt = p.guides.rulerType
            val detail = when (rt) {
                RulerType.STRAIGHT, RulerType.PARALLEL -> " · ${liveRulerAngleDeg.toInt()}°"
                RulerType.CIRCLE, RulerType.ELLIPSE, RulerType.CURVE -> " · R ${(liveRulerRadius * 100).toInt()}%"
                else -> ""
            }
            "Moving ${rt.label}$detail — Drag · Pinch · Rotate"
        } else {
            "Moving Face Guide — Drag · Pinch · Rotate"
        }
        val tw = hudTextPaint.measureText(label) + 36f * viewDensity
        val cx = width * 0.5f
        val topY = 18f * viewDensity
        hudRect.set(cx - tw * 0.5f, topY, cx + tw * 0.5f, topY + 34f * viewDensity)
        canvas.drawRoundRect(hudRect, 17f * viewDensity, 17f * viewDensity, hudPillBgPaint)
        canvas.drawRoundRect(hudRect, 17f * viewDensity, 17f * viewDensity, hudPillBorderPaint)
        canvas.drawText(label, cx, topY + 21.5f * viewDensity, hudTextPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val p = project ?: return false
        val pg = page ?: return false
        updateMatrices()

        val cg = p.characterGuide
        val editingChar = cg.enabled && cg.editModeOnCanvas && !cg.locked

        if (event.pointerCount >= 2) {
            if (!isMultiTouch) {
                isMultiTouch = true
                activeStroke.clear()
                hoveredInstantErasePts = null
                strokePanelClip = null
                strokeSelClip = null
                dragStartCanvas = null
                dragCurCanvas = null
                draggingObjectId = null
                charDragMode = 0
                if (editingChar) isEditingCharGuide = true
                multiTouchStartMs = System.currentTimeMillis()
                multiTouchMoved = false
                prevFocusX = (event.getX(0) + event.getX(1)) * 0.5f
                prevFocusY = (event.getY(0) + event.getY(1)) * 0.5f
                prevSpan = max(10f, hypot(event.getX(1) - event.getX(0), event.getY(1) - event.getY(0)))
                prevAngle = Math.toDegrees(atan2((event.getY(1) - event.getY(0)).toDouble(), (event.getX(1) - event.getX(0)).toDouble())).toFloat()

                // Start 2.5s hold ONLY when a movable construction tool is active (ruler/circle/ellipse/curve/face guide)
                if (!editingChar && event.pointerCount == 2 && hasHoldMovableTool(p)) {
                    toolHoldPending = true
                    toolHoldStartMs = SystemClock.uptimeMillis()
                    toolHoldProgress = 0f
                    toolHoldOriginFx = prevFocusX
                    toolHoldOriginFy = prevFocusY
                    toolHoldOriginSpan = prevSpan
                    holdHandler.removeCallbacks(toolHoldTickRunnable)
                    holdHandler.post(toolHoldTickRunnable)
                }
            }
            if (event.pointerCount > 2 && toolHoldPending) {
                cancelToolHold()
            }
            maxPointersInGesture = max(maxPointersInGesture, event.pointerCount)

            if (event.actionMasked == MotionEvent.ACTION_MOVE && event.pointerCount >= 2) {
                val fx = (event.getX(0) + event.getX(1)) * 0.5f
                val fy = (event.getY(0) + event.getY(1)) * 0.5f
                val span = max(10f, hypot(event.getX(1) - event.getX(0), event.getY(1) - event.getY(0)))
                val angle = Math.toDegrees(atan2((event.getY(1) - event.getY(0)).toDouble(), (event.getX(1) - event.getX(0)).toDouble())).toFloat()

                if (toolHoldPending) {
                    val movedFromHold = hypot(fx - toolHoldOriginFx, fy - toolHoldOriginFy) > holdMoveSlopPx ||
                        abs(span - toolHoldOriginSpan) > holdMoveSlopPx
                    if (movedFromHold) {
                        cancelToolHold()
                    } else {
                        // Stay steady while charging the 2.5s hold ring (don't drift the canvas!)
                        prevFocusX = fx; prevFocusY = fy; prevSpan = span; prevAngle = angle
                        invalidate()
                        return true
                    }
                }

                if (hypot(fx - prevFocusX, fy - prevFocusY) > 4f || abs(span - prevSpan) > 4f) {
                    multiTouchMoved = true
                }

                if (isToolTransformMode) {
                    // 2.5s hold unlocked! Drag, pinch, and rotate the active construction tool itself.
                    toolTransformDidChange = true
                    val prevCanvas = toCanvasPoint(prevFocusX, prevFocusY, 1f)
                    val curCanvas = toCanvasPoint(fx, fy, 1f)
                    var dAngle = angle - prevAngle
                    while (dAngle > 180f) dAngle -= 360f
                    while (dAngle < -180f) dAngle += 360f
                    if (toolTransformTarget == 1) {
                        liveRulerX = (liveRulerX + (curCanvas.x - prevCanvas.x) / p.widthPx.toFloat()).coerceIn(0.02f, 0.98f)
                        liveRulerY = (liveRulerY + (curCanvas.y - prevCanvas.y) / p.heightPx.toFloat()).coerceIn(0.02f, 0.98f)
                        liveRulerRadius = (liveRulerRadius * (span / prevSpan)).coerceIn(0.06f, 0.65f)
                        if (abs(dAngle) < 35f) {
                            var nextAng = liveRulerAngleDeg + dAngle
                            while (nextAng > 90f) nextAng -= 180f
                            while (nextAng < -90f) nextAng += 180f
                            liveRulerAngleDeg = nextAng
                        }
                    } else if (toolTransformTarget == 2) {
                        liveCharCx = (liveCharCx + (curCanvas.x - prevCanvas.x) / p.widthPx.toFloat()).coerceIn(0.05f, 0.95f)
                        liveCharCy = (liveCharCy + (curCanvas.y - prevCanvas.y) / p.heightPx.toFloat()).coerceIn(0.05f, 0.95f)
                        liveCharScale = (liveCharScale * (span / prevSpan)).coerceIn(0.14f, 1.25f)
                        if (abs(dAngle) < 35f) liveCharRot += dAngle
                    }
                } else if (editingChar) {
                    // Pinch with 2 fingers directly moves, resizes, and rotates the Character Guide!
                    val prevCanvas = toCanvasPoint(prevFocusX, prevFocusY, 1f)
                    val curCanvas = toCanvasPoint(fx, fy, 1f)
                    liveCharCx = (liveCharCx + (curCanvas.x - prevCanvas.x) / p.widthPx.toFloat()).coerceIn(0.05f, 0.95f)
                    liveCharCy = (liveCharCy + (curCanvas.y - prevCanvas.y) / p.heightPx.toFloat()).coerceIn(0.05f, 0.95f)
                    liveCharScale = (liveCharScale * (span / prevSpan)).coerceIn(0.14f, 1.25f)
                    val dAngle = angle - prevAngle
                    if (abs(dAngle) < 35f) {
                        liveCharRot += dAngle
                    }
                } else if (!pageLocked) {
                    // 1) Remember the exact canvas coordinate under the previous pinch midpoint
                    mapPointBuf[0] = prevFocusX
                    mapPointBuf[1] = prevFocusY
                    viewToCanvas.mapPoints(mapPointBuf)
                    val anchorCanvasX = mapPointBuf[0]
                    val anchorCanvasY = mapPointBuf[1]

                    // 2) Update local zoom & rotation immediately (zero Compose recomposition lag!)
                    zoomScale = (zoomScale * (span / prevSpan)).coerceIn(0.15f, 12f)
                    val dAngle = angle - prevAngle
                    if (abs(dAngle) < 35f) {
                        rotationDeg += dAngle
                    }

                    // 3) Solve panX/panY so that anchored canvas point stays pinned under the new finger midpoint
                    buildCanvasMatrix(p, canvasToView, 0f, 0f)
                    mapPointBuf[0] = anchorCanvasX
                    mapPointBuf[1] = anchorCanvasY
                    canvasToView.mapPoints(mapPointBuf)
                    panX = fx - mapPointBuf[0]
                    panY = fy - mapPointBuf[1]
                    clampPan(p)
                }
                prevFocusX = fx; prevFocusY = fy; prevSpan = span; prevAngle = angle
                invalidate()
            } else if (event.actionMasked == MotionEvent.ACTION_POINTER_UP && event.pointerCount == 2) {
                if (toolHoldPending) cancelToolHold()
                val remainingIdx = if (event.actionIndex == 0) 1 else 0
                prevFocusX = event.getX(remainingIdx)
                prevFocusY = event.getY(remainingIdx)
            }
            return true
        }

        if (isMultiTouch) {
            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                if (toolHoldPending) cancelToolHold()
                val elapsed = System.currentTimeMillis() - multiTouchStartMs
                if (isToolTransformMode) {
                    if (toolTransformTarget == 1 && toolTransformDidChange) {
                        val rx = liveRulerX
                        val ry = liveRulerY
                        val rad = liveRulerRadius
                        val ang = liveRulerAngleDeg
                        viewModel.updateGuides {
                            it.copy(rulerX = rx, rulerY = ry, rulerRadius = rad, rulerAngleDeg = ang)
                        }
                    } else if (toolTransformTarget == 2 && toolTransformDidChange) {
                        viewModel.setCharacterGuideTransform(liveCharCx, liveCharCy, liveCharScale, liveCharRot)
                    }
                    isToolTransformMode = false
                    toolTransformTarget = 0
                    toolTransformDidChange = false
                    isEditingCharGuide = false
                    sceneDirty = true
                } else {
                    if (!multiTouchMoved && elapsed < 260L) {
                        if (maxPointersInGesture == 2 && settings.twoFingerTapUndo) viewModel.undo()
                        else if (maxPointersInGesture >= 3 && settings.threeFingerTapRedo) viewModel.redo()
                    }
                    if (isEditingCharGuide) {
                        if (multiTouchMoved) {
                            viewModel.setCharacterGuideTransform(liveCharCx, liveCharCy, liveCharScale, liveCharRot)
                        }
                        isEditingCharGuide = false
                    } else if (!pageLocked && multiTouchMoved) {
                        viewModel.setViewTransform(zoomScale * 100f, rotationDeg)
                    }
                }
                isMultiTouch = false
                maxPointersInGesture = 0
                multiTouchMoved = false
                invalidate()
            }
            return true
        }

        // Single-finger interactive Move / Resize / Rotate for Character Face Guide
        if (editingChar) {
            val pt = toCanvasPoint(event.x, event.y, 1f)
            val wf = p.widthPx.toFloat()
            val hf = p.heightPx.toFloat()
            val cxPx = liveCharCx * wf
            val cyPx = liveCharCy * hf
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    isEditingCharGuide = true
                    val liveCfg = cg.copy(centerX = liveCharCx, centerY = liveCharCy, scale = liveCharScale, rotationDeg = liveCharRot)
                    val hitRadius = max(56f, CharacterGuideEngine.headRadiusPx(liveCfg, wf, hf) * 0.42f)
                    if (CharacterGuideEngine.isPointNearResizeHandle(pt.x, pt.y, liveCfg, wf, hf, hitRadius)) {
                        charDragMode = 2
                        charOriginDist = max(20f, hypot(pt.x - cxPx, pt.y - cyPx))
                        charOriginScale = liveCharScale
                        charOriginAngle = Math.toDegrees(atan2((pt.y - cyPx).toDouble(), (pt.x - cxPx).toDouble())).toFloat()
                        charOriginRot = liveCharRot
                    } else {
                        charDragMode = 1
                        charDragStartX = pt.x
                        charDragStartY = pt.y
                        charOriginCx = liveCharCx
                        charOriginCy = liveCharCy
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (charDragMode == 1) {
                        liveCharCx = (charOriginCx + (pt.x - charDragStartX) / wf).coerceIn(0.05f, 0.95f)
                        liveCharCy = (charOriginCy + (pt.y - charDragStartY) / hf).coerceIn(0.05f, 0.95f)
                        invalidate()
                    } else if (charDragMode == 2) {
                        val curDist = max(20f, hypot(pt.x - cxPx, pt.y - cyPx))
                        liveCharScale = (charOriginScale * (curDist / charOriginDist)).coerceIn(0.14f, 1.25f)
                        val curAngle = Math.toDegrees(atan2((pt.y - cyPx).toDouble(), (pt.x - cxPx).toDouble())).toFloat()
                        var delta = curAngle - charOriginAngle
                        while (delta > 180f) delta -= 360f
                        while (delta < -180f) delta += 360f
                        liveCharRot = charOriginRot + delta
                        invalidate()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (charDragMode != 0) {
                        viewModel.setCharacterGuideTransform(liveCharCx, liveCharCy, liveCharScale, liveCharRot)
                    }
                    charDragMode = 0
                    isEditingCharGuide = false
                    invalidate()
                }
            }
            return true
        }

        val toolType = event.getToolType(0)
        val isStylus = toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER
        if (!isStylus && !settings.fingerDrawingEnabled) return true

        isStylusEraser = toolType == MotionEvent.TOOL_TYPE_ERASER || (event.buttonState and MotionEvent.BUTTON_STYLUS_PRIMARY != 0)
        val tilt = event.getAxisValue(MotionEvent.AXIS_TILT)
        val orient = event.getAxisValue(MotionEvent.AXIS_ORIENTATION)
        val pt = toCanvasPoint(event.x, event.y, event.pressure, tilt, orient)

        when (activeTool) {
            ToolType.MOVE -> handleMoveObject(event, pt, pg)
            ToolType.TRANSFORM -> handlePanCanvas(event)
            ToolType.EYEDROPPER -> {
                if (event.actionMasked == MotionEvent.ACTION_UP) viewModel.pickColorFromCanvas(pt.x, pt.y)
            }
            ToolType.FILL -> {
                if (event.actionMasked == MotionEvent.ACTION_UP) viewModel.applyFloodFill(pt.x, pt.y)
            }
            ToolType.GRADIENT -> handleGradient(event, pt)
            ToolType.SELECT -> handleSelection(event, pt)
            ToolType.PANEL -> {
                if (event.actionMasked == MotionEvent.ACTION_UP) selectPanelUnderPoint(pt, p, pg)
            }
            ToolType.TEXT, ToolType.BUBBLE -> handleMoveObject(event, pt, pg)
            else -> handleDrawStroke(event, pt, p, tilt, orient)
        }
        return true
    }

    private fun appendPointFiltered(candidate: CanvasPoint) {
        val last = activeStroke.lastOrNull()
        if (last == null || hypot(candidate.x - last.x, candidate.y - last.y) >= 2.0f) {
            activeStroke.add(candidate)
        }
    }

    private fun handleDrawStroke(event: MotionEvent, pt: CanvasPoint, p: StudioProject, tilt: Float, orient: Float) {
        val isInstantErasePreview = (isStylusEraser || activeTool == ToolType.ERASER) &&
            !transparentColorMode && eraserSettings.mode == EraserMode.INSTANT_STROKE
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activeStroke.clear()
                strokePanelClip = viewModel.activePanelClipPath()
                strokeSelClip = viewModel.activeSelectionPath()
                activeStroke.add(pt)
                hoveredInstantErasePts = if (isInstantErasePreview) {
                    viewModel.findInstantEraseTargetPoints(pt.x, pt.y)
                } else null
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                val anchor = activeStroke.firstOrNull()
                val wf = p.widthPx.toFloat()
                val hf = p.heightPx.toFloat()
                for (h in 0 until event.historySize) {
                    val hp = toCanvasPoint(event.getHistoricalX(h), event.getHistoricalY(h), event.getHistoricalPressure(h), tilt, orient)
                    appendPointFiltered(GuideEngine.snapPoint(hp, anchor, p.guides, wf, hf))
                }
                val snapped = GuideEngine.snapPoint(pt, anchor, p.guides, wf, hf)
                appendPointFiltered(snapped)
                if (isInstantErasePreview) {
                    hoveredInstantErasePts = viewModel.findInstantEraseTargetPoints(snapped.x, snapped.y)
                }
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                hoveredInstantErasePts = null
                if (activeStroke.isNotEmpty()) {
                    val copy = activeStroke.toList()
                    activeStroke.clear()
                    viewModel.commitStroke(copy, isStylusEraser = isStylusEraser)
                }
                strokePanelClip = null
                strokeSelClip = null
                invalidate()
            }
        }
    }

    private fun handleGradient(event: MotionEvent, pt: CanvasPoint) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { dragStartCanvas = pt; dragCurCanvas = pt; invalidate() }
            MotionEvent.ACTION_MOVE -> { dragCurCanvas = pt; invalidate() }
            MotionEvent.ACTION_UP -> {
                dragStartCanvas?.let { s -> viewModel.applyGradient(s.x, s.y, pt.x, pt.y) }
                dragStartCanvas = null; dragCurCanvas = null
                invalidate()
            }
        }
    }

    private fun handleSelection(event: MotionEvent, pt: CanvasPoint) {
        when (selectionMode) {
            SelectionMode.MAGIC_WAND, SelectionMode.QUICK -> {
                if (event.actionMasked == MotionEvent.ACTION_UP) viewModel.magicWandAt(pt.x, pt.y)
            }
            SelectionMode.LASSO, SelectionMode.POLYGON -> {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        activeStroke.clear(); activeStroke.add(pt)
                        viewModel.setSelectionLasso(activeStroke.toList())
                    }
                    MotionEvent.ACTION_MOVE -> {
                        appendPointFiltered(pt)
                        viewModel.setSelectionLasso(activeStroke.toList())
                    }
                    MotionEvent.ACTION_UP -> activeStroke.clear()
                }
            }
            else -> {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { dragStartCanvas = pt; dragCurCanvas = pt; invalidate() }
                    MotionEvent.ACTION_MOVE -> { dragCurCanvas = pt; invalidate() }
                    MotionEvent.ACTION_UP -> {
                        dragStartCanvas?.let { s ->
                            val r = RectF(min(s.x, pt.x), min(s.y, pt.y), max(s.x, pt.x), max(s.y, pt.y))
                            viewModel.setSelectionRect(if (r.width() > 8f && r.height() > 8f) r else null)
                        }
                        dragStartCanvas = null; dragCurCanvas = null
                        invalidate()
                    }
                }
            }
        }
    }

    private fun handleMoveObject(event: MotionEvent, pt: CanvasPoint, pg: MangaPage) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val hitBubble = pg.speechBubbles.lastOrNull { b ->
                    pt.x in (b.x - b.width * 0.5f)..(b.x + b.width * 0.5f) &&
                        pt.y in (b.y - b.height * 0.5f)..(b.y + b.height * 0.5f)
                }
                if (hitBubble != null) {
                    draggingObjectId = hitBubble.id; draggingIsBubble = true
                    dragStartCanvas = pt; dragObjOriginX = hitBubble.x; dragObjOriginY = hitBubble.y
                    viewModel.selectBubble(hitBubble.id)
                    return
                }
                val hitText = pg.textObjects.lastOrNull { t ->
                    pt.x in (t.x - t.width * 0.5f)..(t.x + t.width * 0.5f) &&
                        pt.y in (t.y - 80f)..(t.y + 80f)
                }
                if (hitText != null) {
                    draggingObjectId = hitText.id; draggingIsBubble = false
                    dragStartCanvas = pt; dragObjOriginX = hitText.x; dragObjOriginY = hitText.y
                    viewModel.selectText(hitText.id)
                } else {
                    prevFocusX = event.x; prevFocusY = event.y
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val id = draggingObjectId
                val s = dragStartCanvas
                if (id != null && s != null) {
                    val nx = dragObjOriginX + (pt.x - s.x)
                    val ny = dragObjOriginY + (pt.y - s.y)
                    if (draggingIsBubble) viewModel.updateSpeechBubble(id) { it.copy(x = nx, y = ny) }
                    else viewModel.updateTextObject(id) { it.copy(x = nx, y = ny) }
                } else if (!pageLocked) {
                    panX += (event.x - prevFocusX)
                    panY += (event.y - prevFocusY)
                    project?.let { clampPan(it) }
                    prevFocusX = event.x; prevFocusY = event.y
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP -> {
                draggingObjectId = null
                dragStartCanvas = null
            }
        }
    }

    private fun handlePanCanvas(event: MotionEvent) {
        if (pageLocked) return
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { prevFocusX = event.x; prevFocusY = event.y }
            MotionEvent.ACTION_MOVE -> {
                panX += (event.x - prevFocusX)
                panY += (event.y - prevFocusY)
                project?.let { clampPan(it) }
                prevFocusX = event.x; prevFocusY = event.y
                invalidate()
            }
        }
    }

    private fun selectPanelUnderPoint(pt: CanvasPoint, p: StudioProject, pg: MangaPage) {
        val nx = pt.x / p.widthPx
        val ny = pt.y / p.heightPx
        val hit = pg.panels.firstOrNull { panel ->
            val xs = panel.vertices.map { it.x }
            val ys = panel.vertices.map { it.y }
            nx in xs.min()..xs.max() && ny in ys.min()..ys.max()
        }
        viewModel.selectActivePanel(hit?.id)
    }

    override fun onDetachedFromWindow() {
        cancelToolHold()
        cachedSceneBitmap?.let { if (!it.isRecycled) it.recycle() }
        cachedSceneBitmap = null
        cachedSceneCanvas = null
        RenderCompositor.releaseScratchBuffers()
        super.onDetachedFromWindow()
    }
}
