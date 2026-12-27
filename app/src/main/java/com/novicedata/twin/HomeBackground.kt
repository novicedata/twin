package com.novicedata.twin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/** Glass samples the cached wallpaper layer where available. Without a copy
 * the pager supplies foreground content for the live fallback. */
internal class HomeBackdrops(
    val wallpaper: LayerBackdrop,
    val pager: LayerBackdrop,
    val home: Backdrop
)

// The caller suppresses Today View's fade on expanded layouts. Library travel
// still applies there, with the same landing guard as the dock and Home pane.
internal fun wallpaperFrostAlpha(position: Float, lastHomePage: Int, todayAlpha: Float): Float =
    if (position > lastHomePage) PagerFeel.guardedEntryProgress(position, lastHomePage)
    else todayAlpha

// Home's background, cut out of LauncherScreen's one large composition (section split S2): the kept copy of
// Android's wallpaper (or the window showing through), its dim, and a removed icon's copy playing out. It makes
// the backdrops the rest of Home samples and hands them back; what it draws and when is unchanged.
@Composable
internal fun HomeBackground(
    copyInHand: Boolean,
    showsWallpaper: Boolean,
    nativePager: PagerState,
    dim: Float,
    removedIcons: RemovedIcons,
    /** Caller fade for Today View. Null on a runtime without render effects. */
    todayBlurAlpha: (() -> Float)? = null
): HomeBackdrops {
    // Android's wallpaper is the background: drawn from Twin's kept copy of it, or showing through the
    // window itself. A see-through window with nothing behind it shows every earlier frame (#12, #35), so
    // the worst case is a plain surface, never a smear. Only the original drifts, and the system is what
    // moves it (DYN-11: Reduce Motion leaves it still); the copy is a picture with no spare width to slide,
    // so it stays where it is.
    val backgroundMoves = !LocalReduceMotion.current
    // The layer's recording can differ from the visible wallpaper. Glass always
    // samples the finished frost, even on a sharp Home or halfway through a swipe.
    val field = LocalWallpaperField.current
    val wallpaperBackdrop = field?.layer ?: rememberLayerBackdrop(onDraw = TwinRecWallpaperOnDraw)
    val pagerBackdrop = rememberLayerBackdrop(onDraw = TwinRecPagerOnDraw)
    val homeBackdrop = field?.layer ?: rememberCombinedBackdrop(wallpaperBackdrop, pagerBackdrop)
    // Keeps the copy of Android's wallpaper (SystemWallpaperCopy.kt) current, so the layer above can hold the
    // wallpaper itself and not only the pages over it. Draws nothing.
    SystemWallpaperCopyKeeper()
    if (copyInHand || !showsWallpaper) {
        Box(Modifier.layerBackdrop(wallpaperBackdrop)) {
            DuneWallpaper(Modifier.foldMotionWallpaper())
            if (field != null && !field.onHome && todayBlurAlpha != null) {
                val frostAlpha = remember(nativePager, todayBlurAlpha) {
                    {
                        wallpaperFrostAlpha(
                            nativePager.currentPage + nativePager.currentPageOffsetFraction,
                            nativePager.pageCount - 2,
                            todayBlurAlpha()
                        )
                    }
                }
                val shown by remember(frostAlpha) { derivedStateOf { frostAlpha() > 0f } }
                if (shown) WallpaperFieldImage(field.image, Modifier.foldMotionWallpaper(), opacity = frostAlpha)
            }
        }
    } else if (backgroundMoves) SystemWallpaperParallax(nativePager)
    if (dim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
    // Behind the grid: a removed icon's copy plays out in the cell that was just emptied.
    RemovedIconsHost(removedIcons)
    return HomeBackdrops(wallpaperBackdrop, pagerBackdrop, homeBackdrop)
}
