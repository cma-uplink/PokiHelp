package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.anchorBrief
import app.pokihelp.core.domain.brain.loses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The list a Pokémon is chosen from, and the short look at who beats it. */
class SpeciesChoiceTest {
    private val brain by lazy { MetaBrainFixture.brain }

    @Test fun theBriefNamesFoesThatWinTheDuel() {
        for (id in listOf("kingambit", "garchomp", "cameruptmega")) {
            val brief = anchorBrief(brain, id)!!
            val m = brain.member(brief.slot)!!
            assertTrue(id, brief.beatenBy.size <= 3)
            brief.beatenBy.forEach { t ->
                val k = brain.threats.indexOfFirst { it.slot == t.foe.slot }
                assertTrue("${t.foe.name} beats $id", loses(m.cells[k]) || loses(m.cellsTr[k]))
            }
            assertTrue(id, brief.needs.isNotEmpty() && brief.needs.all { it.why.isNotBlank() })
        }
        assertNull(anchorBrief(brain, "gonemon"))
        val sweep = anchorBrief(brain, "kingambit", AnchorRole.SWEEP)!!
        assertTrue("the role's own set", "swordsdance" in sweep.slot.moves)
    }

    @Test fun theListPutsTheUsedOnesFirstAndLiveRanksShowNoShare() {
        val usage = app.pokihelp.boards.TeamFixtures.usage
        val rows = choiceRows(brain.data, BestUsage(usage.doubles, usage.label))
        val ranked = rows.takeWhile { it.rank != null }
        assertTrue(ranked.size > 20)
        assertEquals(ranked.map { it.rank!! }.sorted(), ranked.map { it.rank!! })
        assertTrue(ranked.all { it.share != null })
        assertTrue(rows.drop(ranked.size).all { it.rank == null && it.share == null })
        assertEquals("nobody twice", rows.size, rows.distinctBy { it.species.id }.size)
        assertTrue("live data only ranks", choiceRows(brain.data, BestUsage(usage.doubles, "live", updated = "now")).all { it.share == null })
        assertEquals(listOf("garchomp"), filterChoices(rows, "garchomp", emptySet()).filter { !it.species.isMega }.map { it.species.id })
        assertTrue(filterChoices(rows, "", setOf("Water", "Ghost")).let { r -> r.isNotEmpty() && r.all { it.species.types.containsAll(listOf("Water", "Ghost")) } })
    }
}
