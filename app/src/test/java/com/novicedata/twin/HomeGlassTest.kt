package com.novicedata.twin

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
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

    @Test fun idleGlassFollowsTheSwitchAndTheSceneKeepsItsOriginal() {
        val original = Bitmap.createBitmap(80, 120, Bitmap.Config.ARGB_8888)
        SystemWallpaperCache.selectBlur(false)
        SystemWallpaperCache.changed(original, key = WallpaperCopyKey.COVER)
        lateinit var field: WallpaperField
        compose.setContent {
            val current = rememberWallpaperField(false) ?: return@setContent
            val scene = rememberLayerBackdrop()
            SideEffect {
                field = current
                PanelGlass.postBackdrop(owner, PanelGlass.Kind.HOME, scene)
            }
        }
        compose.runOnIdle {
            assertSame(field.originalLayer, field.selectedLayer)
            assertNotSame(field.layer, field.selectedLayer)
            SystemWallpaperCache.selectBlur(true)
        }
        compose.runOnIdle {
            assertSame(field.layer, field.selectedLayer)
            assertSame(original, field.original.asAndroidBitmap())
            val scene = PanelGlass.scene(owner, PanelGlass.Kind.HOME)
            assertNotNull(scene)
            assertNotSame(field.selectedLayer, scene)
            assertNull(PanelGlass.scene(owner, PanelGlass.Kind.CATEGORY))
            SystemWallpaperCache.selectBlur(false)
        }
        compose.runOnIdle { assertSame(field.originalLayer, field.selectedLayer) }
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
