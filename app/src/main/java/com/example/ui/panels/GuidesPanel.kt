package com.example.ui.panels

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.model.GridType
import com.example.model.GuideConfig
import com.example.model.PerspectiveMode
import com.example.model.RulerType
import com.example.model.SymmetryMode
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioSlider
import com.example.viewmodel.StudioViewModel

@Composable
fun GuidesPanel(
    guides: GuideConfig,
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
        Text("Rulers, Guides & Perspective", style = MaterialTheme.typography.titleSmall)
        Text(
            "All guides are non-destructive and excluded from exports unless enabled.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Rulers
        SectionHeader("Drawing Ruler")
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RulerType.entries.forEach { rt ->
                FilterChip(
                    selected = guides.rulerType == rt,
                    onClick = { viewModel.updateGuides { it.copy(rulerType = rt) } },
                    label = { Text(rt.label) }
                )
            }
        }
        if (guides.rulerType != RulerType.NONE) {
            Text(
                "Tip: Hold 2 fingers steady for 2.5s on the canvas to drag, resize, and rotate this tool.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Snap Strokes to Ruler", style = MaterialTheme.typography.bodySmall)
                Switch(
                    checked = guides.rulerSnapEnabled,
                    onCheckedChange = { on -> viewModel.updateGuides { it.copy(rulerSnapEnabled = on) } }
                )
            }
            StudioSlider("Ruler X", guides.rulerX, 0.05f..0.95f, "${(guides.rulerX * 100).toInt()}%", { v ->
                viewModel.updateGuides { it.copy(rulerX = v) }
            })
            StudioSlider("Ruler Y", guides.rulerY, 0.05f..0.95f, "${(guides.rulerY * 100).toInt()}%", { v ->
                viewModel.updateGuides { it.copy(rulerY = v) }
            })
            if (guides.rulerType == RulerType.STRAIGHT || guides.rulerType == RulerType.PARALLEL) {
                StudioSlider("Angle", guides.rulerAngleDeg, -90f..90f, "${guides.rulerAngleDeg.toInt()}°", { v ->
                    viewModel.updateGuides { it.copy(rulerAngleDeg = v) }
                })
            }
            if (guides.rulerType == RulerType.CIRCLE || guides.rulerType == RulerType.ELLIPSE || guides.rulerType == RulerType.CURVE) {
                StudioSlider("Radius", guides.rulerRadius, 0.08f..0.48f, "${(guides.rulerRadius * 100).toInt()}%", { v ->
                    viewModel.updateGuides { it.copy(rulerRadius = v) }
                })
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Symmetry
        SectionHeader("Symmetry Drawing")
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SymmetryMode.entries.forEach { sm ->
                FilterChip(
                    selected = guides.symmetryMode == sm,
                    onClick = { viewModel.updateGuides { it.copy(symmetryMode = sm) } },
                    label = { Text(sm.label) }
                )
            }
        }
        if (guides.symmetryMode == SymmetryMode.RADIAL) {
            StudioSlider("Radial Axes", guides.radialSegments.toFloat(), 3f..12f, "${guides.radialSegments}", { v ->
                viewModel.updateGuides { it.copy(radialSegments = v.toInt()) }
            })
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Grid
        SectionHeader("Grid Overlay")
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GridType.entries.forEach { gt ->
                FilterChip(
                    selected = guides.gridType == gt,
                    onClick = { viewModel.updateGuides { it.copy(gridType = gt) } },
                    label = { Text(gt.label) }
                )
            }
        }
        if (guides.gridType != GridType.NONE) {
            StudioSlider("Spacing", guides.gridSpacingPx, 24f..160f, "${guides.gridSpacingPx.toInt()} px", { v ->
                viewModel.updateGuides { it.copy(gridSpacingPx = v) }
            })
            StudioSlider("Opacity", guides.gridOpacity, 0.08f..0.9f, "${(guides.gridOpacity * 100).toInt()}%", { v ->
                viewModel.updateGuides { it.copy(gridOpacity = v) }
            })
            StudioSlider("Rotation", guides.gridRotationDeg, -45f..45f, "${guides.gridRotationDeg.toInt()}°", { v ->
                viewModel.updateGuides { it.copy(gridRotationDeg = v) }
            })
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Perspective
        SectionHeader("Perspective Guides")
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PerspectiveMode.entries.forEach { pm ->
                FilterChip(
                    selected = guides.perspectiveMode == pm,
                    onClick = { viewModel.updateGuides { it.copy(perspectiveMode = pm) } },
                    label = { Text(pm.label) }
                )
            }
        }
        if (guides.perspectiveMode != PerspectiveMode.NONE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Snap Strokes to VP Rays", style = MaterialTheme.typography.bodySmall)
                Switch(
                    checked = guides.perspectiveSnap,
                    onCheckedChange = { on -> viewModel.updateGuides { it.copy(perspectiveSnap = on) } }
                )
            }
            StudioSlider("Horizon Y", guides.horizonY, 0.1f..0.9f, "${(guides.horizonY * 100).toInt()}%", { v ->
                viewModel.updateGuides { it.copy(horizonY = v) }
            })
            StudioSlider("VP1 X", guides.vp1X, 0.0f..1.0f, "${(guides.vp1X * 100).toInt()}%", { v ->
                viewModel.updateGuides { it.copy(vp1X = v) }
            })
            if (guides.perspectiveMode == PerspectiveMode.TWO_POINT || guides.perspectiveMode == PerspectiveMode.THREE_POINT) {
                StudioSlider("VP2 X", guides.vp2X, 0.0f..1.0f, "${(guides.vp2X * 100).toInt()}%", { v ->
                    viewModel.updateGuides { it.copy(vp2X = v) }
                })
            }
            if (guides.perspectiveMode == PerspectiveMode.THREE_POINT) {
                StudioSlider("VP3 Y", guides.vp3Y, 0.0f..1.0f, "${(guides.vp3Y * 100).toInt()}%", { v ->
                    viewModel.updateGuides { it.copy(vp3Y = v) }
                })
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SectionHeader("Print & Manga Page Marks")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Bleed Border", style = MaterialTheme.typography.bodySmall)
            Switch(checked = guides.showBleedGuides, onCheckedChange = { on -> viewModel.updateGuides { it.copy(showBleedGuides = on) } })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Safe Area", style = MaterialTheme.typography.bodySmall)
            Switch(checked = guides.showSafeArea, onCheckedChange = { on -> viewModel.updateGuides { it.copy(showSafeArea = on) } })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Page Numbering", style = MaterialTheme.typography.bodySmall)
            Switch(checked = guides.showPageNumber, onCheckedChange = { on -> viewModel.updateGuides { it.copy(showPageNumber = on) } })
        }
    }
}
