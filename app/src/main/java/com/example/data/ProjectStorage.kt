package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.StatFs
import com.example.model.BlendModeType
import com.example.model.BrushCategory
import com.example.model.BrushEngineType
import com.example.model.BrushPreset
import com.example.model.BubbleStyle
import com.example.model.CanvasBgMode
import com.example.model.CanvasPoint
import com.example.model.CharacterGuideConfig
import com.example.model.EyeGuideStyle
import com.example.model.FaceGuideStyle
import com.example.model.GridType
import com.example.model.GuideConfig
import com.example.model.HairGuideStyle
import com.example.model.LayerMeta
import com.example.model.LayerType
import com.example.model.MangaPage
import com.example.model.MangaPanel
import com.example.model.PanelPoint
import com.example.model.PerspectiveMode
import com.example.model.ProjectCategory
import com.example.model.ReadingDirection
import com.example.model.ReferenceImage
import com.example.model.RulerType
import com.example.model.SpeechBubble
import com.example.model.StorageStats
import com.example.model.StudioProject
import com.example.model.SymmetryMode
import com.example.model.TextAlignMode
import com.example.model.TextObject
import com.example.model.ToolType
import com.example.model.VectorStroke
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Lossless native editable project storage.
 * Structure per project:
 *   filesDir/projects/<id>/project.json    -> full editable metadata, layers, panels, bubbles, text, vector strokes, guides
 *   filesDir/projects/<id>/layers/<lid>.png -> lossless ARGB_8888 bitmap per layer (NEVER flattened)
 *   filesDir/projects/<id>/thumbs/<pid>.png -> cached page thumbnail
 */
class ProjectStorage(private val context: Context) {

    val projectsDir: File get() = File(context.filesDir, "projects").apply { mkdirs() }
    val brushesDir: File get() = File(context.filesDir, "brushes").apply { mkdirs() }
    val fontsDir: File get() = File(context.filesDir, "fonts").apply { mkdirs() }
    val importsDir: File get() = File(context.filesDir, "imports").apply { mkdirs() }
    val exportsCacheDir: File get() = File(context.cacheDir, "exports").apply { mkdirs() }

    fun projectDir(projectId: String): File = File(projectsDir, projectId).apply { mkdirs() }
    fun layersDir(projectId: String): File = File(projectDir(projectId), "layers").apply { mkdirs() }
    fun thumbsDir(projectId: String): File = File(projectDir(projectId), "thumbs").apply { mkdirs() }

    fun layerPngFile(projectId: String, layerId: String): File =
        File(layersDir(projectId), "$layerId.png")

    fun thumbPngFile(projectId: String, pageId: String): File =
        File(thumbsDir(projectId), "$pageId.png")

    suspend fun saveProject(
        project: StudioProject,
        layerBitmaps: Map<String, Bitmap>,
        pageThumbnails: Map<String, Bitmap> = emptyMap()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = projectDir(project.id)
            val tmpJson = File(dir, "project.json.tmp")
            val targetJson = File(dir, "project.json")

            // Write each layer bitmap losslessly (atomic via tmp rename)
            layerBitmaps.forEach { (layerId, bmp) ->
                if (!bmp.isRecycled) {
                    val tmpPng = File(layersDir(project.id), "$layerId.png.tmp")
                    val targetPng = layerPngFile(project.id, layerId)
                    FileOutputStream(tmpPng).use { fos ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                        fos.flush()
                    }
                    if (!tmpPng.renameTo(targetPng)) {
                        tmpPng.copyTo(targetPng, overwrite = true)
                        tmpPng.delete()
                    }
                }
            }

            // Write thumbnails
            pageThumbnails.forEach { (pageId, bmp) ->
                if (!bmp.isRecycled) {
                    val target = thumbPngFile(project.id, pageId)
                    FileOutputStream(target).use { fos ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 90, fos)
                        fos.flush()
                    }
                }
            }

