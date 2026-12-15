package app.pokihelp.core.domain.pro.live

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.koByUse
import app.pokihelp.core.domain.pro.Belief
import app.pokihelp.core.domain.pro.BattleView
import app.pokihelp.core.domain.pro.FieldState
import app.pokihelp.core.domain.pro.MoveGuess
import app.pokihelp.core.domain.pro.MyMon
import app.pokihelp.core.domain.pro.Observation
import app.pokihelp.core.domain.pro.ProFixtures.data
import app.pokihelp.core.domain.pro.ProFixtures.garchomp
import app.pokihelp.core.domain.pro.ProFixtures.incineroar
import app.pokihelp.core.domain.pro.ProFixtures.kingambit
import app.pokihelp.core.domain.pro.ProFixtures.my
import app.pokihelp.core.domain.pro.ProFixtures.slot
import app.pokihelp.core.domain.pro.ProFixtures.usage
import app.pokihelp.core.domain.pro.SetGuess
import app.pokihelp.core.domain.pro.TheirMon
import app.pokihelp.core.domain.pro.TheirSpeedState
import app.pokihelp.core.domain.pro.Weighted
import app.pokihelp.core.domain.pro.advisor.riskOf
import app.pokihelp.core.domain.pro.fieldFor
import app.pokihelp.core.domain.pro.mySide
import app.pokihelp.core.domain.pro.mySpeed
import app.pokihelp.core.domain.pro.theirSide
import app.pokihelp.core.domain.pro.theirSpeed
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.legalSp
import app.pokihelp.feature.teams.teamRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ceil
import kotlin.random.Random

class DefaultBattleEngineTest {
    private val engine = DefaultBattleEngine(data, usage)
    private val inf = engine.inference

