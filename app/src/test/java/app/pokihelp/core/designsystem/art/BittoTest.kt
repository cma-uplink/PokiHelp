package app.pokihelp.core.designsystem.art

import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The knight's strips from tools/mascot/knight.py: every pose and loop frame in both grids, and the whole-number scales they ship at. */
class BittoTest {
    private val grids = listOf(Bitto.GRID, Bitto.GRID_SMALL)
    private val frames = BittoPose.entries.flatMap { p -> (0 until p.frames).map { p to it } }
    private fun px(pose: BittoPose, f: Int, grid: Int) = BittoStrips.pixels(pose, f, grid)

    /** One strip per pose and grid, with exactly the frames the pose plays, and nothing else in the folder. */
    @Test fun everyPoseHasItsStrips() {
        val expected = grids.flatMap { g -> BittoPose.entries.map { Bitto.asset(it, g) } }
        assertEquals(expected.toSet(), File(BittoStrips.dir, "mascot").listFiles()!!.map { "mascot/${it.name}" }.toSet())
        for (g in grids) for (pose in BittoPose.entries) {
            val img = ImageIO.read(File(BittoStrips.dir, Bitto.asset(pose, g)))
            assertEquals("$pose $g", g * pose.frames to g, img.width to img.height)
        }
    }

    /** Whole pixels only: each is clear or solid, and few enough colours to be drawn art. */
    @Test fun pixelsAreClearOrSolid() {
        for (g in grids) for ((pose, f) in frames) {
            val px = px(pose, f, g)
            assertTrue("$pose f$f $g", px.all { it == 0 || it ushr 24 == 0xFF })
            assertTrue("$pose f$f $g", px.toSet().size <= 64)
        }
    }

    /** The strips stay small: they ship in every download. */
    @Test fun stripsStaySmall() {
        val bytes = File(BittoStrips.dir, "mascot").listFiles()!!.sumOf { it.length() }
        assertTrue("$bytes bytes", bytes < 160_000)
    }

    @Test fun framesStayInRange() {
        for (pose in BittoPose.entries) assertTrue("${pose.name}: ${pose.frames}", pose.frames in 2..4)
    }

    /** Every step of a loop moves something, and no two poses share a picture. */
    @Test fun framesAreAllDifferent() {
        for (g in grids) {
            val drawn = frames.map { (p, f) -> px(p, f, g).toList() }
            assertEquals(drawn.size, drawn.toSet().size)
        }
    }

    /** Each pose is still the knight: it fills a good part of the grid and most of the idle body stays where it is. */
    @Test fun posesAreTheSameKnight() {
        for (g in grids) {
            val idle = px(BittoPose.Idle, 0, g)
            val solid = idle.count { it != 0 }
            for ((pose, f) in frames) {
                val px = px(pose, f, g)
                assertTrue("$pose f$f $g is empty", px.count { it != 0 } > g * g / 8)
                val kept = idle.indices.count { idle[it] != 0 && px[it] != 0 }
                assertTrue("$pose f$f $g keeps only $kept of $solid idle pixels", kept * 10 >= solid * 7)
            }
        }
    }

    /** He stands on one ground line in every pose, so a change of mood never makes him sink or float. */
    @Test fun everyStillPoseStandsOnTheGround() {
        for (g in grids) for (pose in BittoPose.entries) {
            val lowest = (0 until pose.frames).maxOf { f -> px(pose, f, g).indexOfLast { it != 0 } / g }
            assertTrue("$pose $g ends at row $lowest", lowest in g - 3..g - 1)
        }
    }

    /** The light in his eyes, sword and cape carries the mood: green, brighter when glad, red on an error, out when asleep or offline. */
    @Test fun theLightShowsTheMood() {
        fun count(pose: BittoPose, g: Int, vararg colours: Long) = px(pose, 0, g).count { c -> colours.any { it.toInt() == c } }
        val green = 0xFF5CF2A6; val bright = 0xFFA8FFD2; val red = 0xFFFF6B5E; val grey = 0xFF7C889C
        for (g in grids) {
            assertTrue(count(BittoPose.Happy, g, bright) > 0)
            assertEquals(0, count(BittoPose.Idle, g, bright, red, grey))
            assertTrue(count(BittoPose.Idle, g, green) > 0)
            assertTrue(count(BittoPose.Error, g, red) > 0)
            for (dimmed in listOf(BittoPose.Sleeping, BittoPose.Offline)) assertTrue("$dimmed", count(dimmed, g, grey) > 0)
        }
    }

    /** On a dark page only the outer outline changes, to charcoal; the inner lines stay as they are. */
    @Test fun darkPagesGetTheCharcoalOutline() {
        assertEquals(0xFF141519.toInt(), Bitto.INK)
        assertEquals(0xFF3A3C48.toInt(), Bitto.RIM)
        for (g in grids) for ((pose, f) in frames) {
            val light = px(pose, f, g); val dark = BittoStrips.pixels(pose, f, g, dark = true)
            assertTrue("$pose f$f", light.count { it == Bitto.INK } > g)
            assertTrue("$pose f$f", dark.none { it == Bitto.INK })
            assertTrue("$pose f$f", light.indices.all { i -> dark[i] == if (light[i] == Bitto.INK) Bitto.RIM else light[i] })
        }
    }

    /** The outline closes round everything: a clear pixel never touches a coloured one. */
    @Test fun theOutlineIsClosed() {
        for (g in grids) for ((pose, f) in frames) {
            val px = px(pose, f, g)
            for (i in px.indices) if (px[i] != 0 && px[i] != Bitto.INK) {
                val x = i % g; val y = i / g
                val open = (x > 0 && px[i - 1] == 0) || (x < g - 1 && px[i + 1] == 0) || (y > 0 && px[i - g] == 0) || (y < g - 1 && px[i + g] == 0)
                assertFalse("$pose f$f $g at ($x, $y)", open)
            }
        }
    }

    /** The check phone: the small grid at 2x in the 48dp corner spot, the full one at 2x in a 74dp empty state. */
    @Test fun theBoxDecidesTheGridAndScale() {
        fun drawn(dp: Float, density: Float) = Bitto.gridFor(dp, density).let { it to PixelArt.drawnPx(it, dp, density, nearest = false) }
        assertEquals(64 to 128, drawn(48.99f, 2.625f))
        assertEquals(96 to 192, drawn(74.99f, 2.625f))
        assertEquals(96 to 192, drawn(74.99f, 3f))
        assertEquals(64 to 128, drawn(48.99f, 3f))
        assertEquals(64 to 128, drawn(74.99f, 2f))
        assertEquals(64 to 64, drawn(10f, 2.625f))
    }
}
