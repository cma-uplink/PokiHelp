package app.pokihelp.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.pokihelp.core.domain.Nature
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import androidx.datastore.preferences.core.Preferences as Prefs

const val TEAM_SIZE = 6
const val MOVES_PER_SLOT = 4

/** One team member. Ids point into [GameData]; a null species is an empty slot. [moves] always has [MOVES_PER_SLOT] entries. */
@Serializable
data class TeamSlot(
    val speciesId: String? = null,
    val ability: String? = null,
    val item: String? = null,
    val nature: Nature = Nature.HARDY,
    val sp: Stats = Stats.ZERO,
    val moves: List<String?> = List(MOVES_PER_SLOT) { null },
)

@Serializable
data class Team(val id: String, val name: String, val slots: List<TeamSlot> = List(TEAM_SIZE) { TeamSlot() })

val Context.teamsDataStore: DataStore<Prefs> by preferencesDataStore(name = "teams")

/** Saved teams as one JSON list in DataStore (spec: no Room). */
class TeamsStore(private val store: DataStore<Prefs>) {
    private val key = stringPreferencesKey("teams_json")
    private val serializer = ListSerializer(Team.serializer())

    /** Saved teams in list order. JSON this build can't read shows as no teams and is left untouched (see [update]). */
    val teams: Flow<List<Team>> = store.data.map { decode(it[key]) ?: emptyList() }

    suspend fun update(change: (List<Team>) -> List<Team>) {
        store.edit { p ->
            val now = decode(p[key]) ?: return@edit // never overwrite saved teams we failed to read
            p[key] = GameJson.encodeToString(serializer, change(now))
        }
    }

    private fun decode(raw: String?): List<Team>? =
        if (raw == null) emptyList() else runCatching { GameJson.decodeFromString(serializer, raw) }.getOrNull()
}
