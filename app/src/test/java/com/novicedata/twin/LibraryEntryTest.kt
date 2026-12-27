package com.novicedata.twin

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryEntryTest {
    @Test fun sideDockGlassFadesWhileAppsReachTheLastHomeBlurStepAndReverse() {
        val travel = listOf(0f, .04f, .25f, .5f, .75f, 1f, .75f, .04f, 0f)
        val expected = listOf(1f, .96f, .75f, .5f, .25f, 0f, .25f, .96f, 1f)
        travel.zip(expected).forEach { (p, alpha) -> assertEquals(alpha, sideDockGlassAlpha(p), .0001f) }
        assertEquals(listOf(-1, -1, 1, 3, 3, 3, 3, -1, -1), travel.map(::libraryBlurStep))
        assertEquals(1f, sideDockGlassAlpha(-.1f), 0f)
        assertEquals(0f, sideDockGlassAlpha(1.1f), 0f)
    }

    @Test fun homeUsesOnlyFourBlurStepsAfterInitialSliver() {
        assertEquals(-1, libraryBlurStep(.079f))
        assertEquals(0, libraryBlurStep(.08f))
        assertEquals(listOf(0, 1, 2, 3), (8..100).map { libraryBlurStep(it / 100f) }.distinct())
        assertEquals(3, libraryBlurStep(1f))
    }

    @Test fun prepareOnlyAtRestNextToOrOnLibrary() {
        assertNull(coverLibraryIdleSeat(true, 2, 4))
        assertNull(coverLibraryIdleSeat(true, 1, 4))
        assertEquals(false, coverLibraryIdleSeat(false, 1, 4))
        assertEquals(true, coverLibraryIdleSeat(false, 2, 4))
        assertEquals(true, coverLibraryIdleSeat(false, 3, 4))
        assertEquals(true, coverLibraryIdleSeat(false, 0, 2))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun movementCancelsPendingPreparationAndKeepsPreparedNeighbour() = runTest {
        val seat = MutableStateFlow<Boolean?>(true)
        val changes = mutableListOf<Boolean>()
        backgroundScope.launch { seat.collectCoverPreparation { changes.add(it) } }
        advanceTimeBy(249)
        seat.value = null
        advanceTimeBy(300)
        assertEquals(emptyList<Boolean>(), changes)
        seat.value = true
        advanceTimeBy(251)
        seat.value = null
        runCurrent()
        assertEquals(listOf(true), changes)
        seat.value = false
        runCurrent()
        assertEquals(listOf(true, false), changes)
    }
}
