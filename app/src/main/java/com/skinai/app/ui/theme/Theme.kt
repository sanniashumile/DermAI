package com.skinai.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

private fun lightScheme(p: PaletteSet) = lightColorScheme(
    primary = p.ink,                 // main buttons are dark with white text
    onPrimary = Color.White,
    secondary = p.accent,            // links, selected states, icons
    onSecondary = Color.White,
    secondaryContainer = p.tint,     // tinted secondary buttons
    onSecondaryContainer = p.onTint,
    background = p.background,
    onBackground = p.text,
    surface = p.surface,
    onSurface = p.text,
    surfaceVariant = p.surfaceVariant,
    onSurfaceVariant = p.muted,
    outline = p.line,
    error = Color(0xFFB3263A)
)

private fun darkScheme(p: PaletteSet) = darkColorScheme(
    primary = p.accent,
    onPrimary = p.ink,
    secondary = p.accent,
    onSecondary = p.ink,
    secondaryContainer = p.tint,
    onSecondaryContainer = p.onTint,
    background = p.background,
    onBackground = p.text,
    surface = p.surface,
    onSurface = p.text,
    surfaceVariant = p.surfaceVariant,
    onSurfaceVariant = p.muted,
    outline = p.line,
    error = Color(0xFFF4B8C0)
)

enum class AppThemeMode { LIGHT, DARK, SYSTEM }

@Composable
fun SkinAITheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    palette: AppPalette = AppPalette.TEAL,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val set = if (darkTheme) palette.dark else palette.light
    // Urgency and category tints stay fixed; the theme changes the main tint, lines, muted text and hero
    val derm = (if (darkTheme) DarkDermColors else LightDermColors).copy(
        teal = Tint(set.tint, set.onTint), muted = set.muted, line = set.line, hero = set.hero
    )
    CompositionLocalProvider(LocalDermColors provides derm) {
        MaterialTheme(
            colorScheme = if (darkTheme) darkScheme(set) else lightScheme(set),
            typography = AppTypography,
            content = content
        )
    }
}

/** DermAI's extra colours (tints for categories and urgency), next to MaterialTheme.colorScheme. */
object Derm {
    val colors: DermColors
        @Composable @ReadOnlyComposable get() = LocalDermColors.current
}
