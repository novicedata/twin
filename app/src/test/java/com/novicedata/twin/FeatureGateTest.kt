package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The cost of holding a feature behind a gate instead of a branch is that a gate is a branch you have to remember to
 * open (docs/adr/0007-release-trains.md). This is the part that remembers for you: when the release a gate was meant
 * to open in arrives, the build fails until someone either opens it or says out loud that it is waiting longer.
 */
class FeatureGateTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "CHANGELOG.md").exists() }

    private val version = Regex("""^val twinVersion = "([^"]+)"""", RegexOption.MULTILINE)
        .find(File(root, "app/build.gradle.kts").readText())!!.groupValues[1]

    /** Whether [opensIn] names a release on this build's own train: upstream shipped 0.x, this fork then shipped 27.b..., and Twin versions itself from 1.0.0. A gate can only be overdue for a release its own train will actually reach, so the inherited 0.x gates are never overdue on the 1.x train. */
    private fun trainOf(v: String): Int = when {
        v.contains(".b.") -> 1
        (v.substringBefore('.').toIntOrNull() ?: 0) >= 1 -> 2
        else -> 0
    }
    private fun onThisTrain(opensIn: String): Boolean = trainOf(opensIn) == trainOf(version)

    @Test fun `no gate is still shut in the release it was meant to open in`() {
        for (gate in FeatureGate.closed()) {
            if (!onThisTrain(gate.opensIn)) continue
            assertTrue(
                "The '${gate.key}' gate was meant to open in ${gate.opensIn} and this build is $version. " +
                    "Open it where FeatureGate says it is decided, give the feature a changelog line, or move " +
                    "opensIn further out and say why in the same pull request.",
                SoftwareUpdate.isNewer(gate.opensIn, version),
            )
        }
    }

    @Test fun `every gate says when it was shut and where it is going`() {
        assertEquals("gate keys have to be unique", FeatureGate.entries.size, FeatureGate.entries.map { it.key }.toSet().size)
        for (gate in FeatureGate.entries) {
            assertTrue("${gate.key}: closedSince should be YYYY-MM-DD, was '${gate.closedSince}'",
                Regex("""^\d{4}-\d{2}-\d{2}$""").matches(gate.closedSince))
            assertTrue("${gate.key}: opensIn should be a version, was '${gate.opensIn}'",
                Regex("""^\d+\.\d+\.\d+$""").matches(gate.opensIn))
            assertTrue("${gate.key}: opensIn ${gate.opensIn} should be a release Twin has not passed",
                gate.open || !onThisTrain(gate.opensIn) || SoftwareUpdate.isNewer(gate.opensIn, version))
        }
    }

    @Test fun `the full-screen wallpaper preview opens with this release on a gate of its own`() {
        assertEquals("0.6.9", FeatureGate.WALLPAPER_PREVIEW.opensIn)
    }

    @Test fun `the Crackgate joke opens with this release on a gate of its own`() {
        assertEquals("0.6.9", FeatureGate.CRACKGATE.opensIn)
    }
}
