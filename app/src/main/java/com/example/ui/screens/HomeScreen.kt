package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MangaTemplates
import com.example.data.ProjectIndexEntity
import com.example.engine.AnatomyTutorialEngine
import com.example.model.AnatomyCatalog
import com.example.model.BodyGender
import com.example.model.CanvasBgMode
import com.example.model.ProjectCategory
import com.example.model.StudioRoute
import com.example.model.TutorialCategory
import com.example.model.TutorialPreset
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.StudioViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    ui: StudioUiState,
    projects: List<ProjectIndexEntity>,
    viewModel: StudioViewModel
) {
    var selectedFilter by remember { mutableStateOf("All") }
    var hCategory by remember { mutableStateOf(TutorialCategory.BODY) }
    var hGender by remember { mutableStateOf(BodyGender.GIRL) }
    var renameTarget by remember { mutableStateOf<ProjectIndexEntity?>(null) }
    var renameText by remember { mutableStateOf("") }
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    val hPresets = remember(hCategory) { AnatomyCatalog.presetsFor(hCategory) }

    val filtered = remember(projects, selectedFilter) {
        when (selectedFilter) {
            "Manga" -> projects.filter { it.category == ProjectCategory.MANGA.name }
            "Illustration" -> projects.filter { it.category == ProjectCategory.ILLUSTRATION.name }
            "Comic" -> projects.filter { it.category == ProjectCategory.COMIC.name }
            "Blank" -> projects.filter { it.category == ProjectCategory.BLANK.name }
            else -> projects
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        color = MaterialTheme.colorScheme.background
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 152.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Studio Brand Header
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("SNOWDRAW", style = MaterialTheme.typography.headlineLarge)
                        Text(
                            "Manga & Anime Illustration Suite",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row {
                        IconButton(
                            onClick = { viewModel.openTutorialLab(hCategory, 0, hGender) },
                            modifier = Modifier.testTag("home_h_header_btn")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("H", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        IconButton(
                            onClick = { viewModel.navigate(StudioRoute.BRUSH_STUDIO) },
                            modifier = Modifier.testTag("home_brush_studio_btn")
                        ) {
                            Icon(Icons.Filled.Brush, contentDescription = "Brush Studio")
                        }
                        IconButton(
                            onClick = { viewModel.navigate(StudioRoute.SETTINGS) },
                            modifier = Modifier.testTag("home_settings_btn")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = "Settings")
                        }
                    }
                }
            }

            // Crash Recovery Banner if dirty session found
            if (ui.recoveryProjectId != null && ui.recoveryProjectName != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Restore, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Recover unsaved session?", style = MaterialTheme.typography.labelLarge)
                                Text(ui.recoveryProjectName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { viewModel.dismissRecovery() }) { Text("Dismiss") }
                            Button(onClick = { viewModel.openProject(ui.recoveryProjectId) }) { Text("Recover") }
                        }
                    }
                }
            }

            // Hero Create / Quick Start Panel
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            )
                        )
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                            Text("Start Creating", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "G-Pen, multi-strand Anime Hair Pencil, 11 erasers, editable 1–6 manga panels, layers, bubbles & chapter export.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.showNewProjectDialog(true) },
                                modifier = Modifier.testTag("home_new_project_btn")
                            ) {
                                Icon(Icons.Filled.Add, null, Modifier.padding(end = 6.dp))
                                Text("New Project")
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.createProject(
                                        name = "Manga Chapter 1",
                                        category = ProjectCategory.MANGA,
                                        widthPx = 1200,
                                        heightPx = 1600,
                                        dpi = 300,
                                        bgMode = CanvasBgMode.WHITE,
                                        template = MangaTemplates.all.first { it.id == "fv1" }
                                    )
                                },
                                modifier = Modifier.testTag("home_quick_5panel_btn")
                            ) {
                                Icon(Icons.Filled.GridView, null, Modifier.padding(end = 6.dp))
                                Text("5-Panel Manga")
                            }
                            OutlinedButton(
                                onClick = { viewModel.openTutorialLab(TutorialCategory.BODY, 0, hGender) },
                                modifier = Modifier.testTag("home_open_h_lab_btn")
                            ) {
                                Text("H Tutorials", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // ── H SECTION: ANATOMY & TUTORIAL LAB (SFW Mannequin Poses, Face, Eyes, Nose, Mouth, Hair) ──
            item(span = { GridItemSpan(maxLineSpan) }) {
                HomeHSection(
                    selectedCategory = hCategory,
                    selectedGender = hGender,
                    presets = hPresets,
                    onSelectCategory = { hCategory = it },
                    onSelectGender = { hGender = it },
                    onOpenAll = { viewModel.openTutorialLab(hCategory, 0, hGender) },
                    onOpenPreset = { preset ->
                        viewModel.openTutorialLab(preset.category, preset.index, hGender)
                    }
                )
            }

            // Filter Chips
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Your Projects", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("All", "Manga", "Illustration", "Comic", "Blank").forEach { f ->
                            FilterChip(
                                selected = selectedFilter == f,
                                onClick = { selectedFilter = f },
                                label = { Text(f) }
                            )
                        }
                    }
                }
            }

            // Projects Grid
            if (filtered.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.Brush,
                                null,
                                modifier = Modifier.size(44.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            )
                            Text("No projects yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Tap New Project or send any H Tutorial study directly to a Manga page.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { proj ->
                    ProjectCard(
                        item = proj,
                        dateText = dateFmt.format(Date(proj.updatedAt)),
                        onOpen = { viewModel.openProject(proj.id) },
                        onRename = { renameTarget = proj; renameText = proj.name },
                        onDuplicate = { viewModel.duplicateProject(proj.id, proj.name) },
                        onDelete = { viewModel.deleteProject(proj.id) }
                    )
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Project Name") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameProject(target.id, renameText)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ProjectCard(
    item: ProjectIndexEntity,
    dateText: String,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val thumb by produceState<Bitmap?>(initialValue = null, item.thumbnailPath, item.updatedAt) {
        value = withContext(Dispatchers.IO) {
            item.thumbnailPath?.let { path ->
                runCatching {
                    if (File(path).exists()) BitmapFactory.decodeFile(path) else null
                }.getOrNull()
            }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            val currentThumb = thumb
            if (currentThumb != null && !currentThumb.isRecycled) {
                Image(
                    bitmap = currentThumb.asImageBitmap(),
                    contentDescription = item.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(Icons.Filled.GridView, null, tint = Color(0xFFB5B9C8), modifier = Modifier.size(32.dp))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${item.widthPx}×${item.heightPx} · ${item.pageCount} pg",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(dateText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Project actions")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { Icon(Icons.Filled.Edit, null) }, onClick = { menuOpen = false; onRename() })
                    DropdownMenuItem(text = { Text("Duplicate") }, leadingIcon = { Icon(Icons.Filled.ContentCopy, null) }, onClick = { menuOpen = false; onDuplicate() })
                    DropdownMenuItem(text = { Text("Delete") }, leadingIcon = { Icon(Icons.Filled.Delete, null) }, onClick = { menuOpen = false; onDelete() })
                }
            }
        }
    }
}

