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

    @Test fun `inset backings fill the tile without enlarging the logo past the first full fit`() {
        fun Canvas.backing() {
            drawRoundRect(42f, 46f, 246f, 242f, 32f, 32f, Paint().apply { color = Color.YELLOW })
        }
        fun Canvas.logo() {
            drawRect(94f, 124f, 194f, 164f, Paint().apply { color = Color.BLACK })
        }
        val adaptive = AdaptiveIconDrawable(layer { backing() }, layer { logo() })
        val flat = layer { backing(); logo() }
        for (art in listOf(adaptive, flat)) {
            val tile = launcherIcon(art)
            for ((x, y) in listOf(4 to 144, 283 to 144, 144 to 4, 144 to 283, 32 to 32, 255 to 255)) {
                assertEquals("backing at ($x, $y)", 255, Color.alpha(tile.getPixel(x, y)))
            }
            assertEquals(Color.BLACK, tile.getPixel(76, 144))
            assertEquals(Color.YELLOW, tile.getPixel(64, 144))
            assertEquals(0, Color.alpha(tile.getPixel(0, 0)))
            assertEquals(0, Color.alpha(launcherIcon(art, .7f).getPixel(24, 144)))
        }
    }

    @Test fun `a circular backing with transparent margins covers the curved corners too`() {
        val tile = launcherIcon(layer {
            drawCircle(144f, 144f, 96f, Paint().apply { color = Color.BLUE })
            drawCircle(144f, 144f, 32f, Paint().apply { color = Color.WHITE })
        })
        for (x in listOf(30, 257)) for (y in listOf(30, 257)) {
            assertEquals(255, Color.alpha(tile.getPixel(x, y)))
        }
        assertEquals(Color.WHITE, tile.getPixel(144, 144))
        assertEquals(Color.BLUE, tile.getPixel(72, 144))
    }

    @Test fun `a hollow logo keeps its outer stroke instead of covering the corners`() {
        val tile = launcherIcon(layer {
            drawCircle(144f, 144f, 96f, Paint().apply { color = Color.BLUE })
            drawCircle(144f, 144f, 84f, Paint().apply { blendMode = android.graphics.BlendMode.CLEAR })
        })
        assertEquals(Color.BLUE, tile.getPixel(12, 144))
        assertEquals(0, Color.alpha(tile.getPixel(144, 144)))
        assertEquals(0, Color.alpha(tile.getPixel(30, 30)))
    }

    @Test fun `a circle reaches the sides and its backing fills the squircle corners`() {
        val icon = AdaptiveIconDrawable(ColorDrawable(Color.BLACK), layer {
            drawCircle(144f, 144f, 68f, Paint().apply { color = Color.GREEN })
        })
        val tile = launcherIcon(icon)
        for ((x, y) in listOf(12 to 144, 275 to 144)) {
            assertTrue("green at ($x, $y)", Color.green(tile.getPixel(x, y)) > 245)
        }
        assertEquals(Color.BLACK, tile.getPixel(36, 36))
        assertTrue(Color.green(tile.getPixel(144, 255)) in 237..241)
        assertEquals(Color.BLACK, tile.getPixel(251, 251))
        assertEquals(0, Color.alpha(tile.getPixel(0, 0)))
    }

    @Test fun `wide and tall logos keep both ends on adaptive and flattened icons`() {
        for (tall in listOf(false, true)) {
            fun Canvas.logo() {
                if (tall) rotate(90f, 144f, 144f)
                drawRect(48f, 114f, 240f, 174f, Paint().apply { color = Color.BLACK })
                drawRect(48f, 114f, 72f, 174f, Paint().apply { color = Color.RED })
                drawRect(216f, 114f, 240f, 174f, Paint().apply { color = Color.BLUE })
            }
            val adaptive = AdaptiveIconDrawable(ColorDrawable(Color.YELLOW), layer { logo() })
            val flat = layer { drawColor(Color.YELLOW); logo() }
            val bare = layer { logo() }
            for (art in listOf(adaptive, flat, bare)) {
                val tile = launcherIcon(art)
                fun sample(x: Int, y: Int) = if (tall) tile.getPixel(287 - y, x) else tile.getPixel(x, y)
                assertEquals(Color.RED, sample(24, 144))
                assertTrue(Color.blue(sample(264, 144)) > 230)
                assertEquals(0, Color.red(sample(264, 144)))
                assertEquals(Color.BLACK, sample(144, 144))
                assertEquals(if (art === bare) Color.TRANSPARENT else Color.YELLOW, sample(144, 40))
            }
        }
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
            drawRect(72f, 72f, 86f, 86f, Paint().apply { color = Color.RED })
        })
        val tile = launcherIcon(icon)
        // Fitting only the axes would lose the red tip behind the rounded corner.
        assertEquals(Color.RED, tile.getPixel(36, 36))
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
