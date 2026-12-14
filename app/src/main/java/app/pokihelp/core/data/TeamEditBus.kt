package app.pokihelp.core.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Team changes made outside the editor (weakness fixes, history restore). The open editor keeps an in-memory copy that
 * would overwrite a plain store write, so changes go through here: saved for a closed editor, applied by an open one.
 */
class TeamEditBus(private val saver: TeamSaver) {
    private val _edits = MutableSharedFlow<Team>(replay = 0, extraBufferCapacity = 8)
    val edits: SharedFlow<Team> = _edits.asSharedFlow()

    /** Saves through TeamSaver (so a closed editor reads it next time) and tells an open editor to apply it. */
    fun apply(team: Team) {
        saver.save(team)
        _edits.tryEmit(team)
    }
}
