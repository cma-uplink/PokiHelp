package app.pokihelp.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.pokihelp.AppIdentity
import app.pokihelp.core.crash.CrashLog
import app.pokihelp.core.crash.CrashLogStore
import app.pokihelp.core.crash.crashDir
import app.pokihelp.core.crash.crashReportUrl
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.components.BottomActionBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.teams.copyText
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val LAST_CRASH_TITLE = "Last crash"
const val LAST_CRASH_KEPT = "Kept on this phone. Nothing is sent unless you report it."

/** The newest crash log on this phone, or null; read again whenever its screen comes back (the log may be cleared by then). One small file, off the main thread; nothing in previews. */
@Composable
internal fun rememberLastCrash(): State<CrashLog?> {
    val log = remember { mutableStateOf<CrashLog?>(null) }
    if (LocalInspectionMode.current) return log
    val context = LocalContext.current
    val store = remember(context) { CrashLogStore(crashDir(context.applicationContext)) }
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(store) {
        val job = scope.launch { log.value = withContext(Dispatchers.IO) { store.latest() } }
        onPauseOrDispose { job.cancel() }
    }
    return log
}

/** Settings › About › Last crash, also opened by the crash pop-up's Report bug. Clear deletes the log and goes back. */
@Composable
internal fun LastCrashScreen(openIssue: (String) -> Unit, onMessage: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val container = LocalAppContainer.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val log = rememberLastCrash().value
    LastCrashPage(
        log?.text.orEmpty(), onBack,
        onReport = { log?.let { openIssue(crashReportUrl(it.text)) } },
        onCopy = {
            scope.launch {
                if (log != null && runCatching { copyText(clipboard, "${AppIdentity.APP_NAME} crash log", log.text) }.isSuccess) onMessage("Crash log copied")
            }
        },
        onClear = {
            // The app's scope: the page closes at once, and the file work must not be cancelled with it.
            container.appScope.launch(Dispatchers.IO) { CrashLogStore(crashDir(context.applicationContext)).clear() }
            onMessage("Crash log cleared")
            onBack()
        },
        modifier,
    )
}

@Composable
internal fun LastCrashPage(log: String, onBack: () -> Unit, onReport: () -> Unit, onCopy: () -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier) =
    SettingsPage(LAST_CRASH_TITLE, onBack, modifier, help = HelpTopic(LAST_CRASH_TITLE, listOf(LAST_CRASH_KEPT))) {
        Column(Modifier.fillMaxSize()) {
            PixelSurface(
                Modifier.weight(1f).fillMaxWidth().padding(start = settingsEdge(), top = 4.dp, end = settingsEdge(), bottom = 12.dp),
                shape = PixelShapes.c4, color = MaterialTheme.pokiColors.cardFill, contentColor = MaterialTheme.colorScheme.onSurface, border = MaterialTheme.colorScheme.outlineVariant, role = null,
            ) {
                SelectionContainer(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
                    Text(log, style = MaterialTheme.pokiType.log)
                }
            }
            BottomActionBar {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("Report bug", onReport, Modifier.fillMaxWidth(), enabled = log.isNotEmpty(), spokenText = "Report bug on GitHub")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelButton("Copy", onCopy, Modifier.weight(1f), style = PixelButtonStyle.Secondary, enabled = log.isNotEmpty(), spokenText = "Copy the crash log")
                        PixelButton("Clear", onClear, Modifier.weight(1f), style = PixelButtonStyle.Delete, icon = null, enabled = log.isNotEmpty(), spokenText = "Clear the crash log")
                    }
                }
            }
        }
    }
