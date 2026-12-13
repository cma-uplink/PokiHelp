package app.pokihelp.core.data.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: AppRelease) : UpdateState
    data class Downloading(val release: AppRelease, val progress: Float) : UpdateState
    data class Installing(val release: AppRelease) : UpdateState
    data class Failed(val release: AppRelease?, val message: String) : UpdateState
}

class UpdateController(
    private val enabled: Boolean,
    private val checkForUpdate: suspend (force: Boolean) -> AppUpdateResult,
    private val download: suspend (AppRelease, (Float) -> Unit) -> File,
    private val install: (File) -> Unit,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    fun check(force: Boolean = false) {
        if (!enabled) return
        val s = _state.value
        if (s is UpdateState.Downloading || s is UpdateState.Installing || s is UpdateState.Checking) return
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
            else -> return
        }
        _state.value = UpdateState.Downloading(release, 0f)
        scope.launch {
            try {
                val apk = download(release) { p -> _state.value = UpdateState.Downloading(release, p) }
                _state.value = UpdateState.Installing(release)
                install(apk)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = UpdateState.Failed(release, "Download failed: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun installFailed(message: String) {
        val release = (_state.value as? UpdateState.Installing)?.release
        _state.value = UpdateState.Failed(release, message)
    }

    fun dismiss() { _state.value = UpdateState.Idle }
}
