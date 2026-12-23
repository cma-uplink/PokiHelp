package app.pokihelp.feature.teams

import app.pokihelp.feature.teams.page.LIVE_GUESS_NOTE
import app.pokihelp.feature.teams.page.LIVE_SET_NOTE
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CounterResultsTest {
    // Imports and comments are not placements: strip them so a piece must be drawn or called.
    private val src = File("src/main/java/app/pokihelp/feature/teams/CounterScreen.kt").readText().lines().filterNot { l ->
        val t = l.trim()
        t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")
    }.joinToString("\n")

    @Test fun theClosedSetSaysWhereItCameFrom() {
        assertEquals(LIVE_SET_NOTE, closedSetLabel(edited = false, fromUsage = true, setNote = LIVE_SET_NOTE))
        assertEquals(LIVE_GUESS_NOTE, closedSetLabel(false, true, LIVE_GUESS_NOTE))
        assertEquals("Most used set", closedSetLabel(false, true, MOST_USED_SET))
        assertEquals("Your build", closedSetLabel(edited = true, fromUsage = true, setNote = LIVE_SET_NOTE))
        assertEquals("Default build", closedSetLabel(false, false, null))
        assertEquals("Most used set: Charizardite Y, Drought, Modest", closedSetLine("Most used set", "Charizardite Y", "Drought", "Modest"))
    }

    @Test fun natureAndStatPointsShareARowWhenTheyFit() {
        assertTrue(natureAndSpShareRow(355f, 1f)); assertTrue(natureAndSpShareRow(304f, 1f)); assertFalse(natureAndSpShareRow(304f, 1.3f))
    }

    @Test fun theResultsKeepEveryPart() {
        for (piece in listOf("Change the threat", "Your build. The verdicts below use it.", "DEFAULT_BUILD_NOTE", "Top set", "Reset build", "Showdown", "Copy or paste a Showdown set",
            "Compare 2 items", "Stop comparing items", "Without the stone: ", "Stat Points", "Add a move", "Give it a damaging move to see what it does to your team.",
            "SourceLine(", "GuessTag(", "This team has no Pokémon yet.", "SPEED_NOTE", "Open full calc", "No result", "Top items", "Sample items", "Copy this set",
            "Paste a set", "No Pokémon found in the text.", "takenVerdict(", "dealtVerdict(", "speedLine(", "MoveListHeader("))
            assertTrue("CounterScreen lost $piece", piece in src)
    }
}
