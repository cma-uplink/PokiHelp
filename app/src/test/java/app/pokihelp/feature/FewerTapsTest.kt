package app.pokihelp.feature

import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.battle.EMPTY_SIX
import app.pokihelp.feature.battle.restoredOpponents
import app.pokihelp.feature.calc.MAX_HISTORY
import app.pokihelp.feature.calc.Rosters
import app.pokihelp.feature.calc.SavedCalc
import app.pokihelp.feature.calc.SavedCalcList
import app.pokihelp.feature.calc.calcTeamPicks
import app.pokihelp.feature.calc.clearField
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.feature.calc.restoreField
import app.pokihelp.feature.calc.restoreHistory
import app.pokihelp.feature.dex.DexTab
import app.pokihelp.feature.dex.dexSearchHint
import app.pokihelp.feature.dex.tabTopScroll
import app.pokihelp.feature.dex.headerCollapsed
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.feature.ranked.restoredMatches
import app.pokihelp.feature.teams.restoredQuick
import app.pokihelp.feature.tracker.trackerMatches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.20 "fewer taps" items with logic: Undo restores (31, 32), the tracker's typo match (36), Dex wording (35), tab tops (27), Calc teams (30). */
class FewerTapsTest {
    private val data = RealData.data
    private val inputs = defaultInputs(data)

    @Test fun undoBringsTheRecentCalcsBackUnderNewerOnes() {
        val old = SavedCalcList(listOf(SavedCalc("a", 1, inputs), SavedCalc("b", 1, inputs.copy(attacker = inputs.attacker.copy(moveId = "dragonclaw")))))
        assertEquals(old.entries, restoreHistory(SavedCalcList(), old).entries)
        // A calc made since stays on top, and the same matchup isn't listed twice.
        val since = SavedCalcList(listOf(SavedCalc("c", 2, inputs)))
        assertEquals(listOf("c", "b"), restoreHistory(since, old).entries.map { it.id })
        // A different defender each, so every entry is its own matchup.
        val many = SavedCalcList(data.species.take(MAX_HISTORY).mapIndexed { i, s -> SavedCalc("x$i", 1, inputs.copy(defender = inputs.defender.copy(speciesId = s.id))) })
        assertEquals(MAX_HISTORY, restoreHistory(since, many).entries.size)
    }

    @Test fun undoBringsTheFieldBackButKeepsTheFormatAndPokemon() {
        val busy = inputs.copy(field = inputs.field.copy(weather = Weather.RAIN, reflect = true), tailwind = true, trickRoom = true)
        val cleared = clearField(busy)
        assertEquals(Weather.NONE, cleared.field.weather)
        val later = cleared.copy(defender = cleared.defender.copy(speciesId = "incineroar"), field = cleared.field.copy(doubles = !busy.field.doubles))
        val back = restoreField(later, busy)
        assertEquals(Weather.RAIN, back.field.weather)
        assertTrue(back.field.reflect && back.tailwind && back.trickRoom)
        assertEquals(later.field.doubles, back.field.doubles)
        assertEquals("incineroar", back.defender.speciesId)
    }

    @Test fun undoRefillsTheirTeamWithoutOverwritingANewPick() {
        val before = EMPTY_SIX.toMutableList().apply { this[0] = TeamSlot("garchomp"); this[2] = TeamSlot("incineroar") }
        assertEquals(before, restoredOpponents(EMPTY_SIX, before))
        val picked = EMPTY_SIX.toMutableList().apply { this[0] = TeamSlot("pelipper") }
        val back = restoredOpponents(picked, before)
        assertEquals("pelipper", back[0].speciesId)
        assertEquals("incineroar", back[2].speciesId)
    }

    @Test fun undoKeepsWhatWasAddedSinceAndCapsAtSix() {
        assertEquals(listOf("a", "b"), restoredQuick(emptyList(), listOf("a", "b")))
        assertEquals(listOf("c", "a", "b"), restoredQuick(listOf("c", "a"), listOf("a", "b")))
        assertEquals(listOf("g", "h", "a", "b", "c", "d"), restoredQuick(listOf("g", "h"), listOf("a", "b", "c", "d", "e", "f")))
    }

    @Test fun undoPutsTheMatchBackInItsPlaceOnce() {
        fun m(id: String) = MatchRecord(id, 1, BattleFormat.DOUBLES, MatchResult.WIN)
        val list = listOf(m("a"), m("c"))
        assertEquals(listOf("a", "b", "c"), restoredMatches(list, m("b"), 1).map { it.id })
        assertEquals(listOf("a", "c", "b"), restoredMatches(list, m("b"), 9).map { it.id })
        assertEquals(list, restoredMatches(list, m("a"), 0)) // already there: no twin
    }

    @Test fun trackerSearchForgivesTypos() {
        val moves = listOf("earthquake" to "Earthquake", "protect" to "Protect", "flareblitz" to "Flare Blitz")
        assertEquals("earthquake", trackerMatches(moves, "earthqake").first().first)
        assertEquals("flareblitz", trackerMatches(moves, "flare").first().first)
        assertTrue(trackerMatches(moves, "  ").isEmpty())
        assertTrue(trackerMatches(moves, "zzzzzz").isEmpty())
    }

    @Test fun dexHintKeepsPokemonCapitalised() {
        assertEquals("Search Pokémon", dexSearchHint(DexTab.POKEMON))
        assertEquals("Search moves", dexSearchHint(DexTab.MOVES))
        assertEquals("Search items", dexSearchHint(DexTab.ITEMS))
    }

    @Test fun aNewTabLandsJustUnderThePinnedHeaderStillCollapsed() {
        val offset = tabTopScroll(heroHeightPx = 900, collapsedHeightPx = 200)
        assertEquals(700, offset)
        assertTrue(headerCollapsed(0, offset, 900, 200))
        assertEquals(0, tabTopScroll(100, 200))
    }

    @Test fun calcPickerOffersTeamMembersWithTheirSets() {
        val golurk = TeamSlot("golurk", "ironfist", "golurkite", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), listOf("highhorsepower", "poltergeist", null, null), shiny = true)
        val team = Team("t1", "Rain", listOf(golurk, TeamSlot(), TeamSlot("notapokemon")))
        val r = Rosters.of(data)
        val attackers = calcTeamPicks(data, listOf(team), attacker = true, roster = r.attackers)
        assertEquals(1, attackers.size)
        val (pick, side) = attackers.single()
        assertEquals("t:t1:0", pick.key)
        assertEquals("Rain, slot 1", pick.label)
        assertEquals("golurkmega", side.speciesId) // the stone makes the Mega, as Open in calc does
        assertTrue(side.shiny)
        val defenders = calcTeamPicks(data, listOf(team), attacker = false, roster = r.calc)
        assertFalse(defenders.single().second.shiny)
        assertTrue(calcTeamPicks(data, listOf(team), attacker = true, roster = emptyList()).isEmpty())
    }
}
