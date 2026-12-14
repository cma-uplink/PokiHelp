package app.pokihelp.core.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * The one writer for editor saves, app-wide (owned by AppContainer, runs on the app scope).
 * It keeps only the newest unsaved copy of each team: a newer edit replaces an older pending one, never the reverse,
 * so a stale copy can't overwrite a newer one when a failing disk recovers. Failed writes retry with capped backoff
 * until they succeed. Editors read [pending] first when they open, so unsaved edits survive leaving the screen.
 */
class TeamSaver(
    private val store: TeamsStore,
    scope: CoroutineScope,
    private val retryDelayMs: (attempt: Int) -> Long = { 500L shl minOf(it, 4) }, // 0.5 s, 1, 2, 4, then 8 s
) {
    private val _pending = MutableStateFlow<Map<String, Team>>(emptyMap())
    /** Copies not yet written, by team id. */
    val pending: StateFlow<Map<String, Team>> = _pending.asStateFlow()

    private val _failing = MutableStateFlow<Set<String>>(emptySet())
    /** Ids whose last save attempt failed; the editor shows "Couldn't save. Retrying…" for these. */
    val failing: StateFlow<Set<String>> = _failing.asStateFlow()

    private val wake = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            for (signal in wake) {
                var attempt = 0
                while (true) {
                    val batch = _pending.value
                    if (batch.isEmpty()) break
                    if (write(batch)) {
                        attempt = 0
                        _failing.value = emptySet()
                        // Drop only what was written; an edit made during the write stays pending and goes next.
                        _pending.update { now -> now.filter { (id, team) -> batch[id] != team } }
                    } else {
                        _failing.value = batch.keys
                        delay(retryDelayMs(attempt++))
                    }
                }
            }
        }
    }

    /** A rename from the list also renames the pending copy, so an older unsaved copy can't put the old name back. */
    fun rename(id: String, name: String) = _pending.update { p -> p[id]?.let { p + (id to it.copy(name = name)) } ?: p }

    /** A list-side change (folder move, rename, delete) applied to pending copies too, so an older copy can't undo it. */
    fun amend(change: (Team) -> Team) = _pending.update { p -> p.mapValues { change(it.value) } }

    fun save(team: Team) {
        _pending.update { it + (team.id to team) }
        wake.trySend(Unit)
    }

    /** One store write for every pending team. Teams deleted meanwhile are not brought back. Never throws but cancellation. */
    private suspend fun write(batch: Map<String, Team>): Boolean = try {
        store.update { list -> list.map { batch[it.id] ?: it } }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }
}
