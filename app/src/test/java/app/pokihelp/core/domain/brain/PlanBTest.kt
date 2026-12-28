package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plan B (pair judge 2026-12-28): what is left when the speed setter is Taunted or KO'd before it moves. */
class PlanBTest {
    private val brain = MetaBrainFixture.brain
    private val scorer = brain.scorer
    private val play = PairPlay(brain.data, brain.metaProof, brain.metaTeamRefs, cache, brain.duels)
    private val teams = brain.context.metaTeams.map { brain.membersOf(it.slots) }
    private fun usual(vararg ids: String) = brain.membersOf(MetaBrainFixture.usualTeam(*ids))
    private val hatterene = brain.member(mon("hatterene", "trickroom", "dazzlinggleam", "psychic", "protect", nature = Nature.QUIET, sp = Stats(32, 0, 2, 32, 0, 0), ability = "healer", item = "sitrusberry"))!!

    @Test fun noSetterNoPlanB() {
        val before = cache.plays
        val team = teams.first { planSetter(it) == null }
        assertNull(planB(play, scorer, team))
        assertEquals("costs nothing", before, cache.plays)
    }

    @Test fun theWorseStopIsReturned() {
        var seen = 0
        for (team in teams) {
            val r = planB(play, scorer, team) ?: continue
            seen++
            assertTrue(planSetter(listOf(r.setter)) != null)
            assertTrue(r.led in 1..r.teams)
            r.tauntAfter?.let { assertTrue("${r.after} vs $it", r.after <= it) }
            assertTrue(r.cost in 0.0..PLAN_B_MAX_COST)
        }
        assertTrue("$seen", seen >= 2)
    }

    /** The count in the line is what the four really does with the plan stopped: read again here from the scorer's cells. */
    @Test fun lineNamesTheSetterAndCount() {
        val team = teams.first { t -> t.any { it.id == "farigiraf" } }
        val r = planB(play, scorer, team)!!
        assertEquals("Farigiraf", r.setter.name)
        val led = play.read(team).matches.filter { m -> m.lead.any { it.id == "farigiraf" } }
        assertEquals(led.size, r.led)
        val four = led.groupBy { it.four.map { m -> m.id } }.maxByOrNull { it.value.size }!!.value.first().four
        fun beats(left: List<Member>) = scorer.scoredThreats.indices.count { k -> left.any { m -> m.cellsOn(left, false, true)[k] >= 1.0 } }
        assertEquals("no second Trick Room here", 1, four.count { Role.TRICK_ROOM in it.roles })
        val rest = four.filter { it.id != "farigiraf" }
        assertEquals(PlanStop.SETTER_KO, r.stop)
        assertEquals("If Farigiraf is KO'd first: the rest of your best four still beat ${beats(rest)} of the top 20", r.line)
        assertEquals(beats(four), stillBeaten(scorer, four, r.setter, PlanStop.SETTER_TAUNTED))
        assertEquals("If Farigiraf is Taunted: your best four still beat 11 of the top 20", planBLine(r.setter, PlanStop.SETTER_TAUNTED, 11, 20))
    }

    @Test fun aSecondSetterKeepsTrickRoomInTheCount() {
        val farigiraf = usual("farigiraf").single()
        val slow = usual("kingambit", "torkoal")
        val four = slow + farigiraf + hatterene
        val left = slow + hatterene
        val expect = scorer.scoredThreats.indices.count { k -> left.any { m -> m.cellsOn(left, true, true)[k] >= 1.0 } }
        assertEquals(expect, stillBeaten(scorer, four, farigiraf, PlanStop.SETTER_KO))
    }

    @Test fun secondSetterSoftensTheDrop() {
        // The same lead with and without Trick Room on the partner, against every likely lead.
        val farigiraf = usual("farigiraf").single()
        val plain = brain.member(hatterene.slot.copy(moves = listOf("mysticalfire", "dazzlinggleam", "psychic", "protect")))!!
        fun drop(partner: Member): Double = brain.metaTeamRefs.sumOf { ref ->
            val foes = play.membersOf(ref)
            val lead = listOf(farigiraf, partner)
            play.outcome(lead, foes) { PlanStop.NONE }.value - play.outcome(lead, foes) { PlanStop.SETTER_KO }.value
        } / brain.metaTeamRefs.size
        assertTrue("${drop(hatterene)} vs ${drop(plain)}", drop(hatterene) < drop(plain))
    }

    @Test fun mentalHerbStopsTaunt() {
        val team = teams.first { t -> t.any { it.id == "whimsicott" } && planB(play, scorer, t)?.tauntAfter != null }
        val at = team.indexOf(planB(play, scorer, team)!!.setter)
        val herb = team.mapIndexed { i, m -> if (i == at) brain.member(m.slot.copy(item = MENTAL_HERB))!! else m }
        val r = planB(play, scorer, herb)
        assertNotNull("it still leads", r)
        assertNull(r!!.tauntAfter)
        assertEquals(PlanStop.SETTER_KO, r.stop)
    }

    @Test fun costIsCapped() {
        val setter = usual("farigiraf").single()
        fun cost(drop: Double, led: Int) = PlanBResult(setter, PlanStop.SETTER_KO, 0.9, 0.9 - drop, 0, 20, led, 12, null).cost
        assertEquals(0.0, cost(0.2, 12), 1e-9)
        assertEquals(PLAN_B_MAX_COST, cost(0.9, 12), 1e-9)
        assertEquals(PLAN_B_MAX_COST / 2, cost(0.9, 6), 1e-9)
        assertEquals(3.0, PLAN_B_MAX_COST, 0.0)
    }

    @Test fun smallTeamsAndNoTopTeams() {
        val farigiraf = usual("farigiraf")
        planB(play, scorer, farigiraf)?.let { assertTrue(it.stillBeats == 0 || it.stop == PlanStop.SETTER_TAUNTED) }
        assertNull(planB(play, scorer, emptyList()))
        val singles = BrainFixtures.brain(doubles = false)
        assertNull(planB(PairPlay(singles.data, singles.metaProof, singles.metaTeamRefs), singles.scorer, singles.membersOf(BrainFixtures.sun) + farigiraf))
    }

    private companion object {
        /** The plays every test here shares. */
        val cache = PairCache()
    }
}
