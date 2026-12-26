package app.pokihelp.core.designsystem.art

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The mascot spec: Jushi's 32 x 32 idle grid, every pose and loop frame drawn from it, and the whole-number scales it ships at. */
class BittoTest {
    private val frames = BittoPose.entries.flatMap { p -> (0 until p.frames).map { p to it } }

    @Test fun idleIsTheApprovedGrid() {
        assertEquals(JushiSprite.IDLE, JushiFrames.frame(BittoPose.Idle, 0))
    }

    @Test fun everyFrameIsAWholeGridInThePalette() {
        for ((pose, f) in frames) {
            val rows = JushiFrames.frame(pose, f)
            assertEquals("$pose f$f", Bitto.GRID, rows.size)
            rows.forEachIndexed { y, row ->
                assertEquals("$pose f$f row $y", Bitto.GRID, row.length)
                assertTrue("$pose f$f row $y: $row", row.all { it == '.' || it in JushiSprite.palette })
            }
        }
    }

    @Test fun framesStayInRange() {
        for (pose in BittoPose.entries) assertTrue("${pose.name}: ${pose.frames}", pose.frames in 2..4)
    }

    /** Every step of a loop moves something. */
    @Test fun framesDiffer() {
        for (pose in BittoPose.entries) for (k in 1 until pose.frames) {
            assertTrue("${pose.name} frame $k repeats frame ${k - 1}", JushiFrames.frame(pose, k) != JushiFrames.frame(pose, k - 1))
        }
    }

    @Test fun framesAreAllDifferent() {
        val drawn = frames.map { (p, f) -> JushiFrames.frame(p, f) }
        assertEquals(drawn.size, drawn.toSet().size)
    }

    /** Each pose is still Jushi: most of the idle body stays where it is, so no frame turns into a different character. */
    @Test fun posesAreEditsOfIdle() {
        val idle = JushiSprite.IDLE.joinToString("")
        val solid = idle.count { it != '.' }
        for ((pose, f) in frames) {
            val px = JushiFrames.frame(pose, f).joinToString("")
            assertTrue("$pose f$f is empty", px.count { it != '.' } > Bitto.GRID * Bitto.GRID / 8)
            if (pose == BittoPose.Walking) continue // mirrored to face the way it walks
            val kept = idle.indices.count { idle[it] != '.' && px[it] != '.' }
            assertTrue("$pose f$f keeps only $kept of $solid idle pixels", kept * 10 >= solid * 7)
        }
    }

    /** Walking faces right, but the gold 14 on the chest still reads 14, not 41. */
    @Test fun walkingKeepsTheNumberReadable() {
        val idle = JushiSprite.IDLE
        val walk = JushiFrames.frame(BittoPose.Walking, 3) // the frame that neither steps nor settles
        val n = Bitto.GRID
        assertEquals((13..17).map { y -> idle[y].substring(11, 16) }, (13..17).map { y -> walk[y].substring(n - 16, n - 11) })
    }

    /** The gold 14 carries the mood: bright when glad, dim when asleep or offline, red on an error. */
    @Test fun theNumberGlowsInTheMood() {
        fun count(pose: BittoPose, c: Char) = JushiFrames.frame(pose, 0).sumOf { row -> row.count { it == c } }
        assertTrue(count(BittoPose.Happy, 'y') > count(BittoPose.Idle, 'y'))
        assertTrue(count(BittoPose.Error, 'r') > 0)
        assertEquals(0, count(BittoPose.Idle, 'r'))
        // The whole number takes the colour wherever the pose moves the body: no plain gold is left in the moved number.
        fun plainGold(pose: BittoPose, frame: Int, top: Int) = JushiFrames.frame(pose, frame).subList(top, top + 3).sumOf { it.substring(11, 16).count { c -> c == 'i' } }
        assertTrue(plainGold(BittoPose.Idle, 0, 14) > 0)
        assertEquals(0, plainGold(BittoPose.Sleeping, 0, 16))
        assertEquals(0, plainGold(BittoPose.Offline, 0, 16))
        assertEquals(0, plainGold(BittoPose.Error, 0, 15))
        assertEquals(0, plainGold(BittoPose.Determined, 1, 13))
    }

    /** On a dark page only the outer outline changes, to charcoal; the inner dark stays as it is. */
    @Test fun darkPagesGetTheCharcoalOutline() {
        assertEquals(0xFF141519.toInt(), Bitto.INK)
        assertEquals(0xFF3A3C48.toInt(), Bitto.RIM)
        assertEquals(0xFF18191E.toInt(), JushiSprite.palette.getValue('x'))
        for ((pose, f) in frames) {
            val light = Bitto.pixels(pose, f); val dark = Bitto.pixels(pose, f, dark = true)
            assertTrue("$pose f$f", light.count { it == Bitto.INK } > Bitto.GRID)
            assertTrue("$pose f$f", dark.none { it == Bitto.INK })
            assertTrue("$pose f$f", light.indices.all { i -> dark[i] == if (light[i] == Bitto.INK) Bitto.RIM else light[i] })
        }
    }

    /** The check phone: 3x in the 48dp corner spot, 6x in a 74dp empty state, and the grid shrinks only in a box too small for it. */
    @Test fun theBoxDecidesTheScale() {
        assertEquals(96, PixelArt.drawnPx(Bitto.GRID, 48f, 2.625f, nearest = false))
        assertEquals(192, PixelArt.drawnPx(Bitto.GRID, 74f, 2.625f, nearest = false))
        assertEquals(32, PixelArt.drawnPx(Bitto.GRID, 10f, 2.625f, nearest = false))
    }

    @Test fun framesWrap() {
        assertEquals(JushiFrames.frame(BittoPose.Wave, 1), JushiFrames.frame(BittoPose.Wave, 1 + BittoPose.Wave.frames))
    }
}
