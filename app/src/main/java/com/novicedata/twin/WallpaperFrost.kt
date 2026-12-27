package com.novicedata.twin

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal object WallpaperFrost {
    // Galaxy Recents vs Home, 1248 px across. Exposed paper was 185 vs 234.
    // Fitting the visible margins after aligning the crops gave sigma ~75 px.
    const val BRIGHTNESS = .8f
    private const val SIGMA = 75f / 1248f
    const val MAX_SIDE = 256

    // For three box passes the total variance on each axis is r * (r + 1).
    // Only the visible part of a wide system picture sets the blur scale.
    fun radius(width: Int, height: Int, aspect: Float): Int {
        val shortSide = if (aspect > 0f && aspect.isFinite()) {
            minOf(width.toFloat(), height * aspect, height.toFloat(), width / aspect)
        } else minOf(width, height).toFloat()
        val sigma = shortSide * SIGMA
        return (sqrt(sigma * sigma + .25f) - .5f).roundToInt().coerceAtLeast(1)
    }

    fun dim(pixels: IntArray) {
        fun channel(value: Int) = ((value and 255) * BRIGHTNESS).roundToInt()
        for (i in pixels.indices) {
            val p = pixels[i]
            pixels[i] = (p and 0xff000000.toInt()) or (channel(p ushr 16) shl 16) or
                (channel(p ushr 8) shl 8) or channel(p)
        }
    }

    /** Always derived from the sharp copy, off the UI thread. No window-sized blur target. */
    fun bake(source: Bitmap, aspect: Float = 0f): Bitmap =
        FrostBlur.filtered(source, MAX_SIDE) { pixels, w, h ->
            FrostBlur.boxBlur(pixels, w, h, radius(w, h, aspect), 3)
            dim(pixels)
        }

    fun liveRadius(hasField: Boolean, fallback: Float): Float = if (hasField) 0f else fallback

    private const val KEY = "blurWallpaperCopy"

    fun load(context: Context) {
        SystemWallpaperCache.selectBlur(context.getSharedPreferences(SettingKeys.PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY, false))
    }

    fun select(context: Context, blurred: Boolean) {
        context.getSharedPreferences(SettingKeys.PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, blurred).apply()
        SystemWallpaperCache.selectBlur(blurred)
    }
}

/** The existing wallpaper layer records just this image. Glass can sample it without
 * replaying the pager, blurring icons or filtering a previous surface's output. */
internal class WallpaperField(val image: ImageBitmap, val layer: LayerBackdrop, val onHome: Boolean, val dim: ColorFilter?)

internal val LocalWallpaperField = compositionLocalOf<WallpaperField?> { null }

@Composable
internal fun rememberWallpaperField(dimInDarkMode: Boolean): WallpaperField? {
    val key = wallpaperCopyKeyFor(LocalConfiguration.current)
    val bitmap = SystemWallpaperCache.frostFor(key) ?: return null
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    // Home already applies this optional user setting above its pager wallpaper.
    // Glass and the full-screen overlays are outside that dim, so match it in their image draw.
    val dim = remember(dimInDarkMode) {
        if (dimInDarkMode) ColorFilter.tint(Color.Black.copy(alpha = .3f), BlendMode.SrcAtop) else null
    }
    val layer = rememberLayerBackdrop(onDraw = {
        TwinRecCounters.noteWallpaper()
        drawLauncherBackground(image, horizontalFraction = WallpaperPlacement.fraction, colorFilter = dim)
    })
    val onHome = SystemWallpaperCache.blurred
    return remember(image, layer, onHome, dim) { WallpaperField(image, layer, onHome, dim) }
}

/** A single copy also obscures the Home icons behind an open folder or sheet. */
@Composable
internal fun WallpaperFieldImage(image: ImageBitmap, modifier: Modifier = Modifier, colorFilter: ColorFilter? = null,
    opacity: () -> Float = { 1f }) {
    Canvas(modifier.fillMaxSize().graphicsLayer {
        compositingStrategy = CompositingStrategy.ModulateAlpha
        alpha = opacity().coerceIn(0f, 1f)
    }) {
        drawLauncherBackground(image, horizontalFraction = WallpaperPlacement.fraction, colorFilter = colorFilter)
    }
}

/** A live blur is only needed when Android draws the wallpaper behind the window
 * and Twin has no copy. A requested preference alone is insufficient. */
@Composable
internal fun wallpaperBlurDp(fallback: Float): Float =
    WallpaperFrost.liveRadius(LocalWallpaperField.current != null, fallback)
