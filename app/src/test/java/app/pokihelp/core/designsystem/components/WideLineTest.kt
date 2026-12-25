package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The expanded line: every sprite gets its own 48 dp lane, ties stack, and it opens on your own team. */
class WideLineTest {
    private val lane = 48f

    // Six of yours and the top 50 with the clumps a real ladder has: many at 100-base Speeds, ties across the sides.
    private val mineSpeeds = listOf(169.0, 135.0, 100.0, 100.0, 61.0, 36.0)
    private val foeSpeeds = listOf(
        277.0, 200.0, 189.0, 178.0, 177.0, 176.0, 171.0, 169.0, 169.0, 167.0, 164.0, 162.0, 156.0, 155.0, 154.0, 152.0, 150.0, 150.0,
        147.0, 145.0, 143.0, 142.0, 139.0, 136.0, 135.0, 134.0, 131.0, 130.0, 128.0, 125.0, 123.0, 120.0, 117.0, 115.0, 112.0, 110.0,
        108.0, 105.0, 101.0, 100.0, 100.0, 100.0, 95.0, 90.0, 85.0, 80.0, 70.0, 63.0, 45.0, 30.0,
    )
    private val values = mineSpeeds + foeSpeeds
    private val above = mineSpeeds.map { true } + foeSpeeds.map { false }

    private fun assertNoOverlap(layout: WideLayout) {
        val spots = layout.spots
        for (a in spots) for (b in spots) {
            if (a.index >= b.index || a.above != b.above) continue
            val dx = kotlin.math.abs(layout.x(a.index) - layout.x(b.index))
            assertTrue("${a.index} and ${b.index} overlap", a.stack != b.stack || dx >= lane - 1e-3f)
        }
        spots.forEach { s ->
            assertTrue("${s.index} starts off the line", layout.x(s.index) - lane / 2 >= -1e-3f)
            assertTrue("${s.index} ends off the line", layout.x(s.index) + lane / 2 <= layout.width + 1e-3f)
        }
    }

    @Test fun sixAndFiftyNeverOverlapAtAnyZoom() {
        for (unit in listOf(0.5f, 1f, 2.3f, 8f)) {
            val layout = wideLineLayout(values, above, reversed = false, lane = lane, unit = unit)
            assertEquals(56, layout.spots.size)
            assertNoOverlap(layout)
        }
        assertNoOverlap(wideLineLayout(values, above, reversed = true, lane = lane, unit = 1f))
    }

    @Test fun columnsAreAtLeastOneLaneApart() {
        val layout = wideLineLayout(values, above, reversed = false, lane = lane, unit = 0.1f)
        layout.columnX.zipWithNext().forEach { (a, b) -> assertTrue(b - a >= lane - 1e-3f) }
    }

    @Test fun tiesShareAColumnAndStackInListOrder() {
        val layout = wideLineLayout(listOf(100.0, 90.0, 100.0, 100.0), List(4) { true }, reversed = false, lane = lane, unit = 1f)
        val s = layout.spots.associateBy { it.index }
        assertEquals(s.getValue(0).column, s.getValue(2).column)
        assertEquals(s.getValue(0).column, s.getValue(3).column)
        assertEquals(listOf(0, 1, 2), listOf(0, 2, 3).map { s.getValue(it).stack })
        assertEquals(0, s.getValue(1).stack)
        assertEquals(3, layout.aboveStacks)
        assertEquals(0, layout.belowStacks)
    }

    @Test fun eachSideStacksOnItsOwn() {
        val layout = wideLineLayout(listOf(100.0, 100.0, 100.0), listOf(true, false, false), reversed = false, lane = lane, unit = 1f)
        val s = layout.spots.associateBy { it.index }
        assertEquals(0, s.getValue(0).stack)
        assertEquals(0, s.getValue(1).stack)
        assertEquals(1, s.getValue(2).stack)
        assertEquals(1, layout.aboveStacks)
        assertEquals(2, layout.belowStacks)
    }

    @Test fun theHigherValueIsRightUnlessReversed() {
        val plain = wideLineLayout(listOf(50.0, 150.0), listOf(true, true), reversed = false, lane = lane, unit = 1f)
        assertTrue(plain.x(1) > plain.x(0))
        val tr = wideLineLayout(listOf(50.0, 150.0), listOf(true, true), reversed = true, lane = lane, unit = 1f)
        assertTrue(tr.x(0) > tr.x(1))
    }

