package app.pokihelp.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.pokihelp.AppIdentity
import app.pokihelp.core.crash.CrashLog
import app.pokihelp.core.crash.CrashLogStore
import app.pokihelp.core.crash.crashDir
import app.pokihelp.core.crash.crashReportUrl
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.teams.copyText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** "26 Dec 2026, 14:02" in the phone's time zone. */
internal fun crashTimeText(atMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val at = Instant.ofEpochMilli(atMs).atZone(zone)
    return dateText(at.toLocalDate().toString()) + ", " + at.format(DateTimeFormatter.ofPattern("HH:mm"))
}

const val LAST_CRASH_TITLE = "Last crash"
const val LAST_CRASH_KEPT = "Kept on this phone. Nothing is sent unless you report it."

/**
 * Settings › About › Last crash: shown only while a crash log is on the phone, with Show (the whole log, Report bug, Copy and
 * Clear). Starts with a divider, as the rows above it do. Reads one small file off the main thread; nothing in previews.
 */
@Composable
internal fun LastCrashRow(openIssue: (String) -> Unit, onMessage: (String) -> Unit) {
    if (LocalInspectionMode.current) return
    val context = LocalContext.current
    val store = remember(context) { CrashLogStore(crashDir(context.applicationContext)) }
    var log by remember { mutableStateOf<CrashLog?>(null) }
    LaunchedEffect(store) { log = withContext(Dispatchers.IO) { store.latest() } }
    var open by rememberSaveable { mutableStateOf(false) }
    // Above the early return: Clear empties [log], and its file work must not be cancelled with the row.
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val l = log ?: return
    PixelDivider()
    ActionSettingRow(
        LAST_CRASH_TITLE, "${crashTimeText(l.atMs)} · on this phone only",
        SettingButton("Show", { open = true }, spokenText = "Show the last crash log"),
    )
    if (open) PixelDialog(onDismissRequest = { open = false }) {
        val t = MaterialTheme.pokiType
        Text(LAST_CRASH_TITLE, Modifier.semantics { heading() }, style = t.title)
        Text(LAST_CRASH_KEPT, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SelectionContainer { Text(l.text, style = t.caption) }
        PixelButton("Report bug", { open = false; openIssue(crashReportUrl(l.text)) }, Modifier.fillMaxWidth(), spokenText = "Report bug on GitHub")
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PixelButton(
                "Copy", {
                    scope.launch {
                        runCatching { copyText(clipboard, "${AppIdentity.APP_NAME} crash log", l.text) }
                        onMessage("Crash log copied")
                    }
                },
                Modifier.weight(1f), style = PixelButtonStyle.Secondary, spokenText = "Copy the crash log",
            )
            PixelButton(
                "Clear", {
                    open = false
                    log = null
                    scope.launch { withContext(Dispatchers.IO) { store.clear() }; onMessage("Crash log cleared") }
                },
                Modifier.weight(1f), style = PixelButtonStyle.Secondary, spokenText = "Clear the crash log",
            )
        }
    }
}
