package app.pokihelp.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.DataRepository
import app.pokihelp.core.data.Preferences
import app.pokihelp.core.data.ThemeMode
import app.pokihelp.core.data.sprites.SpriteProgress
import app.pokihelp.core.data.update.UpdateController
import app.pokihelp.core.designsystem.mascot.MascotSetting
import app.pokihelp.core.notify.NotifyKind
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val repo: DataRepository,
    val prefs: Preferences,
    val updates: UpdateController,
    /** Offline-pictures progress (SpriteDownloader.progress). */
    val offlinePictures: StateFlow<SpriteProgress>,
    private val downloadPictures: () -> Unit,
    private val stopDownloads: () -> Unit = {},
    /** Schedules or cancels the periodic alert job to match the switches (AppContainer.syncNotifyJobs); a lambda so tests need no Context. */
    private val syncNotifyJobs: suspend () -> Unit = {},
    /** Forgets what a kind remembered (AppContainer.resetAlertState): a switch turned on starts from a silent baseline. */
    private val resetAlertState: suspend (NotifyKind) -> Unit = {},
) : ViewModel() {
    private val _messages = Channel<String>(Channel.BUFFERED)
    /** One-shot snackbar messages. */
    val messages: Flow<String> = _messages.receiveAsFlow()
    private val dataChecks = DataCheckController(viewModelScope, check = { if (repo.found.value != null) repo.loadFound() else repo.findUpdate() })
    /** Newer game data that "Check data" found and the button now loads; null without any. */
    val dataFound: StateFlow<Long?> = repo.found
    /** The Check data row: always ends in Up to date, Updated or Failed (with Retry), within [DATA_CHECK_TIMEOUT_MS]. */
    val dataCheck: StateFlow<DataCheckState> = dataChecks.state

    /** The switch itself shows the stored value, so a failed save also leaves it where it was. */
    private fun save(write: suspend () -> Boolean) { viewModelScope.launch { if (!write()) _messages.send("Couldn't save that setting. Try again.") } }

    fun setTheme(v: ThemeMode) = save { prefs.setThemeMode(v) }
    fun setReducedMotion(v: Boolean) = save { prefs.setReducedMotion(v) }
    fun setHaptics(v: Boolean) = save { prefs.setHaptics(v) }
    fun setSounds(v: Boolean) = save { prefs.setSounds(v) }
    fun setMascot(v: MascotSetting) = save { prefs.setMascot(v) }
    fun setFormat(v: BattleFormat) = save { prefs.setFormat(v) }
    fun setProMode(v: Boolean) = save { prefs.setProMode(v) }
    /** Settings › Show tour again: the tour opens over Settings at once (FirstRunTourHost), from its first card. */
    fun showTourAgain() = save { prefs.setTourSeen(false) }
    /** An alert switch: turning one on first forgets its old memory (a silent baseline), then it is saved, then the job follows. */
    private fun saveAlert(kind: NotifyKind, on: Boolean, write: suspend () -> Boolean) {
        viewModelScope.launch {
            if (on) resetAlertState(kind)
            if (write()) syncNotifyJobs() else _messages.send("Couldn't save that setting. Try again.")
        }
    }
    fun setNotifyUpdate(v: Boolean) = saveAlert(NotifyKind.UPDATE, v) { prefs.setNotifyUpdate(v) }
    fun setNotifyRegulation(v: Boolean) = saveAlert(NotifyKind.REGULATION, v) { prefs.setNotifyRegulation(v) }
    fun setNotifyWatchlist(v: Boolean) = saveAlert(NotifyKind.WATCHLIST, v) { prefs.setNotifyWatchlist(v) }
    fun setNotifyTeams(v: Boolean) = saveAlert(NotifyKind.TEAMS, v) { prefs.setNotifyTeams(v) }
    fun downloadPicturesNow() = downloadPictures()
    fun stopPictures() = stopDownloads()
    /** A one-off snackbar line from the screen (Report a problem with no browser). */
    fun say(message: String) { viewModelScope.launch { _messages.send(message) } }

    /** The Settings button: Check data, Load once newer data is found ([dataFound]), or Try again; the outcome shows on the row ([dataCheck]). */
    fun checkData() = dataChecks.check()
}

/**
 * The Offline pictures row: [text] names what is still missing or how far a download is. [saved]: everything is on the phone (a ✓).
 * [canDownload] only when something is left and no pass runs; [canStop] while one runs. [progress]: the bar and its percent.
 */
data class OfflineStatus(
    val text: String, val saved: Boolean = false, val canDownload: Boolean = false, val canStop: Boolean = false, val progress: PictureProgressLine? = null,
)

fun offlineStatus(p: SpriteProgress): OfflineStatus {
    val mobile = if (p.metered) " · mobile data" else ""
    return when {
        p.total == 0 -> OfflineStatus("Checking…")
        p.saved >= p.total && p.extraBytes == 0L -> OfflineStatus("All saved · ${megabytes(p.bytes)}", saved = true)
        // The pixel sprites are everything the app needs offline; the large pictures come only with a tap.
        p.saved >= p.total -> OfflineStatus("Large pictures · ${megabytes(p.extraBytes)}$mobile", canDownload = !p.running, canStop = p.running)
        p.running -> pictureProgressLine(p.saved, p.total, p.bytes, p.bytesPerSec).let { OfflineStatus(it.text, canStop = true, progress = it) }
        p.waitingForWifi -> OfflineStatus("${p.saved} of ${p.total} · $WAITING_FOR_WIFI", canDownload = true)
        else -> OfflineStatus("${p.saved} of ${p.total} saved$mobile", canDownload = true)
    }
}

/** Whole megabytes, rounded up so a few saved pictures never read "0 MB". */
internal fun megabytes(bytes: Long): String = "${(bytes + 1_048_575) / 1_048_576} MB"
