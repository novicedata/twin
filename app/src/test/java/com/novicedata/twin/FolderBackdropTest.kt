package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What sits behind an open folder: a light veil over the blurred field, and a glass card the field shows through. */
class FolderBackdropTest {
    @Test fun homeFieldTracksThePanelThroughReversalsAndCarry() {
        val owner = Any()
        var progress = 0f
        var carry = 1f
        val release = FolderBlur.register(owner, homeFolder = true, carryFade = { carry }) { progress }
        try {
            assertTrue(FolderBlur.isHome(owner))
            for (level in listOf(0f, .1f, .2f, .5f, 1f, .65f, 1f, .5f, .3f, .2f, .1f, 0f)) {
                progress = level
                assertEquals(level, FolderBlur.level(owner), 0f)
                if (level > 0f && level < 1f) assertTrue(FolderBlur.homeAlpha(owner, false) > level)
                assertEquals(FolderBackdrop.blurLevel(level, false), FolderBlur.homeAlpha(owner, false), 0f)
                assertEquals(0f, FolderBlur.homeAlpha(owner, true), 0f)
            }
            progress = .5f
            val halfway = FolderBlur.homeAlpha(owner, false)
            assertTrue(halfway > .9f && halfway < 1f)
            carry = .25f
            assertEquals(halfway * carry, FolderBlur.homeAlpha(owner, false), 0f)
            assertEquals(.125f, FolderBlur.level(owner), 0f)
            progress = 1f
            carry = .25f
            assertEquals(.25f, FolderBlur.level(owner), 0f)
        } finally {
            release()
        }
        assertEquals(0f, FolderBlur.level(owner), 0f)
        assertEquals(0f, FolderBlur.homeAlpha(owner, false), 0f)
    }

    @Test fun fallbackDimStaysAtTenPercentIndependentlyOfTheWallpaper() {
        assertEquals(.9f, 1f - FolderBackdrop.scrimAlpha(solid = false), .001f)
        assertEquals(.1f, FolderBackdrop.scrim(solid = false).alpha, 1f / 255f)
        assertTrue(FolderBackdrop.scrimAlpha(solid = false) < TwinGlass.scrim.alpha)
    }

    @Test fun panelAndTileTransmitDifferentSharesOfTheSameSource() {
        val alpha = GlassLab.BAKED_FOLDER_PANEL_TINT_ALPHA
        assertEquals(.72f, 1f - alpha, .001f)
        assertEquals(37f, 255f * alpha * FolderGlass.PANEL_TINT.red, .5f)
        val icon = FolderGlass.ICON_TINT
        assertEquals(.85f, 1f - icon.alpha, .002f)
        assertEquals(27f, 255f * icon.alpha * icon.red, .5f)
        assertEquals(9f, 255f * FolderGlass.FIELD_TINT.alpha * FolderGlass.FIELD_TINT.red, .5f)
        assertEquals(14f, FolderGlass.FALLBACK_BLUR_DP, 0f)
    }

    @Test fun railAndLibraryKeepTheirOwnLensAndLighting() {
        assertEquals(8f, GlassLab.BAKED_BAND_DP, 0f)
        assertEquals(80f, GlassLab.BAKED_STRENGTH_DP, 0f)
        assertEquals(.17f, TWIN_RAIL_TINT_ALPHA, 0f)
        assertEquals(.88f, GlassLab.BAKED_GLOW_STRENGTH, 0f)
        assertEquals(20f, FolderGlass.PANEL_BAND_DP, 0f)
        assertEquals(60f, FolderGlass.PANEL_STRENGTH_DP, 0f)
        assertEquals(12f, 60f * FolderGlass.ICON_BAND_FRACTION, .01f)
        assertEquals(21.6f, 60f * FolderGlass.ICON_STRENGTH_FRACTION, .01f)
    }

    @Test fun withoutBlurTheDimIsStronger() {
        assertTrue(FolderBackdrop.scrimAlpha(solid = true) > FolderBackdrop.scrimAlpha(solid = false))
    }

    @Test fun dimNeverFullyHidesHome() {
        assertTrue(FolderBackdrop.scrimAlpha(solid = true) < 1f)
    }

    @Test fun cardIsSolidUnderReduceTransparency() {
        assertEquals(1f, FolderBackdrop.cardAlpha(solid = true), 0f)
        assertEquals(1f, FolderBackdrop.card(solid = true).alpha, 0f)
    }

