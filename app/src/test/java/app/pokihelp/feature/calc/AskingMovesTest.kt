package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.ASKING_MOVES
import app.pokihelp.core.domain.damage.DOUBLED_MOVES
import app.pokihelp.core.domain.damage.Field
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The moves Calc asks something for: hits given back, Beat Up's helpers, Stockpiles, and the ones that double. Rules: Showdown data/moves.ts. */
class AskingMovesTest {
    private val data = RealData.data
    private fun side(id: String, move: String?, sp: Stats = Stats.ZERO, item: String? = null, ability: String? = null) =
        Side(id, Nature.SERIOUS, sp, item, move, ability = ability ?: defaultAbility(data.speciesById.getValue(id)))
    private fun inputs(a: Side, d: Side, field: Field = Field()) = CalcInputs(a, d, field)
    private fun power(i: CalcInputs) = damageOf(data, i).effects.firstOrNull { it.id == i.attacker.moveId }?.note

    @Test fun counterGivesBackTwiceThePhysicalHit() {
        val i = inputs(side("machamp", "counter", Stats(32, 0, 32, 0, 0, 0)), side("incineroar", "darkestlariat"))
        val back = damageOf(data, i.copy(attacker = i.defender, defender = i.attacker))
        assertTrue(back.max < back.defenderHp)
        assertEquals(back.rolls.map { it * 2 }, damageOf(data, i).rolls)
        assertTrue(buildState(i, data).moveNote!!.startsWith("Gives back Darkest Lariat: ${back.min}\u2013${back.max} HP, times 2."))
    }

    @Test fun counterNeedsAPhysicalHitAndMirrorCoatASpecialOne() {
        val physical = inputs(side("machamp", "counter"), side("incineroar", "darkestlariat"))
        assertEquals(0.0, damageOf(data, physical.copy(defender = side("charizard", "heatwave"))).effectiveness, 0.0)
        assertTrue("only gives back physical hits" in buildState(physical.copy(defender = side("charizard", "heatwave")), data).moveNote!!)
        val coat = physical.copy(attacker = side("milotic", "mirrorcoat", Stats(32, 0, 0, 0, 32, 0)))
        assertEquals(0.0, damageOf(data, coat).effectiveness, 0.0)
        assertTrue(damageOf(data, coat.copy(defender = side("charizard", "heatwave"))).max > 0)
    }

    @Test fun theTypeStillStopsAReturnedHit() {
        val i = inputs(side("machamp", "counter", Stats(32, 0, 32, 0, 0, 0)), side("gengar", "shadowball"))
        assertEquals("a Ghost can't be hit by Counter", 0.0, damageOf(data, i).effectiveness, 0.0)
        assertTrue(buildState(i, data).immune)
    }

    @Test fun aHitItDoesNotLiveGivesNothingBack() {
        val i = inputs(side("machamp", "counter").copy(hpPercent = 1), side("incineroar", "darkestlariat"))
        assertEquals(0.0, damageOf(data, i).effectiveness, 0.0)
        assertTrue("doesn't live" in buildState(i, data).moveNote!!)
        // A Focus Sash leaves 1 HP: the hit took all the others.
        val frail = side("machamp", "counter", item = "focussash")
        val sash = inputs(frail, side("garchomp", "earthquake", Stats(0, 32, 0, 0, 0, 0), item = "choiceband").copy(boost = 0, stages = mapOf(app.pokihelp.core.domain.Stat.ATK to 6)))
        val r = damageOf(data, sash)
        val hp = r.defenderHp.let { statsOf(data, frail, data.speciesById.getValue("machamp")).hp }
        assertEquals(List(16) { (hp - 1) * 2 }, r.rolls)
        assertEquals("it holds on once", 1, r.uses)
    }

    @Test fun metalBurstGivesBackHalfMoreAndHasToMoveSecond() {
        val slow = inputs(side("aggron", "metalburst", Stats(32, 0, 32, 0, 0, 0)), side("garchomp", "dragonclaw"))
        val back = damageOf(data, slow.copy(attacker = slow.defender, defender = slow.attacker))
        assertEquals(back.rolls.map { (it * 1.5).toInt() }, damageOf(data, slow).rolls)
        assertEquals(0.0, damageOf(data, slow.copy(trickRoom = true)).effectiveness, 0.0)
        assertTrue("moves first" in buildState(slow.copy(trickRoom = true), data).moveNote!!)
    }

    @Test fun theFoesScreensDoNotSoftenItsOwnHit() {
        val i = inputs(side("machamp", "counter", Stats(32, 0, 32, 0, 0, 0)), side("incineroar", "darkestlariat"))
        assertEquals(damageOf(data, i).rolls, damageOf(data, i.copy(field = Field(reflect = true, friendGuard = true))).rolls)
    }

