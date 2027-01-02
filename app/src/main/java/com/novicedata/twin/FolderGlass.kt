package com.novicedata.twin

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.isRenderEffectSupported

/** Fits to the 750 px wide iPhone clips. See tasks/twin-folder-glass.md.
 * Keep both lenses independent of the rail and the Library box controls. */
internal object FolderGlass {
    // The undimmed, filtered source maps to Y' ≈ .72 Y + 37 in the card
    // and .73 Y + 9 outside. Apply each wash directly to that source.
    val PANEL_TINT = Color(0xFF858585)
    val FIELD_TINT = Color(0xFF222222).copy(alpha = .27f)
    const val PANEL_SATURATION = 1.10f
    const val PANEL_BAND_DP = 20f
    const val PANEL_STRENGTH_DP = 60f
    const val FALLBACK_BLUR_DP = 14f
    val panelShape = SuperellipsePanelShape(TILE_ICON_EXPONENT, 38.dp)
    val lensShape = SuperellipsePanelGlassShape(TILE_ICON_EXPONENT, 38.dp)

    // The tile leaves more of the background contrast intact, Y' ≈ .85 Y + 27.
    val ICON_TINT = Color(0xFFB4B4B4).copy(alpha = .15f)
    const val ICON_SATURATION = 1.12f
    const val ICON_BAND_FRACTION = .20f
    const val ICON_STRENGTH_FRACTION = .36f
}

/** Shared with the Lab preview. On Home this entire modifier, trim included,
 * is only attached to the one-shot recorder at the card's final bounds. */
@Composable
internal fun folderPanelGlass(ground: Backdrop, filtered: Boolean, tintAlpha: Float): Modifier =
    Modifier.twinGlassTrim(FolderGlass.panelShape, panel = true)
        .drawBackdrop(ground, shape = { FolderGlass.lensShape },
            effects = {
                twinGlassEffects(if (filtered) 0f else FolderGlass.FALLBACK_BLUR_DP,
                    FolderGlass.PANEL_BAND_DP, FolderGlass.PANEL_STRENGTH_DP,
                    TILE_ICON_EXPONENT, FolderGlass.PANEL_SATURATION)
            },
            highlight = null, shadow = null,
            onDrawSurface = { drawRect(FolderGlass.PANEL_TINT.copy(alpha = tintAlpha)) })

@Composable
internal fun folderIconGlass(backdrop: Backdrop?, side: Float, tint: Color?): Modifier {
    val shape = remember(side) { SuperellipsePanelGlassShape(TILE_ICON_EXPONENT, (side * TILE_ICON_TANGENT_FRACTION).dp) }
    val surface = if (backdrop != null && isRenderEffectSupported()) {
        Modifier.drawBackdrop(backdrop, shape = { shape },
            effects = {
                twinGlassLens(side * FolderGlass.ICON_BAND_FRACTION, side * FolderGlass.ICON_STRENGTH_FRACTION,
                    TILE_ICON_EXPONENT, FolderGlass.ICON_SATURATION)
            },
            highlight = null, shadow = null,
            onDrawSurface = {
                if (tint != null) drawRect(tint.copy(alpha = .78f))
                drawRect(FolderGlass.ICON_TINT)
            })
    } else Modifier.background(tint?.copy(alpha = .78f) ?: FolderGlass.ICON_TINT)

    // The tile's parent clips the stroke to its inside half. At 120 px the
    // groove is one pixel, the main highlights two, the soft falloff 10–12.
    // Two cached brushes replace the generic highlight and the rail trim.
    return Modifier.drawWithCache {
        val outline = TileIconShape.createOutline(size, layoutDirection, this)
        val edge = Stroke(width = size.minDimension / 60f)
        val groove = Brush.verticalGradient(
            0f to Color.Transparent, .23f to Color.Black.copy(alpha = .46f),
            .77f to Color.Black.copy(alpha = .46f), 1f to Color.Transparent)
        val light = Brush.verticalGradient(
            0f to Color.White.copy(alpha = .31f), .012f to Color.White.copy(alpha = .23f),
            .022f to Color.White.copy(alpha = .05f), .10f to Color.Transparent,
            .90f to Color.Transparent, .978f to Color.White.copy(alpha = .035f),
            .988f to Color.White.copy(alpha = .15f), 1f to Color.White.copy(alpha = .22f))
        onDrawWithContent {
            drawContent()
            drawOutline(outline, groove, style = edge)
            drawOutline(outline, light, blendMode = BlendMode.Plus)
        }
    }.then(surface)
}
