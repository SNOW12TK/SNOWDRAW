package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.MangaTemplate
import com.example.data.MangaTemplates
import com.example.model.AppSettings
import com.example.model.CanvasBgMode
import com.example.model.ProjectCategory
import com.example.model.ReadingDirection
import com.example.ui.components.SectionHeader
import com.example.ui.panels.MangaTemplateCard

private data class CanvasSizePreset(val label: String, val w: Int, val h: Int, val dpi: Int)

private val sizePresets = listOf(
    CanvasSizePreset("Manga B5 (Print)", 1400, 1980, 350),
    CanvasSizePreset("Manga B4 (Pro)", 1800, 2540, 600),
    CanvasSizePreset("A4 Illustration", 1240, 1754, 300),
    CanvasSizePreset("Square 1:1", 1200, 1200, 300),
    CanvasSizePreset("Webtoon Scroll", 800, 2400, 150),
    CanvasSizePreset("HD Landscape", 1920, 1080, 150)
)

@Composable
fun NewProjectDialog(
    settings: AppSettings,
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        category: ProjectCategory,
        w: Int,
        h: Int,
        dpi: Int,
        bgMode: CanvasBgMode,
        readingDir: ReadingDirection,
        template: MangaTemplate?
    ) -> Unit
) {
    var name by remember { mutableStateOf("Untitled Artwork") }
    var category by remember { mutableStateOf(ProjectCategory.BLANK) }
    var widthStr by remember { mutableStateOf(settings.defaultWidthPx.toString()) }
    var heightStr by remember { mutableStateOf(settings.defaultHeightPx.toString()) }
    var dpi by remember { mutableIntStateOf(settings.defaultDpi) }
    var bgMode by remember { mutableStateOf(settings.defaultBgMode) }
    var readingDir by remember { mutableStateOf(ReadingDirection.RTL) }
    var selectedTemplate by remember { mutableStateOf<MangaTemplate?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create New Project") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Project Name") },
                    modifier = Modifier.fillMaxWidth().testTag("new_project_name_input")
                )

                SectionHeader("Project Mode")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProjectCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                category = cat
                                if (cat == ProjectCategory.MANGA && selectedTemplate == null) {
                                    selectedTemplate = MangaTemplates.all.first { it.id == "fv1" }
                                } else if (cat == ProjectCategory.BLANK) {
                                    selectedTemplate = null
                                }
                            },
                            label = { Text(cat.label) },
                            modifier = Modifier.testTag("new_cat_${cat.name.lowercase()}")
                        )
                    }
                }

                SectionHeader("Canvas Presets")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sizePresets.forEach { pr ->
                        FilterChip(
                            selected = widthStr == pr.w.toString() && heightStr == pr.h.toString(),
                            onClick = {
                                widthStr = pr.w.toString()
                                heightStr = pr.h.toString()
                                dpi = pr.dpi
                            },
                            label = { Text(pr.label) }
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = widthStr,
                        onValueChange = { widthStr = it.filter(Char::isDigit).take(4) },
                        singleLine = true,
                        label = { Text("Width px") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = heightStr,
                        onValueChange = { heightStr = it.filter(Char::isDigit).take(4) },
                        singleLine = true,
                        label = { Text("Height px") },
                        modifier = Modifier.weight(1f)
                    )
                }

                SectionHeader("Background & Reading Order")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CanvasBgMode.entries.forEach { m ->
                        FilterChip(selected = bgMode == m, onClick = { bgMode = m }, label = { Text(m.label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReadingDirection.entries.forEach { rd ->
                        FilterChip(selected = readingDir == rd, onClick = { readingDir = rd }, label = { Text(if (rd == ReadingDirection.RTL) "RTL Manga" else "LTR Comic") })
                    }
                }

                if (category == ProjectCategory.MANGA || category == ProjectCategory.COMIC) {
                    SectionHeader("Optional Starting Layout")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MangaTemplates.all.filter { it.id in listOf("s1", "t1", "th3", "f2", "fv1", "fv5", "sx1", "sp2") }.forEach { tmpl ->
                            MangaTemplateCard(
                                template = tmpl,
                                onClick = { selectedTemplate = tmpl }
                            )
                        }
                    }
                    Text(
                        text = "Selected: ${selectedTemplate?.name ?: "Blank single page"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val w = widthStr.toIntOrNull()?.coerceIn(300, 4096) ?: 1200
                    val h = heightStr.toIntOrNull()?.coerceIn(300, 4096) ?: 1600
                    onCreate(name, category, w, h, dpi, bgMode, readingDir, selectedTemplate)
                },
                modifier = Modifier.testTag("confirm_create_project_btn")
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
