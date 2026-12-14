package app.pokihelp.feature.teams

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.speed.Order
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TeamCountersTest {
    private val data = RealData.data
    private fun species(id: String) = data.speciesById.getValue(id)

    @Test fun threatBuildFollowsTheBetterAttackingStat() {
        val chomp = threatSide(data, species("garchomp")) // Atk 130 > SpA 80
        assertEquals(Nature.ADAMANT, chomp.nature)
        assertEquals(Stats(2, 32, 0, 0, 0, 32), chomp.sp)
        assertNull(chomp.item)
        val zam = threatSide(data, species("alakazam")) // SpA 135 > Atk 50
        assertEquals(Nature.MODEST, zam.nature)
        assertEquals(Stats(2, 0, 0, 32, 0, 32), zam.sp)
    }

    @Test fun matchupRules() {
        assertEquals(Matchup.WINS, matchupOf(1, 2, Order.LAST)) // fewer uses
        assertEquals(Matchup.WINS, matchupOf(2, null, Order.LAST)) // the threat can't KO it
        assertEquals(Matchup.WINS, matchupOf(1, 1, Order.FIRST))
        assertEquals(Matchup.SPEED_TIE, matchupOf(1, 1, Order.TIE))
        assertEquals(Matchup.LOSES, matchupOf(1, 1, Order.LAST))
        assertEquals(Matchup.LOSES, matchupOf(3, 2, Order.FIRST))
        assertEquals(Matchup.LOSES, matchupOf(null, 5, Order.FIRST)) // nothing that KOs
    }

    @Test fun weavileBeatsGarchompAndSnorlaxCannotHitIt() {
        val rows = findCounters(data, teamOf(snorlaxSlot, weavileSlot).slots, species("garchomp"), doubles = true)
        assertEquals(listOf("weavile", "snorlax"), rows.map { it.species.id }) // wins first
        val w = rows[0]
        assertEquals("tripleaxel", w.dealt!!.move.id) // the highest max damage of its moves
        assertEquals(1, w.dealt.uses)
        assertEquals(194, w.speed)
        assertEquals(154, w.threatSpeed) // Adamant 32 Spe Garchomp
        assertEquals(Order.FIRST, w.order)
        assertEquals(Matchup.WINS, w.matchup)
        val s = rows[1]
        assertNull(s.dealt) // Protect only
        assertNotNull(s.taken)
        assertEquals(Matchup.LOSES, s.matchup)
    }

    @Test fun emptySlotsAndAnEmptyTeamGiveNoRows() {
        assertEquals(emptyList<CounterRow>(), findCounters(data, teamOf().slots, species("garchomp"), doubles = false))
    }
}
