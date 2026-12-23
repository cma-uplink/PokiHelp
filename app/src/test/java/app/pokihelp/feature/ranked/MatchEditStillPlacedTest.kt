package app.pokihelp.feature.ranked

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchEditStillPlacedTest {
    // Code only: import lines and comment lines don't count as "placed".
    private fun code(name: String) = File("src/main/java/app/pokihelp/feature/ranked/$name").readLines()
        .filterNot { l -> val t = l.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }.joinToString("\n")
    private val log = code("MatchLogScreen.kt")
    private val seasons = code("SeasonsScreen.kt")

    @Test fun addMatchKeepsEveryField() {
        for (piece in listOf("Their six at team preview", "Add their Pokémon", "Brought", "Leads", "Optional. Kept on this phone and in backups you make.",
            "Rating after the battle (optional)", "Opponent name", "Note: what won or lost it", "Delete this match", "The log is full", "Discard your changes to this match?",
            "BottomActionBar(")) assertTrue("MatchLogScreen lost $piece", piece in log)
        for (piece in listOf("No season running", "Log rating", "Add goal", "Weekly reminder", "Sundays at 18:00 with what is left to do.", "NOTIFICATIONS_OFF",
            "Open notification settings", "Other seasons", "seasonGoalParts(", "goalValueParts(", "Match log")) assertTrue("SeasonsScreen lost $piece", piece in seasons)
    }
}
