package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.feature.teams.page.LIVE_GUESS_NOTE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Side switch and panel (task 3): spoken tiles, which pairs fit, the move chip, sprite size and the Guess tag. */
class SidePanelTest {
    private val data = RealData.data

    @Test fun sideTilesStillSayItemAndNature() {
        assertEquals("Attacker, Garchomp, Life Orb, Adamant, selected", sideTileSpoken(CalcSide.ATTACKER, "Garchomp", "Life Orb", "Adamant", true))
        assertEquals("Defender, Incineroar, Sitrus Berry, Impish", sideTileSpoken(CalcSide.DEFENDER, "Incineroar", "Sitrus Berry", "Impish", false))
    }

    // Inner panel widths: 411 dp → 355, 360 dp → 304 (screen − 2×16 page − 2×12 card).
    @Test fun natureAndBoostPairOnlyWhenTheyFit() {
        assertTrue(pairFits(355f, 170f, 170f, 1f)); assertFalse(pairFits(304f, 170f, 170f, 1f))
        assertTrue(pairFits(304f, 140f, 140f, 1f)); assertFalse(pairFits(355f, 140f, 140f, 1.3f))
    }

    @Test fun moveShowsItsSymbolWhenNarrowOrLarge() {
        assertEquals(ChipSize.Full, moveChipSize(355f, 1f))
        assertEquals(ChipSize.Symbol, moveChipSize(304f, 1f))
        assertEquals(ChipSize.Symbol, moveChipSize(355f, 1.3f))
    }

    @Test fun sideSpritesShrinkOnNarrowTiles() {
        assertEquals(40f, sideSpriteDp(163f))
        assertEquals(32f, sideSpriteDp(138f))
    }

    @Test fun onlyATypicalLiveSetIsAGuess() {
        val s = buildState(defaultInputs(data), data)
        assertFalse(sideIsGuess(s.copy(meta = null), CalcSide.ATTACKER))
        assertTrue(sideIsGuess(s.copy(meta = MetaSets("live", null, null, attackerNote = LIVE_GUESS_NOTE)), CalcSide.ATTACKER))
        assertFalse(sideIsGuess(s.copy(meta = MetaSets("live", null, null, attackerNote = LIVE_GUESS_NOTE)), CalcSide.DEFENDER))
    }
}
