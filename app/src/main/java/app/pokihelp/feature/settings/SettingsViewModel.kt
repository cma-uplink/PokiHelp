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
    private val dataChecks = DataCheckController(viewModelScope, check = { repo.checkForUpdate(force = true) })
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

    /** Forced check from the Settings button and its Retry; the outcome shows on the row ([dataCheck]). */
    fun checkData() = dataChecks.check()
}

enum class OfflineIcon { Saved, Downloading, Waiting }

/**
 * The Offline pictures row: an icon plus words, never colour alone. Download now only when something is left and no pass runs;
 * Stop while one runs. [note]: what Download now would add, and that it uses mobile data when the network is metered.
 * [progress]: the bar, its line and the time left or "Waiting for Wi-Fi", while pictures are still to come.
 */
data class OfflineStatus(
    val icon: OfflineIcon, val text: String, val canDownload: Boolean, val note: String? = null,
    val progress: PictureProgressLine? = null, val canStop: Boolean = false,
    /** B36: "Large pictures · 16 MB" (", mobile data" when metered), its own row with Download, once the pixel sprites are saved. */
    val large: String? = null,
)

fun offlineStatus(p: SpriteProgress): OfflineStatus {
    val large = if (p.extraBytes > 0) "Download now adds the large pictures, about ${megabytes(p.extraBytes)}" else null
    val note = when {
        p.running -> null
        p.metered -> large?.let { "$it, over mobile data." } ?: "Download now uses mobile data."
        else -> large?.let { "$it." }
    }
    return when {
        p.total == 0 -> OfflineStatus(OfflineIcon.Waiting, "Checking…", canDownload = false)
        p.saved >= p.total && p.extraBytes == 0L -> OfflineStatus(OfflineIcon.Saved, "All saved · ${megabytes(p.bytes)}", canDownload = false)
        // The pixel sprites are everything the app needs offline; a re-check of old 404s runs unseen.
        p.saved >= p.total -> OfflineStatus(
            OfflineIcon.Saved, "Pixel sprites saved · ${megabytes(p.bytes)}", canDownload = !p.running, canStop = p.running,
            large = "Large pictures · ${megabytes(p.extraBytes)}" + if (p.metered) " · mobile data" else "",
        )
        else -> {
            val line = pictureProgressLine(p.saved, p.total, p.bytes, p.bytesPerSec, p.waitingForWifi)
            OfflineStatus(
                if (p.running) OfflineIcon.Downloading else OfflineIcon.Waiting, line.text,
                canDownload = !p.running, note = note, progress = line, canStop = p.running,
            )
        }
    }
}

/** Whole megabytes, rounded up so a few saved pictures never read "0 MB". */
internal fun megabytes(bytes: Long): String = "${(bytes + 1_048_575) / 1_048_576} MB"
