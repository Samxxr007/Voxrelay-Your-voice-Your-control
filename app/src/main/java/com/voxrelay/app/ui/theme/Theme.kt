package com.voxrelay.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.voxrelay.app.data.preferences.ThemeMode

@Immutable
data class VoxRelayColors(
    val background: Color,
    val secondaryBackground: Color,
    val surface: Color,
    val elevatedSurface: Color,
    val accent: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    val error: Color,
    val warning: Color,
    val isDark: Boolean
)

private val DarkVoxColors = VoxRelayColors(
    background = DarkPrimaryBackground,
    secondaryBackground = DarkSecondaryBackground,
    surface = DarkSurface,
    elevatedSurface = DarkElevatedSurface,
    accent = DarkAccent,
    onAccent = DarkOnAccent,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    border = DarkBorder,
    error = DarkError,
    warning = DarkWarning,
    isDark = true
)

private val LightVoxColors = VoxRelayColors(
    background = LightBackground,
    secondaryBackground = LightSecondaryBackground,
    surface = LightSurface,
    elevatedSurface = LightElevatedSurface,
    accent = LightAccent,
    onAccent = LightOnAccent,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    border = LightBorder,
    error = LightError,
    warning = LightWarning,
    isDark = false
)

val LocalVoxRelayColors = staticCompositionLocalOf { DarkVoxColors }

private val DarkMaterialScheme = darkColorScheme(
    primary = DarkAccent,
    onPrimary = DarkOnAccent,
    background = DarkPrimaryBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkElevatedSurface,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    error = DarkError,
    onError = DarkOnAccent
)

private val LightMaterialScheme = lightColorScheme(
    primary = LightAccent,
    onPrimary = LightOnAccent,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightElevatedSurface,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    error = LightError,
    onError = LightOnAccent
)

@Composable
fun VoxRelayTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val voxColors = if (useDark) DarkVoxColors else LightVoxColors
    val materialScheme = if (useDark) DarkMaterialScheme else LightMaterialScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !useDark
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    CompositionLocalProvider(LocalVoxRelayColors provides voxColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = VoxRelayTypography,
            shapes = VoxRelayShapes,
            content = content
        )
    }
}

object VoxTheme {
    val colors: VoxRelayColors
        @Composable
        get() = LocalVoxRelayColors.current
}
