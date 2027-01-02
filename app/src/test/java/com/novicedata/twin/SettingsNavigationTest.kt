package com.novicedata.twin

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * Settings' Back: what it says, and where it lands. It used to know four parents by name, so a page under General said
 * "‹ Twin" and went to General, and in two columns the pages under General had no Back at
 * all. And one scroll served every page, reset on any move, so Back always landed at the top of the list.
 */
class SettingsNavigationTest {
    @Before fun forget() = SettingsMemory.pageScroll.clear()

    @Test fun `General has only the five retained destinations`() {
        val pages = setOf(CustomizationPage.SOFTWARE_UPDATE, CustomizationPage.BACKUP, CustomizationPage.ADVANCED,
            CustomizationPage.HELP, CustomizationPage.PERMISSIONS)
        assertEquals(pages, CustomizationPage.entries.filter { it.root == CustomizationPage.GENERAL && it != CustomizationPage.GENERAL }.toSet())
        assertEquals(pages, SettingsIndex.map { it.third }.filter { it.parent == CustomizationPage.GENERAL }.toSet())
    }

    @Test fun `Settings and Spotlight point directly at the retained General actions`() {
        fun rows(page: CustomizationPage) = SettingsRows.filter { it.second == page }.map { it.first }.toSet()
        assertEquals(setOf(R.string.check_for_updates), rows(CustomizationPage.SOFTWARE_UPDATE))
        assertEquals(setOf(R.string.save_backup, R.string.save_backup_to_files, R.string.restore_from_backup),
            rows(CustomizationPage.BACKUP))
        assertEquals(setOf(R.string.report_a_bug), rows(CustomizationPage.HELP))
        assertEquals(setOf(R.string.home_app, R.string.notification_access, R.string.gestures_service_accessibility,
            R.string.do_not_disturb_access, R.string.usage_access_optional,
            R.string.contacts, R.string.digital_assistant), rows(CustomizationPage.PERMISSIONS))
        assertEquals(setOf(R.string.crash_reports, R.string.share_latest, R.string.share_diagnostics, R.string.copy_diagnostics,
            R.string.performance_log, R.string.performance_start, R.string.performance_stop, R.string.performance_copy,
            R.string.performance_share), rows(CustomizationPage.ADVANCED))
    }

    @Test fun `search reaches only the remaining wallpaper controls and still finds dock width`() {
        val entries = SettingsEntries.filter { it.third == CustomizationPage.WALLPAPER }.map { it.first }.toSet()
        assertEquals(setOf(R.string.wallpaper_appearance, R.string.wallpaper_copy, R.string.blur_wallpaper_copy,
            R.string.save_blurred_wallpapers, R.string.twin_wallpaper_pick_cover, R.string.twin_wallpaper_pick_portrait,
            R.string.twin_wallpaper_pick_landscape, R.string.twin_wallpaper_use_system, R.string.status_ring_color), entries)
        assertEquals(CustomizationPage.HOME, SettingsEntries.single { it.first == R.string.width }.third)
    }

    @Test fun `Back names the page it returns to`() {
        assertEquals(R.string.general, settingsBackLabel(CustomizationPage.SOFTWARE_UPDATE, columns = 1))
        assertEquals(R.string.tweak_library, settingsBackLabel(CustomizationPage.LIBRARY_TWEAK, columns = 1))
        assertEquals(R.string.twin, settingsBackLabel(CustomizationPage.GENERAL, columns = 1))
        assertNull("the list has nowhere to go back to", settingsBackLabel(CustomizationPage.OVERVIEW, columns = 1))
    }

    @Test fun `in two columns every page under another gets a Back, and a top-level page none`() {
        for (page in CustomizationPage.entries.filter { it.parent != CustomizationPage.OVERVIEW })
            assertEquals("$page", page.parent.title, settingsBackLabel(page, columns = 2))
        // The list beside it is what Back would return to, and it's already on screen.
        assertNull(settingsBackLabel(CustomizationPage.GENERAL, columns = 2))
        assertNull(settingsBackLabel(CustomizationPage.OVERVIEW, columns = 2))
    }

    @Test fun `in three columns the page Back would return to is the middle one, so there is no Back`() {
        assertNull(settingsBackLabel(CustomizationPage.SOFTWARE_UPDATE, columns = 3))
        assertNull(settingsBackLabel(CustomizationPage.TWEAK, columns = 3))
    }

    @Test fun `Back lands where the page was left, and a page opened again starts at its top`() = runBlocking {
        val scroll = SettingsScroll(CustomizationPage.OVERVIEW, 0)
        scroll.state.scrollTo(900)                                      // down the list to General
        scroll.show(CustomizationPage.GENERAL).scrollTo(240)            // and down General to Software Update
        assertEquals(0, scroll.show(CustomizationPage.SOFTWARE_UPDATE).value)
        assertEquals(240, scroll.show(CustomizationPage.GENERAL).value)  // Back
        assertEquals(900, scroll.show(CustomizationPage.OVERVIEW).value) // Back again
        assertEquals(0, scroll.show(CustomizationPage.GENERAL).value)    // opened anew from the list
    }

    @Test fun `a page reached any other way starts at its top`() = runBlocking {
        val scroll = SettingsScroll(CustomizationPage.TWEAKS, 0)
        scroll.state.scrollTo(500)
        assertEquals(0, scroll.show(CustomizationPage.HOME).value)      // from the sidebar, beside the list
        assertEquals(0, scroll.show(CustomizationPage.TWEAKS).value)    // and back to it the same way: not Back
    }
}
