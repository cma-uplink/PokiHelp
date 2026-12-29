package app.pokihelp.feature.ranked

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchEditStillPlacedTest {
    // Code only: import lines and comment lines don't count as "placed".
    private fun code(name: String) = File("src/main/java/app/pokihelp/feature/ranked/$name").readLines()
        .filterNot { l -> val t = l.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }.joinToString("\n")
    private val edit = code("MatchEditScreen.kt")
    private val seasons = code("SeasonsScreen.kt")

    @Test fun addMatchKeepsEveryField() {
        for (piece in listOf("Rating after", "OPP_NAME_MAX", "MATCH_NOTE_MAX", "Paste", "FULL_DROPS_OLDEST", "FULL_TOO_OLD", "DiscardDialog(", "bringLine(", "BottomActionBar("))
            assertTrue("MatchEditScreen lost $piece", piece in edit)
        for (piece in listOf("Log rating", "Add goal", "reminder", "NOTIFICATIONS_OFF", "Other seasons", "Match log", "goalProgress("))
            assertTrue("SeasonsScreen lost $piece", piece in seasons)
    }
}
