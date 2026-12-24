package com.example.ui.panels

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CharacterGuideConfig
import com.example.model.EyeGuideStyle
import com.example.model.FaceGuideStyle
import com.example.model.HairGuideStyle
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioSlider
import com.example.viewmodel.StudioViewModel

@Composable
fun CharacterGuidePanel(
    guide: CharacterGuideConfig,
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier
) {
    val guideColors = listOf(
        0xFF2EA8FFL to "Blue",
        0xFF2EC5E6L to "Cyan",
        0xFFE85670L to "Rose",
        0xFF7C6AF6L to "Violet",
        0xFF666B7AL to "Pencil"
    )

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Face, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text("Character Face Guide", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Circle + jaw lines, eyes & hair outlines",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Switch(
                checked = guide.enabled,
                onCheckedChange = { on ->
                    viewModel.updateCharacterGuide {
                        it.copy(enabled = on, editModeOnCanvas = if (on) it.editModeOnCanvas else false)
                    }
                },
                modifier = Modifier.testTag("character_guide_toggle")
            )
        }

        // Primary Finger Move & Resize control
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    viewModel.updateCharacterGuide {
                        val willEnable = !it.editModeOnCanvas
                        it.copy(
                            enabled = true,
                            locked = if (willEnable) false else it.locked,
                            editModeOnCanvas = willEnable
                        )
                    }
                },
                colors = if (guide.editModeOnCanvas) {
                    ButtonDefaults.buttonColors(containerColor = Color(0xFF2EC5E6), contentColor = Color(0xFF0D0E13))
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier.weight(1f).testTag("character_move_resize_btn")
            ) {
                Icon(
                    if (guide.editModeOnCanvas) Icons.Filled.Check else Icons.Filled.OpenWith,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (guide.editModeOnCanvas) "Done Moving" else "Move & Resize")
            }

            OutlinedButton(
                onClick = {
                    viewModel.updateCharacterGuide {
                        it.copy(locked = !it.locked, editModeOnCanvas = if (!it.locked) false else it.editModeOnCanvas)
                    }
                },
                modifier = Modifier.testTag("character_lock_btn")
            ) {
                Icon(
                    if (guide.locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                    contentDescription = if (guide.locked) "Unlock guide" else "Lock guide",
                    modifier = Modifier.size(18.dp),
                    tint = if (guide.locked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
        }

        if (guide.editModeOnCanvas) {
            Text(
                "Drag on canvas to move · Pinch with 2 fingers or drag the corner dot to resize & tilt.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF2EC5E6)
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // 1. FACE CONSTRUCTION OUTLINE
        SectionHeader("1. Face Outline (Circle + Jaw)")
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FaceGuideStyle.entries.forEach { st ->
                FilterChip(
                    selected = guide.faceStyle == st,
                    onClick = { viewModel.updateCharacterGuide { it.copy(enabled = true, faceStyle = st) } },
                    label = { Text(st.label) },
                    modifier = Modifier.testTag("face_style_${st.name.lowercase()}")
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Show Circle & Jawline", style = MaterialTheme.typography.bodySmall)
            Switch(
                checked = guide.showFaceOutline,
                onCheckedChange = { on -> viewModel.updateCharacterGuide { it.copy(showFaceOutline = on) } }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Show Tutorial Lines (Eye/Nose/Mouth)", style = MaterialTheme.typography.bodySmall)
            Switch(
                checked = guide.showConstructionLines,
                onCheckedChange = { on -> viewModel.updateCharacterGuide { it.copy(showConstructionLines = on) } }
            )
        }

        StudioSlider("Head Size", guide.scale, 0.16f..1.15f, "${(guide.scale * 100).toInt()}%", { v ->
            viewModel.updateCharacterGuide { it.copy(enabled = true, scale = v) }
        })
        StudioSlider("Head Tilt", guide.rotationDeg, -60f..60f, "${guide.rotationDeg.toInt()}°", { v ->
            viewModel.updateCharacterGuide { it.copy(rotationDeg = v) }
        })
        StudioSlider("Guide Opacity", guide.opacity, 0.15f..1f, "${(guide.opacity * 100).toInt()}%", { v ->
            viewModel.updateCharacterGuide { it.copy(opacity = v) }
        })

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Line Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            guideColors.forEach { (hex, label) ->
                val sel = guide.colorArgb == hex
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(if (sel) 2.5.dp else 1.dp, if (sel) Color.White else Color.Transparent, CircleShape)
                        .clickable { viewModel.updateCharacterGuide { it.copy(colorArgb = hex) } }
                        .testTag("guide_color_${label.lowercase()}")
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // 2. AUTO-DETECT EYES GUIDE
        SectionHeader("2. Eyes Outline (Auto-Fit)")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(
                onClick = { viewModel.autoFitEyesToFace() },
                modifier = Modifier.weight(1f).testTag("auto_fit_eyes_btn")
            ) {
                Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Auto-Fit Face", maxLines = 1)
            }
            OutlinedButton(
                onClick = { viewModel.autoDetectFaceFromDrawing() },
                modifier = Modifier.weight(1f).testTag("detect_face_drawing_btn")
            ) {
                Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Detect Sketch", maxLines = 1)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EyeGuideStyle.entries.forEach { es ->
                FilterChip(
                    selected = guide.eyeStyle == es,
                    onClick = {
                        viewModel.updateCharacterGuide {
                            it.copy(enabled = true, eyeStyle = es, eyesLockedToFace = true)
                        }
                    },
                    label = { Text(es.label) },
                    modifier = Modifier.testTag("eye_style_${es.name.lowercase()}")
                )
            }
        }

        if (guide.eyeStyle != EyeGuideStyle.NONE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Keep Eyes Locked to Face", style = MaterialTheme.typography.bodySmall)
                Switch(
                    checked = guide.eyesLockedToFace,
                    onCheckedChange = { locked ->
                        viewModel.updateCharacterGuide {
                            if (locked) {
                                it.copy(eyesLockedToFace = true)
                            } else {
                                it.copy(
                                    eyesLockedToFace = false,
                                    eyeCenterX = it.centerX,
                                    eyeCenterY = it.centerY,
                                    eyeBaseScale = it.scale,
                                    eyeBaseRotDeg = it.rotationDeg
                                )
                            }
                        }
                    }
                )
            }
            StudioSlider("Eye Size", guide.eyeScale, 0.55f..1.65f, "${(guide.eyeScale * 100).toInt()}%", { v ->
                viewModel.updateCharacterGuide { it.copy(eyeScale = v) }
            })
            StudioSlider("Eye Spacing", guide.eyeSpacing, 0.7f..1.45f, "${(guide.eyeSpacing * 100).toInt()}%", { v ->
                viewModel.updateCharacterGuide { it.copy(eyeSpacing = v) }
            })
            StudioSlider("Eye Height", guide.eyeOffsetY, -0.30f..0.35f, "${(guide.eyeOffsetY * 100).toInt()}", { v ->
                viewModel.updateCharacterGuide { it.copy(eyeOffsetY = v) }
            })
            StudioSlider("Eye Tilt", guide.eyeTiltDeg, -22f..22f, "${guide.eyeTiltDeg.toInt()}°", { v ->
                viewModel.updateCharacterGuide { it.copy(eyeTiltDeg = v) }
            })
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // 3. HAIR OUTLINE GUIDE
        SectionHeader("3. Hair Outline")
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HairGuideStyle.entries.forEach { hs ->
                FilterChip(
                    selected = guide.hairStyle == hs,
                    onClick = { viewModel.updateCharacterGuide { it.copy(enabled = true, hairStyle = hs) } },
                    label = { Text(hs.label) },
                    modifier = Modifier.testTag("hair_style_${hs.name.lowercase()}")
                )
            }
        }
        if (guide.hairStyle != HairGuideStyle.NONE) {
            StudioSlider("Hair Volume / Size", guide.hairScale, 0.75f..1.35f, "${(guide.hairScale * 100).toInt()}%", { v ->
                viewModel.updateCharacterGuide { it.copy(hairScale = v) }
            })
            StudioSlider("Hair Height", guide.hairOffsetY, -0.25f..0.25f, "${(guide.hairOffsetY * 100).toInt()}", { v ->
                viewModel.updateCharacterGuide { it.copy(hairOffsetY = v) }
            })
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    viewModel.updateCharacterGuide {
                        CharacterGuideConfig(
                            enabled = true,
                            faceStyle = it.faceStyle,
                            eyeStyle = it.eyeStyle,
                            hairStyle = it.hairStyle,
                            colorArgb = it.colorArgb
                        )
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.RestartAlt, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reset")
            }
            Button(
                onClick = { viewModel.stampCharacterGuideToLayer() },
                enabled = guide.enabled,
                modifier = Modifier.weight(1f).testTag("stamp_character_guide_btn")
            ) {
                Text("Stamp to Layer", maxLines = 1, fontWeight = FontWeight.Medium)
            }
        }
        Text(
            "Tip: Keep it as a blue guide while sketching on top — it won't appear in exports unless you stamp it to a layer.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
