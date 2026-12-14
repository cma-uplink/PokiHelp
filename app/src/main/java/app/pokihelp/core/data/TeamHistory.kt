package app.pokihelp.core.data

import kotlinx.serialization.Serializable

/** One saved version of a team. [kind]: "edit", "opened", "before-restore" or "restore". */
@Serializable
data class TeamVersion(val id: String, val at: Long, val team: Team, val label: String? = null, val kind: String = "edit")

/** The editor reports here; SP6's TeamHistoryStore records versions. */
interface TeamHistoryRecorder {
    fun onEdited(team: Team)
    /** The editor's first Ready state; records an "opened" version when the team has no history yet. */
    fun onOpened(team: Team)
}

object NoTeamHistory : TeamHistoryRecorder { override fun onEdited(team: Team) {}; override fun onOpened(team: Team) {} }
