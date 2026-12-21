package app.pokihelp.feature.teams.history

import app.pokihelp.core.data.Team
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

const val UNDO_STEPS = 50
const val UNDO_COALESCE_MS = 1000L

/**
 * H14: the editor's in-memory undo stack (spec 10.3). The editor VM records every edit with its coalescing [key]
 * (`sp:<slot>:<stat>`, `name`, `note`, or null) and runs [undo]/[redo] results through its normal edit path. Edits with
 * the same non-null key less than [coalesceMs] apart make one step; a new edit clears redo; the oldest steps past
 * [limit] are dropped. Main thread only, like the VM that owns it.
 */
class TeamUndo(private val clock: () -> Long = System::currentTimeMillis, private val limit: Int = UNDO_STEPS, private val coalesceMs: Long = UNDO_COALESCE_MS) {
    private val past = ArrayDeque<Team>()
    private val future = ArrayDeque<Team>()
    private var current: Team? = null
    private var lastKey: String? = null
    private var lastAt = 0L

    private val _canUndo = MutableStateFlow(false)
    private val _canRedo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    fun record(before: Team, after: Team, key: String?) {
        val now = clock()
        val merge = key != null && key == lastKey && now - lastAt < coalesceMs && past.isNotEmpty()
        if (!merge) {
            past.addLast(before)
            while (past.size > limit) past.removeFirst()
        }
        future.clear()
        current = after
        lastKey = key
        lastAt = now
        publish()
    }

    /**
     * A rename made outside the editor (the Teams list) is newer than every step, so every step keeps it. A step it leaves
     * the same as its neighbour toward the present goes, so undo never spends a press on nothing.
     */
    fun rename(name: String) {
        val now = current?.copy(name = name) ?: return // nothing recorded: no steps to change
        current = now
        fun keepName(steps: ArrayDeque<Team>) { // nearest to the present is last in both stacks
            val renamed = steps.map { it.copy(name = name) }
            steps.clear()
            var next = now
            for (t in renamed.asReversed()) if (t != next) { steps.addFirst(t); next = t }
        }
        keepName(past)
        keepName(future)
        lastKey = null
        publish()
    }

    fun undo(): Team? = step(past, future)

    fun redo(): Team? = step(future, past)

    private fun step(from: ArrayDeque<Team>, to: ArrayDeque<Team>): Team? {
        val target = from.removeLastOrNull() ?: return null
        current?.let(to::addLast)
        current = target
        lastKey = null // the next edit starts its own step
        publish()
        return target
    }

    private fun publish() {
        _canUndo.value = past.isNotEmpty()
        _canRedo.value = future.isNotEmpty()
    }
}
