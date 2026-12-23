package app.pokihelp.feature.tracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

/** Guard: nothing the live calcs show today was dropped by the restyle. */
class TrackerCalcsPlacedTest {
    private val dir = File("src/main/java/app/pokihelp/feature/tracker")

    /** Every tracker source without imports, comments and function declaration lines, so a piece must be used, not just declared. */
    private val sources = dir.listFiles { f -> f.extension == "kt" }!!.map { f ->
        f.readLines().filterNot { l -> l.trimStart().let { it.startsWith("import ") || it.startsWith("//") || it.startsWith("*") || it.startsWith("/*") || Regex("^(private |internal )?fun ").containsMatchIn(it) } }.joinToString("\n")
    }

    @Test fun everyPieceOfTheOldCalcsIsStillPlaced() {
        val pieces = listOf(
            "ENGINE_ERROR", "NoUsageNote(", "StatusWarnings(", "PixelProgressBar(", "Nothing to compare: one side has no Pokémon out.",
            "\"Updating\"", "0.45f", "MatchupSheet(", "pairSpoken(", "firstRead(", "ConfidenceDots(", "koText(", "hitsText(", "damageText(",
            "CHARGES", "Hide live calcs", "Show live calcs", "SourceRow(", "moveName(", "no known hit", "pairForms(",
        )
        assertEquals(emptyList<String>(), pieces.filter { piece -> sources.none { piece in it } })
    }

    @Test fun theTableAndCellsAreGone() = assertFalse(sources.any { "TableRow(" in it || "MatchupCell(" in it })
}
