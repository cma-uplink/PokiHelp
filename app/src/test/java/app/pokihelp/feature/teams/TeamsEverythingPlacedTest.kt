package app.pokihelp.feature.teams

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Teams list keeps every action and state it had before the 0.51 redesign, in the words of its boards. */
class TeamsEverythingPlacedTest {
    private fun src(path: String) = File("src/main/java/app/pokihelp/$path").readText()
    private val card = src("core/designsystem/components/TeamCard.kt")
    private val all = src("feature/teams/TeamsScreen.kt") + src("feature/teams/TeamDataUi.kt") + src("feature/teams/NameDialog.kt") + card

    @Test fun everythingIsPlaced() {
        for (s in listOf(
            "\"New team\"", "\"New\"", "\"Best 6\"", "\"Paste\"", "\"Paste team\"", "\"More: \"", "\"Rename\"", "\"Duplicate\"", "\"Move to folder\"",
            "\"Delete\"", "actionLabel = \"Undo\"", "Rename folder", "\"Delete folder\"",
            "\"Its team stays\"", "teams stay\"", "couldn't be read. They're kept as is.", 
            "\"Build a team of six, or paste one from Showdown, and see its weak spots.\"", "Takes the team out", "\"1 team\"", " teams\"",
            "\"Options for ", "\"Folder options\"", "\"Untitled team\"", "\"Teams couldn't be read\"", "shortenKeepingTail(", "\"Build the best 6\"",
            "EMPTY_SLOT_NAME",
        )) assertTrue(s, s in all)
        assertFalse("PixelShapes.c6" in card)
    }
}
