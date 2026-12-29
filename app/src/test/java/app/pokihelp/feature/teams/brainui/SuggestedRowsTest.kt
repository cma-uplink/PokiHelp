package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.BuildSource
import app.pokihelp.core.domain.brain.Candidate
import app.pokihelp.core.domain.brain.GapFill
import app.pokihelp.core.domain.brain.Suggestion
import org.junit.Assert.assertEquals
import org.junit.Test

class SuggestedRowsTest {
    private val data = BrainFixtures.data
    private fun row(id: String, gain: Double, owned: Boolean = false) = Suggestion(Candidate(TeamSlot(id), owned, BuildSource.PROPOSED), gain, emptyList())
    private fun ids(list: List<Suggestion>) = list.map { it.candidate.speciesId }

    /** Forms with the same types and stats are one Pokémon to a reader: they never take every place. */
    @Test fun formsThatPlayTheSameTakeOnePlace() {
        val forms = data.species.filter { it.baseSpecies == "tatsugiri" && !it.isMega }.map { it.id }
        assertEquals(3, forms.size)
        val fill = GapFill(listOf(row(forms[1], 2.7, owned = true)), listOf(row(forms[0], 2.7), row(forms[2], 2.7), row("incineroar", 1.0), row("garchomp", 0.5), row("pelipper", -0.4)), 1)
        val (all, mine) = suggestedRows(fill, data)
        assertEquals(listOf(forms[1], "incineroar", "garchomp"), ids(all))
        assertEquals(listOf(forms[1]), ids(mine))
    }
}
