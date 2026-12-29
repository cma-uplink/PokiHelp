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
import app.pokihelp.feature.teams.copyText
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.SheetLinkRow
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Text
import app.pokihelp.core.designsystem.pokiType

/** The feedback sheet's title, and the Settings and what's-new rows that open it. */
const val SEND_FEEDBACK = "Send feedback"

/** Where it goes, and what goes with it. */
internal const val FEEDBACK_CAPTION = "Opens a public GitHub issue. You send it there, with a GitHub account. Problem adds your Android version and phone model."

/** Each choice's icon and short line under its label. */
private fun FeedbackKind.detail() = when (this) {
    FeedbackKind.PROBLEM -> "Something does not work"
    FeedbackKind.IDEA -> "Something you would like"
    FeedbackKind.LOVE_IT -> "Tell us what you like"
}

@Composable
private fun FeedbackIcon(kind: FeedbackKind) = when (kind) {
    FeedbackKind.PROBLEM -> PixelGlyph(Glyphs.problem, height = 14.dp, tint = MaterialTheme.colorScheme.onSurface)
    FeedbackKind.IDEA -> AppIcon(IconMeaning.Suggestions, null, size = AppIconSize.section)
    FeedbackKind.LOVE_IT -> PixelIcon(PixelIcons.starFilled, null, size = 16.dp, tint = Color.Unspecified, fine = false)
}

/**
 * "Send feedback": Problem, Idea or Love it. Each opens a new GitHub issue in the browser with its title prefix and the app
 * version ([feedbackUrl]); the person reads and sends it there. Choosing one closes the sheet first. With a [crashLog] on the
 * phone, Problem can take it along: off until the person turns it on.
 */
@Composable
fun FeedbackSheet(versionName: String, openIssue: (String) -> Unit, crashLog: String?, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = SEND_FEEDBACK) {
    var withLog by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        FeedbackKind.entries.forEach { kind ->
            SheetLinkRow(kind.label, kind.detail(), {
                onDismiss()
                openIssue(feedbackUrl(kind, versionName, Build.VERSION.RELEASE, Build.VERSION.SDK_INT, Build.MODEL, crashLog.takeIf { withLog }))
            }) { FeedbackIcon(kind) }
            if (kind == FeedbackKind.PROBLEM && crashLog != null) SwitchSettingRow("Add the last crash log", "Only to a problem", withLog) { withLog = it }
        }
        Text(FEEDBACK_CAPTION, Modifier.padding(top = 12.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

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
