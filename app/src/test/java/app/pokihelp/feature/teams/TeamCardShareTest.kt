package app.pokihelp.feature.teams

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The owner (2026-12-26): a team card's long press offers Share, with the team page's share choices. */
class TeamCardShareTest {
    private val source = File("src/main/java/app/pokihelp/feature/teams/TeamsScreen.kt").readText()

    @Test fun theLongPressOffersTheFullShareSheet() {
        assertTrue(source.contains("SheetAction(\"Share\", Glyphs.external.icon) { onShare(id) }"))
        assertTrue(source.contains("SheetAction(\"Share picture\", Glyphs.picture.icon) { onSharePicture(id) }")) // the app's own team card, one tap
        assertFalse(source.contains("SheetAction(\"Export\""))
        assertTrue(source.contains("TeamEditorWithShare(team, data, say)"))
        assertTrue(source.contains("ActionSheet(\"Share \${team.name.ifBlank { \"team\" }}\", shareActions("))
    }

    @Test fun shareActionsKeepEveryWayToShare() {
        val labels = shareActions({}, {}, {}, {}, {}).map { it.label }
        assertTrue(labels.containsAll(listOf("Copy Showdown text", "Copy team code", "Share as text", "Share as image", "Show QR code")))
    }
}
