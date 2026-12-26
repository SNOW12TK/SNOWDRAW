package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.view.MotionEvent
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.engine.AnatomyTutorialEngine
import com.example.model.AnatomyCatalog
import com.example.model.BodyGender
import com.example.model.CanvasPoint
import com.example.model.StudioRoute
import com.example.model.TutorialCategory
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.StudioViewModel
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

private enum class LabTool { PENCIL, PEN, ERASER, MOVE_GUIDE }

/**
 * Standalone H — Anatomy & Tutorials Practice Lab (NOT a manga page!).
 * Lets users practice 20 Girl/Boy body poses, Face structure, Eyes, Nose, Mouth & Hair
 * step-by-step (1..4) with live drawing, high-contrast eraser cursor, Auto-Set align,
 * and one-tap "Send to Manga" transfer into a Manga Creator project.
 */
@Composable
fun TutorialLabScreen(
    ui: StudioUiState,
    viewModel: StudioViewModel
) {
    BackHandler { viewModel.navigate(StudioRoute.HOME) }

    val category = ui.tutorialCategory
    val gender = ui.tutorialGender
    val presets = remember(category) { AnatomyCatalog.presetsFor(category) }
    val presetIdx = ui.tutorialPresetIndex.coerceIn(0, presets.lastIndex)
    val currentPreset = presets[presetIdx]

    var step by remember(category, presetIdx) { mutableIntStateOf(4) }
    var activeTool by remember { mutableStateOf(LabTool.PENCIL) }
    var guideVisible by remember { mutableStateOf(true) }
    var guideOpacity by remember { mutableFloatStateOf(0.55f) }
    var guideFlipH by remember { mutableStateOf(false) }
    var guideOffX by remember(category, presetIdx) { mutableFloatStateOf(0f) }
    var guideOffY by remember(category, presetIdx) { mutableFloatStateOf(0f) }
    var guideScale by remember(category, presetIdx) { mutableFloatStateOf(1f) }
    var autoAlignOnDraw by remember { mutableStateOf(true) }
    var showSendDialog by remember { mutableStateOf(false) }
    var undoTrigger by remember { mutableIntStateOf(0) }
    var clearTrigger by remember { mutableIntStateOf(0) }
    var canvasRef by remember { mutableStateOf<PracticeCanvasView?>(null) }

    val stepTip = currentPreset.stepTips.getOrElse((step - 1).coerceIn(0, 3)) { "" }
    val hasExistingProject = ui.project != null

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Top Studio Header ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = { viewModel.navigate(StudioRoute.HOME) },
                    modifier = Modifier.testTag("lab_back_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Home")
                }
                // H Badge
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text("H", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                    Text(
                        currentPreset.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${category.label} · ${if (category == TutorialCategory.BODY) "${gender.label} · " else ""}Step $step/4",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                // Auto-Set guide onto user sketch
                IconButton(
                    onClick = {
                        val aligned = canvasRef?.autoAlignGuideToDrawing()
                        if (aligned != null) {
                            guideOffX = aligned.offsetXNorm
                            guideOffY = aligned.offsetYNorm
                            guideScale = aligned.scale
                            guideVisible = true
                        } else {
                            guideOffX = 0f; guideOffY = 0f; guideScale = 1f
                        }
                    },
                    modifier = Modifier.testTag("lab_auto_set_btn")
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = "Auto-Set guide to sketch", tint = MaterialTheme.colorScheme.secondary)
                }
                Button(
                    onClick = { showSendDialog = true },
                    modifier = Modifier.testTag("send_to_manga_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Manga", maxLines = 1)
                }
            }

            // ── Practice Category & Pose Selector Strip ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TutorialCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { viewModel.updateTutorialSelection(category = cat, presetIndex = 0) },
                        label = { Text(if (cat == TutorialCategory.BODY) "Body (20)" else cat.label) },
                        modifier = Modifier.testTag("lab_cat_${cat.name.lowercase()}")
                    )
                }
                if (category == TutorialCategory.BODY) {
                    Spacer(Modifier.width(4.dp))
                    BodyGender.entries.forEach { g ->
                        FilterChip(
                            selected = gender == g,
                            onClick = { viewModel.updateTutorialSelection(gender = g) },
                            label = { Text(g.label) },
                            modifier = Modifier.testTag("lab_gender_${g.name.lowercase()}")
                        )
                    }
                }
            }

            // ── Preset Chips (20 Poses / Faces / Eyes / Noses / Mouths / Hair) ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presets.forEach { preset ->
                    val sel = preset.index == presetIdx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .border(
                                width = if (sel) 1.5.dp else 1.dp,
                                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { viewModel.updateTutorialSelection(presetIndex = preset.index) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("lab_preset_${preset.id}")
                    ) {
                        Text(
                            preset.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }

            // ── Standalone Interactive Practice Canvas (NOT a Manga Page!) ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(0xFF0D0E13)),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PracticeCanvasView(ctx) { offX, offY, sc ->
                            guideOffX = offX
                            guideOffY = offY
                            guideScale = sc
                        }.also { canvasRef = it }
                    },
                    update = { view ->
                        view.sync(
                            category = category,
                            presetIndex = presetIdx,
                            gender = gender,
                            step = step,
                            guideVisible = guideVisible,
                            guideOpacity = guideOpacity,
                            guideFlipH = guideFlipH,
                            guideOffX = guideOffX,
                            guideOffY = guideOffY,
                            guideScale = guideScale,
                            tool = activeTool,
                            autoAlignOnDraw = autoAlignOnDraw,
                            undoTrigger = undoTrigger,
                            clearTrigger = clearTrigger
                        )
                    }
                )

                // Subtle top-left Auto-Set badge hint
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xCC181B25))
                        .border(1.dp, Color(0x552EC5E6), RoundedCornerShape(10.dp))
                        .clickable { autoAlignOnDraw = !autoAlignOnDraw }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (autoAlignOnDraw) Color(0xFF2EC5E6) else Color(0xFF6B7085))
                    )
                    Text(
                        if (autoAlignOnDraw) "Auto-Set: ON" else "Auto-Set: OFF",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }

            // ── Compact Step-by-Step Guide & Drawing Controls ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Step Tip Row + Step Prev/Next
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { if (step > 1) step-- },
                        enabled = step > 1
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous step", modifier = Modifier.size(18.dp))
                    }
                    Text(
                        stepTip,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { if (step < 4) step++ },
                        enabled = step < 4
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next step", modifier = Modifier.size(18.dp))
                    }
                }

                // Step Pills + Opacity Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (1..4).forEach { s ->
                        val sel = step == s
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { step = s }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("lab_step_$s")
                        ) {
                            Text(
                                "S$s",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("Guide", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = guideOpacity,
                        onValueChange = { guideOpacity = it },
                        valueRange = 0.1f..1f,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Drawing Toolbar Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ToolChip(Icons.Filled.Create, "Pencil", activeTool == LabTool.PENCIL) { activeTool = LabTool.PENCIL }
                    ToolChip(Icons.Filled.Brush, "Pen", activeTool == LabTool.PEN) { activeTool = LabTool.PEN }
                    ToolChip(Icons.Filled.DeleteSweep, "Erase", activeTool == LabTool.ERASER) { activeTool = LabTool.ERASER }
                    ToolChip(Icons.Filled.OpenWith, "Move", activeTool == LabTool.MOVE_GUIDE) { activeTool = LabTool.MOVE_GUIDE }
                    IconButton(onClick = { guideFlipH = !guideFlipH }) {
                        Icon(
                            Icons.Filled.Flip,
                            contentDescription = "Flip guide",
                            tint = if (guideFlipH) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = { guideVisible = !guideVisible }) {
                        Icon(
                            if (guideVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = "Show or hide guide"
                        )
                    }
                    IconButton(onClick = { undoTrigger++ }) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo stroke")
                    }
                    TextButton(onClick = { clearTrigger++ }) {
                        Text("Clear")
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { canvasRef = null }
    }

    // ── Move Practice Study to Manga Creator Project Dialog ──
    if (showSendDialog) {
        var includeSketch by remember { mutableStateOf(true) }
        var includeGuide by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showSendDialog = false },
            title = { Text("Move to Manga Project") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Send your '${currentPreset.title}' study straight into the Manga Creator workspace as a Sketch layer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = includeSketch,
                            onClick = { includeSketch = !includeSketch },
                            label = { Text("My Sketch") }
                        )
                        FilterChip(
                            selected = includeGuide,
                            onClick = { includeGuide = !includeGuide },
                            label = { Text("Pose/Face Guide") }
                        )
                    }
                    if (!includeSketch && !includeGuide) {
                        Text(
                            "Select at least one layer to transfer.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (hasExistingProject) {
                        OutlinedButton(
                            enabled = includeSketch || includeGuide,
                            onClick = {
                                val bmp = canvasRef?.exportComposite(includeSketch, includeGuide)
                                if (bmp != null) {
                                    viewModel.sendPracticeToManga(currentPreset.title, bmp, addToCurrentProject = true)
                                }
                                showSendDialog = false
                            }
                        ) { Text("Current") }
                    }
                    Button(
                        enabled = includeSketch || includeGuide,
                        onClick = {
                            val bmp = canvasRef?.exportComposite(includeSketch, includeGuide)
                            if (bmp != null) {
                                viewModel.sendPracticeToManga(currentPreset.title, bmp, addToCurrentProject = false)
                            }
                            showSendDialog = false
                        }
                    ) { Text(if (hasExistingProject) "New Manga" else "Create Manga") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showSendDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ToolChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp)
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * High-FPS standalone practice drawing sheet with live dual-ring eraser cursor,
 * Auto-Set sketch detection, interactive Move/Resize guide gesture, and clean export.
 */
private class PracticeCanvasView(
    context: Context,
    private val onGuideTransformChanged: (Float, Float, Float) -> Unit
) : View(context) {

    private var category: TutorialCategory = TutorialCategory.BODY
    private var presetIndex: Int = 0
    private var gender: BodyGender = BodyGender.GIRL
    private var step: Int = 4
    private var guideVisible: Boolean = true
    private var guideOpacity: Float = 0.55f
    private var guideFlipH: Boolean = false
    private var guideOffX: Float = 0f
    private var guideOffY: Float = 0f
    private var guideScale: Float = 1f
    private var tool: LabTool = LabTool.PENCIL
    private var autoAlignOnDraw: Boolean = true
    private var lastUndoTrigger: Int = 0
    private var lastClearTrigger: Int = 0

    private var sheetW = 900
    private var sheetH = 1200
    private var sketchBitmap: Bitmap = Bitmap.createBitmap(sheetW, sheetH, Bitmap.Config.ARGB_8888)
    private var sketchCanvas: Canvas = Canvas(sketchBitmap)
    private val undoStack = ArrayDeque<Bitmap>()

    private val activePts = mutableListOf<CanvasPoint>()
    private val drawPath = Path()
    private var isDraggingGuide = false
    private var dragStartX = 0f; private var dragStartY = 0f
    private var originOffX = 0f; private var originOffY = 0f
    private var isPinching = false
    private var prevSpan = 1f
    private var originScale = 1f

    // Sheet placement inside view
    private var sheetLeft = 0f
    private var sheetTop = 0f
    private var sheetScale = 1f

    private val bgPaint = Paint().apply { color = AColor.parseColor("#0D0E13") }
    private val sheetPaint = Paint().apply { color = AColor.WHITE }
    private val shadowPaint = Paint().apply { color = AColor.argb(115, 0, 0, 0) }
    private val pencilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.parseColor("#2E3446")
        alpha = 185
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 6f
    }
    private val penPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.parseColor("#14151C")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 7f
    }
    private val eraserPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.BLACK
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 34f
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    }
    private val eraserCursorOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.parseColor("#1A1D26")
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
    }
    private val eraserCursorInner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 1.8f
    }
    private val eraserTrailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.argb(115, 255, 77, 109)
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 34f
    }

    fun sync(
        category: TutorialCategory,
        presetIndex: Int,
        gender: BodyGender,
        step: Int,
        guideVisible: Boolean,
        guideOpacity: Float,
        guideFlipH: Boolean,
        guideOffX: Float,
        guideOffY: Float,
        guideScale: Float,
        tool: LabTool,
        autoAlignOnDraw: Boolean,
        undoTrigger: Int,
        clearTrigger: Int
    ) {
        this.category = category
        this.presetIndex = presetIndex
        this.gender = gender
        this.step = step
        this.guideVisible = guideVisible
        this.guideOpacity = guideOpacity
        this.guideFlipH = guideFlipH
        this.guideOffX = guideOffX
        this.guideOffY = guideOffY
        this.guideScale = guideScale
        this.tool = tool
        this.autoAlignOnDraw = autoAlignOnDraw

        if (undoTrigger != lastUndoTrigger) {
            lastUndoTrigger = undoTrigger
            if (undoStack.isNotEmpty()) {
                val prev = undoStack.removeLast()
                sketchBitmap.recycle()
                sketchBitmap = prev
                sketchCanvas = Canvas(sketchBitmap)
            }
        }
        if (clearTrigger != lastClearTrigger) {
            lastClearTrigger = clearTrigger
            pushUndoSnapshot()
            sketchBitmap.eraseColor(AColor.TRANSPARENT)
        }
        invalidate()
    }

    fun autoAlignGuideToDrawing(): AnatomyTutorialEngine.AutoAlignTransform? =
        AnatomyTutorialEngine.autoDetectSketchTransform(sketchBitmap)

    fun exportComposite(includeSketch: Boolean, includeGuide: Boolean): Bitmap {
        val out = Bitmap.createBitmap(sheetW, sheetH, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        if (includeGuide) {
            AnatomyTutorialEngine.drawTutorialGuide(
                canvas = c,
                width = sheetW.toFloat(),
                height = sheetH.toFloat(),
                category = category,
                presetIndex = presetIndex,
                gender = gender,
                step = step,
                opacity = 0.72f,
                offsetXNorm = guideOffX,
                offsetYNorm = guideOffY,
                scale = guideScale,
                flipH = guideFlipH
            )
        }
        if (includeSketch && !sketchBitmap.isRecycled) {
            c.drawBitmap(sketchBitmap, 0f, 0f, null)
        }
        return out
    }

    private fun pushUndoSnapshot() {
        undoStack.addLast(sketchBitmap.copy(Bitmap.Config.ARGB_8888, true))
        while (undoStack.size > 16) {
            undoStack.removeFirst().recycle()
        }
    }

    private fun computeSheetLayout() {
        if (width <= 0 || height <= 0) return
        val padX = width * 0.06f
        val padY = height * 0.05f
        val availW = (width - padX * 2f).coerceAtLeast(10f)
        val availH = (height - padY * 2f).coerceAtLeast(10f)
        sheetScale = min(availW / sheetW.toFloat(), availH / sheetH.toFloat())
        sheetLeft = (width - sheetW * sheetScale) * 0.5f
        sheetTop = (height - sheetH * sheetScale) * 0.5f
    }

    private fun toSheetPoint(vx: Float, vy: Float): CanvasPoint = CanvasPoint(
        x = (vx - sheetLeft) / sheetScale.coerceAtLeast(0.01f),
        y = (vy - sheetTop) / sheetScale.coerceAtLeast(0.01f),
        pressure = 1f
    )

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        computeSheetLayout()
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        canvas.save()
        canvas.translate(sheetLeft, sheetTop)
        canvas.scale(sheetScale, sheetScale)

        // Practice sheet drop shadow & white surface
        canvas.drawRect(8f, 10f, sheetW + 8f, sheetH + 10f, shadowPaint)
        canvas.drawRect(0f, 0f, sheetW.toFloat(), sheetH.toFloat(), sheetPaint)

        // Anatomy / Face / Feature Tutorial Guide Layer
        if (guideVisible) {
            AnatomyTutorialEngine.drawTutorialGuide(
                canvas = canvas,
                width = sheetW.toFloat(),
                height = sheetH.toFloat(),
                category = category,
                presetIndex = presetIndex,
                gender = gender,
                step = step,
                opacity = guideOpacity,
                offsetXNorm = guideOffX,
                offsetYNorm = guideOffY,
                scale = guideScale,
                flipH = guideFlipH
            )
        }

        // User's drawn sketch bitmap
        if (!sketchBitmap.isRecycled) {
            canvas.drawBitmap(sketchBitmap, 0f, 0f, null)
        }

        // Live active stroke preview
        if (activePts.isNotEmpty() && !isDraggingGuide) {
            buildSmoothPath(activePts)
            when (tool) {
                LabTool.PENCIL -> canvas.drawPath(drawPath, pencilPaint)
                LabTool.PEN -> canvas.drawPath(drawPath, penPaint)
                LabTool.ERASER -> {
                    if (activePts.size >= 2) canvas.drawPath(drawPath, eraserTrailPaint)
                    val last = activePts.last()
                    val r = 17f
                    canvas.drawCircle(last.x, last.y, r, eraserCursorOuter)
                    canvas.drawCircle(last.x, last.y, r, eraserCursorInner)
                }
                LabTool.MOVE_GUIDE -> Unit
            }
        }
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        computeSheetLayout()
        if (tool == LabTool.MOVE_GUIDE) {
            if (event.pointerCount >= 2) {
                val span = max(12f, hypot(event.getX(1) - event.getX(0), event.getY(1) - event.getY(0)))
                if (!isPinching) {
                    isPinching = true
                    prevSpan = span
                    originScale = guideScale
                } else if (event.actionMasked == MotionEvent.ACTION_MOVE) {
                    guideScale = (originScale * (span / prevSpan)).coerceIn(0.45f, 1.95f)
                    invalidate()
                }
                return true
            }
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    isDraggingGuide = true
                    isPinching = false
                    dragStartX = event.x; dragStartY = event.y
                    originOffX = guideOffX; originOffY = guideOffY
                }
                MotionEvent.ACTION_MOVE -> if (isDraggingGuide && !isPinching) {
                    guideOffX = (originOffX + (event.x - dragStartX) / (sheetW * sheetScale)).coerceIn(-0.4f, 0.4f)
                    guideOffY = (originOffY + (event.y - dragStartY) / (sheetH * sheetScale)).coerceIn(-0.4f, 0.4f)
                    invalidate()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isDraggingGuide = false
                    isPinching = false
                    onGuideTransformChanged(guideOffX, guideOffY, guideScale)
                }
            }
            return true
        }

        val pt = toSheetPoint(event.x, event.y)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activePts.clear()
                activePts.add(pt)
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                val last = activePts.lastOrNull()
                if (last == null || hypot(pt.x - last.x, pt.y - last.y) >= 2f) {
                    activePts.add(pt)
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (activePts.isNotEmpty()) {
                    pushUndoSnapshot()
                    buildSmoothPath(activePts)
                    val p = when (tool) {
                        LabTool.PENCIL -> pencilPaint
                        LabTool.PEN -> penPaint
                        else -> eraserPaint
                    }
                    if (activePts.size == 1) {
                        val r = p.strokeWidth * 0.5f
                        sketchCanvas.drawCircle(activePts[0].x, activePts[0].y, r, Paint(p).apply { style = Paint.Style.FILL })
                    } else {
                        sketchCanvas.drawPath(drawPath, p)
                    }
                    activePts.clear()
                    if (autoAlignOnDraw && tool != LabTool.ERASER && undoStack.size == 1) {
                        // Gentle first-stroke auto-set so beginners get instant alignment without jumping later
                        autoAlignGuideToDrawing()?.let { aligned ->
                            guideOffX = aligned.offsetXNorm
                            guideOffY = aligned.offsetYNorm
                            guideScale = aligned.scale
                            onGuideTransformChanged(guideOffX, guideOffY, guideScale)
                        }
                    }
                }
                invalidate()
            }
        }
        return true
    }

    private fun buildSmoothPath(pts: List<CanvasPoint>) {
        drawPath.reset()
        drawPath.moveTo(pts[0].x, pts[0].y)
        if (pts.size == 1) return
        for (i in 1 until pts.size - 1) {
            val mx = (pts[i].x + pts[i + 1].x) * 0.5f
            val my = (pts[i].y + pts[i + 1].y) * 0.5f
            drawPath.quadTo(pts[i].x, pts[i].y, mx, my)
        }
        drawPath.lineTo(pts.last().x, pts.last().y)
    }

    override fun onDetachedFromWindow() {
        while (undoStack.isNotEmpty()) undoStack.removeLast().recycle()
        if (!sketchBitmap.isRecycled) sketchBitmap.recycle()
        super.onDetachedFromWindow()
    }
}