    @Test fun glassCardIsTranslucentOverTheField() {
        // The card is a white frost over the blurred field (27.b.8.7.76), struck off the Duo's
        // own folder: its panel stands brighter than the field behind it, where Twin's dark
        // tint at .55 (27.b.8.7.74) read inverted against it. The one measure is .27 of white
        // (27.b.8.7.79), struck evenly off the panel's own readings — .25 at its foot, .29 at
        // its head: the scene's tones come through it, so it stands well under the generic
        // card's fill.
        val a = FolderBackdrop.cardAlpha(solid = false)
        assertEquals(.27f, a, 0f)
        assertTrue(a < TwinGlass.card.alpha)
        val c = FolderBackdrop.card(solid = false)
        assertEquals(1f, c.red, 0f); assertEquals(1f, c.green, 0f); assertEquals(1f, c.blue, 0f)
        assertEquals(FolderBackdrop.CARD, c.alpha, 1f / 255f)
        // The category folder's card is the same frost, on its own surface when solid.
        val s = FolderBackdrop.sheetCard(solid = false)
        assertEquals(1f, s.red, 0f); assertEquals(1f, s.green, 0f); assertEquals(1f, s.blue, 0f)
        assertEquals(1f, FolderBackdrop.sheetCard(solid = true).alpha, 0f)
    }

    @Test fun plainCardFrostStandsFlatAtTheHeadsShare() {
        // 27.b.8.7.83, the owner's word against the Duo: a flat .27 read duller than the Duo's
        // panel, whose head stands brighter than its foot, so the plain fill fell as a gradient,
        // brighter at its head. The whole fall stood lower since 27.b.8.7.84, at the owner's
        // word that the Duo's panel stands more transparent: .22 at the head to .12 at the foot.
        // The picture path the .83 build laid beside the gradient — a lighter veil over the
        // panel's own picture — is gone with the picture in 27.b.8.7.86, and the gradient is
        // the only glass fill again. The fall itself goes in 27.b.8.7.92, at the word that took
        // the foot's light in 27.b.8.7.89 — the head's every value at the foot whole — so the
        // foot's stop reads the head's .22 and the frost stands flat end to end.
        assertEquals(.22f, FolderBackdrop.CARD_TOP, 0f)
        assertEquals(.22f, FolderBackdrop.CARD_BOTTOM, 0f)
        assertTrue(FolderBackdrop.CARD > FolderBackdrop.CARD_TOP)
        assertEquals(FolderBackdrop.CARD_TOP, FolderBackdrop.CARD_BOTTOM, 0f)
        assertEquals(.22f, (FolderBackdrop.CARD_TOP + FolderBackdrop.CARD_BOTTOM) / 2f, 1f / 255f)
    }

    @Test fun panelHasANarrowSideGrooveAndLightAtBothEnds() {
        assertEquals(.12f, FolderBackdrop.PANEL_TRIM_TOP_ALPHA, 0f)
        assertEquals(8f, FolderBackdrop.PANEL_TRIM_TOP_LENGTH_DP, 0f)
        assertEquals(.5f, FolderBackdrop.PANEL_TRIM_LINE_WIDTH_DP, 0f)
        assertEquals(.60f, FolderBackdrop.PANEL_TRIM_LINE_SIDE_ALPHA, 0f)
        assertEquals(0f, FolderBackdrop.PANEL_TRIM_LINE_BOTTOM_ALPHA, 0f)
        assertEquals(1.5f, FolderBackdrop.PANEL_TRIM_CORE_LENGTH_DP, 0f)
        assertEquals(.07f, FolderBackdrop.SHEEN_TOP, 0f)
        assertEquals(.55f, FolderBackdrop.SHEEN_END, 0f)
        assertTrue(FolderBackdrop.SHEEN_TOP < FolderBackdrop.CARD)
    }

    @Test fun panelLightDefaultsAreSpecificToTheFolder() {
        assertEquals(.38f, GlassLab.BAKED_PANEL_TOP_LIGHT, 0f)
        assertEquals(.66f, GlassLab.BAKED_PANEL_FAN_STRENGTH, 0f)
        assertEquals(1f, GlassLab.BAKED_PANEL_GLOW_STRENGTH, 0f)
        val recipe = GlassRecipe(GlassLab.BAKED_BLUR_DP, GlassLab.BAKED_BAND_DP, GlassLab.BAKED_STRENGTH_DP, null)
        assertEquals(GlassLab.BAKED_PANEL_TOP_LIGHT, recipe.panelTopLight, 0f)
        assertEquals(GlassLab.BAKED_PANEL_FAN_STRENGTH, recipe.panelFanStrength, 0f)
        assertEquals(GlassLab.BAKED_PANEL_GLOW_STRENGTH, recipe.panelGlowStrength, 0f)
        assertEquals(GlassLab.BAKED_PANEL_TINT, recipe.panelTint, 0f)
        assertEquals(GlassLab.BAKED_PANEL_OPACITY, recipe.panelOpacity, 0f)
        assertEquals(GlassLab.BAKED_PANEL_BRIGHTNESS, recipe.panelBrightness, 0f)
    }

