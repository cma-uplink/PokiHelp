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
        for (piece in listOf("Pick a version to compare with, or compare with now", "Compare now", "Some earlier versions couldn't be read.", "No versions yet",
            "Teams couldn't be read", "Team not found", "starFilled", "IconMeaning.Restore", "Make this the current team.",
            "Give this version a name so it is easy to find.", "Name this version", "Remove name", "spokenArrows(", "versionTitle(", "versionLine(", "versionDays("))
            assertTrue("HistoryScreen lost $piece", piece in src)
    }
}
