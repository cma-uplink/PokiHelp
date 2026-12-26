package app.pokihelp.feature.teams.page

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.WholeFit
import app.pokihelp.core.domain.brain.wholeFit
import app.pokihelp.core.domain.brain.wholeFitLine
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
internal const val FIT_ALL_CANCEL = "Stop"
internal const val FIT_ALL_STOPPED = "Stopped. Your team is not changed."
internal const val FIT_ALL_FAILED = "Fit whole team can't run right now. Your team is not changed."
internal const val FIT_ALL_MOVED = "Your team changed while fitting, so nothing was applied."

/** Fit whole team shows with Check gaps, from two members: Fit team needs a teammate to fit to. */
internal fun fitAllShown(slots: List<TeamSlot>): Boolean = slots.count { it.speciesId != null } >= 2

/** "Fitting 3 of 6…" while member 3 of 6 is being fitted. */
internal fun fitAllProgress(member: Int, of: Int): String = "Fitting $member of $of…"

/**
 * Fit whole team's run (owner 2026-12-25): [wholeFit] off the main thread, one member at a time, its progress in [progress]. [stop]
 * ends it with the team untouched. When it ends, [apply] gets the whole fitted team once (one Undo step), only when some set changed
 * and the team is still the one it started from ([current]); [message] then holds the one-line result.
 */
internal class WholeFitRun(
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val fit: (TeamBrain, List<TeamSlot>, (Int, Int) -> Unit, () -> Unit) -> WholeFit? = { b, s, on, cancel -> wholeFit(b, s, onMember = on, checkCancel = cancel) },
) {
    /** (member, members) while running; null otherwise. */
    var progress by mutableStateOf<Pair<Int, Int>?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    private var job: Job? = null
    val running: Boolean get() = progress != null

    fun start(brain: TeamBrain, slots: List<TeamSlot>, current: () -> List<TeamSlot>, apply: (List<TeamSlot>) -> Unit) {
        if (job?.isActive == true) return
        message = null
        progress = 0 to slots.count { it.speciesId != null }
        job = scope.launch {
            val result = try {
                withContext(dispatcher) {
                    fit(brain, slots, { n, of -> scope.launch { if (job?.isActive == true) progress = n to of } }) { ensureActive() }
                }
            } catch (e: CancellationException) {
                progress = null
                message = FIT_ALL_STOPPED
                throw e
            } catch (e: Exception) {
                null
            }
            progress = null
            message = when {
                result == null -> FIT_ALL_FAILED
                result.changed == 0 -> wholeFitLine(result)
                current() != slots -> FIT_ALL_MOVED
                else -> { apply(result.slots); wholeFitLine(result) }
            }
        }
    }

    fun stop() {
        job?.cancel()
    }
}

@Composable
internal fun rememberWholeFitRun(): WholeFitRun {
    val scope = rememberCoroutineScope()
    return remember(scope) { WholeFitRun(scope) }
}
