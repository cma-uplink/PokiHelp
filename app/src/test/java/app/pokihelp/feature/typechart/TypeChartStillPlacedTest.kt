package app.pokihelp.feature.typechart

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 9: the type chart screen keeps every piece it showed before the new layout. */
class TypeChartStillPlacedTest {
    private val src = File("src/main/java/app/pokihelp/feature/typechart/TypeChartScreen.kt").readLines()
        .filterNot { val t = it.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }
        .joinToString("\n")

    @Test fun everythingTheLookupShowedIsStillPlaced() {
        for (piece in listOf("HelpInTopBar(TypeChartHelp)", "SegmentedControl(", "Pick one or two types", "Pick up to four types",
            "\"Clear\"", "defendingGroups(", "attackingGroups(", "defendWord(", "strikeWord(", "TypeChip(type)", "types.forEach { TypeChip(it) }", "Show \$type moves", "Best of the chosen types counts", "TypeMovesDialog("))
            assertTrue("TypeChartScreen lost $piece", piece in src)
    }

    @Test fun noSidewaysScrollIsLeftAndTheChartKeepsItsParts() {
        assertFalse("horizontalScroll(" in src)
        for (piece in listOf("Full chart", "Attack from the left", "traceText(", "matrixCellAt(", "rowSpoken(", "Trace this row", "chartTone("))
            assertTrue("TypeChartScreen lost $piece", piece in src)
    }
}
