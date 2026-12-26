package com.example.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DefaultBrushes
import com.example.model.BrushCategory
import com.example.model.BrushEngineType
import com.example.model.BrushPreset
import com.example.model.EraserMode
import com.example.model.EraserSettings
import com.example.model.FillSettings
import com.example.model.GradientSettings
import com.example.model.GradientType
import com.example.model.StudioRoute
import com.example.model.ToolType
import com.example.model.VectorEraserSubMode
import com.example.ui.components.BrushStrokePreview
import com.example.ui.components.EraserPreviewChip
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioSlider
import com.example.viewmodel.StudioViewModel

@Composable
fun BrushSettingsPanel(
    activeTool: ToolType,
    activeBrush: BrushPreset,
    allBrushes: List<BrushPreset>,
    eraserSettings: EraserSettings,
    fillSettings: FillSettings,
    gradientSettings: GradientSettings,
    primaryColorArgb: Long,
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (activeTool) {
            ToolType.ERASER -> EraserInspector(eraserSettings, activeBrush, viewModel)
            ToolType.FILL -> FillInspector(fillSettings, viewModel)
            ToolType.GRADIENT -> GradientInspector(gradientSettings, viewModel)
            else -> BrushInspector(activeBrush, allBrushes, primaryColorArgb, viewModel)
        }
    }
}

@Composable
private fun BrushInspector(
    brush: BrushPreset,
    allBrushes: List<BrushPreset>,
    primaryColorArgb: Long,
    viewModel: StudioViewModel
) {
    var selectedCat by remember { mutableStateOf(brush.category) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(brush.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(
                "${brush.category.label} · ${brush.engineType.name.replace('_', ' ')}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row {
            IconButton(onClick = { viewModel.toggleBrushFavorite(brush) }) {
                Icon(
                    if (brush.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = "Favourite brush",
                    tint = if (brush.isFavorite) Color(0xFFE85670) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { viewModel.duplicateBrush(brush) }) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate brush")
            }
            IconButton(onClick = { viewModel.navigate(StudioRoute.BRUSH_STUDIO) }) {
                Icon(Icons.Filled.OpenInNew, contentDescription = "Open Brush Studio")
            }
        }
    }

    BrushStrokePreview(
        brush = brush,
        colorArgb = if (primaryColorArgb == 0xFF14151CL) 0xFFF2F3F7L else primaryColorArgb
    )

    // Core sliders
    StudioSlider("Size", brush.sizePx, brush.minSizePx..brush.maxSizePx, "${brush.sizePx.toInt()} px", { v ->
        viewModel.updateActiveBrush { it.copy(sizePx = v) }
    })
    StudioSlider("Opacity", brush.opacity, 0.05f..1f, "${(brush.opacity * 100).toInt()}%", { v ->
        viewModel.updateActiveBrush { it.copy(opacity = v) }
    })
    StudioSlider("Stabilisation", brush.stabilization, 0f..0.92f, "${(brush.stabilization * 100).toInt()}%", { v ->
        viewModel.updateActiveBrush { it.copy(stabilization = v) }
    })
    StudioSlider("Hardness", brush.hardness, 0.05f..1f, "${(brush.hardness * 100).toInt()}%", { v ->
        viewModel.updateActiveBrush { it.copy(hardness = v, softness = 1f - v) }
    })

    // Anime Hair specialized controls
    if (brush.engineType == BrushEngineType.ANIME_HAIR) {
        SectionHeader("Anime Hair Engine")
        StudioSlider("Hair Strand Density", brush.hairStrandDensity.toFloat(), 2f..14f, "${brush.hairStrandDensity}", { v ->
            viewModel.updateActiveBrush { it.copy(hairStrandDensity = v.toInt()) }
        })
        StudioSlider("Strand Spacing", brush.strandSpacing, 0.1f..0.9f, "${(brush.strandSpacing * 100).toInt()}%", { v ->
            viewModel.updateActiveBrush { it.copy(strandSpacing = v) }
        })
    }

    // Cross-Hatching specialized control
    if (brush.engineType == BrushEngineType.CROSS_HATCH) {
        SectionHeader("Cross-Hatching Angle")
        StudioSlider("Hatch Angle", brush.hatchAngleDeg, -90f..90f, "${brush.hatchAngleDeg.toInt()}°", { v ->
            viewModel.updateActiveBrush { it.copy(hatchAngleDeg = v) }
        })
    }

    // Taper & Texture
    StudioSlider("Start Taper", brush.startTaper, 0f..1f, "${(brush.startTaper * 100).toInt()}%", { v ->
        viewModel.updateActiveBrush { it.copy(startTaper = v) }
    })
    StudioSlider("End Taper", brush.endTaper, 0f..1f, "${(brush.endTaper * 100).toInt()}%", { v ->
        viewModel.updateActiveBrush { it.copy(endTaper = v) }
    })
    StudioSlider("Grain / Texture", brush.grainIntensity, 0f..1f, "${(brush.grainIntensity * 100).toInt()}%", { v ->
        viewModel.updateActiveBrush { it.copy(grainIntensity = v, textureStrength = v) }
    })
    StudioSlider("Pressure Response", brush.pressureResponse, 0.4f..2.2f, String.format("%.2f", brush.pressureResponse), { v ->
        viewModel.updateActiveBrush { it.copy(pressureResponse = v) }
    })

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Pressure → Size", style = MaterialTheme.typography.bodySmall)
        Switch(checked = brush.pressureSize, onCheckedChange = { on -> viewModel.updateActiveBrush { it.copy(pressureSize = on) } })
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Pressure → Opacity", style = MaterialTheme.typography.bodySmall)
        Switch(checked = brush.pressureOpacity, onCheckedChange = { on -> viewModel.updateActiveBrush { it.copy(pressureOpacity = on) } })
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { viewModel.saveBrushPreset(DefaultBrushes.byId(brush.id), silent = true) },
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Filled.RestartAlt, null, Modifier.padding(end = 4.dp))
            Text("Reset")
        }
        Button(
            onClick = { viewModel.navigate(StudioRoute.BRUSH_STUDIO) },
            modifier = Modifier.weight(1f).testTag("open_brush_studio_btn")
        ) {
            Text("Brush Studio")
        }
    }

    // Quick category switcher right inside the panel
    SectionHeader("Quick Switch Brush")
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        BrushCategory.entries.forEach { cat ->
            FilterChip(
                selected = selectedCat == cat,
                onClick = { selectedCat = cat },
                label = { Text(cat.label) }
            )
        }
    }
    val catBrushes = allBrushes.filter { it.category == selectedCat }
    catBrushes.forEach { b ->
        val sel = b.id == brush.id
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(
                    width = if (sel) 1.5.dp else 1.dp,
                    color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(8.dp)
                )
                .clickable { viewModel.selectBrush(b.id) }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(b.name, style = MaterialTheme.typography.bodyMedium, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                Text("${b.sizePx.toInt()}px · ${b.engineType.name.replace('_', ' ')}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (b.isFavorite) {
                Icon(Icons.Filled.Favorite, null, tint = Color(0xFFE85670))
            }
        }
    }
}

