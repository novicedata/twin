package com.novicedata.twin

import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

internal data class DuoPalette(val ink: Color, val glass: Color)
internal val LightDuoPalette = DuoPalette(ink = Color(36, 58, 70), glass = Color(232, 239, 242))
internal val LocalDuoPalette = staticCompositionLocalOf { LightDuoPalette }

/** The dock and folder tiles use a neutral glass tint with the luminosity blend. */
internal val DockGlassTint = Color(153, 153, 153)

/** The existing light Home scheme. Sheets still use TwinSheetColors. */
internal val HomeColors = lightColorScheme(
    primary = Color(48, 89, 109), onPrimary = Color.White,
    surface = Color(244, 247, 248), onSurface = LightDuoPalette.ink,
    secondary = Color(132, 119, 95),
    secondaryContainer = Color(220, 232, 237), onSecondaryContainer = LightDuoPalette.ink,
)
