package app.pokihelp.feature.battle

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleScreensTest {
    // Code only: import lines and comment lines don't count as "placed".
    private fun code(name: String) = File("src/main/java/app/pokihelp/feature/battle/$name").readLines()
        .filterNot { l -> val t = l.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }.joinToString("\n")
    private val planner = code("PlannerScreen.kt")
    private val metaCheck = code("MetaCheckScreen.kt")

    @Test fun theHintIsTheDesignsShortText() = assertEquals("Add their team to see a plan", PICK_THEIRS)

    // The strip follows the card order, which the view model sets: the screen no longer calls sortedMatchups itself.
    @Test fun theViewModelOrdersTheMatchups() = assertTrue("sortedMatchups(" in File("src/main/java/app/pokihelp/feature/battle/MetaCheckViewModel.kt").readText())

    @Test fun battleScreensKeepEveryPart() {
        for (piece in listOf("Meta team", "theirBuildsLine(", "PICK_THEIRS", "bringShort(", "leadShort(", "backShort(", "homeShort(", "SpeciesPickerSheet(", "MatchupGridBlock(", "plan.trickRoom", "HelpInTopBar("))
            assertTrue("PlannerScreen lost $piece", piece in planner)
        for (piece in listOf("SampleTag(", "MatchupStrip(", "state.summary", "HelpInTopBar(")) assertTrue("MetaCheckScreen lost $piece", piece in metaCheck)
    }

    @Test fun theMatchupGridKeepsItsRules() {
        val grid = code("MatchupGridCard.kt")
        // Help is behind the page's "?"; no win-rate wording; squares are buttons that speak; marks, not colour alone.
        assertTrue("one on one" in MATCHUP_GRID_HELP && "A guide, not a prediction" in MATCHUP_GRID_HELP)
        for (piece in listOf("MatchupSquare(", "gridSpoken(", "TRICK_ROOM_CHIP")) assertTrue("MatchupGridCard lost $piece", piece in grid)
        assertEquals("Trick Room", TRICK_ROOM_CHIP)
        val square = File("src/main/java/app/pokihelp/core/designsystem/components/Marks.kt").readText().substringAfter("fun MatchupSquare(").substringBefore("\n}")
        for (piece in listOf("role = Role.Button", "contentDescription = spoken", "verdictGlyph(tone)")) assertTrue("MatchupSquare lost $piece", piece in square)
        for (text in listOf(planner, metaCheck, grid, MATCHUP_GRID_HELP)) for (banned in listOf("win %", "win rate", "Win rate", "chance to win", "IntrinsicSize"))
            assertTrue("has $banned", banned !in text)
    }
}
