package app.pokihelp.feature.ranked

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RankedHeadersTest {
    // Code only: import lines and comment lines don't count as "placed".
    private fun code(name: String) = File("src/main/java/app/pokihelp/feature/ranked/$name").readLines()
        .filterNot { l -> val t = l.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }.joinToString("\n")
    private val log = code("MatchLogScreen.kt")
    private val stats = code("MatchStatsScreen.kt")

    @Test fun bothScreensShareTheEmptyState() {
        assertEquals("No matches yet", NO_MATCHES_TITLE); assertEquals("Add one, or track a battle", NO_MATCHES_BODY)
        assertTrue("NO_MATCHES_BODY" in log && "NO_MATCHES_BODY" in stats)
    }

    @Test fun theLogAndStatsKeepEveryPart() {
        for (piece in listOf("Couldn't read the log. Nothing was changed.", "unreadable, kept as they are", "nearCapText(", "summaryText(", "Add match", "TRACKER_READY", "AFTER_LOSS", "All teams"))
            assertTrue("MatchLogScreen lost $piece", piece in log)
        for (piece in listOf("StatsHelp", "All formats", "By team", "Worst matchups", "My leads", "Their leads", "Small sample", "WORST_MIN_GAMES", "versionStats("))
            assertTrue("MatchStatsScreen lost $piece", piece in stats)
    }
}
