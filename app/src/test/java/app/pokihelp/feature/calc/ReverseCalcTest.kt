package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.SURE_KO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import org.junit.Test
import kotlin.coroutines.cancellation.CancellationException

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
        assertEquals("Not possible within 32 SP per stat and 66 in total.", reverseStatus(none, "Earthquake", 32, 66))
        assertEquals("Foul Play uses the target's Attack: your SP can't change it.", reverseStatus(none.copy(goal = ReverseGoal.KO, stat = null), "Foul Play", 32, 66))
        assertEquals("No effect.", reverseStatus(none.copy(stat = null, immune = true), "Earthquake", 32, 66))
        assertEquals("Survives already with this spread. Fewest SP that still survive:", reverseStatus(none.copy(alreadyMet = true), "Earthquake", 32, 66))
        assertEquals("KOs already with this spread. Fewest SP that still KO:", reverseStatus(none.copy(goal = ReverseGoal.KO, alreadyMet = true), "Earthquake", 32, 66))
        assertEquals("Fewest SP to KO:", reverseStatus(none.copy(goal = ReverseGoal.KO, plans = listOf(SpPlan(Nature.ADAMANT, Stats.ZERO))), "Earthquake", 32, 66))
    }

    @Test fun reverseBadgesSayMetNotYetOrNotPossible() {
        val base = ReverseResult(ReverseGoal.SURVIVE, 1, Stat.DEF, emptyList(), alreadyMet = false, immune = false)
        assertEquals(ReverseBadge.SURVIVES, reverseBadge(base.copy(alreadyMet = true)))
        assertEquals(ReverseBadge.KOS, reverseBadge(base.copy(goal = ReverseGoal.KO, stat = Stat.ATK, alreadyMet = true)))
        assertEquals(ReverseBadge.NOT_YET, reverseBadge(base.copy(plans = listOf(SpPlan(Nature.IMPISH, Stats.ZERO)))))
        assertEquals(ReverseBadge.NOT_POSSIBLE, reverseBadge(base))
        assertEquals(ReverseBadge.SURVIVES, reverseBadge(base.copy(stat = null, immune = true)))
        assertEquals(ReverseBadge.NOT_POSSIBLE, reverseBadge(base.copy(goal = ReverseGoal.KO, stat = null, immune = true)))
        assertEquals(ReverseBadge.NOT_POSSIBLE, reverseBadge(base.copy(goal = ReverseGoal.KO, stat = null)))
        assertEquals(listOf("Survives", "KOs", "Not yet", "Not possible"), ReverseBadge.entries.map { it.text })
    }

    @Test fun onlyTheFirstPlanIsGold() {
        assertEquals(PixelButtonStyle.Primary, planUseStyle(0))
        assertEquals(PixelButtonStyle.Secondary, planUseStyle(1))
    }
}
