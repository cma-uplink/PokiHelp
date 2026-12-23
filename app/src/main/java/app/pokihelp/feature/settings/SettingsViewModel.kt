package app.pokihelp.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.DataRepository
import app.pokihelp.core.data.Preferences
import app.pokihelp.core.data.ThemeMode
import app.pokihelp.core.data.UpdateResult
import app.pokihelp.core.data.sprites.SpriteProgress
import app.pokihelp.core.data.update.UpdateController
import app.pokihelp.core.designsystem.mascot.MascotSetting
import app.pokihelp.core.notify.NotifyKind
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val repo: DataRepository,
    val prefs: Preferences,
    val updates: UpdateController,
    /** Offline-pictures progress (SpriteDownloader.progress). */
    val offlinePictures: StateFlow<SpriteProgress>,
    private val downloadPictures: () -> Unit,
    /** Schedules or cancels the periodic alert job to match the switches (AppContainer.syncNotifyJobs); a lambda so tests need no Context. */
    private val syncNotifyJobs: suspend () -> Unit = {},
    /** Forgets what a kind remembered (AppContainer.resetAlertState): a switch turned on starts from a silent baseline. */
    private val resetAlertState: suspend (NotifyKind) -> Unit = {},
) : ViewModel() {
    private val _messages = Channel<String>(Channel.BUFFERED)
    /** One-shot snackbar messages. */
    val messages: Flow<String> = _messages.receiveAsFlow()
    private val _checking = MutableStateFlow(false)
    val checking: StateFlow<Boolean> = _checking.asStateFlow()

    /** The switch itself shows the stored value, so a failed save also leaves it where it was. */
    private fun save(write: suspend () -> Boolean) { viewModelScope.launch { if (!write()) _messages.send("Couldn't save that setting. Try again.") } }

    fun setTheme(v: ThemeMode) = save { prefs.setThemeMode(v) }
    fun setReducedMotion(v: Boolean) = save { prefs.setReducedMotion(v) }
    fun setHaptics(v: Boolean) = save { prefs.setHaptics(v) }
    fun setSounds(v: Boolean) = save { prefs.setSounds(v) }
    fun setMascot(v: MascotSetting) = save { prefs.setMascot(v) }
    fun setFormat(v: BattleFormat) = save { prefs.setFormat(v) }
    fun setProMode(v: Boolean) = save { prefs.setProMode(v) }
    fun setShowdownName(v: String) = save { prefs.setShowdownName(v) }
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
    /** A one-off snackbar line from the screen (Report a problem with no browser). */
    fun say(message: String) { viewModelScope.launch { _messages.send(message) } }

    /** Forced check from the Settings button; the outcome goes out on [messages]. */
    fun checkData() {
        if (_checking.value) return
        _checking.value = true
        viewModelScope.launch {
            val r = repo.checkForUpdate(force = true)
            _checking.value = false
            _messages.send(when (r) {
                UpdateResult.UPDATED -> "Data updated"
                UpdateResult.UP_TO_DATE -> "Already up to date"
                UpdateResult.SKIPPED_RECENT -> "Checked recently"
                UpdateResult.FAILED -> "Couldn't check — try again later"
            })
        }
    }
}

enum class OfflineIcon { Saved, Downloading, Waiting }

/** The Offline pictures row: an icon plus words, never colour alone; Download now only when something is left and no pass runs. [note]: what it would add. */
data class OfflineStatus(val icon: OfflineIcon, val text: String, val canDownload: Boolean, val note: String? = null)

fun offlineStatus(p: SpriteProgress): OfflineStatus {
    val note = if (p.extraBytes > 0 && !p.running) "Download now adds the large pictures, about ${megabytes(p.extraBytes)}." else null
    return when {
        p.total == 0 -> OfflineStatus(OfflineIcon.Waiting, "Checking…", canDownload = false)
        p.saved >= p.total && p.extraBytes == 0L -> OfflineStatus(OfflineIcon.Saved, "All saved · ${megabytes(p.bytes)}", canDownload = false)
        // The pixel sprites are everything the app needs offline; a re-check of old 404s runs unseen.
        p.saved >= p.total -> OfflineStatus(OfflineIcon.Saved, "Pixel sprites saved · ${megabytes(p.bytes)}", canDownload = !p.running, note)
        p.running -> OfflineStatus(OfflineIcon.Downloading, "Downloading · ${p.saved} of ${p.total}", canDownload = false)
        else -> OfflineStatus(OfflineIcon.Waiting, "${p.saved} of ${p.total} saved · ${megabytes(p.bytes)}", canDownload = true, note)
    }
}

/** Whole megabytes, rounded up so a few saved pictures never read "0 MB". */
internal fun megabytes(bytes: Long): String = "${(bytes + 1_048_575) / 1_048_576} MB"