    @Test fun wideGapsKeepTheirProportion() {
        val layout = wideLineLayout(listOf(0.0, 100.0, 101.0), List(3) { true }, reversed = false, lane = lane, unit = 2f)
        assertEquals(lane / 2, layout.x(0), 1e-3f)
        assertEquals(lane / 2 + 200f, layout.x(1), 1e-3f) // 100 apart at 2 dp each
        assertEquals(lane / 2 + 200f + lane, layout.x(2), 1e-3f) // 1 apart: pushed to the next lane
        assertEquals(layout.x(2) + lane / 2, layout.width, 1e-3f)
    }

    @Test fun aValueBetweenColumnsSitsBetweenThem() {
        val layout = wideLineLayout(listOf(0.0, 100.0), List(2) { true }, reversed = false, lane = lane, unit = 2f)
        assertEquals((layout.x(0) + layout.x(1)) / 2, layout.xOf(50.0), 1e-3f)
        val tr = wideLineLayout(listOf(0.0, 100.0), List(2) { true }, reversed = true, lane = lane, unit = 2f)
        // Trick Room: 0 is on the right, so 25 is a quarter of the way left from it.
        assertEquals(tr.x(0) - (tr.x(0) - tr.x(1)) * 0.25f, tr.xOf(25.0), 1e-3f)
    }

    @Test fun nothingGivesAnEmptyLine() {
        val layout = wideLineLayout(emptyList(), emptyList(), reversed = false, lane = lane, unit = 1f)
        assertTrue(layout.spots.isEmpty())
        assertNull(layout.span(listOf(0)))
    }

    @Test fun itOpensOnYourTeamWhenItFits() {
        // Yours span 400..600 in a 360 viewport: centred on them.
        assertEquals(320f, wideStartScroll(400f, 600f, lane, width = 2000f, viewport = 360f), 1e-3f)
    }

    @Test fun aTeamTooWideOpensOnTheOneThatMovesFirst() {
        // Yours span 100..900: the right end (moves first) sits at the viewport's right edge.
        assertEquals(900f + lane / 2 - 360f, wideStartScroll(100f, 900f, lane, width = 2000f, viewport = 360f), 1e-3f)
    }

    @Test fun theStartIsClampedToTheLine() {
        assertEquals(0f, wideStartScroll(30f, 30f, lane, width = 2000f, viewport = 360f), 1e-3f)
        assertEquals(2000f - 360f, wideStartScroll(1990f, 1990f, lane, width = 2000f, viewport = 360f), 1e-3f)
        assertEquals(0f, wideStartScroll(100f, 200f, lane, width = 300f, viewport = 360f), 1e-3f)
    }

    @Test fun theSpanOfYoursIsTheirOuterColumns() {
        val layout = wideLineLayout(values, above, reversed = false, lane = lane, unit = 1f)
        val (lo, hi) = layout.span(mineSpeeds.indices.toList())!!
        assertEquals(mineSpeeds.indices.minOf { layout.x(it) }, lo, 1e-3f)
        assertEquals(mineSpeeds.indices.maxOf { layout.x(it) }, hi, 1e-3f)
    }

    @Test fun zoomKeepsTheNearestColumnInTheMiddle() {
        val layout = wideLineLayout(listOf(0.0, 100.0, 200.0), List(3) { true }, reversed = false, lane = lane, unit = 2f)
        assertEquals(1, layout.nearestColumn(layout.x(1) + 10f))
        assertEquals(0, layout.nearestColumn(-50f))
        assertEquals(2, layout.nearestColumn(99999f))
    }

    @Test fun aSpriteInViewNeedsNoScroll() {
        assertNull(wideRevealScroll(x = 200f, lane = lane, scroll = 100f, viewport = 360f, width = 2000f))
        // Off the right: centred, clamped to the line.
        assertEquals(1000f - 180f, wideRevealScroll(x = 1000f, lane = lane, scroll = 100f, viewport = 360f, width = 2000f)!!, 1e-3f)
        assertEquals(0f, wideRevealScroll(x = 30f, lane = lane, scroll = 500f, viewport = 360f, width = 2000f)!!, 1e-3f)
    }
}
