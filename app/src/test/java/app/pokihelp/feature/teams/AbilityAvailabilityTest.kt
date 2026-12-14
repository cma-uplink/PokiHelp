package app.pokihelp.feature.teams

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.dex.filterAbilities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Abilities Champions does not have yet: kept, marked, sorted last and flagged on a team. */
class AbilityAvailabilityTest {
    private val data = RealData.data

    @Test fun theDataMarksGenNineAbilitiesChampionsLacks() {
        assertTrue(data.abilitiesById.getValue("intimidate").champions)
        assertFalse(data.abilitiesById.getValue("tintedlens").champions)
        assertFalse(data.abilitiesById.getValue("protosynthesis").champions)
        // No legal Pokémon has one: the mark only shows on abilities picked by hand.
        val legal = data.species.filter { it.status == "legal" }.flatMap { abilityIds(it) }.toSet()
        assertTrue(legal.none { it in data.notInChampionsAbilities })
    }

    @Test fun theCalcSheetListsTheSpeciesOwnThenTheRestWithTheMissingOnesLast() {
        val own = listOf(data.abilitiesById.getValue("sandveil"), data.abilitiesById.getValue("roughskin"))
        val sections = abilitySections(data.abilities, own)
        assertEquals(listOf("Its abilities", "Other abilities"), sections.map { it.first })
        assertEquals(own, sections[0].second)
        val rest = sections[1].second
        assertEquals(data.abilities.size - 2, rest.size)
        val firstMissing = rest.indexOfFirst { !it.champions }
        assertTrue(firstMissing > 0)
        assertTrue(rest.drop(firstMissing).none { it.champions })
    }

    @Test fun theDexSortsThemLastUntilYouSearch() {
        val all = filterAbilities(data.abilities, "")
        val firstMissing = all.indexOfFirst { !it.champions }
        assertTrue(all.drop(firstMissing).none { it.champions })
        assertEquals("tintedlens", filterAbilities(data.abilities, "tinted lens").first().id)
    }

    @Test fun aTeamWithOneGetsAWarning() {
        val slot = TeamSlot("garchomp", "tintedlens", "lifeorb", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", null, null, null))
        val warnings = validateTeam(Team("t", "T", listOf(slot)), data).map { it.text }
        assertTrue(warnings.toString(), "Garchomp has Tinted Lens, which is not in Champions yet." in warnings)
    }
}
