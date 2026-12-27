package com.novicedata.twin

import android.graphics.Bitmap
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WallpaperFrostTest {
    private val context = RuntimeEnvironment.getApplication()
    private val cache = SystemWallpaperCache

    @After fun reset() {
        WallpaperFrost.select(context, false)
        cache.changed(null)
    }

    @Test fun scaleFollowsTheVisibleCropAndRotation() {
        val r = WallpaperFrost.radius(165, 256, 1248f / 1933f)
        assertEquals(62.4f, sqrt(r * (r + 1f)) * 1248 / 165, 4f)
        assertEquals(r, WallpaperFrost.radius(256, 165, 1933f / 1248f))
        assertEquals(WallpaperFrost.radius(128, 256, .5f), WallpaperFrost.radius(256, 256, .5f))
    }

    @Test fun folderSceneMatchesTheWallpaperSigmaAtQuarterResolution() {
        val shortEdge = 1248f / 4
        fun sigma(strength: Float) =
            (WallpaperFrost.sceneRadiusPx(shortEdge, strength) * .57735f + .5f) * 4
        assertEquals(62.4f, sigma(1f), .01f)
        assertEquals(31.2f, sigma(.5f), .01f)
        assertEquals(0f, WallpaperFrost.sceneRadiusPx(shortEdge, 0f), 0f)
        assertEquals(0f, WallpaperFrost.sceneRadiusPx(0f), 0f)
    }

    @Test fun dimScalesRgbAndPreservesAlpha() {
        val pixels = intArrayOf(0x7fff6432, 0xffffffff.toInt(), 0)
        WallpaperFrost.dim(pixels)
        assertArrayEquals(intArrayOf(0x7fe65a2d, 0xffe6e6e6.toInt(), 0), pixels)
    }

    @Test fun theSameFrostCanBeSelectedRepeatedlyWithoutTouchingTheSource() {
        val key = WallpaperCopyKey.COVER
        val original = Bitmap.createBitmap(80, 120, Bitmap.Config.ARGB_8888)
        original.eraseColor(0xfffafafa.toInt())
        cache.changed(original, "first", key)
        val frost = requireNotNull(cache.frostFor(key))
        assertNotSame(original, frost)
        assertEquals(0xffe1e1e1.toInt(), frost.getPixel(40, 60))
        repeat(3) {
            WallpaperFrost.select(context, true)
            assertSame(frost, cache.bitmapFor(key))
            assertSame(frost, cache.copyAndGridFor(.5f)?.first)
            WallpaperFrost.select(context, false)
            assertSame(original, cache.bitmapFor(key))
            assertSame(frost, cache.frostFor(key))
        }
        assertEquals("first", cache.identityFor(key))
        assertEquals(0xfffafafa.toInt(), original.getPixel(40, 60))
        assertFalse(original.isRecycled)
    }

    @Test fun persistedChoiceAppliesToNewCopiesAndDoesNotDisableTheFallbackWhileMissing() {
        WallpaperFrost.select(context, true)
        cache.selectBlur(false)
        WallpaperFrost.load(context)
        assertTrue(cache.blurred)
        val cover = WallpaperCopyKey.COVER
        val inner = WallpaperCopyKey.INNER_PORTRAIT
        assertEquals(17f, WallpaperFrost.liveRadius(cache.frostFor(cover) != null, 17f), 0f)
        fun picture() = Bitmap.createBitmap(64, 96, Bitmap.Config.ARGB_8888)
        cache.changed(picture(), "cover", cover)
        val first = requireNotNull(cache.bitmapFor(cover))
        cache.changed(picture(), "inner", inner)
        assertNotSame(first, cache.bitmapFor(inner))
        assertSame(first, cache.bitmapFor(cover))
        val replacement = picture()
        cache.changed(replacement, "new", cover)
        assertSame(replacement, cache.originalFor(cover))
        assertNotSame(first, cache.bitmapFor(cover))
        assertSame(cache.frostFor(cover), cache.bitmapFor(cover))
        val radius = WallpaperFrost.liveRadius(cache.frostFor(cover) != null, 32f)
        assertEquals(0f, radius, 0f)
        assertFalse(panelBackdropSnapshotWanted(radius, false, false, false))
        cache.changed(null)
        assertNull(cache.frostFor(cover))
        assertNull(cache.originalFor(inner))
    }
}
