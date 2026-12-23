package app.pokihelp.feature.teams.page

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Phase 10 Task 5: the weakness sheet's rows and the full-name line under the bar. */
class TeamSheetsLayoutTest {
    private val defense = File("src/main/java/app/pokihelp/feature/teams/page/DefenseTab.kt").readLines()
        .filterNot { val t = it.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }
        .joinToString("\n")

    @Test fun theWordFollowsTheMultiplier() {
        assertEquals(listOf("Weak", "Weak", "Neutral", "Resists", "Resists", "Immune"), listOf(4.0, 2.0, 1.0, 0.5, 0.25, 0.0).map(::exposureWord))
    }

    @Test fun theFullNameShowsOnlyWhenTheBarCutsIt() {
        assertEquals("Charity Christmas M-D VGC Tournament (\$100 Prize) · 2nd", fullNameLine("Charity Christmas M-D VGC Tournament (\$100 Prize) · 2nd", true))
        assertNull(fullNameLine("Rain Balance", false)); assertEquals("Untitled team", fullNameLine("  ", true))
    }

    @Test fun theSheetKeepsItsParts() {
        for (piece in listOf("defenseCounts(", "coveredBy(", "ExposureRow(", "Find fixes", "Fixes for ", "onOpenWeakness(")) assertTrue("DefenseTab lost $piece", piece in defense)
    }
}
