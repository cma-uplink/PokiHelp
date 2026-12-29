package app.pokihelp.feature.teams.page

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.GAP_BUDGET_MS
import app.pokihelp.core.domain.brain.GAP_TOTAL_MS
import app.pokihelp.core.domain.brain.GapCheck
import app.pokihelp.core.domain.brain.GapReport
import app.pokihelp.core.domain.brain.TeamBrain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A changed team waits this long before Check gaps starts again, so a slider drag is one run. */
internal const val GAP_PREWARM_DEBOUNCE_MS = 500L

/** What Check gaps works on: the brain, the team and its Built-around anchor (null: none). */
internal data class GapRequest(val brain: TeamBrain, val slots: List<TeamSlot>, val anchor: String?)

/** Check gaps' two steps for one team: its gaps and own fixes, then the swaps. */
internal interface GapSteps {
    /** Told how many of the gaps' searches are done, from the working thread. */
    var onStep: (done: Int, of: Int) -> Unit
        get() = { _, _ -> }
        set(_) {}

    fun own(checkCancel: () -> Unit): GapReport
    fun swaps(budgetMs: Long, checkCancel: () -> Unit): GapReport
}

/** The real steps: [GapCheck.of], so the last few checks and their caches are kept (reopening or Undo answers at once). */
internal fun gapSteps(r: GapRequest): GapSteps {
    val check = GapCheck.of(r.brain, r.slots, r.anchor)
    return object : GapSteps {
        override var onStep: (done: Int, of: Int) -> Unit = { _, _ -> }
        override fun own(checkCancel: () -> Unit) = check.own(GAP_BUDGET_MS, onStep, checkCancel)
        override fun swaps(budgetMs: Long, checkCancel: () -> Unit) = check.swaps(budgetMs, onStep, checkCancel)
    }
}

/** What the Gaps sheet shows: nothing asked yet, the first step running, a report (still [running] its swaps or not), or a failed run. */
internal sealed interface GapsUi {
    data object Idle : GapsUi
    data object Working : GapsUi
    data class Done(val report: GapReport, val running: Boolean) : GapsUi
    data object Failed : GapsUi
}

/**
 * Check gaps run ahead (owner 2026-12-25): the Summary tab hands it the team as soon as it shows, so the sheet opens on what is ready
 * and keeps streaming the rest. A team of [GAPS_MIN_MEMBERS] or more starts at once; a changed team cancels the run and starts again
 * after [debounceMs] (a slider drag is one run); a smaller team, or none, stops it. Both steps run on [dispatcher], never the main
 * thread. It lives in the Summary tab's composition: leaving the tab or the team cancels [scope], and with it the run.
 */
internal class GapsRunner(
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val debounceMs: Long = GAP_PREWARM_DEBOUNCE_MS,
    private val stepsOf: (GapRequest) -> GapSteps = ::gapSteps,
    private val clock: () -> Long = System::nanoTime,
) {
    private val ui = MutableStateFlow<GapsUi>(GapsUi.Idle)
    val state: StateFlow<GapsUi> = ui.asStateFlow()
    private val done = MutableStateFlow<Pair<Int, Int>?>(null)
    /** How many of the gaps' searches are done, and of how many ("11 of 20"); null before the first gap is known. */
    val steps: StateFlow<Pair<Int, Int>?> = done.asStateFlow()

    /** The team being checked; null when none is. */
    var request: GapRequest? = null
        private set
    private var job: Job? = null

    /** A run is going (waiting out the debounce or working). */
    val active: Boolean get() = job?.isActive == true

    /**
     * The team now. A new team of [GAPS_MIN_MEMBERS] or more (re)starts the check: at once the first time or with [now] (the sheet is
     * open and waits for it), else after the debounce. Anything else stops it.
     */
    fun update(next: GapRequest?, now: Boolean = false) {
        val r = next?.takeIf { checkGapsShown(it.slots) }
        if (r == request) return
        val wait = if (now || request == null) 0L else debounceMs
        request = r
        job?.cancel()
        job = null
        if (r == null) {
            ui.value = GapsUi.Idle
            return
        }
        ui.value = GapsUi.Working
        job = scope.launch {
            if (wait > 0) delay(wait)
            work(r, null)
        }
    }

    /** "Check again": carries on from the same check (its caches kept), the report shown meanwhile. */
    fun again() {
        val r = request ?: return
        val shown = ui.value as? GapsUi.Done
        job?.cancel()
        job = scope.launch { work(r, shown) }
    }

    private suspend fun work(r: GapRequest, shown: GapsUi.Done?) {
        ui.value = shown?.copy(running = true) ?: GapsUi.Working
        ui.value = try {
            val start = clock()
            done.value = null
            val check = stepsOf(r)
            check.onStep = { n, of -> if (of > 0) done.value = n to of }
            val own = withContext(dispatcher) { check.own { ensureActive() } }
            if (!own.searching) GapsUi.Done(own, running = false)
            else {
                ui.value = GapsUi.Done(own, running = true)
                val used = (clock() - start) / 1_000_000
                val left = maxOf(GAP_TOTAL_MS - used, GAP_TOTAL_MS - GAP_BUDGET_MS)
                GapsUi.Done(withContext(dispatcher) { check.swaps(left) { ensureActive() } }, running = false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            GapsUi.Failed
        }
    }
}

/** A [GapsRunner] for the composition it is remembered in: it stops when that leaves (another tab, another screen). */
@Composable
internal fun rememberGapsRunner(): GapsRunner {
    val scope = rememberCoroutineScope()
    return remember(scope) { GapsRunner(scope) }
}
