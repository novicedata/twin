package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Test

class GlassSettingsTest {
    @Test fun `Classic keeps the material strengths and the original wallpaper blend`() {
        assertEquals(.26f, GlassLook.CLASSIC.widget, 0f)
        assertEquals(.33f, GlassLook.CLASSIC.rail, 0f)
        assertEquals(.16f, GlassLook.CLASSIC.outline, 0f)
        assertEquals(.50f, GlassLook.WALLPAPER_TINT, 0f)
        assertEquals(.28f, GlassLook.TINT_AMOUNT, .001f)
    }

    @Test fun `Android high contrast still makes glass nearly solid`() {
        val solid = GlassLook.HIGH_CONTRAST
        assertEquals(.9f, solid.widget, 0f)
        assertEquals(.45f, solid.outline, 0f)
        assertEquals(.9f, solid.rail, 0f)
    }
}
