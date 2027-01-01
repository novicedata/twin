package com.novicedata.twin

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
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
import kotlinx.coroutines.CompletableDeferred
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

    @Test fun folderDockAndCapsuleFollowTheWallpaperWhileResultsKeepTheOriginal() {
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
            val dock = rememberLayerBackdrop()
            val scene = rememberCombinedBackdrop(home, dock)
            val layers = HomeBackdrops(current.selectedLayer, pager, home)
            CompositionLocalProvider(LocalWallpaperField provides current) {
                val visible = layers.visibleHome()
                val sideDock = layers.dockGround(horizontal = false, visible = visible)
                val capsule = layers.capsuleGround(visible, dock, scene)
                val bottomDock = layers.dockGround(horizontal = true, visible = visible)
                SideEffect {
                    field = current
                    base = home
                    rail = sideDock
                    bottom = bottomDock
                    PanelGlass.postBackdrop(owner, PanelGlass.Kind.HOME, scene, capsule)
                }
            }
        }
        compose.runOnIdle {
            assertSame(field.originalLayer, field.selectedLayer)
            assertNull(field.folderUnderlay)
            assertSame(field.selectedLayer, bottom)
            assertSame(base, rail)
            assertSame(PanelGlass.scene(owner, PanelGlass.Kind.HOME), PanelGlass.visibleHome(owner))
            assertEquals(1.9f, TWIN_RAIL_BLUR_DP, 0f)
            SystemWallpaperCache.selectBlur(true)
        }
        compose.runOnIdle {
            assertSame(field.layer, field.selectedLayer)
            assertSame(field.selectedLayer, bottom)
            assertNotSame(field.selectedLayer, rail)
            assertNotSame(base, rail)
            val underlay = requireNotNull(field.folderUnderlay)
            assertSame(field.image, underlay)
            assertSame(SystemWallpaperCache.bitmapFor(WallpaperCopyKey.COVER), underlay.asAndroidBitmap())
            assertNotSame(original, underlay.asAndroidBitmap())
            val scene = PanelGlass.scene(owner, PanelGlass.Kind.HOME)
            assertNotNull(scene)
            assertNotSame(rail, scene)
            assertNotNull(PanelGlass.visibleHome(owner))
            assertNotSame(scene, PanelGlass.visibleHome(owner))
            assertNull(PanelGlass.scene(owner, PanelGlass.Kind.CATEGORY))
            SystemWallpaperCache.selectBlur(false)
        }
        compose.runOnIdle {
            assertSame(field.originalLayer, field.selectedLayer)
            assertNull(field.folderUnderlay)
            assertSame(base, rail)
            assertSame(PanelGlass.scene(owner, PanelGlass.Kind.HOME), PanelGlass.visibleHome(owner))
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
                    val image = bakedGlassImage(capture = { layer ->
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

    @Test fun folderBakesAtRestingSizeOnceAcrossGrowthAndReversal() {
        val progress = mutableStateOf(.1f)
        var captures = 0
        val snapshot = ImageBitmap(24, 32)
        compose.setContent {
            Box(Modifier.size(160.dp).testTag("folder")) {
                val plate = bakedFolderPlate(bounds = Modifier.size(90.dp, 120.dp), capture = { layer ->
                    assertEquals(.75f, layer.size.width.toFloat() / layer.size.height, .01f)
                    captures++
                    snapshot
                }) { Modifier.background(Color.Gray) }
                if (plate != null) {
                    assertSame(snapshot, plate)
                    Box(Modifier.size((90f * progress.value).dp).background(Color.Red))
                }
            }
        }
        for (p in listOf(.1f, .5f, 1f, .4f, 1f)) {
            compose.runOnIdle { progress.value = p }
            compose.onNodeWithTag("folder").captureToImage()
            compose.waitForIdle()
        }
        compose.runOnIdle { assertEquals(1, captures) }
    }

    @Test fun folderFadesOnlyTheActiveWallpaperPlateAndReplacesItOnModeChange() {
        SystemWallpaperCache.selectBlur(false)
        SystemWallpaperCache.changed(Bitmap.createBitmap(80, 120, Bitmap.Config.ARGB_8888), key = WallpaperCopyKey.COVER)
        val progress = mutableStateOf(.5f)
        val captures = mutableListOf<Boolean>()
        compose.setContent {
            val field = rememberWallpaperField(false) ?: return@setContent
            CompositionLocalProvider(LocalWallpaperField provides field) {
                Box(Modifier.size(64.dp).testTag("plate").background(Color.Black)) {
                    val plate = bakedFolderPlate(Modifier.size(64.dp), capture = { layer ->
                        val blurred = field.folderUnderlay != null
                        captures.add(blurred)
                        ImageBitmap(layer.size.width, layer.size.height).apply {
                            asAndroidBitmap().eraseColor(if (blurred) android.graphics.Color.BLUE else android.graphics.Color.RED)
                        }
                    }) { Modifier.background(Color.Gray) }
                    if (plate != null) Box(Modifier.size(64.dp).folderPlate(plate) { progress.value })
                    Box(Modifier.size(16.dp).background(Color.Green))
                }
            }
        }
        val card = compose.onNodeWithTag("plate")
        for (blurred in listOf(false, true, false)) {
            compose.runOnIdle { SystemWallpaperCache.selectBlur(blurred) }
            card.captureToImage()
            compose.waitForIdle()
            for (p in listOf(.5f, .7f, .9f, 1f, .65f, 1f, .5f)) {
                compose.runOnIdle { progress.value = p }
                val pixels = card.captureToImage().toPixelMap()
                assertEquals(Color.Green, pixels[2, 2])
                val glass = pixels[pixels.width / 2, pixels.height / 2]
                assertEquals(FolderOpening.plateAlpha(p), if (blurred) glass.blue else glass.red, .02f)
                assertEquals(0f, if (blurred) glass.red else glass.blue, .02f)
            }
        }
        compose.runOnIdle { assertEquals(listOf(false, true, false), captures) }
    }

    @Test fun sideDockCapturesGlassOnceAndLeavesTheAppLayerOpaqueOnReversal() {
        val travel = mutableStateOf(.25f)
        val icon = mutableStateOf(Color.Blue)
        var captures = 0
        compose.setContent {
            Box(Modifier.size(64.dp, 120.dp).testTag("side-dock").background(Color.Black)) {
                SideDockGlass(Modifier.background(Color.Red), Modifier.background(Color.Green),
                    travel = { travel.value }, capture = { layer ->
                        captures++
                        ImageBitmap(layer.size.width, layer.size.height).apply {
                            asAndroidBitmap().eraseColor(android.graphics.Color.WHITE)
                        }
                    })
                Box(Modifier.size(32.dp).background(icon.value))
            }
        }
        val dock = compose.onNodeWithTag("side-dock")
        dock.captureToImage()
        compose.waitForIdle()
        for (p in listOf(.25f, .75f, 1f, .5f)) {
            compose.runOnIdle {
                travel.value = p
                icon.value = if (p > .5f) Color.Red else Color.Blue
            }
            val pixels = dock.captureToImage().toPixelMap()
            assertEquals(icon.value, pixels[2, 2])
            assertEquals(1f - p, pixels[pixels.width / 2, pixels.height - 3].blue, .02f)
        }
        compose.runOnIdle { assertEquals(1, captures) }
    }

    @Test fun capsuleShowsTheFieldOnBlackThenBrightensFromTheFootAndReverses() {
        val progress = mutableStateOf(0f)
        val elapsed = mutableStateOf(0f)
        compose.setContent {
            Box(Modifier.size(200.dp, 100.dp).testTag("pill").background(Color.White)
                .spotlightCapsuleMaterial(null, false, { progress.value }, { elapsed.value }, { 0f })) {
                Box(Modifier.align(Alignment.Center).size(12.dp).background(Color.Green))
            }
        }
        val pill = compose.onNodeWithTag("pill")
        fun frame(p: Float, ms: Float, top: Float, at90: Float) {
            compose.runOnIdle {
                progress.value = p
                elapsed.value = ms
            }
            val pixels = pill.captureToImage().toPixelMap()
            val x = pixels.width / 2
            assertEquals("top at $ms ms", top, pixels[x, 1].red, .02f)
            assertEquals("90% at $ms ms", at90, pixels[x, (pixels.height * .9f).toInt()].red, .03f)
            if (ms == 100f) assertTrue(pixels[x, pixels.height / 2].green in 0.03f..0.13f)
            if (ms == 150f) {
                assertEquals(0f, pixels[pixels.width / 3, (pixels.height * .45f).toInt()].red, .01f)
                assertEquals(4f / 255f, pixels[x, (pixels.height * .6f).toInt()].red, .01f)
            }
        }
        frame(0f, 0f, 1f, 1f)
        frame(1f / 24f, 20f, .5f, .5f)
        frame(1f / 12f, 30f, 0f, 0f)
        frame(.58f, 100f, 0f, 0f)
        frame(.83f, 150f, 0f, 34f / 255f)
        frame(.96f, 200f, 0f, 64f / 255f)
        frame(1.01f, 250f, 0f, 90f / 255f)
        frame(1f, 330f, 0f, 110f / 255f)
        frame(150f / 330f, 330f, 0f, 34f / 255f)
        frame(1f / 12f, 330f, 0f, 0f)
    }

    @Test fun settledCapsuleKeepsTheTopBlackAndLightsOnlyTheBottomEdge() {
        compose.setContent {
            Box(Modifier.size(200.dp, 100.dp).testTag("gradient").background(Color.White)
                .spotlightCapsuleGlass(null, solid = false, still = true, active = true) { .5f })
        }
        val pixels = compose.onNodeWithTag("gradient").captureToImage().toPixelMap()
        val x = pixels.width / 2
        fun brightness(height: Float, expected: Int) {
            assertEquals("height $height", expected / 255f, pixels[x, (pixels.height * height).toInt()].red, .02f)
        }
        brightness(0f, 0)
        brightness(.40f, 0)
        brightness(.50f, 6)
        brightness(.60f, 23)
        brightness(.75f, 60)
        brightness(.90f, 110)
        brightness(.95f, 135)
        assertTrue(pixels[x, pixels.height - 1].red > .75f)
        assertEquals(.22f, spotlightPanelTint.alpha, 1f / 255f)
    }

    @Test fun lateCapsuleCaptureBlendsOverTheSameGradientWithoutRecapturing() {
        val release = CompletableDeferred<Unit>()
        var captures = 0
        compose.setContent {
            Box(Modifier.size(200.dp, 100.dp).testTag("late").background(Color.Red)) {
                val image = bakedGlassImage(capture = { layer ->
                    captures++
                    release.await()
                    ImageBitmap(layer.size.width, layer.size.height).apply {
                        asAndroidBitmap().eraseColor(android.graphics.Color.BLUE)
                    }
                }) { Modifier.background(Color.Blue) }
                Box(Modifier.matchParentSize()
                    .spotlightCapsuleGlass(image, solid = false, still = false, active = true) { 1f })
            }
        }
        fun foot(): Color {
            val pixels = compose.onNodeWithTag("late").captureToImage().toPixelMap()
            return pixels[pixels.width / 2, (pixels.height * .9f).toInt()]
        }
        assertEquals(.43f, foot().red, .02f)
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnIdle { release.complete(Unit) }
            compose.mainClock.advanceTimeBy(64)
            val midway = foot()
            assertTrue(midway.red > .01f && midway.blue > .01f)
            assertEquals(.43f, midway.red + midway.blue, .03f)
            compose.mainClock.advanceTimeBy(128)
            assertEquals(.43f, foot().blue, .02f)
            compose.runOnIdle { assertEquals(1, captures) }
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }
}
