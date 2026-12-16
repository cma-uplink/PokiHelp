package app.pokihelp.core.designsystem.art

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Champion Bitto spec: every pose and blink at both sizes. */
class BittoTest {
    private val small = BittoPose.entries.map { it.art } + BittoPose.entries.mapNotNull { it.blinkArt }
    private val full = small.map { HdTwins.of(it)!! }

    @Test fun everyFrameHasASmallAndAFullSize() {
        assertEquals(13, small.size) // 10 poses, 3 blinks
        small.forEach { assertEquals(it.name, Bitto.SMALL.toFloat(), it.viewportWidth, 0f); assertEquals(it.name, Bitto.SMALL.toFloat(), it.viewportHeight, 0f) }
        full.forEach { assertEquals(it.name, Bitto.FULL.toFloat(), it.viewportWidth, 0f); assertEquals(it.name, Bitto.FULL.toFloat(), it.viewportHeight, 0f) }
        assertNull(HdTwins.of(VoxelIcons.home))
    }

    /** The check phone: the top bar keeps the sturdy small one, an empty state gets the full one at two pixels per art pixel. */
    @Test fun theBoxDecidesTheSize() {
        val idle = Bitto.idle
        assertSame(idle, HdTwins.pick(idle, 24f, 2.625f, nearest = false))
        assertSame(HdTwins.of(idle), HdTwins.pick(idle, 74f, 2.625f, nearest = false))
        assertEquals(192, PixelArt.drawnPx(Bitto.FULL, 74f, 2.625f, nearest = false))
    }

    @Test fun framesAreAllDifferent() {
        for (set in listOf(small, full)) {
            val sigs = set.map { f -> f.pixels().joinToString("|") { it.joinToString(",") } }
            assertEquals(sigs.size, sigs.toSet().size)
        }
    }

    /** Pixel art stays clean however he is posed: only ramp colours and ink, plus the see-through floor shadow. */
    @Test fun framesUseOnlyTheRamps() {
        val allowed = Mat.entries.flatMap { it.ramp.toList() }.toSet() + Cel.INK
        (small + full).forEach { f ->
            val strays = f.pixels().colours().filter { it ushr 24 == 255 && (it and 0xFFFFFF) !in allowed }
            assertTrue("${f.name}: $strays", strays.isEmpty())
        }
    }

    /** Nothing covers the 14 in any pose, and it glows in the mood of the pose. */
    @Test fun theFourteenIsWholeInEveryPose() {
        for (pose in BittoPose.entries) {
            val gem = stance(pose).gem
            val px = HdTwins.of(pose.art)!!.pixels()
            val lit = (55 until 67).sumOf { y -> (38 until 56).count { x -> (px[y][x] and 0xFFFFFF) in gem.ramp.toList().drop(1) } }
            assertEquals(pose.name, 140, lit) // every pixel of the cut stone
        }
        assertEquals(Mat.GemGold, stance(BittoPose.Celebrating).gem)
        assertEquals(Mat.GemRed, stance(BittoPose.Error).gem)
        assertEquals(Mat.GemGrey, stance(BittoPose.Offline).gem)
    }

    @Test fun blinksChangeOnlyTheScreen() {
        for (pose in BittoPose.entries) {
            val blink = pose.blinkArt ?: continue
            val a = HdTwins.of(pose.art)!!.pixels(); val b = HdTwins.of(blink)!!.pixels()
            val changed = a.indices.flatMap { y -> a[y].indices.filter { x -> a[y][x] != b[y][x] }.map { x -> x to y } }
            assertTrue("${blink.name} changes nothing", changed.isNotEmpty())
            assertTrue("${blink.name} changes $changed", changed.all { (x, y) -> x in 28..64 && y in 23..43 })
        }
    }
}
