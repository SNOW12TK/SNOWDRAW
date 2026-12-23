package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.AccentTheme
import com.example.model.AppSettings
import com.example.model.StorageStats
import com.example.model.StudioRoute
import com.example.model.ToolbarSide
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioSlider
import com.example.viewmodel.StudioViewModel

@Composable
fun SettingsScreen(
    settings: AppSettings,
    storageStats: StorageStats,
    hasActiveProject: Boolean,
    viewModel: StudioViewModel
) {
    BackHandler {
        viewModel.navigate(if (hasActiveProject) StudioRoute.WORKSPACE else StudioRoute.HOME)
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.navigate(if (hasActiveProject) StudioRoute.WORKSPACE else StudioRoute.HOME) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                }
                Text("Studio Settings", style = MaterialTheme.typography.titleLarge)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeader("Appearance")
                SettingsToggle("Dark Studio Theme", settings.darkTheme) { on -> viewModel.updateSettings { it.copy(darkTheme = on) } }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Accent", style = MaterialTheme.typography.bodyMedium)
                    AccentTheme.entries.forEach { acc ->
                        val sel = settings.accentTheme == acc
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(acc.swatchHex))
                                .border(if (sel) 3.dp else 1.dp, if (sel) Color.White else Color.Transparent, CircleShape)
                                .clickable { viewModel.updateSettings { it.copy(accentTheme = acc) } }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SectionHeader("Interface & Toolbar")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolbarSide.entries.forEach { side ->
                        FilterChip(
                            selected = settings.toolbarSide == side,
                            onClick = { viewModel.updateSettings { it.copy(toolbarSide = side) } },
                            label = { Text("Tool Rail: ${side.label}") }
                        )
                    }
                }
                SettingsToggle("Show Navigator Mini-Map", settings.showNavigator) { on -> viewModel.updateSettings { it.copy(showNavigator = on) } }
                SettingsToggle("Finger Drawing (Off = Stylus Only)", settings.fingerDrawingEnabled) { on -> viewModel.updateSettings { it.copy(fingerDrawingEnabled = on) } }
                SettingsToggle("2-Finger Tap = Undo", settings.twoFingerTapUndo) { on -> viewModel.updateSettings { it.copy(twoFingerTapUndo = on) } }
                SettingsToggle("3-Finger Tap = Redo", settings.threeFingerTapRedo) { on -> viewModel.updateSettings { it.copy(threeFingerTapRedo = on) } }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SectionHeader("Brushes & Stylus")
                StudioSlider("Pressure Sensitivity", settings.pressureSensitivity, 0.5f..1.8f, String.format("%.2fx", settings.pressureSensitivity), { v ->
                    viewModel.updateSettings { it.copy(pressureSensitivity = v) }
                })
                StudioSlider("Global Stabilisation", settings.globalStabilization, 0f..0.9f, "${(settings.globalStabilization * 100).toInt()}%", { v ->
                    viewModel.updateSettings { it.copy(globalStabilization = v) }
                })
                SettingsToggle("Remember Brush Size", settings.rememberBrushSize) { on -> viewModel.updateSettings { it.copy(rememberBrushSize = on) } }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SectionHeader("Autosave & History")
                SettingsToggle("Automatic Project Saving", settings.autosaveEnabled) { on -> viewModel.updateSettings { it.copy(autosaveEnabled = on) } }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 30, 60, 120).forEach { sec ->
                        FilterChip(
                            selected = settings.autosaveIntervalSec == sec,
                            onClick = { viewModel.updateSettings { it.copy(autosaveIntervalSec = sec) } },
                            label = { Text("${sec}s") }
                        )
                    }
                }
                StudioSlider("Undo History Steps", settings.historyLimit.toFloat(), 10f..80f, "${settings.historyLimit}", { v ->
                    viewModel.updateSettings { it.copy(historyLimit = v.toInt()) }
                })

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SectionHeader("Storage & Cache")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StorageRow("Editable Projects", storageStats.projectsBytes)
                    StorageRow("Imported Brushes", storageStats.brushesBytes)
                    StorageRow("Imported Fonts", storageStats.fontsBytes)
                    StorageRow("Export Cache", storageStats.cacheBytes)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    StorageRow("Available Device Storage", storageStats.availableDeviceBytes)
                }
                OutlinedButton(onClick = { viewModel.clearCache() }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.CleaningServices, null, Modifier.padding(end = 6.dp))
                    Text("Clear Export Cache")
                }
            }
        }
    }
}

@Composable
private fun SettingsToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun StorageRow(label: String, bytes: Long) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(formatBytes(bytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_073_741_824L -> String.format("%.1f GB", bytes / 1_073_741_824.0)
    bytes >= 1_048_576L -> String.format("%.1f MB", bytes / 1_048_576.0)
    bytes >= 1024L -> String.format("%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}
