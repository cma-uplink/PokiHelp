package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.teams.broughtField
import app.pokihelp.feature.teams.memberSide
import app.pokihelp.feature.teams.threatOf
import app.pokihelp.feature.teams.battleSpecies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Item 1 (2026-12-26): the team page's duels and jobs respect Sucker Punch, the Choice lock and the weather war. */
class MechanicsFeaturesTest {
    private val data = RealData.data
    private fun slot(id: String, ability: String, nature: Nature, sp: Stats, vararg moves: String, item: String? = null) =
        TeamSlot(id, ability, item, nature, sp, List(4) { moves.getOrNull(it) })
    private val fast = Stats(2, 32, 0, 0, 0, 32)
    private val bulky = Stats(32, 0, 32, 0, 2, 0)

    @Test fun suckerPunchIsNoAnswerIntoASupportPokemon() {
        val ambit = threatOf(data, slot("kingambit", "defiant", Nature.ADAMANT, fast, "suckerpunch"))!!
        val attacker = threatOf(data, slot("gengar", "cursedbody", Nature.TIMID, fast, "shadowball", "sludgebomb", "protect"))!!
        val support = threatOf(data, slot("indeedeef", "psychicsurge", Nature.RELAXED, bulky, "followme", "helpinghand", "psychic", "protect"))!!
        assertTrue(attacker.attacksEveryTurn)
        assertFalse(support.attacksEveryTurn)
        // Sucker Punch into Gengar counts; into Indeedee (one attack, three support moves) it never does.
        assertEquals("suckerpunch", judge(data, ambit, attacker, Field(doubles = false)).bout.mine?.moveId)
        val vsSupport = judge(data, ambit, support, Field(doubles = false)).bout
        assertNull(vsSupport.mine?.turns)
    }

    @Test fun aChoiceHoldersProtectIsNoCover() {
        val team = listOf(
            slot("garchomp", "roughskin", Nature.JOLLY, fast, "earthquake", "dragonclaw", "rockslide", "protect", item = "choicescarf"),
            slot("incineroar", "intimidate", Nature.CAREFUL, bulky, "flareblitz", "protect", "fakeout", "knockoff"),
            slot("kingambit", "defiant", Nature.ADAMANT, fast, "kowtowcleave", "suckerpunch", "ironhead", "protect"),
        )
        val j = teamJobs(data, team, true).single { it.kind == JobKind.PROTECT }
        assertTrue(j.note!!, j.note!!.contains("Garchomp can't use Protect and attack: a Choice item locks one move"))
        assertFalse(j.who.any { "Garchomp" in it.names })
    }

    @Test fun broughtFieldStillLetsTheSlowerOrMegaSetterWin() {
        fun side(s: TeamSlot) = memberSide(data, s, battleSpecies(data, s)!!)
        val toed = side(slot("politoed", "drizzle", Nature.MODEST, fast, "icywind"))
        val torkoal = side(slot("torkoal", "drought", Nature.QUIET, bulky, "eruption"))
        val zard = side(slot("charizard", "blaze", Nature.TIMID, fast, "heatwave", item = "charizarditey"))
        assertEquals(Weather.SUN, broughtField(data, toed, torkoal, true).weather)
        assertEquals(Weather.SUN, broughtField(data, zard, toed, true).weather)
    }
}
