package app.pokihelp.core.designsystem

import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarVisuals
import app.pokihelp.core.designsystem.components.ResultVisuals
import app.pokihelp.core.designsystem.components.firstShowing
import app.pokihelp.core.designsystem.components.snackbarFeedback
import app.pokihelp.feature.calc.DELETE_CALC_FAILED
import app.pokihelp.feature.calc.MAX_SAVED_CALCS
import app.pokihelp.feature.calc.SAVE_CALC_FAILED
import app.pokihelp.feature.collection.COLLECTION_SAVE_FAILED
import app.pokihelp.feature.meta.COPIED_MESSAGE
import app.pokihelp.feature.meta.UNUSABLE_MESSAGE
import app.pokihelp.feature.ranked.FULL_TOO_OLD
import app.pokihelp.feature.teams.SAVE_FAILED_MESSAGE
import app.pokihelp.feature.backup.TOO_MUCH_SAVED
import app.pokihelp.feature.teams.share.SCANNER_DOWNLOAD_FAILED
import app.pokihelp.feature.teams.share.SHARE_FAILED
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Spec item 17: a result bar carries its outcome ([ResultVisuals]); a plain one falls back to its wording, where a failure
 * can never play Success. Neutral news stays silent.
 */
class ResultFeedbackTest {
    @Test fun failuresReject() {
        for (m in listOf(
            SAVE_CALC_FAILED, DELETE_CALC_FAILED, COLLECTION_SAVE_FAILED, SAVE_FAILED_MESSAGE, SHARE_FAILED, SCANNER_DOWNLOAD_FAILED,
            app.pokihelp.feature.export.SAVE_FAILED, app.pokihelp.feature.tracker.SAVE_FAILED, TOO_MUCH_SAVED, FULL_TOO_OLD, UNUSABLE_MESSAGE,
            "Saved calcs are full ($MAX_SAVED_CALCS). Delete one first.", "That fix no longer fits the team.",
            "Couldn't copy to the clipboard", "Couldn't read the clipboard", "Couldn't save that setting. Try again.",
            "No app can share text", "No browser found. The report link is copied: paste it into a browser.", "This phone has no file picker.",
            "This set can't be written as Showdown text", "Calc can't use Pikachu yet", "Copy a Showdown team first, then tap Paste",
            "Backup saved, but 1 team couldn't be read and aren't in it.",
        )) assertEquals(m, Feedback.Reject, resultFeedback(m))
    }

    @Test fun doneThingsSucceed() {
        for (m in listOf(
            "Copied Pikachu's set", "Copied", COPIED_MESSAGE, "Saved to My Pokémon", "Added Pikachu to My Pokémon", "Team copied as Showdown text",
            "Calc saved", "Team sheet saved", "Image saved", "Backup saved.", "Restored the version from 3 May.", "Used your Bulky set",
            "Added Protect to Pikachu",
        )) assertEquals(m, Feedback.Success, resultFeedback(m))
    }

    @Test fun neutralAndMixedNewsIsSilent() {
        for (m in listOf(
            "Saved calc deleted", "Data updated", "Restoring…", "Nothing new to restore.", "No new teams.", "Deleted folder A. Its teams are in No folder.",
            "Removed Pikachu from My Pokémon", "This build is already in My Pokémon", "This version is the same as the team now.", "",
            "Everything in your teams is already here.", "Restored 2 teams. 1 couldn't be read.", "Meta data is up to date",
        )) assertEquals(m, null, resultFeedback(m))
    }

    /** Every message-like string in the feature and shell code: if it is worded like a failure, the fallback never says Success. */
    @Test fun noFailureWordedMessageEverPlaysSuccess() {
        val roots = listOf(File("src/main/java/app/pokihelp/feature"), File("src/main/java/app/pokihelp/ui"))
        roots.forEach { assertTrue(it.isDirectory) }
        val literal = Regex(""""((?:[^"\\\n]|\\.)*)"""")
        val failureWorded = Regex("""(?i)\b(couldn['’]?t|can['’]t|cannot|failed|fails?|full|too much|too many|too big|nothing|not|no longer|no room|isn['’]t|aren['’]t|doesn['’]t|didn['’]t|wasn['’]t|error|unable|missing)\b""")
        val messages = roots.flatMap { r -> r.walkTopDown().filter { it.extension == "kt" }.toList() }
            .flatMap { f -> literal.findAll(f.readText()).map { it.groupValues[1] }.toList() }
            .filter { it.length > 8 && it.first().isUpperCase() && ' ' in it }
        assertTrue("the scan found the messages", messages.size > 200)
        val wrong = messages.filter { failureWorded.containsMatchIn(it) && resultFeedback(it) == Feedback.Success }
        assertTrue("failure-worded messages that would play Success: $wrong", wrong.isEmpty())
    }

    @Test fun anExplicitOutcomeWinsOverTheWording() {
        assertEquals(Feedback.Reject, snackbarFeedback(ResultVisuals("Backup saved.", ResultKind.Failure)))
        assertEquals(null, snackbarFeedback(ResultVisuals("Copied", ResultKind.Neutral)))
        assertEquals(Feedback.Success, snackbarFeedback(ResultVisuals("Something", ResultKind.Success)))
        assertEquals(Feedback.Reject, snackbarFeedback(plain(TOO_MUCH_SAVED)))
        assertNotEquals(Feedback.Success, snackbarFeedback(plain("Saved calcs are full (50). Delete one first.")))
    }

    @Test fun aBarWithAnActionStaysLongerAndThenLeaves() {
        assertEquals(SnackbarDuration.Short, ResultVisuals("a", ResultKind.Neutral).duration)
        assertEquals(SnackbarDuration.Long, ResultVisuals("a", ResultKind.Neutral, actionLabel = "Undo").duration)
        assertFalse(ResultVisuals("a", ResultKind.Neutral).withDismissAction)
    }

    @Test fun aBarBlipsOnceEvenIfTheHostComesBack() {
        val bar = FakeData(plain("Copied"))
        assertTrue(firstShowing(bar))
        assertFalse("the host left and came back while the same bar shows", firstShowing(bar))
        assertTrue("a new bar with the same words blips again", firstShowing(FakeData(plain("Copied"))))
    }

    private fun plain(m: String) = object : SnackbarVisuals {
        override val message = m
        override val actionLabel: String? = null
        override val withDismissAction = false
        override val duration = SnackbarDuration.Short
    }

    private class FakeData(override val visuals: SnackbarVisuals) : SnackbarData {
        override fun performAction() {}
        override fun dismiss() {}
    }
}
