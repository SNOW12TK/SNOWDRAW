package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CustomBrushEntity
import com.example.data.CustomPaletteEntity
import com.example.data.DefaultBrushes
import com.example.data.DefaultPalettes
import com.example.data.FontLibrary
import com.example.data.ImportedFontEntity
import com.example.data.MangaTemplate
import com.example.data.ProjectIndexEntity
import com.example.data.ProjectStorage
import com.example.data.RecentAssetEntity
import com.example.data.SettingsStore
import com.example.data.StudioDatabase
import com.example.engine.BrushEngine
import com.example.engine.CharacterGuideEngine
import com.example.engine.EraserEngine
import com.example.engine.ExportEngine
import com.example.engine.ExportRequest
import com.example.engine.ExportResult
import com.example.engine.FillAndSelectionEngine
import com.example.engine.GuideEngine
import com.example.engine.HistoryManager
import com.example.engine.HistorySnapshot
import com.example.engine.RenderCompositor
import com.example.model.AppSettings
import com.example.model.BlendModeType
import com.example.model.BodyGender
import com.example.model.BrushCategory
import com.example.model.BrushEngineType
import com.example.model.BrushPreset
import com.example.model.BubbleStyle
import com.example.model.CanvasBgMode
import com.example.model.CanvasPoint
import com.example.model.CharacterGuideConfig
import com.example.model.ColorPalette
import com.example.model.EraserMode
import com.example.model.EraserSettings
import com.example.model.EyeGuideStyle
import com.example.model.FillSettings
import com.example.model.GradientSettings
import com.example.model.GuideConfig
import com.example.model.HairGuideStyle
import com.example.model.HistoryItem
import com.example.model.ImportedFont
import com.example.model.InspectorTab
import com.example.model.LayerMeta
import com.example.model.LayerType
import com.example.model.MangaPage
import com.example.model.MangaPanel
import com.example.model.PanelPoint
import com.example.model.ProjectCategory
import com.example.model.ReadingDirection
import com.example.model.ReferenceImage
import com.example.model.SaveStatus
import com.example.model.SelectionMode
import com.example.model.SpeechBubble
import com.example.model.StorageStats
import com.example.model.StudioProject
import com.example.model.StudioRoute
import com.example.model.TextObject
import com.example.model.ToolType
import com.example.model.TutorialCategory
import com.example.model.VectorEraserSubMode
import com.example.model.VectorStroke
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.floor