            val json = serializeProject(project)
            tmpJson.writeText(json.toString(2))
            if (!tmpJson.renameTo(targetJson)) {
                tmpJson.copyTo(targetJson, overwrite = true)
                tmpJson.delete()
            }
            Unit
        }
    }

    suspend fun loadProject(projectId: String): Result<Pair<StudioProject, Map<String, Bitmap>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(projectDir(projectId), "project.json")
                require(file.exists()) { "Project file not found." }
                val json = JSONObject(file.readText())
                val project = deserializeProject(json)
                val bitmaps = mutableMapOf<String, Bitmap>()
                project.pages.forEach { page ->
                    page.layers.forEach { layer ->
                        val f = layerPngFile(projectId, layer.id)
                        if (f.exists()) {
                            val opts = BitmapFactory.Options().apply {
                                inMutable = true
                                inPreferredConfig = Bitmap.Config.ARGB_8888
                            }
                            BitmapFactory.decodeFile(f.absolutePath, opts)?.let {
                                bitmaps[layer.id] = it
                            }
                        }
                    }
                }
                project to bitmaps
            }
        }

    suspend fun duplicateProject(sourceId: String, newId: String, newName: String): Result<StudioProject> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = projectDir(sourceId)
                val dst = projectDir(newId)
                src.copyRecursively(dst, overwrite = true)
                val loaded = deserializeProject(JSONObject(File(dst, "project.json").readText()))
                val updated = loaded.copy(
                    id = newId,
                    name = newName,
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    pages = loaded.pages.map { page ->
                        page.copy(
                            thumbnailPath = page.thumbnailPath?.let { thumbPngFile(newId, page.id).absolutePath }
                        )
                    }
                )
                File(dst, "project.json").writeText(serializeProject(updated).toString(2))
                updated
            }
        }

    suspend fun deleteProject(projectId: String) = withContext(Dispatchers.IO) {
        File(projectsDir, projectId).deleteRecursively()
    }

    suspend fun computeStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val statFs = runCatching { StatFs(context.filesDir.absolutePath) }.getOrNull()
        StorageStats(
            projectsBytes = folderSize(projectsDir),
            brushesBytes = folderSize(brushesDir),
            fontsBytes = folderSize(fontsDir),
            cacheBytes = folderSize(exportsCacheDir),
            availableDeviceBytes = statFs?.availableBytes ?: 0L
        )
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        exportsCacheDir.listFiles()?.forEach { it.deleteRecursively() }
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    // ─── BRUSH JSON PRESET IMPORT/EXPORT ───
    fun serializeBrush(b: BrushPreset): String = JSONObject().apply {
        put("format", "koma_brush_v1")
        put("id", b.id)
        put("name", b.name)
        put("category", b.category.name)
        put("engineType", b.engineType.name)
        put("sizePx", b.sizePx.toDouble())
        put("minSizePx", b.minSizePx.toDouble())
        put("maxSizePx", b.maxSizePx.toDouble())
        put("opacity", b.opacity.toDouble())
        put("flow", b.flow.toDouble())
        put("hardness", b.hardness.toDouble())
        put("spacing", b.spacing.toDouble())
        put("stabilization", b.stabilization.toDouble())
        put("pressureSize", b.pressureSize)
        put("pressureOpacity", b.pressureOpacity)
        put("pressureResponse", b.pressureResponse.toDouble())
        put("startTaper", b.startTaper.toDouble())
        put("endTaper", b.endTaper.toDouble())
        put("softness", b.softness.toDouble())
        put("grainIntensity", b.grainIntensity.toDouble())
        put("textureStrength", b.textureStrength.toDouble())
        put("scatter", b.scatter.toDouble())
        put("angleDeg", b.angleDeg.toDouble())
        put("followStrokeAngle", b.followStrokeAngle)
        put("hairStrandDensity", b.hairStrandDensity)
        put("strandSpacing", b.strandSpacing.toDouble())
        put("hatchAngleDeg", b.hatchAngleDeg.toDouble())
        put("blendMode", b.blendMode.name)
        put("isFavorite", b.isFavorite)
        put("isCustom", b.isCustom)
        put("isImported", b.isImported)
        put("tipImagePath", b.tipImagePath ?: "")
        put("textureImagePath", b.textureImagePath ?: "")
        put("defaultTool", b.defaultTool.name)
        put("description", b.description)
    }.toString(2)

    fun deserializeBrush(raw: String): BrushPreset {
        val o = JSONObject(raw)
        return BrushPreset(
            id = o.optString("id"),
            name = o.optString("name", "Custom Brush"),
            category = enumOr(o.optString("category"), BrushCategory.CUSTOM),
            engineType = enumOr(o.optString("engineType"), BrushEngineType.ROUND_SMOOTH),
            sizePx = o.optDouble("sizePx", 16.0).toFloat(),
            minSizePx = o.optDouble("minSizePx", 1.0).toFloat(),
            maxSizePx = o.optDouble("maxSizePx", 180.0).toFloat(),
            opacity = o.optDouble("opacity", 1.0).toFloat(),
            flow = o.optDouble("flow", 1.0).toFloat(),
            hardness = o.optDouble("hardness", 0.85).toFloat(),
            spacing = o.optDouble("spacing", 0.12).toFloat(),
            stabilization = o.optDouble("stabilization", 0.35).toFloat(),
            pressureSize = o.optBoolean("pressureSize", true),
            pressureOpacity = o.optBoolean("pressureOpacity", false),
            pressureResponse = o.optDouble("pressureResponse", 1.0).toFloat(),
            startTaper = o.optDouble("startTaper", 0.25).toFloat(),
            endTaper = o.optDouble("endTaper", 0.35).toFloat(),
            softness = o.optDouble("softness", 0.15).toFloat(),
            grainIntensity = o.optDouble("grainIntensity", 0.0).toFloat(),
            textureStrength = o.optDouble("textureStrength", 0.0).toFloat(),
            scatter = o.optDouble("scatter", 0.0).toFloat(),
            angleDeg = o.optDouble("angleDeg", 0.0).toFloat(),
            followStrokeAngle = o.optBoolean("followStrokeAngle", false),
            hairStrandDensity = o.optInt("hairStrandDensity", 5),
            strandSpacing = o.optDouble("strandSpacing", 0.35).toFloat(),
            hatchAngleDeg = o.optDouble("hatchAngleDeg", 45.0).toFloat(),
            blendMode = enumOr(o.optString("blendMode"), BlendModeType.NORMAL),
            isFavorite = o.optBoolean("isFavorite", false),
            isCustom = o.optBoolean("isCustom", true),
            isImported = o.optBoolean("isImported", false),
            tipImagePath = o.optString("tipImagePath").ifBlank { null },
            textureImagePath = o.optString("textureImagePath").ifBlank { null },
            defaultTool = enumOr(o.optString("defaultTool"), ToolType.BRUSH),
            description = o.optString("description", "")
        )
    }

    // ─── PROJECT SERIALIZATION ───
    private fun serializeProject(p: StudioProject): JSONObject = JSONObject().apply {
        put("format", "koma_project_v1")
        put("id", p.id)
        put("name", p.name)
        put("category", p.category.name)
        put("widthPx", p.widthPx)
        put("heightPx", p.heightPx)
        put("dpi", p.dpi)
        put("readingDirection", p.readingDirection.name)
        put("createdAt", p.createdAt)
        put("updatedAt", p.updatedAt)
        put("activePageId", p.activePageId)
        put("wasDirtyOnExit", p.wasDirtyOnExit)
        put("recentColors", JSONArray().apply { p.recentColors.forEach { put(it) } })
        put("favoriteColors", JSONArray().apply { p.favoriteColors.forEach { put(it) } })
        put("guides", serializeGuides(p.guides))
        put("characterGuide", serializeCharacterGuide(p.characterGuide))
        put("references", JSONArray().apply { p.references.forEach { put(serializeRef(it)) } })
        put("pages", JSONArray().apply { p.pages.forEach { put(serializePage(it)) } })
    }

    private fun serializeGuides(g: GuideConfig): JSONObject = JSONObject().apply {
        put("rulerType", g.rulerType.name)
        put("rulerX", g.rulerX.toDouble())
        put("rulerY", g.rulerY.toDouble())
        put("rulerAngleDeg", g.rulerAngleDeg.toDouble())
        put("rulerRadius", g.rulerRadius.toDouble())
        put("rulerEllipseRatio", g.rulerEllipseRatio.toDouble())
        put("rulerSnapEnabled", g.rulerSnapEnabled)
        put("symmetryMode", g.symmetryMode.name)
        put("symmetryCenterX", g.symmetryCenterX.toDouble())
        put("symmetryCenterY", g.symmetryCenterY.toDouble())
        put("radialSegments", g.radialSegments)
        put("gridType", g.gridType.name)
        put("gridSpacingPx", g.gridSpacingPx.toDouble())
        put("gridOpacity", g.gridOpacity.toDouble())
        put("gridRotationDeg", g.gridRotationDeg.toDouble())
        put("gridColorArgb", g.gridColorArgb)
        put("perspectiveMode", g.perspectiveMode.name)
        put("horizonY", g.horizonY.toDouble())
        put("vp1X", g.vp1X.toDouble())
        put("vp2X", g.vp2X.toDouble())
        put("vp3X", g.vp3X.toDouble())
        put("vp3Y", g.vp3Y.toDouble())
        put("perspectiveSnap", g.perspectiveSnap)
        put("showBleedGuides", g.showBleedGuides)
        put("showSafeArea", g.showSafeArea)
        put("bleedMarginPx", g.bleedMarginPx.toDouble())
        put("safeMarginPx", g.safeMarginPx.toDouble())
        put("showPageNumber", g.showPageNumber)
    }

    private fun serializeCharacterGuide(c: CharacterGuideConfig): JSONObject = JSONObject().apply {
        put("enabled", c.enabled)
        put("faceStyle", c.faceStyle.name)
        put("centerX", c.centerX.toDouble())
        put("centerY", c.centerY.toDouble())
        put("scale", c.scale.toDouble())
        put("rotationDeg", c.rotationDeg.toDouble())
        put("opacity", c.opacity.toDouble())
        put("colorArgb", c.colorArgb)
        put("locked", c.locked)
        put("showFaceOutline", c.showFaceOutline)
        put("showConstructionLines", c.showConstructionLines)
        put("eyeStyle", c.eyeStyle.name)
        put("eyesLockedToFace", c.eyesLockedToFace)
        put("eyeScale", c.eyeScale.toDouble())
        put("eyeSpacing", c.eyeSpacing.toDouble())
        put("eyeOffsetY", c.eyeOffsetY.toDouble())
        put("eyeTiltDeg", c.eyeTiltDeg.toDouble())
        put("eyeCenterX", c.eyeCenterX.toDouble())
        put("eyeCenterY", c.eyeCenterY.toDouble())
        put("eyeBaseScale", c.eyeBaseScale.toDouble())
        put("eyeBaseRotDeg", c.eyeBaseRotDeg.toDouble())
        put("hairStyle", c.hairStyle.name)
        put("hairScale", c.hairScale.toDouble())
        put("hairOffsetY", c.hairOffsetY.toDouble())
    }

    private fun serializeRef(r: ReferenceImage): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("name", r.name)
        put("filePath", r.filePath)
        put("x", r.x.toDouble())
        put("y", r.y.toDouble())
        put("width", r.width.toDouble())
        put("height", r.height.toDouble())
        put("opacity", r.opacity.toDouble())
        put("zoom", r.zoom.toDouble())
        put("rotationDeg", r.rotationDeg.toDouble())
        put("visible", r.visible)
        put("locked", r.locked)
    }

    private fun serializePage(pg: MangaPage): JSONObject = JSONObject().apply {
        put("id", pg.id)
        put("name", pg.name)
        put("chapterName", pg.chapterName)
        put("orderIndex", pg.orderIndex)
        put("canvasBgMode", pg.canvasBgMode.name)
        put("bgColorArgb", pg.bgColorArgb)
        put("marginPx", pg.marginPx.toDouble())
        put("gutterPx", pg.gutterPx.toDouble())
        put("panelBordersLocked", pg.panelBordersLocked)
        put("clipToActivePanel", pg.clipToActivePanel)
        put("activePanelId", pg.activePanelId ?: "")
        put("thumbnailPath", pg.thumbnailPath ?: "")
        put("layers", JSONArray().apply { pg.layers.forEach { put(serializeLayer(it)) } })
        put("panels", JSONArray().apply { pg.panels.forEach { put(serializePanel(it)) } })
        put("vectorStrokes", JSONArray().apply { pg.vectorStrokes.forEach { put(serializeStroke(it)) } })
        put("textObjects", JSONArray().apply { pg.textObjects.forEach { put(serializeText(it)) } })
        put("speechBubbles", JSONArray().apply { pg.speechBubbles.forEach { put(serializeBubble(it)) } })
    }

    private fun serializeLayer(l: LayerMeta): JSONObject = JSONObject().apply {
        put("id", l.id)
        put("name", l.name)
        put("type", l.type.name)
        put("visible", l.visible)
        put("locked", l.locked)
        put("alphaLock", l.alphaLock)
        put("clipToBelow", l.clipToBelow)
        put("opacity", l.opacity.toDouble())
        put("blendMode", l.blendMode.name)
        put("colorLabelArgb", l.colorLabelArgb)
        put("groupId", l.groupId ?: "")
        put("isExpanded", l.isExpanded)
        put("offsetX", l.offsetX.toDouble())
        put("offsetY", l.offsetY.toDouble())
        put("scaleX", l.scaleX.toDouble())
        put("scaleY", l.scaleY.toDouble())
        put("rotationDeg", l.rotationDeg.toDouble())
        put("skewX", l.skewX.toDouble())
        put("flipH", l.flipH)
        put("flipV", l.flipV)
        put("imagePath", l.imagePath ?: "")
    }

    private fun serializePanel(p: MangaPanel): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("borderWidthPx", p.borderWidthPx.toDouble())
        put("borderColorArgb", p.borderColorArgb)
        put("fillColorArgb", p.fillColorArgb)
        put("clipDrawing", p.clipDrawing)
        put("locked", p.locked)
        put("orderIndex", p.orderIndex)
        put("vertices", JSONArray().apply {
            p.vertices.forEach { v ->
                put(JSONObject().apply { put("x", v.x.toDouble()); put("y", v.y.toDouble()) })
            }
        })
    }

    private fun serializeStroke(s: VectorStroke): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("layerId", s.layerId)
        put("brushId", s.brushId)
        put("colorArgb", s.colorArgb)
        put("sizePx", s.sizePx.toDouble())
        put("opacity", s.opacity.toDouble())
        put("isEraser", s.isEraser)
        put("points", JSONArray().apply {
            s.points.forEach { pt ->
                put(JSONArray().apply {
                    put(pt.x.toDouble()); put(pt.y.toDouble()); put(pt.pressure.toDouble()); put(pt.tilt.toDouble())
                })
            }
        })
    }

    private fun serializeText(t: TextObject): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("layerId", t.layerId)
        put("text", t.text)
        put("x", t.x.toDouble())
        put("y", t.y.toDouble())
        put("width", t.width.toDouble())
        put("height", t.height.toDouble())
        put("fontSizeSp", t.fontSizeSp.toDouble())
        put("fontFamilyId", t.fontFamilyId)
        put("colorArgb", t.colorArgb)
        put("strokeColorArgb", t.strokeColorArgb)
        put("strokeWidthPx", t.strokeWidthPx.toDouble())
        put("shadowEnabled", t.shadowEnabled)
        put("shadowColorArgb", t.shadowColorArgb)
        put("lineSpacing", t.lineSpacing.toDouble())
        put("letterSpacing", t.letterSpacing.toDouble())
        put("rotationDeg", t.rotationDeg.toDouble())
        put("opacity", t.opacity.toDouble())
        put("align", t.align.name)
        put("isBold", t.isBold)
        put("isItalic", t.isItalic)
        put("isSfx", t.isSfx)
        put("arcCurve", t.arcCurve.toDouble())
    }

    private fun serializeBubble(b: SpeechBubble): JSONObject = JSONObject().apply {
        put("id", b.id)
        put("style", b.style.name)
        put("x", b.x.toDouble())
        put("y", b.y.toDouble())
        put("width", b.width.toDouble())
        put("height", b.height.toDouble())
        put("tailTipX", b.tailTipX.toDouble())
        put("tailTipY", b.tailTipY.toDouble())
        put("fillColorArgb", b.fillColorArgb)
        put("outlineColorArgb", b.outlineColorArgb)
        put("outlineWidthPx", b.outlineWidthPx.toDouble())
        put("rotationDeg", b.rotationDeg.toDouble())
        put("opacity", b.opacity.toDouble())
        b.textObject?.let { put("textObject", serializeText(it)) }
    }

    private fun deserializeProject(o: JSONObject): StudioProject {
        val recentArr = o.optJSONArray("recentColors")
        val favArr = o.optJSONArray("favoriteColors")
        val refArr = o.optJSONArray("references")
        val pageArr = o.optJSONArray("pages")
        return StudioProject(
            id = o.getString("id"),
            name = o.optString("name", "Untitled"),
            category = enumOr(o.optString("category"), ProjectCategory.BLANK),
            widthPx = o.optInt("widthPx", 1200),
            heightPx = o.optInt("heightPx", 1600),
            dpi = o.optInt("dpi", 300),
            readingDirection = enumOr(o.optString("readingDirection"), ReadingDirection.RTL),
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
            activePageId = o.optString("activePageId", ""),
            wasDirtyOnExit = o.optBoolean("wasDirtyOnExit", false),
            recentColors = buildList { if (recentArr != null) for (i in 0 until recentArr.length()) add(recentArr.getLong(i)) },
            favoriteColors = buildList { if (favArr != null) for (i in 0 until favArr.length()) add(favArr.getLong(i)) },
            guides = o.optJSONObject("guides")?.let { deserializeGuides(it) } ?: GuideConfig(),
            characterGuide = o.optJSONObject("characterGuide")?.let { deserializeCharacterGuide(it) } ?: CharacterGuideConfig(),
            references = buildList { if (refArr != null) for (i in 0 until refArr.length()) add(deserializeRef(refArr.getJSONObject(i))) },
            pages = buildList { if (pageArr != null) for (i in 0 until pageArr.length()) add(deserializePage(pageArr.getJSONObject(i))) }
        )
    }

    private fun deserializeGuides(g: JSONObject): GuideConfig = GuideConfig(
        rulerType = enumOr(g.optString("rulerType"), RulerType.NONE),
        rulerX = g.optDouble("rulerX", 0.5).toFloat(),
        rulerY = g.optDouble("rulerY", 0.5).toFloat(),
        rulerAngleDeg = g.optDouble("rulerAngleDeg", 0.0).toFloat(),
        rulerRadius = g.optDouble("rulerRadius", 0.25).toFloat(),
        rulerEllipseRatio = g.optDouble("rulerEllipseRatio", 0.6).toFloat(),
        rulerSnapEnabled = g.optBoolean("rulerSnapEnabled", true),
        symmetryMode = enumOr(g.optString("symmetryMode"), SymmetryMode.NONE),
        symmetryCenterX = g.optDouble("symmetryCenterX", 0.5).toFloat(),
        symmetryCenterY = g.optDouble("symmetryCenterY", 0.5).toFloat(),
        radialSegments = g.optInt("radialSegments", 6),
        gridType = enumOr(g.optString("gridType"), GridType.NONE),
        gridSpacingPx = g.optDouble("gridSpacingPx", 64.0).toFloat(),
        gridOpacity = g.optDouble("gridOpacity", 0.3).toFloat(),
        gridRotationDeg = g.optDouble("gridRotationDeg", 0.0).toFloat(),
        gridColorArgb = g.optLong("gridColorArgb", 0xFF5A80FFL),
        perspectiveMode = enumOr(g.optString("perspectiveMode"), PerspectiveMode.NONE),
        horizonY = g.optDouble("horizonY", 0.45).toFloat(),
        vp1X = g.optDouble("vp1X", 0.15).toFloat(),
        vp2X = g.optDouble("vp2X", 0.85).toFloat(),
        vp3X = g.optDouble("vp3X", 0.5).toFloat(),
        vp3Y = g.optDouble("vp3Y", 0.05).toFloat(),
        perspectiveSnap = g.optBoolean("perspectiveSnap", false),
        showBleedGuides = g.optBoolean("showBleedGuides", false),
        showSafeArea = g.optBoolean("showSafeArea", false),
        bleedMarginPx = g.optDouble("bleedMarginPx", 36.0).toFloat(),
        safeMarginPx = g.optDouble("safeMarginPx", 64.0).toFloat(),
        showPageNumber = g.optBoolean("showPageNumber", false)
    )

    private fun deserializeCharacterGuide(c: JSONObject): CharacterGuideConfig = CharacterGuideConfig(
        enabled = c.optBoolean("enabled", false),
        faceStyle = enumOr(c.optString("faceStyle"), FaceGuideStyle.SHONEN),
        centerX = c.optDouble("centerX", 0.5).toFloat(),
        centerY = c.optDouble("centerY", 0.44).toFloat(),
        scale = c.optDouble("scale", 0.44).toFloat(),
        rotationDeg = c.optDouble("rotationDeg", 0.0).toFloat(),
        opacity = c.optDouble("opacity", 0.72).toFloat(),
        colorArgb = c.optLong("colorArgb", 0xFF2EA8FFL),
        locked = c.optBoolean("locked", false),
        editModeOnCanvas = false,
        showFaceOutline = c.optBoolean("showFaceOutline", true),
        showConstructionLines = c.optBoolean("showConstructionLines", true),
        eyeStyle = enumOr(c.optString("eyeStyle"), EyeGuideStyle.NONE),
        eyesLockedToFace = c.optBoolean("eyesLockedToFace", true),
        eyeScale = c.optDouble("eyeScale", 1.0).toFloat(),
        eyeSpacing = c.optDouble("eyeSpacing", 1.0).toFloat(),
        eyeOffsetY = c.optDouble("eyeOffsetY", 0.0).toFloat(),
        eyeTiltDeg = c.optDouble("eyeTiltDeg", 0.0).toFloat(),
        eyeCenterX = c.optDouble("eyeCenterX", 0.5).toFloat(),
        eyeCenterY = c.optDouble("eyeCenterY", 0.46).toFloat(),
        eyeBaseScale = c.optDouble("eyeBaseScale", 0.44).toFloat(),
        eyeBaseRotDeg = c.optDouble("eyeBaseRotDeg", 0.0).toFloat(),
        hairStyle = enumOr(c.optString("hairStyle"), HairGuideStyle.NONE),
        hairScale = c.optDouble("hairScale", 1.0).toFloat(),
        hairOffsetY = c.optDouble("hairOffsetY", 0.0).toFloat()
    )

    private fun deserializeRef(r: JSONObject): ReferenceImage = ReferenceImage(
        id = r.getString("id"),
        name = r.optString("name", "Reference"),
        filePath = r.optString("filePath", ""),
        x = r.optDouble("x", 24.0).toFloat(),
        y = r.optDouble("y", 120.0).toFloat(),
        width = r.optDouble("width", 140.0).toFloat(),
        height = r.optDouble("height", 180.0).toFloat(),
        opacity = r.optDouble("opacity", 0.9).toFloat(),
        zoom = r.optDouble("zoom", 1.0).toFloat(),
        rotationDeg = r.optDouble("rotationDeg", 0.0).toFloat(),
        visible = r.optBoolean("visible", true),
        locked = r.optBoolean("locked", false)
    )

    private fun deserializePage(pg: JSONObject): MangaPage {
        val layersArr = pg.optJSONArray("layers")
        val panelsArr = pg.optJSONArray("panels")
        val strokesArr = pg.optJSONArray("vectorStrokes")
        val textsArr = pg.optJSONArray("textObjects")
        val bubblesArr = pg.optJSONArray("speechBubbles")
        return MangaPage(
            id = pg.getString("id"),
            name = pg.optString("name", "Page 1"),
            chapterName = pg.optString("chapterName", "Chapter 1"),
            orderIndex = pg.optInt("orderIndex", 0),
            canvasBgMode = enumOr(pg.optString("canvasBgMode"), CanvasBgMode.WHITE),
            bgColorArgb = pg.optLong("bgColorArgb", 0xFFFFFFFFL),
            marginPx = pg.optDouble("marginPx", 44.0).toFloat(),
            gutterPx = pg.optDouble("gutterPx", 22.0).toFloat(),
            panelBordersLocked = pg.optBoolean("panelBordersLocked", false),
            clipToActivePanel = pg.optBoolean("clipToActivePanel", true),
            activePanelId = pg.optString("activePanelId").ifBlank { null },
            thumbnailPath = pg.optString("thumbnailPath").ifBlank { null },
            layers = buildList { if (layersArr != null) for (i in 0 until layersArr.length()) add(deserializeLayer(layersArr.getJSONObject(i))) },
            panels = buildList { if (panelsArr != null) for (i in 0 until panelsArr.length()) add(deserializePanel(panelsArr.getJSONObject(i))) },
            vectorStrokes = buildList { if (strokesArr != null) for (i in 0 until strokesArr.length()) add(deserializeStroke(strokesArr.getJSONObject(i))) },
            textObjects = buildList { if (textsArr != null) for (i in 0 until textsArr.length()) add(deserializeText(textsArr.getJSONObject(i))) },
            speechBubbles = buildList { if (bubblesArr != null) for (i in 0 until bubblesArr.length()) add(deserializeBubble(bubblesArr.getJSONObject(i))) }
        )
    }

    private fun deserializeLayer(l: JSONObject): LayerMeta = LayerMeta(
        id = l.getString("id"),
        name = l.optString("name", "Layer"),
        type = enumOr(l.optString("type"), LayerType.RASTER),
        visible = l.optBoolean("visible", true),
        locked = l.optBoolean("locked", false),
        alphaLock = l.optBoolean("alphaLock", false),
        clipToBelow = l.optBoolean("clipToBelow", false),
        opacity = l.optDouble("opacity", 1.0).toFloat(),
        blendMode = enumOr(l.optString("blendMode"), BlendModeType.NORMAL),
        colorLabelArgb = l.optLong("colorLabelArgb", 0L),
        groupId = l.optString("groupId").ifBlank { null },
        isExpanded = l.optBoolean("isExpanded", true),
        offsetX = l.optDouble("offsetX", 0.0).toFloat(),
        offsetY = l.optDouble("offsetY", 0.0).toFloat(),
        scaleX = l.optDouble("scaleX", 1.0).toFloat(),
        scaleY = l.optDouble("scaleY", 1.0).toFloat(),
        rotationDeg = l.optDouble("rotationDeg", 0.0).toFloat(),
        skewX = l.optDouble("skewX", 0.0).toFloat(),
        flipH = l.optBoolean("flipH", false),
        flipV = l.optBoolean("flipV", false),
        imagePath = l.optString("imagePath").ifBlank { null }
    )

    private fun deserializePanel(p: JSONObject): MangaPanel {
        val vArr = p.optJSONArray("vertices")
        return MangaPanel(
            id = p.getString("id"),
            name = p.optString("name", "Panel"),
            borderWidthPx = p.optDouble("borderWidthPx", 6.0).toFloat(),
            borderColorArgb = p.optLong("borderColorArgb", 0xFF000000L),
            fillColorArgb = p.optLong("fillColorArgb", 0L),
            clipDrawing = p.optBoolean("clipDrawing", true),
            locked = p.optBoolean("locked", false),
            orderIndex = p.optInt("orderIndex", 0),
            vertices = buildList {
                if (vArr != null) for (i in 0 until vArr.length()) {
                    val vo = vArr.getJSONObject(i)
                    add(PanelPoint(vo.optDouble("x", 0.0).toFloat(), vo.optDouble("y", 0.0).toFloat()))
                }
            }
        )
    }

    private fun deserializeStroke(s: JSONObject): VectorStroke {
        val pts = s.optJSONArray("points")
        return VectorStroke(
            id = s.getString("id"),
            layerId = s.optString("layerId", ""),
            brushId = s.optString("brushId", "g_pen"),
            colorArgb = s.optLong("colorArgb", 0xFF000000L),
            sizePx = s.optDouble("sizePx", 8.0).toFloat(),
            opacity = s.optDouble("opacity", 1.0).toFloat(),
            isEraser = s.optBoolean("isEraser", false),
            points = buildList {
                if (pts != null) for (i in 0 until pts.length()) {
                    val a = pts.getJSONArray(i)
                    add(CanvasPoint(
                        x = a.optDouble(0, 0.0).toFloat(),
                        y = a.optDouble(1, 0.0).toFloat(),
                        pressure = a.optDouble(2, 1.0).toFloat(),
                        tilt = a.optDouble(3, 0.0).toFloat()
                    ))
                }
            }
        )
    }

    private fun deserializeText(t: JSONObject): TextObject = TextObject(
        id = t.getString("id"),
        layerId = t.optString("layerId", ""),
        text = t.optString("text", ""),
        x = t.optDouble("x", 300.0).toFloat(),
        y = t.optDouble("y", 300.0).toFloat(),
        width = t.optDouble("width", 260.0).toFloat(),
        height = t.optDouble("height", 120.0).toFloat(),
        fontSizeSp = t.optDouble("fontSizeSp", 34.0).toFloat(),
        fontFamilyId = t.optString("fontFamilyId", "comic_neue"),
        colorArgb = t.optLong("colorArgb", 0xFF111111L),
        strokeColorArgb = t.optLong("strokeColorArgb", 0xFFFFFFFFL),
        strokeWidthPx = t.optDouble("strokeWidthPx", 0.0).toFloat(),
        shadowEnabled = t.optBoolean("shadowEnabled", false),
        shadowColorArgb = t.optLong("shadowColorArgb", 0x88000000L),
        lineSpacing = t.optDouble("lineSpacing", 1.15).toFloat(),
        letterSpacing = t.optDouble("letterSpacing", 0.0).toFloat(),
        rotationDeg = t.optDouble("rotationDeg", 0.0).toFloat(),
        opacity = t.optDouble("opacity", 1.0).toFloat(),
        align = enumOr(t.optString("align"), TextAlignMode.CENTER),
        isBold = t.optBoolean("isBold", false),
        isItalic = t.optBoolean("isItalic", false),
        isSfx = t.optBoolean("isSfx", false),
        arcCurve = t.optDouble("arcCurve", 0.0).toFloat()
    )

    private fun deserializeBubble(b: JSONObject): SpeechBubble = SpeechBubble(
        id = b.getString("id"),
        style = enumOr(b.optString("style"), BubbleStyle.NORMAL),
        x = b.optDouble("x", 400.0).toFloat(),
        y = b.optDouble("y", 400.0).toFloat(),
        width = b.optDouble("width", 280.0).toFloat(),
        height = b.optDouble("height", 180.0).toFloat(),
        tailTipX = b.optDouble("tailTipX", 40.0).toFloat(),
        tailTipY = b.optDouble("tailTipY", 135.0).toFloat(),
        fillColorArgb = b.optLong("fillColorArgb", 0xFFFFFFFFL),
        outlineColorArgb = b.optLong("outlineColorArgb", 0xFF000000L),
        outlineWidthPx = b.optDouble("outlineWidthPx", 5.0).toFloat(),
        rotationDeg = b.optDouble("rotationDeg", 0.0).toFloat(),
        opacity = b.optDouble("opacity", 1.0).toFloat(),
        textObject = b.optJSONObject("textObject")?.let { deserializeText(it) }
    )

    private inline fun <reified T : Enum<T>> enumOr(name: String, fallback: T): T =
        runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)
}
