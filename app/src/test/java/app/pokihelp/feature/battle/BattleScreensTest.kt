package app.pokihelp.feature.battle

import app.pokihelp.core.designsystem.components.StatusTone
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleScreensTest {
    // Code only: import lines and comment lines don't count as "placed".
    private fun code(name: String) = File("src/main/java/app/pokihelp/feature/battle/$name").readLines()
        .filterNot { l -> val t = l.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }.joinToString("\n")
    private val planner = code("PlannerScreen.kt")
    private val metaCheck = code("MetaCheckScreen.kt")

    @Test fun theHintIsTheDesignsShortText() = assertEquals("Choose at least one of their Pokémon", PICK_THEIRS)

    @Test fun theHeroLeansToTheBiggerSide() {
        assertEquals(StatusTone.BAD, metaCheckTone(good = 1, bad = 3)); assertEquals(StatusTone.GOOD, metaCheckTone(good = 3, bad = 1))
        assertNull(metaCheckTone(2, 2)); assertNull(metaCheckTone(0, 0))
    }

    // The strip follows the card order, which the view model sets: the screen no longer calls sortedMatchups itself.
    @Test fun theViewModelOrdersTheMatchups() = assertTrue("sortedMatchups(" in File("src/main/java/app/pokihelp/feature/battle/MetaCheckViewModel.kt").readText())

    @Test fun battleScreensKeepEveryPart() {
        for (piece in listOf("TeamPickerRow(", "Their team", "Clear their team", "Meta team", "Load one", "theirBuildsLine(", "EmptyState(BittoPose.Thinking, PICK_THEIRS",
            "No teams yet", "Bring ", "Lead with", "In the back", "Leave at home", "Matchups", "Other options", "SpeciesPickerSheet("))
            assertTrue("PlannerScreen lost $piece", piece in planner)
        // The screen reads the summary from state.summary (the view model calls metaSummary), so that is what is guarded.
        for (piece in listOf("metaCheckIntro(", "SampleTag(", "Plan this battle against", "ReasonList(", "state.summary", "metaCheckTone(", "MatchupStrip("))
            assertTrue("MetaCheckScreen lost $piece", piece in metaCheck)
    }
}
