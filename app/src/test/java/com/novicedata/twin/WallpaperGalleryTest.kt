package com.novicedata.twin

import android.graphics.Bitmap
import android.graphics.Color
import java.io.File
import java.io.IOException
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WallpaperGalleryTest {
    private val context = RuntimeEnvironment.getApplication()
    private val cache = SystemWallpaperCache
    private val legacy = File(context.filesDir, "system-wallpaper-copy.jpg")

    @After fun reset() {
        cache.selectBlur(false)
        cache.changed(null)
        legacy.delete()
        for (key in WallpaperCopyKey.entries) {
            systemWallpaperCopyFile(context, key).delete()
            twinWallpaperOriginalFile(context, key).delete()
        }
    }

    private fun keep(key: WallpaperCopyKey, color: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(320, 480, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
        val file = systemWallpaperCopyFile(context, key)
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it)) }
        cache.changed(bitmap, systemWallpaperCopyToken(file), key)
        return requireNotNull(cache.frostFor(key))
    }

    @Test fun savesEachBakedBitmapAtItsOwnSizeEvenWithBlurOff() {
        val expected = mapOf(
            WallpaperCopyKey.COVER to keep(WallpaperCopyKey.COVER, Color.RED),
            WallpaperCopyKey.INNER_PORTRAIT to keep(WallpaperCopyKey.INNER_PORTRAIT, Color.GREEN),
            WallpaperCopyKey.INNER_LANDSCAPE to keep(WallpaperCopyKey.INNER_LANDSCAPE, Color.BLUE),
        )
        cache.selectBlur(false)
        val written = mutableListOf<WallpaperCopyKey>()
        val results = saveBlurredWallpapers(context) { key, bitmap ->
            assertSame(expected[key], bitmap)
            assertNotSame(cache.bitmapFor(key), bitmap)
            assertEquals(WallpaperFrost.MAX_SIDE, maxOf(bitmap.width, bitmap.height))
            written += key
        }
        assertEquals(WallpaperCopyKey.entries.toList(), written)
        assertEquals(expected.mapValues { WallpaperSave.SAVED }, results)
        assertFalse(cache.blurred)
    }

    @Test fun coldLoadSkipsAnUnattributableLegacyCopyAndContinuesAfterAWriteFailure() {
        val cover = WallpaperCopyKey.COVER
        val portrait = WallpaperCopyKey.INNER_PORTRAIT
        val landscape = WallpaperCopyKey.INNER_LANDSCAPE
        keep(cover, Color.RED)
        keep(landscape, Color.BLUE)
        systemWallpaperCopyFile(context, cover).copyTo(legacy, overwrite = true)
        cache.changed(null)
        cache.selectBlur(true)
        assertNotNull(loadSystemWallpaperCopy(context, portrait))
        val results = saveBlurredWallpapers(context) { key, bitmap ->
            assertNotEquals(portrait, key)
            assertSame(cache.bitmapFor(key), bitmap)
            if (key == cover) throw IOException()
        }
        assertEquals(WallpaperSave.FAILED, results[cover])
        assertEquals(WallpaperSave.SKIPPED, results[portrait])
        assertEquals(WallpaperSave.SAVED, results[landscape])
        assertTrue(cache.blurred)
    }

    @Test fun clearedAndSupersededPhotosAreNotExported() {
        val key = WallpaperCopyKey.INNER_LANDSCAPE
        keep(key, Color.GREEN)
        val replica = systemWallpaperCopyFile(context, key)
        twinWallpaperOriginalFile(context, key).writeBytes(byteArrayOf(1))
        assertTrue(replica.setLastModified(1000L))
        assertNull(blurredWallpaperForExport(context, key))
        clearTwinWallpaper(context, key)
        assertNull(blurredWallpaperForExport(context, key))
        assertNull(cache.frostFor(key))
    }
}
