package app.pokihelp.core.crash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import app.pokihelp.core.designsystem.Dense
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

/** Where the after-crash pop-up stands on this launch: the update dialog waits until it is [DONE]. */
enum class CrashNoticeState {
    /** The crash log is being read. */
    CHECKING,
    /** The pop-up is open. */
    SHOWING,
    /** No pop-up this launch, or it was closed. */
    DONE,
}

/** The update dialog may open on its own only once the crash pop-up is out of the way: never both at once, the crash first. */
fun updateDialogMayOpen(crash: CrashNoticeState): Boolean = crash == CrashNoticeState.DONE

/** The prefilled GitHub issue for a crash log. */
fun crashReportUrl(log: String): String = crashIssueUrl(ISSUES_URL, log)

/**
 * After a crash, once on the next launch: "<app> closed unexpectedly" with Report bug ([onReport]: the Last crash page, where the
 * log can be read before it is sent) and Not now. Shows once per crash log: it counts as seen as soon as it opens, so a second crash at start can't loop it.
 * Reads one small file off the main thread; nothing in previews and screenshot tests. [onState] follows the pop-up, so the
 * caller can hold the update dialog back while it is checked or open ([updateDialogMayOpen]).
 */
@Composable
fun CrashNoticeHost(onReport: () -> Unit, onState: (CrashNoticeState) -> Unit = {}) {
    if (LocalInspectionMode.current) { LaunchedEffect(Unit) { onState(CrashNoticeState.DONE) }; return }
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
        if (log == null) onState(CrashNoticeState.DONE)
    }
    val l = log ?: return
    LaunchedEffect(l.name) { onState(CrashNoticeState.SHOWING) }
    fun close() { log = null; shown = null; onState(CrashNoticeState.DONE) }
    PixelDialog(onDismissRequest = ::close) {
        CrashNoticeBody(onReport = { close(); onReport() }, onLater = ::close)
    }
}

@Composable
private fun TwoButtons(later: String, onLater: () -> Unit, gold: String, onGold: () -> Unit) =
    Row(Modifier.fillMaxWidth().padding(top = 8.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val m = Modifier.weight(1f).fillMaxHeight()
        PixelButton(later, onLater, m, style = PixelButtonStyle.Secondary)
        PixelButton(gold, onGold, m)
    }

/** The pop-up's content, without the window (previews and screenshot tests draw it inline). */
@Composable
fun CrashNoticeBody(onReport: () -> Unit, onLater: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        BittoImage(BittoPose.Error, Dense.emptyArt)
        // A sentence: it wraps at word breaks at 360 dp and 1.3×.
        Text(CRASH_NOTICE_TITLE, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.title)
    }
    TwoButtons("Not now", onLater, "Report bug", onReport)
}
