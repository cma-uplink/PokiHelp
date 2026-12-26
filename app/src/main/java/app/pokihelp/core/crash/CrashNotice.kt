package app.pokihelp.core.crash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.AppIdentity
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoImage
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.settings.ISSUES_URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The pop-up's title. */
val CRASH_NOTICE_TITLE get() = "${AppIdentity.APP_NAME} closed unexpectedly"

/** What the pop-up says was kept, and that nothing went out. */
const val CRASH_NOTICE_BODY = "A crash log was saved on this phone: the time, app and Android versions, phone model and where the app stopped. Nothing was sent."

/** What Report bug does. */
const val CRASH_NOTICE_REPORT = "Report bug opens a GitHub issue with the log filled in. You read it and send it yourself. Needs a GitHub account."

/** The prefilled GitHub issue for a crash log. */
fun crashReportUrl(log: String): String = crashIssueUrl(ISSUES_URL, log)

/**
 * After a crash, once on the next launch: "<app> closed unexpectedly" with Report bug (the GitHub issue flow, the log filled
 * in) and Not now. Shows once per crash log: it counts as seen as soon as it opens, so a second crash at start can't loop it.
 * Reads one small file off the main thread; nothing in previews and screenshot tests.
 */
@Composable
fun CrashNoticeHost(openIssue: (String) -> Unit) {
    if (LocalInspectionMode.current) return
    val context = LocalContext.current
    val store = remember(context) { CrashLogStore(crashDir(context.applicationContext)) }
    // The file name, so a rotation keeps the pop-up open (the log was already marked seen) and reads it again.
    var shown by rememberSaveable { mutableStateOf<String?>(null) }
    var log by remember { mutableStateOf<CrashLog?>(null) }
    LaunchedEffect(store) {
        log = withContext(Dispatchers.IO) {
            val keep = shown
            if (keep != null) store.latest()?.takeIf { it.name == keep } else store.unseen()?.also(store::markSeen)
        }
        shown = log?.name
    }
    val l = log ?: return
    fun close() { log = null; shown = null }
    PixelDialog(onDismissRequest = ::close) {
        CrashNoticeBody(onReport = { openIssue(crashReportUrl(l.text)); close() }, onLater = ::close)
    }
}

/** The pop-up's content, without the window (previews and screenshot tests draw it inline). */
@Composable
fun CrashNoticeBody(onReport: () -> Unit, onLater: () -> Unit) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        BittoImage(BittoPose.Error, 48.dp)
        // A sentence: it wraps at word breaks at 360 dp and 1.3×.
        Text(CRASH_NOTICE_TITLE, Modifier.weight(1f).semantics { heading() }, style = t.title)
    }
    Text(CRASH_NOTICE_BODY, style = t.body)
    Text(CRASH_NOTICE_REPORT, style = t.body, color = muted)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PixelButton("Report bug", onReport, Modifier.fillMaxWidth(), spokenText = "Report bug on GitHub")
        PixelButton("Not now", onLater, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
    }
}
