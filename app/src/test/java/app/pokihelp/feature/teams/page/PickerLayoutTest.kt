package app.pokihelp.feature.teams.page

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Phase 10 Task 9: the picker's columns, Filters button and pinned Best fit, and every piece the old picker held. */
class PickerLayoutTest {
    private fun code(name: String) = File("src/main/java/app/pokihelp/feature/teams/page/$name").readLines()
        .filterNot { val t = it.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }
        .joinToString("\n")
    private val picker = code("PokemonPicker.kt")
    private val filters = code("PickerFilters.kt")

    @Test fun eachOrderNamesItsColumn() =
        assertEquals(listOf("Points it adds", "Share", "Teams", "Win rate"), listOf(PickSort.FITS, PickSort.USED, PickSort.WITH_THESE, PickSort.WIN_RATE).map(::pickerValueHead))

    @Test fun bestFitOnlyWhenANewOrderWaits() {
        assertTrue(bestFitShown(fitsOrder = true, ready = true, shownIsReady = false, scrolled = true))
        assertFalse(bestFitShown(true, true, false, scrolled = false)); assertFalse(bestFitShown(true, true, shownIsReady = true, scrolled = true))
        assertFalse(bestFitShown(true, ready = false, shownIsReady = false, scrolled = true)); assertFalse(bestFitShown(fitsOrder = false, ready = true, shownIsReady = false, scrolled = true))
    }

    @Test fun theFiltersButtonCountsWhatIsOn() { assertEquals(0, pickerFilterCount(false, 0, 0)); assertEquals(4, pickerFilterCount(true, 2, 1)) }

    @Test fun thePickerKeepsEveryPart() {
        for (piece in listOf("Choose Pokémon", "How points work", "Filters", "My Pokémon", "NameFilterSheet(FilterGroup.MOVE", "NameFilterSheet(FilterGroup.ABILITY", "TypePickerSheet(", "SearchFilterChips(",
            "Show all", "missingNote(", "SourceNote(", "TEAM_LIST_SOURCE_NOTE", "Few teams", "SampleTag(", "pickerUsedNote(", "LiveSourceBlock(", "Counting tournament teams.",
            "Working out who fits your team.", "\$UNAVAILABLE Sorted by number.", "Points it adds to your team", "Species Clause",
            "You haven't marked any Pokémon in My Pokémon yet.", "Check the spelling, or show all to clear the filters.", "too few teams or matches for a win rate",
            "Best fit", "Sort by best fit", "ReasonLine(")) assertTrue("PokemonPicker lost $piece", piece in (picker + filters))
        assertFalse("AddFilterChip(" in picker)
    }

    @Test fun theBestFitBarSizesItsButtonByWeightOnly() {
        assertTrue("BottomActionBar(" in picker)
        assertFalse("IntrinsicSize" in picker + filters)
    }

    @Test fun theSourceLineStaysWhileScrolledAndOnlyTheOrderRowGoes() {
        val at = picker.indexOf("if (!list.canScrollBackward) OrderRow(")
        assertTrue("Order row must hide on scroll", at >= 0)
        val after = picker.substring(at + 40)
        assertTrue(after.indexOf("FitsStatus(fits)") > 0 && !picker.substring(at).take(80).contains("{\n"))
    }

    @Test fun rowsWaitOnlyWhileTheFitsAreStillBeingWorkedOut() {
        val quick = app.pokihelp.feature.teams.brainui.Load.Ready(emptyMap<String, PickNumber>())
        assertTrue(fitsStillScoring(app.pokihelp.feature.teams.brainui.Load.Loading, done = false))
        // The quick pass is Ready, but everyone else is still being scored: the bar stays.
        assertTrue(fitsStillScoring(quick, done = false))
        // Done: no row waits, even while the list is scrolled and the new order waits for "Best fit" (the grey bars stuck there).
        assertFalse(fitsStillScoring(quick, done = true))
        assertFalse(fitsStillScoring(app.pokihelp.feature.teams.brainui.Load.Failed, done = false))
    }

    @Test fun aScrolledRowShowsItsNewestNumberWithoutMoving() {
        val a = PickNumber("+1"); val b = PickNumber("+2")
        assertEquals(a, fitNumberFor("x", mapOf("x" to a), mapOf("x" to b))) // the order shown keeps its own number
        assertEquals(b, fitNumberFor("y", mapOf("x" to a), mapOf("y" to b))) // a row the quick pass skipped gets the full pass's
        assertNull(fitNumberFor("z", null, null))
    }
}
