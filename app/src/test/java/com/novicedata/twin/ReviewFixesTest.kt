package com.novicedata.twin

import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewFixesTest {
    private val root = generateSequence(java.io.File("").absoluteFile) { it.parentFile }.first { java.io.File(it, "CHANGELOG.md").exists() }
    private fun source(path: String) = java.io.File(root, "app/src/main/java/com/novicedata/twin/$path").readText()

    @Test fun `a pack that could not be read is not read again for every icon`() {
        val text = source("IconPacks.kt").substringAfter("private fun mapping(").substringBefore("private fun readMapping")
        assertTrue(text.contains("failedAt[pack] = now"))
        assertTrue(text.indexOf("RETRY_AFTER_MS") in 0 until text.indexOf("readMapping(context, pack)"))
        assertTrue(source("IconPacks.kt").contains("failedAt.clear()"))
    }
}
