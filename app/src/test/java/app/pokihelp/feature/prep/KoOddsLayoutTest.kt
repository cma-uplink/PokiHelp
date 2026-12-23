package app.pokihelp.feature.prep

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KoOddsLayoutTest {
    // Imports and comments are not placements: strip them so a piece must be drawn or called.
    private val src = File("src/main/java/app/pokihelp/feature/prep/KoOddsScreen.kt").readText().lines().filterNot { l ->
        val t = l.trim()
        t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")
    }.joinToString("\n")

    @Test fun theResultPinsOnlyWhereThereIsRoom() {
        assertTrue(koResultPinned(800f, 1f)); assertTrue(koResultPinned(800f, 1.3f))
        assertFalse(koResultPinned(640f, 1.3f)); assertFalse(koResultPinned(500f, 1f))
    }

    @Test fun koOddsKeepsEveryPart() {
        for (piece in listOf("Target", "From your calc", "Turn 1", "No attacks this turn.", "accuracy · ", "Add attack", "Add partner attack", "Turn 2: same as turn 1",
            "Count crits", "Count accuracy", "Spread moves hit one target", "Full damage: the other target fainted, protects or is immune", "Intimidate", "Start HP %",
            "End of each turn", "Leftovers", "Grassy Terrain", "Sand", "doesn't hurt", "Pick a damaging move: add an attack to turn 1.", "HonestyNote(PREP_ERROR)",
            "oddsNotes(", "turnLine(", "Uses the calc's damage rules")) assertTrue("KoOddsScreen lost $piece", piece in src)
    }
}
