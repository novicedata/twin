package com.novicedata.twin

import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.mutableFloatStateOf
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderOpeningTest {
    @Test fun `last 120Hz opening frame travels less than one pixel even from the bottom row`() {
        val zero = AnimationVector1D(0f)
        val one = AnimationVector1D(1f)
        for (speed in listOf(.5f, 1f, 2f)) {
            val spring = FolderOpenSpec(speed).vectorize(Float.VectorConverter)
            val original = TwinMotion.spring<Float>(1f to 400f * speed).vectorize(Float.VectorConverter)
            val end = spring.getDurationNanos(zero, one, zero)
            assertEquals(original.getDurationNanos(zero, one, zero), end)
            var previous = 0f
            for (time in 0L until end step 1_000_000L) {
                val p = spring.getValueFromNanos(time, zero, one, zero).value
                assertTrue(p in previous..1f)
                if (p <= .50f) assertEquals(original.getValueFromNanos(time, zero, one, zero).value, p, .00001f)
                previous = p
            }
            val last = spring.getValueFromNanos(end - 8_333_333L, zero, one, zero).value
            val jump = (1f - last) * 1500f
            assertTrue("speed=$speed jump=$jump", jump in 0f..1f)
        }
    }

    @Test fun `default opening reaches ninety percent earlier without a second speed peak`() {
        val opening = FolderOpenSpec(GlassLab.BAKED_FOLDER_SPEED)
        val original = TwinMotion.spring<Float>(1f to 400f * GlassLab.BAKED_FOLDER_SPEED).vectorize(Float.VectorConverter)
        val zero = AnimationVector1D(0f)
        val one = AnimationVector1D(1f)
        val end = opening.getDurationNanos(0f, 1f, 0f)
        var leadMs = 0
        var lastSpeed = Float.MAX_VALUE
        for (time in 0L..end step 1_000_000L) {
            val p = opening.getValueFromNanos(time, 0f, 1f, 0f)
            val v = opening.getVelocityFromNanos(time, 0f, 1f, 0f)
            if (p >= .9f && original.getValueFromNanos(time, zero, one, zero).value < .9f) leadMs++
            if (p > .5f) {
                assertTrue("speed at $time: $v after $lastSpeed", v >= 0f && v <= lastSpeed + .0001f)
                lastSpeed = v
            }
        }
        assertTrue("lead=$leadMs ms", leadMs in 30..40)
        assertEquals(0f, lastSpeed, .001f)
    }

    @Test fun `close has one speed peak and no long tail during handoff`() {
        val zero = AnimationVector1D(0f)
        for (start in listOf(1f, .65f, .15f)) {
            val from = AnimationVector1D(start)
            var previousDuration = Long.MAX_VALUE
            for (speed in listOf(.5f, 1f, 2f)) {
                val close = folderCloseSpec(speed, start).vectorize(Float.VectorConverter)
                val end = close.getDurationNanos(from, zero, zero)
                assertTrue(end in 1 until previousDuration)
                previousDuration = end
                fun at(time: Long) = close.getValueFromNanos(time, from, zero, zero).value
                assertEquals(start, at(0), 0f)
                assertEquals(0f, at(end), 0f)
                if (start == 1f) {
                    assertTrue(at(end * 2 / 3) > FolderOpening.HANDOVER)
                    assertTrue(at(end * 3 / 4) < FolderOpening.HANDOVER)
                }
                assertEquals(start * .9f, at(end * 15 / 100), .02f)
                assertEquals(start * .5f, at(end * 45 / 100), .02f)
                assertEquals(start * .1f, at(end * 80 / 100), .02f)
                val peak = end * 45 / 100
                var previous = start
                var lastStep = 0f
                for (time in 1_000_000L..end step 1_000_000L) {
                    val p = at(time)
                    val step = previous - p
                    assertTrue(step > 0f)
                    if (time <= peak) assertTrue(step >= lastStep - .000001f)
                    if (time > peak + 2_000_000L) assertTrue(step <= lastStep + .000001f)
                    previous = p
                    lastStep = step
                }
            }
        }
    }

    @Test fun `Home reads the active handoff immediately and stops at the hidden tile`() {
        val appear = mutableFloatStateOf(0f)
        val release = FolderOpening.register("f1", appear)
        try {
            for (p in listOf(0f, .05f, .2f, .7f, 1f, .4f, .2f, .08f, 0f)) {
                appear.floatValue = p
                assertEquals(p.coerceAtMost(FolderOpening.HANDOVER), FolderOpening.progress, 0f)
                val tile = FolderOpening.tileAlpha("f1", FolderOpening.id, FolderOpening.progress)
                assertEquals(1f, tile + FolderOpening.panelAlpha(p), .00001f)
            }
        } finally {
            release()
        }
        assertEquals(null, FolderOpening.id)
        assertEquals(0f, FolderOpening.progress, 0f)
    }

    @Test fun `the folder's tile hands over to the panel in the first fifth of the growth`() {
        assertEquals(1f, FolderOpening.tileAlpha("f1", openId = "f1", progress = 0f), 0f)
        assertTrue(FolderOpening.panelAlpha(.001f) > 0f)
        assertTrue(FolderOpening.panelAlpha(.05f) < .25f)
        assertTrue(FolderOpening.panelAlpha(.15f) > .75f)
        assertEquals(.5f, FolderOpening.tileAlpha("f1", openId = "f1", progress = .1f), .001f)
        assertEquals(0f, FolderOpening.tileAlpha("f1", openId = "f1", progress = .2f), 0f)
        assertEquals(0f, FolderOpening.tileAlpha("f1", openId = "f1", progress = 1.04f), 0f)
    }

    @Test fun `the default panel grows visibly from the tile throughout handover`() {
        val start = GlassLab.BAKED_FOLDER_GROW_PATH_START
        for (p in listOf(0f, .05f, .1f, .2f, .5f)) {
            val q = FolderOpening.growProgress(p, start)
            assertEquals(p, q, .001f)
            assertEquals(.2f + .8f * p, FolderOpening.growScale(q, .2f), .001f)
            assertEquals(1f, FolderOpening.tileAlpha("f1", "f1", p) + FolderOpening.panelAlpha(p), .001f)
        }
    }

    @Test fun `other folders' tiles stay as they are`() {
        assertEquals(1f, FolderOpening.tileAlpha("f2", openId = "f1", progress = .8f), 0f)
        assertEquals(1f, FolderOpening.tileAlpha("f2", openId = null, progress = 0f), 0f)
    }

    @Test fun `the plate fades after handover and retraces the curve on back and cancellation`() {
        for (p in listOf(-.01f, 0f, FolderOpening.HANDOVER, .5f)) {
            assertEquals(0f, FolderOpening.plateAlpha(p), 0f)
        }
        assertEquals(.15625f, FolderOpening.plateAlpha(.6f), .00001f)
        assertEquals(.5f, FolderOpening.plateAlpha(.7f), .00001f)
        assertEquals(.84375f, FolderOpening.plateAlpha(.8f), .00001f)
        for (p in listOf(.9f, 1f, 1.04f)) assertEquals(1f, FolderOpening.plateAlpha(p), 0f)
        val swipe = listOf(1f, .8f, .65f, .8f, 1f).map(FolderOpening::plateAlpha)
        assertEquals(swipe, swipe.reversed())
        assertTrue(swipe[2] < swipe[1] && swipe[1] < swipe[0])
    }

    @Test fun `the moving title keeps its own fade`() {
        assertEquals(0f, FolderOpening.contentAlpha(.6f), 0f)
        assertEquals(.5f, FolderOpening.contentAlpha(.775f), .001f)
        assertEquals(1f, FolderOpening.contentAlpha(1f), 0f)
        assertEquals(.5f, FolderOpening.contentAlpha(.6f, still = true), .001f)
        assertEquals(1f, FolderOpening.panelAlpha(.6f), 0f)
    }

    @Test fun `title compensation leaves a little motion and ends at the original editing position`() {
        for (start in listOf(0f, .5f, 1f)) {
            for (p in listOf(.65f, .8f, .95f)) {
                val remaining = 1f - FolderOpening.growProgress(p, start)
                val scale = FolderOpening.growScale(1f - remaining, .2f)
                val correction = FolderOpening.titleCorrection(p, start, .2f)
                assertEquals(1f - .15f * (1f - scale), scale * (1f + .8f * correction), .0001f)
                assertEquals(.15f * remaining, remaining - scale * correction, .0001f)
            }
            assertEquals(0f, FolderOpening.titleCorrection(1f, start, .2f), 0f)
        }
        assertTrue(FolderOpening.titleCorrection(0f, 0f, 0f) < 1.5f)
    }

    @Test fun `Home stands still behind an open folder, however far the spring runs`() {
        assertEquals(1f, FolderOpening.homeScale(0f), 0f)
        assertEquals(1f, FolderOpening.homeScale(1f), 0f)
        assertEquals(1f, FolderOpening.homeScale(1.05f), 0f)
    }

    @Test fun `the card and its image retrace the same grow on a cancelled swipe`() {
        for (start in listOf(0f, .5f, .97f, 1f)) {
            val path = listOf(0f, .25f, .5f, 1f, .5f, .25f, 0f).map { FolderOpening.growProgress(it, start) }
            assertEquals(path, path.reversed())
            assertEquals(start, path.first(), 0f)
            assertEquals(1f, path[3], .0001f)
            assertEquals((1f + start) / 2f, path[2], .0001f)
        }
    }
}
