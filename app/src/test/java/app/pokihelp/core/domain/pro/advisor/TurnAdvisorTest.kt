package app.pokihelp.core.domain.pro.advisor

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.pro.Action
import app.pokihelp.core.domain.pro.Belief
import app.pokihelp.core.domain.pro.MoveGuess
import app.pokihelp.core.domain.pro.SetGuess
import app.pokihelp.core.domain.pro.Weighted
import app.pokihelp.core.domain.pro.BattleView
import app.pokihelp.core.domain.pro.FieldState
import app.pokihelp.core.domain.pro.MyMon
import app.pokihelp.core.domain.pro.ProFixtures.dragapult
import app.pokihelp.core.domain.pro.ProFixtures.data
import app.pokihelp.core.domain.pro.ProFixtures.garchomp
import app.pokihelp.core.domain.pro.ProFixtures.incineroar
import app.pokihelp.core.domain.pro.ProFixtures.kingambit
import app.pokihelp.core.domain.pro.ProFixtures.my
import app.pokihelp.core.domain.pro.ProFixtures.rotom
import app.pokihelp.core.domain.pro.ProFixtures.talonflame
import app.pokihelp.core.domain.pro.ProFixtures.usage
import app.pokihelp.core.domain.pro.Risk
import app.pokihelp.core.domain.pro.TheirMon
import app.pokihelp.core.domain.pro.TheirSpeedState
import app.pokihelp.core.domain.pro.TurnIdea
import app.pokihelp.core.domain.pro.live.DefaultBattleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.cancellation.CancellationException

class TurnAdvisorTest {
    private val singles = FieldState(doubles = false)
    private fun one(me: MyMon, b: Belief, hp: Double = 100.0) =
        DefaultBattleEngine(data, usage).let { e -> BattleView(listOf(me), listOf(TheirMon(b.speciesId, b, hp, TheirSpeedState())), emptyList(), singles, 2).let { v -> e.turnIdeas(v) to e.matchups(v).single() } }