    @Test fun aReturnedHitIsNotCountedMoreOftenThanItsUserLives() {
        val i = inputs(side("machamp", "counter", Stats(32, 0, 0, 0, 0, 0)), side("incineroar", "darkestlariat", Stats(32, 0, 32, 0, 0, 0)))
        val r = damageOf(data, i)
        val by = koOf(r, sitrus = false)
        assertTrue(r.uses >= 1)
        if (by != null) assertTrue(by.hits <= r.uses)
    }

    @Test fun beatUpHitsOncePerHelperWithThatHelpersPower() {
        val a = side("whimsicott", "beatup")
        assertEquals(listOf(67 / 10 + 5), beatUpPowers(data, a, doubles = true))
        val three = a.copy(helpers = listOf("tyranitar", "kingambit"))
        assertEquals(listOf(11, 134 / 10 + 5, 135 / 10 + 5), beatUpPowers(data, three, doubles = true))
        val r = damageOf(data, inputs(three, side("incineroar", null)))
        assertEquals(3, r.hits.size)
        assertTrue(r.hits[1].max > r.hits[0].max)
        assertEquals(1, damageOf(data, inputs(a, side("incineroar", null))).hits.size)
    }

    @Test fun beatUpReadsTheBaseFormOfAMega() {
        assertEquals(beatUpPowers(data, side("staraptor", "beatup"), true), beatUpPowers(data, side("staraptormega", "beatup"), true))
    }

    @Test fun onlyThoseBroughtHelp() {
        val five = side("whimsicott", "beatup").copy(helpers = listOf("tyranitar", "kingambit", "garchomp", "incineroar"))
        assertEquals(4, beatUpPowers(data, five, doubles = true).size)
        assertEquals(3, beatUpPowers(data, five, doubles = false).size)
    }

    @Test fun aTeamsOwnPokemonHelp() {
        val beat = TeamSlot("whimsicott", null, "focussash", Nature.JOLLY, Stats.ZERO, listOf("beatup", "protect", "tailwind", "moonblast"))
        val team = Team("1", "Rain", listOf(TeamSlot("tyranitar"), beat, TeamSlot("kingambit"), TeamSlot("garchomp"), TeamSlot("incineroar")))
        val from = calcAttackerFromSlot(data, beat)!!
        assertEquals(listOf("tyranitar", "kingambit", "garchomp"), withTeamHelpers(listOf(team), from, data).helpers)
        assertEquals(emptyList<String>(), withTeamHelpers(emptyList(), from, data).helpers)
    }

    @Test fun spitUpHits100PerStockpile() {
        val learner = data.species.first { it.status == "legal" && "spitup" in it.learnset }
        val i = inputs(side(learner.id, "spitup"), side("incineroar", null))
        assertEquals(Counter.STOCKPILES, buildState(i, data).counter)
        assertEquals(listOf("100 BP", "200 BP", "300 BP"), (1..3).map { n -> power(i.copy(attacker = withCounter(i.attacker, Counter.STOCKPILES, n))) })
        assertEquals("never none", 1, withCounter(i.attacker, Counter.STOCKPILES, 0).stockpiles)
    }

    @Test fun everyDoubledMoveHasItsSwitchAndDoubles() {
        DOUBLED_MOVES.filter { it in data.movesById }.forEach { id ->
            val learner = data.species.first { it.status == "legal" && !it.isBattleOnly && id in it.learnset }
            val off = inputs(side(learner.id, id), side("incineroar", null))
            val on = off.copy(attacker = off.attacker.copy(moveOn = true))
            assertNotNull(id, buildState(off, data).moveSwitch)
            val ratio = damageOf(data, on).max.toDouble() / damageOf(data, off).max
            assertTrue("$id: $ratio", ratio in 1.8..2.1)
        }
        assertNull(moveSwitch("earthquake", true))
        assertNull("no partner in Singles", moveSwitch("round", false))
    }

    @Test fun theSwitchGoesOffWithTheMove() = assertFalse(withMove(data, side("garchomp", "stompingtantrum").copy(moveOn = true), "earthquake").moveOn)

    @Test fun nothingThatPicksMovesByItselfTakesThem() {
        data.species.filter { it.status == "legal" }.forEach { s -> assertFalse(s.id, defaultMoveId(data, s) in ASKING_MOVES) }
        assertTrue(damageWays(data, inputs(side("machamp", "closecombat"), side("incineroar", "darkestlariat"))).none { (it.change as? SingleChange.OtherMove)?.id in ASKING_MOVES })
    }

    @Test fun whatWasChosenIsKept() {
        val i = inputs(side("whimsicott", "beatup").copy(helpers = listOf("tyranitar"), moveOn = true, stockpiles = 3), side("incineroar", "darkestlariat"))
        assertEquals(i, decodeLastCalc(encodeLastCalc(i), data))
        assertEquals(emptyList<String>(), decodeLastCalc(encodeLastCalc(i.copy(attacker = i.attacker.copy(helpers = listOf("notapokemon")))), data)!!.attacker.helpers)
    }
}
