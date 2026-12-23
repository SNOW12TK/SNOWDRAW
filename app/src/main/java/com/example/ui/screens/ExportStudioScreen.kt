package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.ExportEngine
import com.example.engine.ExportRequest
import com.example.model.ExportFormat
import com.example.model.ExportScope
import com.example.model.ReadingDirection
import com.example.model.StudioRoute
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioSlider
import com.example.ui.theme.StudioSuccess
import com.example.ui.theme.StudioWarning
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.StudioViewModel

@Composable
fun ExportStudioScreen(
    ui: StudioUiState,
    viewModel: StudioViewModel
) {
    val project = ui.project ?: return
    val context = LocalContext.current
    var fileName by remember { mutableStateOf(project.name.replace(" ", "_")) }
    var format by remember { mutableStateOf(ExportFormat.PNG) }
    var scope by remember { mutableStateOf(ExportScope.CURRENT_PAGE) }
    var quality by remember { mutableFloatStateOf(92f) }
    var scaleFactor by remember { mutableFloatStateOf(1f) }
    var transparentBg by remember { mutableStateOf(false) }
    var includeGuides by remember { mutableStateOf(false) }
    var readingDir by remember { mutableStateOf(project.readingDirection) }

    val outW = (project.widthPx * scaleFactor).toInt().coerceAtLeast(300)
    val outH = (project.heightPx * scaleFactor).toInt().coerceAtLeast(300)
    val memoryWarn = ExportEngine.estimateMemoryWarning(outW, outH)

    BackHandler { viewModel.navigate(StudioRoute.WORKSPACE) }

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
                IconButton(onClick = { viewModel.navigate(StudioRoute.WORKSPACE) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to workspace")
                }
                Column {
                    Text("Export Studio", style = MaterialTheme.typography.titleLarge)
                    Text("${project.name} · ${project.pages.size} page(s) · ${project.dpi} DPI", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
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
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    singleLine = true,
                    label = { Text("Output File Name") },
                    modifier = Modifier.fillMaxWidth().testTag("export_filename_input")
                )

                SectionHeader("Format")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExportFormat.entries.forEach { f ->
                        FilterChip(
                            selected = format == f,
                            onClick = {
                                format = f
                                if (f == ExportFormat.PDF || f == ExportFormat.ZIP) scope = ExportScope.FULL_CHAPTER
                            },
                            label = { Text(f.label) },
                            modifier = Modifier.testTag("export_fmt_${f.name.lowercase()}")
                        )
                    }
                }

                SectionHeader("Export Scope")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExportScope.entries.forEach { s ->
                        FilterChip(selected = scope == s, onClick = { scope = s }, label = { Text(s.label) })
                    }
                }

                SectionHeader("Resolution & Quality")
                StudioSlider("Scale", scaleFactor, 0.5f..2.0f, "${outW} × ${outH} px (${(scaleFactor * 100).toInt()}%)", { scaleFactor = it })
                if (format == ExportFormat.JPG || format == ExportFormat.WEBP) {
                    StudioSlider("Compression Quality", quality, 30f..100f, "${quality.toInt()}%", { quality = it })
                }

                if (memoryWarn) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(StudioWarning.copy(alpha = 0.14f))
                            .border(1.dp, StudioWarning, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Warning, null, tint = StudioWarning)
                        Text(
                            "High resolution (${outW}×${outH}) uses significant memory. Export will NOT silently reduce resolution.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                if (format == ExportFormat.PNG) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Transparent Background", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = transparentBg, onCheckedChange = { transparentBg = it })
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Include Rulers & Guides", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = includeGuides, onCheckedChange = { includeGuides = it })
                }

                SectionHeader("Manga Chapter Reading Order")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadingDirection.entries.forEach { rd ->
                        FilterChip(selected = readingDir == rd, onClick = { readingDir = rd }, label = { Text(rd.label) })
                    }
                }

                Button(
                    onClick = {
                        viewModel.runExport(
                            ExportRequest(
                                fileName = fileName,
                                format = format,
                                scope = scope,
                                outputWidthPx = outW,
                                outputHeightPx = outH,
                                quality = quality.toInt(),
                                transparentBg = transparentBg,
                                includeGuides = includeGuides,
                                readingDirection = readingDir
                            )
                        )
                    },
                    enabled = !ui.exportBusy,
                    modifier = Modifier.fillMaxWidth().testTag("run_export_btn")
                ) {
                    if (ui.exportBusy) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(end = 8.dp))
                        Text("Exporting…")
                    } else {
                        Icon(Icons.Filled.Download, null, Modifier.padding(end = 6.dp))
                        Text("Export ${format.label}")
                    }
                }

                ui.lastExportResult?.let { res ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(StudioSuccess.copy(alpha = 0.14f))
                            .border(1.dp, StudioSuccess, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.CheckCircle, null, tint = StudioSuccess)
                            Column {
                                Text("Export Succeeded", style = MaterialTheme.typography.titleSmall)
                                Text(res.displayPath, style = MaterialTheme.typography.bodySmall)
                                Text("${res.bytesWritten / 1024} KB · ${res.pageCount} page(s)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                context.startActivity(Intent.createChooser(ExportEngine.buildShareIntent(res), "Share Exported Artwork"))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Share, null, Modifier.padding(end = 6.dp))
                            Text("Share File")
                        }
                    }
                }
            }
        }
    }
}
