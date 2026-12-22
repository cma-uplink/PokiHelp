package app.pokihelp.feature.promode

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Stat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fit tests for the pro stats table, in the style of TitleFitTest, plus a width model at 320dp / font 1.3. */
class ProCalcTest {
    private val garchomp = Stats(183, 182, 115, 90, 105, 169)

    @Test fun cellsAreInStatOrderAndSpokenWithNames() {
        assertEquals(listOf(183, 182, 115, 90, 105, 169), statCells(garchomp))
        assertEquals("Garchomp: HP 183, Atk 182, Def 115, SpA 90, SpD 105, Spe 169", statsSpoken("Garchomp", garchomp))
    }

    @Test fun foulPlayBoldsTheDefendersAttackNotTheAttackers() {
        assertEquals(setOf(Stat.ATK), statsInPlay("earthquake", Stat.ATK, Stat.DEF, attacker = true))
        assertEquals(setOf(Stat.HP, Stat.DEF), statsInPlay("earthquake", Stat.ATK, Stat.DEF, attacker = false))
        assertEquals(emptySet<Stat>(), statsInPlay("foulplay", Stat.ATK, Stat.DEF, attacker = true))
        assertEquals(setOf(Stat.HP, Stat.DEF, Stat.ATK), statsInPlay("foulplay", Stat.ATK, Stat.DEF, attacker = false))
        assertEquals(setOf(Stat.HP, Stat.DEF), statsInPlay("psyshock", Stat.SPA, Stat.DEF, attacker = false))
    }

    @Test fun oneLineOnlyWhenNameAndSixCellsFit() {
        assertTrue(statsRowFitsOneLine(80f, 30f, 260f))
        assertFalse(statsRowFitsOneLine(81f, 30f, 260f))
    }

    // Width model in dp: JetBrains Mono digits are 0.6 em; numberDense is 14sp; a 4dp gap per cell; Inter body text ~0.62 em (generous).
    private fun cellDp(scale: Float) = 3 * 0.6f * 14f * scale + 4f
    private fun nameDp(name: String, scale: Float) = name.length * 0.62f * 14f * scale + 8f
    private fun innerDp(screenDp: Float, narrow: Boolean) = screenDp - 2 * (if (narrow) 10f else 16f) - 2 * 10f - 2f // screen pad, card pad, border

    @Test fun narrowLargeFontFallsBackToTwoLinesAndTheNumbersStillFit() {
        val avail = innerDp(320f, narrow = true)
        assertFalse(statsRowFitsOneLine(nameDp("Garchomp", 1.3f), cellDp(1.3f), avail))
        assertTrue("six numbers alone fit 320dp at 1.3", 6 * cellDp(1.3f) <= avail) // the two-line row's number line
    }

    @Test fun phoneAtNormalFontKeepsLongNamesOnOneLine() {
        assertTrue(statsRowFitsOneLine(nameDp("Crabominable", 1f), cellDp(1f), innerDp(411f, narrow = false)))
    }
}
