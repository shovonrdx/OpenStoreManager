package com.openstore.manager.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.openstore.manager.domain.model.ThemeMode

@Immutable
data class SemanticColors(
    val safe: Color,
    val warning: Color,
    val danger: Color,
    val strongBorder: Color
)

val LocalSemanticColors = staticCompositionLocalOf {
    SemanticColors(
        safe = OpenStoreColors.StatusSafeDark,
        warning = OpenStoreColors.StatusWarnDark,
        danger = OpenStoreColors.StatusDangerDark,
        strongBorder = OpenStoreColors.DarkBorderStrong
    )
}

private val LightColorScheme = lightColorScheme(
    primary = OpenStoreColors.AccentYellow,
    onPrimary = OpenStoreColors.OnAccent,
    primaryContainer = OpenStoreColors.AccentYellowBright,
    onPrimaryContainer = OpenStoreColors.OnAccent,
    secondary = OpenStoreColors.LightOnBackground,
    onSecondary = OpenStoreColors.LightBackground,
    background = OpenStoreColors.LightBackground,
    onBackground = OpenStoreColors.LightOnBackground,
    surface = OpenStoreColors.LightSurface,
    onSurface = OpenStoreColors.LightOnBackground,
    surfaceVariant = OpenStoreColors.LightSurfaceVariant,
    onSurfaceVariant = OpenStoreColors.LightOnSurfaceVariant,
    outline = OpenStoreColors.LightBorder,
    outlineVariant = OpenStoreColors.LightSurfaceVariant,
    error = OpenStoreColors.StatusDangerLight,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = OpenStoreColors.AccentYellow,
    onPrimary = OpenStoreColors.OnAccent,
    primaryContainer = OpenStoreColors.AccentYellowBright,
    onPrimaryContainer = OpenStoreColors.OnAccent,
    secondary = OpenStoreColors.DarkOnBackground,
    onSecondary = OpenStoreColors.DarkBackground,
    background = OpenStoreColors.DarkBackground,
    onBackground = OpenStoreColors.DarkOnBackground,
    surface = OpenStoreColors.DarkSurface,
    onSurface = OpenStoreColors.DarkOnBackground,
    surfaceVariant = OpenStoreColors.DarkSurfaceVariant,
    onSurfaceVariant = OpenStoreColors.DarkOnSurfaceVariant,
    outline = OpenStoreColors.DarkBorder,
    outlineVariant = OpenStoreColors.DarkSurfaceVariant,
    error = OpenStoreColors.StatusDangerDark,
    onError = Color.Black
)

@Composable
fun OpenStoreTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
    val semantic = if (isDark) {
        SemanticColors(
            safe = OpenStoreColors.StatusSafeDark,
            warning = OpenStoreColors.StatusWarnDark,
            danger = OpenStoreColors.StatusDangerDark,
            strongBorder = OpenStoreColors.DarkBorderStrong
        )
    } else {
        SemanticColors(
            safe = OpenStoreColors.StatusSafeLight,
            warning = OpenStoreColors.StatusWarnLight,
            danger = OpenStoreColors.StatusDangerLight,
            strongBorder = OpenStoreColors.LightBorderStrong
        )
    }

    CompositionLocalProvider(LocalSemanticColors provides semantic) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OpenStoreTypography,
            content = content
        )
    }
}
