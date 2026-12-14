package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.compositeOver
import app.pokihelp.core.domain.ALL_TYPES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroBandsTest {
    private val both = listOf(false, true).map { it to pokiTypeColors(it) }

    /** Spec §2 hard rule: the first type's onTint keeps AA on every band, all 18x18 pairs (and single types), both themes. */
    @Test fun everyTypePairKeepsOnTintAa() {
        for ((dark, colors) in both) for (a in ALL_TYPES) for (b in ALL_TYPES + listOf<String?>(null)) {
            if (a == b) continue
            val first = colors[a]
            val bands = heroBandColors(first, b?.let { colors[it] })
            assertEquals(HERO_BANDS, bands.size)
            assertEquals("$a/$b dark=$dark: the top band matches the status-bar scrim", first.tint, bands[0])
            for (band in bands) {
                val r = contrastRatio(first.onTint, band)
                assertTrue("$a/$b dark=$dark onTint on $band is $r", r >= AA_CONTRAST)
            }
        }
    }

    /** Light keeps the hero chip's deeper step: the accent at 25% over the tint. */
    @Test fun singleTypeStepsFromTintToTheChipsDeeperStep() {
        val colors = pokiTypeColors(false)
        for (t in ALL_TYPES) {
            val c = colors[t]
            val bands = heroBandColors(c, null)
            assertEquals(t, c.tint, bands[0])
            assertEquals(t, c.accent.copy(alpha = 0.25f).compositeOver(c.tint), bands[3])
        }
    }

    /** Dark Electric fails AA at 25%, so its ramp eases (still a real step, still AA). */
    @Test fun aFailingRampEasesInsteadOfGoingFlat() {
        val c = pokiTypeColors(true)["electric"]
        val bands = heroBandColors(c, null)
        assertNotEquals(c.accent.copy(alpha = 0.25f).compositeOver(c.tint), bands[3])
        assertNotEquals(c.tint, bands[3])
    }

    @Test fun dualTopHalfIsTheFirstTintAndTheBottomStepsIntoTheSecond() {
        val colors = pokiTypeColors(false)
        val fire = colors["fire"]
        val water = colors["water"]
        assertEquals(
            listOf(fire.tint, fire.tint, water.tint.copy(alpha = 0.5f).compositeOver(fire.tint), water.tint),
            heroBandColors(fire, water),
        )
    }

    /** Spec §2: a pair that fails the check falls back to the first type's single-type ramp. */
    @Test fun aFailingPairFallsBackToTheFirstTypesRamp() {
        val fire = pokiTypeColors(false)["fire"]
        val clash = fire.copy(tint = fire.onTint) // a second tint the first type's text cannot sit on
        assertEquals(heroBandColors(fire, null), heroBandColors(fire, clash))
    }

    @Test fun bandsAreFourWithEightDpJoinsCentredOnEvenEdges() {
        val rows = 100 // edges at 24, 50, 74 (25 and 75 round down to even); joins are 8 rows of 1dp
        for (col in 0 until 16) {
            for (row in 0 until 20) assertEquals("row $row", 0, heroBandAt(col, row, rows))
            for (row in 28 until 46) assertEquals("row $row", 1, heroBandAt(col, row, rows))
            for (row in 54 until 70) assertEquals("row $row", 2, heroBandAt(col, row, rows))
            for (row in 78 until rows) assertEquals("row $row", 3, heroBandAt(col, row, rows))
        }
        for ((edge, band) in listOf(24 to 1, 50 to 2, 74 to 3)) {
            val counts = (edge - 4 until edge + 4).map { row ->
                val cells = (0 until 16).map { heroBandAt(it, row, rows) }
                assertTrue("row $row: $cells", cells.all { it == band || it == band - 1 })
                cells.count { it == band }
            }
            assertEquals("join at $edge", listOf(4, 4, 8, 8, 8, 8, 12, 12), counts)
        }
    }
}
