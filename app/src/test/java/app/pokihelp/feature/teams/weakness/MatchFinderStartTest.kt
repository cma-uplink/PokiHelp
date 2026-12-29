package app.pokihelp.feature.teams.weakness

import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.TopThreats
import app.pokihelp.ui.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchFinderStartTest {
    private val data = RealData.data
    private fun species(id: String) = data.speciesById.getValue(id)
    private fun move(id: String) = data.movesById.getValue(id)

    @Test fun noMovesGivesTheTypingAlone() {
        assertEquals(listOf("Ground", "Dragon"), attackTypesFor(species("garchomp"), emptyList()))
    }

    @Test fun movesAddTheirTypesAfterTheTyping() {
        val types = attackTypesFor(species("garchomp"), listOf(move("earthquake"), move("rockslide"), move("ironhead")))
        assertEquals(listOf("Rock", "Ground", "Steel", "Dragon").sortedBy { app.pokihelp.core.domain.ALL_TYPES.indexOf(it) }, types)
    }

    @Test fun duplicateTypesAppearOnce() {
        val types = attackTypesFor(species("garchomp"), listOf(move("earthquake"), move("dragonclaw"), move("earthpower")))
        assertEquals(listOf("Ground", "Dragon"), types)
    }

    @Test fun statusMovesAreIgnoredAndDoNotUseUpAFourthSlot() {
        val taunt = move("taunt")
        assertEquals("Status", taunt.category)
        assertEquals(listOf("Ground", "Dragon"), attackTypesFor(species("garchomp"), listOf(taunt, move("earthquake"))))
        // Four damaging moves count even after a status one; a fifth is left out.
        val many = listOf(taunt, move("earthquake"), move("rockslide"), move("ironhead"), move("dragonclaw"), move("crunch"))
        val types = attackTypesFor(species("garchomp"), many)
        assertFalse("Dark" in types)
    }

    @Test fun neverMoreThanTheSentenceTakes() {
        val types = attackTypesFor(species("garchomp"), listOf(move("rockslide"), move("ironhead"), move("crunch"), move("flamethrower")))
        assertEquals(FINDER_MAX_TYPES, types.size)
        assertTrue("Dragon" in types && "Ground" in types) // the typing keeps its room
    }

    @Test fun ownedIsTheUnionOnce() {
        assertEquals(setOf("garchomp", "incineroar", "rotomwash"), ownedIds(listOf("garchomp", "incineroar"), setOf("incineroar", "rotomwash")))
        assertEquals(emptySet<String>(), ownedIds(emptyList(), emptySet()))
    }

    @Test fun teamMembersCountAsTheirBaseSpecies() {
        val team = Team("t1", "A", slots = listOf(TeamSlot(speciesId = "garchomp"), TeamSlot(), TeamSlot(speciesId = "nosuchmon")))
        assertEquals(setOf("garchomp"), teamMemberKeys(data, listOf(team, team)))
    }

    @Test fun suggestionsFallBackToSmogonNamedAsSuch() {
        val ids = listOf("a", "b", "c", "d", "e", "f", "g", "h")
        val smogon = finderSuggestions(TopThreats(ids, MetaFixtures.format(), "Smogon", null))
        assertEquals(ids.take(6), smogon.ids)
        assertFalse(smogon.live)
        assertTrue(smogon.source, smogon.source.startsWith("Smogon"))
    }

    @Test fun liveSuggestionsCarryTheCreditAndDate() {
        val live = finderSuggestions(TopThreats(listOf("garchomp", "incineroar"), MetaFixtures.format(), "x", "2026-12-22"))
        assertTrue(live.live)
        assertEquals("Battle data provided by Pokémon Champions Battle Data · updated 22 Dec 2026", live.source)
        assertEquals("", finderSuggestions(TopThreats(emptyList(), null, null)).source)
    }

    @Test fun noOwnedRowsLeaveTheListWhole() {
        val rows = findByMatchup(data, app.pokihelp.feature.calc.calcRoster(data), listOf("Ground"), FinderMode.IMMUNE, true, emptySet(), true)
        assertTrue(rows.isNotEmpty())
        assertTrue(rows.none { it.owned })
        assertEquals(findByMatchup(data, app.pokihelp.feature.calc.calcRoster(data), listOf("Ground"), FinderMode.IMMUNE, true, emptySet(), false), rows)
    }

    @Test fun ownedRowsLeadWhenOwnedFirst() {
        val owned = setOf("rotomwash")
        val rows = findByMatchup(data, app.pokihelp.feature.calc.calcRoster(data), listOf("Ground"), FinderMode.IMMUNE, true, owned, true)
        assertEquals("rotomwash", rows.first().species.id)
        assertTrue(rows.first().owned && rows.drop(1).none { it.owned })
        val off = findByMatchup(data, app.pokihelp.feature.calc.calcRoster(data), listOf("Ground"), FinderMode.IMMUNE, true, owned, false)
        assertEquals(rows.size, off.size)
        assertFalse(off.first().owned)
    }

    @Test fun theDexEntryOpensTheTypeSentence() {
        val route = Routes.matchFinder(emptyList(), advanced = true)
        assertEquals("matchfinder?advanced=1", route)
        assertTrue(initialAdvanced(emptyList(), "1"))
        assertTrue(initialChoice(emptyList(), null, null, "1").advanced)
        // The hub entry is Pokémon-first; types sent by a team open the sentence too.
        assertFalse(initialAdvanced(emptyList(), null))
        assertFalse(initialChoice(emptyList(), null, null).advanced)
        assertTrue(initialAdvanced(listOf("Ground"), null))
    }
}
