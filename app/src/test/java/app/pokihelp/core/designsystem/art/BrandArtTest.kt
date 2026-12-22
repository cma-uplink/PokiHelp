package app.pokihelp.core.designsystem.art

import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The owner's chosen art (docs/superpowers/specs/2026-12-21-naming-decision.md): the Wardeko mascot and the Lantern glow icon. */
class BrandArtTest {
    private val res = File("src/main/res/drawable")

    @Test fun everyPoseIsDrawn() {
        for (pose in BittoPose.entries) for (size in listOf(Bitto.SMALL, Bitto.FULL)) {
            for (shut in listOfNotNull(false, if (pose.blinks) true else null)) {
                val key = Bitto.key(pose, size, shut)
                assertTrue("$key is missing", key in BittoFrames.data)
                assertTrue("$key is empty", Bitto.pixels(pose, size, shut).count { it != 0 } > size * size / 8)
            }
        }
    }

    /** Every corner of the foreground and themed layers lies inside the 66dp safe zone (21..87 of the 108 viewport). */
    @Test fun launcherArtStaysInTheSafeZone() {
        for (name in listOf("ic_launcher_foreground", "ic_launcher_monochrome", "ic_launcher_background")) {
            val xml = File(res, "$name.xml").readText()
            val points = Regex("android:pathData=\"([^\"]+)\"").findAll(xml).flatMap { pathPoints(it.groupValues[1]) }.toList()
            assertTrue("$name has no paths", points.isNotEmpty())
            if (name.endsWith("background")) continue
            val out = points.filter { (x, y) -> x !in 21f..87f || y !in 21f..87f }
            assertTrue("$name leaves the safe zone at ${out.take(5)}", out.isEmpty())
        }
    }

    @Test fun framesChangedFromBitto() {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(BittoFrames.data.toSortedMap().entries.joinToString("") { "${it.key}=${it.value}\n" }.toByteArray())
        assertNotEquals("BittoFrames still holds the old robot", OLD_BITTO_HASH, digest.joinToString("") { "%02x".format(it) })
    }

    /** The corners an SVG path visits: M, L, H and V, absolute or relative, and Z. */
    private fun pathPoints(data: String): List<Pair<Float, Float>> {
        val points = mutableListOf<Pair<Float, Float>>()
        var x = 0f; var y = 0f; var sx = 0f; var sy = 0f
        for (m in Regex("([MmLlHhVvZz])([^MmLlHhVvZz]*)").findAll(data)) {
            val n = m.groupValues[2].split(',', ' ').filter { it.isNotBlank() }.map { it.toFloat() }
            when (m.groupValues[1]) {
                "M" -> { x = n[0]; y = n[1]; sx = x; sy = y }
                "m" -> { x += n[0]; y += n[1]; sx = x; sy = y }
                "L" -> { x = n[0]; y = n[1] }
                "l" -> { x += n[0]; y += n[1] }
                "H" -> x = n[0]
                "h" -> x += n[0]
                "V" -> y = n[0]
                "v" -> y += n[0]
                else -> { x = sx; y = sy }
            }
            points += x to y
        }
        return points
    }

    private companion object {
        /** SHA-256 of the robot's frames, recorded before the Wardeko redraw. */
        const val OLD_BITTO_HASH = "7d15b702596b885a5ae7e5a82e38f56445733953bcf30e0abdd5781db8cbbca3"
    }
}