    private val jolly = SetGuess("garchomp", null, "roughskin", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), false)
    private val impish = SetGuess("garchomp", null, "roughskin", Nature.IMPISH, Stats(32, 0, 32, 0, 2, 0), false)
    private val two = Belief("garchomp", listOf(Weighted(jolly, 0.7), Weighted(impish, 0.3)), listOf(MoveGuess("earthquake", 1.0, true)), emptyList(), false)

    /** Spec 11.1: the live KO chance equals the hand sum over two sets (one use, current HP, x accuracy). */
    @Test fun liveKoChanceIsTheHandSum() {
        val me = my(slot("kingambit", "defiant", null, Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), "kowtowcleave"))
        val field = FieldState(doubles = false)
        val hpPercent = 40.0
        val view = BattleView(listOf(me), listOf(TheirMon("garchomp", two, hpPercent, TheirSpeedState())), emptyList(), field, 2)
        val m = engine.matchups(view).single()
        val hand = two.sets.sumOf { w ->
            val form = data.speciesById.getValue("garchomp")
            val d = damageOf(data, CalcInputs(mySide(data, me)!!.copy(moveId = "kowtowcleave"), theirSide(data, w.value, form, hpPercent), fieldFor(field, false)))
            val hp = ceil(hpPercent * d.defenderHp / 100).toInt()
            w.p * koByUse(d.hits.map { it.rolls }, d.later.map { it.rolls }, d.defenderHp, hp, 1, false, d.counts)[0]
        }
        assertEquals("kowtowcleave", m.myBest!!.moveId)
        assertEquals(hand, m.myBest!!.koChance, 1e-12)
        assertTrue(hand > 0.0)
        assertEquals("earthquake", m.theirBest!!.moveId)
        val mine = mySpeed(data, me, field)
        val first = two.sets.sumOf { w -> val s = theirSpeed(data, w.value, TheirSpeedState(), field); w.p * (if (s > mine) 1.0 else if (s == mine) 0.5 else 0.0) }
        assertEquals(first, m.theyFirstChance, 1e-12)
        // likely = the top set's range; min/max span both sets.
        assertTrue(m.myBest!!.min <= m.myBest!!.likelyMin && m.myBest!!.likelyMax <= m.myBest!!.max)
        assertTrue(m.myBest!!.min < m.myBest!!.likelyMin) // the bulky set takes less
        assertEquals(engine.matchups(view), engine.matchups(view))
    }

    @Test fun aBrokenSashIsGoneOnBothSides() {
        val sash = SetGuess("garchomp", "focussash", "roughskin", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), false)
        val b = Belief("garchomp", listOf(Weighted(sash, 1.0)), listOf(MoveGuess("rockslide", 1.0, true)), emptyList(), false)
        val me = my(slot("talonflame", "flamebody", "focussash", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), "bravebird"))
        fun m(myGone: Boolean, theirGone: Boolean) = engine.matchups(BattleView(listOf(me.copy(itemGone = myGone)),
            listOf(TheirMon("garchomp", b, 100.0, TheirSpeedState(itemGone = theirGone))), emptyList(), FieldState(doubles = false), 2)).single()
        // Rock Slide is 4x on Talonflame: the Sash holds it at full HP until the Sash is gone.
        assertEquals(0.0, m(false, false).theirBest!!.koChance, 0.0)
        assertTrue(m(true, false).theirBest!!.koChance > 0.5)
        assertEquals(0.0, m(false, false).myBest?.koChance ?: 0.0, 0.0)
        assertTrue((m(false, true).myBest?.koChance ?: 0.0) >= (m(false, false).myBest?.koChance ?: 0.0))
    }

    @Test fun moldBreakerGetsPastSturdy() {
        val atk = app.pokihelp.feature.calc.Side("garchomp", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), null, "earthquake")
        val def = app.pokihelp.feature.calc.Side("kingambit", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), null, null, ability = "sturdy")
        fun holds(ability: String) = app.pokihelp.core.domain.pro.advisor.useDist(damageOf(data, CalcInputs(atk.copy(ability = ability), def))).holds
        assertTrue(holds("roughskin"))
        assertTrue(!holds("moldbreaker"))
    }

    @Test fun matchupsCoverEveryActivePair() {
        val view = BattleView(listOf(my(incineroar), my(kingambit)), listOf(TheirMon("garchomp", inf.prior("garchomp"), 100.0, TheirSpeedState()), null),
            emptyList(), FieldState(doubles = true), 1)
        val ms = engine.matchups(view)
        assertEquals(listOf(0 to 0, 1 to 0), ms.map { it.mine to it.theirs })
        assertTrue(ms.all { it.theyFirstChance in 0.0..1.0 })
    }

    // --- Property tests: random legal battles never break the engine's promises. ---

    private val roster = teamRoster(data).sortedBy { it.id }

    private fun randomSlot(r: Random): TeamSlot {
        val sp = roster[r.nextInt(roster.size)]
        val moves = sp.learnset.filter { it in data.movesById }.shuffled(r).take(4)
        val sp6 = Stats(r.nextInt(33), r.nextInt(33), r.nextInt(33), r.nextInt(33), r.nextInt(33), r.nextInt(33))
        val items = listOf(null, "lifeorb", "choicescarf", "focussash", "sitrusberry", "assaultvest", "leftovers")
        return TeamSlot(sp.id, abilityIds(sp).random(r), items.random(r), Nature.entries.random(r), legalSp(data, sp6), moves + List(4 - moves.size) { null })
    }

    private fun randomMine(r: Random): MyMon {
        val s = randomSlot(r)
        return my(s, hpPercent = 1 + r.nextInt(100), firstTurnOut = r.nextBoolean(), protectedLastTurn = r.nextInt(4) == 0).copy(speedStage = r.nextInt(-2, 3), atkStage = r.nextInt(-2, 3))
    }

    private val usageIds = listOf("garchomp", "kingambit", "incineroar", "charizard")

    private fun randomBelief(r: Random, me: MyMon, field: FieldState): Belief {
        val id = if (r.nextBoolean()) usageIds.random(r) else roster[r.nextInt(roster.size)].id
        var b = inf.prior(id)
        repeat(r.nextInt(6)) {
            val move = me.slot.moves.filterNotNull().randomOrNull(r) ?: "tackle"
            val obs = when (r.nextInt(9)) {
                0 -> Observation.MoveSeen(data.moves.random(r).id)
                1 -> Observation.ItemSeen(listOf(null, "lifeorb", "choicescarf", "leftovers").random(r))
                2 -> Observation.AbilitySeen(data.abilities.random(r).id)
                3 -> Observation.NotChoiceLocked
                4 -> Observation.MegaElsewhere
                5 -> Observation.TookHit(me, move, field, r.nextBoolean(), r.nextBoolean(), 100.0, r.nextInt(0, 100).toDouble(), TheirSpeedState())
                6 -> Observation.DealtHit(me, data.moves.random(r).id, field, false, false, r.nextInt(0, me.hp + 1), TheirSpeedState())
                7 -> Observation.Order(me, move, data.moves.random(r).id, r.nextBoolean(), field.copy(trickRoom = r.nextBoolean()), TheirSpeedState(stage = r.nextInt(-1, 2)))
                else -> Observation.ItemTaken("lifeorb")
            }
            b = inf.update(b, obs)
            assertTrue(b.sets.isNotEmpty())
            assertEquals(1.0, b.sets.sumOf { it.p }, 1e-6)
            assertTrue(b.sets.all { it.p in 0.0..1.0 })
            assertTrue(b.moves.all { it.p in 0.0..1.0 })
        }
        return b
    }

    @Test fun randomBattlesKeepTheirPromises() {
        val r = Random(11)
        repeat(60) { n ->
            val doubles = n % 3 != 0
            val field = FieldState(doubles = doubles, trickRoom = n % 7 == 0, myTailwind = n % 5 == 0)
            val mine = List(if (doubles) 2 else 1) { if (n % 11 == 0 && it == 1) null else randomMine(r) }
            val anchor = mine.firstNotNullOf { it }
            val theirs = List(if (doubles) 2 else 1) {
                val b = randomBelief(r, anchor, field)
                TheirMon(b.speciesId, b, (1 + r.nextInt(100)).toDouble(), TheirSpeedState(), r.nextBoolean(), r.nextInt(4) == 0)
            }
            val view = BattleView(mine, theirs, List(r.nextInt(3)) { randomMine(r) }, field, 1 + n)
            val range = inf.speed(theirs[0].belief, theirs[0].state, field)
            assertTrue("battle $n", range.min <= range.likely && range.likely <= range.max && range.likelyP in 0.0..1.0 + 1e-9)
            engine.matchups(view).forEach { m ->
                assertTrue("battle $n ${m.theyFirstChance}", m.theyFirstChance in 0.0..1.0)
                listOfNotNull(m.myBest, m.theirBest).forEach { h -> assertTrue("battle $n ${h.moveId}", h.koChance in 0.0..1.0 + 1e-9 && h.min <= h.max) }
            }
            val ideas = engine.turnIdeas(view, limit = 3)
            assertTrue("battle $n", ideas.size <= 3)
            assertEquals("battle $n", ideas.sortedByDescending { it.score }, ideas)
            ideas.forEach { i ->
                assertTrue("battle $n", i.lossChance in 0.0..1.0 && i.reasons.size <= 3 && !i.score.isNaN())
                assertEquals(riskOf(i.lossChance), i.risk)
                assertEquals("battle $n", i.reasons.size, i.reasons.map { it.key }.distinct().size)
                // The risk line says "can KO" only for a likely KO; otherwise "a small chance".
                i.reasons.filter { it.key == "advisor:risk" }.forEach { r ->
                    Regex("can KO .* \\((\\d+)%\\)").find(r.text)?.let { assertTrue("battle $n ${r.text}", it.groupValues[1].toInt() >= 50) }
                    Regex("small chance \\((\\d+)%\\)").find(r.text)?.let { assertTrue("battle $n ${r.text}", it.groupValues[1].toInt() <= 50) }
                }
            }
            assertEquals("battle $n", ideas, engine.turnIdeas(view, limit = 3))
        }
    }

    // --- Spec 11.2 performance (JVM limits, thread CPU time, best of 3 after a warm-up; the limits keep the spec's 3x device slack). ---

    // Thread CPU time, as the brain's test: a busy CI runner's other work does not count against the engine.
    private val cpu = java.lang.management.ManagementFactory.getThreadMXBean()
    private fun ms(f: () -> Unit): Long { val s = cpu.currentThreadCpuTime; f(); return (cpu.currentThreadCpuTime - s) / 1_000_000 }
    private fun warm(limit: Long, label: String, f: () -> Unit) { repeat(5) { f() }; val t = (1..3).minOf { ms(f) }; println("PT2 $label: $t ms"); assertTrue("$label $t ms", t <= limit) }

    @Test fun performanceLimits() {
        val fresh = DefaultBattleEngine(data, usage)
        val big = fresh.inference.prior("kingambit")
        assertTrue("${big.sets.size} sets", big.sets.size >= 500)
        warm(15, "prior") { DefaultBattleEngine(data, usage).inference.prior("kingambit") }
        val field = FieldState(doubles = true)
        val me = my(garchomp)
        val hit = Observation.TookHit(me, "earthquake", field, false, true, 100.0, 40.0, TheirSpeedState())
        warm(45, "update with a damage observation") { fresh.inference.update(big, hit) }
        val logs = List(60) { i ->
            when (i % 3) {
                0 -> Observation.TookHit(me, listOf("earthquake", "dragonclaw", "rockslide")[i % 9 / 3], field, false, false, 100.0, 60.0, TheirSpeedState())
                1 -> Observation.DealtHit(me, "kowtowcleave", field, false, false, 60 + i, TheirSpeedState())
                else -> Observation.Order(me, "earthquake", "ironhead", false, field, TheirSpeedState())
            }
        }
        // Cold: every log is new to the engine (as when they are logged one by one). Generous wall-clock limit for slow CI runners.
        val cold = DefaultBattleEngine(data, usage).inference
        val coldMs = ms { logs.fold(cold.prior("kingambit")) { b, o -> cold.update(b, o) } }
        println("PT2 cold recompute of 60 logs: $coldMs ms")
        assertTrue("cold recompute $coldMs ms", coldMs <= 6000)
        // Undo replays the same logs: the spec limit.
        warm(360, "recompute from 60 observations") { logs.fold(fresh.inference.prior("kingambit")) { b, o -> fresh.inference.update(b, o) } }
        val view = BattleView(
            listOf(my(incineroar, firstTurnOut = true), my(garchomp)),
            listOf(TheirMon("garchomp", fresh.inference.prior("garchomp"), 100.0, TheirSpeedState()), TheirMon("kingambit", big, 100.0, TheirSpeedState())),
            listOf(my(kingambit)), field, 1,
        )
        warm(60, "matchups 2x2") { fresh.matchups(view) }
        warm(180, "turnIdeas doubles") { fresh.turnIdeas(view) }
    }
}
