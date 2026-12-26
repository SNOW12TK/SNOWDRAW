package com.example.model

import androidx.compose.runtime.Immutable

@Immutable
data class CanvasPoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 1f,
    val tilt: Float = 0f,
    val orientation: Float = 0f,
    val timeMs: Long = 0L
)

@Immutable
data class VectorStroke(
    val id: String,
    val layerId: String,
    val brushId: String,
    val colorArgb: Long,
    val sizePx: Float,
    val opacity: Float,
    val points: List<CanvasPoint>,
    val isEraser: Boolean = false
)

@Immutable
data class LayerMeta(
    val id: String,
    val name: String,
    val type: LayerType = LayerType.RASTER,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val alphaLock: Boolean = false,
    val clipToBelow: Boolean = false,
    val opacity: Float = 1f,
    val blendMode: BlendModeType = BlendModeType.NORMAL,
    val colorLabelArgb: Long = 0x00000000L,
    val groupId: String? = null,
    val isExpanded: Boolean = true,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotationDeg: Float = 0f,
    val skewX: Float = 0f,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val imagePath: String? = null
)

@Immutable
data class PanelPoint(
    val x: Float, // normalized 0..1 relative to canvas width
    val y: Float  // normalized 0..1 relative to canvas height
)

@Immutable
data class MangaPanel(
    val id: String,
    val name: String,
    val vertices: List<PanelPoint>, // 4+ vertices clockwise normalized 0..1
    val borderWidthPx: Float = 6f,
    val borderColorArgb: Long = 0xFF000000L,
    val fillColorArgb: Long = 0x00000000L,
    val clipDrawing: Boolean = true,
    val locked: Boolean = false,
    val orderIndex: Int = 0
)

@Immutable
data class TextObject(
    val id: String,
    val layerId: String = "",
    val text: String,
    val x: Float, // canvas pixel coords
    val y: Float,
    val width: Float = 260f,
    val height: Float = 120f,
    val fontSizeSp: Float = 34f,
    val fontFamilyId: String = "comic_neue",
    val colorArgb: Long = 0xFF111111L,
    val strokeColorArgb: Long = 0xFFFFFFFFL,
    val strokeWidthPx: Float = 0f,
    val shadowEnabled: Boolean = false,
    val shadowColorArgb: Long = 0x88000000L,
    val lineSpacing: Float = 1.15f,
    val letterSpacing: Float = 0.0f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val align: TextAlignMode = TextAlignMode.CENTER,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isSfx: Boolean = false,
    val arcCurve: Float = 0f // -1..1 curved SFX deformation
)

@Immutable
data class SpeechBubble(
    val id: String,
    val style: BubbleStyle = BubbleStyle.NORMAL,
    val x: Float, // center canvas coords
    val y: Float,
    val width: Float = 280f,
    val height: Float = 180f,
    val tailTipX: Float = 40f, // offset from center
    val tailTipY: Float = 135f,
    val fillColorArgb: Long = 0xFFFFFFFFL,
    val outlineColorArgb: Long = 0xFF000000L,
    val outlineWidthPx: Float = 5f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val textObject: TextObject? = null
)

@Immutable
data class ReferenceImage(
    val id: String,
    val name: String,
    val filePath: String,
    val x: Float = 24f,
    val y: Float = 120f,
    val width: Float = 140f,
    val height: Float = 180f,
    val opacity: Float = 0.9f,
    val zoom: Float = 1f,
    val rotationDeg: Float = 0f,
    val visible: Boolean = true,
    val locked: Boolean = false
)

@Immutable
data class GuideConfig(
    val rulerType: RulerType = RulerType.NONE,
    val rulerX: Float = 0.5f,
    val rulerY: Float = 0.5f,
    val rulerAngleDeg: Float = 0f,
    val rulerRadius: Float = 0.25f,
    val rulerEllipseRatio: Float = 0.6f,
    val rulerSnapEnabled: Boolean = true,
    val symmetryMode: SymmetryMode = SymmetryMode.NONE,
    val symmetryCenterX: Float = 0.5f,
    val symmetryCenterY: Float = 0.5f,
    val radialSegments: Int = 6,
    val gridType: GridType = GridType.NONE,
    val gridSpacingPx: Float = 64f,
    val gridOpacity: Float = 0.3f,
    val gridRotationDeg: Float = 0f,
    val gridColorArgb: Long = 0xFF5A80FFL,
    val perspectiveMode: PerspectiveMode = PerspectiveMode.NONE,
    val horizonY: Float = 0.45f,
    val vp1X: Float = 0.15f,
    val vp2X: Float = 0.85f,
    val vp3X: Float = 0.5f,
    val vp3Y: Float = 0.05f,
    val perspectiveSnap: Boolean = false,
    val showBleedGuides: Boolean = false,
    val showSafeArea: Boolean = false,
    val bleedMarginPx: Float = 36f,
    val safeMarginPx: Float = 64f,
    val showPageNumber: Boolean = false
)

