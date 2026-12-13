package app.pokihelp.feature.teams

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.Stat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class TeamEditorViewModelTest {
    private val data = RealData.data

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined) // real dispatching: DataStore resumes on its own threads
    @After fun tearDown() = Dispatchers.resetMain()

    private fun store() = TeamsStore(PreferenceDataStoreFactory.create {
        File.createTempFile("teams", ".preferences_pb").also { it.delete(); it.deleteOnExit() }
    })

    private suspend fun ready(vm: TeamEditorViewModel) =
        (withTimeout(5_000) { vm.state.first { it !is TeamEditorScreenState.Loading } } as TeamEditorScreenState.Ready).ui

    @Test fun editsShowAtOnceRespectSpLimitsAndAreSaved() = runBlocking {
        val store = store()
        store.update { listOf(Team("a", "A")) }
        val vm = TeamEditorViewModel(data, store, "a", CoroutineScope(Dispatchers.Default))
        ready(vm)
        vm.onSpecies(0, "garchompmega") // Megas come from the stone, not the picker
        assertNull(ready(vm).team.slots[0].speciesId)
        vm.onSpecies(0, "garchomp")
        (0..32).forEach { vm.onSp(0, Stat.ATK, it) } // a slider drag
        vm.onSp(0, Stat.SPE, 40) // over the per-stat cap
        vm.onSp(0, Stat.HP, 32) // only 2 of 66 left
        vm.onMove(0, 0, "earthquake")
        vm.onMove(0, 1, "fakeout") // Garchomp can't learn it
        val slot = ready(vm).team.slots[0]
        assertEquals(Stats(2, 32, 0, 0, 0, 32), slot.sp)
        assertEquals(listOf("earthquake", null, null, null), slot.moves)
        val saved = withTimeout(5_000) { store.teams.first { it.single().slots[0] == slot } }
        assertEquals(slot, saved.single().slots[0])
    }

    @Test fun missingTeamSaysSo() = runBlocking {
        val vm = TeamEditorViewModel(data, store(), "gone", CoroutineScope(Dispatchers.Default))
        assertEquals(TeamEditorScreenState.Missing, withTimeout(5_000) { vm.state.first { it !is TeamEditorScreenState.Loading } })
    }
}
