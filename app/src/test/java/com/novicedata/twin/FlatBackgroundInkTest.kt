package com.novicedata.twin

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlatBackgroundInkTest {
    @Test fun `dark ink has at least 4_5 to 1 contrast on the flat background`() {
        val ink = homeInkFor(wallpaperPrefersDarkText = true)
        assertTrue(contrastRatio(ink.primary.luminance(), FLAT_BACKGROUND_LIGHT.luminance()) >= 4.5f)
    }

    @Test fun `an unknown wallpaper tone still means white`() {
        assertFalse(homeInkFor(WallpaperTone().prefersDarkText).dark)
    }
}
