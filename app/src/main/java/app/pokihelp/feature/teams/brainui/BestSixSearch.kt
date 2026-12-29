package app.pokihelp.feature.teams.brainui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/** A search that ended while nobody looked at its page: [around] opens the page again, [anchor] is the Pokémon the team is built around. */
data class BestSixEnded(val around: String?, val anchor: String?, val failed: Boolean)

/**
 * The Best 6 searches of the whole app (owner's answer 8), one [BestSixSession] per page ([around] of its route). A search goes on when
 * its page is left and through a rotation; only one runs at a time, so starting one stops the other. A session goes with its last page,
 * unless its search still runs or ended unseen: then it waits for the next visit.
 */
class BestSixSearch(
    private val scope: CoroutineScope,
    private val open: (around: String?, scope: CoroutineScope, onStart: () -> Unit, onEnd: () -> Unit) -> BestSixSession,
) {
    private class Entry(val scope: CoroutineScope) {
        lateinit var session: BestSixSession
        var pages = 0
        var shown = 0
        var unseen = false
    }

    private val entries = HashMap<String?, Entry>()
    private val _ended = Channel<BestSixEnded>(Channel.CONFLATED)
    /** The message that a search ended while its page was not on screen. */
    val ended: Flow<BestSixEnded> = _ended.receiveAsFlow()

    /** A page for [around] opens: its session, and whether it is a new one. Every call needs its [release]. */
    fun acquire(around: String?): Pair<BestSixSession, Boolean> {
        val old = entries[around]
        val entry = old ?: Entry(CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext.job))).also { e ->
            entries[around] = e
            e.session = open(around, e.scope, { started(e) }, { ended(around, e) })
        }
        entry.pages++
        return entry.session to (old == null)
    }

    /** That page is gone for good (left with Back, not rotated). */
    fun release(around: String?) {
        val e = entries[around] ?: return
        e.pages--
        closeIfDone(around, e)
    }

    /** The page for [around] is on screen ([on]) or not: what ends on screen needs no message. */
    fun shown(around: String?, on: Boolean) {
        val e = entries[around] ?: return
        e.shown += if (on) 1 else -1
        if (on) e.unseen = false
    }

    private fun started(entry: Entry) {
        entries.values.filter { it !== entry && it.session.state.value is BestSixState.Running }.forEach { it.session.cancel() }
        entries.filter { it.value !== entry }.toList().forEach { (k, e) -> closeIfDone(k, e) }
    }

    private fun ended(around: String?, e: Entry) {
        if (e.shown > 0) return
        e.unseen = true
        _ended.trySend(BestSixEnded(around, e.session.anchor.value, e.session.state.value is BestSixState.Failed))
    }

    private fun closeIfDone(around: String?, e: Entry) {
        if (e.pages > 0 || e.unseen || e.session.state.value is BestSixState.Running) return
        entries.remove(around)
        e.scope.cancel()
    }
}

/** The words of the message about [ended]: "Best 6 is ready". */
internal fun bestSixEndedText(ended: BestSixEnded, nameOf: (String) -> String): String {
    val what = ended.anchor?.let { "The team around ${nameOf(it)}" } ?: BEST_SIX_NAME
    return if (ended.failed) "$what couldn't be built" else "$what is ready"
}

/** Holds the page's [session] while the page lives, and its choices for when Android ends the process ([saved]). */
class BestSixViewModel(private val search: BestSixSearch, private val around: String?, saved: SavedStateHandle) : ViewModel() {
    val session: BestSixSession

    init {
        val (s, isNew) = search.acquire(around)
        session = s
        if (isNew) saved.get<String>(CHOICES)?.let { text -> runCatching { json.decodeFromString(BestSixChoices.serializer(), text) }.getOrNull() }?.let(s::restore)
        viewModelScope.launch { s.choices.collect { saved[CHOICES] = json.encodeToString(BestSixChoices.serializer(), it) } }
    }

    fun shown(on: Boolean) = search.shown(around, on)

    override fun onCleared() = search.release(around)

    private companion object {
        const val CHOICES = "choices"
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    }
}
