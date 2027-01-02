package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Test

class HomePicksTest {
    // F02 (27 Oct sweep): Twin's own first-refresh suggestions fill cells 0..12 on the emulator; setup's starter set differs.
    private val seeded = listOf("calendar", "camera", "photos", "clock", "gmail", "maps", "keep", "files", "settings", "calc", "play", "youtube", "contacts")
    private val offered = listOf("calendar", "camera", "chrome", "clock", "contacts", "files", "gmail", "keep", "maps", "messages", "phone", "photos", "play", "settings", "youtube", "calc")
    private val starterSet = setOf("calendar", "camera", "chrome", "maps", "messages", "phone", "photos", "settings")

    @Test fun firstRunPacksTheTickedAppsInThePreviewOrderWithNoGap() {
        val slots = homeSlotsForPicks(seeded, offered, starterSet, emptySet(), MAX_APP_ROWS)
        assertEquals(listOf("calendar", "camera", "chrome", "maps", "messages", "phone", "photos", "settings"), slots)
    }

    @Test fun firstRunSkipsCellsAWidgetCovers() {
        // A widget over the first two rows: the apps start at cell 8.
        val slots = homeSlotsForPicks(seeded, offered, starterSet, (0 until 8).toSet(), MAX_APP_ROWS)
        assertEquals(List(8) { null } + listOf("calendar", "camera", "chrome", "maps", "messages", "phone", "photos", "settings"), slots)
    }

    @Test fun firstRunKeepsAnAppSetupDidNotOffer() {
        val slots = homeSlotsForPicks(seeded + "other", offered, starterSet, emptySet(), MAX_APP_ROWS)
        assertEquals("other", slots.last())
        assertEquals(9, slots.size)
    }

    @Test fun anAppInTheSetOfOfferedButUntickedComesOffEvenWhenNothingIsAdded() {
        assertEquals(listOf("calendar"), homeSlotsForPicks(listOf("calendar", "clock"), offered, setOf("calendar"), emptySet(), MAX_APP_ROWS))
    }
}
