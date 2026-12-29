package app.pokihelp.feature.dex

import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.data.meta.UsageMon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Dex list, peek and add-to-team items of the 0.37 UI wave: B5 forms, B6 sort and column, B7 numbers, B8 add to team. */
class DexUxWaveTest {
    private val data = RealData.data
    private fun mon(id: String, rank: Int) = UsageMon(id, rank, 0.1, abilities = emptyList(), items = emptyList(), moves = emptyList(), spreads = emptyList(), teammates = emptyList())

    @Test fun formsFoldIntoTheirBaseRowByDefault() {
        val rows = dexRows(data, DexFilters())
        val ids = rows.species.map { it.id }
        assertTrue("charizard" in ids)
        assertTrue("charizardmegax" !in ids && "rotomwash" !in ids && "ninetalesalola" !in ids)
        assertEquals(2, rows.hiddenForms["charizard"]) // Mega X and Mega Y
        assertEquals(5, rows.hiddenForms["rotom"])
        assertEquals("+2 forms", formsTag(2))
        assertEquals("+1 form", formsTag(1))
    }

    @Test fun showFormsListsThemAndANameSearchFindsThem() {
        assertTrue("charizardmegax" in dexRows(data, DexFilters(showForms = true)).species.map { it.id })
        val found = dexRows(data, DexFilters(query = "rotom-wash")).species.map { it.id }
        assertTrue(found.toString(), "rotomwash" in found)
        // A form whose base the filters leave out stays as its own row: Hisuian Arcanine is Rock, Arcanine is not.
        assertTrue("arcaninehisui" in dexRows(data, DexFilters(pokemonTypes = listOf("Rock"))).species.map { it.id })
    }

    @Test fun statAndUsageOrdersPickTheirColumn() {
        val vm = DexViewModel()
        vm.onSort(DexOrder.ATK)
        assertEquals(DexColumn.ATK, vm.filters.value.column)
        vm.onSort(DexOrder.NAME) // No. and Name keep the column
        assertEquals(DexColumn.ATK, vm.filters.value.column)
        vm.onSort(DexOrder.RANK)
        assertEquals(DexColumn.RANK, vm.filters.value.column)
        assertEquals("Sort: No.", sortButtonText(DexOrder.NUMBER))
    }

    @Test fun attackSortAndUsageRankSort() {
        val atk = legalSpecies(data, DexFilters(sort = DexOrder.ATK, showForms = true)).map { it.baseStats.atk }
        assertEquals(atk.sortedDescending(), atk)
        val ranks = mapOf("incineroar" to 1, "garchomp" to 2)
        val byRank = legalSpecies(data, DexFilters(sort = DexOrder.RANK), ranks = ranks).map { it.id }
        assertEquals(listOf("incineroar", "garchomp"), byRank.take(2))
        val chomp = data.speciesById.getValue("garchomp")
        assertEquals("#2", dexColumnValue(chomp, DexColumn.RANK, ranks))
        assertEquals("\u2014", dexColumnValue(chomp, DexColumn.RANK, emptyMap()))
        assertEquals(chomp.baseStats.spa.toString(), dexColumnValue(chomp, DexColumn.SPA, ranks))
    }

    @Test fun ranksNameTheirSource() {
        val live = dexRankSource(ShownUsage(MetaFixtures.format(mon("garchomp", 3)).copy(rankOnly = true), live = true, updated = "2026-12-25"), null)!!
        assertEquals(mapOf("garchomp" to 3), live.ranks)
        assertEquals(BATTLE_DATA_NAME, live.label)
        assertTrue(live.source, live.source.startsWith("Battle data provided by Pokémon Champions Battle Data"))
        assertNull(dexRankSource(null, null))
    }

    @Test fun columnSurvivesProcessDeath() {
        val f = DexFilters(sort = DexOrder.SPA, column = DexColumn.SPA, showForms = true)
        assertEquals(f, restoreFilters(saveFilters(f)))
        // Saved by an older version (no column, no forms flag): the defaults.
        val old = saveFilters(DexFilters()).replace(",\"column\":\"BST\"", "").replace(",\"showForms\":false", "")
        assertEquals(DexFilters(), restoreFilters(old))
    }

    @Test fun numbersHaveNoLeadingZeros() {
        assertEquals("#3", dexNumber(3))
        assertEquals("#445", dexNumber(445))
    }

    @Test fun addToTeamUsesTheFirstEmptySlotAndTheEditorsStartingSet() {
        val team = Team("t", "Team 1", slots = listOf(TeamSlot(speciesId = "incineroar")) + List(5) { TeamSlot() })
        val out = addToTeam(data, team, "garchomp") as AddOutcome.Added
        assertEquals(1, out.slot)
        assertEquals("garchomp", out.team.slots[1].speciesId)
        assertEquals("Added Garchomp to Team 1", out.message)
        // Species Clause, a full team.
        assertEquals("Team 1 already has Garchomp.", (addToTeam(data, out.team, "garchomp") as AddOutcome.Refused).message)
        val full = Team("f", "Six", slots = listOf("incineroar", "garchomp", "charizard", "sneasler", "kingambit", "pelipper").map { TeamSlot(speciesId = it) })
        assertEquals("Six is full.", (addToTeam(data, full, "dragonite") as AddOutcome.Refused).message)
    }

    @Test fun aMegaPageAddsItsBaseHoldingTheStone() {
        val team = Team("t", "Team 1")
        val out = addToTeam(data, team, "charizardmegay") as AddOutcome.Added
        val slot = out.team.slots[0]
        assertEquals("charizard", slot.speciesId)
        assertEquals("charizarditey", slot.item)
        assertTrue(out.message, out.message.endsWith("with Charizardite Y"))
        // Item Clause: the stone is held already, so the new member comes without it.
        val holder = Team("h", "Team 2", slots = listOf(TeamSlot(speciesId = "incineroar", item = "charizarditey")) + List(5) { TeamSlot() })
        assertNull((addToTeam(data, holder, "charizardmegay") as AddOutcome.Added).team.slots[1].item)
    }

    @Test fun aNewTeamStartsWithThePokemon() {
        val t = newTeamWith(data, "garchomp", listOf(Team("a", "Team 1")), "id")!!
        assertEquals("Team 2", t.name)
        assertEquals("garchomp", t.slots[0].speciesId)
        assertEquals(6, t.slots.size)
        assertNotNull(newMemberSlot(data, "garchomp"))
    }

    /** Teams it can go on first, the one opened last at the top; the others say why not. */
    @Test fun theSheetSortsTeamsByRoomThenByLastOpened() {
        fun team(id: String, vararg ids: String) = Team(id, id, slots = List(6) { TeamSlot(speciesId = ids.getOrNull(it)) })
        val teams = listOf(team("has", "garchomp"), team("full", "incineroar", "rillaboom", "charizard", "sneasler", "kingambit", "pelipper"), team("a", "incineroar"), team("b"))
        val rows = addRows(data, teams, "garchomp", listOf("full", "b"))
        assertEquals(listOf("b", "a", "full", "has"), rows.map { it.team.id })
        assertEquals(listOf("0 of 6 · goes in slot 1", "1 of 6 · goes in slot 2", "6 of 6 · full", "Already has Garchomp"), rows.map { it.detail })
        assertEquals(listOf(0, 1, null, null), rows.map { it.slot })
    }
}
