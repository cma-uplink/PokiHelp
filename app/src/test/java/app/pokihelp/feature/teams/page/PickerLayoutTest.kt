package app.pokihelp.feature.teams.page

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 10 Task 9: the picker's columns, Filters button and pinned Best fit, and every piece the old picker held. */
class PickerLayoutTest {
    private fun code(name: String) = File("src/main/java/app/pokihelp/feature/teams/page/$name").readLines()
        .filterNot { val t = it.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }
        .joinToString("\n")
    private val picker = code("PokemonPicker.kt")
    private val filters = code("PickerFilters.kt")

    @Test fun theFiltersButtonCountsWhatIsOn() { assertEquals(0, pickerFilterCount(false, 0, 0)); assertEquals(4, pickerFilterCount(true, 2, 1)) }

    @Test fun thePickerKeepsEveryPart() {
        for (piece in listOf("Choose Pokémon", "FiltersButton(", "My Pokémon", "NameFilterSheet(FilterGroup.MOVE", "NameFilterSheet(FilterGroup.ABILITY", "TypePickerSheet(",
            "Show all", "SourceNote(", "TEAM_LIST_SOURCE_NOTE", "SampleTag(", "pickerUsedNote(", "LiveSourceBlock(", "Working out who fits your team.", "Species Clause",
            "You haven't marked any Pokémon in My Pokémon yet.", "Check the spelling, or clear the filters.", "too few teams or matches for a win rate", "WhyNotRow(", "fewPicksLine", "Open Settings",
            "Show more")) assertTrue("PokemonPicker lost $piece", piece in (picker + filters))
        assertFalse("IntrinsicSize" in picker + filters)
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

    /** Owner 2026-12-29: what the phone holds shows at once; an empty team has nothing to fit yet. */
    @Test fun anEmptyTeamOpensByUseAndNoRowIsHiddenWhileFitsLoad() {
        val usage = PickerSources(live = null, usage = app.pokihelp.core.data.meta.parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText()))
        val empty = List(6) { app.pokihelp.core.data.TeamSlot() }
        assertEquals(PickSort.USED, firstOrder(empty, 0, usage))
        assertEquals(PickSort.FITS, firstOrder(empty, 0, PickerSources()))
        val one = listOf(app.pokihelp.core.data.TeamSlot("garchomp")) + empty.drop(1)
        assertEquals(PickSort.FITS, firstOrder(one, 1, usage))
        assertEquals(PickSort.USED, firstOrder(one, 0, usage)) // changing the only one
        assertFalse("PickSkeleton" in picker)
    }
}
