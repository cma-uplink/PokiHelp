package app.pokihelp.core.data.update

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    /** A newer version exists; the update dialog offers to download it, with [AppRelease.pageUrl] as the fallback. */
    data class Available(val release: AppRelease) : UpdateState
    data class Failed(val message: String) : UpdateState
}

class UpdateController(
    private val enabled: Boolean,
    private val checkForUpdate: suspend (force: Boolean) -> AppUpdateResult,
    private val scope: CoroutineScope,
    /** The cached newer release, for when the network check fails (AppUpdateChecker.cachedNewer). */
    private val cachedRelease: suspend () -> AppRelease? = { null },
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    fun check(force: Boolean = false) {
        if (!enabled || _state.value is UpdateState.Checking) return
        _state.value = UpdateState.Checking
        scope.launch {
            _state.value = when (val r = checkForUpdate(force)) {
                is AppUpdateResult.Available -> UpdateState.Available(r.release)
                AppUpdateResult.UpToDate -> if (force) UpdateState.UpToDate else UpdateState.Idle
                AppUpdateResult.Failed -> if (force) UpdateState.Failed("Couldn't check for updates") else UpdateState.Idle
            }
        }
    }

    /**
     * The newer release, for the background alert: the checker's own cache and throttle apply, and the screen state stays as it is.
     * Null when none, when the check failed, and in builds with the updater off.
     */
    suspend fun checkRelease(): AppRelease? =
        if (!enabled) null else when (val r = checkForUpdate(false)) {
            is AppUpdateResult.Available -> r.release
            AppUpdateResult.Failed -> cachedRelease() // offline: the last release the job or a check found
            AppUpdateResult.UpToDate -> null
        }

    fun dismiss() {
        _state.value = UpdateState.Idle
    }
}
