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
        assertEquals(0.0, koChance(listOf(half), 16, 20, false, false), 0.0)
        assertEquals(0.25, koChance(listOf(half, half), 16, 20, false, false), 1e-12)
        // Sitrus: 16 -> 6 heals 5 (a quarter of 20) to 11, so two hits no longer KO.
        assertEquals(0.0, koChance(listOf(half, half), 16, 20, true, false), 0.0)
        // Focus Sash holds a single hit from full HP; the second hit then KOs.
        val big = Attack(DoubleArray(21).also { it[20] = 1.0 }, false)
        assertEquals(0.0, koChance(listOf(big), 20, 20, false, true), 0.0)
        assertEquals(1.0, koChance(listOf(big, big), 20, 20, false, true), 1e-12)
        assertEquals(1.0, koChance(listOf(Attack(big.dist, multi = true)), 20, 20, false, true), 1e-12)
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

    @Test fun protectAfterProtectIsWorthAThird() {
        fun protectScore(last: Boolean): Double {
            val view = BattleView(listOf(my(kingambit, hpPercent = 25, protectedLastTurn = last)), listOf(foe("garchomp")), emptyList(), FieldState(doubles = false), 3)
            return all(view).using("protect").single().score
        }
        val fresh = protectScore(false)
        assertTrue(fresh > 0.0)
        assertEquals(fresh / 3.0, protectScore(true), 1e-9)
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
