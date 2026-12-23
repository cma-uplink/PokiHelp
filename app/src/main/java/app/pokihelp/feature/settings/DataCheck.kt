package app.pokihelp.feature.settings

import app.pokihelp.core.data.UpdateResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Settings "Check data": every check ends in [UpToDate], [Updated] or [Failed] (which offers Retry). */
enum class DataCheckState { Idle, Checking, UpToDate, Updated, Failed }

/** The longest the row says "Checking…". */
internal const val DATA_CHECK_TIMEOUT_MS = 20_000L

/**
 * Runs the forced data check for the Settings row, with a deadline. The check runs beside the wait, not inside it: OkHttp's
 * blocking call does not stop when its coroutine is cancelled, so waiting on it directly could outlast the deadline by its own
 * 90 s call timeout. A late answer is dropped; the data it saved still shows through the repository.
 */
class DataCheckController(
    private val scope: CoroutineScope,
    private val check: suspend () -> UpdateResult,
    private val timeoutMs: Long = DATA_CHECK_TIMEOUT_MS,
) {
    private val _state = MutableStateFlow(DataCheckState.Idle)
    val state: StateFlow<DataCheckState> = _state.asStateFlow()

    /** Ignored while a check runs; otherwise starts one (the first tap and Retry alike). */
    fun check() {
        if (_state.value == DataCheckState.Checking) return
        _state.value = DataCheckState.Checking
        scope.launch {
            val answer = scope.async {
                try {
                    check.invoke()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    UpdateResult.FAILED
                }
            }
            val r = withTimeoutOrNull(timeoutMs) { answer.await() }
            if (r == null) answer.cancel()
            _state.value = when (r) {
                UpdateResult.UPDATED -> DataCheckState.Updated
                UpdateResult.UP_TO_DATE, UpdateResult.SKIPPED_RECENT -> DataCheckState.UpToDate
                UpdateResult.FAILED, null -> DataCheckState.Failed
            }
        }
    }
}
