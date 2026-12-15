package app.pokihelp.core.domain.pro.prep

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.bulkToSurvive
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.feature.calc.powerToKo
import app.pokihelp.feature.speed.SpeedMods
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpreadOptimizerTest {
    private val data = RealData.data
    private val base = defaultInputs(data)
    // Singles, no items, no Intimidate (as ReverseCalcTest's "hard" case): Earthquake neither always KOs nor always fails.
    private val hard = base.copy(
        attacker = base.attacker.copy(item = null),
        defender = base.defender.copy(intimidate = false, item = null),
        field = Field(doubles = false),
    )
    private val chomp = Side("garchomp", Nature.HARDY, Stats.ZERO, null, "earthquake")
    private val order = listOf(Stat.HP, Stat.DEF, Stat.SPD)

    @Test fun singleOutspeedEqualsTheClosedForm() {
        val target = 150
        val plans = optimizeSpread(data, chomp, listOf(Goal.Outspeed(target, "Target", SpeedMods(), under = false, must = true)), order)
        val best = plans.first()
        assertEquals(Nature.JOLLY, best.nature) // +Spe, lowering the weaker Sp. Atk
        val closed = (0..32).first { statsAt50(data.speciesById.getValue("garchomp").baseStats, Stats(0, 0, 0, 0, 0, it), Nature.JOLLY).spe > target }
        assertEquals(closed, best.used)
        assertEquals(closed, best.sp.spe)
        assertTrue(best.results.single().met)
        assertEquals(66, best.sp.total) // leftovers spent
    }

    @Test fun singleSurviveEqualsBulkToSurvive() {
        val me = hard.defender.copy(nature = Nature.IMPISH)
        val goal = Goal.Survive(hard.attacker, 1, hard.field, maxKoChance = 0.0, must = true)
        val best = optimizeSpread(data, me, listOf(goal), order).first()
        val reverse = bulkToSurvive(data, hard.copy(defender = me), 1, Nature.IMPISH)!!
        assertEquals(Nature.IMPISH, best.nature)
        assertEquals(reverse.hp + reverse.def, best.used)
        assertTrue(best.results.single().met)
        assertTrue(best.results.single().text, best.results.single().text.startsWith("Survives Garchomp Earthquake: 0% KO chance"))
    }

    @Test fun singleKoEqualsPowerToKo() {
        val me = hard.attacker.copy(nature = Nature.ADAMANT)
        val goal = Goal.Ko(hard.defender, "earthquake", 2, hard.field, minKoChance = 1.0, must = true)
        val best = optimizeSpread(data, me, listOf(goal), order).first()
        val reverse = powerToKo(data, hard.copy(attacker = me), 2, Nature.ADAMANT)!!
        assertEquals(Nature.ADAMANT, best.nature)
        assertEquals(reverse.atk, best.used)
        assertEquals(reverse.atk, best.sp.atk)
        assertTrue(best.results.single().text, best.results.single().text.startsWith("2HKOs Incineroar 100% with Earthquake"))
    }

    @Test fun mustGoalsAreAlwaysMetOrThereIsNoPlan() {
        val goals = listOf(
            Goal.Outspeed(115, "Fast", SpeedMods(), under = false, must = true), // Incineroar: only a +Spe nature gets there
            Goal.Survive(hard.attacker, 1, hard.field, 0.0, must = false),
        )
        val me = hard.defender
        val plans = optimizeSpread(data, me, goals, order)
        assertTrue(plans.isNotEmpty())
        plans.forEach { p -> assertTrue(p.results.first().met) }
        val impossible = Goal.Outspeed(999, "Too fast", SpeedMods(), under = false, must = true)
        assertTrue(optimizeSpread(data, me, listOf(impossible), order).isEmpty())
        val optional = optimizeSpread(data, me, listOf(impossible.copy(must = false)), order).first()
        assertTrue(optional.results.single().text, optional.results.single().text.startsWith("Missed: can't outspeed Too fast"))
    }

    /** A defender Garchomp's Earthquake (2 hits) always KOs only from a +Atk nature: Jolly can outspeed 160 but then loses the KO. */
    private fun koOnlyWithPlusAtk(): Side {
        val me = hard.attacker
        val builds = listOf(Nature.HARDY to Stats.ZERO, Nature.IMPISH to Stats(32, 0, 32, 0, 0, 0), Nature.HARDY to Stats(32, 0, 0, 0, 0, 0), Nature.IMPISH to Stats(16, 0, 16, 0, 0, 0))
        for (s in app.pokihelp.feature.calc.calcRoster(data)) for ((n, sp) in builds) {
            val d = Side(s.id, n, sp, null, null)
            val inputs = hard.copy(attacker = me, defender = d)
            if (powerToKo(data, inputs, 2, Nature.ADAMANT) != null && powerToKo(data, inputs, 2, Nature.HARDY) == null) return d
        }
        error("no fixture")
    }

    @Test fun natureTradeOffGivesBothPlans() {
        val defender = koOnlyWithPlusAtk()
        val goals = listOf(
            Goal.Outspeed(160, "Fast", SpeedMods(), under = false, must = false),
            Goal.Ko(defender, "earthquake", 2, hard.field, 1.0, must = false),
        )
        val plans = optimizeSpread(data, hard.attacker.copy(nature = Nature.HARDY), goals, order)
        val outspeed = plans.firstOrNull { it.results[0].met && !it.results[1].met }
        val ko = plans.firstOrNull { it.results[1].met && !it.results[0].met }
        assertNotNull(outspeed); assertNotNull(ko)
        assertEquals(Stat.SPE, outspeed!!.nature.plus)
        assertEquals(Stat.ATK, ko!!.nature.plus)
        assertTrue(plans.none { it.results.all { r -> r.met } })
    }

    @Test fun leftoversFollowTheOrderAndSkipSpeedUnderTrickRoom() {
        val goal = Goal.Outspeed(150, "Target", SpeedMods(), under = false, must = true)
        val p = optimizeSpread(data, chomp, listOf(goal), listOf(Stat.ATK, Stat.HP, Stat.DEF)).first()
        assertEquals(32, p.sp.atk)
        assertEquals(66 - 32 - p.sp.spe, p.sp.hp)
        val tr = optimizeSpread(data, chomp, listOf(goal.copy(target = 115, under = true)), listOf(Stat.SPE, Stat.HP)).first()
        assertEquals(0, tr.sp.spe)
        assertEquals(Stat.SPE, tr.nature.minus)
        assertTrue(tr.results.single().text, tr.results.single().text.startsWith("Slower than Target"))
    }

    @Test fun upToThreeDistinctPlans() {
        val defender = koOnlyWithPlusAtk()
        val goals = listOf(
            Goal.Outspeed(160, "Fast", SpeedMods(), under = false, must = false),
            Goal.Ko(defender, "earthquake", 2, hard.field, 1.0, must = false),
            Goal.Survive(base.defender.copy(moveId = "flareblitz", intimidate = false, item = null), 1, hard.field, 0.0, must = false),
        )
        val plans = optimizeSpread(data, hard.attacker, goals, order)
        assertEquals(3, plans.size)
        assertEquals(3, plans.map { it.nature to it.sp }.distinct().size)
        plans.forEach { p -> assertEquals(goals.size, p.results.size); assertTrue(p.sp.total <= 66) }
    }

    @Test fun sixGoalsAreFast() {
        val defender = koOnlyWithPlusAtk()
        val goals = listOf(
            Goal.Outspeed(160, "Fast", SpeedMods(), under = false, must = false),
            Goal.Outspeed(100, "Slow", SpeedMods(tailwind = true), under = false, must = false),
            Goal.Ko(defender, "earthquake", 2, hard.field, 1.0, must = false),
            Goal.Ko(hard.defender, "earthquake", 3, hard.field, 0.5, must = false),
            Goal.Survive(base.defender.copy(moveId = "flareblitz", intimidate = false), 1, hard.field, 0.0, must = false),
            Goal.Survive(base.defender.copy(moveId = "flareblitz", intimidate = false), 2, hard.field, 1.0 / 16, must = false),
        )
        repeat(2) { optimizeSpread(data, hard.attacker, goals, order) } // warm up
        val ms = cpuMs { optimizeSpread(data, hard.attacker, goals, order) }
        println("PERF optimizeSpread $ms ms (thread CPU)")
        assertTrue("optimizeSpread took $ms ms of CPU", ms < 300) // spec 11.2 JVM limit
    }

    @Test fun aSurviveGoalAgainstNoMoveIsMetNotACrash() {
        val ditto = Side("ditto", Nature.HARDY, Stats.ZERO, null, null)
        val plan = optimizeSpread(data, chomp, listOf(Goal.Survive(ditto, 1, Field(), 0.0, must = true)), order).first()
        assertTrue(plan.results.single().met)
        assertTrue(plan.results.single().text, plan.results.single().text.contains("no damaging move"))
    }
}
