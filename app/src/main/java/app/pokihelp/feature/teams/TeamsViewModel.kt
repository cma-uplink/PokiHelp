package app.pokihelp.feature.teams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

/** A deleted team and where it was, so Undo puts it back in place. */
data class RemovedTeam(val team: Team, val index: Int)

/** My Teams: the saved list and the actions on whole teams. */
class TeamsViewModel(private val data: GameData, private val store: TeamsStore) : ViewModel() {
    /** Null until the store has been read once. */
    val teams: StateFlow<List<Team>?> = store.teams.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun newId() = UUID.randomUUID().toString()

    /** Adds an empty team at the top, then hands its id back so the screen can open it. */
    fun create(onCreated: (String) -> Unit) {
        val id = newId()
        viewModelScope.launch {
            store.update { listOf(Team(id, newTeamName(it.map(Team::name)))) + it }
            onCreated(id)
        }
    }

    fun rename(id: String, name: String) {
        val n = name.trim().ifEmpty { return }
        viewModelScope.launch { store.update { list -> list.map { if (it.id == id) it.copy(name = n) else it } } }
    }

    fun duplicate(id: String) {
        viewModelScope.launch {
            store.update { list ->
                val i = list.indexOfFirst { it.id == id }
                if (i < 0) list else list.toMutableList().apply { add(i + 1, duplicateTeam(list[i], newId(), list.map(Team::name))) }
            }
        }
    }

    /** Deletes now and returns what Undo needs, or null if the team is already gone. */
    fun delete(id: String): RemovedTeam? {
        val list = teams.value ?: return null
        val i = list.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return null
        viewModelScope.launch { store.update { now -> now.filterNot { it.id == id } } }
        return RemovedTeam(list[i], i)
    }

    fun restore(removed: RemovedTeam) {
        viewModelScope.launch {
            store.update { list ->
                if (list.any { it.id == removed.team.id }) list
                else list.toMutableList().apply { add(removed.index.coerceAtMost(size), removed.team) }
            }
        }
    }

    /** Saves a pasted Showdown team as a new team. Null when the text holds no Pokémon we know. */
    fun import(text: String, onImported: (id: String, notes: List<String>) -> Unit): ImportResult? {
        val result = parseShowdownTeam(text, data).takeIf { it.slots.isNotEmpty() } ?: return null
        val id = newId()
        viewModelScope.launch {
            store.update { list ->
                val names = list.map(Team::name)
                val name = result.name?.takeIf { it !in names } ?: result.name?.let { copyName(it, names) } ?: newTeamName(names)
                listOf(Team(id, name, result.slots + List(TEAM_SIZE - result.slots.size) { TeamSlot() })) + list
            }
            onImported(id, result.notes)
        }
        return result
    }
}
