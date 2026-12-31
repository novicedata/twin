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
    fun `capsule stays black until the approach and reverses without flashing on rebound`() {
        for (p in listOf(0f, .3f, .65f, .825f, 1f, 1.02f, 1f, .825f, .65f, 0f)) {
            val expected = when {
                p <= .65f -> 1f
                p >= 1f -> 0f
                else -> .5f
            }
            assertEquals(expected, spotlightBlackAlpha(p), .0001f)
        }
        // A predictive back preview moves the capsule but leaves its surface open.
        val shown = OverlayBack.shown(1f, 1f)
        assertEquals(0f, spotlightBlackAlpha(OverlayBack.unpreviewed(shown, 1f)), 0f)
    }

    @Test
    fun `the capsule and panel descend together with one uniform scale`() {
        assertEquals(-176f, spotlightOffsetY(0f, 176f), 0f)
        assertEquals(.67f, spotlightPanelScale(0f), .001f)
        assertEquals(1f, spotlightPanelScale(1f), 0f)
        assertEquals(0f, spotlightOffsetY(1f, 176f), 0f)

        fun frame(ms: Long, bottom: Float, width: Float) {
            val p = progressAt(ms)
            assertEquals(bottom, 176f + spotlightOffsetY(p, 176f), 8f)
            assertEquals(width, 544f * spotlightPanelScale(p), 10f)
        }
        frame(50, 47f, 402f)
        frame(100, 121f, 468f)
        frame(150, 158f, 506f)
        assertEquals(1f, spotlightBlackAlpha(progressAt(100)), 0f)
        assertTrue(spotlightBlackAlpha(progressAt(150)) in 0.01f..0.99f)
    }

    @Test
    fun `both surfaces pass their final width and return on the same spring`() {
        assertTrue(spotlightPanelScale(progressAt(200)) < 1f)
        assertTrue(spotlightPanelScale(progressAt(290)) in 1.005f..1.01f)
        assertEquals(1f, spotlightPanelScale(progressAt(460)), .004f)
        assertEquals(0f, spotlightOffsetY(progressAt(460), 176f), 1f)
    }
}
