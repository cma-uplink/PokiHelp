package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.ThreatLevel
import org.junit.Assert.assertEquals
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
}
