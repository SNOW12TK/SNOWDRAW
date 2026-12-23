package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AccentTheme
import com.example.model.AppSettings
import com.example.model.CanvasBgMode
import com.example.model.ToolbarSide
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore by preferencesDataStore(name = "koma_studio_settings")

class SettingsStore(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val ACCENT = stringPreferencesKey("accent_theme")
        val UI_SCALE = floatPreferencesKey("ui_scale")
        val DEFAULT_W = intPreferencesKey("default_width_px")
        val DEFAULT_H = intPreferencesKey("default_height_px")
        val DEFAULT_DPI = intPreferencesKey("default_dpi")
        val DEFAULT_BG = stringPreferencesKey("default_bg")
        val DEFAULT_BRUSH = stringPreferencesKey("default_brush")
        val REMEMBER_SIZE = booleanPreferencesKey("remember_brush_size")
        val PRESSURE = floatPreferencesKey("pressure_sensitivity")
        val STABILIZATION = floatPreferencesKey("global_stabilization")
        val AUTOSAVE = booleanPreferencesKey("autosave_enabled")
        val AUTOSAVE_SEC = intPreferencesKey("autosave_interval_sec")
        val HISTORY_LIMIT = intPreferencesKey("history_limit")
        val TOOLBAR_SIDE = stringPreferencesKey("toolbar_side")
        val TWO_FINGER_UNDO = booleanPreferencesKey("two_finger_undo")
        val THREE_FINGER_REDO = booleanPreferencesKey("three_finger_redo")
        val LONG_PRESS_PICK = booleanPreferencesKey("long_press_pick")
        val FINGER_DRAW = booleanPreferencesKey("finger_draw")
        val SHOW_NAVIGATOR = booleanPreferencesKey("show_navigator")
    }

    val settingsFlow: Flow<AppSettings> = context.studioDataStore.data.map { p ->
        AppSettings(
            darkTheme = p[Keys.DARK_THEME] ?: true,
            accentTheme = runCatching { AccentTheme.valueOf(p[Keys.ACCENT] ?: "INDIGO") }
                .getOrDefault(AccentTheme.INDIGO),
            uiScale = p[Keys.UI_SCALE] ?: 1.0f,
            defaultWidthPx = p[Keys.DEFAULT_W] ?: 1200,
            defaultHeightPx = p[Keys.DEFAULT_H] ?: 1600,
            defaultDpi = p[Keys.DEFAULT_DPI] ?: 300,
            defaultBgMode = runCatching { CanvasBgMode.valueOf(p[Keys.DEFAULT_BG] ?: "WHITE") }
                .getOrDefault(CanvasBgMode.WHITE),
            defaultBrushId = p[Keys.DEFAULT_BRUSH] ?: "g_pen",
            rememberBrushSize = p[Keys.REMEMBER_SIZE] ?: true,
            pressureSensitivity = p[Keys.PRESSURE] ?: 1.0f,
            globalStabilization = p[Keys.STABILIZATION] ?: 0.35f,
            autosaveEnabled = p[Keys.AUTOSAVE] ?: true,
            autosaveIntervalSec = p[Keys.AUTOSAVE_SEC] ?: 30,
            historyLimit = p[Keys.HISTORY_LIMIT] ?: 30,
            toolbarSide = runCatching { ToolbarSide.valueOf(p[Keys.TOOLBAR_SIDE] ?: "LEFT") }
                .getOrDefault(ToolbarSide.LEFT),
            twoFingerTapUndo = p[Keys.TWO_FINGER_UNDO] ?: true,
            threeFingerTapRedo = p[Keys.THREE_FINGER_REDO] ?: true,
            longPressEyedropper = p[Keys.LONG_PRESS_PICK] ?: true,
            fingerDrawingEnabled = p[Keys.FINGER_DRAW] ?: true,
            showNavigator = p[Keys.SHOW_NAVIGATOR] ?: true
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.studioDataStore.edit { p ->
            val current = AppSettings(
                darkTheme = p[Keys.DARK_THEME] ?: true,
                accentTheme = runCatching { AccentTheme.valueOf(p[Keys.ACCENT] ?: "INDIGO") }
                    .getOrDefault(AccentTheme.INDIGO),
                uiScale = p[Keys.UI_SCALE] ?: 1.0f,
                defaultWidthPx = p[Keys.DEFAULT_W] ?: 1200,
                defaultHeightPx = p[Keys.DEFAULT_H] ?: 1600,
                defaultDpi = p[Keys.DEFAULT_DPI] ?: 300,
                defaultBgMode = runCatching { CanvasBgMode.valueOf(p[Keys.DEFAULT_BG] ?: "WHITE") }
                    .getOrDefault(CanvasBgMode.WHITE),
                defaultBrushId = p[Keys.DEFAULT_BRUSH] ?: "g_pen",
                rememberBrushSize = p[Keys.REMEMBER_SIZE] ?: true,
                pressureSensitivity = p[Keys.PRESSURE] ?: 1.0f,
                globalStabilization = p[Keys.STABILIZATION] ?: 0.35f,
                autosaveEnabled = p[Keys.AUTOSAVE] ?: true,
                autosaveIntervalSec = p[Keys.AUTOSAVE_SEC] ?: 30,
                historyLimit = p[Keys.HISTORY_LIMIT] ?: 30,
                toolbarSide = runCatching { ToolbarSide.valueOf(p[Keys.TOOLBAR_SIDE] ?: "LEFT") }
                    .getOrDefault(ToolbarSide.LEFT),
                twoFingerTapUndo = p[Keys.TWO_FINGER_UNDO] ?: true,
                threeFingerTapRedo = p[Keys.THREE_FINGER_REDO] ?: true,
                longPressEyedropper = p[Keys.LONG_PRESS_PICK] ?: true,
                fingerDrawingEnabled = p[Keys.FINGER_DRAW] ?: true,
                showNavigator = p[Keys.SHOW_NAVIGATOR] ?: true
            )
            val next = transform(current)
            p[Keys.DARK_THEME] = next.darkTheme
            p[Keys.ACCENT] = next.accentTheme.name
            p[Keys.UI_SCALE] = next.uiScale
            p[Keys.DEFAULT_W] = next.defaultWidthPx
            p[Keys.DEFAULT_H] = next.defaultHeightPx
            p[Keys.DEFAULT_DPI] = next.defaultDpi
            p[Keys.DEFAULT_BG] = next.defaultBgMode.name
            p[Keys.DEFAULT_BRUSH] = next.defaultBrushId
            p[Keys.REMEMBER_SIZE] = next.rememberBrushSize
            p[Keys.PRESSURE] = next.pressureSensitivity
            p[Keys.STABILIZATION] = next.globalStabilization
            p[Keys.AUTOSAVE] = next.autosaveEnabled
            p[Keys.AUTOSAVE_SEC] = next.autosaveIntervalSec
            p[Keys.HISTORY_LIMIT] = next.historyLimit
            p[Keys.TOOLBAR_SIDE] = next.toolbarSide.name
            p[Keys.TWO_FINGER_UNDO] = next.twoFingerTapUndo
            p[Keys.THREE_FINGER_REDO] = next.threeFingerTapRedo
            p[Keys.LONG_PRESS_PICK] = next.longPressEyedropper
            p[Keys.FINGER_DRAW] = next.fingerDrawingEnabled
            p[Keys.SHOW_NAVIGATOR] = next.showNavigator
        }
    }
}
