package app.pokihelp.core.data

import app.pokihelp.MemoryPrefsStore
import app.pokihelp.RealData
import app.pokihelp.feature.teams.TeamEditorScreenState
import app.pokihelp.feature.teams.TeamEditorViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import app.pokihelp.releaseMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TeamEditBusTest {
    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = releaseMain()

    private suspend fun storeWith(vararg teams: Team) = TeamsStore(MemoryPrefsStore()).also { s -> s.update { teams.toList() } }

    @Test fun applySavesForAClosedEditorAndTellsAnOpenOne() = runBlocking<Unit> {
        val store = storeWith(Team("a", "A"))
        val bus = TeamEditBus(TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L })
        val heard = async(start = CoroutineStart.UNDISPATCHED) { bus.edits.first() }
        bus.apply(Team("a", "Rain"))
        assertEquals(Team("a", "Rain"), heard.await())
        withTimeout(5_000) { store.teams.first { it.teams.single().name == "Rain" } }
    }

    @Test fun anOpenEditorAppliesBusEditsForItsTeamOnlyAndKeepsThemSaved() = runBlocking<Unit> {
        val store = storeWith(Team("a", "A"), Team("b", "B"))
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }
        val bus = TeamEditBus(saver)
        val vm = TeamEditorViewModel(RealData.data, store, saver, "a", edits = bus.edits, work = Dispatchers.Unconfined)
        // The screen state follows an edit from another thread, so wait for the team that is expected.
        suspend fun team(expected: (Team) -> Boolean = { true }) =
            (withTimeout(5_000) { vm.state.first { it is TeamEditorScreenState.Ready && expected(it.ui.team) } } as TeamEditorScreenState.Ready).ui.team
        team()
        vm.onRename("Mine") // the editor's in-memory copy
        bus.apply(Team("b", "Other team"))
        bus.apply(team { it.name == "Mine" }.copy(note = "Gave Shuca Berry"))
        team { it == Team("a", "Mine", note = "Gave Shuca Berry") }
        // The editor's later edit builds on the bus edit instead of overwriting it.
        vm.onRename("Mine 2")
        val saved = withTimeout(5_000) { store.teams.first { s -> s.teams.first { it.id == "a" }.name == "Mine 2" } }
        assertEquals("Gave Shuca Berry", saved.teams.first { it.id == "a" }.note)
    }
}
