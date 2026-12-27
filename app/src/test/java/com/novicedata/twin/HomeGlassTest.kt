package com.novicedata.twin

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeGlassTest {
    @get:Rule val compose = createComposeRule()
    private val owner = Any()

    @After fun reset() {
        PanelGlass.clearBackdrop(owner)
        SystemWallpaperCache.selectBlur(false)
        SystemWallpaperCache.changed(null)
    }

    @Test fun sideDockKeepsThePagerOverEitherWallpaperAndPanelsKeepTheOriginal() {
        val original = Bitmap.createBitmap(80, 120, Bitmap.Config.ARGB_8888)
        SystemWallpaperCache.selectBlur(false)
        SystemWallpaperCache.changed(original, key = WallpaperCopyKey.COVER)
        lateinit var field: WallpaperField
        lateinit var base: Backdrop
        lateinit var rail: Backdrop
        lateinit var bottom: Backdrop
        compose.setContent {
            val current = rememberWallpaperField(false) ?: return@setContent
            val pager = rememberLayerBackdrop()
            val home = rememberCombinedBackdrop(current.originalLayer, pager)
            val scene = rememberCombinedBackdrop(home, rememberLayerBackdrop())
            val layers = HomeBackdrops(current.selectedLayer, pager, home)
            CompositionLocalProvider(LocalWallpaperField provides current) {
                val sideDock = layers.dockGround(horizontal = false)
                val bottomDock = layers.dockGround(horizontal = true)
                SideEffect {
                    field = current
                    base = home
                    rail = sideDock
                    bottom = bottomDock
                    PanelGlass.postBackdrop(owner, PanelGlass.Kind.HOME, scene)
                }
            }
        }
        compose.runOnIdle {
            assertSame(field.originalLayer, field.selectedLayer)
            assertSame(field.selectedLayer, bottom)
            assertSame(base, rail)
            assertEquals(1.9f, TWIN_RAIL_BLUR_DP, 0f)
            SystemWallpaperCache.selectBlur(true)
        }
        compose.runOnIdle {
            assertSame(field.layer, field.selectedLayer)
            assertSame(field.selectedLayer, bottom)
            assertNotSame(field.selectedLayer, rail)
            assertNotSame(base, rail)
            assertSame(original, field.original.asAndroidBitmap())
            val scene = PanelGlass.scene(owner, PanelGlass.Kind.HOME)
            assertNotNull(scene)
            assertNotSame(rail, scene)
            assertNull(PanelGlass.scene(owner, PanelGlass.Kind.CATEGORY))
            SystemWallpaperCache.selectBlur(false)
        }
        compose.runOnIdle {
            assertSame(field.originalLayer, field.selectedLayer)
            assertSame(base, rail)
        }
    }

    @Test fun capsuleBakesOnceUntilDismissalAndDoesNotRetryAFailedCapture() {
        val visible = mutableStateOf(true)
        val color = mutableStateOf(Color.Red)
        val snapshot = ImageBitmap(16, 8)
        var displayed: ImageBitmap? = null
        var captures = 0
        compose.setContent {
            Box(Modifier.size(160.dp, 80.dp).testTag("capsule")) {
                if (visible.value) {
                    val tint = color.value
                    val image = spotlightGlassImage(capture = { layer ->
                        assertEquals(2 * layer.size.height, layer.size.width)
                        if (++captures > 1) error("Capture unavailable")
                        snapshot
                    }) { Modifier.background(tint) }
                    SideEffect { displayed = image }
                }
            }
        }
        fun redraw() {
            compose.onNodeWithTag("capsule").captureToImage()
            compose.waitForIdle()
        }
        redraw()
        compose.runOnIdle { color.value = Color.Blue }
        redraw()
        compose.runOnIdle {
            assertEquals(1, captures)
            assertSame(snapshot, displayed)
            visible.value = false
        }
        compose.runOnIdle { visible.value = true }
        redraw()
        compose.runOnIdle { color.value = Color.Green }
        redraw()
        compose.runOnIdle {
            assertEquals(2, captures)
            assertNull(displayed)
        }
    }

    @Test fun searchGradientClearsAtTheFootAndResultsTransmitTheScene() {
        compose.setContent {
            Box(Modifier.size(160.dp, 80.dp).testTag("gradient").background(Color.White).background(spotlightPillTint))
        }
        val pixels = compose.onNodeWithTag("gradient").captureToImage().toPixelMap()
        val x = pixels.width / 2
        assertTrue(pixels[x, 1].red < .1f)
        assertTrue(pixels[x, pixels.height / 2].red < .2f)
        assertTrue(pixels[x, pixels.height - 2].red > .9f)
        assertEquals(.22f, spotlightPanelTint.alpha, 1f / 255f)
    }
}
