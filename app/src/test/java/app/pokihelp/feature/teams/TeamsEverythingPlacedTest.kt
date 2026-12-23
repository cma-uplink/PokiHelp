package app.pokihelp.feature.teams

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Frame 30: the Teams list keeps every word, sheet and state it had before the redesign. */
class TeamsEverythingPlacedTest {
    private fun src(path: String) = File("src/main/java/app/pokihelp/$path").readText()
    private val card = src("core/designsystem/components/TeamCard.kt")
    private val all = src("feature/teams/TeamsScreen.kt") + src("feature/teams/TeamDataUi.kt") + card

    @Test fun everythingIsPlaced() {
        for (s in listOf(
            "\"New team\"", "\"New\"", "\"Best 6\"", "\"Paste\"", "\"Paste team\"", "\"More: \"", "\"Rename\"", "\"Duplicate\"", "\"Move to folder\"",
            "\"Delete\"", "\"You can undo it right after.\"", "\"Rename folder\"", "\"Delete folder\"",
            "\"Its teams move to No folder. You can undo it right after.\"", "couldn't be read. They are kept and not changed.", "\"No teams yet\"",
            "\"Build a team of six, or paste one from Showdown, and see its weak spots.\"", "\"My teams\"", "\"No folder\"", "\"1 team\"", " teams\"",
            "\"Options for ", "\"Options for folder ", "\"Untitled team\"", "\"Teams couldn't be read\"", "shortenKeepingTail(", "IconMeaning.BestSix",
            "EMPTY_SLOT_NAME",
        )) assertTrue(s, s in all)
        assertFalse("PixelShapes.c6" in card)
    }
}
