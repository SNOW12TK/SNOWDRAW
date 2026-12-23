package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.BrushPreset
import com.example.model.ExportFormat
import com.example.model.ExportScope
import com.example.model.ImportedFont
import com.example.model.MangaPage
import com.example.model.ReadingDirection
import com.example.model.StudioProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ExportRequest(
    val fileName: String,
    val format: ExportFormat,
    val scope: ExportScope,
    val outputWidthPx: Int,
    val outputHeightPx: Int,
    val quality: Int = 92,
    val transparentBg: Boolean = false,
    val includeGuides: Boolean = false,
    val readingDirection: ReadingDirection = ReadingDirection.RTL
)

data class ExportResult(
    val displayPath: String,
    val shareUri: Uri,
    val mimeType: String,
    val bytesWritten: Long,
    val pageCount: Int
)

object ExportEngine {

    /** Returns true if export dimensions risk high memory pressure on mobile devices. */
    fun estimateMemoryWarning(widthPx: Int, heightPx: Int): Boolean {
        val approxBytes = widthPx.toLong() * heightPx.toLong() * 4L
        return approxBytes > 64L * 1024L * 1024L // >64MB single frame buffer
    }

    suspend fun exportProject(
        context: Context,
        project: StudioProject,
        activePage: MangaPage,
        layerBitmaps: Map<String, Bitmap>,
        allBrushes: List<BrushPreset>,
        importedFonts: List<ImportedFont>,
        req: ExportRequest
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val pagesToExport = when (req.scope) {
                ExportScope.CURRENT_PAGE -> listOf(activePage)
                ExportScope.ALL_PAGES, ExportScope.FULL_CHAPTER -> {
                    val sorted = project.pages.sortedBy { it.orderIndex }
                    if (req.readingDirection == ReadingDirection.RTL && req.format != ExportFormat.PDF) {
                        sorted
                    } else sorted
                }
            }
            val safeName = req.fileName.trim().ifBlank { project.name }
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val cacheDir = File(context.cacheDir, "exports").apply { mkdirs() }

            when (req.format) {
                ExportFormat.PNG, ExportFormat.JPG, ExportFormat.WEBP -> {
                    val bmp = renderScaledPage(context, project, pagesToExport.first(), layerBitmaps, allBrushes, importedFonts, req)
                    val file = File(cacheDir, "$safeName.${req.format.extension}")
                    FileOutputStream(file).use { out ->
                        compressBitmap(bmp, req.format, req.quality, out)
                    }
                    bmp.recycle()
                    val savedToGallery = saveImageToMediaStore(context, file, "$safeName.${req.format.extension}", req.format.mime)
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    ExportResult(
                        displayPath = savedToGallery ?: "Cache/${file.name}",
                        shareUri = uri,
                        mimeType = req.format.mime,
                        bytesWritten = file.length(),
                        pageCount = 1
                    )
                }

                ExportFormat.PDF -> {
                    val file = File(cacheDir, "$safeName.pdf")
                    val doc = PdfDocument()
                    pagesToExport.forEachIndexed { idx, pg ->
                        val pageInfo = PdfDocument.PageInfo.Builder(req.outputWidthPx, req.outputHeightPx, idx + 1).create()
                        val pdfPage = doc.startPage(pageInfo)
                        val bmp = renderScaledPage(context, project, pg, layerBitmaps, allBrushes, importedFonts, req)
                        pdfPage.canvas.drawBitmap(bmp, 0f, 0f, null)
                        bmp.recycle()
                        doc.finishPage(pdfPage)
                    }
                    FileOutputStream(file).use { doc.writeTo(it) }
                    doc.close()
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    ExportResult(
                        displayPath = "Ready to share: ${file.name} (${pagesToExport.size} pages)",
                        shareUri = uri,
                        mimeType = req.format.mime,
                        bytesWritten = file.length(),
                        pageCount = pagesToExport.size
                    )
                }

                ExportFormat.ZIP -> {
                    val file = File(cacheDir, "$safeName.zip")
                    ZipOutputStream(FileOutputStream(file)).use { zip ->
                        pagesToExport.forEachIndexed { idx, pg ->
                            val bmp = renderScaledPage(context, project, pg, layerBitmaps, allBrushes, importedFonts, req)
                            val entryName = "${(idx + 1).toString().padStart(3, '0')}_${pg.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.png"
                            zip.putNextEntry(ZipEntry(entryName))
                            bmp.compress(Bitmap.CompressFormat.PNG, 100, zip)
                            zip.closeEntry()
                            bmp.recycle()
                        }
                    }
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    ExportResult(
                        displayPath = "Packaged ZIP: ${file.name} (${pagesToExport.size} pages)",
                        shareUri = uri,
                        mimeType = req.format.mime,
                        bytesWritten = file.length(),
                        pageCount = pagesToExport.size
                    )
                }
            }
        }
    }

    private fun renderScaledPage(
        context: Context,
        project: StudioProject,
        page: MangaPage,
        layerBitmaps: Map<String, Bitmap>,
        allBrushes: List<BrushPreset>,
        importedFonts: List<ImportedFont>,
        req: ExportRequest
    ): Bitmap {
        val full = Bitmap.createBitmap(project.widthPx, project.heightPx, Bitmap.Config.ARGB_8888)
        val c = Canvas(full)
        RenderCompositor.renderPage(
            context = context,
            target = c,
            width = project.widthPx,
            height = project.heightPx,
            page = page,
            layerBitmaps = layerBitmaps,
            allBrushes = allBrushes,
            importedFonts = importedFonts,
            guides = project.guides,
            includeGuides = req.includeGuides,
            includeTransparencyGrid = false,
            transparentBgForExport = req.transparentBg && req.format == ExportFormat.PNG
        )
        return if (req.outputWidthPx != project.widthPx || req.outputHeightPx != project.heightPx) {
            Bitmap.createScaledBitmap(full, req.outputWidthPx, req.outputHeightPx, true).also {
                if (it != full) full.recycle()
            }
        } else full
    }

    private fun compressBitmap(bmp: Bitmap, fmt: ExportFormat, quality: Int, out: FileOutputStream) {
        when (fmt) {
            ExportFormat.PNG -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            ExportFormat.JPG -> bmp.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(10, 100), out)
            ExportFormat.WEBP -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    bmp.compress(Bitmap.CompressFormat.WEBP_LOSSY, quality.coerceIn(10, 100), out)
                } else {
                    @Suppress("DEPRECATION")
                    bmp.compress(Bitmap.CompressFormat.WEBP, quality.coerceIn(10, 100), out)
                }
            }
            else -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    private fun saveImageToMediaStore(context: Context, file: File, displayName: String, mime: String): String? {
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SNOWDRAW")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { it.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            "Pictures/SNOWDRAW/$displayName"
        }.getOrNull()
    }

    fun buildShareIntent(result: ExportResult): Intent = Intent(Intent.ACTION_SEND).apply {
        type = result.mimeType
        putExtra(Intent.EXTRA_STREAM, result.shareUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
