package com.novicedata.twin

import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val FOLDER_TURN_MS = 500L
internal const val FOLDER_SLIDE_MS = 260

internal class FolderReorderCell {
    // Pager placement changes every frame. Resolve window bounds only on input.
    var coordinates: LayoutCoordinates? = null
    var iconCoordinates: LayoutCoordinates? = null
    val bounds get() = coordinates?.takeIf { it.isAttached }?.boundsInWindow() ?: Rect.Zero
    val icon get() = iconCoordinates?.takeIf { it.isAttached }?.boundsInWindow() ?: Rect.Zero
}

/** Owned by the card so the pager can dispose the entire source page during a drag. */
internal class FolderDrag(val index: Int, val app: AppEntry, val cell: Rect, down: Offset) {
    val grab = down - cell.topLeft
    var pointer = down
    // Even when we return to the source page its old cells may be gone.
    var turned = false
    var offset by mutableStateOf(Offset.Zero)
    var target by mutableStateOf<Int?>(null)
}

// Include a little overshoot on either side, even on the first and last pages.
// Vertical exits and a deliberate move past the side band still hand off to Home.
internal fun folderDragOutside(point: Offset, card: Rect, overshoot: Float): Boolean =
    point.y < card.top || point.y >= card.bottom ||
        point.x < card.left - overshoot || point.x > card.right + overshoot

internal fun folderDragEdge(point: Offset, card: Rect, band: Float, rtl: Boolean): Int {
    val direction = when {
        point.x <= card.left + band -> -1
        point.x >= card.right - band -> 1
        else -> 0
    }
    return if (rtl) -direction else direction
}

/** The same 3 × 3 hit areas on every page, including its margins and empty tail.
 * This also works immediately after a turn, before the new cells report coordinates. */
internal fun folderPageTarget(point: Offset, card: Rect, page: Int, lastIndex: Int, rtl: Boolean): Int {
    val row = ((point.y - card.top) * 3 / card.height).toInt().coerceIn(0, 2)
    val physical = ((point.x - card.left) * 3 / card.width).toInt().coerceIn(0, 2)
    val column = if (rtl) 2 - physical else physical
    return (page * FOLDER_PAGE_SIZE + row * 3 + column).coerceAtMost(lastIndex)
}

@Composable
internal fun Modifier.folderDragInput(
    folder: FolderEntry,
    members: List<AppEntry>,
    cells: Map<Int, FolderReorderCell>,
    cardBounds: () -> Rect,
    pager: PagerState?,
    drag: HomeDragState,
    homePage: Int,
    onPickup: (FolderDrag?) -> Unit,
    onReorder: (String, Int) -> Unit,
    onCarryStart: (() -> Unit)?,
    onCarryFinish: (Boolean) -> Unit,
): Modifier {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reorder by rememberUpdatedState(onReorder)
    val startCarry by rememberUpdatedState(onCarryStart)
    val finishCarry by rememberUpdatedState(onCarryFinish)
    fun toHome(point: Offset) = point - drag.landing.rootInWindow + drag.rootOrigin

    return pointerInput(folder, members, pager, rtl, reduceMotion) {
        val band = 30.dp.toPx()
        val overshoot = if (pager == null) 0f else 24.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val card = cardBounds()
            if (card.isEmpty || drag.active) return@awaitEachGesture
            val initial = down.position + card.topLeft
            val (index, cell) = cells.entries.firstOrNull { (i, cell) ->
                (pager == null || i / FOLDER_PAGE_SIZE == pager.currentPage) && cell.bounds.contains(initial)
            } ?: return@awaitEachGesture
            val app = members.getOrNull(index) ?: return@awaitEachGesture
            val icon = cell.icon.takeUnless { it.isEmpty } ?: return@awaitEachGesture

            // Observe slop before the nested pager/grid can claim the movement. A tap
            // (including the minus button) or a long press still goes to the child.
            var change = down
            while ((change.position - down.position).getDistance() <= viewConfiguration.touchSlop) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                change = event.changes.singleOrNull() ?: return@awaitEachGesture
                if (change.id != down.id || !change.pressed || change.isConsumed) return@awaitEachGesture
            }
            val held = FolderDrag(index, app, cell.bounds, initial)
            onPickup(held)
            haptic.perform(TwinHaptic.PickedUp)
            var edge = 0
            // Commit the drop page at the end of the hold. PagerState.currentPage
            // changes halfway through a slide, even for a stationary finger.
            var dropPage = index / FOLDER_PAGE_SIZE
            var turn: Job? = null
            var slide: Job? = null
            var carrying = false
            var cancelled = true
            try {
                while (true) {
                    val point = change.position + card.topLeft
                    val outside = folderDragOutside(point, card, overshoot)
                    val direction = if (pager == null || carrying || outside || !change.pressed) 0
                        else folderDragEdge(point, card, band, rtl)
                    if (edge != direction) {
                        edge = direction
                        turn?.cancel()
                        // Only an edge transition schedules work. A steady finger can
                        // turn several pages without another move event or frame loop.
                        if (pager != null && direction != 0) turn = scope.launch {
                            while (dropPage + direction in 0 until pager.pageCount) {
                                delay(FOLDER_TURN_MS)
                                // Leaving the band cancels only the timer. Finish a committed
                                // slide even on release, and never overlap turns at slow speeds.
                                slide?.join()
                                val next = dropPage + direction
                                if (next !in 0 until pager.pageCount) break
                                dropPage = next
                                held.turned = true
                                held.target = folderPageTarget(held.pointer, card, next, members.lastIndex, rtl)
                                    .takeUnless { it == index }
                                slide = scope.launch {
                                    if (reduceMotion) pager.scrollToPage(next)
                                    else pager.animateScrollToPage(next, animationSpec = tween(FOLDER_SLIDE_MS))
                                }
                            }
                        }
                    }
                    if (!carrying) {
                        val carry = startCarry
                        if (outside && carry != null) {
                            val pickup = Rect(toHome(icon.topLeft), icon.size)
                            drag.source = DragRegion(DropTarget.Library(app.id), pickup, app.id, homePage, folderId = folder.id)
                            drag.origin = toHome(initial)
                            drag.originPage = homePage
                            drag.moved = true
                            drag.landing.begin(scope, pickup.translate(-drag.rootOrigin), drag.origin - drag.rootOrigin, reduceMotion)
                            held.target = null
                            carrying = true
                            carry()
                        } else {
                            held.pointer = point
                            held.offset = change.position - held.grab
                            val target = when {
                                outside -> null
                                pager != null -> folderPageTarget(point, card, dropPage, members.lastIndex, rtl)
                                else -> cells.entries.firstOrNull { it.value.bounds.contains(point) }?.key
                            }
                            held.target = target?.takeUnless { it == index }
                        }
                    }
                    if (carrying) {
                        drag.pointer = toHome(point)
                        drag.track(change.uptimeMillis, drag.pointer)
                    }
                    change.consume()
                    if (!change.pressed) {
                        cancelled = false
                        if (!carrying) held.target?.let { target ->
                            // Unresolved IDs still have a place in storage.
                            val savedIndex = if (members.size == folder.appIds.size) target
                                else folder.appIds.indexOf(members[target].id)
                            reorder(app.id, savedIndex)
                            haptic.perform(TwinHaptic.Commit)
                        }
                        break
                    }
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val next = event.changes.firstOrNull { it.id == down.id }
                    if (dragEnding(next, event.changes.any { it.id != down.id && it.pressed }) == true) break
                    change = next ?: break
                }
            } finally {
                turn?.cancel()
                onPickup(null)
                if (carrying) finishCarry(cancelled)
            }
        }
    }
}
