package com.example.ui.panels

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MangaTemplate
import com.example.data.MangaTemplates
import com.example.model.MangaPage
import com.example.model.PanelPoint
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioSlider
import com.example.viewmodel.StudioViewModel

@Composable
fun MangaPanelEditor(
    page: MangaPage,
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier
) {
    var selectedGroup by remember { mutableStateOf("Five") }
    val activePanel = page.panels.firstOrNull { it.id == page.activePanelId }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Manga Panels (${page.panels.size})", style = MaterialTheme.typography.titleSmall)
            Row {
                IconButton(onClick = { viewModel.togglePanelBordersLock() }) {
                    Icon(
                        if (page.panelBordersLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        contentDescription = "Lock panel borders",
                        tint = if (page.panelBordersLocked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { viewModel.addCustomPanel() }) {
                    Icon(Icons.Filled.Add, contentDescription = "Add custom panel")
                }
            }
        }

        // Clipping toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Clip Drawing to Active Panel", style = MaterialTheme.typography.labelLarge)
                Text(
                    "Keeps strokes strictly inside the selected panel frame.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = page.clipToActivePanel,
                onCheckedChange = { viewModel.toggleClipToActivePanel() },
                modifier = Modifier.testTag("panel_clip_switch")
            )
        }

        // Active panel editing controls
        if (activePanel != null && !page.panelBordersLocked) {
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
                    Text("Editing: ${activePanel.name}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    IconButton(onClick = { viewModel.deletePanel(activePanel.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete panel", tint = MaterialTheme.colorScheme.error)
                    }
                }
                StudioSlider("Border Thickness", activePanel.borderWidthPx, 1f..24f, "${activePanel.borderWidthPx.toInt()} px", { v ->
                    viewModel.updatePanel(activePanel.id) { it.copy(borderWidthPx = v) }
                })
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Clip This Panel", style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = activePanel.clipDrawing,
                        onCheckedChange = { on -> viewModel.updatePanel(activePanel.id) { it.copy(clipDrawing = on) } }
                    )
                }
                // Move & resize buttons
                SectionHeader("Move / Resize / Slant")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    OutlinedButton(onClick = { nudgePanel(activePanel.id, -0.02f, 0f, viewModel) }) { Text("← Left") }
                    OutlinedButton(onClick = { nudgePanel(activePanel.id, 0.02f, 0f, viewModel) }) { Text("Right →") }
                    OutlinedButton(onClick = { nudgePanel(activePanel.id, 0f, -0.02f, viewModel) }) { Text("↑ Up") }
                    OutlinedButton(onClick = { nudgePanel(activePanel.id, 0f, 0.02f, viewModel) }) { Text("Down ↓") }
                    OutlinedButton(onClick = { scalePanel(activePanel.id, 0.92f, viewModel) }) { Text("Shrink") }
                    OutlinedButton(onClick = { scalePanel(activePanel.id, 1.08f, viewModel) }) { Text("Expand") }
                    OutlinedButton(onClick = { slantPanel(activePanel.id, 0.04f, viewModel) }) { Text("Slant ↗") }
                }
            }
        }

        // Panel list selector
        if (page.panels.isNotEmpty()) {
            SectionHeader("Select Panel")
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                page.panels.forEach { p ->
                    FilterChip(
                        selected = p.id == page.activePanelId,
                        onClick = { viewModel.selectActivePanel(p.id) },
                        label = { Text(p.name) }
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SectionHeader("Manga Page Templates")

        // Group chips: Single / Two / Three / Four / Five / Six / Special
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MangaTemplates.groups.forEach { grp ->
                FilterChip(
                    selected = selectedGroup == grp,
                    onClick = { selectedGroup = grp },
                    label = { Text(grp) },
                    modifier = Modifier.testTag("template_group_${grp.lowercase()}")
                )
            }
        }

        val groupTemplates = MangaTemplates.all.filter { it.group == selectedGroup }
        groupTemplates.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { tmpl ->
                    MangaTemplateCard(
                        template = tmpl,
                        onClick = { viewModel.applyMangaTemplate(tmpl) },
                        modifier = Modifier.weight(1f).testTag("apply_template_${tmpl.id}")
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        if (page.panels.isNotEmpty()) {
            OutlinedButton(
                onClick = { viewModel.clearAllPanels() },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Remove All Panels (Return to Blank)") }
        }
    }
}

@Composable
fun MangaTemplateCard(
    template: MangaTemplate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewPanels = remember(template.id) { template.builder() }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 58.dp, height = 78.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.White)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                previewPanels.forEach { p ->
                    val path = Path().apply {
                        moveTo(p.vertices[0].x * size.width, p.vertices[0].y * size.height)
                        for (i in 1 until p.vertices.size) {
                            lineTo(p.vertices[i].x * size.width, p.vertices[i].y * size.height)
                        }
                        close()
                    }
                    drawPath(path, Color(0xFF1A1B24), style = Stroke(width = 2.4f))
                }
            }
        }
        Text(template.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

private fun nudgePanel(id: String, dx: Float, dy: Float, vm: StudioViewModel) {
    vm.updatePanel(id) { p ->
        p.copy(vertices = p.vertices.map { PanelPoint((it.x + dx).coerceIn(0.01f, 0.99f), (it.y + dy).coerceIn(0.01f, 0.99f)) })
    }
}

private fun scalePanel(id: String, factor: Float, vm: StudioViewModel) {
    vm.updatePanel(id) { p ->
        val cx = p.vertices.map { it.x }.average().toFloat()
        val cy = p.vertices.map { it.y }.average().toFloat()
        p.copy(vertices = p.vertices.map {
            PanelPoint((cx + (it.x - cx) * factor).coerceIn(0.01f, 0.99f), (cy + (it.y - cy) * factor).coerceIn(0.01f, 0.99f))
        })
    }
}

private fun slantPanel(id: String, delta: Float, vm: StudioViewModel) {
    vm.updatePanel(id) { p ->
        val next = p.vertices.mapIndexed { idx, v ->
            val shift = if (idx == 0 || idx == 3) -delta else delta
            PanelPoint(v.x, (v.y + shift * 0.5f).coerceIn(0.01f, 0.99f))
        }
        p.copy(vertices = next)
    }
}