@Immutable
data class CharacterGuideConfig(
    val enabled: Boolean = false,
    val faceStyle: FaceGuideStyle = FaceGuideStyle.SHONEN,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.44f,
    val scale: Float = 0.44f, // head circle diameter relative to min(width, height)
    val rotationDeg: Float = 0f,
    val opacity: Float = 0.72f,
    val colorArgb: Long = 0xFF2EA8FFL, // classic non-photo sketch blue
    val locked: Boolean = false,
    val editModeOnCanvas: Boolean = false,
    val showFaceOutline: Boolean = true,
    val showConstructionLines: Boolean = true,
    val eyeStyle: EyeGuideStyle = EyeGuideStyle.NONE,
    val eyesLockedToFace: Boolean = true,
    val eyeScale: Float = 1.0f,
    val eyeSpacing: Float = 1.0f,
    val eyeOffsetY: Float = 0f, // normalized relative to head radius
    val eyeTiltDeg: Float = 0f,
    val eyeCenterX: Float = 0.5f,
    val eyeCenterY: Float = 0.46f,
    val eyeBaseScale: Float = 0.44f,
    val eyeBaseRotDeg: Float = 0f,
    val hairStyle: HairGuideStyle = HairGuideStyle.NONE,
    val hairScale: Float = 1.0f,
    val hairOffsetY: Float = 0f
)

@Immutable
data class MangaPage(
    val id: String,
    val name: String,
    val chapterName: String = "Chapter 1",
    val orderIndex: Int = 0,
    val canvasBgMode: CanvasBgMode = CanvasBgMode.WHITE,
    val bgColorArgb: Long = 0xFFFFFFFFL,
    val layers: List<LayerMeta> = emptyList(),
    val vectorStrokes: List<VectorStroke> = emptyList(),
    val panels: List<MangaPanel> = emptyList(),
    val textObjects: List<TextObject> = emptyList(),
    val speechBubbles: List<SpeechBubble> = emptyList(),
    val marginPx: Float = 44f,
    val gutterPx: Float = 22f,
    val panelBordersLocked: Boolean = false,
    val clipToActivePanel: Boolean = true,
    val activePanelId: String? = null,
    val thumbnailPath: String? = null
)

@Immutable
data class StudioProject(
    val id: String,
    val name: String,
    val category: ProjectCategory = ProjectCategory.BLANK,
    val widthPx: Int = 1200,
    val heightPx: Int = 1600,
    val dpi: Int = 300,
    val readingDirection: ReadingDirection = ReadingDirection.RTL,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val pages: List<MangaPage> = emptyList(),
    val activePageId: String = "",
    val guides: GuideConfig = GuideConfig(),
    val characterGuide: CharacterGuideConfig = CharacterGuideConfig(),
    val references: List<ReferenceImage> = emptyList(),
    val recentColors: List<Long> = emptyList(),
    val favoriteColors: List<Long> = emptyList(),
    val wasDirtyOnExit: Boolean = false
)

@Immutable
data class ColorPalette(
    val id: String,
    val name: String,
    val colors: List<Long>,
    val isCustom: Boolean = false
)

@Immutable
data class ImportedFont(
    val id: String,
    val name: String,
    val filePath: String, // empty if built-in
    val isBuiltIn: Boolean = false,
    val category: String = "Manga"
)

@Immutable
data class HistoryItem(
    val id: String,
    val label: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Immutable
data class AppSettings(
    val darkTheme: Boolean = true,
    val accentTheme: AccentTheme = AccentTheme.INDIGO,
    val uiScale: Float = 1.0f,
    val defaultWidthPx: Int = 1200,
    val defaultHeightPx: Int = 1600,
    val defaultDpi: Int = 300,
    val defaultBgMode: CanvasBgMode = CanvasBgMode.WHITE,
    val defaultBrushId: String = "g_pen",
    val rememberBrushSize: Boolean = true,
    val pressureSensitivity: Float = 1.0f,
    val globalStabilization: Float = 0.35f,
    val autosaveEnabled: Boolean = true,
    val autosaveIntervalSec: Int = 30,
    val historyLimit: Int = 30,
    val toolbarSide: ToolbarSide = ToolbarSide.LEFT,
    val twoFingerTapUndo: Boolean = true,
    val threeFingerTapRedo: Boolean = true,
    val longPressEyedropper: Boolean = true,
    val fingerDrawingEnabled: Boolean = true,
    val showNavigator: Boolean = true
)

@Immutable
data class EraserSettings(
    val mode: EraserMode = EraserMode.HARD_PIXEL,
    val vectorSubMode: VectorEraserSubMode = VectorEraserSubMode.WHOLE_STROKE,
    val sizePx: Float = 26f,
    val opacity: Float = 1f,
    val hardness: Float = 0.9f,
    val stabilization: Float = 0.2f,
    val pressureSize: Boolean = true,
    val areaTolerance: Int = 24
)

@Immutable
data class FillSettings(
    val tolerance: Int = 34,
    val expandPx: Int = 1,
    val sampleAllLayers: Boolean = true,
    val opacity: Float = 1f,
    val contiguousOnly: Boolean = true,
    val eraseFill: Boolean = false
)

@Immutable
data class GradientSettings(
    val type: GradientType = GradientType.LINEAR,
    val secondaryColorArgb: Long = 0xFF7C6AF6L,
    val opacity: Float = 0.85f
)

@Immutable
data class StorageStats(
    val projectsBytes: Long = 0L,
    val brushesBytes: Long = 0L,
    val fontsBytes: Long = 0L,
    val cacheBytes: Long = 0L,
    val availableDeviceBytes: Long = 0L
)
