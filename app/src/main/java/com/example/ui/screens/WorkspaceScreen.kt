package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppSettings
import com.example.model.BrushPreset
import com.example.model.ColorPalette
import com.example.model.ImportedFont
import com.example.model.InspectorTab
import com.example.model.SaveStatus
import com.example.model.SelectionMode
import com.example.model.StudioRoute
import com.example.model.ToolType
import com.example.model.ToolbarSide
import com.example.ui.panels.BrushSettingsPanel
import com.example.ui.panels.CharacterGuidePanel
import com.example.ui.panels.ColorStudioPanel
import com.example.ui.panels.FloatingReferenceCard
import com.example.ui.panels.GuidesPanel
import com.example.ui.panels.HistoryPanel
import com.example.ui.panels.LayerPanel
import com.example.ui.panels.MangaPanelEditor
import com.example.ui.panels.PageManagerPanel
import com.example.ui.panels.TextStudioPanel
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioSuccess
import com.example.ui.theme.StudioWarning
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.StudioViewModel

@Composable
fun WorkspaceScreen(
    ui: StudioUiState,
    settings: AppSettings,
    allBrushes: List<BrushPreset>,
    importedFonts: List<ImportedFont>,
    allPalettes: List<ColorPalette>,
    viewModel: StudioViewModel
) {
    val project = ui.project ?: return
    val page = viewModel.activePage ?: return
    val activeBrush = allBrushes.firstOrNull { it.id == ui.activeBrushId } ?: allBrushes.first()

    var showResizeDialog by remember { mutableStateOf(false) }
    var showImportFontDialog by remember { mutableStateOf<Uri?>(null) }
    var fontDisplayName by remember { mutableStateOf("My Manga Font") }

    BackHandler {
        when {
            ui.inspectorOpen -> viewModel.toggleInspector(forceOpen = false)
            ui.fullScreenCanvas -> viewModel.toggleFullScreen()
            else -> {
                viewModel.saveCurrentProject(silent = true)
                viewModel.navigate(StudioRoute.HOME)
            }
        }
    }

    // Zero-permission Photo Picker & SAF Launchers
    val imageLayerPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.importImageAsLayer(uri) }

    val refImagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.importReferenceImage(uri) }

    val fontPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            fontDisplayName = "Custom Font"
            showImportFontDialog = uri
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        color = MaterialTheme.colorScheme.background
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideTablet = maxWidth >= 700.dp

            Column(modifier = Modifier.fillMaxSize()) {
                // ─── TOP STUDIO TOOLBAR ───
                if (!ui.fullScreenCanvas) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .background(MaterialTheme.colorScheme.surface)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                viewModel.saveCurrentProject(silent = true)
                                viewModel.navigate(StudioRoute.HOME)
                            },
                            modifier = Modifier.testTag("workspace_home_btn")
                        ) {
                            Icon(Icons.Filled.Home, contentDescription = "Home")
                        }
                        Column(modifier = Modifier.padding(end = 6.dp)) {
                            Text(
                                text = project.name,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            SaveStatusBadge(ui.saveStatus)
                        }
                        IconButton(onClick = { viewModel.saveCurrentProject() }, modifier = Modifier.testTag("save_btn")) {
                            Icon(Icons.Filled.Save, contentDescription = "Save project")
                        }
                        IconButton(onClick = { viewModel.undo() }, enabled = ui.canUndo, modifier = Modifier.testTag("undo_btn")) {
                            Icon(Icons.Filled.Undo, contentDescription = "Undo")
                        }
                        IconButton(onClick = { viewModel.redo() }, enabled = ui.canRedo, modifier = Modifier.testTag("redo_btn")) {
                            Icon(Icons.Filled.Redo, contentDescription = "Redo")
                        }
                        // Zoom & Rotation reset chip
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.resetView() },
                            label = {
                                Text(
                                    "${ui.zoomPercent.toInt()}% ${if (ui.canvasRotationDeg != 0f) "· ${ui.canvasRotationDeg.toInt()}°" else ""}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.padding(horizontal = 2.dp)
                        )
                        IconButton(onClick = { viewModel.toggleFlipH() }) {
                            Icon(
                                Icons.Filled.Flip,
                                contentDescription = "Flip canvas horizontally",
                                tint = if (ui.canvasFlipH) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { showResizeDialog = true }) {
                            Icon(Icons.Filled.AspectRatio, contentDescription = "Resize or crop canvas")
                        }
                        IconButton(onClick = { refImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = "Add reference image")
                        }
                        IconButton(
                            onClick = { viewModel.togglePageLock() },
                            modifier = Modifier.testTag("lock_page_btn")
                        ) {
                            Icon(
                                if (ui.pageLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                contentDescription = if (ui.pageLocked) "Unlock page" else "Lock page",
                                tint = if (ui.pageLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { viewModel.toggleFullScreen() },
                            modifier = Modifier.testTag("hide_tools_btn")
                        ) {
                            Icon(Icons.Filled.VisibilityOff, contentDescription = "Hide tools")
                        }
                        IconButton(onClick = { viewModel.navigate(StudioRoute.EXPORT_STUDIO) }, modifier = Modifier.testTag("export_btn")) {
                            Icon(Icons.Filled.FileDownload, contentDescription = "Export artwork")
                        }
                        IconButton(onClick = { viewModel.navigate(StudioRoute.SETTINGS) }) {
                            Icon(Icons.Filled.Settings, contentDescription = "Settings")
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                // ─── MAIN CENTER STUDIO BODY ───
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val toolRail: @Composable () -> Unit = {
                        ToolRail(
                            activeTool = ui.activeTool,
                            primaryColorArgb = ui.primaryColorArgb,
                            transparentMode = ui.transparentColorMode,
                            onToolSelected = { tool ->
                                viewModel.selectTool(tool)
                                when (tool) {
                                    ToolType.PANEL -> viewModel.toggleInspector(InspectorTab.PANELS, true)
                                    ToolType.TEXT, ToolType.BUBBLE -> viewModel.toggleInspector(InspectorTab.TEXT, true)
                                    ToolType.RULER -> viewModel.toggleInspector(InspectorTab.GUIDES, true)
                                    ToolType.ERASER -> viewModel.toggleInspector(InspectorTab.BRUSH, true)
                                    else -> Unit
                                }
                            },
                            onOpenColor = { viewModel.toggleInspector(InspectorTab.COLOR) },
                            onOpenBrush = { viewModel.toggleInspector(InspectorTab.BRUSH) },
                            onOpenLayers = { viewModel.toggleInspector(InspectorTab.LAYERS) }
                        )
                    }

                    if (!ui.fullScreenCanvas && settings.toolbarSide == ToolbarSide.LEFT) {
                        toolRail()
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    // ─── DOMINANT CANVAS AREA ───
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        DrawingCanvasView(
                            project = project,
                            page = page,
                            layerBitmaps = viewModel.layerBitmaps,
                            allBrushes = allBrushes,
                            importedFonts = importedFonts,
                            activeBrush = activeBrush,
                            activeLayerId = ui.activeLayerId,
                            activeTool = ui.activeTool,
                            primaryColorArgb = ui.primaryColorArgb,
                            eraserSettings = ui.eraserSettings,
                            transparentColorMode = ui.transparentColorMode,
                            selectionMode = ui.selectionMode,
                            selectionRect = ui.selectionRect,
                            selectionPathPoints = ui.selectionPathPoints,
                            zoomPercent = ui.zoomPercent,
                            rotationDeg = ui.canvasRotationDeg,
                            flipH = ui.canvasFlipH,
                            flipV = ui.canvasFlipV,
                            pageLocked = ui.pageLocked,
                            viewResetSignal = ui.viewResetSignal,
                            canvasRevision = ui.canvasRevision,
                            settings = settings,
                            viewModel = viewModel,
                            modifier = Modifier.fillMaxSize().testTag("drawing_canvas_view")
                        )

                        // Active tool & brush compact status pill (top-left of canvas)
                        if (!ui.fullScreenCanvas) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                    .clickable { viewModel.toggleInspector(InspectorTab.BRUSH) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = when {
                                        ui.transparentColorMode -> "Transparent Eraser"
                                        ui.activeTool == ToolType.ERASER -> "${ui.eraserSettings.mode.label} · ${ui.eraserSettings.sizePx.toInt()}px"
                                        ui.activeTool in listOf(ToolType.PEN, ToolType.PENCIL, ToolType.BRUSH, ToolType.AIRBRUSH) -> "${activeBrush.name} · ${activeBrush.sizePx.toInt()}px"
                                        else -> ui.activeTool.label
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (page.clipToActivePanel && page.panels.isNotEmpty()) {
                                    Text(
                                        text = "CLIP ON",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (ui.pageLocked) {
                                    Text(
                                        text = "LOCKED",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StudioWarning
                                    )
                                }
                            }
                        }

                        // Navigator Mini-Map (top-right of canvas when enabled)
                        if (!ui.fullScreenCanvas && settings.showNavigator && (!ui.inspectorOpen || isWideTablet)) {
                            var navThumb by remember(page.id) { mutableStateOf<Bitmap?>(null) }
                            LaunchedEffect(ui.canvasRevision, page.id, project.widthPx, project.heightPx) {
                                if (navThumb != null) delay(160)
                                val rendered = withContext(Dispatchers.Default) {
                                    runCatching { viewModel.generateThumbnail(project, page, 96) }.getOrNull()
                                }
                                if (rendered != null) navThumb = rendered
                            }
                            val currentNav = navThumb
                            if (currentNav != null && !currentNav.isRecycled) {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.90f))
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                                        .clickable { viewModel.resetView() }
                                        .padding(4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Image(
                                        bitmap = currentNav.asImageBitmap(),
                                        contentDescription = "Canvas navigator",
                                        modifier = Modifier.size(width = 56.dp, height = 74.dp).clip(RoundedCornerShape(4.dp))
                                    )
                                    Text(
                                        "${page.orderIndex + 1}/${project.pages.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Floating Lock + Show Tools controls when tools are hidden
                        if (ui.fullScreenCanvas) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(28.dp)),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { viewModel.togglePageLock() },
                                    modifier = Modifier.testTag("floating_lock_page_btn")
                                ) {
                                    Icon(
                                        if (ui.pageLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                        contentDescription = if (ui.pageLocked) "Unlock page" else "Lock page",
                                        tint = if (ui.pageLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                TextButton(
                                    onClick = { viewModel.toggleFullScreen() },
                                    modifier = Modifier.testTag("show_tools_btn")
                                ) {
                                    Icon(
                                        Icons.Filled.Visibility,
                                        contentDescription = "Show tools",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Tools", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        // Floating Character Guide Move/Pinch bar
                        if (project.characterGuide.enabled && project.characterGuide.editModeOnCanvas) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 12.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
                                    .border(1.dp, Color(0xFF2EC5E6), RoundedCornerShape(24.dp))
                                    .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Drag to move · Pinch to resize",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF2EC5E6)
                                )
                                Button(
                                    onClick = { viewModel.updateCharacterGuide { it.copy(editModeOnCanvas = false) } },
                                    modifier = Modifier.testTag("done_moving_character_btn")
                                ) {
                                    Text("Done", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        // Floating Selection Action Bar
                        if ((!ui.fullScreenCanvas && ui.activeTool == ToolType.SELECT) || ui.selectionRect != null || ui.selectionPathPoints.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 10.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SelectionMode.entries.forEach { sm ->
                                    FilterChip(
                                        selected = ui.selectionMode == sm,
                                        onClick = { viewModel.selectSelectionMode(sm) },
                                        label = { Text(sm.label, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.padding(horizontal = 2.dp)
                                    )
                                }
                                if (ui.selectionRect != null || ui.selectionPathPoints.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.expandSelection(16f) }) { Text("+16", style = MaterialTheme.typography.labelSmall) }
                                    IconButton(onClick = { viewModel.expandSelection(-16f) }) { Text("-16", style = MaterialTheme.typography.labelSmall) }
                                    IconButton(onClick = { viewModel.copySelection(cut = false) }) { Icon(Icons.Filled.ContentCopy, "Copy") }
                                    IconButton(onClick = { viewModel.copySelection(cut = true) }) { Icon(Icons.Filled.ContentCut, "Cut") }
                                    IconButton(onClick = { viewModel.pasteSelectionAsLayer() }) { Icon(Icons.Filled.ContentPaste, "Paste") }
                                    IconButton(onClick = { viewModel.clearSelectionPixels() }) { Icon(Icons.Filled.Delete, "Clear pixels") }
                                    IconButton(onClick = { viewModel.clearSelectionBounds() }) { Icon(Icons.Filled.Close, "Deselect") }
                                }
                            }
                        }

                        // Floating Reference Images (never merged unless exported explicitly)
                        if (ui.showReferences) {
                            project.references.forEach { ref ->
                                FloatingReferenceCard(
                                    ref = ref,
                                    onUpdate = { fn -> viewModel.updateReference(ref.id, fn) },
                                    onDelete = { viewModel.deleteReference(ref.id) }
                                )
                            }
                        }

                        // Mobile slide-over Inspector Drawer
                        if (!isWideTablet && !ui.fullScreenCanvas) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = ui.inspectorOpen,
                                enter = slideInHorizontally { it } + fadeIn(),
                                exit = slideOutHorizontally { it } + fadeOut(),
                                modifier = Modifier.align(Alignment.CenterEnd)
                            ) {
                                InspectorPanelContainer(
                                    ui = ui,
                                    activeBrush = activeBrush,
                                    allBrushes = allBrushes,
                                    importedFonts = importedFonts,
                                    allPalettes = allPalettes,
                                    viewModel = viewModel,
                                    onImportImageLayer = { imageLayerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    onImportReference = { refImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    onImportFont = { fontPicker.launch(arrayOf("*/*")) },
                                    showClose = true,
                                    modifier = Modifier.width(300.dp).fillMaxHeight()
                                )
                            }
                        }
                    }

                    // Tablet permanent/docked Inspector Panel
                    if (isWideTablet && !ui.fullScreenCanvas && ui.inspectorOpen) {
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        InspectorPanelContainer(
                            ui = ui,
                            activeBrush = activeBrush,
                            allBrushes = allBrushes,
                            importedFonts = importedFonts,
                            allPalettes = allPalettes,
                            viewModel = viewModel,
                            onImportImageLayer = { imageLayerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            onImportReference = { refImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            onImportFont = { fontPicker.launch(arrayOf("*/*")) },
                            showClose = true,
                            modifier = Modifier.width(320.dp).fillMaxHeight()
                        )
                    }

                    if (!ui.fullScreenCanvas && settings.toolbarSide == ToolbarSide.RIGHT) {
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        toolRail()
                    }
                }

                // ─── COMPACT BOTTOM INSPECTOR TAB BAR ───
                if (!ui.fullScreenCanvas) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .background(MaterialTheme.colorScheme.surface)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        InspectorTab.entries.forEach { tab ->
                            val selected = ui.inspectorOpen && ui.activeInspectorTab == tab
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.toggleInspector(tab) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("inspector_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    }

    if (showResizeDialog) {
        var wStr by remember { mutableStateOf(project.widthPx.toString()) }
        var hStr by remember { mutableStateOf(project.heightPx.toString()) }
        AlertDialog(
            onDismissRequest = { showResizeDialog = false },
            title = { Text("Resize or Crop Canvas") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = wStr, onValueChange = { wStr = it.filter(Char::isDigit).take(4) }, label = { Text("Width px") }, singleLine = true)
                    OutlinedTextField(value = hStr, onValueChange = { hStr = it.filter(Char::isDigit).take(4) }, label = { Text("Height px") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.resizeCanvas(wStr.toIntOrNull() ?: project.widthPx, hStr.toIntOrNull() ?: project.heightPx, cropMode = false)
                    showResizeDialog = false
                }) { Text("Scale Resize") }
            },
            dismissButton = {
                OutlinedButton(onClick = {
                    viewModel.resizeCanvas(wStr.toIntOrNull() ?: project.widthPx, hStr.toIntOrNull() ?: project.heightPx, cropMode = true)
                    showResizeDialog = false
                }) { Text("Crop Canvas") }
            }
        )
    }

    showImportFontDialog?.let { uri ->
        AlertDialog(
            onDismissRequest = { showImportFontDialog = null },
            title = { Text("Import Custom Font") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Supports TTF and OTF font files. Imported fonts remain available across projects.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = fontDisplayName, onValueChange = { fontDisplayName = it }, label = { Text("Font Display Name") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.importFont(uri, fontDisplayName)
                    showImportFontDialog = null
                }) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { showImportFontDialog = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SaveStatusBadge(status: SaveStatus) {
    val color = when (status) {
        SaveStatus.SAVED -> StudioSuccess
        SaveStatus.SAVING -> StudioWarning
        SaveStatus.FAILED -> StudioError
        SaveStatus.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(text = status.label, style = MaterialTheme.typography.labelSmall, color = color)
}

@Composable
private fun ToolRail(
    activeTool: ToolType,
    primaryColorArgb: Long,
    transparentMode: Boolean,
    onToolSelected: (ToolType) -> Unit,
    onOpenColor: () -> Unit,
    onOpenBrush: () -> Unit,
    onOpenLayers: () -> Unit
) {
    val tools: List<Pair<ToolType, ImageVector>> = listOf(
        ToolType.SELECT to Icons.Filled.SelectAll,
        ToolType.MOVE to Icons.Filled.OpenWith,
        ToolType.TRANSFORM to Icons.Filled.Transform,
        ToolType.PEN to Icons.Filled.Create,
        ToolType.PENCIL to Icons.Filled.Edit,
        ToolType.BRUSH to Icons.Filled.Brush,
        ToolType.AIRBRUSH to Icons.Filled.WaterDrop,
        ToolType.ERASER to Icons.Filled.AutoFixHigh,
        ToolType.FILL to Icons.Filled.FormatColorFill,
        ToolType.GRADIENT to Icons.Filled.Gradient,
        ToolType.EYEDROPPER to Icons.Filled.Colorize,
        ToolType.TEXT to Icons.Filled.TextFields,
        ToolType.BUBBLE to Icons.Filled.ChatBubbleOutline,
        ToolType.RULER to Icons.Filled.Straighten,
        ToolType.PANEL to Icons.Filled.GridView
    )
    Column(
        modifier = Modifier
            .width(50.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        tools.forEach { (tool, icon) ->
            val selected = activeTool == tool
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .padding(3.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .border(
                        width = if (selected) 1.dp else 0.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable { onToolSelected(tool) }
                    .testTag("tool_${tool.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = tool.label,
                    modifier = Modifier.size(20.dp),
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), color = MaterialTheme.colorScheme.outlineVariant)
        // Quick Colour Swatch
        Box(
            modifier = Modifier
                .size(48.dp)
                .clickable(onClick = onOpenColor)
                .testTag("quick_color_swatch"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (transparentMode) Color.Transparent else Color(primaryColorArgb))
                    .border(2.dp, Color.White.copy(alpha = 0.8f), CircleShape)
            )
        }
        IconButton(onClick = onOpenLayers) {
            Icon(Icons.Filled.Layers, contentDescription = "Layers panel", modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onOpenBrush) {
            Icon(Icons.Filled.Palette, contentDescription = "Brush settings", modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun InspectorPanelContainer(
    ui: StudioUiState,
    activeBrush: BrushPreset,
    allBrushes: List<BrushPreset>,
    importedFonts: List<ImportedFont>,
    allPalettes: List<ColorPalette>,
    viewModel: StudioViewModel,
    onImportImageLayer: () -> Unit,
    onImportReference: () -> Unit,
    onImportFont: () -> Unit,
    showClose: Boolean,
    modifier: Modifier = Modifier
) {
    val project = ui.project ?: return
    val page = viewModel.activePage ?: return
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 10.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = ui.activeInspectorTab.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            if (showClose) {
                IconButton(onClick = { viewModel.toggleInspector(forceOpen = false) }) {
                    Icon(Icons.Filled.Close, contentDescription = "Close panel")
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (ui.activeInspectorTab) {
                InspectorTab.LAYERS -> LayerPanel(page, ui.activeLayerId, viewModel.layerBitmaps, ui.canvasRevision, viewModel, onImportImageLayer)
                InspectorTab.BRUSH -> BrushSettingsPanel(ui.activeTool, activeBrush, allBrushes, ui.eraserSettings, ui.fillSettings, ui.gradientSettings, ui.primaryColorArgb, viewModel)
                InspectorTab.COLOR -> ColorStudioPanel(ui.primaryColorArgb, ui.secondaryColorArgb, ui.previousColorArgb, ui.transparentColorMode, project.recentColors, project.favoriteColors, allPalettes, viewModel)
                InspectorTab.PANELS -> MangaPanelEditor(page, viewModel)
                InspectorTab.TEXT -> TextStudioPanel(page, importedFonts, ui.selectedBubbleId, ui.selectedTextId, viewModel, onImportFont)
                InspectorTab.GUIDES -> GuidesPanel(project.guides, viewModel)
                InspectorTab.CHARACTER -> CharacterGuidePanel(project.characterGuide, viewModel)
                InspectorTab.PAGES -> PageManagerPanel(project, viewModel, onImportReference)
                InspectorTab.HISTORY -> HistoryPanel(ui.historyItems, ui.canUndo, ui.canRedo, viewModel::undo, viewModel::redo)
            }
        }
    }
}
