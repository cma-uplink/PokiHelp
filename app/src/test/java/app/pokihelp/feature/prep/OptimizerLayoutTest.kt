package app.pokihelp.feature.prep

import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.pro.prep.Goal
import app.pokihelp.core.domain.pro.prep.optimizeSpread
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.feature.speed.SpeedMods
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Optimize SP (C16): a goal from its fields, its words, the closest plan and what "Use" does. */
class OptimizerLayoutTest {
    private val data = RealData.data
    private val calc = defaultInputs(data)
    private val me = calc.attacker
    private val gambit = MetaFixtures.mon(
        "kingambit", 1, 0.4, items = listOf(Share("blackglasses", 0.6)), abilities = listOf(Share("defiant", 1.0)),
        moves = listOf(Share("kowtowcleave", 0.9), Share("suckerpunch", 0.8)), spreads = listOf(SpreadShare("Adamant:32/32/0/0/2/0", 1.0)),
    )
    private val threats = threatSets(MetaFixtures.format(gambit), data, 20)

    @Test fun findSpreadSaysWhatIsMissing() {
        assertEquals("Add a goal first", findSpreadReason(0, running = false))
        assertNull(findSpreadReason(2, running = false)); assertNull(findSpreadReason(2, running = true))
    }

    @Test fun leftoverPointsAreNamedInOrder() {
        val order = listOf(Stat.HP, Stat.SPD, Stat.DEF)
        assertEquals(1, leftoverNumber(order, Stat.HP)); assertEquals(3, leftoverNumber(order, Stat.DEF)); assertNull(leftoverNumber(order, Stat.ATK))
        assertEquals("Speed", leftoverWords(listOf(Stat.SPE)))
        assertEquals("HP, SpD, Def", leftoverWords(order))
        assertEquals("Nothing", leftoverWords(emptyList()))
    }

    @Test fun threeThreatsARowUntilALongNameNeedsTwo() {
        assertEquals(3, threatGridColumns(328f, 50f)) // 360 dp sheet: 3 × 100 + 12 = 312
        assertEquals(2, threatGridColumns(328f, 80f)) // 1.3× text
        assertEquals(3, threatGridColumns(379f, 60f))
    }

    @Test fun goalsReadPlainly() {
        val foe = me.copy(speciesId = "kingambit", moveId = "kowtowcleave")
        val survive = Goal.Survive(foe, 2, Field(), 0.0, false)
        assertEquals("Survive 2 hits: Kingambit\u2019s Kowtow Cleave", goalWords(data, survive))
        assertEquals("Survive 2 hits: Kingambit", goalWords(data, survive, short = true))
        assertEquals("Survive 1 hit: Kingambit\u2019s Kowtow Cleave · 15 of 16 rolls · Rain", goalWords(data, survive.copy(hits = 1, maxKoChance = 1.0 / 16, field = Field(weather = Weather.RAIN))))
        val ko = Goal.Ko(calc.defender, "earthquake", 2, Field(), 1.0, true)
        assertEquals("2HKO Incineroar with Earthquake", goalWords(data, ko))
        assertEquals("OHKO Incineroar with Earthquake · 50% or more", goalWords(data, ko.copy(hits = 1, minKoChance = 0.5)))
        assertEquals("OHKO Incineroar", goalWords(data, ko.copy(hits = 1, minKoChance = 0.5), short = true))
        assertEquals("Outspeed Dragapult · my Tailwind", goalWords(data, Goal.Outspeed(213, "Dragapult", SpeedMods(tailwind = true), false, false)))
        assertEquals("Slower than Speed 80 · Trick Room", goalWords(data, Goal.Outspeed(80, "Speed 80", SpeedMods(), true, false)))
    }

    @Test fun aFoeFromTheTopUsesItsUsualSetAndBestHit() {
        val d = goalDraft(data, me, true, threats, GoalForm(foe = "kingambit", hits = 2, must = true))
        assertEquals(FoeBuild.TOP, d.build)
        val g = d.goal as Goal.Survive
        assertEquals("blackglasses", g.attacker.item)
        assertTrue(g.attacker.moveId in listOf("kowtowcleave", "suckerpunch"))
        assertEquals(2, g.hits); assertEquals(0.0, g.maxKoChance, 0.0); assertTrue(g.must)
        val bulky = goalDraft(data, me, true, threats, GoalForm(foe = "kingambit", build = FoeBuild.BULKY, item = "leftovers", theirMove = "ironhead", strict = false)).goal as Goal.Survive
        assertEquals(Nature.BOLD, bulky.attacker.nature)
        assertEquals("leftovers", bulky.attacker.item)
        assertEquals("ironhead", bulky.attacker.moveId)
        assertEquals(1.0 / 16, bulky.maxKoChance, 0.0)
    }

    @Test fun anyOtherFoeStartsWithAMaxAttackBuild() {
        val d = goalDraft(data, me, true, threats, GoalForm(GoalKind.KO, "incineroar", hits = 3))
        assertEquals(FoeBuild.MAX_ATK, d.build)
        val g = d.goal as Goal.Ko
        assertEquals(me.moveId, g.moveId)
        assertEquals(1.0, g.minKoChance, 0.0)
        assertNull(g.defender.moveId)
        assertNull(goalDraft(data, me, true, threats, GoalForm(GoalKind.KO)).goal)
    }

