package app.pokihelp.feature.prep

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddGoalLayoutTest {
    // Imports and comments are not placements: strip them so a piece must be drawn or called.
    private val src = File("src/main/java/app/pokihelp/feature/prep/OptimizerScreen.kt").readText().lines().filterNot { l ->
        val t = l.trim()
        t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")
    }.joinToString("\n")

    @Test fun threeThreatsARowUntilALongNameNeedsTwo() {
        assertEquals(3, threatGridColumns(328f, 50f)) // 360 dp sheet: 3 × 100 + 12 = 312
        assertEquals(2, threatGridColumns(328f, 80f)) // 1.3× text
        assertEquals(3, threatGridColumns(379f, 60f))
    }

    @Test fun theTwoSmallChoicesShareARowWhenTheyFit() {
        assertTrue(twoChoicesShareRow(379f, 1f)); assertFalse(twoChoicesShareRow(328f, 1.3f))
    }

    @Test fun theSheetKeepsEveryPart() {
        for (piece in listOf("Add goal", "Survive a hit", "KO a Pokémon", "Outspeed", "Top threats", "Custom", "ThreatGrid(", "liveSetNote(", "BestSourceLine(", "Choose Pokémon",
            "Max Atk", "Max SpA", "Bulky", "No SP", "Item: ", "Their move: ", "My move: ", "1 hit", "2 hits", "Always", "15 of 16 rolls", "Guaranteed", "50% or more",
            "Max speed", "Target Speed", "Tailwind", "Scarf", "Trick Room", "Trick Room: the goal is to be slower.", "Must", "Every plan meets it, or there is no plan.",
            "goalLabel(")) assertTrue("OptimizerScreen lost $piece", piece in src || piece in presets)
        assertFalse("ThreatChips(" in src)
    }

    // The preset names live in the Preset enum, which may sit in another file of the package.
    private val presets = File("src/main/java/app/pokihelp/feature/prep").listFiles { f -> f.extension == "kt" }!!.joinToString("\n") { it.readText() }
}