    @Test fun folderFieldBlurIsASofterShareOfTheSharedRadius() {
        // A folder standing alone takes five eighths of the shared overlay radius for its field
        // (27.b.8.7.76, the share restruck in 27.b.8.10.3 so the field's whole radius stands at
        // the search panel's own depth when the shared radius stands whole); Spotlight and the
        // panels keep the whole of it where they read it.
        assertEquals(.625f, FolderBackdrop.FIELD_BLUR_FRACTION, 0f)
        // The product is read back through the same float step the packed-colour alpha allows
        // above (1f / 255f).
        assertEquals(62.5f, FolderBackdrop.fieldBlurPx(100f), 1f / 255f)
        assertTrue(FolderBackdrop.fieldBlurPx(100f) < 100f)
    }

    @Test fun folderFieldBlurFallsWithTheFolderLevel() {
        // As a folder leaves, its field's radius is its struck field radius thinned by its own
        // level (27.b.8.7.96): whole at the whole level, nothing at none, and only growing between.
        assertEquals(FolderBackdrop.fieldBlurPx(100f), FolderBackdrop.fieldBlurPxAt(1f, 100f), 0f)
        assertEquals(0f, FolderBackdrop.fieldBlurPxAt(0f, 100f), 0f)
        assertEquals(FolderBackdrop.fieldBlurPx(100f) * .5f, FolderBackdrop.fieldBlurPxAt(.5f, 100f), 0f)
        var last = -1f
        for (i in 0..20) {
            val radius = FolderBackdrop.fieldBlurPxAt(i / 20f, 100f)
            assertTrue(radius in 0f..FolderBackdrop.fieldBlurPx(100f))
            assertTrue(radius >= last)
            last = radius
        }
        // Out-of-range levels clamp, as the registry's level itself clamps.
        assertEquals(0f, FolderBackdrop.fieldBlurPxAt(-.2f, 100f), 0f)
        assertEquals(FolderBackdrop.fieldBlurPx(100f), FolderBackdrop.fieldBlurPxAt(1.2f, 100f), 0f)
    }

    @Test fun scrimIsBlack() {
        val c = FolderBackdrop.scrim(solid = false)
        assertEquals(0f, c.red, 0f); assertEquals(0f, c.green, 0f); assertEquals(0f, c.blue, 0f)
        assertEquals(FolderBackdrop.SCRIM, c.alpha, 1f / 255f)
    }

    @Test fun blurIsOutBeforeTheCardIsFullyOpen() {
        assertEquals(0f, FolderBackdrop.blurLevel(0f, solid = false), 0f)
        assertEquals(1f, FolderBackdrop.blurLevel(FolderBackdrop.BLUR_FULL_AT, solid = false), 0f)
        assertTrue(FolderBackdrop.BLUR_FULL_AT < 1f)
    }

    @Test fun blurLeadsTheCardAndOnlyGrows() {
        // The blur is ahead of the card (more than half in when the card is half open), never past full, and only grows with the opening.
        var last = -1f
        for (i in 0..20) {
            val level = FolderBackdrop.blurLevel(i / 20f, solid = false)
            assertTrue(level in 0f..1f)
            assertTrue(level >= last)
            last = level
        }
        assertTrue(FolderBackdrop.blurLevel(.5f, solid = false) > .5f)
    }

    @Test fun blurClampsOutOfRangeProgress() {
        assertEquals(0f, FolderBackdrop.blurLevel(-.2f, solid = false), 0f)
        assertEquals(1f, FolderBackdrop.blurLevel(1.2f, solid = false), 0f)
    }

    @Test fun reduceTransparencyHasNoBlur() {
        assertEquals(0f, FolderBackdrop.blurLevel(1f, solid = true), 0f)
    }

    @Test fun folderBlurIsPerActivityAndLetsGo() {
        val a = Any(); val b = Any()
        assertEquals(0f, FolderBlur.level(a), 0f)
        var progress = .3f
        val release = FolderBlur.register(a) { progress }
        assertEquals(.3f, FolderBlur.level(a), 0f)
        assertEquals(0f, FolderBlur.level(b), 0f)
        progress = 2f
        assertEquals(1f, FolderBlur.level(a), 0f)
        release()
        assertEquals(0f, FolderBlur.level(a), 0f)
        assertEquals(0f, FolderBlur.level(null), 0f)
    }

    @Test fun anOldFolderCannotReleaseTheNewOnesBlur() {
        val owner = Any()
        val releaseOld = FolderBlur.register(owner) { .4f }
        val releaseNew = FolderBlur.register(owner) { .9f }
        releaseOld()
        assertEquals(.9f, FolderBlur.level(owner), 0f)
        releaseNew()
        assertEquals(0f, FolderBlur.level(owner), 0f)
    }
}
