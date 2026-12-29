package app.pokihelp.feature.collection

import app.pokihelp.feature.teams.rankedThreats
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.CollectionState
import app.pokihelp.core.data.CollectionStore
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.domain.brain.Suggestion
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.RankedThreat
import app.pokihelp.feature.teams.teamRoster
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val COLLECTION_SAVE_FAILED = "Couldn't save My Pokémon. Try again."

/** A snackbar line; [undo] adds an Undo action. */
/** [kind] carries the outcome for the result blip; null leaves it to the wording (PixelSnackbarHost). */
data class CollectionMessage(val text: String, val kind: ResultKind? = null, val undo: (() -> Unit)? = null)

/** Writes My Pokémon and reports failures; shared by the screens and the small hooks (toggle, editor actions). */
class CollectionWriter(private val store: CollectionStore, private val clock: () -> Long = System::currentTimeMillis) {
    val now: Long get() = clock()

    /** False when nothing was saved (an unreadable list, a disk error). */
    suspend fun write(change: (List<OwnedEntry>) -> List<OwnedEntry>): Boolean =
        try { store.update(change) } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
}

/** My Pokémon screen (spec 6.4): the collection, its progress, strong picks from the brain, and the actions on them. */
@OptIn(ExperimentalCoroutinesApi::class)
class CollectionViewModel(
    private val data: GameData,
    store: CollectionStore,
    teams: TeamsStore,
    saver: TeamSaver,
    brains: Flow<TeamBrain>,
    clock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    /** Where the heavy work runs; tests pass an inline dispatcher so no real thread outlives them. */
    private val work: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default,
    /** The usage the app shows for the format, for "Missing picks". */
    usage: Flow<BestUsage?> = flowOf(null),
) : ViewModel() {
    private val writer = CollectionWriter(store, clock)
    val roster = teamRoster(data)

    /** Null until read once. */
    val state: StateFlow<CollectionState?> = store.state.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Every readable team, unsaved editor copies included (spec 6.4). */
    private val allTeams: Flow<List<Team>> = combine(teams.teams, saver.pending) { s, p -> s.teams.map { p[it.id] ?: it } }

    val progress: StateFlow<CollectionProgress?> = combine(store.state, allTeams) { c, t ->
        if (c.error) null else collectionProgress(data, c.entries, t, roster)
    }.flowOn(work).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The most used Pokémon the user does not have; null while reading, empty with no usage numbers. */
    val missing: StateFlow<List<RankedThreat>?> = combine(store.state, usage) { c, u ->
        missingMostUsed(rankedThreats(u, data.species), c.entries.mapTo(HashSet()) { it.speciesId })
    }.flowOn(work).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** "Strong picks you don't have": null while working; a failing brain shows none. */
    val strongPicks: StateFlow<List<Suggestion>?> = brains
        .mapLatest { b -> withContext(work) { b.strongPicks(10) { ensureActive() } } }
        .catch { if (it is CancellationException) throw it else emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = Channel<CollectionMessage>(Channel.BUFFERED)
    val messages: Flow<CollectionMessage> = _messages.receiveAsFlow()

    private fun write(onSaved: () -> Unit = {}, change: (List<OwnedEntry>) -> List<OwnedEntry>) {
        viewModelScope.launch { if (writer.write(change)) onSaved() else _messages.trySend(CollectionMessage(COLLECTION_SAVE_FAILED, ResultKind.Failure)) }
    }

    private fun name(id: String) = displayName(data, id)

    fun add(key: String) = write({ _messages.trySend(CollectionMessage("Added ${name(key)} to My Pokémon", ResultKind.Success)) }) { addOwned(it, key, writer.now) }

    fun remove(key: String) = write({ _messages.trySend(CollectionMessage("Removed ${name(key)} from My Pokémon", ResultKind.Neutral)) }) { removeOwned(it, key) }

    fun setShiny(key: String, on: Boolean) = write { setOwnedShiny(it, key, on) }

    fun deleteBuild(key: String, build: OwnedBuild) {
        var index = -1
        write({ _messages.trySend(CollectionMessage("Deleted ${buildName(build, index)}", ResultKind.Neutral) { write { restoreBuild(it, key, build, index) } }) }) { list ->
            index = list.firstOrNull { it.speciesId == key }?.builds?.indexOfFirst { it.id == build.id } ?: -1
            deleteBuild(list, key, build.id)
        }
    }

    fun addFromTeams() {
        viewModelScope.launch {
            val teams = allTeams.first()
            var r: OwnedAdded? = null
            if (writer.write { addFromTeams(it, teams, data, writer.now, newId).also { a -> r = a }.entries }) r?.let { _messages.trySend(CollectionMessage(addFromTeamsMessage(it))) }
            else _messages.trySend(CollectionMessage(COLLECTION_SAVE_FAILED, ResultKind.Failure))
        }
    }

    /** "Mark all as owned" for the Pokémon in teams that aren't marked. */
    fun markAll(keys: List<String>) = write({ _messages.trySend(CollectionMessage("${addedWords(keys.size, 0)} to My Pokémon.", ResultKind.Success)) }) { list ->
        keys.fold(list) { acc, k -> addOwned(acc, k, writer.now) }
    }
}
