package com.example.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.BubbleStyle
import com.example.model.ImportedFont
import com.example.model.MangaPage
import com.example.model.TextAlignMode
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioSlider
import com.example.viewmodel.StudioViewModel

private val sfxPresets = listOf("BOOM!", "WHOOSH!", "BANG!", "CRASH!", "THUD!", "POW!", "SNAP!", "ZAP!")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TextStudioPanel(
    page: MangaPage,
    fonts: List<ImportedFont>,
    selectedBubbleId: String?,
    selectedTextId: String?,
    viewModel: StudioViewModel,
    onImportFont: () -> Unit,
    modifier: Modifier = Modifier
) {
    var draftText by remember { mutableStateOf("I won't give up!") }
    val selectedBubble = page.speechBubbles.firstOrNull { it.id == selectedBubbleId }
    val selectedText = page.textObjects.firstOrNull { it.id == selectedTextId }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Text, Bubbles & SFX", style = MaterialTheme.typography.titleSmall)

        OutlinedTextField(
            value = draftText,
            onValueChange = { draftText = it },
            label = { Text("Dialogue or SFX Text") },
            modifier = Modifier.fillMaxWidth().testTag("dialogue_text_input")
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { viewModel.addTextObject(draftText.ifBlank { "Dialogue" }, isSfx = false) },
                modifier = Modifier.weight(1f).testTag("add_text_button")
            ) { Text("Add Text") }
            OutlinedButton(
                onClick = onImportFont,
                modifier = Modifier.weight(1f).testTag("import_font_button")
            ) {
                Icon(Icons.Filled.UploadFile, null, Modifier.padding(end = 4.dp))
                Text("Font")
            }
        }

        SectionHeader("Speech Bubbles (10 Styles)")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BubbleStyle.entries.forEach { style ->
                FilterChip(
                    selected = selectedBubble?.style == style,
                    onClick = { viewModel.addSpeechBubble(style, draftText.ifBlank { "Hey!" }) },
                    label = { Text(style.label) },
                    modifier = Modifier.testTag("add_bubble_${style.name.lowercase()}")
                )
            }
        }

        SectionHeader("Manga Sound Effects (SFX)")
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            sfxPresets.forEach { sfx ->
                OutlinedButton(onClick = { viewModel.addTextObject(sfx, isSfx = true) }) {
                    Text(sfx)
                }
            }
        }

        // Selected Bubble Editor
        if (selectedBubble != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                    Text("Selected ${selectedBubble.style.label}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    IconButton(onClick = { viewModel.deleteSpeechBubble(selectedBubble.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete bubble", tint = MaterialTheme.colorScheme.error)
                    }
                }
                OutlinedTextField(
                    value = selectedBubble.textObject?.text ?: "",
                    onValueChange = { txt ->
                        viewModel.updateSpeechBubble(selectedBubble.id) { b ->
                            b.copy(textObject = b.textObject?.copy(text = txt))
                        }
                    },
                    label = { Text("Bubble Text") },
                    modifier = Modifier.fillMaxWidth()
                )
                StudioSlider("Position X", selectedBubble.x, 40f..1400f, "${selectedBubble.x.toInt()}", { v ->
                    viewModel.updateSpeechBubble(selectedBubble.id) { it.copy(x = v) }
                })
                StudioSlider("Position Y", selectedBubble.y, 40f..1900f, "${selectedBubble.y.toInt()}", { v ->
                    viewModel.updateSpeechBubble(selectedBubble.id) { it.copy(y = v) }
                })
                StudioSlider("Width", selectedBubble.width, 120f..800f, "${selectedBubble.width.toInt()}", { v ->
                    viewModel.updateSpeechBubble(selectedBubble.id) { it.copy(width = v) }
                })
                StudioSlider("Height", selectedBubble.height, 90f..600f, "${selectedBubble.height.toInt()}", { v ->
                    viewModel.updateSpeechBubble(selectedBubble.id) { it.copy(height = v) }
                })
                StudioSlider("Outline", selectedBubble.outlineWidthPx, 1f..16f, "${selectedBubble.outlineWidthPx.toInt()} px", { v ->
                    viewModel.updateSpeechBubble(selectedBubble.id) { it.copy(outlineWidthPx = v) }
                })
                StudioSlider("Tail Angle X", selectedBubble.tailTipX, -180f..180f, "${selectedBubble.tailTipX.toInt()}", { v ->
                    viewModel.updateSpeechBubble(selectedBubble.id) { it.copy(tailTipX = v) }
                })
                StudioSlider("Tail Length Y", selectedBubble.tailTipY, 60f..280f, "${selectedBubble.tailTipY.toInt()}", { v ->
                    viewModel.updateSpeechBubble(selectedBubble.id) { it.copy(tailTipY = v) }
                })
                selectedBubble.textObject?.let { tobj ->
                    StudioSlider("Font Size", tobj.fontSizeSp, 14f..80f, "${tobj.fontSizeSp.toInt()} pt", { v ->
                        viewModel.updateSpeechBubble(selectedBubble.id) { b -> b.copy(textObject = tobj.copy(fontSizeSp = v)) }
                    })
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        fonts.forEach { f ->
                            FilterChip(
                                selected = tobj.fontFamilyId == f.id,
                                onClick = {
                                    viewModel.updateSpeechBubble(selectedBubble.id) { b ->
                                        b.copy(textObject = tobj.copy(fontFamilyId = f.id))
                                    }
                                },
                                label = { Text(f.name) }
                            )
                        }
                    }
                }
            }
        }

        // Selected Standalone Text / SFX Editor
        if (selectedText != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                    Text(if (selectedText.isSfx) "SFX Editor" else "Text Editor", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    IconButton(onClick = { viewModel.deleteTextObject(selectedText.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete text", tint = MaterialTheme.colorScheme.error)
                    }
                }
                OutlinedTextField(
                    value = selectedText.text,
                    onValueChange = { txt -> viewModel.updateTextObject(selectedText.id) { it.copy(text = txt) } },
                    label = { Text("Content") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    fonts.forEach { f ->
                        FilterChip(
                            selected = selectedText.fontFamilyId == f.id,
                            onClick = { viewModel.updateTextObject(selectedText.id) { it.copy(fontFamilyId = f.id) } },
                            label = { Text(f.name) }
                        )
                    }
                }
                StudioSlider("Font Size", selectedText.fontSizeSp, 14f..140f, "${selectedText.fontSizeSp.toInt()} pt", { v ->
                    viewModel.updateTextObject(selectedText.id) { it.copy(fontSizeSp = v) }
                })
                StudioSlider("Position X", selectedText.x, 40f..1400f, "${selectedText.x.toInt()}", { v ->
                    viewModel.updateTextObject(selectedText.id) { it.copy(x = v) }
                })
                StudioSlider("Position Y", selectedText.y, 40f..1900f, "${selectedText.y.toInt()}", { v ->
                    viewModel.updateTextObject(selectedText.id) { it.copy(y = v) }
                })
                StudioSlider("Outline Stroke", selectedText.strokeWidthPx, 0f..22f, "${selectedText.strokeWidthPx.toInt()} px", { v ->
                    viewModel.updateTextObject(selectedText.id) { it.copy(strokeWidthPx = v) }
                })
                StudioSlider("Rotation", selectedText.rotationDeg, -90f..90f, "${selectedText.rotationDeg.toInt()}°", { v ->
                    viewModel.updateTextObject(selectedText.id) { it.copy(rotationDeg = v) }
                })
                StudioSlider("Curve / Arc SFX", selectedText.arcCurve, -1f..1f, String.format("%.2f", selectedText.arcCurve), { v ->
                    viewModel.updateTextObject(selectedText.id) { it.copy(arcCurve = v) }
                })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextAlignMode.entries.forEach { al ->
                        FilterChip(
                            selected = selectedText.align == al,
                            onClick = { viewModel.updateTextObject(selectedText.id) { it.copy(align = al) } },
                            label = { Text(al.label) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Drop Shadow", style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = selectedText.shadowEnabled,
                        onCheckedChange = { on -> viewModel.updateTextObject(selectedText.id) { it.copy(shadowEnabled = on) } }
                    )
                }
            }
        }

        // Quick list of existing bubbles & text items
        if (page.speechBubbles.isNotEmpty() || page.textObjects.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SectionHeader("Items on Page")
            page.speechBubbles.forEach { b ->
                val sel = b.id == selectedBubbleId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                        .clickable { viewModel.selectBubble(b.id) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${b.style.label}: ${b.textObject?.text?.take(18) ?: ""}", style = MaterialTheme.typography.bodySmall)
                    Text("Edit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            page.textObjects.forEach { t ->
                val sel = t.id == selectedTextId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                        .clickable { viewModel.selectText(t.id) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${if (t.isSfx) "SFX" else "Text"}: ${t.text.take(18)}", style = MaterialTheme.typography.bodySmall)
                    Text("Edit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
