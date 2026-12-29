package app.pokihelp.core.data

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.RealData
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.builder.mainSlotOf
import app.pokihelp.feature.collection.hasBuild
import app.pokihelp.feature.collection.upsertBuild
import app.pokihelp.feature.teams.BackupRead
import app.pokihelp.feature.teams.TeamEditorScreenState
import app.pokihelp.feature.teams.TeamEditorViewModel
import app.pokihelp.feature.teams.decodeBackup
import app.pokihelp.feature.teams.encodeBackup
import app.pokihelp.feature.teams.formatShowdownTeam
import app.pokihelp.feature.teams.history.diffTeams
import app.pokihelp.feature.teams.page.AnalysisRunner
import app.pokihelp.feature.teams.page.pickerScoreKey
import app.pokihelp.feature.teams.share.decodeTeamCode
import app.pokihelp.feature.teams.share.encodeTeamCode
import app.pokihelp.feature.teams.weakness.undoChange
import app.pokihelp.releaseMain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** One builder, Task 1: the locks and the main Pokémon as they are saved, edited, backed up and shared. */
@OptIn(ExperimentalCoroutinesApi::class)
class SlotLocksTest {
    private val data = RealData.data
    private val key = stringPreferencesKey("teams_json")
    private val all = SlotLocks(pokemon = true, item = true, ability = true, nature = true, points = true)
    private val chomp = TeamSlot(
        "garchomp", "roughskin", "choicescarf", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", "dragonclaw", "rockslide", "protect"),
        keep = setOf(0, 2), locks = all,
    )
    private val mega = mon("venusaur", "sludgebomb", item = "venusaurite", nature = Nature.MODEST)
    private val team = Team("a", "Rain", listOf(chomp, mega) + List(4) { TeamSlot() }, main = "garchomp")

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = releaseMain()

    @Test fun teamsSavedBeforeLocksStillLoad() = runBlocking<Unit> {
        val ds = MemoryPrefsStore()
        // Exactly what 0.52.0 wrote: no "locks", no "main".
        ds.edit {
            it[key] = """[{"id":"a","name":"Rain","slots":[{"speciesId":"garchomp","ability":"roughskin","item":null,"nature":"JOLLY",""" +
                """"sp":{"hp":0,"atk":32,"def":0,"spa":0,"spd":0,"spe":32},"moves":["earthquake",null,null,null],"shiny":false,"keep":[0]}],"note":"","folder":null}]"""
        }
        val t = TeamsStore(ds).teams.first().teams.single()
        assertEquals(SlotLocks.NONE, t.slots[0].locks)
        assertEquals(setOf(0), t.slots[0].keep)
        assertNull(t.main)
    }

    @Test fun locksAndMainRoundTrip() = runBlocking<Unit> {
        val store = TeamsStore(MemoryPrefsStore())
        assertTrue(store.update { listOf(team) })
        assertEquals(team, store.teams.first().teams.single())
    }

    @Test fun aMainPokemonThatLeftFallsBackToTheMega() {
        assertEquals(0, mainSlotOf(data, team.slots, "garchomp"))
        assertEquals(1, mainSlotOf(data, team.slots, "incineroar"))
        assertEquals(1, mainSlotOf(data, team.slots, null))
        assertNull(mainSlotOf(data, listOf(chomp) + List(5) { TeamSlot() }, "incineroar"))
        // Saved by its Mega's id, it is still the Pokémon on the team.
        assertEquals(1, mainSlotOf(data, team.slots, "venusaurmega"))
    }

    private suspend fun ready(vm: TeamEditorViewModel) =
        (withTimeout(5_000) { vm.state.first { it !is TeamEditorScreenState.Loading } } as TeamEditorScreenState.Ready).ui

    private suspend fun editor(): TeamEditorViewModel {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(team) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Unconfined)) { 10L }
        return TeamEditorViewModel(data, store, saver, "a", work = Dispatchers.Unconfined, runner = AnalysisRunner(Dispatchers.Unconfined)).also { ready(it) }
    }

    @Test fun anotherSpeciesStartsWithoutLocksAndUndoBringsThemBack() = runBlocking<Unit> {
        val vm = editor()
        vm.onSpecies(0, "incineroar")
        ready(vm).team.slots[0].let { assertEquals(SlotLocks.NONE, it.locks); assertEquals(emptySet<Int>(), it.keep) }
        vm.onUndo()
        assertEquals(chomp, ready(vm).team.slots[0])
        vm.onClearSlot(0)
        assertEquals(TeamSlot(), ready(vm).team.slots[0])
        vm.onUndo()
        assertEquals(chomp, ready(vm).team.slots[0])
        vm.onClearSlot(0)
        assertNull(vm.onPutBack(0, chomp))
        assertEquals(chomp, ready(vm).team.slots[0])
    }

    @Test fun aWholeSetForAnotherSpeciesNeverBringsLocks() = runBlocking<Unit> {
        val vm = editor()
        vm.onApplySlot(0, mon("incineroar", "fakeout").copy(keep = setOf(0), locks = all))
        ready(vm).team.slots[0].let { assertEquals("incineroar", it.speciesId); assertEquals(SlotLocks.NONE, it.locks); assertEquals(emptySet<Int>(), it.keep) }
        vm.onUndo()
        vm.onApplySlot(0, chomp.copy(item = "lifeorb"))
        assertEquals("the same Pokémon keeps its locks", all, ready(vm).team.slots[0].locks)
    }

    @Test fun backupKeepsLocksAndMain() {
        assertEquals(listOf(team), (decodeBackup(encodeBackup(listOf(team))) as BackupRead.Ok).teams)
    }

    @Test fun sharingCarriesNoLocks() {
        val bare = team.copy(slots = team.slots.map { it.copy(keep = emptySet(), locks = SlotLocks.NONE) }, main = null)
        assertEquals(formatShowdownTeam(bare, data), formatShowdownTeam(team, data))
        assertEquals(encodeTeamCode(bare, data), encodeTeamCode(team, data))
        assertFalse("lock" in decodeTeamCode(encodeTeamCode(team, data))!!.lowercase())
    }

    @Test fun aLockIsNoChangedSet() {
        val bare = team.copy(slots = team.slots.map { it.copy(keep = emptySet(), locks = SlotLocks.NONE) })
        assertTrue(diffTeams(team.copy(slots = team.slots.map { it.copy(locks = SlotLocks.NONE) }), team, data).slots.isEmpty())
        assertEquals(pickerScoreKey(bare.slots, 5, true, emptyMap(), emptyMap()), pickerScoreKey(team.slots, 5, true, emptyMap(), emptyMap()))
        val owned = upsertBuild(emptyList(), "garchomp", OwnedBuild("b", slot = chomp), 1L)
        assertEquals(SlotLocks.NONE, owned.single().builds.single().slot.locks)
        assertTrue(hasBuild(owned, "garchomp", chomp))
    }

    @Test fun undoingAFixGivesTheLocksBack() {
        val after = team.copy(slots = listOf(mon("incineroar", "fakeout")) + team.slots.drop(1))
        assertEquals(chomp, undoChange(after, team, after).slots[0])
        val unlocked = team.copy(slots = listOf(chomp.copy(item = "lifeorb", locks = SlotLocks.NONE)) + team.slots.drop(1))
        assertEquals(chomp, undoChange(unlocked, team, unlocked).slots[0])
    }
}
