package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plan B (pair judge 2026-12-28): what is left of a team's leads when its speed setter is Taunted. */
class PlanBTest {
    private val brain = MetaBrainFixture.brain
    private val play = PairPlay(brain.data, brain.metaProof, brain.metaTeamRefs, cache, brain.duels)
    private val teams = brain.context.metaTeams.map { brain.membersOf(it.slots) }
    private fun usual(vararg ids: String) = brain.membersOf(MetaBrainFixture.usualTeam(*ids))
    private val farigirafTeam = teams.first { t -> t.any { it.id == "farigiraf" } }

    @Test fun noSetterNoPlanB() {
        val before = cache.plays
        assertNull(planB(play, teams.first { planSetter(it) == null }))
        assertEquals("costs nothing", before, cache.plays)
    }

    /** Both counts and the drop, worked out here from the model's own plays. */
    @Test fun lineNamesTheSetterAndTheExactCounts() {
        val battle = cache.battle(brain.data)
        var seen = 0
        for (team in teams) {
            val r = planB(play, team) ?: continue
            seen++
            var ahead = 0
            var taunted = 0
            val drops = ArrayList<Double>()
            for (m in play.read(team).matches) {
                val foes = play.likelyLeads(play.membersOf(m.team))
                val lead = m.lead
                fun mean(stop: PlanStop) = foes.sumOf { battle.play(lead, it, stop).value } / foes.size
                val plain = mean(PlanStop.NONE)
                // [PairBattle.play] itself leaves out a Taunt that doesn't land.
                val stopped = if (planSetter(lead)?.slot == r.setter.slot) mean(PlanStop.SETTER_TAUNTED).also { drops += plain - it } else plain
                if (plain > 0.5 + 1e-9) ahead++
                if (stopped > 0.5 + 1e-9) taunted++
            }
            assertEquals(ahead, r.ahead)
            assertEquals(taunted, r.aheadTaunted)
            assertEquals(drops.size, r.led)
            assertEquals(drops.average(), r.before - r.after, 1e-9)
            assertEquals(brain.metaTeamRefs.size, r.teams)
            val name = r.setter.name
            assertEquals(
                if (ahead == taunted) "If $name is Taunted, your best lead is still ahead against $ahead of 12 top teams"
                else "If $name is Taunted, your best lead is ahead against $taunted of 12 top teams, not $ahead", r.line,
            )
        }
        assertTrue("$seen", seen >= 2)
    }

    @Test fun aSetterTauntCantStopHasNoLine() {
        val r = planB(play, farigirafTeam)
        assertNotNull(r)
        fun with(change: (Member) -> Member) = planB(play, farigirafTeam.map { if (it.slot == r!!.setter.slot) change(it) else it })
        assertNull("Mental Herb", with { brain.member(it.slot.copy(item = MENTAL_HERB))!! })
        // Hatterene sets Trick Room in its place: Magic Bounce sends the Taunt back, Healer does not.
        fun hatterene(ability: String) = brain.member(mon("hatterene", "trickroom", "dazzlinggleam", "psychic", "protect", nature = Nature.QUIET, sp = Stats(32, 0, 2, 32, 0, 0), ability = ability, item = "sitrusberry"))!!
        assertNull("Magic Bounce", with { hatterene("magicbounce") })
        assertNotNull("the same without it", with { hatterene("healer") })
    }

    @Test fun secondSetterSoftensTheDrop() {
        // The same lead with and without Trick Room on the partner.
        val farigiraf = usual("farigiraf").single()
        val second = brain.member(mon("hatterene", "trickroom", "dazzlinggleam", "psychic", "protect", nature = Nature.QUIET, sp = Stats(32, 0, 2, 32, 0, 0), ability = "healer", item = "sitrusberry"))!!
        val plain = brain.member(second.slot.copy(moves = listOf("mysticalfire", "dazzlinggleam", "psychic", "protect")))!!
        fun drop(partner: Member): Double = brain.metaTeamRefs.sumOf { ref ->
            val lead = listOf(farigiraf, partner)
            play.outcome(lead, play.membersOf(ref)) { PlanStop.NONE }.value - play.outcome(lead, play.membersOf(ref)) { PlanStop.SETTER_TAUNTED }.value
        } / brain.metaTeamRefs.size
        assertTrue("${drop(second)} vs ${drop(plain)}", drop(second) < drop(plain))
    }

    @Test fun costIsCapped() {
        val setter = usual("farigiraf").single()
        fun cost(drop: Double, led: Int) = PlanBResult(setter, 0.9, 0.9 - drop, led, 12, 0, 12).cost
        assertEquals(0.0, cost(-0.1, 12), 1e-9)
        assertEquals(PLAN_B_MAX_COST / 2, cost(PLAN_B_FULL_DROP / 2, 12), 1e-9)
        assertEquals(PLAN_B_MAX_COST, cost(0.9, 12), 1e-9)
        assertEquals(PLAN_B_MAX_COST / 2, cost(0.9, 6), 1e-9)
        assertEquals(3.0, PLAN_B_MAX_COST, 0.0)
    }

    @Test fun aLeadAheadAgainstNoneSaysSo() {
        fun line(ahead: Int) = PlanBResult(usual("farigiraf").single(), 0.4, 0.2, 5, ahead, 0, 12).line
        assertEquals("If Farigiraf is Taunted, your best lead is ahead against none of 12 top teams, not 3", line(3))
        assertEquals("If Farigiraf is Taunted, your best lead is ahead against none of 12 top teams", line(0))
    }

    @Test fun smallTeamsAndNoTopTeams() {
        val farigiraf = usual("farigiraf")
        planB(play, farigiraf)?.let { assertTrue(it.ahead in 0..it.teams && it.aheadTaunted in 0..it.teams) }
        assertNull(planB(play, emptyList()))
        val singles = BrainFixtures.brain(doubles = false)
        assertNull(planB(PairPlay(singles.data, singles.metaProof, singles.metaTeamRefs), singles.membersOf(BrainFixtures.sun) + farigiraf))
    }

    private companion object {
        /** The plays every test here shares. */
        val cache = PairCache()
    }
}
