package app.pokihelp.feature.typechart

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Phase 9: the type chart screen keeps every piece it showed before the new layout. */
class TypeChartStillPlacedTest {
    private val src = File("src/main/java/app/pokihelp/feature/typechart/TypeChartScreen.kt").readLines()
        .filterNot { val t = it.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }
        .joinToString("\n")

    @Test fun everythingTheLookupShowedIsStillPlaced() {
        for (piece in listOf("HelpInTopBar(TypeChartHelp)", "SegmentedControl(", "Damage taken by", "Damage dealt by",
            "Pick one or two types to see what hurts them.", "Pick a type to see what it hits hard.", "Pick up to 2 defending types",
            "Pick the attacking type", "TypePickTile(", "MaterialTheme.selection.fill", "MultiplierBadge(", "groupsShowSymbols("))
            assertTrue("TypeChartScreen lost $piece", piece in src)
    }

    @Test fun noSidewaysScrollIsLeftAndTheChartKeepsItsParts() {
        assertFalse("horizontalScroll(" in src)
        for (piece in listOf("Full chart", "Rows attack, columns defend. Tap a cell, row or column to trace it.", "stickyHeader(", "traceText(",
            "rowSpoken(", "Trace this row", "Legend(", "Super effective", "Not very effective", "No effect", "Neutral (blank)"))
            assertTrue("TypeChartScreen lost $piece", piece in src)
    }
}
