package app.pokihelp.feature.collection

import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.RealData
import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.teams.RankedThreat
import app.pokihelp.feature.teams.teamRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectionLogicTest {
    private val data = RealData.data
    private val chomp = TeamSlot("garchomp", "roughskin", "choicescarf", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", null, null, null))
    private fun ids() = generateSequence(1) { it + 1 }.map { "n$it" }.iterator().let { i -> { i.next() } }

    @Test fun theListSortsByNameOrDate() {
        val shown = listOf("venusaur", "charizard", "archaludon").map { data.speciesById.getValue(it) to OwnedEntry(it) }
        assertEquals(listOf("archaludon", "charizard", "venusaur"), sortOwned(shown, OwnedSort.NAME).map { it.first.id })
        assertEquals(shown, sortOwned(shown, OwnedSort.ADDED))
    }

    /** The most used Pokémon not owned yet; a Mega counts as owned with its base. */
    @Test fun missingPicksSkipWhatIsOwned() {
        val ranked = listOf("charizardmegay", "rillaboom", "incineroar", "garchomp", "pelipper").mapIndexed { i, id -> RankedThreat(data.speciesById.getValue(id), i + 1, null) }
        assertEquals(listOf("incineroar", "garchomp", "pelipper"), missingMostUsed(ranked, setOf("charizard", "rillaboom")).map { it.species.id })
        assertEquals(listOf(1, 2, 3), missingMostUsed(ranked, emptySet()).map { it.rank })
    }

    @Test fun progressPercentRoundsDown() {
        val p = collectionProgress(data, listOf(OwnedEntry("garchomp")), emptyList(), app.pokihelp.feature.teams.teamRoster(data))
        assertEquals(38, ownedPercent(p.copy(owned = 142, total = 370))); assertEquals(99, ownedPercent(p.copy(owned = 369, total = 370))); assertEquals(0, ownedPercent(p.copy(owned = 0, total = 0)))
        assertEquals(2, p.megas.size); assertTrue(p.megaTotal > p.megas.size) // Mega and Mega Z of all the Megas there are
    }

    /** What the app and its board show: legal Pokémon only, Megas included, a Pokémon and its Mega in one place. */
    @Test fun missingPicksRankWhatCanBeBrought() {
        val ids = listOf("charizardmegay", "charizard", "notamon", data.species.first { it.status != "legal" }.id, "rillaboom", "incineroar", "garchomp")
        val format = MetaFixtures.format(*ids.mapIndexed { i, id -> UsageMon(id, i + 1, 0.0, abilities = emptyList(), items = emptyList(), moves = emptyList(), spreads = emptyList(), teammates = emptyList()) }.toTypedArray())
        val usage = BestUsage(format, label = null, updated = "2026-12-26")
        assertEquals(listOf("charizardmegay", "rillaboom", "incineroar"), missingPicks(data, usage, emptySet()).map { it.species.id })
        assertEquals(listOf("incineroar", "garchomp"), missingPicks(data, usage, setOf("charizard", "rillaboom")).map { it.species.id })
        assertEquals(emptyList<RankedThreat>(), missingPicks(data, null, emptySet()))
    }

    @Test fun aBuildReadsInTwoLinesAndHasAName() {
        assertEquals("Choice Scarf · Rough Skin · Jolly · 2 / 32 / 0 / 0 / 0 / 32", buildSetLine(data, chomp))
        assertEquals("Earthquake", buildMovesLine(data, chomp)); assertEquals("No moves", buildMovesLine(data, TeamSlot("garchomp")))
        assertEquals("Choice Scarf", buildName(data, OwnedBuild("a", "", chomp), 0)) // the item it holds now
        assertEquals("Mine", buildName(data, OwnedBuild("a", "Mine", chomp), 0))
    }

    @Test fun shinyIsToggledOnTheEntry() {
        val e = listOf(OwnedEntry("garchomp"))
        assertTrue(setOwnedShiny(e, "garchomp", true).single().shiny)
        assertEquals(e, setOwnedShiny(e, "golurk", true))
    }

    @Test fun savingAShinySlotMarksTheEntryShinyAndDropsLocks() {
        val out = upsertBuild(emptyList(), "garchomp", OwnedBuild("b", slot = TeamSlot("garchomp", item = "lifeorb", shiny = true, keep = setOf(0))), 1L)
        assertTrue(out.single().shiny)
        assertTrue(out.single().builds.single().slot.shiny)
        assertEquals(emptySet<Int>(), out.single().builds.single().slot.keep)
        assertTrue(hasBuild(out, "garchomp", TeamSlot("garchomp", item = "lifeorb", shiny = true, keep = setOf(2))))
    }

    @Test fun addFromTeamsCarriesShiny() {
        val slot = chomp.copy(shiny = true)
        val r = addFromTeams(emptyList(), listOf(Team("t", "T", listOf(slot) + List(5) { TeamSlot() })), data, 1L, ids())
        assertTrue(r.entries.single().shiny)
        assertTrue(r.entries.single().builds.single().slot.shiny)
    }

    @Test fun restoreNeverDropsAShinyFlag() {
        val out = mergeOwned(listOf(OwnedEntry("garchomp")), listOf(OwnedEntry("garchomp", shiny = true)), ids()).entries.single()
        assertTrue(out.shiny)
        assertTrue(mergeOwned(listOf(OwnedEntry("garchomp", shiny = true)), listOf(OwnedEntry("garchomp")), ids()).entries.single().shiny)
    }

    @Test fun orderIsOldestFirstThenId() {
        val e = listOf(OwnedEntry("b", addedAt = 2), OwnedEntry("c", addedAt = 1), OwnedEntry("a", addedAt = 2))
        assertEquals(listOf("c", "a", "b"), sortedEntries(e).map { it.speciesId })
    }

    @Test fun addAndRemoveOwned() {
        val e = addOwned(emptyList(), "garchomp", 5)
        assertEquals(listOf(OwnedEntry("garchomp", addedAt = 5)), e)
        assertEquals(e, addOwned(e, "garchomp", 9)) // already owned: addedAt kept
        assertEquals(emptyList<OwnedEntry>(), removeOwned(e, "garchomp"))
    }

    @Test fun blankBuild() {
        assertTrue(isBlankBuild(TeamSlot("garchomp", "roughskin")))
        assertFalse(isBlankBuild(TeamSlot("garchomp", nature = Nature.JOLLY)))
        assertFalse(isBlankBuild(chomp))
    }

    @Test fun buildsUpsertDeleteAndUndo() {
        val b = OwnedBuild("b1", "Scarf set", chomp)
        var e = upsertBuild(emptyList(), "garchomp", b, 3)
        assertEquals(listOf(OwnedEntry("garchomp", listOf(b), 3)), e) // marks owned too
        val renamed = b.copy(label = "Fast")
        e = upsertBuild(e, "garchomp", renamed, 4)
        assertEquals(listOf(renamed), e.single().builds)
        assertTrue(hasBuild(e, "garchomp", chomp))
        e = upsertBuild(e, "garchomp", OwnedBuild("b2", slot = chomp.copy(item = "lifeorb")), 4)
        val gone = deleteBuild(e, "garchomp", "b1")
        assertEquals(listOf("b2"), gone.single().builds.map { it.id })
        assertEquals(e, restoreBuild(gone, "garchomp", renamed, 0))
        assertEquals(e, restoreBuild(e, "garchomp", renamed, 0)) // already there
        assertEquals(emptyList<OwnedEntry>(), restoreBuild(emptyList(), "garchomp", renamed, 0)) // Pokémon removed meanwhile
        assertEquals("Fast", buildName(data, renamed, 0))
        assertEquals("Build 2", buildName(data, OwnedBuild("x", slot = chomp.copy(item = null)), 1))
    }

    @Test fun addFromTeamsSkipsBlankAndEqualBuilds() {
        val teams = listOf(
            Team("a", "A", listOf(chomp, TeamSlot("incineroar", "intimidate"), TeamSlot(), TeamSlot("nosuchmon"))),
            Team("b", "B", listOf(chomp, chomp.copy(item = "lifeorb"))),
        )
        val r = addFromTeams(listOf(OwnedEntry("incineroar", addedAt = 1)), teams, data, 7, ids())
        assertEquals(1, r.pokemon)
        assertEquals(2, r.builds)
        assertEquals(listOf("incineroar", "garchomp"), r.entries.map { it.speciesId })
        assertEquals(listOf("n1", "n2"), r.entries[1].builds.map { it.id })
        assertEquals("Added 1 Pokémon and 2 builds from your teams.", addFromTeamsMessage(r))
        val again = addFromTeams(r.entries, teams, data, 8, ids())
        assertEquals(r.entries, again.entries)
        assertEquals("Everything in your teams is already here.", addFromTeamsMessage(again))
    }

    @Test fun addedWordsCounts() {
        assertEquals("Added 9 Pokémon and 12 builds", addedWords(9, 12))
        assertEquals("Added 1 build", addedWords(0, 1))
        assertEquals("Added 1 Pokémon", addedWords(1, 0))
        assertEquals(null, addedWords(0, 0))
    }

    @Test fun mergeOwnedAddsNewSpeciesAndNewBuildsOnly() {
        val b1 = OwnedBuild("b1", "", chomp)
        val existing = listOf(OwnedEntry("garchomp", listOf(b1), 1))
        val restored = listOf(
            OwnedEntry("garchomp", listOf(OwnedBuild("other", "", chomp), OwnedBuild("b1", "Orb", chomp.copy(item = "lifeorb"))), 9),
            OwnedEntry("incineroar", listOf(OwnedBuild("i1", "", TeamSlot("incineroar", nature = Nature.CAREFUL))), 9),
        )
        val r = mergeOwned(existing, restored, ids())
        assertEquals(1, r.pokemon)
        assertEquals(2, r.builds) // the clashing build id gets a new id; the equal slot is skipped
        val g = r.entries.first()
        assertEquals(listOf("b1", "n1"), g.builds.map { it.id })
        assertEquals(1L, g.addedAt)
        assertEquals(restored[1], r.entries[1])
        assertEquals(r.entries, mergeOwned(r.entries, restored, ids()).entries) // restoring again adds nothing
    }

    @Test fun progressCountsMegasAndTeamsNotMarked() {
        val roster = teamRoster(data)
        val entries = listOf(
            OwnedEntry("charizard", listOf(OwnedBuild("c", slot = TeamSlot("charizard"))), 1),
            OwnedEntry("incineroar", addedAt = 2),
            OwnedEntry("gonefromdata", addedAt = 3),
        )
        val teams = listOf(Team("t", "T", listOf(TeamSlot("incineroar"), TeamSlot("garchomp"), TeamSlot("garchomp"), TeamSlot("pelipper"))))
        val p = collectionProgress(data, entries, teams, roster)
        assertEquals(2, p.owned)
        assertEquals(roster.size, p.total)
        assertEquals(1, p.builds)
        assertEquals(1, p.notInData)
        assertEquals(listOf("charizardmegax", "charizardmegay"), p.megas.map { it.mega.id })
        assertEquals("Charizard: Mega Charizard X with Charizardite X", p.megas.first().text)
        assertEquals(listOf("garchomp", "pelipper"), p.notMarked.map { it.id })
        val fire = p.byType.first { it.type == "Fire" }
        assertEquals(2, fire.owned)
        assertEquals(roster.count { "Fire" in it.types }, fire.total)
        assertEquals(18, p.byType.size)
    }
}
