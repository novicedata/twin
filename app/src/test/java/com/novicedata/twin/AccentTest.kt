package com.novicedata.twin

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test

class AccentTest {
    /** WCAG 2.2 relative luminance, so the numbers here are the ones a contrast checker reports. */
    private fun luminance(color: Color): Double {
        fun channel(v: Float): Double {
            val c = v.toDouble()
            return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return .2126 * channel(color.red) + .7152 * channel(color.green) + .0722 * channel(color.blue)
    }

    private fun contrast(a: Color, b: Color): Double {
        val high = maxOf(luminance(a), luminance(b))
        val low = minOf(luminance(a), luminance(b))
        return (high + .05) / (low + .05)
    }

    @Test fun `teal stays readable behind white text and on dark surfaces`() {
        val teal = TwinAccents.Teal
        assertTrue(contrast(Color.White, teal.fill) >= 4.5)
        assertTrue(contrast(teal.ink, TwinColors.SheetSurface) >= 4.5)
        assertTrue(contrast(teal.ink, TwinColors.MenuSurface) >= 4.5)
    }
}
