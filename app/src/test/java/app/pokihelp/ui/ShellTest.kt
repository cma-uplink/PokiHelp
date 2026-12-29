package app.pokihelp.ui

import app.pokihelp.core.data.BattleFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellTest {
    /** The format names are looked up by ordinal, so the order must stay Doubles, Singles. */
    @Test fun formatNamesMatchBattleFormatOrder() {
        assertEquals(listOf(BattleFormat.DOUBLES, BattleFormat.SINGLES), BattleFormat.entries.toList())
        assertEquals(listOf("Doubles", "Singles"), FORMAT_NAMES)
    }

    /** Pushed pages keep the bar; the guided build and the tracker have their own bar at the bottom. */
    @Test fun onlyTheGuidedBuildAndTheTrackerHideTheTabs() {
        listOf(Routes.HOME, Routes.TEAM, Routes.POKEMON, Routes.SEARCH, null).forEach { assertTrue(showsTabs(it)) }
        listOf(Routes.GUIDED, Routes.TRACKER).forEach { assertFalse(showsTabs(it)) }
    }

    /** A pushed page lights the tab it was opened from. */
    @Test fun aPushedPageLightsItsTab() {
        assertEquals(Routes.DEX, litTab(Routes.DEX, Routes.HOME, listOf(Routes.HOME, Routes.DEX)))
        assertEquals(Routes.DEX, litTab(Routes.POKEMON, Routes.DEX, listOf(Routes.HOME, Routes.DEX)))
        assertEquals(Routes.HOME, litTab(Routes.SEARCH, Routes.HOME, listOf(Routes.HOME)))
        // After a restart the last tab is not known: the one above Home in the stack.
        assertEquals(Routes.TEAMS, litTab(Routes.TEAM, null, listOf(Routes.HOME, Routes.TEAMS)))
        // The last tab was left with its pages: a link opened over Home is Home's.
        assertEquals(Routes.HOME, litTab(Routes.POKEMON, Routes.CALC, listOf(Routes.HOME)))
    }
}
