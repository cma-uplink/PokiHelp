package app.pokihelp.feature.builder

import app.pokihelp.core.domain.builder.BuilderProgress
import app.pokihelp.core.domain.builder.FinishedTeams
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** A build that ended while nobody looked at its page. [main]: the Pokémon its team is built around, null for "Build me a strong team". */
data class BuildEnded(val main: String?, val failed: Boolean)

/** "Finish it for me", asked on the page as it was [from]. [progress]: null once it ended; [finished]: its teams, null after an error. */
data class BuildRun(val from: BuildUi, val progress: BuilderProgress? = BuilderProgress(0f), val finished: FinishedTeams? = null)

/**
 * The finishing of teams for the whole app: it goes on when its page is left, and the next visit finds it. Only one runs at a time, so
 * starting one stops the other. All calls come from the main thread, where [scope] runs too.
 */
class BuildSearch(private val scope: CoroutineScope) {
    private val _run = MutableStateFlow<BuildRun?>(null)
    val run: StateFlow<BuildRun?> = _run.asStateFlow()
    private val _ended = Channel<BuildEnded>(Channel.CONFLATED)
    /** The message that a build ended while its page was not on screen. */
    val ended: Flow<BuildEnded> = _ended.receiveAsFlow()
    private var job: Job? = null
    private val shown = HashMap<String?, Int>()
    private var unseen = false

    /** Runs [work] for the page as it is [from]. */
    fun start(from: BuildUi, work: suspend (onProgress: (BuilderProgress) -> Unit) -> FinishedTeams) {
        job?.cancel()
        unseen = false
        _run.value = BuildRun(from)
        job = scope.launch {
            val on = { p: BuilderProgress -> if (isActive) _run.update { r -> if (r?.progress != null) r.copy(progress = p) else r } }
            val teams = try { work(on) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            _run.value = BuildRun(from, null, teams)
            if ((shown[from.main] ?: 0) <= 0) { unseen = true; _ended.trySend(BuildEnded(from.main, teams == null)) }
        }
    }

    fun stop() { job?.cancel(); unseen = false; _run.value = null }

    /** What was found for [main] has done its work: saved, or the page went back to its steps. */
    fun forget(main: String?) { if (_run.value?.let { it.from.main == main && it.progress == null } == true) stop() }

    /** The page about [main] is on screen ([on]) or not: what ends on screen needs no message. */
    fun shown(main: String?, on: Boolean) {
        shown[main] = (shown[main] ?: 0) + if (on) 1 else -1
        if (on && _run.value?.from?.main == main) unseen = false
    }

    /** The page about [main] is gone for good. Teams nobody has seen wait for the next visit. */
    fun left(main: String?) { if (!unseen) forget(main) }
}

/** The words of the message about [ended]: "The team around Mega Pinsir is ready". */
internal fun buildEndedText(ended: BuildEnded, nameOf: (String) -> String): String {
    val what = ended.main?.let { "The team around ${nameOf(it)}" } ?: "Your team"
    return if (ended.failed) "$what couldn't be built" else "$what is ready"
}
