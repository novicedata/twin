package com.novicedata.twin

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.kyant.backdrop.isRenderEffectSupported

internal fun PagerState.libraryTravel() = PagerFeel.guardedEntryProgress(
    currentPage + currentPageOffsetFraction, lastHomePage = pageCount - 2)

internal fun sideDockAlpha(travel: Float): Float = 1f - travel.coerceIn(0f, 1f)

// Ignore the initial sliver as before. Observe the discrete step so continuous
// pager motion does not invalidate the same replay on every frame.
internal fun libraryBlurStep(travel: Float): Int =
    if (travel < .08f) -1 else (travel * 5f).roundToInt().coerceIn(0, 3)

/**
 * Soften only the outgoing Home pane without changing placement,
 * hit testing or gesture owners. HomeBackground handles wallpaper separately.
 * Record once at the original measure, then filter a quarter-size replay. No
 * readback, animated kernel, or full-window render target.
 */
@Composable
internal fun Modifier.libraryDefocus(pager: PagerState): Modifier {
    val step by remember(pager) { derivedStateOf { libraryBlurStep(pager.libraryTravel()) } }
    val entering by remember(pager) { derivedStateOf { step >= 0 } }
    if (!entering || !isRenderEffectSupported() || SafeMode.active) return this
    val source = rememberGraphicsLayer()
    val small = rememberGraphicsLayer()
    val radius = with(LocalDensity.current) { 9.dp.toPx() / 4f }
    val steps = remember(radius) {
        List(4) { i ->
            val r = radius * (i + 1) / 4f
            BlurEffect(r, r, TileMode.Decal)
        }
    }
    // Capture the pane once at this size. Replaying a step while the pager
    // moves must not record the grid or rebuild the small layer each frame.
    return drawWithCache {
        val quarter = IntSize((size.width.toInt() + 3) / 4, (size.height.toInt() + 3) / 4)
        var recorded = false
        onDrawWithContent {
            val index = step
            if (index < 0 || size.minDimension < 1f) {
                drawContent()
                return@onDrawWithContent
            }
            if (!recorded) {
                source.record { this@onDrawWithContent.drawContent() }
                small.record(this, layoutDirection, quarter) {
                    scale(.25f, pivot = Offset.Zero) { drawLayer(source) }
                }
                recorded = true
            }
            small.renderEffect = steps[index]
            scale(4f, pivot = Offset.Zero) { drawLayer(small) }
        }
    }
}
