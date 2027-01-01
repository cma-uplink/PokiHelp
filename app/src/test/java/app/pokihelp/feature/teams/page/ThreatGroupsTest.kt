package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.ThreatLevel
import app.pokihelp.feature.teams.prefillBuild
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreatGroupsTest {
    private val data = RealData.data
    private fun row(answers: Int, slot: Int = 0, id: String = "garchomp") =
        ThreatRow("$answers-$slot", data.speciesById.getValue("sneasler"), answers, Duelist(slot, data.speciesById.getValue(id), null, 100, null, 100, Order.FIRST, Matchup.WINS))

    @Test fun groupsRunNoAnswerOneAnswerHandledInGivenOrder() {
        val rows = listOf(row(0, 0), row(1, 1), row(0, 2), row(3, 3), row(1, 4))
        val groups = threatGroups(rows)
        assertEquals(listOf(ThreatLevel.DANGER, ThreatLevel.WATCH, ThreatLevel.HANDLED), groups.map { it.first })
        assertEquals(listOf(2, 2, 1), groups.map { it.second.size })
        assertEquals(listOf(0, 2), groups[0].second.map { it.best.slot })
        assertEquals(listOf(1, 4), groups[1].second.map { it.best.slot })
    }

    @Test fun allHandledIsOneGroupAndNoRowsNone() {
        assertEquals(listOf(ThreatLevel.HANDLED), threatGroups(listOf(row(2), row(5))).map { it.first })
        assertEquals(emptyList<Any>(), threatGroups(emptyList()))
    }

    /** The board lists each group by usage; the rows' own order (the worst first) stays for the engines. */
    @Test fun aGroupRunsByPlace() {
        val rows = listOf(row(0, 0).copy(place = 7), row(0, 1).copy(place = 2))
        assertEquals(listOf(1, 0), threatGroups(rows).single().second.map { it.best.slot })
    }

    /** The line under a foe says who beats it, so the numbers below need no guessing. */
    @Test fun aRowSaysWhoBeatsIt() {
        assertEquals("Only Garchomp beats it", beatenLine(row(1)))
        assertEquals("Garchomp comes closest", beatenLine(row(0)))
        val r = row(3)
        fun duel(id: String) = MemberDuel(r.best.copy(species = data.speciesById.getValue(id)), true)
        assertEquals("Garchomp, Heatran and 1 more beat it", beatenLine(r.copy(duels = listOf("garchomp", "heatran", "sneasler").map(::duel))))
        assertEquals("Garchomp and Heatran beat it", beatenLine(r.copy(answers = 2, duels = listOf("garchomp", "heatran").map(::duel))))
    }

    /** Owner 2027-01-01: Torkoal had "No answer" beside Staraptor's 108%. Final Gambit takes Staraptor out too, and the row says so. */
    @Test fun aTradeIsNamedAsOne() {
        val gambit = TeamSlot("staraptor", item = "choicescarf", ability = "reckless", nature = Nature.JOLLY, sp = Stats(32, 0, 0, 0, 0, 32), moves = listOf("finalgambit"))
        val foe = TeamSlot("torkoal", item = "charcoal", ability = "drought", nature = Nature.QUIET, moves = listOf("eruption"))
        val r = threatsPart(AnalysisInput(data, emptySet(), listOf(gambit), true, null, Foes.Team("Foe", listOf(foe))), AnalysisCache()) {}.rows.single()
        assertEquals(0, r.answers)
        assertEquals("Staraptor can knock it out, but faints too", beatenLine(r))
    }

    /** A share only for Smogon's numbers, a place for live ones, nothing for a team's foes. */
    @Test fun usageIsAShareOnlyWithNumbers() {
        val file = parseUsageFile(File("src/main/assets/meta/usage.json").readText()).doubles!!
        val top = file.pokemon.first()
        val r = row(1).copy(foe = top.id)
        assertTrue(foeUsage(Foes.Top(listOf(top.id), "Smogon", file), r)!!.endsWith("%"))
        assertEquals("#1", foeUsage(Foes.Top(listOf(top.id), "Battle data", file.copy(rankOnly = true)), r))
        assertNull(foeUsage(Foes.Top(listOf(top.id)), r))
        assertNull(foeUsage(Foes.Team("Rival", emptyList()), r))
    }

    /** Every filled slot has a duel; those that beat the foe come first and are the row's answers. */
    @Test fun theOpenRowHoldsTheWholeTeam() {
        val file = parseUsageFile(File("src/main/assets/meta/usage.json").readText()).doubles!!
        val team = file.pokemon.take(6).map { prefillBuild(data, it.id, file)!!.first }
        val part = threatsPart(AnalysisInput(data, emptySet(), team, true, null, Foes.Top(file.pokemon.take(8).map { it.id }, "Smogon", file)), AnalysisCache()) {}
        for (r in part.rows) {
            assertEquals(r.foe, 6, r.duels.size)
            assertEquals(r.foe, r.answers, r.duels.count { it.beats == true })
            assertEquals(r.foe, r.duels.sortedByDescending { it.beats == true }.map { it.duel.slot }, r.duels.map { it.duel.slot })
            r.setCount?.let { c -> assertTrue(r.foe, c.beaten in 0..c.of && c.of > 1); assertEquals("Beats ${c.beaten} of ${c.of} common sets", setCountText(c)) }
        }
    }
}
