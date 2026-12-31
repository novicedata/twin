package com.novicedata.twin

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FolderIconEditWindowTest {
    @get:Rule val compose = createComposeRule()

    @Test fun pagedFolderPreviewsAndCommitsAnInsertion() = checkReorder(columns = 0)

    @Test fun scrollingFolderPreviewsAndCommitsAnInsertion() = checkReorder(columns = 3)

    @Test fun topRowTitleStaysAboveTheGrowingCardAndSettlesAtTheEditInset() {
        val folder = FolderEntry(newFolderId(), "Daily", listOf("a"))
        val apps = mapOf("a" to AppEntry("a", "A", Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)))
        val drag = HomeDragState()
        val tile = with(compose.density) { Rect(16.dp.roundToPx(), 32.dp.roundToPx(), 76.dp.roundToPx(), 92.dp.roundToPx()) }
        IconBounds.update(folder.id, tile)
        val previous = TwinMotion.v2
        TwinMotion.use(true)
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                CompositionLocalProvider(LocalSolidGlass provides true, LocalFolderLook provides FolderLook(columns = 0)) {
                    FolderPanel(folder, apps, drag, 0, emptyList(), emptyList(), {},
                        onRename = {}, onLaunch = { _, _ -> }, onMoveOut = { _, _ -> })
                }
            }
            val title = compose.onNodeWithTag("folder-name")
            val card = compose.onNodeWithTag("folder-panel-content")
            compose.mainClock.advanceTimeBy(208)
            compose.waitForIdle()
            val movingTitle = title.fetchSemanticsNode().boundsInRoot
            val movingCard = card.fetchSemanticsNode().boundsInRoot
            assertTrue("title=$movingTitle card=$movingCard", movingTitle.bottom < movingCard.top)
            compose.mainClock.advanceTimeBy(600)
            compose.waitForIdle()
            val openTitle = title.fetchSemanticsNode().boundsInRoot
            val openCard = card.fetchSemanticsNode().boundsInRoot
            assertTrue(movingCard.width < openCard.width)
            assertTrue(movingTitle.height / openTitle.height > movingCard.width / openCard.width)
            assertEquals(with(compose.density) { 26.dp.toPx() }, openTitle.left - openCard.left, 1f)
        } finally {
            compose.mainClock.autoAdvance = true
            TwinMotion.use(previous)
        }
    }

    private fun openForEditing(
        columns: Int,
        ids: List<String>,
        missing: String? = null,
        reduceMotion: Boolean = false,
        onCarryStart: (() -> Unit)? = null,
        onCarryFinish: (Boolean) -> Unit = {},
    ): androidx.compose.runtime.State<HomeLayout> {
        val folder = FolderEntry(newFolderId(), "Daily", ids)
        val layout = mutableStateOf(HomeLayout(listOf(folder.id), emptyList(), folders = listOf(folder)))
        val apps = folder.appIds.filterNot { it == missing }.associateWith { id ->
            AppEntry(id, id.uppercase(), Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888))
        }
        val drag = HomeDragState()
        compose.setContent {
            CompositionLocalProvider(LocalSolidGlass provides true, LocalReduceMotion provides reduceMotion,
                LocalFolderLook provides FolderLook(columns = columns)) {
                FolderPanel(layout.value.folders.single(), apps, drag, 0, emptyList(), emptyList(), {},
                    onRename = {}, onLaunch = { _, _ -> }, onMoveOut = { _, _ -> },
                    onReorder = { id, target -> layout.value = moveFolderApp(layout.value, folder.id, id, target) },
                    onCarryStart = onCarryStart, onCarryFinish = { cancelled ->
                        onCarryFinish(cancelled)
                        drag.clear()
                        drag.landing.drop()
                    })
            }
        }
        compose.onNodeWithTag("folder-child-a").performSemanticsAction(SemanticsActions.OnLongClick) { it() }
        compose.onNodeWithText("Edit Home Screen").performClick()
        // Edit mode carries no Done button any more (27.b.8.12.47): closing the folder leaves it.
        compose.onNodeWithTag("folder-edit-done").assertDoesNotExist()
        return layout
    }

    @Test fun edgeSlideFinishesAfterLeavingTheBandAndDroppingMidTurn() = checkSlide(false)

    @Test fun reducedMotionMovesDirectlyToTheIncomingPage() = checkSlide(true)

    private fun checkSlide(reduceMotion: Boolean) {
        val ids = ('a'..'r').map { it.toString() }
        val layout = openForEditing(0, ids, reduceMotion = reduceMotion)
        val panel = compose.onNodeWithTag("folder-panel")
        val origin = panel.fetchSemanticsNode().boundsInRoot.topLeft
        val card = compose.onNodeWithTag("folder-panel-content").fetchSemanticsNode().boundsInRoot
        fun center(id: String) = compose.onNodeWithTag("folder-child-$id").fetchSemanticsNode().boundsInRoot.center
        val first = center("a")
        val from = first - origin
        compose.mainClock.autoAdvance = false
        try {
            panel.performTouchInput { down(from); moveTo(Offset(card.right - origin.x - 2f, from.y)) }
            compose.mainClock.advanceTimeBy(FOLDER_TURN_MS + FOLDER_SLIDE_MS / 2)
            // B..J fill page one. K leads page two, moving in from the right.
            val incoming = center("k").x
            if (reduceMotion) assertEquals(first.x, incoming, 2f)
            else assertTrue("K must be between its starting and resting positions: $incoming",
                incoming > first.x + 2f && incoming < card.right)
            compose.runOnIdle { assertEquals(ids, layout.value.folders.single().appIds) }
            panel.performTouchInput { moveTo(Offset(card.center.x - origin.x, from.y)); up() }
            compose.mainClock.advanceTimeBy(FOLDER_SLIDE_MS + FOLDER_TURN_MS)
            assertEquals(first.x, center("k").x, 2f)
            assertEquals(card.center.x, center("a").x, 2f)
            compose.runOnIdle {
                assertEquals(ids.drop(1).toMutableList().apply { add(10, "a") }, layout.value.folders.single().appIds)
            }
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test fun pickingUpAfterALongPressDismissesTheFolderMenu() {
        openForEditing(0, listOf("a", "b", "c"))
        val panel = compose.onNodeWithTag("folder-panel")
        val origin = panel.fetchSemanticsNode().boundsInRoot.topLeft
        val source = compose.onNodeWithTag("folder-child-a")
        val from = source.fetchSemanticsNode().boundsInRoot.center - origin
        val to = compose.onNodeWithTag("folder-child-c").fetchSemanticsNode().boundsInRoot.center - origin
        panel.performTouchInput { down(from) }
        source.performSemanticsAction(SemanticsActions.OnLongClick) { it() }
        compose.onNodeWithText("Edit Home Screen").assertExists()
        panel.performTouchInput { moveTo(to) }
        compose.onNodeWithText("Edit Home Screen").assertDoesNotExist()
        panel.performTouchInput { cancel() }
    }

    @Test fun holdingJustBeyondEitherSideMovesBetweenPagesInOneGesturePerDrop() {
        val ids = ('a'..'j').map { it.toString() }
        var carries = 0
        val layout = openForEditing(0, ids, onCarryStart = { carries++ })
        val panel = compose.onNodeWithTag("folder-panel")
        val origin = panel.fetchSemanticsNode().boundsInRoot.topLeft
        val card = compose.onNodeWithTag("folder-panel-content").fetchSemanticsNode().boundsInRoot
        fun source() = compose.onNodeWithTag("folder-child-a").fetchSemanticsNode().boundsInRoot.center - origin
        val from = source()
        val overshoot = with(compose.density) { 8.dp.toPx() }
        val right = Offset(card.right - origin.x + overshoot, from.y)
        val left = Offset(card.left - origin.x - overshoot, from.y)

        panel.performTouchInput { down(from); moveTo(right) }
        compose.mainClock.advanceTimeBy(FOLDER_TURN_MS + FOLDER_SLIDE_MS + 100)
        compose.runOnIdle { assertEquals(ids, layout.value.folders.single().appIds) }
        // No further move event. The finger lifts over the empty tail of page two.
        panel.performTouchInput { up() }
        compose.runOnIdle { assertEquals(ids.drop(1) + "a", layout.value.folders.single().appIds) }

        val back = source()
        panel.performTouchInput { down(back); moveTo(left) }
        compose.mainClock.advanceTimeBy(FOLDER_TURN_MS + FOLDER_SLIDE_MS + 100)
        panel.performTouchInput { moveTo(Offset(card.center.x - origin.x, from.y)); up() }
        compose.runOnIdle {
            assertEquals(listOf("b", "a") + ids.drop(2), layout.value.folders.single().appIds)
            assertEquals(0, carries)
        }
    }

    @Test fun continuousHoldCrossesTwoPagesAndPreservesAnUnresolvedId() {
        val ids = listOf("a", "missing") + ('b'..'s').map { it.toString() }
        val layout = openForEditing(0, ids, missing = "missing")
        val panel = compose.onNodeWithTag("folder-panel")
        val origin = panel.fetchSemanticsNode().boundsInRoot.topLeft
        val card = compose.onNodeWithTag("folder-panel-content").fetchSemanticsNode().boundsInRoot
        fun center(id: String) = compose.onNodeWithTag("folder-child-$id").fetchSemanticsNode().boundsInRoot.center - origin
        val from = center("a")
        assertEquals(card.center.x - origin.x, center("b").x, 2f)
        panel.performTouchInput { down(from); moveTo(Offset(card.right - origin.x - 2f, from.y)) }
        compose.mainClock.advanceTimeBy(2 * FOLDER_TURN_MS + FOLDER_SLIDE_MS + 100)
        panel.performTouchInput { up() }
        compose.runOnIdle { assertEquals(ids.drop(1) + "a", layout.value.folders.single().appIds) }
    }

    @Test fun cancelledEdgeHoldDoesNotTurnOrDropAndMovingFartherOutCarriesOnce() {
        val ids = ('a'..'j').map { it.toString() }
        var starts = 0
        val finishes = mutableListOf<Boolean>()
        val layout = openForEditing(0, ids, onCarryStart = { starts++ }, onCarryFinish = { finishes.add(it) })
        val panel = compose.onNodeWithTag("folder-panel")
        val origin = panel.fetchSemanticsNode().boundsInRoot.topLeft
        val card = compose.onNodeWithTag("folder-panel-content").fetchSemanticsNode().boundsInRoot
        val from = compose.onNodeWithTag("folder-child-a").fetchSemanticsNode().boundsInRoot.center - origin
        val edge = Offset(card.right - origin.x - 2f, from.y)
        panel.performTouchInput { down(from); moveTo(edge); cancel() }
        compose.mainClock.advanceTimeBy(FOLDER_TURN_MS + FOLDER_SLIDE_MS + 100)
        compose.runOnIdle {
            assertEquals(ids, layout.value.folders.single().appIds)
            assertEquals(0, starts)
        }
        val outside = Offset(from.x, card.bottom - origin.y + 20f)
        panel.performTouchInput { down(from); moveTo(edge); moveTo(outside); up() }
        compose.runOnIdle {
            assertEquals(1, starts)
            assertEquals(listOf(false), finishes)
            assertEquals(ids, layout.value.folders.single().appIds)
        }
    }

    private fun checkReorder(columns: Int) {
        val layout = openForEditing(columns, listOf("a", "b", "c"))
        val panel = compose.onNodeWithTag("folder-panel")
        val origin = panel.fetchSemanticsNode().boundsInRoot.topLeft
        val from = compose.onNodeWithTag("folder-child-a").fetchSemanticsNode().boundsInRoot.center - origin - Offset(8f, 8f)
        val to = compose.onNodeWithTag("folder-child-c").fetchSemanticsNode().boundsInRoot.center - origin
        val b = compose.onNodeWithTag("folder-child-b")
        val bBefore = b.fetchSemanticsNode().boundsInRoot.center.x
        panel.performTouchInput { down(from); moveTo(to, 250) }
        compose.waitForIdle()
        val bPreview = b.fetchSemanticsNode().boundsInRoot.center.x
        assertTrue("The intervening icon should shift while the finger remains down", bPreview < bBefore)
        compose.runOnIdle { assertEquals(listOf("a", "b", "c"), layout.value.folders.single().appIds) }
        panel.performTouchInput { up() }
        compose.runOnIdle { assertEquals(listOf("b", "c", "a"), layout.value.folders.single().appIds) }
        assertEquals(bPreview, b.fetchSemanticsNode().boundsInRoot.center.x, 2f)

        compose.runOnIdle {
            assertEquals(listOf("b", "c", "a"), layout.value.folders.single().appIds)
        }
    }
}
