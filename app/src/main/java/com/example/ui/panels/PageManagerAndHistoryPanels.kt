package com.example.ui.panels

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.MangaTemplates
import com.example.model.HistoryItem
import com.example.model.ReferenceImage
import com.example.model.StudioProject
import com.example.ui.components.SectionHeader
import com.example.viewmodel.StudioViewModel
import java.io.File
import kotlin.math.roundToInt

@Composable
fun PageManagerPanel(
    project: StudioProject,
    viewModel: StudioViewModel,
    onAddReference: () -> Unit,
    modifier: Modifier = Modifier
) {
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
            Column {
                Text("Chapter Pages (${project.pages.size})", style = MaterialTheme.typography.titleSmall)
                Text(project.readingDirection.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { viewModel.addPage() }) {
                Icon(Icons.Filled.Add, contentDescription = "Add blank page")
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = { viewModel.addPage() }, modifier = Modifier.weight(1f)) {
                Text("+ Blank Page")
            }
            OutlinedButton(
                onClick = { viewModel.addPage(MangaTemplates.all.first { it.id == "fv1" }) },
                modifier = Modifier.weight(1f)
            ) {
                Text("+ 5-Panel")
            }
        }

        project.pages.sortedBy { it.orderIndex }.forEachIndexed { idx, pg ->
            val isActive = pg.id == project.activePageId
            val thumbBmp by produceState<Bitmap?>(initialValue = null, pg.id, pg.thumbnailPath) {
                value = withContext(Dispatchers.IO) {
                    pg.thumbnailPath?.let { path ->
                        runCatching {
                            if (File(path).exists()) BitmapFactory.decodeFile(path) else null
                        }.getOrNull()
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(
                        width = if (isActive) 1.5.dp else 1.dp,
                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable { viewModel.switchPage(pg.id) }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 40.dp, height = 54.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    val currentThumb = thumbBmp
                    if (currentThumb != null && !currentThumb.isRecycled) {
                        Image(bitmap = currentThumb.asImageBitmap(), contentDescription = pg.name, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                    } else {
                        Text("${idx + 1}", style = MaterialTheme.typography.titleMedium, color = Color(0xFF333644))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(pg.name, style = MaterialTheme.typography.bodyMedium, fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium)
                    Text("${pg.chapterName} · ${pg.layers.size} layers · ${pg.panels.size} panels", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { viewModel.movePage(pg.id, -1) }) {
                    Icon(Icons.Filled.ArrowUpward, "Move page up", Modifier.size(16.dp))
                }
                IconButton(onClick = { viewModel.movePage(pg.id, 1) }) {
                    Icon(Icons.Filled.ArrowDownward, "Move page down", Modifier.size(16.dp))
                }
                IconButton(onClick = { viewModel.duplicatePage(pg.id) }) {
                    Icon(Icons.Filled.ContentCopy, "Duplicate page", Modifier.size(16.dp))
                }
                IconButton(onClick = { viewModel.deletePage(pg.id) }) {
                    Icon(Icons.Filled.Delete, "Delete page", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        SectionHeader("Reference Images")
        OutlinedButton(onClick = onAddReference, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.PhotoLibrary, null, Modifier.padding(end = 6.dp))
            Text("Import Reference Image")
        }
        project.references.forEach { ref ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(ref.name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1)
                IconButton(onClick = { viewModel.updateReference(ref.id) { it.copy(visible = !it.visible) } }) {
                    Text(if (ref.visible) "Hide" else "Show", style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = { viewModel.deleteReference(ref.id) }) {
                    Icon(Icons.Filled.Delete, "Remove reference", Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
fun HistoryPanel(
    items: List<HistoryItem>,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Drawing History", style = MaterialTheme.typography.titleSmall)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onUndo, enabled = canUndo, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Undo, null, Modifier.padding(end = 4.dp))
                Text("Undo")
            }
            OutlinedButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Redo, null, Modifier.padding(end = 4.dp))
                Text("Redo")
            }
        }
        if (items.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
                Text("No actions yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items.forEachIndexed { idx, h ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (idx == 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(h.label, style = MaterialTheme.typography.bodySmall, fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal)
                    if (idx == 0) Text("Latest", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

/**
 * Floating draggable reference image window overlaid cleanly above the canvas.
 * Never merges with drawing or exports unless requested.
 */
@Composable
fun FloatingReferenceCard(
    ref: ReferenceImage,
    onUpdate: ((ReferenceImage) -> ReferenceImage) -> Unit,
    onDelete: () -> Unit
) {
    if (!ref.visible) return
    val bmp = remember(ref.filePath) {
        if (File(ref.filePath).exists()) BitmapFactory.decodeFile(ref.filePath) else null
    } ?: return

    Column(
        modifier = Modifier
            .offset { IntOffset(ref.x.roundToInt(), ref.y.roundToInt()) }
            .width(156.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            .pointerInput(ref.id, ref.locked) {
                if (!ref.locked) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        onUpdate { it.copy(x = it.x + drag.x, y = it.y + drag.y) }
                    }
                }
            }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(ref.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.weight(1f))
            IconButton(onClick = { onUpdate { it.copy(locked = !it.locked) } }) {
                Icon(if (ref.locked) Icons.Filled.Lock else Icons.Filled.LockOpen, "Lock ref", Modifier.size(14.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Close, "Close ref", Modifier.size(14.dp))
            }
        }
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = ref.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .alpha(ref.opacity)
        )
        Slider(
            value = ref.opacity,
            onValueChange = { v -> onUpdate { it.copy(opacity = v) } },
            valueRange = 0.15f..1f,
            modifier = Modifier.padding(horizontal = 8.dp).height(26.dp)
        )
    }
}
