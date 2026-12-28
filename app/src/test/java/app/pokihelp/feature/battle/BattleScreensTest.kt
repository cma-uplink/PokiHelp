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
            "No teams yet", "Bring ", "Lead with", "In the back", "Leave at home", "Matchups", "Other options", "SpeciesPickerSheet(", "MatchupGridCard(", "matchupGrid(plan.board, trickRoom)", "plan.trickRoom"))
            assertTrue("PlannerScreen lost $piece", piece in planner)
        // The screen reads the summary from state.summary (the view model calls metaSummary), so that is what is guarded.
        for (piece in listOf("metaCheckIntro(", "SampleTag(", "Plan this battle against", "ReasonList(", "state.summary", "metaCheckTone(", "MatchupStrip("))
            assertTrue("MetaCheckScreen lost $piece", piece in metaCheck)
    }

    @Test fun theMatchupGridKeepsItsRules() {
        val grid = code("MatchupGridCard.kt")
        // Help is the one sentence behind a "?"; no win-rate wording; squares are buttons that speak; arrows, not colour alone.
        assertEquals(listOf("Each square is one of yours against one of theirs, one on one: what you deal against what you take, and who moves first. A guide, not a prediction. Trick Room flips who moves first."), MATCHUP_GRID_HELP.lines)
        for (piece in listOf("HelpButton(MATCHUP_GRID_HELP, boxed = false)", "MatchupSquare(", "gridSpoken(", "strong = square.tone.arrows == 2", "GRID_CELL_HEIGHT = 44.dp",
            // Trick Room: a plain toggle chip (not gold), off unless the bring is built for it.
            "PixelFilterChip(TRICK_ROOM_CHIP, trickRoom, onTrickRoom", "const val TRICK_ROOM_CHIP = \"Trick Room\""))
            assertTrue("MatchupGridCard lost $piece", piece in grid)
        val square = File("src/main/java/app/pokihelp/core/designsystem/components/Marks.kt").readText().substringAfter("fun MatchupSquare(").substringBefore("\n}")
        for (piece in listOf("role = Role.Button", "contentDescription = spoken", "verdictGlyph(tone)")) assertTrue("MatchupSquare lost $piece", piece in square)
        for (banned in listOf("win %", "win rate", "Win rate", "PixelButtonStyle.Primary", "IntrinsicSize"))
            assertTrue("MatchupGridCard has $banned", banned !in grid && banned !in MATCHUP_GRID_HELP.lines.joinToString())
    }
}
