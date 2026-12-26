package com.example.model

enum class StudioRoute {
    HOME,
    WORKSPACE,
    BRUSH_STUDIO,
    EXPORT_STUDIO,
    TUTORIAL_LAB,
    SETTINGS
}

enum class InspectorTab(val label: String) {
    LAYERS("Layers"),
    BRUSH("Brush"),
    COLOR("Colour"),
    PANELS("Panels"),
    TEXT("Text"),
    GUIDES("Guides"),
    CHARACTER("Character"),
    PAGES("Pages"),
    HISTORY("History")
}

enum class ToolType(val label: String) {
    SELECT("Select"),
    MOVE("Move"),
    TRANSFORM("Transform"),
    PEN("Pen"),
    PENCIL("Pencil"),
    BRUSH("Brush"),
    AIRBRUSH("Airbrush"),
    ERASER("Eraser"),
    FILL("Fill"),
    GRADIENT("Gradient"),
    EYEDROPPER("Picker"),
    TEXT("Text"),
    BUBBLE("Bubble"),
    RULER("Ruler"),
    PANEL("Panel")
}

enum class BrushCategory(val label: String) {
    BASIC("Basic"),
    INK("G-Pen & Ink"),
    HAIR("Anime Hair"),
    SHADING("Shading"),
    WATERCOLOUR("Watercolour"),
    PAINTING("Painting"),
    AIRBRUSH("Airbrush"),
    TEXTURE("Texture"),
    EFFECTS("Effects"),
    CUSTOM("Custom")
}

enum class BrushEngineType {
    ROUND_SMOOTH,
    GPEN_INK,
    PENCIL_GRAIN,
    CALLIGRAPHY,
    ANIME_HAIR,
    CROSS_HATCH,
    SHADING_SOFT,
    HARD_SHADOW,
    WATERCOLOUR,
    PAINT_BRISTLE,
    AIRBRUSH,
    TEXTURE_STAMP,
    SPARKLE,
    SMOKE,
    SPEED_LINE,
    ENERGY_GLOW,
    CUSTOM_TIP_PNG
}

enum class EraserMode(val label: String, val summary: String) {
    HARD_PIXEL("Hard Pixel", "Sharp crisp pixel cleanup"),
    SOFT("Soft", "Feathered pressure erasing"),
    HARD_ROUND("Hard Round", "Precise circular hard edge"),
    SOFT_ROUND("Soft Round", "Feathered circular cleanup"),
    BRUSH_SHAPED("Brush Shape", "Erases using active brush engine"),
    VECTOR("Vector", "Removes whole/intersected strokes"),
    PRECISION("Precision", "Ultra-fine tip for eyes & ink"),
    SELECTION("Selection", "Erases only inside selection"),
    AREA("Area", "Flood-erases enclosed colour area"),
    TRANSPARENT_MODE("Transparent", "Turns active brush into eraser"),
    INSTANT_STROKE("Instant Erase", "Tap a line or circle to remove it cleanly")
}

enum class VectorEraserSubMode(val label: String) {
    WHOLE_STROKE("Whole Stroke"),
    TO_INTERSECTION("To Intersection"),
    SEGMENT("Touched Segment")
}

enum class LayerType(val label: String) {
    RASTER("Raster"),
    VECTOR("Vector"),
    SKETCH("Sketch"),
    INK("Ink"),
    COLOUR("Colour"),
    SHADING("Shading"),
    TEXT("Text"),
    IMAGE("Image"),
    BACKGROUND("Background"),
    PANEL_BORDER("Panel Border"),
    REFERENCE("Reference"),
    GROUP("Group Folder")
}

enum class BlendModeType(val label: String) {
    NORMAL("Normal"),
    MULTIPLY("Multiply"),
    SCREEN("Screen"),
    OVERLAY("Overlay"),
    SOFT_LIGHT("Soft Light"),
    HARD_LIGHT("Hard Light"),
    ADD_GLOW("Add / Glow"),
    DARKEN("Darken"),
    LIGHTEN("Lighten"),
    COLOR_DODGE("Colour Dodge"),
    COLOR_BURN("Colour Burn")
}

enum class ProjectCategory(val label: String) {
    BLANK("Blank Canvas"),
    MANGA("Manga Page"),
    ILLUSTRATION("Illustration"),
    COMIC("Comic Page"),
    CUSTOM("Custom Canvas")
}

