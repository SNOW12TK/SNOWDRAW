package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.AccentTheme

private fun accentPair(accent: AccentTheme): Pair<Color, Color> = when (accent) {
    AccentTheme.INDIGO -> AccentIndigo to AccentIndigoContainer
    AccentTheme.CYAN -> AccentCyan to AccentCyanContainer
    AccentTheme.CRIMSON -> AccentCrimson to AccentCrimsonContainer
    AccentTheme.AMBER -> AccentAmber to AccentAmberContainer
}

val StudioShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun KomaStudioTheme(
    darkTheme: Boolean = true,
    accentTheme: AccentTheme = AccentTheme.INDIGO,
    content: @Composable () -> Unit
) {
    val (accent, accentContainer) = accentPair(accentTheme)
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accentContainer,
            onPrimaryContainer = Color.White,
            secondary = AccentCyan,
            onSecondary = Color(0xFF06161B),
            secondaryContainer = StudioElevated,
            onSecondaryContainer = StudioTextPrimary,
            tertiary = AccentAmber,
            background = StudioBg,
            onBackground = StudioTextPrimary,
            surface = StudioSurface,
            onSurface = StudioTextPrimary,
            surfaceVariant = StudioPanel,
            onSurfaceVariant = StudioTextSecondary,
            surfaceContainerLowest = StudioBg,
            surfaceContainerLow = StudioSurface,
            surfaceContainer = StudioPanel,
            surfaceContainerHigh = StudioElevated,
            surfaceContainerHighest = Color(0xFF313544),
            outline = StudioBorder,
            outlineVariant = StudioBorderSubtle,
            error = StudioError,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.14f),
            onPrimaryContainer = accent,
            secondary = AccentCyan,
            onSecondary = Color.White,
            secondaryContainer = LightStudioElevated,
            onSecondaryContainer = LightStudioTextPrimary,
            tertiary = AccentAmber,
            background = LightStudioBg,
            onBackground = LightStudioTextPrimary,
            surface = LightStudioSurface,
            onSurface = LightStudioTextPrimary,
            surfaceVariant = LightStudioPanel,
            onSurfaceVariant = LightStudioTextSecondary,
            surfaceContainerLowest = LightStudioSurface,
            surfaceContainerLow = LightStudioPanel,
            surfaceContainer = LightStudioPanel,
            surfaceContainerHigh = LightStudioElevated,
            surfaceContainerHighest = Color(0xFFE0E3EC),
            outline = LightStudioBorder,
            outlineVariant = LightStudioBorder.copy(alpha = 0.6f),
            error = StudioError,
            onError = Color.White
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
