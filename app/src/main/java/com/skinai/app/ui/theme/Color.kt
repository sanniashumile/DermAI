package com.skinai.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * DermAI v2 palette: calm and clinical. Ink and paper carry the layout, one teal accent marks
 * actions, and green / amber / orange / red appear only where urgency is being communicated.
 */

// Core (light)
val Ink = Color(0xFF12282D)
val Paper = Color(0xFFEEF2F1)
val Line = Color(0xFFD5DEDC)
val Muted = Color(0xFF4A5D61)
val Teal = Color(0xFF1F6B62)
val TealTint = Color(0xFFDCEBE7)
val OnTealTint = Color(0xFF1F4F49)

// Core (dark)
val InkDark = Color(0xFF0E1A1D)
val SurfaceDark = Color(0xFF16262A)
val SurfaceDark2 = Color(0xFF1E3236)
val TextDark = Color(0xFFE7EFED)
val MutedDark = Color(0xFFA9BCB8)
val LineDark = Color(0xFF2C4448)
val TealLight = Color(0xFF7CC4B7)

/** The six Fitzpatrick skin tones, I to VI: the app's signature, used in the logo and skin-tone card. */
val SkinScale = listOf(
    Color(0xFFF2D7C4), Color(0xFFE3B994), Color(0xFFC99470),
    Color(0xFF9C6744), Color(0xFF6E452C), Color(0xFF43291B)
)

/** Tinted surfaces with the text colour that reads on them. */
@Immutable
data class Tint(val container: Color, val content: Color)

@Immutable
data class DermColors(
    val teal: Tint,
    val pink: Tint,      // skin conditions
    val sand: Tint,      // skin care
    val green: Tint,     // low concern, stable, "your own doctor"
    val amber: Tint,     // monitor, due soon, demo labels
    val orange: Tint,    // see a doctor soon
    val red: Tint,       // urgent, warning signs
    val muted: Color,
    val line: Color,
    val hero: Color = Ink   // dark card behind the main scan button and the intro art
)

val LightDermColors = DermColors(
    teal = Tint(TealTint, OnTealTint),
    pink = Tint(Color(0xFFFBE4E6), Color(0xFF8E2F3B)),
    sand = Tint(Color(0xFFF6EBD8), Color(0xFF6E4800)),
    green = Tint(Color(0xFFE1F1E7), Color(0xFF1D5A37)),
    amber = Tint(Color(0xFFFBF1D9), Color(0xFF5C4000)),
    orange = Tint(Color(0xFFFBE9DC), Color(0xFF8A3B12)),
    red = Tint(Color(0xFFF7DDE0), Color(0xFF8E1D2C)),
    muted = Muted,
    line = Line
)

val DarkDermColors = DermColors(
    teal = Tint(Color(0xFF1F3A38), Color(0xFFBFE3DC)),
    pink = Tint(Color(0xFF3D2529), Color(0xFFF2C2C8)),
    sand = Tint(Color(0xFF3A3020), Color(0xFFEBD3A8)),
    green = Tint(Color(0xFF1E3527), Color(0xFFB6E2C6)),
    amber = Tint(Color(0xFF3A3218), Color(0xFFF1D98E)),
    orange = Tint(Color(0xFF3D2A1C), Color(0xFFF5C3A1)),
    red = Tint(Color(0xFF3F1F24), Color(0xFFF4B8C0)),
    muted = MutedDark,
    line = LineDark
)

val LocalDermColors = staticCompositionLocalOf { LightDermColors }
