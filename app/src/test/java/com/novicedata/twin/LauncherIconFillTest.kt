package com.novicedata.twin

import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LauncherIconFillTest {
    private fun layer(drawLayer: Canvas.() -> Unit) = object : ColorDrawable() {
        override fun draw(canvas: Canvas) = canvas.drawLayer()
    }

    @Test fun `a dimmed launcher copy cannot grey the original activity icon before the glass shade`() {
        val app = RuntimeEnvironment.getApplication()
        val activity = ActivityInfo().apply {
            applicationInfo = app.applicationInfo
            icon = android.R.color.white
        }
        val tile = launcherIcon(installedIcon(app.packageManager, activity, personal = true) {
            ColorDrawable(Color.rgb(207, 207, 207))
        })
        assertEquals(Color.WHITE, tile.getPixel(144, 40))
        assertEquals(Color.WHITE, tile.getPixel(144, 144))
        assertTrue(Color.red(tile.getPixel(144, 240)) in 240..244)
    }

    @Test fun `an inherited adaptive icon keeps its layers and other profiles keep their badge`() {
        val app = RuntimeEnvironment.getApplication()
        val activity = ActivityInfo().apply {
            applicationInfo = ApplicationInfo(app.applicationInfo).apply { icon = R.mipmap.ic_launcher }
        }
        val badged = ColorDrawable(Color.GRAY)
        assertTrue(installedIcon(app.packageManager, activity, personal = true) { badged } is AdaptiveIconDrawable)
        assertSame(badged, installedIcon(app.packageManager, activity, personal = false) { badged })
        activity.applicationInfo.icon = 0
        assertSame(badged, installedIcon(app.packageManager, activity, personal = true) { badged })
    }

    @Test fun `a circle on an opaque backing covers both the sides and the squircle corners`() {
        val icon = AdaptiveIconDrawable(ColorDrawable(Color.BLACK), layer {
            drawCircle(144f, 144f, 68f, Paint().apply { color = Color.GREEN })
        })
        val tile = launcherIcon(icon)
        for ((x, y) in listOf(12 to 144, 275 to 144, 32 to 32)) {
            assertTrue("green at ($x, $y)", Color.green(tile.getPixel(x, y)) > 245)
        }
        // The lower corner should be as green as the shaded centre of its row.
        assertTrue(Color.green(tile.getPixel(144, 255)) in 237..241)
        assertEquals(tile.getPixel(144, 255), tile.getPixel(255, 255))
        assertEquals(0, Color.alpha(tile.getPixel(0, 0)))
    }

    @Test fun `the upper body keeps its original colour and the shade preserves gaps`() {
        val colour = Color.rgb(64, 128, 192)
        val tile = launcherIcon(layer {
            drawColor(colour)
            drawRect(128f, 208f, 160f, 256f, Paint().apply { blendMode = android.graphics.BlendMode.CLEAR })
        })
        assertEquals(colour, tile.getPixel(144, 40))
        assertEquals(colour, tile.getPixel(144, 144))
        assertEquals(0, Color.alpha(tile.getPixel(144, 240)))
    }

    @Test fun `enlarged blue strokes and the white between them darken gradually toward the bottom`() {
        val icon = AdaptiveIconDrawable(ColorDrawable(Color.WHITE), layer {
            val blue = Paint().apply { color = Color.BLUE }
            drawRect(72f, 72f, 216f, 104f, blue)
            for (left in listOf(72f, 128f, 184f)) drawRect(left, 72f, left + 32f, 216f, blue)
        })
        val tile = launcherIcon(icon)
        // At 2x the left stroke spans x = 0..63. Sample its centre clear of the curved glass rim.
        assertEquals(Color.BLUE, tile.getPixel(32, 120))
        assertEquals(Color.WHITE, tile.getPixel(90, 120))
        assertEquals(Color.BLUE, tile.getPixel(144, 120))
        for ((y, range) in listOf(192 to 248..251, 240 to 240..244)) {
            val level = Color.red(tile.getPixel(90, y))
            assertTrue("white level at y=$y was $level", level in range)
            assertEquals(Color.rgb(level, level, level), tile.getPixel(90, y))
            assertEquals(Color.rgb(0, 0, level), tile.getPixel(32, y))
            assertEquals(Color.rgb(0, 0, level), tile.getPixel(144, y))
        }
    }

    @Test fun `a flattened solid frame and a transparent frame give the same centred fit`() {
        for (frame in listOf(Color.WHITE, Color.TRANSPARENT)) {
            val tile = launcherIcon(layer {
                drawColor(frame)
                drawRect(84f, 84f, 204f, 204f, Paint().apply { color = Color.RED })
            })
            assertEquals(Color.RED, tile.getPixel(16, 144))
            assertEquals(Color.RED, tile.getPixel(270, 144))
        }
    }

    @Test fun `an empty foreground falls back to the artwork and zoom adjusts its automatic fill`() {
        val icon = AdaptiveIconDrawable(layer {
            drawColor(Color.WHITE)
            drawRect(72f, 72f, 216f, 216f, Paint().apply { color = Color.BLUE })
        }, ColorDrawable(Color.TRANSPARENT))
        val tile = launcherIcon(icon, .75f)
        assertEquals(Color.WHITE, tile.getPixel(16, 144))
        assertEquals(Color.BLUE, tile.getPixel(48, 144))
        assertEquals(Color.BLUE, tile.getPixel(240, 144))
        assertEquals(Color.WHITE, tile.getPixel(272, 144))
    }

    @Test fun `edge to edge art keeps its scale and the light stays on the tile`() {
        val art = layer {
            drawColor(Color.BLACK)
            drawRect(0f, 0f, 48f, 288f, Paint().apply { color = Color.RED })
        }
        val tile = launcherIcon(art)
        assertEquals(Color.RED, tile.getPixel(40, 144))
        assertEquals(Color.BLACK, tile.getPixel(56, 144))
        assertTrue(Color.red(tile.getPixel(144, 2)) > 0)
        assertEquals(tile.getPixel(144, 2), launcherIcon(art, 2f).getPixel(144, 2))
    }
}
