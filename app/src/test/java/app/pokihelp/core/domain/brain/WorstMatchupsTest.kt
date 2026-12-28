package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Results spec R1: the top foes, worst first, read as the Meta threats part reads them. */
class WorstMatchupsTest {
    private val brain get() = MetaBrainFixture.brain
    private val teams = listOf(
        MetaBrainFixture.usualTeam("arcanine", "garchomp", "incineroar", "farigiraf", "archaludon", "kingambit"),
        MetaBrainFixture.usualTeam("clawitzer", "grimmsnarl", "heatran", "primarina", "whimsicott", "sneasler"),
        MetaBrainFixture.usualTeam("garchomp", "incineroar", "milotic"),
    )

    /** The points the Meta threats part takes per foe id. */
    private fun lost(slots: List<TeamSlot>): Map<String, Double> = brain.estimate(slots).parts.first { it.part == Part.THREATS }.reasons
        .filter { it.key.startsWith("threat:") }.associate { it.key.split(':')[1] to -it.points }

    @Test
    fun theFirstFoeCostsTheThreatsPartMost() = teams.forEach { team ->
        val worst = worstMatchups(brain, team)
        val lost = lost(team)
        val max = brain.scorer.max(Part.THREATS)
        assertEquals(lost.values.max(), lost.getValue(worst.first().foe.id), 1e-9)
        worst.forEach { assertEquals(it.foe.id, lost.getValue(it.foe.id), it.trouble * max, 1e-9) }
    }

    @Test
    fun everyFoeOnceWorstFirstTiesByRank() = teams.forEach { team ->
        val worst = worstMatchups(brain, team)
        assertEquals((1..brain.threats.size).toList(), worst.map { it.rank }.sorted())
        worst.zipWithNext { a, b -> assertTrue(a.trouble > b.trouble || a.trouble == b.trouble && a.rank < b.rank) }
        worst.forEach { m ->
            assertTrue(m.trouble >= 0.0)
            assertTrue(m.beatenBy.none { it in m.losesTo })
        }
    }

    @Test
    fun emptySlotsAndAnEmptyTeamAreFine() {
        assertEquals(emptyList<FoeMatchup>(), worstMatchups(brain, emptyList()))
        assertEquals(emptyList<FoeMatchup>(), worstMatchups(brain, List(TEAM_SIZE) { TeamSlot() }))
        val three = teams[2]
        assertEquals(worstMatchups(brain, three), worstMatchups(brain, listOf(TeamSlot()) + three + TeamSlot()))
    }
}
