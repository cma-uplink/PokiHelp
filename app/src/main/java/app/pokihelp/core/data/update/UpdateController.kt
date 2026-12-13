package app.pokihelp.core.data.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: AppRelease) : UpdateState
    data class Downloading(val release: AppRelease, val progress: Float) : UpdateState
    data class Installing(val release: AppRelease) : UpdateState
    data class AwaitingConfirmation(val release: AppRelease) : UpdateState
    data class Failed(val release: AppRelease?, val message: String) : UpdateState
}

class UpdateController(
    private val enabled: Boolean,
    private val checkForUpdate: suspend (force: Boolean) -> AppUpdateResult,
    private val download: suspend (AppRelease, (Float) -> Unit) -> File,
    private val install: (File) -> Unit,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    @Volatile private var job: Job? = null
    @Volatile private var pendingAction: (() -> Unit)? = null

    fun check(force: Boolean = false) {
        if (!enabled) return
        val s = _state.value
        if (s is UpdateState.Downloading || s is UpdateState.Installing || s is UpdateState.AwaitingConfirmation || s is UpdateState.Checking) return
        _state.value = UpdateState.Checking
        scope.launch {
            _state.value = when (val r = checkForUpdate(force)) {
                is AppUpdateResult.Available -> UpdateState.Available(r.release)
                AppUpdateResult.UpToDate -> if (force) UpdateState.UpToDate else UpdateState.Idle
                AppUpdateResult.Failed -> if (force) UpdateState.Failed(null, "Couldn't check for updates") else UpdateState.Idle
            }
        }
    }

    fun startUpdate() {
        val release = when (val s = _state.value) {
            is UpdateState.Available -> s.release
            is UpdateState.Failed -> s.release ?: return check(force = true)
            is UpdateState.AwaitingConfirmation -> return confirmInstall()
            else -> return
        }
        _state.value = UpdateState.Downloading(release, 0f)
        job = scope.launch {
            val apk = try {
                download(release) { p ->
                    // Ignore late progress after dismiss/cancel.
                    _state.update { if (it is UpdateState.Downloading && it.release == release) UpdateState.Downloading(release, p) else it }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = UpdateState.Failed(release, "Download failed: ${e.message ?: "unknown error"}")
                return@launch
            }
            _state.value = UpdateState.Installing(release)
            try {
                withContext(ioDispatcher) { install(apk) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = UpdateState.Failed(release, "Install failed: ${e.message ?: "unknown error"}")
            }
        }
    }

    /** The system wants a tap; [action] opens its confirm screen. Can be run later via [confirmInstall]. */
    fun awaitConfirmation(action: () -> Unit) {
        val release = when (val s = _state.value) {
            is UpdateState.Installing -> s.release
            is UpdateState.AwaitingConfirmation -> s.release
            else -> return
        }
        pendingAction = action
        _state.value = UpdateState.AwaitingConfirmation(release)
    }

    fun confirmInstall() {
        val release = (_state.value as? UpdateState.AwaitingConfirmation)?.release ?: return
        val action = pendingAction ?: return
        try {
            action()
            _state.value = UpdateState.Installing(release)
        } catch (e: Exception) {
            _state.value = UpdateState.Failed(release, "Couldn't open the installer")
        }
    }

    fun installFailed(message: String) {
        val release = when (val s = _state.value) {
            is UpdateState.Installing -> s.release
            is UpdateState.AwaitingConfirmation -> s.release
            else -> return // late broadcast after dismiss: no stale error
        }
        pendingAction = null
        _state.value = UpdateState.Failed(release, message)
    }

    fun dismiss() {
        job?.cancel()
        pendingAction = null
        _state.value = UpdateState.Idle
    }
}
