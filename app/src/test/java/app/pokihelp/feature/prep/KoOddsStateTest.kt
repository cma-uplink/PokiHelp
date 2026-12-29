package app.pokihelp.feature.prep

import app.pokihelp.RealData
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.pro.prep.EndOfTurn
import app.pokihelp.core.domain.pro.prep.OddsInput
import app.pokihelp.core.domain.pro.prep.OddsTurn
import app.pokihelp.core.domain.pro.prep.koOdds
import app.pokihelp.core.domain.pro.prep.oddsHit
import app.pokihelp.feature.calc.defaultInputs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** KO odds (C15): what the page keeps, its answer and its words. */
class KoOddsStateTest {
    private val data = RealData.data
    private val calc = defaultInputs(data)
    private fun state(c: app.pokihelp.feature.calc.CalcInputs = calc) = KoOddsState().apply { start(data, PrepStart(prepSetFromCalc(data, c), c)) }
    private val rillaboom = partnerSide(data, emptyList(), "rillaboom").copy(moveId = "fakeout")

    @Test fun turnTwoFollowsTurnOneUntilItIsChanged() {
        val st = state()
        assertEquals(st.turn1, st.turn2)
        st.edit(0) { it + rillaboom }
        assertEquals(2, st.turn2.size)
        st.edit(1) { it.dropLast(1) }
        assertFalse(st.sameTurn2)
        assertEquals(1, st.turn2.size)
        assertEquals(2, st.turn1.size)
        st.edit(0) { emptyList() }
        assertEquals(1, st.turn2.size) // its own now
        st.sameTurn2 = true
        assertTrue(st.turn2.isEmpty())
    }

    @Test fun aRemovedAttackComesBackWithUndo() {
        val st = state()
        st.edit(0) { it + rillaboom }
        val before = st.turn1
        val undo = st.remove(1, 0)
        assertEquals(before.drop(1), st.turn2)
        undo()
        assertEquals(before, st.turn2)
        assertTrue(st.sameTurn2)
        assertEquals(before, st.turn1)
    }

    /** Undo puts back only the attack that was removed, at its place; everything done since stays. */
    @Test fun undoOfARemovedAttackKeepsWhatCameAfter() {
        val st = state()
        st.edit(0) { it + rillaboom }
        val (first, second) = st.turn1
        val undo = st.remove(0, 0)
        st.edit(0) { l -> l.map { it.copy(moveId = "woodhammer") } + first.copy(moveId = "dragonclaw") }
        undo()
        assertEquals(listOf(first, second.copy(moveId = "woodhammer"), first.copy(moveId = "dragonclaw")), st.turn1)
        assertTrue(st.sameTurn2)
        // Turn 2 got its own attacks after the removal: it gets the attack back too, and its own change stays.
        val again = st.remove(0, 0)
        st.edit(1) { it.drop(1) }
        again()
        assertEquals(3, st.turn1.size)
        assertEquals(listOf(first, first.copy(moveId = "dragonclaw")), st.turn2)
    }

    @Test fun clearingTheFieldCanBeUndone() {
        val st = state()
        st.field = Field(weather = Weather.SAND, terrain = Terrain.GRASSY)
        val undo = st.clearField()!!
        assertEquals(Field(), st.field)
        st.field = st.field.copy(terrain = Terrain.PSYCHIC)
        undo()
        assertEquals(Field(weather = Weather.SAND, terrain = Terrain.PSYCHIC), st.field)
        st.field = Field()
        assertEquals(null, st.clearField())
    }

    @Test fun aBadlyPoisonedCalcTargetKeepsItsOwnChoice() {
        val st = state(calc.copy(defender = calc.defender.copy(status = Status.TOXIC)))
        assertTrue(st.cameToxic && st.end.badPoison)
        st.toggleStatus(Status.TOXIC)
        assertTrue(st.cameToxic && !st.end.badPoison)
        st.setTarget(data, "garchomp")
        assertFalse(st.cameToxic)
    }

    @Test fun theFieldAndTheTargetDecideTheEndOfTheTurn() {
        val st = state()
        st.leftovers = false
        assertEquals(EndOfTurn(false, false, false), st.end)
        st.field = Field(weather = Weather.SAND, terrain = Terrain.GRASSY)
        st.toggleStatus(Status.POISON)
        assertEquals(EndOfTurn(false, true, true, poison = true), st.end)
        st.toggleStatus(Status.BURN) // one status at a time
        assertEquals(EndOfTurn(false, true, true, burn = true), st.end)
        st.toggleStatus(Status.BURN)
        assertEquals(Status.NONE, st.defender!!.status)
        st.defender = st.defender!!.copy(status = Status.TOXIC)
        assertTrue(st.end.badPoison)
    }

    @Test fun theSitrusChipIsTheTargetsItem() {
        val st = state()
        val had = st.defender!!.item == "sitrusberry"
        st.toggleSitrus()
        assertEquals(!had, st.defender!!.item == "sitrusberry")
    }

    @Test fun aCalcCritIsNotCarriedOver() = assertFalse(state(calc.copy(field = calc.field.copy(crit = true))).field.crit)

    @Test fun theBigNumberLeavesOutCritsAndMisses() {
        val hit = oddsHit(data, calc.attacker.copy(moveId = "rockslide"), calc.defender, Field())!!
        val input = OddsInput(calc.defender, 100.0, List(2) { OddsTurn(listOf(hit), EndOfTurn(false, false, false)) }, countCrits = true, countAccuracy = true)
        val a = oddsAnswer(data, input)
        assertEquals(koOdds(data, input.copy(countCrits = false, countAccuracy = false)).byTurn, a.byTurn)
        assertEquals(koOdds(data, input.copy(countAccuracy = false)).byTurn.last(), a.withCrits, 0.0)
        assertEquals(koOdds(data, input.copy(countCrits = false)).byTurn.last(), a.withMisses, 0.0)
        assertEquals(koOdds(data, input).byTurn.last(), a.withBoth, 0.0)
        assertEquals(listOf("Rock Slide hits ${data.movesById.getValue("rockslide").accuracy}%"), a.missers)
    }

    @Test fun theLinesUnderTheNumber() {
        val sure = OddsAnswer(listOf(0.0, 0.875), 0.889, 0.875, 0.889, emptyList())
        assertEquals(listOf("With critical hits: 88.9%", "With misses: 87.5%, no move can miss"), oddsLines(sure))
        val risky = OddsAnswer(listOf(0.0, 0.8), 0.85, 0.65, 0.7, listOf("Rock Slide hits 90%"))
        assertEquals(listOf("With critical hits: 85.0%", "With misses: 65.0%, Rock Slide hits 90%", "With both: 70.0%"), oddsLines(risky))
    }

    @Test fun aRowNamesOnlyWhatIsSpecialAboutTheMove() {
        fun row(move: String) = oddsRow(data, oddsHit(data, calc.attacker.copy(moveId = move), calc.defender, Field())!!, calc.defender)
        assertEquals("Earthquake", row("earthquake").caption)
        assertEquals("Garchomp", row("earthquake").name)
        assertEquals("Stone Edge · 80% accuracy · crit 1/8", row("stoneedge").caption)
    }

    @Test fun effectsThatDoNothingAreNamed() {
        val end = EndOfTurn(leftovers = false, grassyHeal = false, sandChip = true, leechSeed = true, poison = true)
        val chomp = calc.attacker
        assertEquals(listOf("Sand doesn\u2019t hurt Garchomp"), idleEffects(data, chomp, end))
        assertEquals(emptyList<String>(), idleEffects(data, calc.defender, end))
    }
}
