package app.pokihelp.feature

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * UI audit cleanup (uxfix): A1 gold is the one primary button, so no feature screen draws its own gold selection; A7 a filter
 * chip's remove mark is the ink close glyph, and a disabled Undo is a bare faint glyph with no tile.
 */
class UxFixSelectionScanTest {
    private val root = File("src/main/java/app/pokihelp")
    private fun featureFiles() = listOf(File(root, "feature"), File(root, "ui")).flatMap { d -> d.walkTopDown().filter { it.extension == "kt" }.toList() }
    private fun code(f: File) = f.readLines().filterNot { val t = it.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }

    @Test fun noFeatureDrawsTheOldGoldSelectionEdge() {
        assertEquals(emptyList<String>(), featureFiles().filter { f -> code(f).any { "SelectedEdge(" in it } }.map { it.name })
    }

    @Test fun selectedStatesUseTheSelectionInkNotGold() {
        val files = listOf(
            "feature/speed/SpeedScreen.kt", "feature/speed/StatPicker.kt", "feature/prep/OptimizerScreen.kt", "feature/teams/TeamSheets.kt",
            "feature/teams/page/PickerSheet.kt", "feature/calc/SideSwitch.kt", "feature/promode/ProSwitchBar.kt", "feature/tracker/TrackerScreen.kt", "feature/calc/ItemSwaps.kt",
        )
        for (path in files) {
            val src = code(File(root, path))
            assertTrue("$path still fills a selection with gold", src.none { "primaryContainer" in it })
            assertTrue("$path does not use the selection look", src.any { "MaterialTheme.selection" in it })
        }
        // Traced axis tiles, picked cells, matchup picks and the chosen square: an ink edge, not the primary (gold at night).
        for (path in listOf("feature/typechart/TypeChartScreen.kt", "feature/battle/MatchupGridCard.kt")) {
            assertTrue("$path still frames a selection in primary", code(File(root, path)).none { "colorScheme.primary)" in it || "c.primary" in it })
        }
    }

    @Test fun filterChipsRemoveWithTheInkClose() {
        val red = Regex("""PixelFilterChip\(.*PixelIcons\.cross""")
        val offenders = featureFiles().filter { f -> code(f).any { red.containsMatchIn(it) } }.map { it.name }
        assertEquals(emptyList<String>(), offenders)
        assertTrue(code(File(root, "feature/meta/TourLibraryUi.kt")).none { "PixelIcons.cross" in it })
    }

    @Test fun aDisabledUndoHasNoTile() {
        val src = code(File(root, "feature/teams/history/HistoryBar.kt")).joinToString("\n")
        val off = src.substringAfter("if (!enabled) {").substringBefore("return")
        assertTrue("ArtGlyph(icon, enabled = false)" in off)
        assertTrue("size(48.dp)" in off)
        assertTrue("PixelSurface(" !in off)
    }
}
