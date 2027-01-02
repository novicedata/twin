package com.novicedata.twin

import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.VectorConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotlightCapsuleTest {
    private val spring = spotlightOpenSpring().vectorize(Float.VectorConverter)
    private val zero = AnimationVector1D(0f)
    private val one = AnimationVector1D(1f)
    private fun progressAt(ms: Long) = spring.getValueFromNanos(ms * 1_000_000L, zero, one, zero).value

    @Test
    fun `field appears on black before the foot opens and the lens and light come in`() {
        assertEquals(0f, SpotlightGlass.field(50f), 0f)
        assertTrue(SpotlightGlass.field(100f) in 0.05f..0.1f)
        assertEquals(1f, SpotlightGlass.blackThrough(100f), 0f)
        assertTrue(SpotlightGlass.blackThrough(110f) in 0.8f..0.9f)
        assertEquals(0f, SpotlightGlass.rim(110f), 0f)
        assertEquals(0f, SpotlightGlass.lens(110f), 0f)
        assertTrue(SpotlightGlass.rim(200f) in 0.4f..0.5f)
        assertTrue(SpotlightGlass.lens(200f) in 0.4f..0.5f)
        assertEquals(.4f, SpotlightGlass.blackThrough(210f), 0f)
        assertTrue(SpotlightGlass.contrast(210f) < 1f)
        assertEquals(1f, SpotlightGlass.contrast(330f), 0f)
    }

    @Test
    fun `rebound keeps brightening and predictive back preserves the settled material`() {
        fun time(ms: Long) = SpotlightGlass.time(OverlayBack.unpreviewed(progressAt(ms), 0f), ms.toFloat())
        assertEquals(150f, time(150), 0f)
        assertEquals(250f, time(250), 0f)
        assertTrue(SpotlightGlass.contrast(time(290)) > SpotlightGlass.contrast(time(250)))
        val shown = OverlayBack.shown(1f, 1f)
        assertEquals(330f, SpotlightGlass.time(OverlayBack.unpreviewed(shown, 1f), 330f), 0f)
        assertEquals(165f, SpotlightGlass.time(.5f, 330f), 0f)
    }

    @Test
    fun `the opening spring spreads the field lens and rim across frames`() {
        for (alpha in listOf(SpotlightGlass::field, SpotlightGlass::lens, SpotlightGlass::rim)) {
            var previous = 0f
            for (ms in 17L..340L step 17L) {
                val value = alpha(SpotlightGlass.time(progressAt(ms), ms.toFloat()))
                assertTrue("alpha at $ms ms", value - previous in 0f..0.16f)
                previous = value
            }
            assertEquals(1f, previous, 0f)
        }
    }

    @Test
    fun `both axes start at the droplet and settle at the field bounds`() {
        assertEquals(-176f, spotlightOffsetY(0f, 176f), 0f)
        assertEquals(0f, spotlightWidthGrowth(0f), 0f)
        assertEquals(0f, spotlightHeightGrowth(0f), 0f)
        assertEquals(1f, spotlightWidthGrowth(1f), 0f)
        assertEquals(1f, spotlightHeightGrowth(1f), 0f)
        assertEquals(1f, spotlightPanelScale(1f), 0f)
        assertEquals(0f, spotlightOffsetY(1f, 176f), 0f)
    }

    @Test
    fun `first Duo drop from the top edge through separation`() {
        // 720 px recording, first dark edge at 0.550 s. The 24 dp dot
        // projects to 36 px. Allow for sampling between video frames.
        fun frame(ms: Long, width: Float, bottom: Float, panelWidth: Float) {
            val p = progressAt(ms)
            assertEquals(width, 36f + (544f - 36f) * spotlightWidthGrowth(p), 10f)
            assertEquals(bottom, 176f + spotlightOffsetY(p, 176f), 8f)
            assertEquals(panelWidth, 544f * spotlightPanelScale(p), 10f)
        }
        frame(50, 212f, 47f, 402f)
        frame(100, 363f, 121f, 468f)
        frame(150, 464f, 158f, 506f)
        val height = 36f + (139f - 36f) * spotlightHeightGrowth(progressAt(150))
        assertEquals(151f, height, 4f)
    }

    @Test
    fun `both surfaces pass their final width and return on the same spring`() {
        val approach = progressAt(200)
        val peak = progressAt(290)
        val end = progressAt(460)
        assertTrue(spotlightWidthGrowth(approach) < 1f && spotlightPanelScale(approach) < 1f)
        assertTrue(spotlightWidthGrowth(peak) in 1.01f..1.03f)
        assertTrue(spotlightPanelScale(peak) in 1.005f..1.01f)
        assertEquals(1f, spotlightWidthGrowth(end), .004f)
        assertEquals(1f, spotlightPanelScale(end), .004f)
        assertEquals(0f, spotlightOffsetY(end, 176f), 1f)
    }
}
