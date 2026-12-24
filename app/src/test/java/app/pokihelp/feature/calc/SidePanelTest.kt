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

    // Panel widths, on the page since the compact look (no card): 411 dp → 379, 360 dp → 328 (screen − 2×16 page).
    @Test fun natureAndBoostPairOnlyWhenTheyFit() {
        assertTrue(pairFits(379f, 170f, 170f, 1f)); assertFalse(pairFits(328f, 170f, 170f, 1f))
        assertTrue(pairFits(328f, 140f, 140f, 1f)); assertFalse(pairFits(379f, 140f, 140f, 1.3f))
    }

    @Test fun moveShowsItsSymbolWhenNarrowOrLarge() {
        assertEquals(ChipSize.Full, moveChipSize(379f, 1f))
        assertEquals(ChipSize.Symbol, moveChipSize(328f, 1f)) // a 360 dp phone still shows the symbol, as in the card
        assertEquals(ChipSize.Symbol, moveChipSize(379f, 1.3f))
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