data class StudioUiState(
    val route: StudioRoute = StudioRoute.HOME,
    val showNewProjectDialog: Boolean = false,
    val showBrushPopup: Boolean = false,
    val showColorPopup: Boolean = false,
    val showReferences: Boolean = true,
    val fullScreenCanvas: Boolean = false,
    val pageLocked: Boolean = false,
    val viewResetSignal: Int = 0,
    val inspectorOpen: Boolean = false,
    val activeInspectorTab: InspectorTab = InspectorTab.LAYERS,
    val project: StudioProject? = null,
    val activeLayerId: String? = null,
    val activeTool: ToolType = ToolType.PEN,
    val activeBrushId: String = "g_pen",
    val transparentColorMode: Boolean = false,
    val primaryColorArgb: Long = 0xFF14151CL,
    val secondaryColorArgb: Long = 0xFFFFFFFFL,
    val previousColorArgb: Long = 0xFF14151CL,
    val eraserSettings: EraserSettings = EraserSettings(),
    val fillSettings: FillSettings = FillSettings(),
    val gradientSettings: GradientSettings = GradientSettings(),
    val selectionMode: SelectionMode = SelectionMode.RECTANGLE,
    val selectionRect: RectF? = null,
    val selectionPathPoints: List<CanvasPoint> = emptyList(),
    val selectedBubbleId: String? = null,
    val selectedTextId: String? = null,
    val zoomPercent: Float = 100f,
    val canvasRotationDeg: Float = 0f,
    val canvasFlipH: Boolean = false,
    val canvasFlipV: Boolean = false,
    val saveStatus: SaveStatus = SaveStatus.IDLE,
    val lastError: String? = null,
    val toastMessage: String? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val historyItems: List<HistoryItem> = emptyList(),
    val canvasRevision: Int = 0, // bumps whenever bitmaps or scene change to repaint canvas
    val exportBusy: Boolean = false,
    val lastExportResult: ExportResult? = null,
    val recoveryProjectId: String? = null,
    val recoveryProjectName: String? = null,
    val storageStats: StorageStats = StorageStats(),
    val tutorialCategory: TutorialCategory = TutorialCategory.BODY,
    val tutorialPresetIndex: Int = 0,
    val tutorialGender: BodyGender = BodyGender.GIRL
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val db = StudioDatabase.getInstance(application)
    val storage = ProjectStorage(application)
    private val settingsStore = SettingsStore(application)
    private val history = HistoryManager(30)

    private data class RecordedStroke(
        val id: String,
        val points: List<CanvasPoint>,
        val brush: BrushPreset,
        val colorArgb: Long,
        val sizePx: Float,
        val opacity: Float,
        val alphaLock: Boolean,
        val pressureMultiplier: Float,
        val isEraser: Boolean,
        val eraserSettings: EraserSettings?,
        val panelClipCopy: Path?,
        val selClipCopy: Path?,
        val minX: Float,
        val minY: Float,
        val maxX: Float,
        val maxY: Float
    )

    /** Offscreen ARGB_8888 bitmap per layer ID (kept in memory for fast GPU-accelerated rendering). */
    val layerBitmaps = mutableMapOf<String, Bitmap>()
    private val recordedStrokesByLayer = mutableMapOf<String, MutableList<RecordedStroke>>()
    private val layersWithUnrecordedBase = mutableSetOf<String>()
    private var clipboardBitmap: Bitmap? = null
    private var autosaveJob: Job? = null
    private var isDirty = false
    private val fillInProgress = java.util.concurrent.atomic.AtomicBoolean(false)

    private val _ui = MutableStateFlow(StudioUiState())
    val ui: StateFlow<StudioUiState> = _ui.asStateFlow()

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val projectList: StateFlow<List<ProjectIndexEntity>> = db.projectIndexDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val customBrushEntities = db.customBrushDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allBrushes: StateFlow<List<BrushPreset>> = customBrushEntities.combine(
        MutableStateFlow(DefaultBrushes.all)
    ) { entities, defaults ->
        val customMap = entities.mapNotNull { e ->
            runCatching { storage.deserializeBrush(e.jsonData).copy(isFavorite = e.isFavorite) }.getOrNull()
        }
        val customById = customMap.associateBy { it.id }
        val mergedDefaults = defaults.map { d -> customById[d.id] ?: d }
        val addedCustom = customMap.filter { c -> defaults.none { it.id == c.id } }
        mergedDefaults + addedCustom
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DefaultBrushes.all)

    val importedFonts: StateFlow<List<ImportedFont>> = db.importedFontDao().observeAll()
        .combine(MutableStateFlow(FontLibrary.builtInFonts)) { custom, builtIn ->
            builtIn + custom.map {
                ImportedFont(it.id, it.name, it.filePath, isBuiltIn = false, category = it.category)
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, FontLibrary.builtInFonts)

    val allPalettes: StateFlow<List<ColorPalette>> = db.customPaletteDao().observeAll()
        .combine(MutableStateFlow(DefaultPalettes.all)) { custom, defaults ->
            defaults + custom.map { e ->
                ColorPalette(
                    id = e.id,
                    name = e.name,
                    colors = e.colorsCsv.split(",").mapNotNull { s -> s.trim().toLongOrNull() },
                    isCustom = true
                )
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, DefaultPalettes.all)

    val recentBrushIds: StateFlow<List<String>> = db.recentAssetDao().observeByKind("brush")
        .combine(MutableStateFlow(Unit)) { list, _ -> list.map { it.value } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentImagePaths: StateFlow<List<String>> = db.recentAssetDao().observeByKind("image")
        .combine(MutableStateFlow(Unit)) { list, _ -> list.map { it.value }.filter { File(it).exists() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            settings.collect { s ->
                history.maxSteps = s.historyLimit
                restartAutosaveLoop(s)
            }
        }
        viewModelScope.launch {
            val all = db.projectIndexDao().getAll()
            val dirty = all.firstOrNull { it.wasDirtyOnExit }
            if (dirty != null) {
                _ui.update { it.copy(recoveryProjectId = dirty.id, recoveryProjectName = dirty.name) }
            }
            refreshStorageStats()
        }
    }

    val activeBrush: BrushPreset
        get() = allBrushes.value.firstOrNull { it.id == _ui.value.activeBrushId }
            ?: DefaultBrushes.byId("g_pen")

    val activePage: MangaPage?
        get() = _ui.value.project?.let { p ->
            p.pages.firstOrNull { it.id == p.activePageId } ?: p.pages.firstOrNull()
        }

    // ─── NAVIGATION & UI STATE ───
    fun navigate(route: StudioRoute) {
        _ui.update { it.copy(route = route, showBrushPopup = false, showColorPopup = false) }
        if (route == StudioRoute.SETTINGS) refreshStorageStats()
    }

    fun showNewProjectDialog(show: Boolean) {
        _ui.update { it.copy(showNewProjectDialog = show) }
    }

    fun toggleBrushPopup(show: Boolean? = null) {
        _ui.update { it.copy(showBrushPopup = show ?: !it.showBrushPopup, showColorPopup = false) }
    }

    fun toggleColorPopup(show: Boolean? = null) {
        _ui.update { it.copy(showColorPopup = show ?: !it.showColorPopup, showBrushPopup = false) }
    }

    fun toggleInspector(tab: InspectorTab? = null, forceOpen: Boolean? = null) {
        _ui.update { cur ->
            val nextOpen = forceOpen ?: if (tab != null && cur.activeInspectorTab == tab) !cur.inspectorOpen else true
            cur.copy(
                inspectorOpen = nextOpen,
                activeInspectorTab = tab ?: cur.activeInspectorTab,
                showBrushPopup = false,
                showColorPopup = false
            )
        }
    }

    fun toggleFullScreen() = _ui.update { it.copy(fullScreenCanvas = !it.fullScreenCanvas, inspectorOpen = false) }
    fun toggleReferences() = _ui.update { it.copy(showReferences = !it.showReferences) }
    fun clearToast() = _ui.update { it.copy(toastMessage = null, lastError = null) }
    fun dismissRecovery() {
        val id = _ui.value.recoveryProjectId ?: return
        viewModelScope.launch { db.projectIndexDao().setDirty(id, false) }
        _ui.update { it.copy(recoveryProjectId = null, recoveryProjectName = null) }
    }

    // ─── H SECTION: ANATOMY & TUTORIAL LAB ───
    fun openTutorialLab(
        category: TutorialCategory = _ui.value.tutorialCategory,
        presetIndex: Int = 0,
        gender: BodyGender = _ui.value.tutorialGender
    ) {
        _ui.update {
            it.copy(
                route = StudioRoute.TUTORIAL_LAB,
                tutorialCategory = category,
                tutorialPresetIndex = presetIndex,
                tutorialGender = gender,
                showBrushPopup = false,
                showColorPopup = false
            )
        }
    }

    fun updateTutorialSelection(
        category: TutorialCategory = _ui.value.tutorialCategory,
        presetIndex: Int = _ui.value.tutorialPresetIndex,
        gender: BodyGender = _ui.value.tutorialGender
    ) {
        _ui.update {
            it.copy(
                tutorialCategory = category,
                tutorialPresetIndex = presetIndex,
                tutorialGender = gender
            )
        }
    }

    /**
     * Moves a practice sketch and/or anatomy tutorial guide straight into either
     * the currently open Manga Project (as a new Sketch layer) or a brand-new Manga Project.
     */
    fun sendPracticeToManga(
        title: String,
        compositeBitmap: Bitmap,
        addToCurrentProject: Boolean
    ) {
        val existingProj = _ui.value.project
        val existingPage = activePage
        if (addToCurrentProject && existingProj != null && existingPage != null) {
            val newId = UUID.randomUUID().toString()
            val layerBmp = createBlankBitmap(existingProj.widthPx, existingProj.heightPx)
            val c = Canvas(layerBmp)
            val scale = minOf(
                existingProj.widthPx.toFloat() / compositeBitmap.width.coerceAtLeast(1),
                existingProj.heightPx.toFloat() / compositeBitmap.height.coerceAtLeast(1)
            )
            val dw = compositeBitmap.width * scale
            val dh = compositeBitmap.height * scale
            val dst = RectF(
                (existingProj.widthPx - dw) * 0.5f,
                (existingProj.heightPx - dh) * 0.5f,
                (existingProj.widthPx + dw) * 0.5f,
                (existingProj.heightPx + dh) * 0.5f
            )
            c.drawBitmap(compositeBitmap, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            compositeBitmap.recycle()

            layerBitmaps[newId] = layerBmp
            layersWithUnrecordedBase.add(newId)
            val sketchLayer = LayerMeta(
                id = newId,
                name = "H Study: ${title.take(18)}",
                type = LayerType.SKETCH,
                opacity = 0.85f
            )
            val after = existingPage.copy(layers = existingPage.layers + sketchLayer)
            pushHistory(HistorySnapshot.PageMetaDelta("Import H Study", existingPage, after))
            replaceActivePage(after)
            _ui.update {
                it.copy(
                    activeLayerId = newId,
                    route = StudioRoute.WORKSPACE,
                    toastMessage = "Added '$title' to Sketch layer"
                )
            }
            markDirty()
            return
        }

        // Create a fresh Manga Creator Project pre-loaded with the H study on its Sketch layer!
        viewModelScope.launch {
            recycleAllBitmaps()
            clearAllRecordedStrokes(markExistingAsUnrecorded = false)
            history.clear()
            val projId = UUID.randomUUID().toString()
            val pageId = UUID.randomUUID().toString()
            val colorId = UUID.randomUUID().toString()
            val sketchId = UUID.randomUUID().toString()
            val inkId = UUID.randomUUID().toString()
            val w = 1200
            val h = 1600

            val sketchBmp = createBlankBitmap(w, h)
            val c = Canvas(sketchBmp)
            val scale = minOf(
                w.toFloat() / compositeBitmap.width.coerceAtLeast(1),
                h.toFloat() / compositeBitmap.height.coerceAtLeast(1)
            )
            val dw = compositeBitmap.width * scale
            val dh = compositeBitmap.height * scale
            val dst = RectF((w - dw) * 0.5f, (h - dh) * 0.5f, (w + dw) * 0.5f, (h + dh) * 0.5f)
            c.drawBitmap(compositeBitmap, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            compositeBitmap.recycle()

            layerBitmaps[colorId] = createBlankBitmap(w, h)
            layerBitmaps[sketchId] = sketchBmp
            layersWithUnrecordedBase.add(sketchId)
            layerBitmaps[inkId] = createBlankBitmap(w, h)

            val layers = listOf(
                LayerMeta(id = colorId, name = "Base Colours", type = LayerType.COLOUR),
                LayerMeta(id = sketchId, name = "H Study: ${title.take(18)}", type = LayerType.SKETCH, opacity = 0.72f),
                LayerMeta(id = inkId, name = "Line Art", type = LayerType.INK)
            )
            val page = MangaPage(
                id = pageId,
                name = "Page 1",
                chapterName = "Chapter 1",
                orderIndex = 0,
                canvasBgMode = CanvasBgMode.WHITE,
                bgColorArgb = 0xFFFFFFFFL,
                layers = layers
            )
            val project = StudioProject(
                id = projId,
                name = "Manga — ${title.take(20)}",
                category = ProjectCategory.MANGA,
                widthPx = w,
                heightPx = h,
                dpi = 300,
                readingDirection = ReadingDirection.RTL,
                pages = listOf(page),
                activePageId = pageId,
                recentColors = listOf(0xFF14151CL, 0xFF7C6AF6L, 0xFFE85670L, 0xFF2EC5E6L, 0xFFF7CDB8L, 0xFFFFFFFFL)
            )
            _ui.update {
                it.copy(
                    project = project,
                    activeLayerId = inkId,
                    route = StudioRoute.WORKSPACE,
                    zoomPercent = 100f,
                    canvasRotationDeg = 0f,
                    canvasFlipH = false,
                    canvasFlipV = false,
                    selectionRect = null,
                    selectionPathPoints = emptyList(),
                    canvasRevision = it.canvasRevision + 1,
                    saveStatus = SaveStatus.IDLE,
                    toastMessage = "Created Manga project with '$title' on Sketch layer"
                )
            }
            markDirty()
            saveCurrentProject(silent = true)
        }
    }

    // ─── PROJECT LIFECYCLE ───
    fun createProject(
        name: String,
        category: ProjectCategory,
        widthPx: Int,
        heightPx: Int,
        dpi: Int,
        bgMode: CanvasBgMode,
        bgColorArgb: Long = 0xFFFFFFFFL,
        readingDirection: ReadingDirection = ReadingDirection.RTL,
        template: MangaTemplate? = null
    ) {
        viewModelScope.launch {
            recycleAllBitmaps()
            clearAllRecordedStrokes(markExistingAsUnrecorded = false)
            history.clear()
            val projId = UUID.randomUUID().toString()
            val pageId = UUID.randomUUID().toString()
            val sketchId = UUID.randomUUID().toString()
            val inkId = UUID.randomUUID().toString()
            val colorId = UUID.randomUUID().toString()

            val panels = template?.builder?.invoke().orEmpty()
            val layers = listOf(
                LayerMeta(id = colorId, name = "Base Colours", type = LayerType.COLOUR),
                LayerMeta(id = sketchId, name = "Sketch", type = LayerType.SKETCH, opacity = 0.65f),
                LayerMeta(id = inkId, name = "Line Art", type = LayerType.INK)
            )
            layers.forEach { layerBitmaps[it.id] = createBlankBitmap(widthPx, heightPx) }

            val page = MangaPage(
                id = pageId,
                name = "Page 1",
                chapterName = "Chapter 1",
                orderIndex = 0,
                canvasBgMode = bgMode,
                bgColorArgb = bgColorArgb,
                layers = layers,
                panels = panels,
                activePanelId = panels.firstOrNull()?.id,
                clipToActivePanel = panels.isNotEmpty()
            )
            val project = StudioProject(
                id = projId,
                name = name.trim().ifBlank { category.label },
                category = category,
                widthPx = widthPx.coerceIn(300, 4096),
                heightPx = heightPx.coerceIn(300, 4096),
                dpi = dpi,
                readingDirection = readingDirection,
                pages = listOf(page),
                activePageId = pageId,
                recentColors = listOf(0xFF14151CL, 0xFF7C6AF6L, 0xFFE85670L, 0xFF2EC5E6L, 0xFFF7CDB8L, 0xFFFFFFFFL)
            )

            _ui.update {
                it.copy(
                    project = project,
                    activeLayerId = inkId,
                    route = StudioRoute.WORKSPACE,
                    showNewProjectDialog = false,
                    zoomPercent = 100f,
                    canvasRotationDeg = 0f,
                    canvasFlipH = false,
                    canvasFlipV = false,
                    selectionRect = null,
                    selectionPathPoints = emptyList(),
                    canvasRevision = it.canvasRevision + 1,
                    saveStatus = SaveStatus.IDLE
                )
            }
            markDirty()
            saveCurrentProject(silent = true)
        }
    }

    fun openProject(projectId: String) {
        viewModelScope.launch {
            _ui.update { it.copy(saveStatus = SaveStatus.SAVING) }
            val result = storage.loadProject(projectId)
            result.onSuccess { (project, loadedBitmaps) ->
                recycleAllBitmaps()
                history.clear()
                layerBitmaps.putAll(loadedBitmaps)
                clearAllRecordedStrokes(markExistingAsUnrecorded = true)
                // Guarantee every non-vector/non-group layer has a mutable bitmap
                project.pages.forEach { pg ->
                    pg.layers.forEach { l ->
                        if (l.type != LayerType.VECTOR && l.type != LayerType.GROUP && !layerBitmaps.containsKey(l.id)) {
                            layerBitmaps[l.id] = createBlankBitmap(project.widthPx, project.heightPx)
                        }
                    }
                }
                val page = project.pages.firstOrNull { it.id == project.activePageId } ?: project.pages.firstOrNull()
                val activeLayer = page?.layers?.lastOrNull { it.type != LayerType.GROUP }?.id
                _ui.update {
                    it.copy(
                        project = project,
                        activeLayerId = activeLayer,
                        route = StudioRoute.WORKSPACE,
                        zoomPercent = 100f,
                        canvasRotationDeg = 0f,
                        saveStatus = SaveStatus.SAVED,
                        recoveryProjectId = if (it.recoveryProjectId == projectId) null else it.recoveryProjectId,
                        canvasRevision = it.canvasRevision + 1,
                        canUndo = false,
                        canRedo = false,
                        historyItems = emptyList()
                    )
                }
                isDirty = false
                db.projectIndexDao().setDirty(projectId, true)
            }.onFailure { err ->
                _ui.update { it.copy(saveStatus = SaveStatus.FAILED, lastError = "Open failed: ${err.message}") }
            }
        }
    }

    fun saveCurrentProject(silent: Boolean = false) {
        val project = _ui.value.project ?: return
        viewModelScope.launch {
            _ui.update { it.copy(saveStatus = SaveStatus.SAVING) }
            val thumbs = mutableMapOf<String, Bitmap>()
            withContext(Dispatchers.Default) {
                project.pages.forEach { pg ->
                    runCatching { generateThumbnail(project, pg, 240) }.getOrNull()?.let { thumbs[pg.id] = it }
                }
            }
            val updated = project.copy(updatedAt = System.currentTimeMillis(), wasDirtyOnExit = false)
            val res = storage.saveProject(updated, layerBitmaps.toMap(), thumbs)
            thumbs.values.forEach { it.recycle() }
            res.onSuccess {
                val activeThumb = storage.thumbPngFile(updated.id, updated.activePageId).absolutePath
                db.projectIndexDao().upsert(
                    ProjectIndexEntity(
                        id = updated.id,
                        name = updated.name,
                        category = updated.category.name,
                        widthPx = updated.widthPx,
                        heightPx = updated.heightPx,
                        dpi = updated.dpi,
                        pageCount = updated.pages.size,
                        thumbnailPath = activeThumb,
                        updatedAt = updated.updatedAt,
                        createdAt = updated.createdAt,
                        wasDirtyOnExit = false
                    )
                )
                isDirty = false
                _ui.update {
                    it.copy(
                        project = updated,
                        saveStatus = SaveStatus.SAVED,
                        toastMessage = if (silent) it.toastMessage else "Project saved"
                    )
                }
            }.onFailure { err ->
                _ui.update {
                    it.copy(
                        saveStatus = SaveStatus.FAILED,
                        lastError = "Save failed: ${err.message}"
                    )
                }
            }
        }
    }

    fun renameProject(projectId: String, newName: String) {
        val trimmed = newName.trim().ifBlank { return }
        viewModelScope.launch {
            db.projectIndexDao().rename(projectId, trimmed, System.currentTimeMillis())
            if (_ui.value.project?.id == projectId) {
                _ui.update { it.copy(project = it.project?.copy(name = trimmed)) }
                markDirty()
                saveCurrentProject(silent = true)
            }
        }
    }

    fun duplicateProject(projectId: String, sourceName: String) {
        viewModelScope.launch {
            val newId = UUID.randomUUID().toString()
            storage.duplicateProject(projectId, newId, "$sourceName Copy").onSuccess { copy ->
                db.projectIndexDao().upsert(
                    ProjectIndexEntity(
                        id = copy.id,
                        name = copy.name,
                        category = copy.category.name,
                        widthPx = copy.widthPx,
                        heightPx = copy.heightPx,
                        dpi = copy.dpi,
                        pageCount = copy.pages.size,
                        thumbnailPath = storage.thumbPngFile(copy.id, copy.activePageId).absolutePath,
                        updatedAt = copy.updatedAt,
                        createdAt = copy.createdAt,
                        wasDirtyOnExit = false
                    )
                )
                _ui.update { it.copy(toastMessage = "Duplicated '${copy.name}'") }
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            storage.deleteProject(projectId)
            db.projectIndexDao().deleteById(projectId)
            if (_ui.value.project?.id == projectId) {
                recycleAllBitmaps()
                clearAllRecordedStrokes(markExistingAsUnrecorded = false)
                _ui.update { it.copy(project = null, route = StudioRoute.HOME) }
            }
            refreshStorageStats()
        }
    }

    fun resizeCanvas(newWidth: Int, newHeight: Int, cropMode: Boolean) {
        val project = _ui.value.project ?: return
        val w = newWidth.coerceIn(300, 4096)
        val h = newHeight.coerceIn(300, 4096)
        if (w == project.widthPx && h == project.heightPx) return
        val updatedBitmaps = mutableMapOf<String, Bitmap>()
        layerBitmaps.forEach { (id, old) ->
            val next = if (cropMode) {
                val out = createBlankBitmap(w, h)
                val c = Canvas(out)
                c.drawBitmap(old, 0f, 0f, null)
                out
            } else {
                Bitmap.createScaledBitmap(old, w, h, true).copy(Bitmap.Config.ARGB_8888, true)
            }
            updatedBitmaps[id] = next
            if (!old.isRecycled) old.recycle()
        }
        layerBitmaps.clear()
        layerBitmaps.putAll(updatedBitmaps)
        clearAllRecordedStrokes(markExistingAsUnrecorded = true)
        _ui.update {
            it.copy(
                project = project.copy(widthPx = w, heightPx = h),
                canvasRevision = it.canvasRevision + 1,
                toastMessage = if (cropMode) "Canvas cropped to ${w}×${h}" else "Canvas resized to ${w}×${h}"
            )
        }
        markDirty()
    }

    // ─── TOOL & BRUSH CONTROL ───
    fun selectTool(tool: ToolType) {
        _ui.update { cur ->
            val autoBrush = when (tool) {
                ToolType.PEN -> if (cur.activeBrushId in listOf("g_pen", "mapping_pen", "dip_pen", "technical_pen", "smooth_inking_pen", "calligraphy_pen", "fine_liner", "thick_liner", "hair_strand_pen", "sharp_hair_tips", "hard_shadow_pen")) cur.activeBrushId else "g_pen"
                ToolType.PENCIL -> if (cur.activeBrushId.contains("pencil") || cur.activeBrushId.contains("hair") || cur.activeBrushId.contains("hatch")) cur.activeBrushId else "anime_hair_pencil"
                ToolType.AIRBRUSH -> if (cur.activeBrushId.startsWith("air_")) cur.activeBrushId else "air_soft"
                else -> cur.activeBrushId
            }
            cur.copy(activeTool = tool, activeBrushId = autoBrush, transparentColorMode = if (tool == ToolType.ERASER) cur.transparentColorMode else cur.transparentColorMode)
        }
    }

    fun selectBrush(brushId: String, openPopup: Boolean = false) {
        val b = allBrushes.value.firstOrNull { it.id == brushId } ?: return
        _ui.update {
            it.copy(
                activeBrushId = brushId,
                activeTool = if (it.activeTool in listOf(ToolType.PEN, ToolType.PENCIL, ToolType.BRUSH, ToolType.AIRBRUSH)) b.defaultTool else b.defaultTool,
                showBrushPopup = openPopup || it.showBrushPopup
            )
        }
        viewModelScope.launch {
            db.recentAssetDao().upsert(RecentAssetEntity("brush_$brushId", "brush", brushId, System.currentTimeMillis()))
        }
    }

    fun updateActiveBrush(transform: (BrushPreset) -> BrushPreset) {
        val cur = activeBrush
        val updated = transform(cur)
        saveBrushPreset(updated, silent = true)
    }

    fun saveBrushPreset(brush: BrushPreset, silent: Boolean = false) {
        viewModelScope.launch {
            val json = storage.serializeBrush(brush)
            db.customBrushDao().upsert(
                CustomBrushEntity(
                    id = brush.id,
                    name = brush.name,
                    category = brush.category.name,
                    jsonData = json,
                    isFavorite = brush.isFavorite,
                    isImported = brush.isImported,
                    updatedAt = System.currentTimeMillis()
                )
            )
            if (!silent) _ui.update { it.copy(toastMessage = "Saved brush '${brush.name}'") }
        }
    }

    fun toggleBrushFavorite(brush: BrushPreset) {
        saveBrushPreset(brush.copy(isFavorite = !brush.isFavorite), silent = true)
    }

    fun duplicateBrush(brush: BrushPreset): BrushPreset {
        val copy = brush.copy(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = "${brush.name} Copy",
            isCustom = true,
            isImported = false
        )
        saveBrushPreset(copy)
        return copy
    }

    fun deleteCustomBrush(brush: BrushPreset) {
        if (!brush.isCustom && !brush.isImported) return
        viewModelScope.launch {
            db.customBrushDao().deleteById(brush.id)
            if (_ui.value.activeBrushId == brush.id) {
                _ui.update { it.copy(activeBrushId = "g_pen") }
            }
            _ui.update { it.copy(toastMessage = "Deleted '${brush.name}'") }
        }
    }

    fun importBrushTipPng(uri: Uri, name: String, category: BrushCategory, sizePx: Float, spacing: Float, scatter: Float) {
        viewModelScope.launch {
            runCatching {
                val dest = File(storage.brushesDir, "tip_${UUID.randomUUID().toString().take(8)}.png")
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                    val bmp = BitmapFactory.decodeStream(input) ?: error("Invalid PNG/image brush tip.")
                    FileOutputStream(dest).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
                    bmp.recycle()
                } ?: error("Could not read selected file.")
                val preset = BrushPreset(
                    id = "imp_${UUID.randomUUID().toString().take(8)}",
                    name = name.trim().ifBlank { "Imported Tip" },
                    category = category,
                    engineType = BrushEngineType.CUSTOM_TIP_PNG,
                    sizePx = sizePx,
                    spacing = spacing,
                    scatter = scatter,
                    isCustom = true,
                    isImported = true,
                    tipImagePath = dest.absolutePath,
                    description = "Custom imported PNG brush tip."
                )
                saveBrushPreset(preset, silent = true)
                BrushEngine.clearTipCache()
                _ui.update { it.copy(activeBrushId = preset.id, toastMessage = "Imported '${preset.name}'") }
            }.onFailure { err ->
                _ui.update { it.copy(lastError = "Brush import failed: ${err.message}") }
            }
        }
    }

    fun importBrushJson(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val raw = getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Could not read preset file.")
                val parsed = storage.deserializeBrush(raw).copy(
                    id = "imp_${UUID.randomUUID().toString().take(8)}",
                    isCustom = true,
                    isImported = true
                )
                saveBrushPreset(parsed, silent = true)
                _ui.update { it.copy(activeBrushId = parsed.id, toastMessage = "Imported preset '${parsed.name}'") }
            }.onFailure { err ->
                _ui.update { it.copy(lastError = "Preset import failed: ${err.message}") }
            }
        }
    }

    fun exportBrushJson(brush: BrushPreset): File? = runCatching {
        val out = File(storage.exportsCacheDir, "${brush.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.json")
        out.writeText(storage.serializeBrush(brush))
        out
    }.getOrNull()

    fun toggleTransparentColorMode() = _ui.update { it.copy(transparentColorMode = !it.transparentColorMode) }
    fun updateEraser(transform: (EraserSettings) -> EraserSettings) = _ui.update { it.copy(eraserSettings = transform(it.eraserSettings)) }
    fun updateFillSettings(transform: (FillSettings) -> FillSettings) = _ui.update { it.copy(fillSettings = transform(it.fillSettings)) }
    fun updateGradientSettings(transform: (GradientSettings) -> GradientSettings) = _ui.update { it.copy(gradientSettings = transform(it.gradientSettings)) }
    fun selectSelectionMode(mode: SelectionMode) = _ui.update { it.copy(selectionMode = mode) }

    // ─── COLOR CONTROLS ───
    fun setPrimaryColor(argb: Long) {
        _ui.update { cur ->
            val proj = cur.project?.let { p ->
                val recent = (listOf(argb) + p.recentColors.filter { it != argb }).take(16)
                p.copy(recentColors = recent)
            }
            cur.copy(
                previousColorArgb = if (cur.primaryColorArgb != argb) cur.primaryColorArgb else cur.previousColorArgb,
                primaryColorArgb = argb,
                transparentColorMode = false,
                project = proj
            )
        }
    }

    fun swapColors() = _ui.update {
        it.copy(primaryColorArgb = it.secondaryColorArgb, secondaryColorArgb = it.primaryColorArgb)
    }

    fun toggleFavoriteColor(argb: Long) {
        val p = _ui.value.project ?: return
        val next = if (argb in p.favoriteColors) p.favoriteColors - argb else p.favoriteColors + argb
        _ui.update { it.copy(project = p.copy(favoriteColors = next)) }
        markDirty()
    }

    fun saveCustomPalette(name: String, colors: List<Long>) {
        viewModelScope.launch {
            db.customPaletteDao().upsert(
                CustomPaletteEntity(
                    id = UUID.randomUUID().toString(),
                    name = name.trim().ifBlank { "My Palette" },
                    colorsCsv = colors.joinToString(","),
                    createdAt = System.currentTimeMillis()
                )
            )
            _ui.update { it.copy(toastMessage = "Saved palette '$name'") }
        }
    }

    fun pickColorFromCanvas(x: Float, y: Float) {
        val proj = _ui.value.project ?: return
        val pg = activePage ?: return
        val ix = x.toInt().coerceIn(0, proj.widthPx - 1)
        val iy = y.toInt().coerceIn(0, proj.heightPx - 1)
        val composite = Bitmap.createBitmap(proj.widthPx, proj.heightPx, Bitmap.Config.ARGB_8888)
        RenderCompositor.renderPage(
            getApplication(), Canvas(composite), proj.widthPx, proj.heightPx,
            pg, layerBitmaps, allBrushes.value, importedFonts.value, includeGuides = false
        )
        val color = composite.getPixel(ix, iy).toLong() and 0xFFFFFFFFL
        composite.recycle()
        setPrimaryColor(color)
        _ui.update { it.copy(toastMessage = "Picked #${Integer.toHexString((color and 0xFFFFFF).toInt()).uppercase().padStart(6, '0')}") }
    }

    // ─── DRAWING & CANVAS OPERATIONS ───
    fun activePanelClipPath(): Path? {
        val proj = _ui.value.project ?: return null
        val pg = activePage ?: return null
        if (!pg.clipToActivePanel || pg.panels.isEmpty()) return null
        val panel = pg.panels.firstOrNull { it.id == pg.activePanelId && it.clipDrawing } ?: return null
        return RenderCompositor.buildPanelPath(panel, proj.widthPx.toFloat(), proj.heightPx.toFloat())
    }

    fun activeSelectionPath(): Path? {
        val rect = _ui.value.selectionRect
        val pts = _ui.value.selectionPathPoints
        if (rect != null && rect.width() > 2f && rect.height() > 2f) {
            return Path().apply {
                when (_ui.value.selectionMode) {
                    SelectionMode.ELLIPSE -> addOval(rect, Path.Direction.CW)
                    else -> addRect(rect, Path.Direction.CW)
                }
            }
        }
        if (pts.size >= 3) {
            return Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                close()
            }
        }
        return null
    }

    fun commitStroke(rawPoints: List<CanvasPoint>, isStylusEraser: Boolean = false) {
        val proj = _ui.value.project ?: return
        val pg = activePage ?: return
        val layerId = _ui.value.activeLayerId ?: return
        val layer = pg.layers.firstOrNull { it.id == layerId } ?: return
        if (layer.locked || layer.type == LayerType.GROUP) {
            _ui.update { it.copy(toastMessage = "Active layer is locked") }
            return
        }
        if (rawPoints.isEmpty()) return

        val isErasing = isStylusEraser || _ui.value.activeTool == ToolType.ERASER || _ui.value.transparentColorMode
        val brush = activeBrush
        val wf = proj.widthPx.toFloat()
        val hf = proj.heightPx.toFloat()
        val snappedPts = rawPoints.mapIndexed { idx, pt ->
            GuideEngine.snapPoint(pt, if (idx > 0) rawPoints.first() else null, proj.guides, wf, hf)
        }
        val mirroredLists = GuideEngine.expandSymmetry(snappedPts, proj.guides, wf, hf)
        val panelClip = activePanelClipPath()
        val selClip = activeSelectionPath()

        if (layer.type == LayerType.VECTOR) {
            val before = pg
            val isInstantErase = isErasing && !_ui.value.transparentColorMode && _ui.value.eraserSettings.mode == EraserMode.INSTANT_STROKE
            val nextStrokes = if (isErasing && (_ui.value.eraserSettings.mode == EraserMode.VECTOR || isInstantErase)) {
                EraserEngine.eraseVectorStrokes(
                    pg.vectorStrokes,
                    layerId,
                    snappedPts,
                    if (isInstantErase) maxOf(16f, _ui.value.eraserSettings.sizePx * 0.7f) else _ui.value.eraserSettings.sizePx,
                    if (isInstantErase) VectorEraserSubMode.WHOLE_STROKE else _ui.value.eraserSettings.vectorSubMode
                )
            } else {
                pg.vectorStrokes + mirroredLists.map { pts ->
                    VectorStroke(
                        id = UUID.randomUUID().toString(),
                        layerId = layerId,
                        brushId = brush.id,
                        colorArgb = _ui.value.primaryColorArgb,
                        sizePx = if (isErasing) _ui.value.eraserSettings.sizePx else brush.sizePx,
                        opacity = if (isErasing) _ui.value.eraserSettings.opacity else brush.opacity,
                        points = pts,
                        isEraser = isErasing
                    )
                }
            }
            if (isInstantErase && nextStrokes.size == pg.vectorStrokes.size) {
                return
            }
            val after = pg.copy(vectorStrokes = nextStrokes)
            pushHistory(
                HistorySnapshot.PageMetaDelta(
                    if (isInstantErase) "Instant Erase" else if (isErasing) "Vector Erase" else "${brush.name} Stroke",
                    before,
                    after
                )
            )
            replaceActivePage(after)
            return
        }

        // Smart one-tap Instant Erase on raster layers:
        // Tier 1: Exact single-stroke deletion via RecordedStroke dirty-rect replay (keeps crossing lines 100% intact!)
        // Tier 2: Safe, ultra-fast local bounded fallback for imported/loaded/filled artwork.
        val isInstantRasterErase = isErasing && !_ui.value.transparentColorMode && _ui.value.eraserSettings.mode == EraserMode.INSTANT_STROKE
        if (isInstantRasterErase) {
            val bmp = layerBitmaps[layerId] ?: return
            val targetPt = rawPoints.last()
            val hitRadius = maxOf(24f, _ui.value.eraserSettings.sizePx * 0.7f)
            val pageId = pg.id

            // Tier 1: exact single stroke removal
            if (layerId !in layersWithUnrecordedBase) {
                val strokeList = recordedStrokesByLayer[layerId]
                val hitIndex = if (strokeList != null) findBestRecordedStrokeIndex(strokeList, targetPt.x, targetPt.y, hitRadius) else -1
                if (strokeList != null && hitIndex >= 0) {
                    val beforeStrokes = strokeList.toList()
                    val removed = strokeList[hitIndex]
                    val afterStrokes = beforeStrokes.toMutableList().apply { removeAt(hitIndex) }
                    recordedStrokesByLayer[layerId] = afterStrokes.toMutableList()

                    val pad = maxOf(removed.sizePx * 2.2f + 16f, 24f)
                    val rx = floor(removed.minX - pad).toInt().coerceIn(0, bmp.width - 1)
                    val ry = floor(removed.minY - pad).toInt().coerceIn(0, bmp.height - 1)
                    val rRight = ceil(removed.maxX + pad).toInt().coerceIn(rx + 1, bmp.width)
                    val rBottom = ceil(removed.maxY + pad).toInt().coerceIn(ry + 1, bmp.height)
                    val rw = (rRight - rx).coerceAtLeast(1)
                    val rh = (rBottom - ry).coerceAtLeast(1)
                    val beforePatch = Bitmap.createBitmap(bmp, rx, ry, rw, rh)
                    val afterPatch = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
                    val pc = Canvas(afterPatch)
                    pc.translate(-rx.toFloat(), -ry.toFloat())
                    for (s in afterStrokes) {
                        val sp = maxOf(s.sizePx * 2.0f + 12f, 20f)
                        if (s.maxX + sp < rx || s.minX - sp > rRight || s.maxY + sp < ry || s.minY - sp > rBottom) continue
                        if (s.isEraser && s.eraserSettings != null) {
                            val sSel = if (s.selClipCopy != null && s.eraserSettings.mode != EraserMode.SELECTION) {
                                pc.save().also { pc.clipPath(s.selClipCopy) }
                            } else -1
                            EraserEngine.eraseRasterStroke(
                                targetBitmap = afterPatch,
                                points = s.points,
                                settings = s.eraserSettings,
                                activeBrush = s.brush,
                                selectionClip = s.selClipCopy,
                                panelClip = s.panelClipCopy,
                                overrideCanvas = pc
                            )
                            if (sSel >= 0) pc.restoreToCount(sSel)
                        } else {
                            val sPanel = if (s.panelClipCopy != null) pc.save().also { pc.clipPath(s.panelClipCopy) } else -1
                            val sSel = if (s.selClipCopy != null) pc.save().also { pc.clipPath(s.selClipCopy) } else -1
                            BrushEngine.renderStroke(
                                canvas = pc,
                                rawPoints = s.points,
                                brush = s.brush,
                                colorArgb = s.colorArgb,
                                overrideSizePx = s.sizePx,
                                overrideOpacity = s.opacity,
                                eraseMode = false,
                                alphaLock = s.alphaLock,
                                pressureMultiplier = s.pressureMultiplier
                            )
                            if (sSel >= 0) pc.restoreToCount(sSel)
                            if (sPanel >= 0) pc.restoreToCount(sPanel)
                        }
                    }

                    val targetCanvas = Canvas(bmp)
                    val srcPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC) }
                    targetCanvas.drawBitmap(afterPatch, rx.toFloat(), ry.toFloat(), srcPaint)
                    pushHistory(
                        HistorySnapshot.BitmapDelta(
                            label = "Instant Erase",
                            pageId = pageId,
                            layerId = layerId,
                            before = beforePatch,
                            after = afterPatch,
                            offsetX = rx,
                            offsetY = ry,
                            isFullReplace = false,
                            onUndoExtra = { recordedStrokesByLayer[layerId] = beforeStrokes.toMutableList() },
                            onRedoExtra = { recordedStrokesByLayer[layerId] = afterStrokes.toMutableList() }
                        )
                    )
                    bumpRevision()
                    markDirty()
                    return
                }
            }

            // Tier 2: safe local bounded fallback for flattened/reopened/imported raster art
            val effectiveClip = when {
                panelClip != null && selClip != null -> Path(panelClip).apply { op(selClip, Path.Op.INTERSECT) }
                panelClip != null -> panelClip
                else -> selClip
            }
            val tapRadius = maxOf(14f, _ui.value.eraserSettings.sizePx * 0.55f).toInt().coerceIn(8, 36)
            // Faithfully honor user tolerance (no hidden clamp up to 28!)
            val tol = _ui.value.eraserSettings.areaTolerance.coerceIn(4, 100)
            val maxR = maxOf(96f, _ui.value.eraserSettings.sizePx * 4f).toInt().coerceIn(72, 180)
            val pt = targetPt
            viewModelScope.launch(Dispatchers.Default) {
                val outcome = FillAndSelectionEngine.instantEraseStroke(
                    target = bmp,
                    tapX = pt.x.toInt(),
                    tapY = pt.y.toInt(),
                    tapRadiusPx = tapRadius,
                    tolerance = tol,
                    clipPath = effectiveClip,
                    maxRadiusPx = maxR
                )
                withContext(Dispatchers.Main) {
                    when (outcome) {
                        is FillAndSelectionEngine.InstantEraseResult.Erased -> {
                            pushHistory(
                                HistorySnapshot.BitmapDelta(
                                    label = "Instant Erase",
                                    pageId = pageId,
                                    layerId = layerId,
                                    before = outcome.beforePatch,
                                    after = outcome.afterPatch,
                                    offsetX = outcome.offsetX,
                                    offsetY = outcome.offsetY,
                                    isFullReplace = false
                                )
                            )
                            bumpRevision()
                            markDirty()
                        }
                        FillAndSelectionEngine.InstantEraseResult.TooLargeSafetyAbort -> {
                            _ui.update { it.copy(toastMessage = "Too large to instant-erase — zoom in or use Hard/Soft Eraser") }
                        }
                        FillAndSelectionEngine.InstantEraseResult.NoInkHit -> Unit
                    }
                }
            }
            return
        }

        // Raster-based layer commit with dirty-rect delta undo snapshot
        val bmp = layerBitmaps.getOrPut(layerId) { createBlankBitmap(proj.widthPx, proj.heightPx) }
        val isAreaErase = isErasing && _ui.value.eraserSettings.mode == EraserMode.AREA
        if (isAreaErase) {
            clearRecordedStrokesForLayer(layerId, hasUnrecordedPixels = true)
        }
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        mirroredLists.forEach { list ->
            list.forEach { p ->
                if (p.x < minX) minX = p.x
                if (p.y < minY) minY = p.y
                if (p.x > maxX) maxX = p.x
                if (p.y > maxY) maxY = p.y
            }
        }
        val toolRadius = if (isErasing) maxOf(_ui.value.eraserSettings.sizePx, brush.sizePx) else brush.sizePx
        val pad = maxOf(toolRadius * 2.5f + 48f, 64f)
        val rx = if (minX.isFinite()) floor(minX - pad).toInt().coerceIn(0, bmp.width - 1) else 0
        val ry = if (minY.isFinite()) floor(minY - pad).toInt().coerceIn(0, bmp.height - 1) else 0
        val rRight = if (maxX.isFinite()) ceil(maxX + pad).toInt().coerceIn(rx + 1, bmp.width) else bmp.width
        val rBottom = if (maxY.isFinite()) ceil(maxY + pad).toInt().coerceIn(ry + 1, bmp.height) else bmp.height
        val rw = (rRight - rx).coerceAtLeast(1)
        val rh = (rBottom - ry).coerceAtLeast(1)
        val useFullReplace = isAreaErase ||
            !minX.isFinite() ||
            (rw == bmp.width && rh == bmp.height) ||
            (rw.toLong() * rh.toLong()) > (bmp.width.toLong() * bmp.height.toLong() * 65L / 100L)

        val beforeBmp = if (useFullReplace) {
            bmp.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            Bitmap.createBitmap(bmp, rx, ry, rw, rh)
        }
        val canvas = Canvas(bmp)
        val savePanel = if (panelClip != null) canvas.save().also { canvas.clipPath(panelClip) } else -1
        val saveSel = if (selClip != null && !(_ui.value.activeTool == ToolType.ERASER && _ui.value.eraserSettings.mode == EraserMode.SELECTION)) {
            canvas.save().also { canvas.clipPath(selClip) }
        } else -1

        val effectiveEraserSettings = if (_ui.value.transparentColorMode) {
            _ui.value.eraserSettings.copy(mode = EraserMode.TRANSPARENT_MODE, sizePx = brush.sizePx)
        } else {
            _ui.value.eraserSettings
        }
        val pressureMult = settings.value.pressureSensitivity

        val label = if (isErasing) {
            mirroredLists.forEach { pts ->
                EraserEngine.eraseRasterStroke(
                    targetBitmap = bmp,
                    points = pts,
                    settings = effectiveEraserSettings,
                    activeBrush = brush,
                    selectionClip = selClip,
                    panelClip = null // already clipped above
                )
            }
            "${_ui.value.eraserSettings.mode.label} Erase"
        } else {
            mirroredLists.forEach { pts ->
                BrushEngine.renderStroke(
                    canvas = canvas,
                    rawPoints = pts,
                    brush = brush,
                    colorArgb = _ui.value.primaryColorArgb,
                    overrideSizePx = brush.sizePx,
                    overrideOpacity = brush.opacity,
                    eraseMode = false,
                    alphaLock = layer.alphaLock,
                    pressureMultiplier = pressureMult
                )
            }
            "${brush.name} Stroke"
        }

        if (saveSel >= 0) canvas.restoreToCount(saveSel)
        if (savePanel >= 0) canvas.restoreToCount(savePanel)

        val addedRecorded = mutableListOf<RecordedStroke>()
        if (!isAreaErase && layerId !in layersWithUnrecordedBase) {
            val panelCopy = panelClip?.let { Path(it) }
            val selCopy = selClip?.let { Path(it) }
            val list = recordedStrokesByLayer.getOrPut(layerId) { mutableListOf() }
            mirroredLists.forEach { pts ->
                if (pts.isEmpty()) return@forEach
                var sMinX = Float.POSITIVE_INFINITY
                var sMinY = Float.POSITIVE_INFINITY
                var sMaxX = Float.NEGATIVE_INFINITY
                var sMaxY = Float.NEGATIVE_INFINITY
                pts.forEach { p ->
                    if (p.x < sMinX) sMinX = p.x
                    if (p.y < sMinY) sMinY = p.y
                    if (p.x > sMaxX) sMaxX = p.x
                    if (p.y > sMaxY) sMaxY = p.y
                }
                val rec = RecordedStroke(
                    id = UUID.randomUUID().toString(),
                    points = pts.toList(),
                    brush = brush,
                    colorArgb = _ui.value.primaryColorArgb,
                    sizePx = if (isErasing) effectiveEraserSettings.sizePx else brush.sizePx,
                    opacity = if (isErasing) effectiveEraserSettings.opacity else brush.opacity,
                    alphaLock = layer.alphaLock,
                    pressureMultiplier = pressureMult,
                    isEraser = isErasing,
                    eraserSettings = if (isErasing) effectiveEraserSettings else null,
                    panelClipCopy = panelCopy,
                    selClipCopy = selCopy,
                    minX = sMinX,
                    minY = sMinY,
                    maxX = sMaxX,
                    maxY = sMaxY
                )
                list.add(rec)
                addedRecorded.add(rec)
            }
            if (list.size > 250) {
                // Once a layer exceeds 250 live strokes, bake older history cleanly so replay never lies
                clearRecordedStrokesForLayer(layerId, hasUnrecordedPixels = true)
            }
        }
        val addedIds = if (addedRecorded.isNotEmpty()) addedRecorded.map { it.id }.toSet() else emptySet()

        val afterBmp = if (useFullReplace) {
            bmp.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            Bitmap.createBitmap(bmp, rx, ry, rw, rh)
        }
        pushHistory(
            HistorySnapshot.BitmapDelta(
                label = label,
                pageId = pg.id,
                layerId = layerId,
                before = beforeBmp,
                after = afterBmp,
                offsetX = if (useFullReplace) 0 else rx,
                offsetY = if (useFullReplace) 0 else ry,
                isFullReplace = useFullReplace,
                onUndoExtra = if (addedIds.isNotEmpty()) {
                    { recordedStrokesByLayer[layerId]?.removeAll { it.id in addedIds } }
                } else null,
                onRedoExtra = if (addedRecorded.isNotEmpty()) {
                    {
                        if (layerId !in layersWithUnrecordedBase) {
                            recordedStrokesByLayer.getOrPut(layerId) { mutableListOf() }.addAll(addedRecorded)
                        }
                    }
                } else null
            )
        )
        bumpRevision()
        markDirty()
    }

    fun applyFloodFill(x: Float, y: Float) {
        val proj = _ui.value.project ?: return
        val pg = activePage ?: return
        val layerId = _ui.value.activeLayerId ?: return
        val layer = pg.layers.firstOrNull { it.id == layerId } ?: return
        if (layer.locked || layer.type == LayerType.VECTOR || layer.type == LayerType.GROUP) {
            _ui.update { it.copy(toastMessage = "Select an unlocked raster layer to fill") }
            return
        }
        if (!fillInProgress.compareAndSet(false, true)) return

        val settings = _ui.value.fillSettings
        val fillColorArgb = _ui.value.primaryColorArgb.toInt()
        val clip = activeSelectionPath() ?: activePanelClipPath()
        val visibleRasterCount = pg.layers.count {
            it.visible && it.type != LayerType.GROUP && it.type != LayerType.VECTOR
        }
        val useCompositeSample = settings.sampleAllLayers && visibleRasterCount > 1

        viewModelScope.launch(Dispatchers.Default) {
            try {
                val target = layerBitmaps.getOrPut(layerId) { createBlankBitmap(proj.widthPx, proj.heightPx) }
                val sample = if (useCompositeSample) {
                    Bitmap.createBitmap(proj.widthPx, proj.heightPx, Bitmap.Config.ARGB_8888).also {
                        RenderCompositor.renderPage(
                            getApplication(), Canvas(it), proj.widthPx, proj.heightPx,
                            pg, layerBitmaps, allBrushes.value, importedFonts.value,
                            includeGuides = false,
                            useScratchPool = false
                        )
                    }
                } else {
                    target
                }
                val result = FillAndSelectionEngine.floodFill(
                    target = target,
                    sampleBitmap = sample,
                    startX = x.toInt(),
                    startY = y.toInt(),
                    fillColorArgb = fillColorArgb,
                    tolerance = settings.tolerance,
                    expandPx = settings.expandPx,
                    opacity = settings.opacity,
                    contiguousOnly = settings.contiguousOnly,
                    eraseFill = settings.eraseFill,
                    clipPath = clip
                )
                if (sample !== target) sample.recycle()

                withContext(Dispatchers.Main) {
                    when (result) {
                        is FillAndSelectionEngine.FloodFillResult.NoChange -> {
                            _ui.update { it.copy(toastMessage = "No matching area to fill") }
                        }
                        is FillAndSelectionEngine.FloodFillResult.Filled -> {
                            clearRecordedStrokesForLayer(layerId, hasUnrecordedPixels = true)
                            pushHistory(
                                HistorySnapshot.BitmapDelta(
                                    label = if (settings.eraseFill) "Erase Fill" else "Fill Bucket",
                                    pageId = pg.id,
                                    layerId = layerId,
                                    before = result.beforePatch,
                                    after = result.afterPatch,
                                    offsetX = result.offsetX,
                                    offsetY = result.offsetY,
                                    isFullReplace = false
                                )
                            )
                            bumpRevision()
                            markDirty()
                        }
                    }
                }
            } finally {
                fillInProgress.set(false)
            }
        }
    }

    fun applyGradient(startX: Float, startY: Float, endX: Float, endY: Float) {
        val proj = _ui.value.project ?: return
        val pg = activePage ?: return
        val layerId = _ui.value.activeLayerId ?: return
        val layer = pg.layers.firstOrNull { it.id == layerId } ?: return
        if (layer.locked || layer.type == LayerType.VECTOR || layer.type == LayerType.GROUP) return
        val target = layerBitmaps.getOrPut(layerId) { createBlankBitmap(proj.widthPx, proj.heightPx) }
        val before = target.copy(Bitmap.Config.ARGB_8888, false)
        FillAndSelectionEngine.applyGradient(
            target, startX, startY, endX, endY,
            _ui.value.primaryColorArgb,
            _ui.value.gradientSettings,
            activeSelectionPath() ?: activePanelClipPath()
        )
        val after = target.copy(Bitmap.Config.ARGB_8888, false)
        clearRecordedStrokesForLayer(layerId, hasUnrecordedPixels = true)
        pushHistory(HistorySnapshot.BitmapDelta("Apply Gradient", pg.id, layerId, before, after))
        bumpRevision()
        markDirty()
    }

    // ─── SELECTION ACTIONS ───
    fun setSelectionRect(rect: RectF?) = _ui.update { it.copy(selectionRect = rect, selectionPathPoints = emptyList()) }
    fun setSelectionLasso(points: List<CanvasPoint>) = _ui.update { it.copy(selectionPathPoints = points, selectionRect = null) }
    fun clearSelectionBounds() = _ui.update { it.copy(selectionRect = null, selectionPathPoints = emptyList()) }

    fun expandSelection(deltaPx: Float) {
        val r = _ui.value.selectionRect ?: return
        val proj = _ui.value.project ?: return
        _ui.update {
            it.copy(
                selectionRect = RectF(
                    (r.left - deltaPx).coerceAtLeast(0f),
                    (r.top - deltaPx).coerceAtLeast(0f),
                    (r.right + deltaPx).coerceAtMost(proj.widthPx.toFloat()),
                    (r.bottom + deltaPx).coerceAtMost(proj.heightPx.toFloat())
                )
            )
        }
    }

    fun clearSelectionPixels() {
        val path = activeSelectionPath() ?: return
        val pg = activePage ?: return
        val layerId = _ui.value.activeLayerId ?: return
        val bmp = layerBitmaps[layerId] ?: return
        val before = bmp.copy(Bitmap.Config.ARGB_8888, false)
        FillAndSelectionEngine.clearSelection(bmp, path)
        val after = bmp.copy(Bitmap.Config.ARGB_8888, false)
        clearRecordedStrokesForLayer(layerId, hasUnrecordedPixels = true)
        pushHistory(HistorySnapshot.BitmapDelta("Clear Selection", pg.id, layerId, before, after))
        bumpRevision()
        markDirty()
    }

    fun copySelection(cut: Boolean = false) {
        val path = activeSelectionPath() ?: return
        val layerId = _ui.value.activeLayerId ?: return
        val bmp = layerBitmaps[layerId] ?: return
        clipboardBitmap?.recycle()
        clipboardBitmap = FillAndSelectionEngine.copySelectionBitmap(bmp, path)
        if (cut) clearSelectionPixels()
        _ui.update { it.copy(toastMessage = if (cut) "Cut selection" else "Copied selection") }
    }

    fun pasteSelectionAsLayer() {
        val clip = clipboardBitmap ?: return
        val proj = _ui.value.project ?: return
        val pg = activePage ?: return
        val newId = UUID.randomUUID().toString()
        layerBitmaps[newId] = clip.copy(Bitmap.Config.ARGB_8888, true)
        layersWithUnrecordedBase.add(newId)
        val layer = LayerMeta(id = newId, name = "Pasted Layer", type = LayerType.RASTER)
        val after = pg.copy(layers = pg.layers + layer)
        pushHistory(HistorySnapshot.PageMetaDelta("Paste Layer", pg, after))
        replaceActivePage(after)
        _ui.update { it.copy(activeLayerId = newId, selectionRect = null, toastMessage = "Pasted onto new layer") }
    }

    fun magicWandAt(x: Float, y: Float) {
        val proj = _ui.value.project ?: return
        val pg = activePage ?: return
        val sample = Bitmap.createBitmap(proj.widthPx, proj.heightPx, Bitmap.Config.ARGB_8888)
        RenderCompositor.renderPage(
            getApplication(), Canvas(sample), proj.widthPx, proj.heightPx,
            pg, layerBitmaps, allBrushes.value, importedFonts.value, includeGuides = false
        )
        val bounds = FillAndSelectionEngine.magicWandBounds(sample, x.toInt(), y.toInt(), 32)
        sample.recycle()
        if (bounds != null) _ui.update { it.copy(selectionRect = bounds, selectionPathPoints = emptyList()) }
    }

    // ─── LAYER MANAGEMENT ───
    fun selectLayer(layerId: String) = _ui.update { it.copy(activeLayerId = layerId) }

    fun addLayer(type: LayerType = LayerType.RASTER, name: String? = null) {
        val proj = _ui.value.project ?: return
        val pg = activePage ?: return
        val id = UUID.randomUUID().toString()
        val label = name ?: "${type.label} ${pg.layers.size + 1}"
        if (type != LayerType.VECTOR && type != LayerType.GROUP) {
            layerBitmaps[id] = createBlankBitmap(proj.widthPx, proj.heightPx)
        }
        val layer = LayerMeta(id = id, name = label, type = type)
        val after = pg.copy(layers = pg.layers + layer)
        pushHistory(HistorySnapshot.PageMetaDelta("Create Layer: $label", pg, after))
        replaceActivePage(after)
        _ui.update { it.copy(activeLayerId = id) }
    }

    /** One-tap Anime Character Colouring 7-layer studio stack! */
    fun addAnimeColoringStack() {
        val proj = _ui.value.project ?: return
        val pg = activePage ?: return
        val group = LayerMeta(id = UUID.randomUUID().toString(), name = "Anime Character", type = LayerType.GROUP)
        val stack = listOf(
            LayerMeta(UUID.randomUUID().toString(), "1. Sketch", LayerType.SKETCH, opacity = 0.5f, groupId = group.id),
            LayerMeta(UUID.randomUUID().toString(), "2. Clean Line Art", LayerType.INK, groupId = group.id),
            LayerMeta(UUID.randomUUID().toString(), "3. Base Colours", LayerType.COLOUR, groupId = group.id),
            LayerMeta(UUID.randomUUID().toString(), "4. Shadow", LayerType.SHADING, clipToBelow = true, blendMode = BlendModeType.MULTIPLY, opacity = 0.72f, groupId = group.id),
            LayerMeta(UUID.randomUUID().toString(), "5. Deep Shadow", LayerType.SHADING, clipToBelow = true, blendMode = BlendModeType.MULTIPLY, opacity = 0.55f, groupId = group.id),
            LayerMeta(UUID.randomUUID().toString(), "6. Highlights", LayerType.COLOUR, clipToBelow = true, blendMode = BlendModeType.SCREEN, opacity = 0.85f, groupId = group.id),
            LayerMeta(UUID.randomUUID().toString(), "7. Glow & Effects", LayerType.COLOUR, blendMode = BlendModeType.ADD_GLOW, opacity = 0.65f, groupId = group.id)
        )
        stack.forEach { layerBitmaps[it.id] = createBlankBitmap(proj.widthPx, proj.heightPx) }
        val after = pg.copy(layers = pg.layers + group + stack)
        pushHistory(HistorySnapshot.PageMetaDelta("Create Anime Stack", pg, after))
        replaceActivePage(after)
        _ui.update { it.copy(activeLayerId = stack[2].id, toastMessage = "Added 7-layer anime colouring stack") }
    }

    fun updateLayer(layerId: String, label: String = "Update Layer", transform: (LayerMeta) -> LayerMeta) {
        val pg = activePage ?: return
        val after = pg.copy(layers = pg.layers.map { if (it.id == layerId) transform(it) else it })
        pushHistory(HistorySnapshot.PageMetaDelta(label, pg, after))
        replaceActivePage(after)
    }

    fun duplicateLayer(layerId: String) {
        val pg = activePage ?: return
        val idx = pg.layers.indexOfFirst { it.id == layerId }
        if (idx < 0) return
        val src = pg.layers[idx]
        val newId = UUID.randomUUID().toString()
        layerBitmaps[src.id]?.let { layerBitmaps[newId] = it.copy(Bitmap.Config.ARGB_8888, true) }
        layersWithUnrecordedBase.add(newId)
        val dup = src.copy(id = newId, name = "${src.name} Copy")
        val nextList = pg.layers.toMutableList().apply { add(idx + 1, dup) }
        val after = pg.copy(layers = nextList)
        pushHistory(HistorySnapshot.PageMetaDelta("Duplicate Layer", pg, after))
        replaceActivePage(after)
        _ui.update { it.copy(activeLayerId = newId) }
    }

    fun deleteLayer(layerId: String) {
        val pg = activePage ?: return
        if (pg.layers.size <= 1) {
            _ui.update { it.copy(toastMessage = "Cannot delete the last layer") }
            return
        }
        val nextList = pg.layers.filterNot { it.id == layerId }
        val after = pg.copy(layers = nextList)
        clearRecordedStrokesForLayer(layerId, hasUnrecordedPixels = false)
        pushHistory(HistorySnapshot.PageMetaDelta("Delete Layer", pg, after))
        replaceActivePage(after)
        if (_ui.value.activeLayerId == layerId) {
            _ui.update { it.copy(activeLayerId = nextList.lastOrNull()?.id) }
        }
    }

    fun moveLayer(layerId: String, delta: Int) {
        val pg = activePage ?: return
        val idx = pg.layers.indexOfFirst { it.id == layerId }
        val target = (idx + delta).coerceIn(0, pg.layers.lastIndex)
        if (idx < 0 || idx == target) return
        val list = pg.layers.toMutableList()
        val item = list.removeAt(idx)
        list.add(target, item)
        val after = pg.copy(layers = list)
        pushHistory(HistorySnapshot.PageMetaDelta("Reorder Layer", pg, after))
        replaceActivePage(after)
    }

    fun mergeLayerDown(layerId: String) {
        val proj = _ui.value.project ?: return
        val pg = activePage ?: return
        val idx = pg.layers.indexOfFirst { it.id == layerId }
        if (idx <= 0) return
        val top = pg.layers[idx]
        val bot = pg.layers[idx - 1]
        if (top.type == LayerType.GROUP || bot.type == LayerType.GROUP) return
        val botBmp = layerBitmaps.getOrPut(bot.id) { createBlankBitmap(proj.widthPx, proj.heightPx) }
        val before = botBmp.copy(Bitmap.Config.ARGB_8888, false)
        val topBmp = layerBitmaps[top.id]
        if (topBmp != null) {
            val c = Canvas(botBmp)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                alpha = (top.opacity * 255f).toInt()
                BrushEngine.applyBlendMode(this, top.blendMode)
            }
            c.drawBitmap(topBmp, 0f, 0f, p)
        }
        val nextList = pg.layers.toMutableList().apply { removeAt(idx) }
        val after = pg.copy(layers = nextList)
        clearRecordedStrokesForLayer(bot.id, hasUnrecordedPixels = true)
        clearRecordedStrokesForLayer(top.id, hasUnrecordedPixels = false)
        pushHistory(HistorySnapshot.PageMetaDelta("Merge Down", pg, after))
        replaceActivePage(after)
        _ui.update { it.copy(activeLayerId = bot.id, toastMessage = "Merged '${top.name}' down") }
        before.recycle()
    }

    // ─── MANGA PANELS ───
    fun applyMangaTemplate(template: MangaTemplate) {
        val pg = activePage ?: return
        val panels = template.builder()
        val after = pg.copy(panels = panels, activePanelId = panels.firstOrNull()?.id, clipToActivePanel = true)
        pushHistory(HistorySnapshot.PageMetaDelta("Template: ${template.name}", pg, after))
        replaceActivePage(after)
        _ui.update { it.copy(toastMessage = "Applied ${template.name}") }
    }

    fun selectActivePanel(panelId: String?) {
        val pg = activePage ?: return
        replaceActivePage(pg.copy(activePanelId = panelId))
    }

    fun addCustomPanel() {
        val pg = activePage ?: return
        val newPanel = MangaPanel(
            id = UUID.randomUUID().toString(),
            name = "Panel ${pg.panels.size + 1}",
            vertices = listOf(
                PanelPoint(0.15f, 0.15f), PanelPoint(0.85f, 0.15f),
                PanelPoint(0.85f, 0.45f), PanelPoint(0.15f, 0.45f)
            ),
            orderIndex = pg.panels.size
        )
        val after = pg.copy(panels = pg.panels + newPanel, activePanelId = newPanel.id)
        pushHistory(HistorySnapshot.PageMetaDelta("Add Panel", pg, after))
        replaceActivePage(after)
    }

    fun updatePanel(panelId: String, transform: (MangaPanel) -> MangaPanel) {
        val pg = activePage ?: return
        val after = pg.copy(panels = pg.panels.map { if (it.id == panelId) transform(it) else it })
        replaceActivePage(after)
    }

    fun deletePanel(panelId: String) {
        val pg = activePage ?: return
        val next = pg.panels.filterNot { it.id == panelId }
        val after = pg.copy(panels = next, activePanelId = next.firstOrNull()?.id)
        pushHistory(HistorySnapshot.PageMetaDelta("Delete Panel", pg, after))
        replaceActivePage(after)
    }

    fun clearAllPanels() {
        val pg = activePage ?: return
        val after = pg.copy(panels = emptyList(), activePanelId = null, clipToActivePanel = false)
        pushHistory(HistorySnapshot.PageMetaDelta("Clear Panels", pg, after))
        replaceActivePage(after)
    }

    fun toggleClipToActivePanel() {
        val pg = activePage ?: return
        replaceActivePage(pg.copy(clipToActivePanel = !pg.clipToActivePanel))
    }

    fun togglePanelBordersLock() {
        val pg = activePage ?: return
        replaceActivePage(pg.copy(panelBordersLocked = !pg.panelBordersLocked))
    }

    // ─── SPEECH BUBBLES & TEXT / SFX ───
    fun addSpeechBubble(style: BubbleStyle, text: String = "Dialogue here!") {
        val proj = _ui.value.project ?: return
        val pg = activePage ?: return
        val textObj = TextObject(
            id = UUID.randomUUID().toString(),
            text = text,
            x = 0f,
            y = 0f,
            fontSizeSp = 30f,
            fontFamilyId = if (style == BubbleStyle.SHOUT || style == BubbleStyle.EXPLOSION) "bangers" else "comic_neue",
            colorArgb = 0xFF111111L,
            isBold = style == BubbleStyle.SHOUT
        )
        val bubble = SpeechBubble(
            id = UUID.randomUUID().toString(),
            style = style,
            x = proj.widthPx * 0.5f,
            y = proj.heightPx * 0.35f,
            width = 340f,
            height = 220f,
            textObject = textObj
        )
        val after = pg.copy(speechBubbles = pg.speechBubbles + bubble)
        pushHistory(HistorySnapshot.PageMetaDelta("Add ${style.label} Bubble", pg, after))
        replaceActivePage(after)
        _ui.update { it.copy(selectedBubbleId = bubble.id, selectedTextId = null) }
    }

    fun updateSpeechBubble(id: String, transform: (SpeechBubble) -> SpeechBubble) {
        val pg = activePage ?: return
        replaceActivePage(pg.copy(speechBubbles = pg.speechBubbles.map { if (it.id == id) transform(it) else it }))
    }

    fun deleteSpeechBubble(id: String) {
        val pg = activePage ?: return
        val after = pg.copy(speechBubbles = pg.speechBubbles.filterNot { it.id == id })
        pushHistory(HistorySnapshot.PageMetaDelta("Delete Bubble", pg, after))
        replaceActivePage(after)
        if (_ui.value.selectedBubbleId == id) _ui.update { it.copy(selectedBubbleId = null) }
    }

    fun addTextObject(text: String, isSfx: Boolean = false) {
        val proj = _ui.value.project ?: return
        val pg = activePage ?: return
        val t = TextObject(
            id = UUID.randomUUID().toString(),
            text = text,
            x = proj.widthPx * 0.5f,
            y = proj.heightPx * 0.5f,
            width = if (isSfx) 520f else 360f,
            fontSizeSp = if (isSfx) 72f else 36f,
            fontFamilyId = if (isSfx) "bangers" else "comic_neue",
            colorArgb = if (isSfx) 0xFFE85670L else _ui.value.primaryColorArgb,
            strokeColorArgb = if (isSfx) 0xFF111111L else 0xFFFFFFFFL,
            strokeWidthPx = if (isSfx) 8f else 0f,
            shadowEnabled = isSfx,
            rotationDeg = if (isSfx) -10f else 0f,
            isSfx = isSfx,
            isBold = isSfx,
            arcCurve = if (isSfx) 0.25f else 0f
        )
        val after = pg.copy(textObjects = pg.textObjects + t)
        pushHistory(HistorySnapshot.PageMetaDelta(if (isSfx) "Add SFX '$text'" else "Add Text", pg, after))
        replaceActivePage(after)
        _ui.update { it.copy(selectedTextId = t.id, selectedBubbleId = null) }
    }

    fun updateTextObject(id: String, transform: (TextObject) -> TextObject) {
        val pg = activePage ?: return
        replaceActivePage(pg.copy(textObjects = pg.textObjects.map { if (it.id == id) transform(it) else it }))
    }

    fun deleteTextObject(id: String) {
        val pg = activePage ?: return
        val after = pg.copy(textObjects = pg.textObjects.filterNot { it.id == id })
        pushHistory(HistorySnapshot.PageMetaDelta("Delete Text", pg, after))
        replaceActivePage(after)
        if (_ui.value.selectedTextId == id) _ui.update { it.copy(selectedTextId = null) }
    }

    fun selectBubble(id: String?) = _ui.update { it.copy(selectedBubbleId = id, selectedTextId = null) }
    fun selectText(id: String?) = _ui.update { it.copy(selectedTextId = id, selectedBubbleId = null) }

    // ─── CUSTOM FONT IMPORT ───
    fun importFont(uri: Uri, displayName: String) {
        viewModelScope.launch {
            runCatching {
                val resolver = getApplication<Application>().contentResolver
                val origName = queryFileName(uri) ?: "font.ttf"
                val lower = origName.lowercase()
                if (lower.endsWith(".woff") || lower.endsWith(".woff2")) {
                    error("WOFF/WOFF2 web fonts cannot be decoded natively on Android. Please convert to TTF or OTF first.")
                }
                val ext = if (lower.endsWith(".otf")) "otf" else "ttf"
                val dest = File(storage.fontsDir, "font_${UUID.randomUUID().toString().take(8)}.$ext")
                resolver.openInputStream(uri)?.use { inp -> FileOutputStream(dest).use { inp.copyTo(it) } }
                    ?: error("Could not read font file.")
                FontLibrary.validateFontFile(dest).getOrElse {
                    dest.delete()
                    error("Unsupported or corrupted font file.")
                }
                val id = "user_font_${UUID.randomUUID().toString().take(8)}"
                db.importedFontDao().upsert(
                    ImportedFontEntity(
                        id = id,
                        name = displayName.trim().ifBlank { origName.substringBeforeLast('.') },
                        filePath = dest.absolutePath,
                        category = "Imported",
                        createdAt = System.currentTimeMillis()
                    )
                )
                _ui.update { it.copy(toastMessage = "Imported font '$displayName'") }
            }.onFailure { err ->
                _ui.update { it.copy(lastError = err.message ?: "Font import failed") }
            }
        }
    }

    // ─── IMAGE & REFERENCE IMPORT ───
    fun importImageAsLayer(uri: Uri) {
        val proj = _ui.value.project ?: return
        val pg = activePage ?: return
        viewModelScope.launch {
            runCatching {
                val dest = copyUriToImports(uri)
                val decoded = BitmapFactory.decodeFile(dest.absolutePath) ?: error("Could not decode image format.")
                val id = UUID.randomUUID().toString()
                val layerBmp = createBlankBitmap(proj.widthPx, proj.heightPx)
                val c = Canvas(layerBmp)
                val scale = minOf(proj.widthPx.toFloat() / decoded.width, proj.heightPx.toFloat() / decoded.height)
                val dw = decoded.width * scale
                val dh = decoded.height * scale
                val dst = RectF((proj.widthPx - dw) / 2f, (proj.heightPx - dh) / 2f, (proj.widthPx + dw) / 2f, (proj.heightPx + dh) / 2f)
                c.drawBitmap(decoded, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                decoded.recycle()
                layerBitmaps[id] = layerBmp
                layersWithUnrecordedBase.add(id)
                val layer = LayerMeta(id = id, name = "Image Layer", type = LayerType.IMAGE, imagePath = dest.absolutePath)
                val after = pg.copy(layers = pg.layers + layer)
                pushHistory(HistorySnapshot.PageMetaDelta("Import Image Layer", pg, after))
                replaceActivePage(after)
                db.recentAssetDao().upsert(RecentAssetEntity("img_${dest.name}", "image", dest.absolutePath, System.currentTimeMillis()))
                _ui.update { it.copy(activeLayerId = id, toastMessage = "Imported image layer") }
            }.onFailure { err ->
                _ui.update { it.copy(lastError = "Image import failed: ${err.message}") }
            }
        }
    }

    fun importReferenceImage(uri: Uri) {
        val proj = _ui.value.project ?: return
        viewModelScope.launch {
            runCatching {
                val dest = copyUriToImports(uri)
                val ref = ReferenceImage(
                    id = UUID.randomUUID().toString(),
                    name = queryFileName(uri) ?: "Reference",
                    filePath = dest.absolutePath
                )
                db.recentAssetDao().upsert(RecentAssetEntity("img_${dest.name}", "image", dest.absolutePath, System.currentTimeMillis()))
                _ui.update { it.copy(project = proj.copy(references = proj.references + ref), showReferences = true, toastMessage = "Added reference image") }
                markDirty()
            }.onFailure { err ->
                _ui.update { it.copy(lastError = "Reference failed: ${err.message}") }
            }
        }
    }

    fun updateReference(id: String, transform: (ReferenceImage) -> ReferenceImage) {
        val proj = _ui.value.project ?: return
        _ui.update { it.copy(project = proj.copy(references = proj.references.map { if (it.id == id) transform(it) else it })) }
        markDirty()
    }

    fun deleteReference(id: String) {
        val proj = _ui.value.project ?: return
        _ui.update { it.copy(project = proj.copy(references = proj.references.filterNot { it.id == id })) }
        markDirty()
    }

    // ─── PAGE MANAGER ───
    fun addPage(template: MangaTemplate? = null) {
        val proj = _ui.value.project ?: return
        val pageId = UUID.randomUUID().toString()
        val inkId = UUID.randomUUID().toString()
        val sketchId = UUID.randomUUID().toString()
        layerBitmaps[sketchId] = createBlankBitmap(proj.widthPx, proj.heightPx)
        layerBitmaps[inkId] = createBlankBitmap(proj.widthPx, proj.heightPx)
        val panels = template?.builder?.invoke().orEmpty()
        val newPage = MangaPage(
            id = pageId,
            name = "Page ${proj.pages.size + 1}",
            chapterName = activePage?.chapterName ?: "Chapter 1",
            orderIndex = proj.pages.size,
            layers = listOf(
                LayerMeta(id = sketchId, name = "Sketch", type = LayerType.SKETCH, opacity = 0.65f),
                LayerMeta(id = inkId, name = "Line Art", type = LayerType.INK)
            ),
            panels = panels,
            activePanelId = panels.firstOrNull()?.id,
            clipToActivePanel = panels.isNotEmpty()
        )
        _ui.update {
            it.copy(
                project = proj.copy(pages = proj.pages + newPage, activePageId = pageId),
                activeLayerId = inkId,
                canvasRevision = it.canvasRevision + 1,
                toastMessage = "Added ${newPage.name}"
            )
        }
        markDirty()
    }

    fun switchPage(pageId: String) {
        val proj = _ui.value.project ?: return
        val pg = proj.pages.firstOrNull { it.id == pageId } ?: return
        _ui.update {
            it.copy(
                project = proj.copy(activePageId = pageId),
                activeLayerId = pg.layers.lastOrNull { l -> l.type != LayerType.GROUP }?.id,
                selectedBubbleId = null,
                selectedTextId = null,
                canvasRevision = it.canvasRevision + 1
            )
        }
    }

    fun duplicatePage(pageId: String) {
        val proj = _ui.value.project ?: return
        val src = proj.pages.firstOrNull { it.id == pageId } ?: return
        val newLayers = src.layers.map { l ->
            val newLid = UUID.randomUUID().toString()
            layerBitmaps[l.id]?.let { layerBitmaps[newLid] = it.copy(Bitmap.Config.ARGB_8888, true) }
            layersWithUnrecordedBase.add(newLid)
            l.copy(id = newLid)
        }
        val dup = src.copy(
            id = UUID.randomUUID().toString(),
            name = "${src.name} Copy",
            orderIndex = proj.pages.size,
            layers = newLayers
        )
        _ui.update {
            it.copy(
                project = proj.copy(pages = proj.pages + dup, activePageId = dup.id),
                activeLayerId = newLayers.lastOrNull()?.id,
                canvasRevision = it.canvasRevision + 1
            )
        }
        markDirty()
    }

    fun deletePage(pageId: String) {
        val proj = _ui.value.project ?: return
        if (proj.pages.size <= 1) return
        val nextPages = proj.pages.filterNot { it.id == pageId }.mapIndexed { i, p -> p.copy(orderIndex = i) }
        val nextActive = if (proj.activePageId == pageId) nextPages.first().id else proj.activePageId
        _ui.update {
            it.copy(
                project = proj.copy(pages = nextPages, activePageId = nextActive),
                activeLayerId = nextPages.firstOrNull { p -> p.id == nextActive }?.layers?.lastOrNull()?.id,
                canvasRevision = it.canvasRevision + 1
            )
        }
        markDirty()
    }

    fun movePage(pageId: String, delta: Int) {
        val proj = _ui.value.project ?: return
        val idx = proj.pages.indexOfFirst { it.id == pageId }
        val target = (idx + delta).coerceIn(0, proj.pages.lastIndex)
        if (idx < 0 || idx == target) return
        val list = proj.pages.toMutableList()
        val item = list.removeAt(idx)
        list.add(target, item)
        val reindexed = list.mapIndexed { i, p -> p.copy(orderIndex = i) }
        _ui.update { it.copy(project = proj.copy(pages = reindexed)) }
        markDirty()
    }

    fun updatePageBg(mode: CanvasBgMode, colorArgb: Long = 0xFFFFFFFFL) {
        val pg = activePage ?: return
        replaceActivePage(pg.copy(canvasBgMode = mode, bgColorArgb = colorArgb))
    }

    // ─── GUIDES & VIEWPORT ───
    fun updateGuides(transform: (GuideConfig) -> GuideConfig) {
        val proj = _ui.value.project ?: return
        _ui.update { it.copy(project = proj.copy(guides = transform(proj.guides)), canvasRevision = it.canvasRevision + 1) }
        markDirty()
    }

    // ─── CHARACTER CONSTRUCTION GUIDE (Face, Auto-Fit Eyes, Hair Outlines) ───
    fun updateCharacterGuide(transform: (CharacterGuideConfig) -> CharacterGuideConfig) {
        val proj = _ui.value.project ?: return
        val next = transform(proj.characterGuide)
        _ui.update { it.copy(project = proj.copy(characterGuide = next), canvasRevision = it.canvasRevision + 1) }
        markDirty()
    }

    fun setCharacterGuideTransform(cxNorm: Float, cyNorm: Float, scaleNorm: Float, rotDeg: Float) {
        updateCharacterGuide {
            it.copy(
                centerX = cxNorm.coerceIn(0.05f, 0.95f),
                centerY = cyNorm.coerceIn(0.05f, 0.95f),
                scale = scaleNorm.coerceIn(0.14f, 1.25f),
                rotationDeg = rotDeg
            )
        }
    }

    fun autoFitEyesToFace() {
        updateCharacterGuide { cur ->
            val eye = if (cur.eyeStyle == EyeGuideStyle.NONE) EyeGuideStyle.SHONEN else cur.eyeStyle
            cur.copy(
                enabled = true,
                eyeStyle = eye,
                eyesLockedToFace = true,
                eyeCenterX = cur.centerX,
                eyeCenterY = cur.centerY,
                eyeBaseScale = cur.scale,
                eyeBaseRotDeg = cur.rotationDeg,
                eyeOffsetY = 0f
            )
        }
        _ui.update { it.copy(toastMessage = "Eyes auto-fitted to face guide") }
    }

    fun autoDetectFaceFromDrawing() {
        val proj = _ui.value.project ?: return
        val layerId = _ui.value.activeLayerId
        val bmp = layerId?.let { layerBitmaps[it] }
        if (bmp == null || bmp.isRecycled) {
            if (proj.characterGuide.enabled) {
                autoFitEyesToFace()
            } else {
                _ui.update { it.copy(toastMessage = "Sketch a head circle first, or turn on Face Guide") }
            }
            return
        }
        viewModelScope.launch(Dispatchers.Default) {
            val detected = CharacterGuideEngine.autoDetectFaceOnBitmap(bmp)
            withContext(Dispatchers.Main) {
                if (detected == null) {
                    if (proj.characterGuide.enabled) {
                        autoFitEyesToFace()
                    } else {
                        _ui.update { it.copy(toastMessage = "No sketch found on active layer — draw a head circle first") }
                    }
                    return@withContext
                }
                updateCharacterGuide { cur ->
                    cur.copy(
                        enabled = true,
                        centerX = detected.centerXNorm,
                        centerY = detected.centerYNorm,
                        scale = detected.headScaleNorm,
                        eyeStyle = if (cur.eyeStyle == EyeGuideStyle.NONE) EyeGuideStyle.SHONEN else cur.eyeStyle,
                        eyesLockedToFace = true,
                        eyeCenterX = detected.centerXNorm,
                        eyeCenterY = detected.centerYNorm,
                        eyeBaseScale = detected.headScaleNorm,
                        eyeBaseRotDeg = cur.rotationDeg,
                        eyeOffsetY = detected.suggestedEyeOffsetY
                    )
                }
                _ui.update { it.copy(toastMessage = "Face detected — eyes aligned to your sketch!") }
            }
        }
    }

    fun stampCharacterGuideToLayer() {
        val proj = _ui.value.project ?: return
        val pg = activePage ?: return
        val cfg = proj.characterGuide
        if (!cfg.enabled) return
        val layerId = _ui.value.activeLayerId ?: return
        val layer = pg.layers.firstOrNull { it.id == layerId } ?: return
        if (layer.locked || layer.type == LayerType.VECTOR || layer.type == LayerType.GROUP) {
            _ui.update { it.copy(toastMessage = "Select an unlocked raster/sketch layer to stamp") }
            return
        }
        val bmp = layerBitmaps.getOrPut(layerId) { createBlankBitmap(proj.widthPx, proj.heightPx) }
        val before = bmp.copy(Bitmap.Config.ARGB_8888, false)
        CharacterGuideEngine.stampToBitmap(bmp, cfg)
        val after = bmp.copy(Bitmap.Config.ARGB_8888, false)
        clearRecordedStrokesForLayer(layerId, hasUnrecordedPixels = true)
        pushHistory(
            HistorySnapshot.BitmapDelta(
                label = "Stamp Character Guide",
                pageId = pg.id,
                layerId = layerId,
                before = before,
                after = after,
                isFullReplace = true
            )
        )
        updateCharacterGuide { it.copy(enabled = false, editModeOnCanvas = false) }
        _ui.update { it.copy(toastMessage = "Character outline stamped to ${layer.name}") }
    }

    fun togglePageLock() = _ui.update {
        val next = !it.pageLocked
        it.copy(
            pageLocked = next,
            toastMessage = if (next) "Page locked — canvas won't move" else "Page unlocked"
        )
    }

    fun setZoom(percent: Float) = _ui.update { it.copy(zoomPercent = percent.coerceIn(10f, 1600f)) }
    fun setRotation(deg: Float) = _ui.update { it.copy(canvasRotationDeg = deg) }
    fun setViewTransform(zoomPercent: Float, rotationDeg: Float) = _ui.update {
        it.copy(zoomPercent = zoomPercent.coerceIn(10f, 1600f), canvasRotationDeg = rotationDeg)
    }
    fun toggleFlipH() = _ui.update { it.copy(canvasFlipH = !it.canvasFlipH) }
    fun toggleFlipV() = _ui.update { it.copy(canvasFlipV = !it.canvasFlipV) }
    fun resetView() = _ui.update {
        it.copy(
            zoomPercent = 100f,
            canvasRotationDeg = 0f,
            canvasFlipH = false,
            canvasFlipV = false,
            viewResetSignal = it.viewResetSignal + 1
        )
    }

    // ─── UNDO / REDO ───
    fun undo() {
        val snap = history.popUndo() ?: return
        applySnapshot(snap, isUndo = true)
        syncHistoryState()
    }

    fun redo() {
        val snap = history.popRedo() ?: return
        applySnapshot(snap, isUndo = false)
        syncHistoryState()
    }

    private fun applySnapshot(snap: HistorySnapshot, isUndo: Boolean) {
        when (snap) {
            is HistorySnapshot.BitmapDelta -> {
                val src = if (isUndo) snap.before else snap.after
                val target = layerBitmaps[snap.layerId]
                if (snap.isFullReplace || target == null || target.isRecycled || !target.isMutable) {
                    layerBitmaps[snap.layerId] = src.copy(Bitmap.Config.ARGB_8888, true)
                } else {
                    val c = Canvas(target)
                    val p = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC) }
                    c.drawBitmap(src, snap.offsetX.toFloat(), snap.offsetY.toFloat(), p)
                }
                if (isUndo) snap.onUndoExtra?.invoke() else snap.onRedoExtra?.invoke()
                bumpRevision()
            }
            is HistorySnapshot.PageMetaDelta -> {
                val target = if (isUndo) snap.before else snap.after
                replaceActivePage(target, bumpOnly = true)
            }
        }
        markDirty()
    }

    private fun pushHistory(snap: HistorySnapshot) {
        history.push(snap)
        syncHistoryState()
    }

    private fun syncHistoryState() {
        _ui.update {
            it.copy(
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                historyItems = history.entries
            )
        }
    }

    // ─── EXPORT ───
    fun runExport(req: ExportRequest) {
        val proj = _ui.value.project ?: return
        val pg = activePage ?: return
        viewModelScope.launch {
            _ui.update { it.copy(exportBusy = true, lastError = null) }
            val res = ExportEngine.exportProject(
                getApplication(), proj, pg, layerBitmaps, allBrushes.value, importedFonts.value, req
            )
            res.onSuccess { out ->
                _ui.update { it.copy(exportBusy = false, lastExportResult = out, toastMessage = "Export complete!") }
                refreshStorageStats()
            }.onFailure { err ->
                _ui.update { it.copy(exportBusy = false, lastError = "Export failed: ${err.message}") }
            }
        }
    }

    fun clearLastExport() = _ui.update { it.copy(lastExportResult = null) }

    // ─── SETTINGS & STORAGE ───
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settingsStore.update(transform) }
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _ui.update { it.copy(storageStats = storage.computeStorageStats()) }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            storage.clearCache()
            refreshStorageStats()
            _ui.update { it.copy(toastMessage = "Export cache cleared") }
        }
    }

    // ─── INTERNAL HELPERS ───
    private fun replaceActivePage(updated: MangaPage, bumpOnly: Boolean = false) {
        val proj = _ui.value.project ?: return
        val next = proj.copy(pages = proj.pages.map { if (it.id == updated.id) updated else it })
        _ui.update { it.copy(project = next, canvasRevision = it.canvasRevision + 1) }
        if (!bumpOnly) markDirty()
    }

    private fun markDirty() {
        isDirty = true
    }

    private fun bumpRevision() = _ui.update { it.copy(canvasRevision = it.canvasRevision + 1) }

    private fun restartAutosaveLoop(s: AppSettings) {
        autosaveJob?.cancel()
        if (!s.autosaveEnabled) return
        autosaveJob = viewModelScope.launch {
            while (true) {
                delay(s.autosaveIntervalSec.coerceAtLeast(15) * 1000L)
                if (isDirty && _ui.value.project != null && _ui.value.route == StudioRoute.WORKSPACE) {
                    saveCurrentProject(silent = true)
                }
            }
        }
    }

    fun generateThumbnail(project: StudioProject, page: MangaPage, maxSide: Int): Bitmap {
        val scale = maxSide.toFloat() / maxOf(project.widthPx, project.heightPx)
        val tw = (project.widthPx * scale).toInt().coerceAtLeast(24)
        val th = (project.heightPx * scale).toInt().coerceAtLeast(24)
        val out = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.scale(scale, scale)
        RenderCompositor.renderPage(
            getApplication(), c, project.widthPx, project.heightPx,
            page, layerBitmaps, allBrushes.value, importedFonts.value, includeGuides = false
        )
        return out
    }

    private fun createBlankBitmap(w: Int, h: Int): Bitmap =
        Bitmap.createBitmap(w.coerceIn(64, 4096), h.coerceIn(64, 4096), Bitmap.Config.ARGB_8888)

    private fun clearRecordedStrokesForLayer(layerId: String, hasUnrecordedPixels: Boolean) {
        recordedStrokesByLayer.remove(layerId)
        if (hasUnrecordedPixels) layersWithUnrecordedBase.add(layerId)
        else layersWithUnrecordedBase.remove(layerId)
    }

    private fun clearAllRecordedStrokes(markExistingAsUnrecorded: Boolean) {
        recordedStrokesByLayer.clear()
        layersWithUnrecordedBase.clear()
        if (markExistingAsUnrecorded) {
            layersWithUnrecordedBase.addAll(layerBitmaps.keys)
        }
    }

    /** Returns the polyline points of the exact stroke under (canvasX, canvasY) for live Instant Erase preview. */
    fun findInstantEraseTargetPoints(canvasX: Float, canvasY: Float): List<CanvasPoint>? {
        val pg = activePage ?: return null
        val layerId = _ui.value.activeLayerId ?: return null
        val layer = pg.layers.firstOrNull { it.id == layerId } ?: return null
        val hitRadius = maxOf(24f, _ui.value.eraserSettings.sizePx * 0.7f)
        if (layer.type == LayerType.VECTOR) {
            var bestPts: List<CanvasPoint>? = null
            var bestScore = Float.MAX_VALUE
            for (i in pg.vectorStrokes.indices.reversed()) {
                val s = pg.vectorStrokes[i]
                if (s.layerId != layerId || s.isEraser || s.points.isEmpty()) continue
                val d = distanceToPolyline(canvasX, canvasY, s.points, s.sizePx * 0.55f)
                if (d <= hitRadius && d < bestScore) {
                    bestScore = d
                    bestPts = s.points
                }
            }
            return bestPts
        }
        if (layerId in layersWithUnrecordedBase) return null
        val list = recordedStrokesByLayer[layerId] ?: return null
        val idx = findBestRecordedStrokeIndex(list, canvasX, canvasY, hitRadius)
        return if (idx >= 0) list[idx].points else null
    }

    private fun findBestRecordedStrokeIndex(
        strokes: List<RecordedStroke>,
        x: Float,
        y: Float,
        hitRadius: Float
    ): Int {
        var bestIdx = -1
        var bestDist = Float.MAX_VALUE
        for (i in strokes.indices.reversed()) {
            val s = strokes[i]
            if (s.isEraser || s.points.isEmpty()) continue
            val pad = s.sizePx * 0.55f + hitRadius
            if (x < s.minX - pad || x > s.maxX + pad || y < s.minY - pad || y > s.maxY + pad) continue
            val d = distanceToPolyline(x, y, s.points, s.sizePx * 0.55f)
            if (d <= hitRadius && d + 0.5f < bestDist) {
                bestDist = d
                bestIdx = i
            }
        }
        return bestIdx
    }

    private fun distanceToPolyline(x: Float, y: Float, pts: List<CanvasPoint>, halfWidth: Float): Float {
        if (pts.isEmpty()) return Float.MAX_VALUE
        if (pts.size == 1) return (kotlin.math.hypot(x - pts[0].x, y - pts[0].y) - halfWidth).coerceAtLeast(0f)
        var best = Float.MAX_VALUE
        for (i in 0 until pts.size - 1) {
            val ax = pts[i].x
            val ay = pts[i].y
            val bx = pts[i + 1].x
            val by = pts[i + 1].y
            val dx = bx - ax
            val dy = by - ay
            val lenSq = dx * dx + dy * dy
            val t = if (lenSq <= 0.0001f) 0f else (((x - ax) * dx + (y - ay) * dy) / lenSq).coerceIn(0f, 1f)
            val d = kotlin.math.hypot(x - (ax + t * dx), y - (ay + t * dy)) - halfWidth
            if (d < best) best = d
        }
        return best.coerceAtLeast(0f)
    }

    private fun recycleAllBitmaps() {
        layerBitmaps.values.forEach { if (!it.isRecycled) it.recycle() }
        layerBitmaps.clear()
    }

    private fun copyUriToImports(uri: Uri): File {
        val resolver = getApplication<Application>().contentResolver
        val name = queryFileName(uri) ?: "import_${System.currentTimeMillis()}.png"
        val dest = File(storage.importsDir, "${UUID.randomUUID().toString().take(6)}_$name")
        resolver.openInputStream(uri)?.use { inp -> FileOutputStream(dest).use { inp.copyTo(it) } }
            ?: error("Could not open selected image.")
        return dest
    }

    private fun queryFileName(uri: Uri): String? =
        getApplication<Application>().contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
        }

    override fun onCleared() {
        recycleAllBitmaps()
        clearAllRecordedStrokes(markExistingAsUnrecorded = false)
        clipboardBitmap?.recycle()
        super.onCleared()
    }
}
