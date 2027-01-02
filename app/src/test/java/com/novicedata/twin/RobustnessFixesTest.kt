package com.novicedata.twin

import org.junit.Assert.assertTrue
import org.junit.Test

class RobustnessFixesTest {
    private val root = generateSequence(java.io.File("").absoluteFile) { it.parentFile }.first { java.io.File(it, "CHANGELOG.md").exists() }
    private fun source(path: String) = java.io.File(root, "app/src/main/java/com/novicedata/twin/$path").readText()

    @Test fun `a change waiting out its delay is written when Home stops or the model is cleared`() {
        assertTrue(source("MainActivity.kt").contains("model.flushPending()"))
        val model = source("LauncherModel.kt")
        assertTrue(model.substringAfter("override fun onCleared()").take(200).contains("flushPending()"))
    }

    @Test fun `the update is only ready when the verified file was renamed`() {
        assertTrue(source("SoftwareUpdate.kt").contains("check(apk.renameTo("))
    }

    @Test fun `the installed icon packs are only asked for off the main thread`() {
        listOf("CustomizationSheet.kt", "LauncherModel.kt").forEach { file ->
            val lines = source(file).lines()
            lines.forEachIndexed { i, line ->
                if (line.contains("IconPacks.installed(")) {
                    val around = lines.subList(maxOf(0, i - 3), i + 1).joinToString("\n")
                    assertTrue("$file:${i + 1} reads icon packs on the main thread", around.contains("Dispatchers.IO"))
                }
            }
        }
    }

    @Test fun `the checkpoint is written off the main thread`() {
        val text = source("Diagnostics.kt").substringAfter("fun checkpoint(").substringBefore("private fun bootCount")
        assertTrue(text.contains("checkpointWriter.execute"))
    }
}
