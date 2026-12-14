package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** HD spec H2 §2: Bitto's 48x48 twins. */
class BittoTest {
    private val frames get() = BittoHd.twins.map { it.second }

    /** Spec ruling 1: each twin is the 48-grid redraw of a 24-grid frame, and HdTwins finds it. */
    @Test fun twinsPairEachFrameWithIts48GridRedraw() {
        assertEquals(BittoHd.SIZE, BittoHd.idleRows.size)
        assertTrue(BittoHd.idleRows.all { it.length == BittoHd.SIZE })
        BittoHd.twins.forEach { (small, hd) ->
            assertEquals(small.name, 24f, small.viewportWidth, 0f)
            assertEquals(hd.name, 48f, hd.viewportWidth, 0f)
            assertEquals(hd.name, 48f, hd.viewportHeight, 0f)
            assertSame(small.name, hd, HdTwins.of(small))
        }
    }

    /** Plan ruling 2: a blinking pose and its blink get their twins together, so one blink never switches grids. */
    @Test fun blinkingPosesHaveTwinsInPairs() {
        for (pose in BittoPose.entries) {
            val blink = pose.blinkArt ?: continue
            assertEquals(pose.name, HdTwins.of(pose.art) != null, HdTwins.of(blink) != null)
        }
    }

    @Test fun everyFrameUsesOnlyBittosPalette() {
        val palette = Bitto.palette.values.map { it.toArgb() }.toSet()
        frames.forEach { assertTrue(it.name, palette.containsAll(it.pixels().colours())) }
    }

    /** Plan ruling 8: 1px outline and light edge, so the base is finer than a 2x port. */
    @Test fun idleIsHd() {
        val px = BittoHd.idle.pixels()
        assertFalse(px.isPlainUpscale())
        val o = Bitto.palette.getValue('o').toArgb(); val h = Bitto.palette.getValue('h').toArgb()
        assertEquals(o, px[20][6]); assertEquals(h, px[20][7]) // left side: 1px ink, then the light edge
        assertEquals(o, px[10][20]); assertEquals(h, px[11][20]) // top: 1px ink, then the light edge
    }

    /** Spec ruling 7: a blink changes only pixels inside the screen. */
    @Test fun blinksChangeOnlyTheScreen() {
        val pairs = BittoPose.entries.mapNotNull { p ->
            val open = HdTwins.of(p.art); val shut = p.blinkArt?.let(HdTwins::of)
            if (open != null && shut != null) open to shut else null
        }
        assertTrue(pairs.isNotEmpty())
        for ((open, shut) in pairs) {
            val a = open.pixels(); val b = shut.pixels()
            val changed = a.indices.flatMap { y -> a[y].indices.filter { x -> a[y][x] != b[y][x] }.map { x -> x to y } }
            assertTrue("${shut.name} changes nothing", changed.isNotEmpty())
            assertTrue("${shut.name} changes $changed", changed.all { (x, y) -> x in 14..35 && y in 20..35 })
        }
    }

    /** Every twin keeps the body's top edge and its left edge above the arm. */
    @Test fun everyPoseKeepsTheBody() {
        val idle = BittoHd.idle.pixels()
        frames.forEach { f ->
            val px = f.pixels()
            for (x in 6..41) assertEquals("${f.name} top edge at $x", idle[10][x], px[10][x])
            for (y in 10..22) assertEquals("${f.name} left edge at $y", idle[y][6], px[y][6])
        }
    }

    /** Spec ruling 1: all 13 frames (10 poses and 3 blinks) have a 48-grid twin. */
    @Test fun everyFrameHasAnHdTwin() {
        val small = Bitto.all + Bitto.idleBlink + Bitto.thinkingBlink + Bitto.searchingBlink
        small.forEach { assertNotNull(it.name, HdTwins.of(it)) }
        assertEquals(13, BittoHd.twins.size)
    }

    @Test fun hdFramesAreAllDifferent() {
        val sigs = frames.map { f -> f.pixels().joinToString("|") { it.joinToString(",") } }
        assertEquals(sigs.size, sigs.toSet().size)
    }

    /** Faces are drawn in the cleared face area: inside the body but outside the screen, every pose keeps idle's pixels. */
    @Test fun poseFacesSitInTheScreen() {
        val idle = BittoHd.idle.pixels()
        frames.forEach { f ->
            val px = f.pixels()
            // The gold label and the body fill stay, except where a held prop crosses the body edge
            // (noResults' magnifier on the left, noTeams' ball on the right).
            for (y in 11..40) for (x in 7..40) {
                val inScreen = x in 14..35 && y in 20..35
                val propEdge = (f === BittoHd.noResults && x <= 12) || (f === BittoHd.noTeams && x >= 34)
                if (!inScreen && !propEdge) assertEquals("${f.name} body at ($x,$y)", idle[y][x], px[y][x])
            }
        }
    }
}
