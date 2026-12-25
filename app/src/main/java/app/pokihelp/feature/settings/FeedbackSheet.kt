package app.pokihelp.feature.settings

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import app.pokihelp.AppIdentity
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.feature.teams.copyText
import kotlinx.coroutines.launch

/** The feedback sheet's title, and the Settings and what's-new rows that open it. */
const val SEND_FEEDBACK = "Send feedback"

/** Each choice's icon and short line under its label. */
private fun FeedbackKind.detail() = when (this) {
    FeedbackKind.PROBLEM -> "Something is broken or wrong"
    FeedbackKind.IDEA -> "Something you'd like added"
    FeedbackKind.LOVE_IT -> "Something you enjoy"
}

private fun FeedbackKind.icon() = when (this) {
    FeedbackKind.PROBLEM -> PixelIcons.warn
    FeedbackKind.IDEA -> PixelIcons.sparkle
    FeedbackKind.LOVE_IT -> PixelIcons.starFilled
}

/**
 * "Send feedback": Problem, Idea or Love it. Each opens a new GitHub issue in the browser with its title prefix and the app
 * version ([feedbackUrl]); the person reads and sends it there. Choosing one closes the sheet first (see [ActionSheet]).
 */
@Composable
fun FeedbackSheet(versionName: String, openIssue: (String) -> Unit, onDismiss: () -> Unit) = ActionSheet(
    SEND_FEEDBACK,
    FeedbackKind.entries.map { kind ->
        SheetAction(kind.label, kind.icon(), kind.detail()) {
            openIssue(feedbackUrl(kind, versionName, Build.VERSION.RELEASE, Build.VERSION.SDK_INT, Build.MODEL))
        }
    },
    onDismiss,
)

/**
 * Opens a GitHub issue link in the browser; with no browser, copies it and says so through [onMessage]. Remember it where
 * it outlives the sheet that calls it (the sheet closes before the link opens), so the copy is never cancelled.
 */
@Composable
fun rememberIssueOpener(onMessage: (String) -> Unit): (String) -> Unit {
    val uri = LocalUriHandler.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val say by rememberUpdatedState(onMessage)
    return remember(uri, clipboard, scope) {
        { url ->
            if (runCatching { uri.openUri(url) }.isFailure) scope.launch {
                runCatching { copyText(clipboard, "${AppIdentity.APP_NAME} feedback", url) }
                say("No browser found. The feedback link is copied: paste it into a browser.")
            }
        }
    }
}
