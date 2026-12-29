package app.pokihelp.core.domain.pro.live

import app.pokihelp.feature.calc.swapSides
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.core.domain.pro.infer.DefaultSetInference
import app.pokihelp.core.domain.pro.BattleView
import app.pokihelp.core.domain.pro.FieldState
import app.pokihelp.core.domain.pro.ProFixtures.data
import app.pokihelp.core.domain.pro.ProFixtures.garchomp
import app.pokihelp.core.domain.pro.ProFixtures.incineroar
import app.pokihelp.core.domain.pro.ProFixtures.my
import app.pokihelp.core.domain.pro.ProFixtures.usage
import app.pokihelp.core.domain.pro.TheirMon
import app.pokihelp.core.domain.pro.TheirSpeedState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The pair pop-up of the tracker shows the same numbers as the live calcs, only more of them. */
class PairNumbersTest {
    private val engine = DefaultBattleEngine(data, usage)
    private val prior = DefaultSetInference(data, usage)
    private fun foe(id: String, hp: Double) = TheirMon(id, prior.prior(id), hp, TheirSpeedState())
    private val view = BattleView(listOf(my(garchomp), my(incineroar)), listOf(foe("kingambit", 100.0), foe("garchomp", 40.0)), emptyList(), FieldState(doubles = true), 2)

    @Test fun theBestOfEachSideIsTheLiveCalc() {
        val live = engine.matchups(view)
        assertEquals(4, live.size)
        for (m in live) {
            val n = pairNumbers(data, view, m.mine, m.theirs)!!
            assertEquals(m.myBest, n.mine.firstOrNull())
            assertEquals(m.theirBest, n.theirs.firstOrNull())
            assertTrue(n.mine.size <= 4 && n.theirs.size <= 4)
            assertEquals(n.mine.map { it.moveId }.distinct(), n.mine.map { it.moveId })
            assertEquals("the calculator opens with my best hit", n.mine.firstOrNull()?.moveId, n.calc.attacker.moveId)
        }
    }

    @Test fun oneMoveOnItsOwnGivesTheSameHit() {
        val n = pairNumbers(data, view, 0, 0)!!
        for (h in n.mine) assertEquals(h, moveNumbers(data, view, true, 0, h.moveId, 0))
        for (h in n.theirs) assertEquals(h, moveNumbers(data, view, false, 0, h.moveId, 0))
        assertNull("a move without damage has no number", moveNumbers(data, view, true, 0, "protect", 0))
        assertNull(moveNumbers(data, view, true, 0, "no such move", 0))
    }

    /** "Open in Calc" shows the pop-up's numbers both ways: every Intimidate drop is in the stage, as its Pokémon's ability takes it. */
    @Test fun theCalculatorGetsEveryDrop() {
        val low = view.copy(mine = listOf(my(garchomp).copy(atkStage = 1, intimidated = 2), my(incineroar)), theirs = view.theirs.map { it?.copy(state = it.state.copy(intimidated = 1)) }, field = FieldState(doubles = false))
        for (j in 0..1) {
            val n = pairNumbers(data, low, 0, j)!!
            assertEquals(-1, n.calc.attacker.boost)
            assertEquals(0 to 0, n.calc.attacker.intimidated to n.calc.defender.intimidated)
            val theirs = damageOf(data, swapSides(n.calc, data))
            assertEquals("${n.theirForm.name} into me", n.theirs.first().likelyMin to n.theirs.first().likelyMax, theirs.minPercent to theirs.maxPercent)
            val mine = damageOf(data, n.calc)
            assertEquals("me into ${n.theirForm.name}", n.mine.first().likelyMin to n.mine.first().likelyMax, mine.minPercent to mine.maxPercent)
        }
        val chomp = pairNumbers(data, low, 0, 1)!!
        assertEquals("a physical attacker of theirs is one stage down", -1, chomp.calc.defender.boost)
        assertTrue(chomp.theirs.first().likelyMax < pairNumbers(data, low.copy(theirs = view.theirs), 0, 1)!!.theirs.first().likelyMax)
    }

    @Test fun aCriticalHitHasItsOwnNumber() {
        val plain = moveNumbers(data, view, true, 0, "earthquake", 0)!!
        val crit = moveNumbers(data, view, true, 0, "earthquake", 0, crit = true)!!
        assertTrue("${plain.likelyMin} ${crit.likelyMin}", crit.likelyMin > plain.likelyMin * 1.4)
    }

    @Test fun anEmptyPlaceHasNoNumbers() {
        val half = view.copy(mine = listOf(null, my(incineroar)))
        assertNull(pairNumbers(data, half, 0, 0))
        assertNull(pairNumbers(data, half, 1, 5))
        assertNull(moveNumbers(data, half, true, 0, "earthquake", 0))
    }
}
