package app.pokihelp.feature.tracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Guard: nothing the board shows today was dropped by the restyle. */
class TrackerBoardPlacedTest {
    private val dir = File("src/main/java/app/pokihelp/feature/tracker")

    /** Every tracker source without imports, comments and function declaration lines, so a piece must be used, not just declared. */
    private val sources = dir.listFiles { f -> f.extension == "kt" }!!.map { f ->
        f.readLines().filterNot { l -> l.trimStart().let { it.startsWith("import ") || it.startsWith("//") || it.startsWith("*") || it.startsWith("/*") || Regex("^(private |internal )?fun ").containsMatchIn(it) } }.joinToString("\n")
    }
    private val shinyMerged = ".shiny" in File("src/main/java/app/pokihelp/feature/battle/PlannerScreen.kt").readText()

    @Test fun everyPieceOfTheOldBoardIsStillPlaced() {
        val pieces = listOf(
            "side is open. Log a Switch.", "monSpoken(", "\"yours\"", "\"theirs\"", "FaintedWord(", "HpMeter(", "ItemIcon(", "ConfidenceDots(",
            "topWord(", "StatusLine(", "SkeletonBlock(", "MonList(", "MonSheet(", "FieldSheet(", "fieldSummary(", "Change it", "MISFIT_TEXT",
            "s.gameNumber", "SubHeading(\"Turn", "ProSwitchBar(", "EndGameSheet(", "breakAfterHyphen(",
        ) + (if (shinyMerged) listOf("shiny =") else emptyList())
        assertEquals(emptyList<String>(), pieces.filter { piece -> sources.none { piece in it } })
    }

    @Test fun tilesDropTheSidePrefix() = assertFalse(sources.any { "\"Yours · \"" in it || "\"Theirs · \"" in it })

    /** JVM tests cannot see layout: side by side (Singles, tablets) the two sides share one height, so a guess line under theirs leaves no gap under yours. */
    @Test fun sidesBesideEachOtherShareOneHeight() {
        val grid = File(dir, "TrackerMons.kt").readText().substringAfter("internal fun MonGrid(").substringBefore("private val TILE_PAD_H")
        assertTrue(Regex("""if \(beside\) Row\(Modifier\.fillMaxWidth\(\)\.height\(IntrinsicSize\.Min\)""").containsMatchIn(grid))
        assertTrue("fill = true" in grid)
    }
}
