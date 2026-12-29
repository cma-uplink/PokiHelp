package app.pokihelp.feature.dex

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.domain.Nature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Pokémon page items of the 0.37 UI wave: A10 share headers, B9 tiers, B10 spread row, B11 top 3, B12 matchups, B13 moves. */
class PokemonPageUxWaveTest {
    private val data = RealData.data
    private fun sp(id: String) = data.speciesById.getValue(id)

    @Test fun usageSectionsShowTheTopThreeThenShowAll() {
        val rows = (1..7).toList()
        assertEquals(listOf(1, 2, 3), usageRowsShown(rows, open = false))
        assertEquals(rows, usageRowsShown(rows, open = true))
    }

    @Test fun theSpreadRowSaysWhatIsSet() {
        assertEquals("SP and nature", spreadSummary(0, 66, null))
        assertEquals("32 of 66 SP · Adamant", spreadSummary(32, 66, Nature.ADAMANT))
        assertEquals("Timid", spreadSummary(0, 66, Nature.TIMID))
    }

    @Test fun emptyMultiplierRowsAreHidden() {
        val groups = matchupGroups(data.typeChart, sp("garchomp"))
        val shown = visibleMatchups(groups)
        assertTrue(shown.all { it.second.isNotEmpty() })
        assertTrue(shown.any { it.first == 4.0 }) // Ice
        assertFalse(visibleMatchups(matchupGroups(data.typeChart, sp("charizard"))).any { it.second.isEmpty() })
    }

    @Test fun metaAttackersAreRankedAndHitSuperEffectively() {
        val f = format(mon("incineroar", 1, 0.5), mon("garchomp", 2, 0.4), mon("kingambit", 3, 0.3), mon("dragonite", 4, 0.2))
        val meta = DetailMeta(usage = usageFile(doubles = f), shown = ShownUsage(f.copy(rankOnly = true), live = true, updated = "2026-12-25"))
        val a = metaAttackers(meta, sp("garchomp"), data)!!
        // Garchomp itself is left out; Dragonite's Dragon type hits it ×2; Incineroar and Kingambit have no type that does.
        assertEquals(listOf("dragonite"), a.list.map { it.id })
        assertEquals(4, a.list.single().rank)
        assertEquals(listOf(MetaHit("Dragon")), a.list.single().hits)
        assertTrue(a.source, a.source.startsWith("Battle data provided by Pokémon Champions Battle Data"))
        assertNull(metaAttackers(DetailMeta(), sp("garchomp"), data))
    }

    @Test fun movesSearchSortAndCommonTags() {
        val moves = learnsetMoves(data, sp("garchomp"))
        val found = sortAndSearchMoves(moves, "earth quake", MoveSort.POWER, emptySet())
        assertEquals(listOf("earthquake"), found.map { it.id })
        val byName = sortAndSearchMoves(moves, "", MoveSort.NAME, emptySet()).map { it.name }
        assertEquals(byName.sorted(), byName)
        val common = listOf("protect", "earthquake")
        assertEquals(common, sortAndSearchMoves(moves, "", MoveSort.COMMON, common).take(2).map { it.id })
        assertEquals(moves, sortAndSearchMoves(moves, "  ", MoveSort.POWER, emptySet()))
        val view = UsageView("Doubles", "Smogon", "", "", "", null, null, null)
        assertEquals(emptySet<String>(), commonMoveIds(view))
        assertEquals("Sort: Power", moveSortText(MoveSort.POWER))
        // Accuracy: moves that never miss first; PP: most first.
        val byAccuracy = sortAndSearchMoves(moves, "", MoveSort.ACCURACY, emptySet()).map { it.accuracy ?: 101 }
        assertEquals(byAccuracy.sortedDescending(), byAccuracy)
        val byPp = sortAndSearchMoves(moves, "", MoveSort.PP, emptySet()).map { it.pp }
        assertEquals(byPp.sortedDescending(), byPp)
    }

    @Test fun theCollapsedBarsMenuHoldsTheRowsActions() {
        val state = previewDetailState()
        assertEquals(listOf("Add to team", "Save", "Compare", "Calc"), collapsedMenu(state.copy(favorite = false), {}, {}, {}, {}).map { it.label })
        assertEquals("Saved", collapsedMenu(state.copy(favorite = true), {}, {}, {}, {})[1].label)
    }
}
