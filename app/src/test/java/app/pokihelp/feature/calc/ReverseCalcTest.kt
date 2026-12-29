package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.SURE_KO
import kotlin.coroutines.cancellation.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReverseCalcTest {
    private val data = RealData.data
    private val base = defaultInputs(data)
    private fun species(id: String) = data.speciesById.getValue(id)

    // Singles, no Life Orb, no Intimidate, no Sitrus: Earthquake does 146-174 to today's 202 HP Incineroar
    // (survives) and 186-222 to a 0 HP / 0 Def one (170 HP: KO), so the minimum lies strictly between.
    private val hard = base.copy(
        attacker = base.attacker.copy(item = null),
        defender = base.defender.copy(intimidate = false, item = null),
        field = Field(doubles = false),
    )

    @Test fun boostingNatureKeepsTheBetterAttackingStat() {
        val inc = species("incineroar").baseStats // Atk 115 > SpA 80
        assertEquals(Nature.IMPISH, boostingNature(inc, Stat.DEF))
        assertEquals(Nature.CAREFUL, boostingNature(inc, Stat.SPD))
        assertEquals(Nature.ADAMANT, boostingNature(inc, Stat.ATK))
        assertEquals(Nature.MODEST, boostingNature(inc, Stat.SPA))
        val zam = species("alakazam").baseStats // Atk 50 < SpA 135
        assertEquals(Nature.BOLD, boostingNature(zam, Stat.DEF))
        assertEquals(Nature.CALM, boostingNature(zam, Stat.SPD))
    }

    @Test fun surviveFindsTheFewestSpAndOneLessFails() {
        val r = reverseCalc(data, hard, ReverseGoal.SURVIVE, 1)
        assertEquals(Stat.DEF, r.stat)
        assertTrue(r.alreadyMet)
        val plan = r.plans.first()
        assertEquals(Nature.IMPISH, plan.nature)
        fun survives(sp: Stats) = koWithin(data, hard.copy(defender = hard.defender.copy(sp = sp)), 1) == 0.0
        assertTrue(survives(plan.sp))
        val total = plan.sp.hp + plan.sp.def
        assertTrue(total > 0)
        for (hp in 0..minOf(32, total - 1)) { // brute force: no spread with one SP less survives
            val def = total - 1 - hp
            if (def in 0..32) assertFalse("$hp/$def", survives(plan.sp.copy(hp = hp, def = def)))
        }
        assertEquals(hard.defender.sp.copy(hp = 0, def = 0), plan.sp.copy(hp = 0, def = 0)) // other SP untouched
    }

    /** When every split falls every time, the closest build is the one that takes the least, not the first one tried. */
    @Test fun theClosestOfEqualBuildsTakesTheLeast() {
        val sure = hard.copy(attacker = hard.attacker.copy(boost = 6))
        val closest = closestOf(data, sure, ReverseGoal.SURVIVE, 1, Stat.DEF, Nature.IMPISH).plan
        fun max(sp: Stats) = damageOf(data, sure.copy(defender = sure.defender.copy(nature = Nature.IMPISH, sp = sp))).maxPercent
        val room = data.rules.maxSpTotal - sure.defender.sp.copy(hp = 0, def = 0).total
        val all = (0..32).map { hp -> sure.defender.sp.copy(hp = hp, def = minOf(32, room - hp)) }
        assertTrue(all.all { koWithin(data, sure.copy(defender = sure.defender.copy(nature = Nature.IMPISH, sp = it)), 1) >= SURE_KO })
        assertEquals(all.minOf(::max), max(closest.sp), 0.0)
        assertTrue(max(closest.sp) < max(all.first()))
        assertTrue(closest.sp.total <= data.rules.maxSpTotal)
    }

    @Test fun aBoostingNatureIsOfferedOnlyWhenItSavesSp() {
        val hardy = hard.copy(defender = hard.defender.copy(nature = Nature.HARDY))
        val r = reverseCalc(data, hardy, ReverseGoal.SURVIVE, 1)
        assertEquals(Nature.HARDY, r.plans.first().nature)
        assertEquals(2, r.plans.size)
        val impish = r.plans[1]
        assertEquals(Nature.IMPISH, impish.nature)
        assertTrue(impish.sp.hp + impish.sp.def < r.plans.first().sp.hp + r.plans.first().sp.def)
    }

    @Test fun theSearchStopsWhenCancelled() {
        var checks = 0
        reverseCalc(data, hard, ReverseGoal.SURVIVE, 1) { checks++ }
        assertTrue(checks > 0)
        assertThrows(CancellationException::class.java) {
            reverseCalc(data, hard, ReverseGoal.KO, 2) { throw CancellationException("newer input") }
        }
    }

    @Test fun koFindsTheFewestAttackSp() {
        // 0 HP / 0 Def Impish Incineroar (170 HP): 0 Atk SP does 156-186 (not sure), 32 Atk SP does 186-222 (sure).
        val frail = hard.copy(defender = hard.defender.copy(sp = Stats.ZERO), attacker = hard.attacker.copy(sp = Stats(0, 0, 0, 0, 0, 32)))
        val r = reverseCalc(data, frail, ReverseGoal.KO, 1)
        assertEquals(Stat.ATK, r.stat)
        assertFalse(r.alreadyMet)
        val plan = r.plans.single() // Adamant already boosts Attack: no second nature
        assertEquals(Nature.ADAMANT, plan.nature)
        fun kos(atk: Int) = koWithin(data, frail.copy(attacker = frail.attacker.copy(sp = plan.sp.copy(atk = atk))), 1) >= SURE_KO
        assertTrue(kos(plan.sp.atk))
        assertFalse(kos(plan.sp.atk - 1))
        assertEquals(32, plan.sp.spe)
    }

    @Test fun bodyPressKoSearchesDefense() {
        // Hardy Corviknight's 32 Def Body Press does 78-94 a hit to 0 HP / 0 Def Incineroar (170 HP): no sure 2HKO; Impish (Atk 87 > SpA 53) can.
        val corv = withSpecies(hard.attacker, species("corviknight"), data).copy(moveId = "bodypress", item = null)
        val press = hard.copy(attacker = corv, defender = hard.defender.copy(sp = Stats.ZERO))
        val r = reverseCalc(data, press, ReverseGoal.KO, 2)
        assertEquals(Stat.DEF, r.stat)
        val plan = r.plans.single()
        assertEquals(Nature.IMPISH, plan.nature)
        fun kos(def: Int) = koWithin(data, press.copy(attacker = corv.copy(nature = plan.nature, sp = plan.sp.copy(def = def))), 2) >= SURE_KO
        assertTrue(kos(plan.sp.def))
        assertFalse(kos(plan.sp.def - 1))
        assertEquals(0, plan.sp.atk)
    }

    @Test fun foulPlayKoAndImmunityHaveNoStat() {
        val umbreon = base.copy(attacker = withSpecies(base.attacker, species("umbreon"), data).copy(moveId = "foulplay"))
        val r = reverseCalc(data, umbreon, ReverseGoal.KO, 1)
        assertNull(r.stat)
        assertTrue(r.plans.isEmpty())
        val flying = base.copy(defender = withSpecies(base.defender, species("corviknight"), data)) // Earthquake can't touch it
        assertTrue(reverseCalc(data, flying, ReverseGoal.SURVIVE, 1).let { it.immune && it.alreadyMet && it.stat == null })
        assertTrue(reverseCalc(data, flying, ReverseGoal.KO, 2).let { it.immune && !it.alreadyMet && it.plans.isEmpty() })
    }

    @Test fun impossibleIsAnEmptyList() {
        // Doubles Helping Hand Life Orb Earthquake, no Intimidate, no Sitrus: up to about 250 into 202 HP even at 32 HP / 32 Def Impish.
        val brutal = base.copy(defender = base.defender.copy(intimidate = false, item = null), field = base.field.copy(helpingHand = true))
        val r = reverseCalc(data, brutal, ReverseGoal.SURVIVE, 1)
        assertFalse(r.alreadyMet)
        assertTrue(r.plans.isEmpty())
    }

    @Test fun textReadsPlainly() {
        val inc = species("incineroar").baseStats
        assertEquals("Impish: 20 HP, 12 Def SP → 190 HP, 134 Def", planLine(SpPlan(Nature.IMPISH, Stats(20, 0, 12, 0, 0, 0)), Stat.DEF, ReverseGoal.SURVIVE, inc, 32))
        assertEquals("Adamant: 28 Atk SP → 195 Atk", planLine(SpPlan(Nature.ADAMANT, Stats(0, 28, 0, 0, 0, 0)), Stat.ATK, ReverseGoal.KO, species("garchomp").baseStats, 32))
        // A rules update can raise the per-stat cap above 32: the line follows the rules instead of throwing.
        assertTrue(planLine(SpPlan(Nature.ADAMANT, Stats(0, 40, 0, 0, 0, 0)), Stat.ATK, ReverseGoal.KO, species("garchomp").baseStats, maxSpPerStat = 40).startsWith("Adamant: 40 Atk SP → "))
        val none = ReverseResult(ReverseGoal.SURVIVE, 1, Stat.DEF, emptyList(), alreadyMet = false, immune = false)
        assertNull(reverseNote(none, "Earthquake"))
        assertEquals("Foul Play uses the target's Attack: your SP can't change it", reverseNote(none.copy(goal = ReverseGoal.KO, stat = null), "Foul Play"))
        assertEquals("Earthquake has no effect", reverseNote(none.copy(stat = null, immune = true), "Earthquake"))
        assertEquals("Survives already with this spread", reverseNote(none.copy(alreadyMet = true), "Earthquake"))
        assertEquals("KOs already with this spread", reverseNote(none.copy(goal = ReverseGoal.KO, alreadyMet = true), "Earthquake"))
        assertEquals("1 HP 12 Def", spNeeds(Stats(1, 32, 12, 0, 0, 0), searchedStats(ReverseGoal.SURVIVE, Stat.DEF)))
        assertEquals("None", spNeeds(Stats(0, 32, 0, 0, 0, 0), searchedStats(ReverseGoal.SURVIVE, Stat.DEF)))
    }

    @Test fun theTableComparesThreeNaturesFewestSpFirst() {
        val chomp = species("garchomp").baseStats
        assertEquals(listOf(Nature.ADAMANT, Nature.IMPISH, Nature.JOLLY), reverseNatures(chomp, Nature.ADAMANT, Stat.DEF))
        assertEquals(listOf(Nature.JOLLY, Nature.IMPISH, Nature.ADAMANT), reverseNatures(chomp, Nature.JOLLY, Stat.DEF))
        assertEquals(listOf(Nature.ADAMANT, Nature.JOLLY), reverseNatures(chomp, Nature.ADAMANT, Stat.ATK))
        // Three hits of a weak move: every nature gets there, and the boosted one needs the fewest points.
        val three = hard.copy(attacker = hard.attacker.copy(moveId = "rockslide"))
        val r = reverseCalc(data, three, ReverseGoal.SURVIVE, 2)
        assertEquals(3, r.rows.size)
        val cost = r.rows.map { it.plan.sp.hp + it.plan.sp.def }
        assertEquals(cost.sorted(), cost)
        assertEquals(listOf(100, 100, 100), r.rows.map { it.share })
        for (row in r.rows) assertEquals(0.0, koWithin(data, three.copy(defender = three.defender.copy(nature = row.plan.nature, sp = row.plan.sp)), 2), 0.0)
    }

    @Test fun theShareIsExactOnlyAtItsEnds() {
        // The bundled calc: Earthquake 2HKOs in 7.8% of all roll pairs, so the set lives the other 92%.
        val now = SpPlan(base.defender.nature, base.defender.sp)
        assertEquals(92, goalShare(data, base, ReverseGoal.SURVIVE, 2, now))
        assertEquals(100, goalShare(data, base, ReverseGoal.SURVIVE, 1, now))
        assertEquals(8, goalShare(data, base, ReverseGoal.KO, 2, SpPlan(base.attacker.nature, base.attacker.sp)))
    }
}
