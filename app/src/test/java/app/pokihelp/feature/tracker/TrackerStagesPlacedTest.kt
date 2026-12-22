package app.pokihelp.feature.tracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

/** Guard: nothing the set up, preview and saved-game stages show today was dropped by the restyle. */
class TrackerStagesPlacedTest {
    private val dir = File("src/main/java/app/pokihelp/feature/tracker")

    /** Every tracker source without imports, comments and function declaration lines, so a piece must be used, not just declared. */
    private val sources = dir.listFiles { f -> f.extension == "kt" }!!.map { f ->
        f.readLines().filterNot { l -> l.trimStart().let { it.startsWith("import ") || it.startsWith("//") || it.startsWith("*") || it.startsWith("/*") || Regex("^(private |internal )?fun ").containsMatchIn(it) } }.joinToString("\n")
    }
    private val shinyMerged = ".shiny" in File("src/main/java/app/pokihelp/feature/battle/PlannerScreen.kt").readText()

    @Test fun everyPieceOfTheOldStagesIsStillPlaced() {
        val pieces = listOf(
            "Battle in progress", "Team preview", "End this battle without saving", "\"Resume\"", "Your team", "Their team",
            "Make a team with at least", "Paste team", "Best of 3", "Start battle", "Tap a name for every guess.", "\"Lead\"", "Use these",
            "Bring and lead", "\"Set up\"", "Open Dex", "GuessTable(", "EarlierGamesCard(", "Next game", "End set", "saved", "SampleTag(",
            "SuggestedRow(", "pickLeadsText(", "BROKEN_LOG", "A saved battle couldn't be read.", "Couldn't read the saved battle.",
            "SETUP_HELP", "PREVIEW_HELP", "BATTLE_HELP", "End game", "TeamPickerRow(", "PasteSheet(", "SpeciesPickerSheet(",
        ) + (if (shinyMerged) listOf(".shiny") else emptyList())
        assertEquals(emptyList<String>(), pieces.filter { piece -> sources.none { piece in it } })
    }

    @Test fun noTableHelpersAreLeft() = assertFalse(sources.any { "tableColumn(" in it || "CELL_BETWEEN" in it })
}
