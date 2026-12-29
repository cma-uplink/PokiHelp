package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaFixtures.tournament
import app.pokihelp.core.data.meta.MetaFixtures.tournamentFile
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.domain.Nature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wisp idea 12: the Teams tab as one library of tournament teams, with "Has" and "Excludes" filters (UI wave B34; were "With…" and "Without…"). */
class TourLibraryTest {
    private val data = RealData.data

    private fun slot(id: String, ability: String, item: String?, moves: List<String>) =
        TeamSlot(id, ability, item, Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), moves)

    private val sneasler = slot("sneasler", "unburden", "whiteherb", listOf("fakeout", "protect", "closecombat", "direclaw"))
    private val incineroar = slot("incineroar", "intimidate", "sitrusberry", listOf("fakeout", "partingshot", "throatchop", "flareblitz"))
    private val garchomp = slot("garchomp", "roughskin", "garchompite", listOf("earthquake", "dragonclaw", "rockslide", "protect"))
    private val rillaboom = slot("rillaboom", "grassysurge", "assaultvest", listOf("fakeout", "woodhammer", "grassyglide", "highhorsepower"))
    private val unknown = TeamSlot("notapokemon", "pressure", null, Nature.HARDY, Stats.ZERO, listOf("tackle"))

    private val newer = tournament("n", 64, date = "2026-12-14", teams = listOf(
        TourTeam(2, 4, 2, 0, listOf(incineroar, rillaboom)),
        TourTeam(1, 5, 1, 0, listOf(sneasler, incineroar)),
        TourTeam(3, 3, 3, 0, listOf(unknown)), // never shown: the data lacks it
    ))
    private val older = tournament("o", 32, date = "2026-12-02", teams = listOf(TourTeam(1, 6, 0, 1, listOf(garchomp, sneasler))))
    private val library = libraryTeams(listOf(newer, older), data)

    @Test fun rowsSayPlacingAndEventThenRecordAndShortDate() {
        val first = library.first()
        assertEquals("1st · Cup n", libraryTitle(first))
        assertEquals("5–1", recordLine(first.team))
        assertEquals("6–0–1", recordLine(library.last().team))
        assertEquals("14 Dec · 64 players", eventLine(first.tournament))
    }

    @Test fun eventsStayNewestFirstAndTeamsGoByPlacing() {
        assertEquals(listOf("n" to 1, "n" to 2, "o" to 1), library.map { it.tournament.id to it.team.placing })
        assertEquals(listOf(1, 0, 0), library.map { it.index }) // the team's place in the event's own list, for the planner
        assertEquals(1, hiddenLibraryTeams(listOf(newer, older), library))
    }

    @Test fun withKeepsOnlyTeamsThatHaveEveryChosenPokemon() {
        val f = TourFilter().with("sneasler", data)
        assertEquals(listOf("n" to 1, "o" to 1), filterLibrary(library, f, data).map { it.tournament.id to it.team.placing })
        assertEquals(listOf("n" to 1), filterLibrary(library, f.with("incineroar", data), data).map { it.tournament.id to it.team.placing })
    }

    @Test fun withoutDropsTeamsThatHaveAnyChosenPokemon() {
        val f = TourFilter().without("incineroar", data)
        assertEquals(listOf("o" to 1), filterLibrary(library, f, data).map { it.tournament.id to it.team.placing })
    }

    @Test fun aMegaCountsAsItsBaseSpecies() {
        // The picker may hand back the Mega form; teams hold the base species with the stone.
        assertEquals(listOf("o"), filterLibrary(library, TourFilter().with("garchompmega", data), data).map { it.tournament.id })
        assertEquals(TourFilter(with = listOf("garchomp")), TourFilter().with("garchompmega", data))
        assertEquals("floetteeternal", filterKey("floettemega", data))
        assertEquals(2, filterLibrary(library, TourFilter().without("garchompmega", data), data).size)
    }

    @Test fun choosingAPokemonForOneSideTakesItOffTheOther() {
        val f = TourFilter().with("sneasler", data).without("sneasler", data)
        assertEquals(TourFilter(without = listOf("sneasler")), f)
        assertEquals(TourFilter(with = listOf("sneasler")), f.with("sneasler", data))
        assertEquals(TourFilter(), f.removed("sneasler"))
        assertEquals(TourFilter(with = listOf("sneasler")), TourFilter().with("sneasler", data).with("sneasler", data)) // no repeats
    }

    @Test fun chipsSayHowManyAreChosen() {
        assertEquals("Has", filterLabel(WITH_CHIP, 0))
        assertEquals("Has 2", filterLabel(WITH_CHIP, 2))
        assertEquals("Excludes 1", filterLabel(WITHOUT_CHIP, 1))
        assertEquals(listOf("One Pokémon is chosen", "Three Pokémon are chosen"), listOf(chosenText(1), chosenText(3)))
        assertEquals(listOf("1 team", "4 teams"), listOf(teamsText(1), teamsText(4)))
    }

    @Test fun nothingMatchingSaysSoAndOffersToClear() {
        val none = filterLibrary(library, TourFilter().with("sneasler", data).with("rillaboom", data), data)
        assertTrue(none.isEmpty())
        assertEquals("No teams match", NO_TEAMS_MATCH)
        assertEquals("Clear filters", CLEAR_FILTERS)
    }

    @Test fun thePickerOffersTheLibrarysPokemonMostUsedFirst() {
        val choices = libraryChoices(library, data).map { it.id }
        assertEquals(listOf("incineroar", "sneasler"), choices.take(2)) // both on two teams; then by name
        assertEquals(setOf("incineroar", "sneasler", "rillaboom", "garchomp"), choices.toSet())
    }

    /** The list names no Stat Points or natures: the text never passes the app's common spread off as the player's own. */
    @Test fun theShowdownTextLeavesOutWhatTheAppFilledIn() {
        val slots = listOf(slot("garchomp", "roughskin", "lifeorb", listOf("earthquake", "protect")))
        val guessed = tourText(TourTeam(1, 9, 0, 0, slots, spGuessed = true), data)
        assertTrue(guessed, listOf("Garchomp @ Life Orb", "Ability: Rough Skin", "- Earthquake", "- Protect").all { it in guessed })
        assertFalse(guessed, "EVs" in guessed || "Nature" in guessed)
        val listed = tourText(TourTeam(1, 9, 0, 0, slots, spGuessed = false), data)
        assertTrue(listed, "EVs: " in listed && "Adamant Nature" in listed)
    }

    @Test fun thePlannerFindsTheTeamByItsKey() {
        val file = tournamentFile(tournaments = listOf(newer, older))
        val pick = library[1] // Cup n, 2nd, stored at index 0
        val foe = tourFoe(file, foeKey(pick))!!
        assertEquals("2nd · Cup n", foe.name)
        assertEquals(listOf("incineroar", "rillaboom"), foe.slots.map { it.speciesId })
        assertNull(tourFoe(file, "n.9"))
        assertNull(tourFoe(file, "missing.0"))
        assertNull(tourFoe(file, "garbage"))
        assertNull(tourFoe(null, foeKey(pick)))
    }
}
