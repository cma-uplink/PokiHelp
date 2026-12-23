package app.pokihelp.feature.ranked

import app.pokihelp.core.data.BattleFormat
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

    @Test fun theStatsHeaderSaysWhatIsCounted() {
        assertEquals("Overall · Doubles · Rain Balance", statsContext(BattleFormat.DOUBLES, false, "Rain Balance"))
        assertEquals("Overall · All formats · All teams", statsContext(BattleFormat.DOUBLES, true, null))
        assertEquals("Overall · Singles · All teams", statsContext(BattleFormat.SINGLES, false, null))
    }

    @Test fun bothScreensShareTheEmptyState() {
        assertEquals("No matches yet", NO_MATCHES_TITLE); assertEquals("Log a match after you play, or use the battle tracker.", NO_MATCHES_BODY)
        assertTrue("NO_MATCHES_BODY" in log && "NO_MATCHES_BODY" in stats)
    }

    @Test fun theLogAndStatsKeepEveryPart() {
        for (piece in listOf("All formats", "headerText(", "nearCapText(", "Couldn't read the log. Nothing was changed.", "unreadable, kept as they are", "MatchTeamRow(",
            "Add match", "Season goals", "Track a battle", "TRACKER_READY", "matchTeamLine(")) assertTrue("MatchLogScreen lost $piece", piece in log)
        for (piece in listOf("HelpInTopBar(StatsHelp)", "By team", "By team version", "Worst matchups", "Their Pokémon", "My leads", "Their leads", "Small sample",
            "Shows once you have met a Pokémon at team preview", "WORST_MIN_GAMES", "or more times.", "Versions come from the team's history.")) assertTrue("MatchStatsScreen lost $piece", piece in stats)
    }
}
