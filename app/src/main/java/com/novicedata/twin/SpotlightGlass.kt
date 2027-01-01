package com.novicedata.twin

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.runtimeShaderEffect
import com.kyant.backdrop.isRuntimeShaderSupported
import kotlin.math.roundToInt
import kotlin.math.sqrt

// Only the recorder at the resting bounds runs this effect. The input, tint
// and edge light stay out of the picture so each can appear at its own pace.
internal fun BackdropEffectScope.spotlightLens() {
    blur(1.2.dp.toPx())
    if (isRuntimeShaderSupported()) {
        runtimeShaderEffect("SpotlightCapsule1", SPOTLIGHT_LENS, "content") {
            setFloatUniform("size", size.width, size.height)
            setFloatUniform("offset", -padding, -padding)
        }
    }
}

// Measure from the nearest point on the capsule's axis. Along a lower radius
// the sampled distance is r - 1.12 r^7 (r in [0,1]). Its slope turns negative
// near the foot, bringing a compressed, inverted copy back around both ends.
private const val SPOTLIGHT_LENS = """
uniform shader content;
uniform float2 size;
uniform float2 offset;

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float radius = min(halfSize.x, halfSize.y);
    float2 axis = halfSize - float2(radius);
    float2 p = coord + offset - halfSize;
    float2 radial = p - clamp(p, -axis, axis);
    float r2 = min(dot(radial, radial) / (radius * radius), 1.0);
    float lower = smoothstep(-0.2, 0.15, p.y / radius);
    return content.eval(coord - radial * (1.12 * r2 * r2 * r2 * lower));
}
"""

internal object SpotlightGlass {
    const val FADE_IN_END = 1f / 12f
    const val SETTLED_MS = 330f
    const val BLACK_TOP = .4f

    fun time(progress: Float, elapsedMs: Float) = minOf(elapsedMs, progress * SETTLED_MS)

    private fun ease(ms: Float, start: Float, end: Float): Float {
        val t = ((ms - start) / (end - start)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun field(ms: Float) = ease(ms, 55f, SETTLED_MS)
    fun lens(ms: Float) = ease(ms, 120f, 285f)
    fun rim(ms: Float) = ease(ms, 110f, 300f)

    // Open from the foot starting at 0.650 s in the Duo recording. The
    // transparent band reaches its full height before it reaches full contrast.
    fun blackThrough(ms: Float): Float {
        val remaining = ((205f - ms) / 105f).coerceIn(0f, 1f)
        return BLACK_TOP + (1f - BLACK_TOP) * remaining * remaining * remaining
    }

    fun contrast(ms: Float) = .5f + .5f * ease(ms, 80f, SETTLED_MS)
}

// The spring passes 1 before the glass has settled. Let the material keep
// brightening through the rebound, scaling time with the spring's frequency.
// On dismissal freeze that clock and let the existing close reverse the reveal.
@Composable
internal fun Modifier.spotlightCapsuleGlass(
    baked: ImageBitmap?, solid: Boolean, still: Boolean, active: Boolean, progress: () -> Float
): Modifier {
    val settled = SpotlightGlass.SETTLED_MS
    val clock = remember { Animatable(if (still || OverlayBack.unpreviewed(progress()) >= 1f) settled else 0f) }
    LaunchedEffect(active, still) {
        if (still) clock.snapTo(settled)
        else if (active && clock.value < settled) {
            val duration = ((settled - clock.value) / sqrt(MotionSpeed.current.factor)).roundToInt()
            clock.animateTo(settled, tween(duration, easing = LinearEasing))
        }
    }
    // An early image is already hidden by the ink. If capture finishes while
    // the lens is visible, crossfade from the Home showing under the same tint.
    val ready = remember(baked) {
        Animatable(if (baked == null || SpotlightGlass.lens(clock.value) == 0f) 1f else 0f)
    }
    LaunchedEffect(baked) {
        if (baked != null && ready.value < 1f) ready.animateTo(1f, tween(96))
    }
    return spotlightCapsuleMaterial(baked, solid, { if (still) 1f else OverlayBack.unpreviewed(progress()) },
        { if (still) settled else clock.value }, { ready.value })
}

internal fun Modifier.spotlightCapsuleMaterial(
    baked: ImageBitmap?, solid: Boolean, progress: () -> Float, elapsedMs: () -> Float, ready: () -> Float
): Modifier = drawWithCache {
    // The lens has no white wash or trim. Over white these stops transmit
    // about 0, 6, 23, 60, 110 and 135 at 40, 50, 60, 75, 90 and 95% height.
    val tint = Brush.verticalGradient(
        SpotlightGlass.BLACK_TOP to Color.Black,
        .50f to Color.Black.copy(alpha = .976f),
        .60f to Color.Black.copy(alpha = .91f),
        .75f to Color.Black.copy(alpha = .765f),
        .90f to Color.Black.copy(alpha = .57f),
        .95f to Color.Black.copy(alpha = .47f),
        1f to Color.Black.copy(alpha = .38f),
        endY = size.height)
    val light = Brush.verticalGradient(
        .68f to Color.White.copy(alpha = 0f),
        .90f to Color.White.copy(alpha = .25f),
        1f to Color.White.copy(alpha = .68f))
    val line = Stroke(width = .75.dp.toPx().coerceAtLeast(1f))
    val inset = line.width / 2f
    val rimSize = Size(size.width - line.width, size.height - line.width)
    val radius = CornerRadius(rimSize.minDimension / 2f)
    onDrawWithContent {
        val p = progress()
        val ms = SpotlightGlass.time(p, elapsedMs())
        val front = SpotlightGlass.blackThrough(ms)
        when {
            p < SpotlightGlass.FADE_IN_END -> drawRect(Color.Black, alpha = p / SpotlightGlass.FADE_IN_END)
            solid -> drawRect(Color.Black, alpha = 1f - .1f * SpotlightGlass.field(ms))
            front >= 1f -> drawRect(Color.Black)
            else -> {
                val blend = SpotlightGlass.lens(ms) * ready()
                if (baked != null && blend > 0f) drawImage(baked, alpha = blend)
                // Map y to BLACK_TOP + (y - front) * contrast using one
                // cached brush. No per-frame shader creation or mask layer.
                val contrast = SpotlightGlass.contrast(ms)
                val start = (SpotlightGlass.BLACK_TOP - front * contrast) * size.height
                withTransform({
                    translate(top = -start / contrast)
                    scale(1f, 1f / contrast, Offset.Zero)
                }) {
                    drawRect(tint, Offset(0f, start), Size(size.width, size.height * contrast))
                }
                val rim = SpotlightGlass.rim(ms)
                if (rim > 0f) drawRoundRect(light, Offset(inset, inset), rimSize, radius, alpha = rim, style = line)
            }
        }
        if (p >= SpotlightGlass.FADE_IN_END) drawContent()
    }
}.graphicsLayer {
    compositingStrategy = CompositingStrategy.ModulateAlpha
    alpha = SpotlightGlass.field(SpotlightGlass.time(progress(), elapsedMs()))
}
