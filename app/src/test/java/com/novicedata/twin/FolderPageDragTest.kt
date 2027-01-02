package com.novicedata.twin

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderPageDragTest {
    private val card = Rect(50f, 75f, 350f, 435f)

    @Test fun customColumnsUseOnlyTheSpaceAvailableToTheGrid() {
        with(Density(1f)) {
            assertEquals(3, folderGridColumns(4, 263, 8))
            assertEquals(4, folderGridColumns(4, 340, 8))
            assertEquals(3, folderGridColumns(3, 440, 8))
            assertEquals(5, folderGridColumns(0, 460, 8))
        }
    }

    @Test fun sideBandsAllowOvershootButVerticalExitsRemainImmediate() {
        assertFalse(folderDragOutside(Offset(26f, 100f), card, 24f))
        assertFalse(folderDragOutside(Offset(374f, 100f), card, 24f))
        assertTrue(folderDragOutside(Offset(25f, 100f), card, 24f))
        assertTrue(folderDragOutside(Offset(375f, 100f), card, 24f))
        assertTrue(folderDragOutside(Offset(50f, 74f), card, 24f))
        assertTrue(folderDragOutside(Offset(350f, 436f), card, 24f))
        assertTrue(folderDragOutside(Offset(49f, 100f), card, 0f))
    }

    @Test fun edgesAndDropColumnsFollowPageDirectionAndTheLastPageStaysPacked() {
        val left = Offset(45f, 100f)
        val right = Offset(330f, 100f)
        assertEquals(-1, folderDragEdge(left, card, 30f, rtl = false))
        assertEquals(1, folderDragEdge(right, card, 30f, rtl = false))
        assertEquals(0, folderDragEdge(card.center, card, 30f, rtl = false))
        assertEquals(1, folderDragEdge(left, card, 30f, rtl = true))
        assertEquals(-1, folderDragEdge(right, card, 30f, rtl = true))
        assertEquals(9, folderPageTarget(left, card, 1, 19, rtl = false))
        assertEquals(11, folderPageTarget(left, card, 1, 19, rtl = true))
        assertEquals(13, folderPageTarget(card.center, card, 1, 19, rtl = true))
        assertEquals(10, folderPageTarget(card.bottomRight, card, 1, 10, rtl = false))
    }

    @Test fun crossPagePreviewReadsExactlyTheOrderThatWillBeSaved() {
        val folder = FolderEntry(newFolderId(), "Group", List(21) { "app$it" })
        val layout = HomeLayout(listOf(folder.id), emptyList(), folders = listOf(folder))
        for ((from, to) in listOf(0 to 18, 19 to 3, 8 to 9, 9 to 8)) {
            val preview = folder.appIds.indices.map { folder.appIds[folderInsertionIndex(it, to, from)] }
            val moved = moveFolderApp(layout, folder.id, folder.appIds[from], to)
            assertEquals(preview, moved.folders.single().appIds)
        }
    }
}
