package app.pokihelp.core.designsystem

import app.pokihelp.feature.calc.DELETE_CALC_FAILED
import app.pokihelp.feature.calc.SAVE_CALC_FAILED
import app.pokihelp.feature.collection.COLLECTION_SAVE_FAILED
import app.pokihelp.feature.meta.COPIED_MESSAGE
import app.pokihelp.feature.teams.SAVE_FAILED_MESSAGE
import app.pokihelp.feature.teams.share.SCANNER_DOWNLOAD_FAILED
import app.pokihelp.feature.teams.share.SHARE_FAILED
import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec item 17: the snackbar host fires Success or Reject by what the message says; neutral news stays silent. */
class ResultFeedbackTest {
    @Test fun failuresReject() {
        for (m in listOf(
            SAVE_CALC_FAILED, DELETE_CALC_FAILED, COLLECTION_SAVE_FAILED, SAVE_FAILED_MESSAGE, SHARE_FAILED, SCANNER_DOWNLOAD_FAILED,
            app.pokihelp.feature.export.SAVE_FAILED, app.pokihelp.feature.tracker.SAVE_FAILED,
            "Couldn't copy to the clipboard", "Couldn't read the clipboard", "Couldn't save that setting. Try again.",
            "No app can share text", "No browser found. The report link is copied: paste it into a browser.", "This phone has no file picker.",
            "This set can't be written as Showdown text", "Calc can't use Pikachu yet", "Copy a Showdown team first, then tap Paste",
        )) assertEquals(m, Feedback.Reject, resultFeedback(m))
    }

    @Test fun doneThingsSucceed() {
        for (m in listOf(
            "Copied Pikachu's set", "Copied", COPIED_MESSAGE, "Saved to My Pokémon", "Added Pikachu to My Pokémon", "Team copied as Showdown text",
            "Calc saved", "Team sheet saved", "Image saved", "Backup saved.", "Backup saved, but 1 team couldn't be read and aren't in it.",
            "Restored 2 teams. 1 couldn't be read.", "Restored the version from 3 May.", "Used your Bulky set", "Added Protect to Pikachu",
        )) assertEquals(m, Feedback.Success, resultFeedback(m))
    }

    @Test fun neutralNewsIsSilent() {
        for (m in listOf(
            "Saved calc deleted", "Data updated", "Restoring…", "Nothing new to restore.", "No new teams.", "Deleted folder A. Its teams are in No folder.",
            "Removed Pikachu from My Pokémon", "This build is already in My Pokémon", "This version is the same as the team now.", "",
        )) assertEquals(m, null, resultFeedback(m))
    }
}
