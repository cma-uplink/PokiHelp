package app.pokihelp.feature.teams.page

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same scan as TeamPageLogicTest.everyPieceOfTheOldEditorIsStillPlaced: placed lines, not definitions, imports or comments. */
private fun placed(dir: String) = File(dir).listFiles()!!.filter { it.extension == "kt" }.flatMap { f -> f.readLines().map { it.trim() } }
    .filterNot { it.startsWith("import ") || it.startsWith("*") || it.startsWith("/") || "fun " in it.substringBefore("(") }

private const val PAGE = "src/main/java/app/pokihelp/feature/teams/page"
private const val BRAINUI = "src/main/java/app/pokihelp/feature/teams/brainui"

class SetBuilderPiecesTest {
    @Test fun everySetBuilderPieceIsStillPlaced() {
        val lines = placed(PAGE)
        val pieces = listOf(
            "slotLook(", "megaAbilityLabel(", "onShiny(", "LocalSlotShiny provides", "LocalSlotShiny.current(", // Mega and shiny
            "onKeep(", "SetMoveRows(", "stoneNote", "itemsForSlot(", "WhichMegaDialog(", "ReplaceMoveDialog(", "SlotTipsBody(", "SetCheckBody(", "MakeSpreadPart(", "TuneSetSheet(", // locks, stones, 2+ Megas, tips, check, spread, the one way to tune
        )
        assertEquals(emptyList<String>(), pieces.filter { p -> lines.none { p in it } })
        assertTrue("sources.LoadSets(slot, data)" in File("$PAGE/PokemonSheet.kt").readText()) // the on-open fetch stays in the editor
        assertTrue("LoadSheetSets(slot, data)" in File("$PAGE/SlotSources.kt").readText())
    }

    @Test fun theTipsCardKeepsEveryPart() {
        val text = File(BRAINUI).listFiles()!!.filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        val parts = listOf("Popular set", "Your set vs popular", "tournamentHeadline(", "tournamentMoveLine(", "Why players use it", "GuessTag(",
            "Tips are the app's reading of this team.", "tipsSources(", "DataSourceLine(", "NO_USAGE_TEXT", "Show 3 options", "Rebuild from scratch", "useAll(")
        assertEquals(emptyList<String>(), parts.filter { it !in text })
    }

    /** Global Constraints, layout: fillMaxHeight only where the parent's height is bounded (phase 1 regression). */
    @Test fun fillMaxHeightOnlyUnderABoundedParent() {
        val bad = listOf(PAGE, BRAINUI).flatMap { d -> File(d).listFiles()!!.filter { it.extension == "kt" } }.flatMap { f ->
            val src = f.readText()
            f.readLines().filter { ".fillMaxHeight()" in it && "// bounded:" !in it && "IntrinsicSize" !in src }.map { "${f.name}: ${it.trim()}" }
        }
        assertEquals(emptyList<String>(), bad)
    }

    @Test fun everyPickerIsPlaced() {
        val src = File("$PAGE/PokemonSheet.kt").readText()
        assertEquals(emptyList<String>(), listOf("SetMoveSheet(", "SetItemSheet(", "SetNatureSheet(", "AbilityPart(", "pickerUsage(", "SuggestedItems(").filter { it !in src })
    }
}
