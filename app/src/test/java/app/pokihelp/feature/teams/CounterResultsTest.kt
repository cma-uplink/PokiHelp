package app.pokihelp.feature.teams

import app.pokihelp.feature.teams.page.LIVE_GUESS_NOTE
import app.pokihelp.feature.teams.page.LIVE_SET_NOTE
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CounterResultsTest {
    // Imports and comments are not placements: strip them so a piece must be drawn or called.
    private val src = listOf("CounterScreen.kt", "CounterSheets.kt").flatMap { File("src/main/java/app/pokihelp/feature/teams/$it").readText().lines() }.filterNot { l ->
        val t = l.trim()
        t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")
    }.joinToString("\n")

    @Test fun theClosedSetSaysWhereItCameFrom() {
        assertEquals(LIVE_SET_NOTE, closedSetLabel(edited = false, fromUsage = true, setNote = LIVE_SET_NOTE))
        assertEquals(LIVE_GUESS_NOTE, closedSetLabel(false, true, LIVE_GUESS_NOTE))
        assertEquals("Most used set", closedSetLabel(false, true, MOST_USED_SET))
        assertEquals("Your build", closedSetLabel(edited = true, fromUsage = true, setNote = LIVE_SET_NOTE))
        assertEquals("Default build", closedSetLabel(false, false, null))
    }

    @Test fun theResultsKeepEveryPart() {
        for (piece in listOf("Change the threat", "DEFAULT_BUILD_NOTE", "Most used set", "Showdown", "Compare 2 items", "Without the stone: ", "Add a move",
            "Give it a damaging move", "SourceLine(", "GuessTag(", "This team has no Pokémon yet.", "SPEED_NOTE", "No result", "No Pokémon found",
            "takenVerdict(", "dealtVerdict(", "speedLine(", "calcInputsFor(", "Best counters"))
            assertTrue("CounterScreen lost $piece", piece in src)
    }
}