    @Test fun n3TheRiskLineUsesEverySetForWhoIsFaster() {
        val fast = SetGuess("kingambit", null, "defiant", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), false)
        val slow = SetGuess("kingambit", null, "defiant", Nature.BRAVE, Stats(32, 32, 2, 0, 0, 0), false)
        // Seven fast sets first: the top 8 are 7 of 8 fast, every set 7 of 10.
        val b = Belief("kingambit", List(7) { Weighted(fast.copy(sp = Stats(2 + it, 32, 0, 0, 0, 32 - it)), 0.1) } + List(3) { Weighted(slow.copy(sp = Stats(32 - it, 32, 2 + it, 0, 0, 0)), 0.1) },
            listOf(MoveGuess("kowtowcleave", 1.0, true)), emptyList(), false)
        val (ideas, tile) = one(my(incineroar, hpPercent = 5), b)
        assertEquals(0.7, tile.theyFirstChance, 1e-9)
        val risk = ideas.flatMap { it.reasons }.map { it.text }.filter { it.startsWith("Risky") }
        assertTrue("$risk", risk.isNotEmpty() && risk.all { "faster (70%)" in it })
        assertTrue("$risk", risk.none { Regex("likely.*\\(likely\\)").containsMatchIn(it) })
    }

    private val basculegion = Belief("basculegion", listOf(Weighted(SetGuess("basculegion", null, "adaptability", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), false), 1.0)),
        listOf(MoveGuess("wavecrash", 1.0, true)), emptyList(), false)
    private fun charizard(vararg moves: String) = my(app.pokihelp.core.domain.pro.ProFixtures.slot("charizard", "blaze", null, Nature.MODEST, Stats(2, 0, 0, 32, 0, 32), *moves))

    @Test fun n4IdeasPreferAHitThatLandsThisTurn() {
        val (ideas, tile) = one(charizard("solarbeam", "airslash"), basculegion)
        assertEquals("airslash", tile.myBest!!.moveId)
        assertTrue(ideas.isNotEmpty())
        assertTrue("${ideas.map { it.actions }}", ideas.flatMap { it.actions }.none { it is Action.UseMove && it.moveId == "solarbeam" })
    }

    @Test fun n4AChargeMoveSaysSoInItsLine() {
        val (ideas, _) = one(charizard("solarbeam"), basculegion)
        val lines = ideas.flatMap { it.reasons }.map { it.text }.filter { it.startsWith("Solar Beam") }
        assertTrue("$lines", lines.isNotEmpty() && lines.all { "charges first" in it })
    }

    private val engine = DefaultBattleEngine(data, usage)
    private fun foe(id: String, hp: Double = 100.0, firstTurnOut: Boolean = false, protectedLastTurn: Boolean = false) =
        TheirMon(id, engine.inference.prior(id), hp, TheirSpeedState(), firstTurnOut, protectedLastTurn)
    private fun doubles(a: MyMon?, b: MyMon?, x: TheirMon?, y: TheirMon?, bench: List<MyMon> = emptyList()) =
        BattleView(listOf(a, b), listOf(x, y), bench, FieldState(doubles = true), 1)
    private fun all(view: BattleView) = engine.turnIdeas(view, limit = 10_000)
    private fun List<TurnIdea>.using(moveId: String) = filter { i -> i.actions.any { it is Action.UseMove && it.moveId == moveId } }

    @Test fun riskLabelsAtTheThresholds() {
        assertEquals(Risk.LOW, riskOf(0.0))
        assertEquals(Risk.LOW, riskOf(0.1499))
        assertEquals(Risk.MEDIUM, riskOf(0.15))
        assertEquals(Risk.MEDIUM, riskOf(0.3999))
        assertEquals(Risk.HIGH, riskOf(0.40))
        assertEquals("High risk", Risk.HIGH.label)
    }

    @Test fun combinedKoConvolvesBothAttacks() {
        val half = Attack(DoubleArray(11).also { it[10] = 0.5 }, false) // half the time 10 damage, else nothing
        assertEquals(0.0, koChance(listOf(half), 16, 20, false), 0.0)
        assertEquals(0.25, koChance(listOf(half, half), 16, 20, false), 1e-12)
        // Sitrus: 16 -> 6 heals 5 (a quarter of 20) to 11, so two hits no longer KO.
        assertEquals(0.0, koChance(listOf(half, half), 16, 20, true), 0.0)
        // Focus Sash holds a single hit from full HP; the second hit then KOs.
        val big = Attack(DoubleArray(21).also { it[20] = 1.0 }, false, holds = true)
        assertEquals(0.0, koChance(listOf(big), 20, 20, false), 0.0)
        assertEquals(1.0, koChance(listOf(big, big), 20, 20, false), 1e-12)
        assertEquals(1.0, koChance(listOf(Attack(big.dist, multi = true, holds = true)), 20, 20, false), 1e-12)
        assertEquals(1.0, koChance(listOf(Attack(big.dist, multi = false, holds = false)), 20, 20, false), 1e-12) // Sash gone or Mold Breaker
    }

    @Test fun fakeOutIsOfferedOnlyOnTheFirstTurnOut() {
        val later = all(doubles(my(incineroar), my(kingambit), foe("garchomp"), foe("kingambit")))
        assertTrue(later.isNotEmpty())
        assertTrue(later.using("fakeout").isEmpty())
        val first = all(doubles(my(incineroar, firstTurnOut = true), my(kingambit), foe("garchomp"), foe("kingambit")))
        val fake = first.using("fakeout")
        assertTrue(fake.isNotEmpty())
        // One target only: the foe with the highest threat.
        assertEquals(1, fake.flatMap { i -> i.actions.filterIsInstance<Action.UseMove>().filter { it.moveId == "fakeout" }.map { it.target } }.distinct().size)
        assertTrue(fake.any { i -> i.reasons.any { it.text.startsWith("Fake Out on ") && it.text.endsWith(": it can't attack this turn") } })
    }

    @Test fun doubleTargetingIsValuedAsACombinedKo() {
        // A known Focus Sash: neither hit KOs alone from full HP, both together do.
        val sash = SetGuess("garchomp", "focussash", "roughskin", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), false)
        val chomp = TheirMon("garchomp", Belief("garchomp", listOf(Weighted(sash, 1.0)), listOf(MoveGuess("earthquake", 1.0, true)), emptyList(), false), 100.0, TheirSpeedState())
        val ideas = all(doubles(my(kingambit), my(dragapult), chomp, foe("incineroar")))
        val both = ideas.filter { i -> i.actions.filterIsInstance<Action.UseMove>().let { u -> u.size == 2 && u.all { it.target == 0 && it.moveId in setOf("kowtowcleave", "dragonclaw") } } }
        assertTrue(both.isNotEmpty())
        assertTrue(both.flatMap { it.reasons }.any { it.text.startsWith("Double into Garchomp: ") && it.text.endsWith(" KO together") })
    }

    @Test fun protectAfterProtectIsWorthAThirdAndIsNotSafe() {
        fun protect(last: Boolean): TurnIdea {
            val view = BattleView(listOf(my(kingambit, hpPercent = 25, protectedLastTurn = last)), listOf(foe("garchomp")), emptyList(), FieldState(doubles = false), 3)
            return all(view).using("protect").single()
        }
        val fresh = protect(false)
        assertTrue(fresh.score > 0.0)
        assertEquals(0.0, fresh.lossChance, 0.0)
        val again = protect(true)
        // It fails 2 times in 3: two thirds of the faint chance count as risk.
        assertTrue(again.lossChance > 0.0)
        assertEquals(fresh.score / 3.0 - 40.0 * again.lossChance, again.score, 1e-9)
    }

    @Test fun aSecondSingleUseEffectOnTheSameTargetAddsNothing() {
        // Two Fake Out users on turn 1: Fake Out twice into the same foe is worth no more than Fake Out and Protect.
        val fakers = all(doubles(my(incineroar, firstTurnOut = true), my(incineroar, firstTurnOut = true), foe("garchomp"), foe("kingambit")))
        fun plan(ideas: List<TurnIdea>, a: String, b: String) = ideas.filter { i ->
            val u = i.actions.filterIsInstance<Action.UseMove>()
            u.size == 2 && u[0].moveId == a && u[1].moveId == b && (a != b || u[0].target == u[1].target)
        }
        val twice = plan(fakers, "fakeout", "fakeout").single()
        assertEquals(1, twice.reasons.count { it.text.startsWith("Fake Out on ") })
        assertEquals(twice.reasons.size, twice.reasons.map { it.key }.distinct().size)
        assertTrue(twice.score <= plan(fakers, "fakeout", "protect").single().score + 1e-9)
        // Two Tailwind users: the second Tailwind adds nothing.
        val wind = all(doubles(my(talonflame), my(talonflame), foe("garchomp"), foe("kingambit")))
        val windTwice = plan(wind, "tailwind", "tailwind").single()
        assertEquals(1, windTwice.reasons.count { it.text.startsWith("Tailwind") })
        assertTrue(windTwice.score <= plan(wind, "tailwind", "protect").single().score + 1e-9)
    }

    @Test fun aRevealedFakeOutIsNotTheirAttackAfterTheFirstTurn() {
        val wide = DefaultBattleEngine(data, null)
        val b = wide.inference.update(wide.inference.prior("incineroar"), app.pokihelp.core.domain.pro.Observation.MoveSeen("fakeout"))
        fun best(first: Boolean) = wide.matchups(BattleView(listOf(my(kingambit)), listOf(TheirMon("incineroar", b, 100.0, TheirSpeedState(), firstTurnOut = first)),
            emptyList(), FieldState(doubles = false), 2)).single().theirBest?.moveId
        assertEquals("fakeout", best(true))
        assertTrue(best(false) != "fakeout")
        // Mine likewise: no Fake Out after my first turn out.
        val later = all(BattleView(listOf(my(incineroar)), listOf(foe("garchomp")), emptyList(), FieldState(doubles = false), 2))
        assertTrue(later.using("fakeout").isEmpty())
    }

    @Test fun aSpreadMoveHittingMyPartnerIsPenalisedUnlessItIsImmune() {
        fun allyLines(partner: MyMon) = all(doubles(my(garchomp), partner, foe("kingambit"), foe("incineroar")))
            .using("earthquake").flatMap { it.reasons }.filter { it.text == "Earthquake also hits ${data.speciesById.getValue(partner.slot.speciesId!!).name}" }
        val hurt = allyLines(my(incineroar, hpPercent = 30))
        assertTrue(hurt.isNotEmpty())
        assertTrue(hurt.all { it.points < 0 })
        assertTrue(allyLines(my(talonflame, hpPercent = 30)).isEmpty()) // Flying
        assertTrue(allyLines(my(rotom, hpPercent = 30)).isEmpty())      // Levitate
    }

    @Test fun ideasAreSortedLimitedAndExplained() {
        val view = doubles(my(incineroar, firstTurnOut = true), my(garchomp), foe("garchomp"), foe("charizard"), bench = listOf(my(rotom), my(talonflame)))
        val ideas = engine.turnIdeas(view, limit = 3)
        assertEquals(3, ideas.size)
        assertEquals(ideas.sortedByDescending { it.score }, ideas)
        ideas.forEach { i ->
            assertTrue(i.reasons.size in 1..3)
            assertEquals(riskOf(i.lossChance), i.risk)
            assertTrue(i.lossChance in 0.0..1.0)
            assertEquals(2, i.actions.size)
        }
        assertEquals(ideas, engine.turnIdeas(view, limit = 3)) // deterministic
        assertEquals(emptyList<TurnIdea>(), engine.turnIdeas(view.copy(mine = listOf(null, null))))
        assertEquals(emptyList<TurnIdea>(), engine.turnIdeas(view, limit = 0))
    }

    @Test fun aLikelyFaintOffersSwitches() {
        val view = doubles(my(kingambit, hpPercent = 10), my(garchomp), foe("garchomp"), foe("incineroar"), bench = listOf(my(rotom)))
        val switches = all(view).filter { i -> i.actions.any { it is Action.Switch } }
        assertTrue(switches.isNotEmpty())
        assertTrue(switches.all { i -> i.actions.filterIsInstance<Action.Switch>().all { it.user == 0 && it.benchIndex == 0 } })
        // Nothing threatens a healthy lead in Singles against a weak hit: no switch is offered.
        val calm = BattleView(listOf(my(garchomp)), listOf(foe("incineroar")), listOf(my(rotom)), FieldState(doubles = false), 2)
        assertFalse(all(calm).any { i -> i.actions.any { it is Action.Switch } })
    }

    @Test fun aRunCanBeCancelled() {
        var calls = 0
        val view = doubles(my(incineroar), my(garchomp), foe("garchomp"), foe("kingambit"))
        assertThrows(CancellationException::class.java) {
            engine.turnIdeas(view, 3) { if (++calls > 5) throw CancellationException("newer state") }
        }
    }
}
