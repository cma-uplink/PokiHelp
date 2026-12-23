package app.pokihelp.feature.settings

import app.pokihelp.core.data.UpdateResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred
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
 * Runs the forced data check for the Settings row, with a deadline. At the deadline the check is cancelled (OkHttpFetcher
 * cancels its HTTP call, which frees the data lock for Retry) and the row says Failed. The check runs beside the wait, not
 * inside it, so a check that ignores cancellation can't hold the row either; if it still answers later, and no newer check
 * has started, the row shows that answer instead.
 */
class DataCheckController(
    private val scope: CoroutineScope,
    private val check: suspend () -> UpdateResult,
    private val timeoutMs: Long = DATA_CHECK_TIMEOUT_MS,
) {
    private val _state = MutableStateFlow(DataCheckState.Idle)
    val state: StateFlow<DataCheckState> = _state.asStateFlow()
    private var started = 0

    /** Ignored while a check runs; otherwise starts one (the first tap and Retry alike). */
    fun check() {
        if (_state.value == DataCheckState.Checking) return
        _state.value = DataCheckState.Checking
        val mine = ++started
        scope.launch {
            // Its own deferred, not the job's: a cancelled job drops its result, and a late answer should still show.
            val answer = CompletableDeferred<UpdateResult>()
            val job = scope.launch {
                answer.complete(
                    try {
                        check.invoke()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        UpdateResult.FAILED
                    },
                )
            }
            val r = withTimeoutOrNull(timeoutMs) { answer.await() }
            _state.value = stateFor(r)
            if (r != null) return@launch
            job.cancel()
            job.join()
            // A check that ignored the cancel may still have answered: show it, unless Retry has started a newer one.
            if (!answer.isCompleted) return@launch
            val late = answer.await()
            if (started == mine && _state.value == DataCheckState.Failed) _state.value = stateFor(late)
        }
    }

    private fun stateFor(r: UpdateResult?) = when (r) {
        UpdateResult.UPDATED -> DataCheckState.Updated
        UpdateResult.UP_TO_DATE, UpdateResult.SKIPPED_RECENT -> DataCheckState.UpToDate
        UpdateResult.FAILED, null -> DataCheckState.Failed
    }
}
