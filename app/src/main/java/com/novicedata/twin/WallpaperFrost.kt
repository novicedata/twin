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
    // The paired iPhone wallpaper and recording fit σ ≈ 48 px at 750 px wide
    // and a luma multiplier near .93 (see tasks/twin-folder-blur.md).
    private const val BRIGHTNESS = .93f
    private const val SIGMA = 48f / 750f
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

    // Android RenderEffect converts radius to sigma as radius / sqrt(3) + 0.5.
    // Convert after downsampling so the half-pixel offset is in the layer's own units.
    // This is the extra blur on the visible scene, including icons. At 750 px
    // the wallpaper goes from σ ≈ 48 to √(48² + 17²) ≈ 51 px. Keep the older
    // field strength for a solid or clear folder over a sharp wallpaper.
    private const val FOLDER_SIGMA = 17f / 750f
    fun sceneRadiusPx(
        shortSidePx: Float,
        strength: Float = 1f,
        glass: Boolean = true,
        blurredHome: Boolean = false,
    ): Float {
        val sigma = if (glass || blurredHome) FOLDER_SIGMA else .05f
        return ((shortSidePx * sigma * strength - .5f) * 1.73205f).coerceAtLeast(0f)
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

/** Search results use the original layer. The folder, capsule and rail sample
 * the wallpaper that is visible on Home. */
internal class WallpaperField(
    val image: ImageBitmap,
    val originalLayer: LayerBackdrop,
    val layer: LayerBackdrop,
    val onHome: Boolean,
    val dim: ColorFilter?,
) {
    val selectedLayer: LayerBackdrop get() = if (onHome) layer else originalLayer

    // Sharp wallpaper is already in the Home recording. In blur mode only the
    // foreground and the user's dim are recorded, so restore the same baked image.
    val folderUnderlay: ImageBitmap? get() = if (onHome) image else null
}

internal val LocalWallpaperField = compositionLocalOf<WallpaperField?> { null }

@Composable
internal fun rememberWallpaperField(dimInDarkMode: Boolean): WallpaperField? {
    val key = wallpaperCopyKeyFor(LocalConfiguration.current)
    val bitmap = SystemWallpaperCache.frostFor(key) ?: return null
    val sharp = SystemWallpaperCache.originalFor(key) ?: return null
    val original = remember(sharp) { sharp.asImageBitmap() }
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    // Home already applies this optional user setting above its pager wallpaper.
    // Glass and the full-screen overlays are outside that dim, so match it in their image draw.
    val dim = remember(dimInDarkMode) {
        if (dimInDarkMode) ColorFilter.tint(Color.Black.copy(alpha = .3f), BlendMode.SrcAtop) else null
    }
    val originalLayer = rememberLayerBackdrop(onDraw = {
        drawLauncherBackground(original, horizontalFraction = WallpaperPlacement.fraction, colorFilter = dim)
    })
    val layer = rememberLayerBackdrop(onDraw = {
        TwinRecCounters.noteWallpaper()
        drawLauncherBackground(image, horizontalFraction = WallpaperPlacement.fraction, colorFilter = dim)
    })
    val onHome = SystemWallpaperCache.blurred
    return remember(original, image, originalLayer, layer, onHome, dim) {
        WallpaperField(image, originalLayer, layer, onHome, dim)
    }
}

/** Fade the finished wallpaper over Home for wallpaper-only transitions. */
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

/** Wallpaper-only glass can skip a live filter whenever the finished copy exists. */
@Composable
internal fun wallpaperBlurDp(fallback: Float): Float =
    WallpaperFrost.liveRadius(LocalWallpaperField.current != null, fallback)