enum class CanvasBgMode(val label: String) {
    WHITE("White"),
    TRANSPARENT("Transparent"),
    CUSTOM("Custom Colour")
}

enum class SaveStatus(val label: String) {
    IDLE("Ready"),
    SAVING("Saving…"),
    SAVED("Saved"),
    FAILED("Save failed")
}

enum class AccentTheme(val label: String, val swatchHex: Long) {
    INDIGO("Violet", 0xFF7C6AF6L),
    CYAN("Cyan", 0xFF2EC5E6L),
    CRIMSON("Crimson", 0xFFE85670L),
    AMBER("Amber", 0xFFF2A93BL)
}

enum class ReadingDirection(val label: String) {
    RTL("Manga (Right-to-Left)"),
    LTR("Comic / Webtoon (Left-to-Right)")
}

enum class RulerType(val label: String) {
    NONE("Off"),
    STRAIGHT("Straight"),
    HORIZONTAL("Horizontal"),
    VERTICAL("Vertical"),
    CIRCLE("Circle"),
    ELLIPSE("Ellipse"),
    CURVE("Curve"),
    PARALLEL("Parallel")
}

enum class SymmetryMode(val label: String) {
    NONE("Off"),
    VERTICAL("Vertical"),
    HORIZONTAL("Horizontal"),
    FOUR_WAY("4-Way"),
    RADIAL("Radial")
}

enum class GridType(val label: String) {
    NONE("Off"),
    SQUARE("Square"),
    DOT("Dot"),
    ISOMETRIC("Isometric")
}

enum class PerspectiveMode(val label: String) {
    NONE("Off"),
    ONE_POINT("1-Point"),
    TWO_POINT("2-Point"),
    THREE_POINT("3-Point")
}

enum class SelectionMode(val label: String) {
    RECTANGLE("Rectangle"),
    ELLIPSE("Ellipse"),
    LASSO("Lasso"),
    POLYGON("Polygon"),
    MAGIC_WAND("Magic Wand"),
    QUICK("Quick Select")
}

enum class GradientType(val label: String) {
    LINEAR("Linear"),
    RADIAL("Radial"),
    FG_TRANSPARENT("FG → Clear"),
    MULTI_STOP("Multi-Stop")
}

enum class BubbleStyle(val label: String) {
    NORMAL("Dialogue"),
    THOUGHT("Thought"),
    SHOUT("Shouting"),
    WHISPER("Whisper"),
    NARRATION("Narration"),
    RECTANGLE("Rect Box"),
    ROUNDED("Rounded"),
    EXPLOSION("Explosion"),
    CLOUD("Cloud"),
    SFX_BANNER("SFX Style")
}

enum class ExportFormat(val label: String, val extension: String, val mime: String) {
    PNG("PNG", "png", "image/png"),
    JPG("JPG", "jpg", "image/jpeg"),
    WEBP("WEBP", "webp", "image/webp"),
    PDF("Print PDF", "pdf", "application/pdf"),
    ZIP("Chapter ZIP", "zip", "application/zip")
}

enum class ExportScope(val label: String) {
    CURRENT_PAGE("Current Page"),
    ALL_PAGES("All Pages"),
    FULL_CHAPTER("Full Chapter")
}

enum class TextAlignMode(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

enum class ToolbarSide(val label: String) {
    LEFT("Left"),
    RIGHT("Right")
}

enum class FaceGuideStyle(val label: String, val summary: String) {
    SHONEN("Shonen", "Sharp balanced jaw"),
    SHOJO("Shojo", "Soft slender chin"),
    CHIBI("Chibi", "Cute round head"),
    THREE_QUARTER_L("3/4 Left", "Turned left angle"),
    THREE_QUARTER_R("3/4 Right", "Turned right angle"),
    SIDE_PROFILE("Profile", "Side view guide")
}

enum class EyeGuideStyle(val label: String) {
    NONE("Off"),
    SHONEN("Sharp"),
    SHOJO("Large"),
    CALM("Narrow"),
    CUTE("Round"),
    DETERMINED("Fierce"),
    CLOSED("Closed")
}

enum class HairGuideStyle(val label: String) {
    NONE("Off"),
    SPIKY("Spiky"),
    BOB("Bob Cut"),
    LONG_FLOW("Long Flow"),
    SIDE_BANGS("Side Bangs"),
    PONYTAIL("Ponytail"),
    WAVY("Layered"),
    TWIN_TAILS("Twin Tails")
}
