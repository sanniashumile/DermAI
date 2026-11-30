package com.skinai.app.ui.theme

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.skinai.app.R

/**
 * Colour themes the user can pick in Me. Each one changes the main colours (buttons, background,
 * selected chips, the dark hero cards). Urgency colours (green, amber, orange, red) never change,
 * because they carry medical meaning.
 */
enum class AppPalette(val key: String, @StringRes val label: Int, val light: PaletteSet, val dark: PaletteSet) {
    TEAL(
        "teal", R.string.palette_teal,
        light = PaletteSet(
            ink = Color(0xFF12282D), background = Color(0xFFEEF2F1), surface = Color.White,
            surfaceVariant = Color(0xFFE3EAE8), accent = Color(0xFF1F6B62),
            tint = Color(0xFFDCEBE7), onTint = Color(0xFF1F4F49), line = Color(0xFFD5DEDC),
            muted = Color(0xFF4A5D61), text = Color(0xFF12282D), hero = Color(0xFF12282D)
        ),
        dark = PaletteSet(
            ink = Color(0xFF0E1A1D), background = Color(0xFF0E1A1D), surface = Color(0xFF16262A),
            surfaceVariant = Color(0xFF1E3236), accent = Color(0xFF7CC4B7),
            tint = Color(0xFF1F3A38), onTint = Color(0xFFBFE3DC), line = Color(0xFF2C4448),
            muted = Color(0xFFA9BCB8), text = Color(0xFFE7EFED), hero = Color(0xFF1E3236)
        )
    ),
    OCEAN(
        "ocean", R.string.palette_ocean,
        light = PaletteSet(
            ink = Color(0xFF14253D), background = Color(0xFFEEF2F7), surface = Color.White,
            surfaceVariant = Color(0xFFE2E8F1), accent = Color(0xFF2A5FA8),
            tint = Color(0xFFDCE6F5), onTint = Color(0xFF1E3F73), line = Color(0xFFD3DCE8),
            muted = Color(0xFF4A5868), text = Color(0xFF14253D), hero = Color(0xFF14253D)
        ),
        dark = PaletteSet(
            ink = Color(0xFF0D1522), background = Color(0xFF0D1522), surface = Color(0xFF152133),
            surfaceVariant = Color(0xFF1D2C42), accent = Color(0xFF8DB4EC),
            tint = Color(0xFF1E3150), onTint = Color(0xFFC6D9F5), line = Color(0xFF2B3D57),
            muted = Color(0xFFA6B5C9), text = Color(0xFFE6EDF6), hero = Color(0xFF1D2C42)
        )
    ),
    LAVENDER(
        "lavender", R.string.palette_lavender,
        light = PaletteSet(
            ink = Color(0xFF2A1F3D), background = Color(0xFFF2EFF7), surface = Color.White,
            surfaceVariant = Color(0xFFE8E3F0), accent = Color(0xFF6A4FA3),
            tint = Color(0xFFE8E0F5), onTint = Color(0xFF47327A), line = Color(0xFFDCD5E8),
            muted = Color(0xFF5A5068), text = Color(0xFF2A1F3D), hero = Color(0xFF2A1F3D)
        ),
        dark = PaletteSet(
            ink = Color(0xFF17121F), background = Color(0xFF17121F), surface = Color(0xFF211A2D),
            surfaceVariant = Color(0xFF2B233A), accent = Color(0xFFC0A9EC),
            tint = Color(0xFF33284A), onTint = Color(0xFFE0D3F7), line = Color(0xFF3A3050),
            muted = Color(0xFFB8ADC9), text = Color(0xFFEEE9F6), hero = Color(0xFF2B233A)
        )
    ),
    ROSE(
        "rose", R.string.palette_rose,
        light = PaletteSet(
            ink = Color(0xFF3A1E27), background = Color(0xFFF7EFF1), surface = Color.White,
            surfaceVariant = Color(0xFFF0E3E7), accent = Color(0xFFA8455F),
            tint = Color(0xFFF5DFE5), onTint = Color(0xFF7A2C41), line = Color(0xFFE8D5DB),
            muted = Color(0xFF68505A), text = Color(0xFF3A1E27), hero = Color(0xFF3A1E27)
        ),
        dark = PaletteSet(
            ink = Color(0xFF1F1216), background = Color(0xFF1F1216), surface = Color(0xFF2B1A20),
            surfaceVariant = Color(0xFF38232A), accent = Color(0xFFEFA3B6),
            tint = Color(0xFF4A2832), onTint = Color(0xFFF7D0DA), line = Color(0xFF4D3039),
            muted = Color(0xFFC9ADB6), text = Color(0xFFF6E9EC), hero = Color(0xFF38232A)
        )
    ),
    FOREST(
        "forest", R.string.palette_forest,
        light = PaletteSet(
            ink = Color(0xFF1B2A1A), background = Color(0xFFF0F3EC), surface = Color.White,
            surfaceVariant = Color(0xFFE5EBE0), accent = Color(0xFF3F7A35),
            tint = Color(0xFFE0EDDA), onTint = Color(0xFF2B5524), line = Color(0xFFD6E0D0),
            muted = Color(0xFF505E4C), text = Color(0xFF1B2A1A), hero = Color(0xFF1B2A1A)
        ),
        dark = PaletteSet(
            ink = Color(0xFF111A10), background = Color(0xFF111A10), surface = Color(0xFF19251A),
            surfaceVariant = Color(0xFF223024), accent = Color(0xFF9ACF8E),
            tint = Color(0xFF243A23), onTint = Color(0xFFCDEBC5), line = Color(0xFF2F4430),
            muted = Color(0xFFADBFA8), text = Color(0xFFE8F0E5), hero = Color(0xFF223024)
        )
    );

    companion object {
        fun fromKey(key: String?): AppPalette = entries.firstOrNull { it.key == key } ?: TEAL
    }
}

/** One theme in light or dark. hero = the dark card behind the main scan button and the intro art. */
data class PaletteSet(
    val ink: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val accent: Color,
    val tint: Color,
    val onTint: Color,
    val line: Color,
    val muted: Color,
    val text: Color,
    val hero: Color
)
