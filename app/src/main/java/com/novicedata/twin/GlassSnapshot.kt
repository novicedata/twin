package com.novicedata.twin

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred

private class GlassSnapshot(val image: ImageBitmap?, val recorder: Modifier?)

/** Discard the recorder and its effects after one attempt, including on failure.
 * The caller owns the picture for the lifetime of this opening or swipe. */
@Composable
private fun glassSnapshot(
    capture: suspend (GraphicsLayer) -> ImageBitmap,
    showRecording: Boolean
): GlassSnapshot {
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    var pending by remember { mutableStateOf(true) }
    if (pending) {
        val layer = rememberGraphicsLayer()
        val recorded = remember { CompletableDeferred<Unit>() }
        val recorder = Modifier.drawWithContent {
            if (!recorded.isCompleted && size.minDimension > 0f) {
                layer.record { this@drawWithContent.drawContent() }
                recorded.complete(Unit)
            }
            if (showRecording && recorded.isCompleted) drawLayer(layer)
        }
        LaunchedEffect(layer) {
            recorded.await()
            image = try {
                capture(layer)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            pending = false
        }
        return GlassSnapshot(null, recorder)
    }
    return GlassSnapshot(image, null)
}

/** Only the background is captured. Inputs and folder contents remain live. */
@Composable
internal fun BoxScope.bakedGlassImage(
    bounds: Modifier = Modifier.matchParentSize(),
    capture: suspend (GraphicsLayer) -> ImageBitmap = { it.toImageBitmap() },
    surface: @Composable () -> Modifier
): ImageBitmap? {
    val snapshot = glassSnapshot(capture, showRecording = false)
    snapshot.recorder?.let { Box(bounds.then(it).then(surface())) }
    return snapshot.image
}

/** The same folder backdrop can be filled from either wallpaper. Replace the
 * single capture when Home switches between the original and blurred layers. */
@Composable
internal fun BoxScope.bakedFolderPlate(
    bounds: Modifier,
    capture: suspend (GraphicsLayer) -> ImageBitmap = { layer ->
        PerfCounters.noteLensStrike()
        layer.toImageBitmap()
    },
    surface: @Composable () -> Modifier
): ImageBitmap? = key(LocalWallpaperField.current?.selectedLayer) {
    bakedGlassImage(bounds, capture, surface)
}

// Only one draw in this layer. Modulate its alpha without an offscreen buffer
// or re-recording the card and grid as the folder moves.
internal fun Modifier.folderPlate(plate: ImageBitmap, progress: () -> Float): Modifier =
    graphicsLayer {
        compositingStrategy = CompositingStrategy.ModulateAlpha
        alpha = FolderOpening.plateAlpha(progress())
    }.drawBehind { drawImage(plate) }

/** Capture just the glass and its trim. A single bitmap can fade directly
 * without an offscreen buffer or another sample of the moving pager. */
@Composable
internal fun BoxScope.SideDockGlass(
    live: Modifier,
    fallback: Modifier,
    travel: () -> Float,
    capture: suspend (GraphicsLayer) -> ImageBitmap = { it.toImageBitmap() }
) {
    val snapshot = if (!SafeMode.active && com.kyant.backdrop.isRenderEffectSupported())
        glassSnapshot(capture, showRecording = true) else null
    val surface = when {
        snapshot == null -> live
        snapshot.recorder != null -> snapshot.recorder.then(live)
        snapshot.image != null -> Modifier.drawBehind { drawImage(snapshot.image) }
        else -> fallback
    }
    Box(Modifier.matchParentSize().graphicsLayer {
        alpha = sideDockGlassAlpha(travel())
        if (snapshot?.image != null) compositingStrategy = CompositingStrategy.ModulateAlpha
    }.then(surface))
}
