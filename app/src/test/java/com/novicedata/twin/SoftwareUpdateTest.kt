package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoftwareUpdateTest {
    @Test fun `manual checks pick the newest public numeric tag from both sources`() {
        val tags = listOf("v1.0.9", "v1.0.23", "v1.0.23", "v1.0.10", "v2.0.0-rc.1", "v1.0.24-beta.1", "v27.b.8.14.2")
        val newest = SoftwareUpdate.newestOf(tags)!!
        assertEquals("1.0.23", newest.version)
        assertEquals(newest, SoftwareUpdate.newestOf(tags.reversed()))
        assertEquals("https://github.com/novicedata/twin/releases/download/v1.0.23/twin-beta.apk", newest.apkUrl)
        assertEquals("https://github.com/novicedata/twin/releases/download/v1.0.23/SHA256SUMS.txt", newest.sumsUrl)
        assertEquals("https://github.com/novicedata/twin/releases/tag/v1.0.23", newest.notesUrl)
        assertEquals("1.0.23.1", SoftwareUpdate.newestOf(tags + "v1.0.23.1")!!.version)
    }

    @Test fun `invalid and nonrelease tags alone never offer an update`() {
        assertEquals(null, SoftwareUpdate.newestOf(emptyList()))
        assertEquals(null, SoftwareUpdate.newestOf(listOf("v2.0.0-rc.2", "nightly", "v1.0.1/other", "v1.0.")))
    }

    @Test fun `newer versions compare part by part, not as text`() {
        assertTrue(SoftwareUpdate.isNewer("0.6.0", "0.5.0"))
        assertTrue(SoftwareUpdate.isNewer("v0.10.0", "0.9.9"))
        assertTrue(SoftwareUpdate.isNewer("1.0", "0.99.99"))
        assertFalse(SoftwareUpdate.isNewer("0.5.0", "0.5.0"))
        assertFalse(SoftwareUpdate.isNewer("0.4.9", "0.5.0"))
    }

    @Test fun `Twin's own 1-0-0 starts a new era above the 27-b builds`() {
        assertTrue(SoftwareUpdate.isNewer("1.0.0", "27.b.8.14.2"))
        assertTrue(SoftwareUpdate.isNewer("v1.0.0", "27.b.8.14.2"))
        assertFalse(SoftwareUpdate.isNewer("27.b.8.14.2", "1.0.0"))
        assertFalse(SoftwareUpdate.isNewer("27.b.9.0.0", "1.0.0"))
        assertTrue(SoftwareUpdate.isNewer("1.0.1", "1.0.0"))
        assertTrue(SoftwareUpdate.isNewer("1.1.0", "1.0.99"))
        assertFalse(SoftwareUpdate.isNewer("1.0.0", "1.0.0"))
        assertTrue(SoftwareUpdate.isNewer("27.b.8.14.2", "0.7.0"))
        // A release list still holding the old builds picks 1.0.0, whichever order it arrives in.
        val list = listOf("v27.b.8.14.2", "v1.0.0")
        assertEquals("1.0.0", SoftwareUpdate.newestOf(list)!!.version)
        assertEquals("1.0.0", SoftwareUpdate.newestOf(list.reversed())!!.version)
    }

    @Test fun `release notes show what's new as plain lines`() {
        val notes = "Intro\n\n## Install\n- Download it\n\n## What's new in 0.6.1\n### Added\n- **Status** options, see [docs](https://x)\n![gif](a.gif)"
        assertEquals(listOf("Added", "• Status options, see docs"), releaseNoteLines(notes))
        assertEquals(listOf("• one", "two"), releaseNoteLines("* one\ntwo"))
    }
}
