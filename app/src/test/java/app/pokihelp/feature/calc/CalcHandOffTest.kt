package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalcHandOffTest {
    private val data = RealData.data
    private val ids = listOf("highhorsepower", "poltergeist", "drainpunch", "protect")
    private val golurk = TeamSlot("golurk", "ironfist", "golurkite", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), ids, shiny = true)

    @Test fun openCalcCarriesTheMegaAllFourMovesAndShiny() {
        val s = calcAttackerFromSlot(data, golurk)!!
        assertEquals("golurkmega", s.speciesId); assertEquals("golurkite", s.item); assertNull(s.ability)
        assertEquals(ids, s.setMoves)
        assertEquals("highhorsepower", s.moveId); assertTrue(s.shiny); assertFalse(s.intimidate)
    }

    @Test fun pastedAndMetaSetsAreNeverShiny() {
        assertFalse(calcSideFromSlot(data, golurk)!!.shiny)
        assertEquals(emptyList<String>(), calcSideFromSlot(data, golurk, base = calcAttackerFromSlot(data, golurk))!!.setMoves)
        assertFalse(calcSideFromSlot(data, golurk, base = calcAttackerFromSlot(data, golurk))!!.shiny)
    }

    @Test fun aNewSpeciesDropsShinyAndTheSet() {
        val s = withSpecies(calcAttackerFromSlot(data, golurk)!!, data.speciesById.getValue("garchomp"), data)
        assertFalse(s.shiny); assertEquals(emptyList<String>(), s.setMoves)
    }

    @Test fun onlyTheAttackerCardIsShiny() {
        val s = calcAttackerFromSlot(data, golurk)!!
        assertTrue(shownShiny(CalcSide.ATTACKER, s)); assertFalse(shownShiny(CalcSide.DEFENDER, s))
    }

    @Test fun theSetsMovesComeFirst() {
        val s = calcAttackerFromSlot(data, golurk)!!
        val options = moveOptions(data, data.speciesById.getValue(s.speciesId))
        val (first, rest) = movePickerGroups(options, s.setMoves)
        // the picker lists damaging moves only, so Protect has no row
        assertEquals(s.setMoves - "protect", first.map { it.move.id })
        assertEquals(options.size, first.size + rest.size)
        assertTrue(rest.none { it.move.id in s.setMoves })
        assertEquals(options, movePickerGroups(options, emptyList()).second)
    }

    @Test fun theMovePickerHeadsBothGroupsInOrder() {
        val s = calcAttackerFromSlot(data, golurk)!!
        val (first, rest) = movePickerGroups(moveOptions(data, data.speciesById.getValue(s.speciesId)), s.setMoves)
        assertEquals(listOf("This set", "Other moves"), movePickerHeadings(first, rest))
        assertEquals(emptyList<String>(), movePickerHeadings(emptyList(), rest))
        assertEquals(listOf("This set"), movePickerHeadings(first, emptyList()))
    }

    @Test fun theMovePickerRowFitsItsTextToOneLine() {
        val src = File("src/main/java/app/pokihelp/feature/calc/CalcPickers.kt").readText()
        assertTrue("FitText(o.move.name" in src); assertFalse("TextOverflow" in src)
    }

    @Test fun theMovePickerTypeSlotFitsTheLongestTypeName() {
        assertEquals(80.dp, moveTypeSlot(70.dp))
        assertEquals(88.dp, moveTypeSlot(88.dp))
        val src = File("src/main/java/app/pokihelp/feature/calc/CalcPickers.kt").readText()
        assertTrue("moveTypeSlot(longestChipName())" in src)
    }

    @Test fun theTeamPageUsesTheMegaHandOff() {
        val src = File("src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt").readText()
        assertTrue("calcAttackerFromSlot(" in src); assertFalse("slotToCalcSide" in src)
    }
}
