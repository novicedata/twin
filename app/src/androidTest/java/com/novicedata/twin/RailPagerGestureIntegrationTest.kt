package com.novicedata.twin

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

/** Coverage for fixed controls that live outside the pager's own layout bounds. */
class RailPagerGestureIntegrationTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules = org.junit.rules.RuleChain.outerRule(WithoutNativeFeed()).around(compose)

    private fun readyOnLastHomePage(): String {
        check(android.os.Build.HARDWARE in listOf("ranchu", "goldfish"))
        compose.waitUntil(15_000) {
            !ViewModelProvider(compose.activity)[LauncherModel::class.java].state.value.loading
        }
        compose.openFarRightWidgetPage()
        compose.waitForIdle()
        compose.onNodeWithTag("app-pager").performTouchInput { swipeRight() }
        compose.waitForIdle()
        return page().also { assertTrue(it.startsWith("Home page")) }
    }

    private fun page() = compose.onNodeWithTag("app-pager").fetchSemanticsNode()
        .config[SemanticsProperties.StateDescription]

    private fun dockIconTag(): String {
        val id = ViewModelProvider(compose.activity)[LauncherModel::class.java].state.value.dock
            .firstNotNullOfOrNull { it }
        checkNotNull(id) { "The pager gesture fixture needs one dock app" }
        return "dock-icon-$id"
    }

    private fun swipeOn(tag: String, deltaFraction: Float, reverseFraction: Float = 0f) {
        compose.onNodeWithTag(tag).performTouchInput {
            val start = center
            down(start)
            repeat(12) { step ->
                moveTo(start + Offset(width * deltaFraction * (step + 1) / 12f, 0f), 20)
            }
            repeat(12) { step ->
                moveTo(start + Offset(width * (deltaFraction + reverseFraction * (step + 1) / 12f), 0f), 20)
            }
            up()
        }
        compose.waitForIdle()
    }

    @Test fun dockAndRightRailShareHeldReversalAndOnePagePaging() {
        val home = readyOnLastHomePage()

        // A long held reversal on the fixed dock returns to its anchor.
        swipeOn("dock", deltaFraction = -.8f, reverseFraction = .72f)
        assertEquals(home, page())

        // A full-strength swipe reaches only the adjacent page. This half used to begin on the
        // rail's Search button; that button is gone (27.b.8.7.1), so it begins on the page itself.
        swipeOn("app-pager", deltaFraction = -3f)
        assertEquals("Widgets", page())
    }

    @Test fun dockLongPressDragStillOwnsItsHeldPointer() {
        val home = readyOnLastHomePage()
        val model = ViewModelProvider(compose.activity)[LauncherModel::class.java]
        val beforeLayout = model.state.value.layout
        val beforeWidgetBindings = model.state.value.widgetPlacements.map { it.slot to it.id }
        val icon = compose.onNodeWithTag(dockIconTag())
        icon.performTouchInput {
            val start = center
            down(start)
            advanceEventTime(700)
            moveTo(start + Offset(width * .35f, 0f), 30)
            moveTo(start, 30)
            up()
        }
        compose.waitForIdle()
        assertEquals(home, page())
        icon.assertExists()
        assertEquals(beforeLayout, model.state.value.layout)
        assertEquals(beforeWidgetBindings, model.state.value.widgetPlacements.map { it.slot to it.id })
    }

    @Test fun homeSwipeDownOpensSpotlight() {
        readyOnLastHomePage()
        compose.onNodeWithTag("app-pager").performTouchInput {
            swipe(center, center + Offset(0f, height * .3f))
        }
        compose.runOnIdle { assertTrue(compose.activity.spotlightVisible.value) }
    }

    @Test fun googleSearchSettingStaysAndNoRailSearchButtonStands() {
        readyOnLastHomePage()
        compose.onNodeWithTag("settings").assertDoesNotExist()
        compose.openHomeCustomization()
        compose.onNodeWithTag("customization-gestures").performClick()
        compose.onNodeWithTag("google-search-switch").assertExists()
        compose.onNodeWithContentDescription("Close customization").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("google-search-switch").assertDoesNotExist()

        // The rail's Search button is gone (27.b.8.7.1) — the setting above now serves only the
        // page strip's search pill, and no "search" node stands at the rail's foot any more.
        compose.onNodeWithTag("search").assertDoesNotExist()
    }
}