@Composable
private fun EraserInspector(
    settings: EraserSettings,
    activeBrush: BrushPreset,
    viewModel: StudioViewModel
) {
    Text("Advanced Eraser System", style = MaterialTheme.typography.titleMedium)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(
            EraserMode.HARD_PIXEL to "Hard Pixel",
            EraserMode.SOFT to "Soft",
            EraserMode.INSTANT_STROKE to "Instant Erase"
        ).forEach { (mode, label) ->
            FilterChip(
                selected = settings.mode == mode,
                onClick = { viewModel.updateEraser { it.copy(mode = mode) } },
                label = { Text(label) },
                modifier = Modifier.testTag("quick_eraser_${mode.name.lowercase()}")
            )
        }
    }
    Text(
        "Each mode has a genuinely different engine behaviour. Erasing affects only the active layer.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    StudioSlider("Eraser Size", settings.sizePx, 1f..180f, "${settings.sizePx.toInt()} px", { v ->
        viewModel.updateEraser { it.copy(sizePx = v) }
    })
    StudioSlider("Opacity", settings.opacity, 0.05f..1f, "${(settings.opacity * 100).toInt()}%", { v ->
        viewModel.updateEraser { it.copy(opacity = v) }
    })
    StudioSlider("Hardness", settings.hardness, 0.05f..1f, "${(settings.hardness * 100).toInt()}%", { v ->
        viewModel.updateEraser { it.copy(hardness = v) }
    })

    if (settings.mode == EraserMode.VECTOR) {
        SectionHeader("Vector Eraser Behaviour")
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VectorEraserSubMode.entries.forEach { sub ->
                FilterChip(
                    selected = settings.vectorSubMode == sub,
                    onClick = { viewModel.updateEraser { it.copy(vectorSubMode = sub) } },
                    label = { Text(sub.label) }
                )
            }
        }
    }
    if (settings.mode == EraserMode.AREA || settings.mode == EraserMode.INSTANT_STROKE) {
        StudioSlider(
            if (settings.mode == EraserMode.INSTANT_STROKE) "Line Color Match" else "Area Tolerance",
            settings.areaTolerance.toFloat().coerceIn(4f, if (settings.mode == EraserMode.INSTANT_STROKE) 100f else 120f),
            4f..(if (settings.mode == EraserMode.INSTANT_STROKE) 100f else 120f),
            "${settings.areaTolerance}",
            { v -> viewModel.updateEraser { it.copy(areaTolerance = v.toInt()) } }
        )
    }
    if (settings.mode == EraserMode.INSTANT_STROKE) {
        Text(
            "Touch or slide onto any line or circle — it highlights in red before you lift, then only that single stroke disappears. Reopened drawings use safe local erase so your whole sketch is protected.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )
    }

    SectionHeader("11 Eraser Modes")
    EraserMode.entries.chunked(2).forEach { pair ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { mode ->
                EraserPreviewChip(
                    mode = mode,
                    activeBrush = activeBrush,
                    selected = settings.mode == mode,
                    onClick = { viewModel.updateEraser { it.copy(mode = mode) } },
                    modifier = Modifier.weight(1f).testTag("eraser_mode_${mode.name.lowercase()}")
                )
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun FillInspector(settings: FillSettings, viewModel: StudioViewModel) {
    Text("Fill Bucket", style = MaterialTheme.typography.titleMedium)

    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilterChip(
            selected = !settings.eraseFill,
            onClick = { viewModel.updateFillSettings { it.copy(eraseFill = false) } },
            label = { Text("Fill Color") },
            modifier = Modifier.testTag("fill_mode_color")
        )
        FilterChip(
            selected = settings.eraseFill,
            onClick = { viewModel.updateFillSettings { it.copy(eraseFill = true) } },
            label = { Text("Clear / Erase") },
            modifier = Modifier.testTag("fill_mode_erase")
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilterChip(
            selected = settings.contiguousOnly,
            onClick = { viewModel.updateFillSettings { it.copy(contiguousOnly = true) } },
            label = { Text("Contiguous Area") },
            modifier = Modifier.testTag("fill_scope_contiguous")
        )
        FilterChip(
            selected = !settings.contiguousOnly,
            onClick = { viewModel.updateFillSettings { it.copy(contiguousOnly = false) } },
            label = { Text("All Matching Color") },
            modifier = Modifier.testTag("fill_scope_global")
        )
    }

    StudioSlider("Tolerance", settings.tolerance.toFloat(), 4f..120f, "${settings.tolerance}", { v ->
        viewModel.updateFillSettings { it.copy(tolerance = v.toInt()) }
    })
    if (!settings.eraseFill) {
        StudioSlider("Fill Opacity", settings.opacity, 0.05f..1f, "${(settings.opacity * 100).toInt()}%", { v ->
            viewModel.updateFillSettings { it.copy(opacity = v) }
        })
    }
    StudioSlider("Close Gap / Expand", settings.expandPx.toFloat(), 0f..4f, "${settings.expandPx} px", { v ->
        viewModel.updateFillSettings { it.copy(expandPx = v.toInt()) }
    })
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Sample All Layers", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Detects line art across visible layers",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = settings.sampleAllLayers,
            onCheckedChange = { on -> viewModel.updateFillSettings { it.copy(sampleAllLayers = on) } },
            modifier = Modifier.testTag("fill_sample_all_switch")
        )
    }
    Text(
        if (settings.eraseFill) {
            "Tap any filled area to clear it to transparent."
        } else if (settings.contiguousOnly) {
            "Tap inside line art to fill fast with low-RAM undo. Raise Close Gap to cover tiny openings."
        } else {
            "Tap any color to replace every matching pixel on the active layer."
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun GradientInspector(settings: GradientSettings, viewModel: StudioViewModel) {
    Text("Gradient Tool", style = MaterialTheme.typography.titleMedium)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        GradientType.entries.forEach { gt ->
            FilterChip(
                selected = settings.type == gt,
                onClick = { viewModel.updateGradientSettings { it.copy(type = gt) } },
                label = { Text(gt.label) }
            )
        }
    }
    StudioSlider("Opacity", settings.opacity, 0.1f..1f, "${(settings.opacity * 100).toInt()}%", { v ->
        viewModel.updateGradientSettings { it.copy(opacity = v) }
    })
    Text(
        "Drag across the canvas to cast a gradient from start to end point.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
