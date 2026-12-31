package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.pro.prep.MetaSetup
import app.pokihelp.core.domain.pro.prep.MetaSpeed
import app.pokihelp.core.domain.pro.prep.SpreadRole
import app.pokihelp.core.domain.pro.prep.optimizeVsMeta
import app.pokihelp.feature.teams.memberSide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Sets real players win with are not complained about (owner 2026-12-31: a Choice Scarf Final Gambit Staraptor at full HP and Speed was
 * told that 15 Speed points serve nothing).
 */
class ProvenSetsTest {
    private val brain = MetaBrainFixture.brain
    private val staraptor = TeamSlot(
        "staraptor", ability = "intimidate", item = "choicescarf", nature = Nature.JOLLY, sp = Stats(32, 2, 0, 0, 0, 32),
        moves = listOf("closecombat", "bravebird", "finalgambit", "uturn"),
    )

    /** As on the live ladder, which never says which nature and points go together: no row has a spread. */
    private val live = DefaultTeamBrain(brain.context.copy(usageFor = { id -> brain.context.usageFor(id)?.copy(spreads = emptyList(), live = true) }), brain.duels)

    private fun kinds(b: DefaultTeamBrain, s: TeamSlot) = setCheck(b, listOf(s), 0).map { it.kind }

    @Test fun finalGambitSpeedIsNeverWaste() {
        assertFalse(SetFlagKind.SPEED_SP in kinds(live, staraptor))
        assertFalse(SetFlagKind.SPEED_SP in kinds(live, staraptor.copy(sp = Stats(32, 9, 0, 0, 0, 25))))
        assertFalse(SetFlagKind.SPEED_SP in kinds(brain, staraptor))
    }

    @Test fun aFastAttackersFullSpeedIsNeverWaste() =
        assertFalse(SetFlagKind.SPEED_SP in kinds(live, TeamSlot("regieleki", ability = "transistor", item = "magnet", nature = Nature.TIMID, sp = Stats(2, 0, 0, 32, 0, 32), moves = listOf("thunderbolt", "voltswitch", "electroweb", "protect"))))

    @Test fun aFastAttackerIsNeverToldToDropAllItsSpeed() {
        for (t in teams) for (f in teamSetCheck(brain, t)) {
            val m = brain.member(t[f.slot])!!
            if (f.kind == SetFlagKind.SPEED_SP && !m.support && !m.slow) assertTrue("${m.name}: ${f.text}", f.fix!!.sp.spe > 0)
        }
    }

    @Test fun trickBelongsOnAChoiceItemAndProtectDoesNot() {
        val gholdengo = TeamSlot("gholdengo", ability = "goodasgold", item = "choicespecs", nature = Nature.MODEST, sp = Stats(32, 0, 0, 32, 0, 2), moves = listOf("makeitrain", "shadowball", "thunderbolt", "trick"))
        assertFalse(SetFlagKind.ITEM_CLASH in kinds(brain, gholdengo))
        assertTrue(SetFlagKind.ITEM_CLASH in kinds(brain, gholdengo.copy(moves = listOf("makeitrain", "shadowball", "thunderbolt", "protect"))))
    }

    /** Every fix for a rare move does that move's job: Dragon Darts is no answer to a Choice Specs Dragapult's Thunderbolt. */
    @Test fun aFixSuitsTheSet() {
        var seen = 0
        for (team in teams) for (f in teamSetCheck(brain, team)) {
            if (f.kind != SetFlagKind.RARE_MOVE) continue
            val fix = f.fix ?: continue
            val was = team[f.slot]
            val place = was.moves.indices.first { was.moves[it] != fix.moves[it] }
            val old = data.movesById.getValue(was.moves[place]!!)
            val new = data.movesById.getValue(fix.moves[place]!!)
            assertEquals("${was.speciesId}: ${f.fixText}", old.category, new.category)
            seen++
        }
        println("RARE FIXES $seen")
    }

    /** The guard: the teams that win events are seldom complained about, and a complaint always comes with something better. */
    @Test fun winningTeamsPassTheSetCheck() {
        val shown = teams.flatMap { t -> soundFlags(brain, t, teamSetCheck(brain, t)).map { t[it.first.slot].speciesId + " " + it } }
        println("GUARD ${teams.size} teams, ${shown.size} shown")
        shown.forEach { println("  $it") }
        assertTrue("${shown.size} complaints about ${teams.size} winning teams: $shown", shown.size * 5 <= teams.size)
        for (t in teams) for ((f, gain) in soundFlags(brain, t, teamSetCheck(brain, t))) {
            if (f.kind == SetFlagKind.RARE_MOVE || f.kind == SetFlagKind.SPEED_SP) assertTrue(f.text, f.fix != null && gain!! >= FLAG_GAIN_MIN)
        }
    }

