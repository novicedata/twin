package com.novicedata.twin

import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    @Test fun `Samsung and other starter cameras share the bundled camera tile`() {
        val app = RuntimeEnvironment.getApplication()
        val camera = "com.sec.android.app.camera"
        assertEquals("camera", IconSubstitution.assetFor(camera))
        val tile = requireNotNull(IconSubstitution.icon(app, camera))
        assertEquals(288, tile.width)
        // The large lens has a bright blue reflection above its dark centre.
        val centre = tile.getPixel(144, 144)
        assertEquals(255, Color.alpha(centre))
        assertTrue(Color.blue(centre) < 100)
        assertTrue(Color.blue(tile.getPixel(144, 106)) > 200)
        for (pkg in listOf("com.google.android.GoogleCamera", "com.android.camera", "com.android.camera2")) {
            assertSame(tile, IconSubstitution.icon(app, pkg))
        }
    }

    @Test fun `official light tiles cover the previous substitutions`() {
        assertEquals("files", IconSubstitution.assetFor("com.sec.android.app.myfiles"))
        assertEquals("files", IconSubstitution.assetFor("com.google.android.apps.nbu.files"))
        assertEquals("wallet", IconSubstitution.assetFor("com.samsung.android.spay"))
        assertEquals("number", IconSubstitution.assetFor("com.google.android.apps.docs.editors.sheets"))
        assertEquals("siri", IconSubstitution.assetFor("com.google.android.apps.bard"))
        assertEquals("preview", IconSubstitution.assetFor("com.google.android.apps.accessibility.magnifier"))
        assertEquals("health", IconSubstitution.assetFor("com.samsung.android.forest"))
        assertEquals("health", IconSubstitution.assetFor("com.google.android.apps.wellbeing"))
        assertEquals("music", IconSubstitution.assetFor("com.apple.android.music.classical"))
        assertEquals("music", IconSubstitution.assetFor("com.shazam.android"))
    }

    @Test fun `light tiles leave live faces and unknown apps alone`() {
        for (pkg in listOf("com.sec.android.app.clockpackage", "com.google.android.deskclock",
            "com.samsung.android.calendar", "com.google.android.calendar", "example.camera")) {
            assertNull(IconSubstitution.assetFor(pkg))
        }
    }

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

    @Test fun `a hollow icon stays at its original size`() {
        val tile = launcherIcon(layer {
            drawCircle(144f, 144f, 96f, Paint().apply { color = Color.BLUE })
            drawCircle(144f, 144f, 84f, Paint().apply { blendMode = android.graphics.BlendMode.CLEAR })
        })
        assertEquals(0, Color.alpha(tile.getPixel(12, 144)))
        assertEquals(Color.BLUE, tile.getPixel(54, 144))
        assertEquals(0, Color.alpha(tile.getPixel(144, 144)))
        assertEquals(0, Color.alpha(tile.getPixel(30, 30)))
    }

    @Test fun `a full adaptive background leaves the circular foreground at its original radius`() {
        val icon = AdaptiveIconDrawable(ColorDrawable(Color.BLACK), layer {
            drawCircle(144f, 144f, 68f, Paint().apply { color = Color.GREEN })
        })
        val tile = launcherIcon(icon)
        for (x in listOf(72, 216)) assertEquals(Color.BLACK, tile.getPixel(x, 144))
        for (x in listOf(80, 208)) assertEquals(Color.GREEN, tile.getPixel(x, 144))
        assertEquals(Color.BLACK, tile.getPixel(36, 36))
        assertEquals(Color.BLACK, tile.getPixel(251, 251))
        assertEquals(0, Color.alpha(tile.getPixel(0, 0)))
    }

    @Test fun `transparent corners outside the squircle do not enlarge an off-centre foreground`() {
        val icon = AdaptiveIconDrawable(layer {
            drawRoundRect(0f, 0f, 288f, 288f, 32f, 32f, Paint().apply { color = Color.YELLOW })
        }, layer {
            drawRect(144f, 120f, 248f, 164f, Paint().apply { color = Color.BLACK })
        })
        val tile = launcherIcon(icon)
        assertEquals(Color.YELLOW, tile.getPixel(32, 32))
        assertEquals(Color.BLACK, tile.getPixel(244, 144))
        assertEquals(Color.YELLOW, tile.getPixel(252, 144))
    }

    @Test fun `wide and tall marks retain their original margins and both coloured ends`() {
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
                val background = if (art === bare) Color.TRANSPARENT else Color.YELLOW
                assertEquals(background, sample(40, 144))
                assertEquals(Color.RED, sample(60, 144))
                assertTrue(Color.blue(sample(228, 144)) > 230)
                assertEquals(0, Color.red(sample(228, 144)))
                // The lower shade darkens the bottom margin on the rotated icon.
                assertEquals(Color.alpha(background), Color.alpha(sample(248, 144)))
                assertEquals(0, Color.blue(sample(248, 144)))
                assertEquals(Color.BLACK, sample(144, 144))
                assertEquals(background, sample(144, 40))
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

    @Test fun `blue strokes and the white between them darken gradually toward the bottom`() {
        val icon = AdaptiveIconDrawable(ColorDrawable(Color.WHITE), layer {
            val blue = Paint().apply { color = Color.BLUE }
            drawRect(72f, 72f, 216f, 104f, blue)
            for (left in listOf(72f, 128f, 184f)) drawRect(left, 72f, left + 32f, 256f, blue)
            drawRect(72f, 72f, 86f, 86f, Paint().apply { color = Color.RED })
        })
        val tile = launcherIcon(icon)
        assertEquals(Color.WHITE, tile.getPixel(36, 36))
        assertEquals(Color.RED, tile.getPixel(80, 80))
        assertEquals(Color.BLUE, tile.getPixel(88, 120))
        assertEquals(Color.WHITE, tile.getPixel(116, 120))
        assertEquals(Color.BLUE, tile.getPixel(144, 120))
        for ((y, range) in listOf(192 to 248..251, 240 to 240..244)) {
            val level = Color.red(tile.getPixel(116, y))
            assertTrue("white level at y=$y was $level", level in range)
            assertEquals(Color.rgb(level, level, level), tile.getPixel(116, y))
            assertEquals(Color.rgb(0, 0, level), tile.getPixel(88, y))
            assertEquals(Color.rgb(0, 0, level), tile.getPixel(144, y))
        }
    }

    @Test fun `only transparent outer margins trigger automatic zoom on flattened icons`() {
        fun tile(frame: Int) = launcherIcon(layer {
            drawColor(frame)
            drawRect(84f, 84f, 204f, 204f, Paint().apply { color = Color.RED })
        })
        val opaque = tile(Color.WHITE)
        val inset = tile(Color.TRANSPARENT)
        for (x in listOf(16, 80, 208, 270)) {
            assertEquals(Color.WHITE, opaque.getPixel(x, 144))
            assertEquals(Color.RED, inset.getPixel(x, 144))
        }
        for (x in listOf(88, 200)) assertEquals(Color.RED, opaque.getPixel(x, 144))
    }

    @Test fun `manual zoom scales the complete adaptive icon once even with an empty foreground`() {
        val icon = AdaptiveIconDrawable(layer {
            drawColor(Color.WHITE)
            drawRect(72f, 72f, 216f, 216f, Paint().apply { color = Color.BLUE })
        }, ColorDrawable(Color.TRANSPARENT))
        val tile = launcherIcon(icon, .75f)
        for (x in listOf(24, 264)) assertEquals(0, Color.alpha(tile.getPixel(x, 144)))
        for (x in listOf(48, 84, 204, 240)) assertEquals(Color.WHITE, tile.getPixel(x, 144))
        for (x in listOf(96, 192)) assertEquals(Color.BLUE, tile.getPixel(x, 144))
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
