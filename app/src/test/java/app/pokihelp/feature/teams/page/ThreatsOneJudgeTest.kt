package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.fixFor
import app.pokihelp.core.domain.brain.worstMatchups
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Threats tab and the brain are one judge: they agree on every top foe, and a fix moves its foe up on the tab. */
class ThreatsOneJudgeTest {
    private val brain = MetaBrainFixture.brain
    private val foes = Foes.Top(brain.threats.map { it.form.id }, "Smogon", MetaBrainFixture.usageFile.doubles!!)
    private val teams = listOf(OptimizeFixtures.ownerTeam) +
        listOf(0, 4, 9).map { n -> brain.context.metaTeams.filter { t -> t.slots.count { it.speciesId != null } == TEAM_SIZE }[n].slots }

    private fun part(slots: List<TeamSlot>, foes: Foes = this.foes) = threatsPart(AnalysisInput(brain.data, emptySet(), slots, true, brain, foes)) {}

    private fun agree(slots: List<TeamSlot>): Map<String, ThreatRow> {
        val rows = part(slots).rows
        val worst = worstMatchups(brain, slots)
        assertEquals(worst.map { it.foe.form.id }.sorted(), rows.map { it.species.id }.sorted())
        rows.forEach { r ->
            val m = worst.first { it.foe.form.id == r.species.id }
            assertEquals(r.species.id, m.beatenBy.size, r.answers)
            assertEquals(r.species.id, m.trouble, r.trouble, 1e-9)
            if (r.answers > 0) assertTrue("${r.species.id}: the row shows a member that beats it", m.beatenBy.any { it.slot == slots[r.best.slot] })
        }
        rows.groupBy { it.level }.values.forEach { g -> assertEquals(g.sortedByDescending { it.trouble }.map { it.trouble }, g.map { it.trouble }) }
        return rows.associateBy { it.species.id }
    }

    @Test fun everyFixMovesItsFoeUpAGroup() {
        var fixes = 0
        for (team in teams) {
            val before = agree(team)
            for (m in worstMatchups(brain, team).filter { it.beatenBy.size < 2 }) {
                val f = fixFor(brain, team, m) ?: continue
                fixes++
                val id = m.foe.form.id
                val after = agree(applyChanges(team, listOf(f.change))).getValue(id)
                assertTrue("${f.line} against $id: ${before.getValue(id).level} to ${after.level}", after.level > before.getValue(id).level)
            }
        }
        assertTrue("$fixes fixes", fixes > 0)
    }

    @Test fun aChangedFoeKeepsTheTabsOwnDuel() {
        val team = teams[0]
        val foe = foeThreats(brain.data, foes).first()
        val edits = foes.withEdits(mapOf(foe.key to foe.slot.copy(item = "softsand")))
        val own = threatsPart(AnalysisInput(brain.data, emptySet(), team, true, null, edits)) {}.rows.first { it.foe == foe.key }
        val row = part(team, edits).rows.first { it.foe == foe.key }
        assertEquals(own.answers, row.answers)
        assertEquals(own.trouble, row.trouble, 1e-9)
    }
}
