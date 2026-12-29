package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.brain.FitPreview
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.WholeFit
import app.pokihelp.core.domain.brain.fitPreview
import app.pokihelp.core.domain.brain.wholeFit
import app.pokihelp.core.domain.brain.wholeFitLine
import app.pokihelp.feature.teams.brainui.EngineFailed
import app.pokihelp.feature.teams.brainui.EngineNothing
import app.pokihelp.feature.teams.brainui.EngineProgress
import app.pokihelp.feature.teams.brainui.EngineSheetBody
import app.pokihelp.feature.teams.brainui.EngineWayOn
import app.pokihelp.feature.teams.brainui.MarkedLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val FIT_ALL = "Fit whole team"
internal const val FIT_ALL_SPOKEN = "Fit every Pokémon's set for your team"
internal const val FIT_ALL_STOPPED = "Stopped. Your team is not changed."
internal const val FIT_ALL_FAILED = "The search can't run for this team right now. Your team is not changed."
internal const val FIT_ALL_MOVED = "Your team changed while fitting, so nothing was applied."

/** Fit whole team shows with Check gaps, from two members: Fit team needs a teammate to fit to. */
internal fun fitAllShown(slots: List<TeamSlot>): Boolean = slots.count { it.speciesId != null } >= 2

/** "Fitting 3 of 6…" while member 3 of 6 is being fitted. */
internal fun fitAllProgress(member: Int, of: Int): String = "Fitting $member of $of…"

/**
 * Fit whole team's run (owner 2026-12-25, preview 2026-12-26): [wholeFit] off the main thread, one member at a time, its progress in
 * [progress], then the [FitPreview] of what would change. [open]: its sheet shows, from the start until it is closed or applied.
 * [stop] ends the search before the next member and shows what is ready. Nothing changes until [accept]: when some set would change and
 * the team is still the one it started from ([current]), [preview] holds the proposal; [accept] gives [apply] the team with the chosen
 * members' new sets once (one Undo step); [cancel] closes the sheet, stops the search and drops everything. [message] holds the one-line
 * result: nothing to change, stopped, failed, or what was applied.
 */
@Stable
internal class WholeFitRun(
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val fit: (TeamBrain, List<TeamSlot>, (Int, Int) -> Unit, () -> Unit, () -> Boolean) -> WholeFit? = { b, s, on, cancel, stop -> wholeFit(b, s, onMember = on, checkCancel = cancel, stop = stop) },
    private val explain: (TeamBrain, List<TeamSlot>, List<TeamSlot>, () -> Unit) -> FitPreview = { b, was, now, cancel -> fitPreview(b, was, now, cancel) },
) {
    var open by mutableStateOf(false)
        private set
    /** (member, members) while running; null otherwise. */
    var progress by mutableStateOf<Pair<Int, Int>?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    /** What would change; null while it runs and when there is nothing. */
    var preview by mutableStateOf<FitPreview?>(null)
        private set
    private var job: Job? = null
    private var result: WholeFit? = null
    private var started: List<TeamSlot> = emptyList()
    @Volatile private var stopped = false
    val running: Boolean get() = progress != null

    fun start(brain: TeamBrain, slots: List<TeamSlot>, current: () -> List<TeamSlot>) {
        if (job?.isActive == true) return
        open = true
        message = null
        preview = null
        stopped = false
        progress = 0 to slots.count { it.speciesId != null }
        job = scope.launch {
            val mine = coroutineContext[Job]
            val done = try {
                withContext(dispatcher) {
                    val r = fit(brain, slots, { n, of -> scope.launch { if (mine?.isActive == true && !stopped) progress = n to of } }, { ensureActive() }) { stopped }
                    r?.let { it to if (it.changed > 0) explain(brain, slots, it.slots) { ensureActive() } else null }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            progress = null
            val (r, p) = done ?: (null to null)
            message = when {
                r == null -> FIT_ALL_FAILED
                p == null || p.members.isEmpty() -> if (stopped) FIT_ALL_STOPPED else wholeFitLine(r.copy(changed = 0))
                current() != slots -> FIT_ALL_MOVED
                else -> { result = r; started = slots; preview = p; null }
            }
        }
    }

    /**
     * Applies the [chosen] members' new sets as one change and closes the sheet, when the team is still the one the preview was made
     * from; otherwise nothing changes and [message] says why. All chosen keeps the run's own line ("Fitted 4 of 6: …").
     */
    fun accept(chosen: Set<Int>, current: () -> List<TeamSlot>, apply: (List<TeamSlot>) -> Unit) {
        val p = preview ?: return
        preview = null
        val r = result
        message = when {
            chosen.isEmpty() -> null
            current() != started -> FIT_ALL_MOVED
            else -> {
                open = false
                val all = chosen.containsAll(p.slots) && r != null
                message = if (all) wholeFitLine(r!!.copy(changed = p.members.size)) else fitAppliedLine(chosen.size, p.filled)
                apply(p.team(chosen))
                message
            }
        }
    }

    /** Closes the sheet: the search ends and the team is not changed. */
    fun cancel() {
        job?.cancel()
        progress = null
        open = false
        preview = null
        message = null
    }

    /** Ends the search before the next member; the sets that are ready are shown. */
    fun stop() {
        stopped = true
    }
}

/** Fit whole team's sheet (B3, B3b): the search with Stop, then its preview, or why there is none. */
@Composable
internal fun WholeFitSheet(run: WholeFitRun, data: GameData, brain: TeamBrain?, onAgain: () -> Unit, onApply: (Set<Int>) -> Unit) {
    val p = run.preview
    PixelBottomSheet(run::cancel, title = FIT_ALL, titleAction = { HelpButton(FIT_HELP, boxed = false) }) {
        if (p != null) FitPreviewBody(p, data, brain, onApply) else EngineSheetBody {
            val at = run.progress
            val said = run.message
            var stopping by remember(run, at == null) { mutableStateOf(false) }
            when {
                at != null -> EngineProgress(
                    if (stopping) "Stopping…" else fitAllProgress(at.first.coerceAtLeast(1), at.second), null, at.first / at.second.coerceAtLeast(1).toFloat(),
                    if (stopping) null else ({ stopping = true; run.stop() }), stopSpoken = "Stop fitting and show what is ready",
                )
                said == FIT_ALL_FAILED -> EngineFailed(said, onAgain)
                said == FIT_ALL_STOPPED || said == FIT_ALL_MOVED -> { MarkedLine(said, StatusTone.WARN, Modifier.padding(bottom = Spacing.md)); EngineWayOn("Fit again", onAgain) }
                said != null -> EngineNothing(said)
            }
        }
    }
}

/** After applying some of the proposed sets: "Fitted 2 of 6." */
internal fun fitAppliedLine(applied: Int, members: Int): String = "Fitted $applied of $members."

@Composable
internal fun rememberWholeFitRun(): WholeFitRun {
    val scope = rememberCoroutineScope()
    return remember(scope) { WholeFitRun(scope) }
}
