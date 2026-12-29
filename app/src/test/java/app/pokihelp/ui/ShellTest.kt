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

    /** Pushed pages keep the bar; the page that builds a team, the tracker and the two My Pokémon editors have their own at the bottom, so no tab tap drops a draft. */
    @Test fun onlyPagesWithTheirOwnBarHideTheTabs() {
        listOf(Routes.HOME, Routes.TEAM, Routes.POKEMON, Routes.SEARCH, Routes.COLLECTION, null).forEach { assertTrue(showsTabs(it)) }
        (Routes.BUILD_PAGES + listOf(Routes.TRACKER, Routes.OWNED_BUILD, Routes.COLLECTION_ADD)).forEach { assertFalse(showsTabs(it)) }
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
