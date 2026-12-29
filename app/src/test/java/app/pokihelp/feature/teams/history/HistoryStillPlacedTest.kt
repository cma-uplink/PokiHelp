package app.pokihelp.feature.teams.history

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryStillPlacedTest {
    // Imports and comments are not placements: strip them so a piece must be drawn or called.
    private val src = File("src/main/java/app/pokihelp/feature/teams/history/HistoryScreen.kt").readText().lines().filterNot { l ->
        val t = l.trim()
        t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")
    }.joinToString("\n")

    @Test fun historyKeepsEveryPart() {
        for (piece in listOf("Pick a version to compare with", "Compare with now", "Compare with another version", "Some earlier versions couldn't be read.", "No versions yet",
            "Teams couldn't be read", "Team not found", "\"Restore\"", "Name this version", "emptyError = null", "spokenArrows(", "versionDays(", "undoRestore("))
            assertTrue("HistoryScreen lost $piece", piece in src)
    }
}
