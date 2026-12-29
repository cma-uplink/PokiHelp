package app.pokihelp.feature.teams.page

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Phase 10 Task 5: the weakness sheet's rows and the team name shown once, in the bar (owner 2026-12-26). */
class TeamSheetsLayoutTest {
    private val defense = File("src/main/java/app/pokihelp/feature/teams/page/DefenseTab.kt").readLines()
        .filterNot { val t = it.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }
        .joinToString("\n")

    @Test fun theWordFollowsTheMultiplier() {
        assertEquals(listOf("Weak", "Weak", "Neutral", "Resists", "Resists", "Immune"), listOf(4.0, 2.0, 1.0, 0.5, 0.25, 0.0).map(::exposureWord))
    }

    @Test fun theTeamPageShowsTheNameOnceInTheBar() {
        val page = File("src/main/java/app/pokihelp/feature/teams/page/TeamPage.kt").readText()
        assertTrue("a second full-name line came back", "fullNameLine" !in page)
    }

    @Test fun theSheetKeepsItsParts() {
        for (piece in listOf("defenseCounts(", "exposureNote(", "SpriteSlot(", "Find fixes", "Fixes for ", "onOpenWeakness(")) assertTrue("DefenseTab lost $piece", piece in defense)
    }
}
