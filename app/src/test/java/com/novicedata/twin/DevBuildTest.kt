package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Test

class DevBuildTest {
    @Test fun `crash reports identify the branch and commit, including local changes`() {
        assertEquals("Build 1031 · b · abc12345+",
            DevBuild.parseLabel("""{"branch":"b","sha":"abc12345","dirty":true,"build":1031}"""))
        assertEquals("b · abc12345", DevBuild.parseLabel("""{"branch":"b","sha":"abc12345"}"""))
    }
}
