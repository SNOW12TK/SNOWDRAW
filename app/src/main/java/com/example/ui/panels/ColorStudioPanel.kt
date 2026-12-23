package com.example.ui.panels

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.ColorPalette
import com.example.model.ToolType
import com.example.ui.components.CheckerSwatch
import com.example.ui.components.HsvColorWheel
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioSlider
import com.example.viewmodel.StudioViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorStudioPanel(
    primaryColorArgb: Long,
    secondaryColorArgb: Long,
    previousColorArgb: Long,
    transparentMode: Boolean,
    recentColors: List<Long>,
    favoriteColors: List<Long>,
    palettes: List<ColorPalette>,
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier
) {
    val hsvInit = remember(primaryColorArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(primaryColorArgb.toInt(), it) }
    }
    var hue by remember { mutableFloatStateOf(hsvInit[0]) }
    var sat by remember { mutableFloatStateOf(hsvInit[1]) }
    var value by remember { mutableFloatStateOf(hsvInit[2]) }
    var alpha by remember { mutableFloatStateOf(AndroidColor.alpha(primaryColorArgb.toInt()) / 255f) }
    var hexInput by remember { mutableStateOf(toHex(primaryColorArgb)) }
    var activePaletteId by remember { mutableStateOf(palettes.firstOrNull()?.id ?: "default") }
    var modeTab by remember { mutableStateOf(0) } // 0=Wheel, 1=RGB, 2=Palettes
    var showSavePalette by remember { mutableStateOf(false) }
    var newPaletteName by remember { mutableStateOf("") }

    LaunchedEffect(primaryColorArgb) {
        val arr = FloatArray(3)
        AndroidColor.colorToHSV(primaryColorArgb.toInt(), arr)
        hue = arr[0]; sat = arr[1]; value = arr[2]
        alpha = AndroidColor.alpha(primaryColorArgb.toInt()) / 255f
        hexInput = toHex(primaryColorArgb)
    }

    fun emitHsv(h: Float, s: Float, v: Float, a: Float) {
        val c = AndroidColor.HSVToColor((a * 255f).toInt().coerceIn(0, 255), floatArrayOf(h, s, v))
        viewModel.setPrimaryColor(c.toLong() and 0xFFFFFFFFL)
    }

    val r = AndroidColor.red(primaryColorArgb.toInt())
    val g = AndroidColor.green(primaryColorArgb.toInt())
    val b = AndroidColor.blue(primaryColorArgb.toInt())
    val isFav = primaryColorArgb in favoriteColors
    val activePalette = palettes.firstOrNull { it.id == activePaletteId } ?: palettes.firstOrNull()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Active / Previous / Secondary Swatch Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(primaryColorArgb))
                        .border(2.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                )
                Box(
                    modifier = Modifier
                        .size(width = 28.dp, height = 28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(previousColorArgb))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                        .clickable { viewModel.setPrimaryColor(previousColorArgb) }
                )
                Box(
                    modifier = Modifier
                        .size(width = 24.dp, height = 24.dp)
                        .clip(CircleShape)
                        .background(Color(secondaryColorArgb))
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable { viewModel.swapColors() }
                )
            }
            Row {
                IconButton(onClick = { viewModel.swapColors() }) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = "Swap foreground and background colour")
                }
                IconButton(onClick = { viewModel.selectTool(ToolType.EYEDROPPER) }) {
                    Icon(Icons.Filled.Colorize, contentDescription = "Eyedropper pick from canvas")
                }
                IconButton(onClick = { viewModel.toggleFavoriteColor(primaryColorArgb) }) {
                    Icon(
                        if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Save favourite colour",
                        tint = if (isFav) Color(0xFFE85670) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Mode Tabs + Transparent Mode
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(selected = modeTab == 0, onClick = { modeTab = 0 }, label = { Text("Wheel") })
            FilterChip(selected = modeTab == 1, onClick = { modeTab = 1 }, label = { Text("RGB / HSL") })
            FilterChip(selected = modeTab == 2, onClick = { modeTab = 2 }, label = { Text("Palettes") })
            FilterChip(
                selected = transparentMode,
                onClick = { viewModel.toggleTransparentColorMode() },
                label = { Text("Clear") },
                modifier = Modifier.testTag("transparent_color_chip")
            )
        }

        when (modeTab) {
            0 -> {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    HsvColorWheel(
                        hue = hue,
                        saturation = sat,
                        value = value,
                        onHueChange = { h -> hue = h; emitHsv(h, sat, value, alpha) },
                        onSvChange = { s, v -> sat = s; value = v; emitHsv(hue, s, v, alpha) }
                    )
                }
                StudioSlider("Alpha", alpha, 0.05f..1f, "${(alpha * 100).toInt()}%", { a ->
                    alpha = a; emitHsv(hue, sat, value, a)
                })
            }

            1 -> {
                StudioSlider("Red", r.toFloat(), 0f..255f, "$r", { nr ->
                    val c = AndroidColor.argb((alpha * 255).toInt(), nr.toInt(), g, b)
                    viewModel.setPrimaryColor(c.toLong() and 0xFFFFFFFFL)
                })
                StudioSlider("Green", g.toFloat(), 0f..255f, "$g", { ng ->
                    val c = AndroidColor.argb((alpha * 255).toInt(), r, ng.toInt(), b)
                    viewModel.setPrimaryColor(c.toLong() and 0xFFFFFFFFL)
                })
                StudioSlider("Blue", b.toFloat(), 0f..255f, "$b", { nb ->
                    val c = AndroidColor.argb((alpha * 255).toInt(), r, g, nb.toInt())
                    viewModel.setPrimaryColor(c.toLong() and 0xFFFFFFFFL)
                })
                StudioSlider("Hue", hue, 0f..360f, "${hue.toInt()}°", { h -> hue = h; emitHsv(h, sat, value, alpha) })
                StudioSlider("Saturation", sat, 0f..1f, "${(sat * 100).toInt()}%", { s -> sat = s; emitHsv(hue, s, value, alpha) })
                StudioSlider("Value / Brightness", value, 0f..1f, "${(value * 100).toInt()}%", { v -> value = v; emitHsv(hue, sat, v, alpha) })
                StudioSlider("Opacity", alpha, 0.05f..1f, "${(alpha * 100).toInt()}%", { a -> alpha = a; emitHsv(hue, sat, value, a) })
                Text(
                    text = "RGB($r, $g, $b)  ·  HSL(${hue.toInt()}°, ${(sat * 100).toInt()}%, ${(value * 100).toInt()}%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            2 -> {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    palettes.forEach { pal ->
                        FilterChip(
                            selected = pal.id == activePalette?.id,
                            onClick = { activePaletteId = pal.id },
                            label = { Text(pal.name) }
                        )
                    }
                    IconButton(onClick = { showSavePalette = true }) {
                        Icon(Icons.Filled.BookmarkAdd, contentDescription = "Save custom palette")
                    }
                }
                Spacer(Modifier.height(4.dp))
                activePalette?.let { pal ->
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pal.colors.forEach { c ->
                            CheckerSwatch(c, size = 30.dp, selected = c == primaryColorArgb) {
                                viewModel.setPrimaryColor(c)
                            }
                        }
                    }
                }
            }
        }

        // Exact HEX entry
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    val cleaned = raw.uppercase().take(7)
                    hexInput = cleaned
                    if (cleaned.matches(Regex("#[0-9A-F]{6}"))) {
                        val parsed = runCatching { AndroidColor.parseColor(cleaned) }.getOrNull()
                        if (parsed != null) viewModel.setPrimaryColor(parsed.toLong() and 0xFFFFFFFFL)
                    }
                },
                singleLine = true,
                label = { Text("HEX") },
                modifier = Modifier.weight(1f).testTag("hex_color_input")
            )
            Button(onClick = {
                val fixed = if (hexInput.startsWith("#")) hexInput else "#$hexInput"
                runCatching { AndroidColor.parseColor(fixed) }.getOrNull()?.let {
                    viewModel.setPrimaryColor(it.toLong() and 0xFFFFFFFFL)
                }
            }) { Text("Apply") }
        }

        if (recentColors.isNotEmpty()) {
            SectionHeader("Recently Used")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                recentColors.take(12).forEach { c ->
                    CheckerSwatch(c, size = 24.dp, selected = c == primaryColorArgb) {
                        viewModel.setPrimaryColor(c)
                    }
                }
            }
        }

        if (favoriteColors.isNotEmpty()) {
            SectionHeader("Favourite Colours")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                favoriteColors.forEach { c ->
                    CheckerSwatch(c, size = 24.dp, selected = c == primaryColorArgb) {
                        viewModel.setPrimaryColor(c)
                    }
                }
            }
        }
    }

    if (showSavePalette) {
        AlertDialog(
            onDismissRequest = { showSavePalette = false },
            title = { Text("Save Custom Palette") },
            text = {
                OutlinedTextField(
                    value = newPaletteName,
                    onValueChange = { newPaletteName = it },
                    singleLine = true,
                    label = { Text("Palette Name") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    val colors = (listOf(primaryColorArgb) + recentColors).distinct().take(12)
                    viewModel.saveCustomPalette(newPaletteName.ifBlank { "My Palette" }, colors)
                    newPaletteName = ""
                    showSavePalette = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSavePalette = false }) { Text("Cancel") } }
        )
    }
}

private fun toHex(argb: Long): String =
    "#${Integer.toHexString((argb and 0xFFFFFFL).toInt()).uppercase().padStart(6, '0')}"
