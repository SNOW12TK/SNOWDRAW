package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.model.BrushCategory
import com.example.model.BrushEngineType
import com.example.model.BrushPreset
import com.example.model.StudioRoute
import com.example.ui.components.BrushStrokePreview
import com.example.ui.components.StudioSlider
import com.example.viewmodel.StudioViewModel
import java.util.UUID

@Composable
fun BrushStudioScreen(
    allBrushes: List<BrushPreset>,
    activeBrushId: String,
    recentIds: List<String>,
    hasActiveProject: Boolean,
    viewModel: StudioViewModel
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf("All") }
    var selectedCategory by remember { mutableStateOf<BrushCategory?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var pendingTipUri by remember { mutableStateOf<Uri?>(null) }
    var showAbrNotice by remember { mutableStateOf(false) }

    BackHandler {
        viewModel.navigate(if (hasActiveProject) StudioRoute.WORKSPACE else StudioRoute.HOME)
    }

    val pngTipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: ""
            val path = uri.toString().lowercase()
            when {
                path.endsWith(".abr") -> showAbrNotice = true
                mime.contains("json") || path.endsWith(".json") -> viewModel.importBrushJson(uri)
                else -> pendingTipUri = uri
            }
        }
    }

    val displayed = remember(allBrushes, activeTab, selectedCategory, recentIds) {
        val base = when (activeTab) {
            "My Brushes" -> allBrushes.filter { it.isCustom }
            "Imported" -> allBrushes.filter { it.isImported }
            "Favourites" -> allBrushes.filter { it.isFavorite }
            "Recent" -> recentIds.mapNotNull { id -> allBrushes.firstOrNull { it.id == id } }
            "Default" -> allBrushes.filter { !it.isCustom && !it.isImported }
            else -> allBrushes
        }
        if (selectedCategory != null) base.filter { it.category == selectedCategory } else base
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        viewModel.navigate(if (hasActiveProject) StudioRoute.WORKSPACE else StudioRoute.HOME)
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text("Brush Studio", style = MaterialTheme.typography.titleLarge)
                        Text("${allBrushes.size} brushes ready", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(end = 6.dp)) {
                    OutlinedButton(
                        onClick = { pngTipPicker.launch(arrayOf("image/png", "image/webp", "application/json", "*/*")) },
                        modifier = Modifier.testTag("import_brush_btn")
                    ) {
                        Icon(Icons.Filled.UploadFile, null, Modifier.padding(end = 4.dp))
                        Text("Import")
                    }
                    Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.testTag("create_brush_btn")
                    ) {
                        Icon(Icons.Filled.Add, null, Modifier.padding(end = 4.dp))
                        Text("New")
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Main Tabs
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("All", "Default", "My Brushes", "Imported", "Favourites", "Recent").forEach { tab ->
                    FilterChip(selected = activeTab == tab, onClick = { activeTab = tab }, label = { Text(tab) })
                }
            }

            // Category Filters
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All Categories") }
                )
                BrushCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(cat.label) }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(displayed, key = { it.id }) { brush ->
                    val isSelected = brush.id == activeBrushId
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                viewModel.selectBrush(brush.id)
                                if (hasActiveProject) viewModel.navigate(StudioRoute.WORKSPACE)
                            }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(brush.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${brush.category.label} · ${brush.engineType.name.replace('_', ' ')} · ${brush.sizePx.toInt()}px" +
                                        when {
                                            brush.isImported -> " · Imported"
                                            brush.isCustom -> " · Custom"
                                            else -> ""
                                        },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                IconButton(onClick = { viewModel.toggleBrushFavorite(brush) }) {
                                    Icon(
                                        if (brush.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        "Favourite",
                                        tint = if (brush.isFavorite) Color(0xFFE85670) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { viewModel.duplicateBrush(brush) }) {
                                    Icon(Icons.Filled.ContentCopy, "Duplicate")
                                }
                                IconButton(onClick = {
                                    viewModel.exportBrushJson(brush)?.let { file ->
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Export Brush JSON"))
                                    }
                                }) {
                                    Icon(Icons.Filled.Share, "Export JSON")
                                }
                                if (brush.isCustom || brush.isImported) {
                                    IconButton(onClick = { viewModel.deleteCustomBrush(brush) }) {
                                        Icon(Icons.Filled.Delete, "Delete", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                        BrushStrokePreview(brush = brush, colorArgb = 0xFFF2F3F7L)
                        if (brush.description.isNotBlank()) {
                            Text(brush.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    // Create New Custom Brush Dialog
    if (showCreateDialog) {
        var name by remember { mutableStateOf("My Anime Brush") }
        var category by remember { mutableStateOf(BrushCategory.CUSTOM) }
        var engine by remember { mutableStateOf(BrushEngineType.ANIME_HAIR) }
        var size by remember { mutableFloatStateOf(22f) }
        var opacity by remember { mutableFloatStateOf(0.9f) }
        var grain by remember { mutableFloatStateOf(0.2f) }

        val preview = BrushPreset(
            id = "preview",
            name = name,
            category = category,
            engineType = engine,
            sizePx = size,
            opacity = opacity,
            grainIntensity = grain
        )
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create New Brush") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BrushStrokePreview(brush = preview, colorArgb = 0xFFF2F3F7L)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Brush Name") }, singleLine = true)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            BrushEngineType.GPEN_INK,
                            BrushEngineType.ANIME_HAIR,
                            BrushEngineType.CROSS_HATCH,
                            BrushEngineType.SHADING_SOFT,
                            BrushEngineType.WATERCOLOUR,
                            BrushEngineType.AIRBRUSH,
                            BrushEngineType.SPARKLE,
                            BrushEngineType.SPEED_LINE
                        ).forEach { e ->
                            FilterChip(selected = engine == e, onClick = { engine = e }, label = { Text(e.name.replace('_', ' ')) })
                        }
                    }
                    StudioSlider("Size", size, 2f..120f, "${size.toInt()} px", { size = it })
                    StudioSlider("Opacity", opacity, 0.1f..1f, "${(opacity * 100).toInt()}%", { opacity = it })
                    StudioSlider("Grain", grain, 0f..1f, "${(grain * 100).toInt()}%", { grain = it })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val b = preview.copy(
                        id = "custom_${UUID.randomUUID().toString().take(8)}",
                        isCustom = true,
                        description = "Custom studio brush."
                    )
                    viewModel.saveBrushPreset(b)
                    viewModel.selectBrush(b.id)
                    showCreateDialog = false
                }) { Text("Save Brush") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }

    // Import PNG Brush Tip Configuration Dialog
    pendingTipUri?.let { uri ->
        var tipName by remember { mutableStateOf("Custom PNG Tip") }
        var tipSize by remember { mutableFloatStateOf(32f) }
        var tipSpacing by remember { mutableFloatStateOf(0.18f) }
        var tipScatter by remember { mutableFloatStateOf(0.08f) }
        AlertDialog(
            onDismissRequest = { pendingTipUri = null },
            title = { Text("Configure Imported PNG Tip") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Transparent PNG brush tips are saved locally and tinted with your active colour.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = tipName, onValueChange = { tipName = it }, label = { Text("Brush Name") }, singleLine = true)
                    StudioSlider("Size", tipSize, 6f..140f, "${tipSize.toInt()} px", { tipSize = it })
                    StudioSlider("Spacing", tipSpacing, 0.08f..1.2f, "${(tipSpacing * 100).toInt()}%", { tipSpacing = it })
                    StudioSlider("Scatter", tipScatter, 0f..1f, "${(tipScatter * 100).toInt()}%", { tipScatter = it })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.importBrushTipPng(uri, tipName, BrushCategory.CUSTOM, tipSize, tipSpacing, tipScatter)
                    pendingTipUri = null
                }) { Text("Install Brush") }
            },
            dismissButton = { TextButton(onClick = { pendingTipUri = null }) { Text("Cancel") } }
        )
    }

    if (showAbrNotice) {
        AlertDialog(
            onDismissRequest = { showAbrNotice = false },
            title = { Text("ABR Format Not Supported Directly") },
            text = {
                Text(
                    "Photoshop .ABR binary brush packs use proprietary encoded records. Export individual brush tips as transparent PNG files or SNOWDRAW JSON presets and import them here for full fidelity.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = { Button(onClick = { showAbrNotice = false }) { Text("Got It") } }
        )
    }
}
