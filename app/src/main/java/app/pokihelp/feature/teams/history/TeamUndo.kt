package app.pokihelp.feature.teams.history

import app.pokihelp.core.data.Team
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * H14: the editor's in-memory undo stack. The editor VM records every edit with its coalescing [key] (`sp:<slot>:<stat>`,
 * `name`, `note`, or null) and runs [undo]/[redo] results through its normal edit path. Stub until SP6: keeps nothing.
 */
class TeamUndo {
    private val _canUndo = MutableStateFlow(false)
    private val _canRedo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    fun record(before: Team, after: Team, key: String?) {}
    fun undo(): Team? = null
    fun redo(): Team? = null
}
