package com.example.model

import androidx.compose.runtime.Immutable

@Immutable
data class BrushPreset(
    val id: String,
    val name: String,
    val category: BrushCategory,
    val engineType: BrushEngineType,
    val sizePx: Float = 14f,
    val minSizePx: Float = 1f,
    val maxSizePx: Float = 180f,
    val opacity: Float = 1f,
    val flow: Float = 1f,
    val hardness: Float = 0.85f,
    val spacing: Float = 0.12f,
    val stabilization: Float = 0.35f,
    val pressureSize: Boolean = true,
    val pressureOpacity: Boolean = false,
    val pressureResponse: Float = 1.0f,
    val startTaper: Float = 0.25f,
    val endTaper: Float = 0.35f,
    val softness: Float = 0.15f,
    val grainIntensity: Float = 0.0f,
    val textureStrength: Float = 0.0f,
    val scatter: Float = 0.0f,
    val angleDeg: Float = 0f,
    val followStrokeAngle: Boolean = false,
    val hairStrandDensity: Int = 5,
    val strandSpacing: Float = 0.35f,
    val hatchAngleDeg: Float = 45f,
    val blendMode: BlendModeType = BlendModeType.NORMAL,
    val isFavorite: Boolean = false,
    val isCustom: Boolean = false,
    val isImported: Boolean = false,
    val tipImagePath: String? = null,
    val textureImagePath: String? = null,
    val defaultTool: ToolType = ToolType.BRUSH,
    val description: String = ""
)
