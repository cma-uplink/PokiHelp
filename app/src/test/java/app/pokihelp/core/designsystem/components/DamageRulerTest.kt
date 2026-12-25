package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DamageRulerTest {
    @Test fun aHitAbove150SitsAtTheEndOfTheKoZone() {
        val spots = rulerSlots(listOf(200.0, 150.0, 120.0, 90.0), lanes = 4)
        val by = spots.associateBy { it.index }
        assertEquals(1.0, by.getValue(0).fraction, 1e-9) // clamped, never past the line
        assertEquals(1.0, by.getValue(1).fraction, 1e-9)
        assertEquals(0.8, by.getValue(2).fraction, 1e-9)
        assertEquals(0.6, by.getValue(3).fraction, 1e-9)
        assertTrue(by.getValue(0).ko && by.getValue(1).ko && by.getValue(2).ko)
        assertFalse(by.getValue(3).ko)
    }

    @Test fun exactly100IsInTheKoZone() {
        assertTrue(rulerSlots(listOf(100.0), lanes = 1).single().ko)
        assertFalse(rulerSlots(listOf(99.9), lanes = 1).single().ko)
    }

    @Test fun equalValuesStackInDifferentLanes() {
        val spots = rulerSlots(listOf(50.0, 50.0, 50.0), lanes = 4)
        assertEquals(listOf(0, 1, 2), spots.sortedBy { it.index }.map { it.lane })
    }

    @Test fun theMostUsedThreatTakesTheBottomLane() {
        // Same value: the earlier index (the list's order) sits lowest.
        val spots = rulerSlots(listOf(70.0, 70.0), lanes = 2).associateBy { it.index }
        assertEquals(0, spots.getValue(0).lane)
        assertEquals(1, spots.getValue(1).lane)
    }

    @Test fun farApartValuesShareTheBottomLane() {
        val spots = rulerSlots(listOf(10.0, 80.0, 140.0), lanes = 4, gap = 10.0)
        assertTrue(spots.all { it.lane == 0 })
    }

    @Test fun closeValuesWithinTheGapStack() {
        val spots = rulerSlots(listOf(40.0, 45.0, 60.0), lanes = 4, gap = 10.0).associateBy { it.index }
        assertEquals(0, spots.getValue(0).lane)
        assertEquals(1, spots.getValue(1).lane)
        assertEquals(0, spots.getValue(2).lane) // 20 points past the first: room on the bottom lane again
    }

    @Test fun fullLanesStillPlaceEveryValueInsideTheLanes() {
        val spots = rulerSlots(List(10) { 50.0 }, lanes = 3)
        assertEquals(10, spots.size)
        assertTrue(spots.all { it.lane in 0 until 3 })
    }

    @Test fun theEmptyListGivesNoSpots() {
        assertTrue(rulerSlots(emptyList(), lanes = 4).isEmpty())
    }

    @Test fun noDamageAndBadNumbersGiveNoSpots() {
        // Immune (0%), NaN and infinity are left off: never a NaN placement.
        val spots = rulerSlots(listOf(0.0, Double.NaN, Double.POSITIVE_INFINITY, -5.0, 30.0), lanes = 4)
        assertEquals(listOf(4), spots.map { it.index })
        assertTrue(spots.all { !it.fraction.isNaN() })
    }

    @Test fun zeroLanesGiveNoSpots() {
        assertTrue(rulerSlots(listOf(50.0), lanes = 0).isEmpty())
    }

    @Test fun summaryCountsKoTwoHitsAndMore() {
        val c = rulerCounts(listOf(1, 1, 1, 2, 2, null, 3, 5))
        assertEquals(RulerCounts(ko = 3, twoHits = 2, more = 3), c)
        assertEquals("KO 3 · 2 hits 2 · 3+ hits 3", rulerSummaryLine(c))
    }

    @Test fun summaryOfNothingIsZeros() {
        assertEquals("KO 0 · 2 hits 0 · 3+ hits 0", rulerSummaryLine(rulerCounts(emptyList())))
    }

    @Test fun theSpokenSummarySaysTheSideAndTheCounts() {
        val spoken = rulerSpoken("What you deal", RulerCounts(3, 9, 8))
        assertEquals("Damage line, what you deal. KO in 1 hit: 3. 2 hits: 9. 3 or more hits: 8.", spoken)
    }

    @Test fun theRulerAddsNoGoldAction() {
        val src = java.io.File("src/main/java/app/pokihelp/core/designsystem/components/DamageRuler.kt").readText()
        assertTrue("PixelButtonStyle.Primary" !in src)
        assertTrue("No hits to show" in src)
        assertTrue("contentDescription" in src)
    }
}
