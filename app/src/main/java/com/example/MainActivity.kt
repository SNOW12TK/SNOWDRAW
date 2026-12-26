package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.StudioRoute
import com.example.ui.screens.BrushStudioScreen
import com.example.ui.screens.ExportStudioScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NewProjectDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TutorialLabScreen
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.theme.KomaStudioTheme
import com.example.viewmodel.StudioViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: StudioViewModel = viewModel()
            val ui by vm.ui.collectAsStateWithLifecycle()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val projects by vm.projectList.collectAsStateWithLifecycle()
            val allBrushes by vm.allBrushes.collectAsStateWithLifecycle()
            val importedFonts by vm.importedFonts.collectAsStateWithLifecycle()
            val allPalettes by vm.allPalettes.collectAsStateWithLifecycle()
            val recentBrushes by vm.recentBrushIds.collectAsStateWithLifecycle()

            LaunchedEffect(ui.toastMessage, ui.lastError) {
                val msg = ui.lastError ?: ui.toastMessage
                if (msg != null) {
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                    vm.clearToast()
                }
            }

            KomaStudioTheme(
                darkTheme = settings.darkTheme,
                accentTheme = settings.accentTheme
            ) {
                when (ui.route) {
                    StudioRoute.HOME -> HomeScreen(ui = ui, projects = projects, viewModel = vm)
                    StudioRoute.WORKSPACE -> WorkspaceScreen(
                        ui = ui,
                        settings = settings,
                        allBrushes = allBrushes,
                        importedFonts = importedFonts,
                        allPalettes = allPalettes,
                        viewModel = vm
                    )
                    StudioRoute.BRUSH_STUDIO -> BrushStudioScreen(
                        allBrushes = allBrushes,
                        activeBrushId = ui.activeBrushId,
                        recentIds = recentBrushes,
                        hasActiveProject = ui.project != null,
                        viewModel = vm
                    )
                    StudioRoute.EXPORT_STUDIO -> ExportStudioScreen(ui = ui, viewModel = vm)
                    StudioRoute.TUTORIAL_LAB -> TutorialLabScreen(ui = ui, viewModel = vm)
                    StudioRoute.SETTINGS -> SettingsScreen(
                        settings = settings,
                        storageStats = ui.storageStats,
                        hasActiveProject = ui.project != null,
                        viewModel = vm
                    )
                }

                if (ui.showNewProjectDialog) {
                    NewProjectDialog(
                        settings = settings,
                        onDismiss = { vm.showNewProjectDialog(false) },
                        onCreate = { name, cat, w, h, dpi, bg, dir, tmpl ->
                            vm.createProject(
                                name = name,
                                category = cat,
                                widthPx = w,
                                heightPx = h,
                                dpi = dpi,
                                bgMode = bg,
                                readingDirection = dir,
                                template = tmpl
                            )
                        }
                    )
                }
            }
        }
    }
}