    @Test fun theFoesSpeed() {
        fun speed(form: GoalForm) = (goalDraft(data, me, true, threats, form.copy(kind = GoalKind.OUTSPEED)).goal as Goal.Outspeed)
        val y = GoalForm(foe = "charizardmegay")
        assertEquals(152, speed(y.copy(speed = FoeSpeed.NEUTRAL)).target)
        assertEquals(167, speed(y).target) // no usual set: the highest
        assertEquals(250, speed(y.copy(speed = FoeSpeed.SCARF)).target)
        assertEquals(304, speed(y.copy(speed = FoeSpeed.NEUTRAL, theirTailwind = true)).target)
        assertEquals("Mega Charizard Y with Choice Scarf in Tailwind", speed(y.copy(speed = FoeSpeed.SCARF, theirTailwind = true)).label)
        assertEquals(99, speed(y.copy(speed = FoeSpeed.NUMBER, number = 99)).target)
        assertEquals(threatSpeed(data, threats.single()), speed(GoalForm(foe = "kingambit")).target)
        val mine = speed(y.copy(myTailwind = true, myScarf = true, trickRoom = true))
        assertEquals(SpeedMods(tailwind = true, scarf = true), mine.mods)
        assertTrue(mine.under)
    }

    @Test fun anotherFoeStartsItsFieldsAgain() {
        val f = GoalForm(foe = "kingambit", build = FoeBuild.BULKY, item = "leftovers", theirMove = "ironhead", hits = 2, speed = FoeSpeed.SCARF).withFoe("incineroar")
        assertEquals(GoalForm(foe = "incineroar", hits = 2, speed = FoeSpeed.SCARF), f)
    }

    @Test fun theClosestPlanIsShownOnlyWhenNoneMeetsEveryMust() {
        val easy = Goal.Outspeed(120, "Speed 120", SpeedMods(), false, true)
        val order = listOf(Stat.HP)
        val fine = spreadAnswer(data, me, listOf(easy), order)
        assertEquals(optimizeSpread(data, me, listOf(easy), order), fine.plans)
        assertNull(fine.closest)
        val none = spreadAnswer(data, me, listOf(easy, Goal.Outspeed(400, "Speed 400", SpeedMods(), false, true)), order)
        assertTrue(none.plans.isEmpty())
        assertNotNull(none.closest)
        assertEquals(listOf(true, false), none.closest!!.results.map { it.met })
    }

    @Test fun aTeamSetGoesBackOnlyToItsOwnSlot() {
        val team = Team("t", "Rain")
        fun use(applied: Int? = null, fromTeam: Boolean = true, read: Boolean = true, t: Team? = team, fits: Boolean = true) = usePlan(0, applied, fromTeam, read, t, 2, fits)
        assertEquals(UsePlan.Button("Use plan 1 on Rain"), use())
        assertEquals(UsePlan.Done("Saved to Rain"), use(applied = 0))
        assertEquals(UsePlan.Button("Use plan 1 on Rain"), use(applied = 1))
        assertEquals(UsePlan.Note("That team is gone, so this spread can't be saved to it."), use(t = null))
        assertEquals(UsePlan.Note("Slot 3 of Rain holds a different Pokémon now, so this spread can't be saved to it."), use(fits = false))
        assertEquals(UsePlan.None, use(read = false, t = null))
        assertEquals(UsePlan.None, use(fromTeam = false))
        assertEquals(UsePlan.Done("Sent to the calc"), use(applied = 0, fromTeam = false))
    }

    @Test fun aGoalIsChangedInPlaceAndMustFollowsItsSwitch() {
        val st = OptimizerState()
        fun entry(n: Int) = GoalForm(GoalKind.OUTSPEED, "incineroar", speed = FoeSpeed.NUMBER, number = n).let { GoalEntry(it, goalDraft(data, me, true, threats, it).goal!!) }
        repeat(8) { st.put(entry(100 + it)) }
        assertEquals(6, st.entries.size)
        st.editing = 1
        st.put(entry(55))
        assertEquals(listOf(100, 55, 102, 103, 104, 105), st.entries.map { (it.goal as Goal.Outspeed).target })
        assertNull(st.editing)
        st.must(1, true)
        assertTrue(st.entries[1].goal.must && st.entries[1].form.must)
        st.remove(0)
        assertEquals(5, st.entries.size)
    }

    @Test fun anotherPokemonKeepsOnlyTheKoGoalsItCanUse() {
        val st = OptimizerState()
        st.start(data, PrepStart(prepSetFromCalc(data, calc), calc))
        st.entries = listOf(GoalKind.KO to "earthquake", GoalKind.OUTSPEED to null).map { (k, m) -> GoalForm(k, "incineroar", myMove = m).let { GoalEntry(it, goalDraft(data, me, true, threats, it).goal!!) } }
        st.setPokemon(data, "gengar")
        assertEquals(listOf(GoalKind.OUTSPEED), st.entries.map { it.form.kind })
        assertEquals("Removed 1 KO goal: Gengar doesn't learn that move.", st.notice)
        assertNull(st.teamId)
        assertEquals("gengar", st.me!!.speciesId)
    }
}