@Composable
private fun HomeHSection(
    selectedCategory: TutorialCategory,
    selectedGender: BodyGender,
    presets: List<TutorialPreset>,
    onSelectCategory: (TutorialCategory) -> Unit,
    onSelectGender: (BodyGender) -> Unit,
    onOpenAll: () -> Unit,
    onOpenPreset: (TutorialPreset) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header with H badge & Open Lab CTA
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text("H", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                }
                Column {
                    Text("Human Anatomy & Tutorials", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "20 Girl & Boy poses, Face, Eyes, Nose, Mouth & Hair — practice & send to Manga",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            TextButton(onClick = onOpenAll, modifier = Modifier.testTag("h_section_open_all_btn")) {
                Text("Practice")
            }
        }

        // Category Tabs + Boy/Girl toggle for Body
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TutorialCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { onSelectCategory(cat) },
                    label = { Text(if (cat == TutorialCategory.BODY) "Body (20)" else cat.label) },
                    modifier = Modifier.testTag("h_tab_${cat.name.lowercase()}")
                )
            }
            if (selectedCategory == TutorialCategory.BODY) {
                Spacer(Modifier.width(4.dp))
                BodyGender.entries.forEach { g ->
                    FilterChip(
                        selected = selectedGender == g,
                        onClick = { onSelectGender(g) },
                        label = { Text(g.label) },
                        modifier = Modifier.testTag("h_gender_${g.name.lowercase()}")
                    )
                }
            }
        }

        // Horizontal Carousel of Live Rendered Mannequin / Feature Tutorials
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(presets, key = { "${it.category.name}_${it.id}_${selectedGender.name}" }) { preset ->
                HTutorialPreviewCard(
                    preset = preset,
                    gender = selectedGender,
                    onClick = { onOpenPreset(preset) }
                )
            }
        }
    }
}

@Composable
private fun HTutorialPreviewCard(
    preset: TutorialPreset,
    gender: BodyGender,
    onClick: () -> Unit
) {
    val thumb by produceState<Bitmap?>(initialValue = null, preset.category, preset.index, gender) {
        value = withContext(Dispatchers.Default) {
            val accent = when (preset.category) {
                TutorialCategory.BODY -> if (gender == BodyGender.GIRL) android.graphics.Color.parseColor("#E87DA5") else android.graphics.Color.parseColor("#2EC5E6")
                TutorialCategory.FACE -> android.graphics.Color.parseColor("#7C6AF6")
                TutorialCategory.EYES -> android.graphics.Color.parseColor("#2EC5E6")
                TutorialCategory.NOSE -> android.graphics.Color.parseColor("#F2A93B")
                TutorialCategory.MOUTH -> android.graphics.Color.parseColor("#E85670")
                TutorialCategory.HAIR -> android.graphics.Color.parseColor("#9B8CFF")
            }
            AnatomyTutorialEngine.renderThumbnail(
                category = preset.category,
                presetIndex = preset.index,
                gender = gender,
                widthPx = 156,
                heightPx = 186,
                accentColor = accent
            )
        }
    }
    Column(
        modifier = Modifier
            .width(108.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(6.dp)
            .testTag("h_card_${preset.id}"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF181B25)),
            contentAlignment = Alignment.Center
        ) {
            val bmp = thumb
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = preset.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Text(
            preset.title,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            if (preset.category == TutorialCategory.BODY) "${gender.label} · ${preset.subtitle}" else preset.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