    @Test fun finalGambitIsAGoalThatAsksForHp() {
        val goals = spreadGoals(brain, listOf(staraptor), 0, 50).filter { (it.goal as? SpreadGoal.Ko)?.moveId == FINAL_GAMBIT }
        assertTrue(goals.isNotEmpty())
        val by = goals.associateBy { it.goal.threatId }
        by["talonflame"]?.let { assertEquals(it.now, GoalState.MET, it.state) }
        for (g in goals.filter { it.state == GoalState.NO }) assertNotNull(g.why)
        // From no points at all, a goal in reach is met by HP and by nothing else.
        val bare = staraptor.copy(sp = Stats.ZERO)
        val reach = spreadGoals(brain, listOf(bare), 0, 50).filter { (it.goal as? SpreadGoal.Ko)?.moveId == FINAL_GAMBIT && it.state == GoalState.REACH }
        assertTrue(reach.isNotEmpty())
        val one = makeSpread(brain, listOf(bare), 0, listOf(reach.first().goal))!!
        assertTrue(one.results.single().text, one.results.single().met)
        assertTrue("${one.need}", one.need.hp > 0 && one.need.total == one.need.hp)
        // "Select all" counts it too, in one spread that keeps the rules.
        val many = makeSpread(brain, listOf(bare), 0, reach.map { it.goal } + SpreadGoal.Outspeed(brain.threats.first().id, SpeedMode.PLAIN))!!
        assertTrue(many.sp.total <= data.rules.maxSpTotal)
        assertTrue(many.results.filter { it.goal is SpreadGoal.Ko }.all { it.met })
    }

    /** The one-tap styles never take the HP and Speed a Final Gambit set runs on. */
    @Test fun stylesKeepWhatFinalGambitRunsOn() {
        val foes = threatSets(MetaBrainFixture.usageFile.doubles!!, data, 20)
        val me = memberSide(data, staraptor, data.speciesById.getValue("staraptor"))
        val found = optimizeVsMeta(data, MetaSetup(me, staraptor.moves.filterNotNull(), MetaSpeed.PLAIN), foes)!!
        val speed = memberFacts(data, staraptor)!!.speed
        for ((role, p) in found.plans) {
            println("STYLE $role ${p.nature} ${p.sp} ${p.item}")
            assertEquals("$role ${p.sp}", 32, p.sp.hp)
            val now = memberFacts(data, staraptor.copy(nature = p.nature, sp = p.sp, item = p.item))!!.speed
            if (p.item == staraptor.item) assertTrue("$role: $now < $speed", now >= speed)
        }
        assertTrue(SpreadRole.OFFENSE in found.plans)
    }

    /** "Tune it for your team" once traded Final Gambit and its HP for Double-Edge and +0.4 points (seen on the emulator, 2026-12-31). */
    @Test fun tuningKeepsTheFinalGambitSet() {
        val team = listOf(
            staraptor,
            TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", "dragonclaw", "rockslide", "protect")),
            TeamSlot("rillaboom", "grassysurge", "assaultvest", Nature.ADAMANT, Stats(32, 32, 0, 0, 0, 2), listOf("fakeout", "woodhammer", "grassyglide", "uturn")),
            TeamSlot("sneasler", "unburden", "focussash", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("closecombat", "direclaw", "fakeout", "protect")),
            TeamSlot("basculegion", "adaptability", "mysticwater", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), listOf("wavecrash", "lastrespects", "aquajet", "protect")),
            TeamSlot("whimsicott", "prankster", "sitrusberry", Nature.TIMID, Stats(32, 0, 0, 0, 2, 32), listOf("tailwind", "moonblast", "encore", "protect")),
        )
        val speed = brain.member(staraptor)!!.speed
        val sets = listOfNotNull(fitTeam(brain, team, 0)?.slot, wholeFit(brain, team, only = setOf(0))?.slots?.get(0))
        assertTrue(sets.isNotEmpty())
        for (s in sets) {
            println("TUNED $s")
            assertTrue("$s", FINAL_GAMBIT in s.moves)
            assertEquals(32, s.sp.hp)
            assertTrue(brain.member(s)!!.speed >= speed)
        }
    }

    private val teams by lazy {
        MetaBrainFixture.tournaments.tournaments.flatMap { t -> t.teams.map { it.slots } }.filter { t -> t.count { it.speciesId in data.speciesById } == 6 }
    }
}
