package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Team
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.BrainFixtures.sun
import app.pokihelp.feature.teams.weakness.applyFix
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The real engine's fixes go through the screens' own apply code (WeaknessLogic.applyFix) without going stale. */
class EngineScreensTest {
    private val b = BrainFixtures.brain(owned = listOf("rotomwash", "snorlax", "incineroar", "sinistcha").map { OwnedEntry(it) })

    private fun applies(team: Team, fix: Fix) = assertNotNull("$fix", applyFix(data, team, fix))

    @Test fun checklistFixesApplyOnAPartialTeam() {
        val team = Team("t", "t", six(mon("garchomp", "earthquake", "dragonclaw")))
        val fixes = b.checklist(team.slots).flatMap { it.fixes }.filter { it !is Fix.OpenWeakness && it !is Fix.OpenCounters }
        assertTrue(fixes.isNotEmpty())
        fixes.forEach { applies(team, it) }
    }

    @Test fun weaknessFixesApplyOnAFullTeam() {
        val team = Team("t", "t", sun)
        val f = b.weakness(sun, "Ice").fixes
        f.moves.forEach { applies(team, it) }
        f.abilities.forEach { applies(team, it) }
        f.berries.forEach { (slot, item) -> applies(team, Fix.SetItem(slot, item.itemId, item.reasons.first())) }
        f.swaps.forEach { applies(team, Fix.AddPokemon(it.incoming, it.outSlot, it.incoming.reasons.first())) }
        val exposed = b.weakness(sun, "Ice").members.maxBy { it.multiplier }.slot
        f.resisters.forEach { applies(team, Fix.AddPokemon(it, exposed, it.reasons.first())) }
    }
}
