package com.example.data

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.ImportedFont
import java.io.File
import java.util.concurrent.ConcurrentHashMap

object FontLibrary {
    private val cache = ConcurrentHashMap<String, Typeface>()

    val builtInFonts: List<ImportedFont> = listOf(
        ImportedFont("comic_neue", "Manga Dialogue", "", isBuiltIn = true, category = "Dialogue"),
        ImportedFont("bangers", "Manga SFX", "", isBuiltIn = true, category = "Sound FX"),
        ImportedFont("inter", "Clean Sans", "", isBuiltIn = true, category = "Sans Serif"),
        ImportedFont("merriweather", "Narration Serif", "", isBuiltIn = true, category = "Serif"),
        ImportedFont("cinzel", "Decorative Title", "", isBuiltIn = true, category = "Decorative"),
        ImportedFont("jetbrains_mono", "Tech Mono", "", isBuiltIn = true, category = "Monospace")
    )

    fun resolveTypeface(
        context: Context,
        fontId: String,
        importedFonts: List<ImportedFont> = emptyList(),
        isBold: Boolean = false,
        isItalic: Boolean = false
    ): Typeface {
        val style = when {
            isBold && isItalic -> Typeface.BOLD_ITALIC
            isBold -> Typeface.BOLD
            isItalic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val key = "$fontId:$style"
        cache[key]?.let { return it }

        val custom = importedFonts.firstOrNull { it.id == fontId }
        val base = if (custom != null && custom.filePath.isNotBlank() && File(custom.filePath).exists()) {
            runCatching { Typeface.createFromFile(custom.filePath) }.getOrNull()
        } else {
            when (fontId) {
                "comic_neue" -> ResourcesCompat.getFont(context, R.font.comic_neue)
                "bangers" -> ResourcesCompat.getFont(context, R.font.bangers)
                "inter" -> ResourcesCompat.getFont(context, R.font.inter)
                "merriweather" -> ResourcesCompat.getFont(context, R.font.merriweather)
                "cinzel" -> ResourcesCompat.getFont(context, R.font.cinzel)
                "jetbrains_mono" -> ResourcesCompat.getFont(context, R.font.jetbrains_mono)
                else -> ResourcesCompat.getFont(context, R.font.comic_neue)
            }
        } ?: Typeface.DEFAULT

        val styled = if (style == Typeface.NORMAL) base else Typeface.create(base, style)
        cache[key] = styled
        return styled
    }

    fun validateFontFile(file: File): Result<Typeface> = runCatching {
        val tf = Typeface.createFromFile(file)
        require(tf != null) { "Could not decode font file." }
        tf
    }

    fun clearCache() {
        cache.clear()
    }
}
