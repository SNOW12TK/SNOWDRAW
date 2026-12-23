package com.example.ui.panels

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.BlendModeType
import com.example.model.LayerMeta
import com.example.model.LayerType
import com.example.model.MangaPage
import com.example.ui.components.ColorLabelDot
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioSlider
import com.example.ui.theme.LayerLabelColors
import com.example.viewmodel.StudioViewModel

@Composable
fun LayerPanel(
    page: MangaPage,
    activeLayerId: String?,
    layerBitmaps: Map<String, Bitmap>,
    canvasRevision: Int,
    viewModel: StudioViewModel,
    onImportImageLayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeLayer = page.layers.firstOrNull { it.id == activeLayerId }
    var showAddMenu by remember { mutableStateOf(false) }
    var showBlendMenu by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<LayerMeta?>(null) }
    var renameText by remember { mutableStateOf("") }
    var showTransform by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header row: Add layer + Anime stack + Import image
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Layers (${page.layers.size})", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box {
                    IconButton(
                        onClick = { showAddMenu = true },
                        modifier = Modifier.testTag("add_layer_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add layer")
                    }
                    DropdownMenu(expanded = showAddMenu, onDismissRequest = { showAddMenu = false }) {
                        LayerType.entries.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t.label) },
                                onClick = {
                                    showAddMenu = false
                                    if (t == LayerType.IMAGE) onImportImageLayer()
                                    else viewModel.addLayer(t)
                                }
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { viewModel.addAnimeColoringStack() },
                    modifier = Modifier.testTag("anime_stack_button")
                ) {
                    Icon(
                        Icons.Filled.AutoAwesome,
                        contentDescription = "Add 7-layer anime colouring stack",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Active layer quick controls
        if (activeLayer != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        OutlinedButton(
                            onClick = { showBlendMenu = true },
                            modifier = Modifier.height(36.dp).testTag("blend_mode_button")
                        ) {
                            Text(activeLayer.blendMode.label, style = MaterialTheme.typography.labelMedium)
                        }
                        DropdownMenu(expanded = showBlendMenu, onDismissRequest = { showBlendMenu = false }) {
                            BlendModeType.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(mode.label) },
                                    onClick = {
                                        showBlendMenu = false
                                        viewModel.updateLayer(activeLayer.id, "Blend: ${mode.label}") {
                                            it.copy(blendMode = mode)
                                        }
                                    }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(
                            selected = activeLayer.clipToBelow,
                            onClick = {
                                viewModel.updateLayer(activeLayer.id, "Toggle Clip Mask") {
                                    it.copy(clipToBelow = !it.clipToBelow)
                                }
                            },
                            label = { Text("Clip", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("layer_clip_chip")
                        )
                        FilterChip(
                            selected = activeLayer.alphaLock,
                            onClick = {
                                viewModel.updateLayer(activeLayer.id, "Toggle Alpha Lock") {
                                    it.copy(alphaLock = !it.alphaLock)
                                }
                            },
                            label = { Text("α Lock", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("layer_alpha_lock_chip")
                        )
                    }
                }

                StudioSlider(
                    label = "Opacity",
                    value = activeLayer.opacity,
                    valueRange = 0f..1f,
                    valueText = "${(activeLayer.opacity * 100).toInt()}%",
                    onValueChange = { v -> viewModel.updateLayer(activeLayer.id, "Change Layer Opacity") { it.copy(opacity = v) } }
                )

                // Color labels row
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Label", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LayerLabelColors.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(if (hex == 0L) Color.Transparent else Color(hex))
                                .border(
                                    width = if (activeLayer.colorLabelArgb == hex) 2.dp else 1.dp,
                                    color = if (activeLayer.colorLabelArgb == hex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable {
                                    viewModel.updateLayer(activeLayer.id, "Set Label") { it.copy(colorLabelArgb = hex) }
                                }
                        )
                    }
                }

                // Action toolbar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { viewModel.moveLayer(activeLayer.id, 1) }) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = "Move layer up", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { viewModel.moveLayer(activeLayer.id, -1) }) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = "Move layer down", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { viewModel.duplicateLayer(activeLayer.id) }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate layer", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { viewModel.mergeLayerDown(activeLayer.id) }) {
                        Icon(Icons.Filled.MergeType, contentDescription = "Merge layer down", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = {
                        renameTarget = activeLayer
                        renameText = activeLayer.name
                    }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Rename layer", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { viewModel.deleteLayer(activeLayer.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete layer", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                    }
                }

                // Collapsible layer transform section
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTransform = !showTransform }
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Layer Transform", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(if (showTransform) "Hide" else "Edit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (showTransform) {
                    StudioSlider("Offset X", activeLayer.offsetX, -600f..600f, "${activeLayer.offsetX.toInt()}px", { v ->
                        viewModel.updateLayer(activeLayer.id, "Move Layer") { it.copy(offsetX = v) }
                    })
                    StudioSlider("Offset Y", activeLayer.offsetY, -600f..600f, "${activeLayer.offsetY.toInt()}px", { v ->
                        viewModel.updateLayer(activeLayer.id, "Move Layer") { it.copy(offsetY = v) }
                    })
                    StudioSlider("Scale", activeLayer.scaleX, 0.2f..3f, "${(activeLayer.scaleX * 100).toInt()}%", { v ->
                        viewModel.updateLayer(activeLayer.id, "Scale Layer") { it.copy(scaleX = v, scaleY = v) }
                    })
                    StudioSlider("Rotate", activeLayer.rotationDeg, -180f..180f, "${activeLayer.rotationDeg.toInt()}°", { v ->
                        viewModel.updateLayer(activeLayer.id, "Rotate Layer") { it.copy(rotationDeg = v) }
                    })
                    StudioSlider("Skew", activeLayer.skewX, -0.6f..0.6f, String.format("%.2f", activeLayer.skewX), { v ->
                        viewModel.updateLayer(activeLayer.id, "Skew Layer") { it.copy(skewX = v) }
                    })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = activeLayer.flipH,
                            onClick = { viewModel.updateLayer(activeLayer.id, "Flip Layer H") { it.copy(flipH = !it.flipH) } },
                            label = { Text("Flip H") },
                            leadingIcon = { Icon(Icons.Filled.Flip, null, Modifier.size(16.dp)) }
                        )
                        FilterChip(
                            selected = activeLayer.flipV,
                            onClick = { viewModel.updateLayer(activeLayer.id, "Flip Layer V") { it.copy(flipV = !it.flipV) } },
                            label = { Text("Flip V") }
                        )
                        TextButton(onClick = {
                            viewModel.updateLayer(activeLayer.id, "Reset Transform") {
                                it.copy(offsetX = 0f, offsetY = 0f, scaleX = 1f, scaleY = 1f, rotationDeg = 0f, skewX = 0f, flipH = false, flipV = false)
                            }
                        }) { Text("Reset") }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SectionHeader("Layer Stack (Top → Bottom)")

        // Render stack top-to-bottom visually
        page.layers.asReversed().forEach { layer ->
            val selected = layer.id == activeLayerId
            val bmp = layerBitmaps[layer.id]
            val thumb by produceState<Bitmap?>(initialValue = null, bmp, canvasRevision, layer.id) {
                if (bmp != null && !bmp.isRecycled) {
                    val scaled = withContext(Dispatchers.Default) {
                        runCatching { Bitmap.createScaledBitmap(bmp, 48, 64, false) }.getOrNull()
                    }
                    if (scaled != null) value = scaled
                } else {
                    value = null
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clickable { viewModel.selectLayer(layer.id) }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (layer.clipToBelow) {
                    Icon(
                        Icons.Filled.SubdirectoryArrowRight,
                        contentDescription = "Clipped to layer below",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                if (layer.type == LayerType.GROUP) {
                    Icon(Icons.Filled.Folder, null, modifier = Modifier.size(28.dp).padding(2.dp), tint = MaterialTheme.colorScheme.tertiary)
                } else {
                    Box(
                        modifier = Modifier
                            .size(width = 30.dp, height = 38.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.White.copy(alpha = 0.9f))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(4.dp))
                    ) {
                        val currentThumb = thumb
                        if (currentThumb != null && !currentThumb.isRecycled) {
                            Image(bitmap = currentThumb.asImageBitmap(), contentDescription = layer.name, modifier = Modifier.matchParentSize())
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ColorLabelDot(layer.colorLabelArgb, 8.dp)
                        Text(
                            text = layer.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = "${layer.type.label} · ${layer.blendMode.label} · ${(layer.opacity * 100).toInt()}%" +
                            if (layer.alphaLock) " · α" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                IconButton(onClick = { viewModel.updateLayer(layer.id, "Toggle Lock") { it.copy(locked = !it.locked) } }) {
                    Icon(
                        if (layer.locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        contentDescription = if (layer.locked) "Unlock layer" else "Lock layer",
                        modifier = Modifier.size(16.dp),
                        tint = if (layer.locked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { viewModel.updateLayer(layer.id, "Toggle Visibility") { it.copy(visible = !it.visible) } }) {
                    Icon(
                        if (layer.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                        contentDescription = if (layer.visible) "Hide layer" else "Show layer",
                        modifier = Modifier.size(18.dp),
                        tint = if (layer.visible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    )
                }
            }
        }

        // Quick helper buttons
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(onClick = { viewModel.addLayer(LayerType.VECTOR, "Vector Ink") }) { Text("+ Vector") }
            OutlinedButton(onClick = onImportImageLayer) { Text("+ Image") }
            OutlinedButton(onClick = { viewModel.addAnimeColoringStack() }) { Text("+ Anime 7-Stack") }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Layer") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Layer Name") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateLayer(target.id, "Rename Layer") { it.copy(name = renameText.trim().ifBlank { it.name }) }
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }
}
