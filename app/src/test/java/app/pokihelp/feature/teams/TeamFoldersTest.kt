package app.pokihelp.feature.teams

import app.pokihelp.FlakyStore
import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.releaseMain
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TeamFoldersTest {
    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = releaseMain()

    private val teams = listOf(Team("1", "A", folder = "vgc"), Team("2", "B"), Team("3", "C", folder = "Fun"), Team("4", "D", folder = "vgc"))

    @Test fun foldersAreCountedAToZ() {
        assertEquals(listOf("Fun" to 1, "vgc" to 2), folderCounts(teams.map { it.folder }).toList())
        assertEquals(emptyMap<String, Int>(), folderCounts(listOf(null, null)))
    }

    @Test fun undoOfAMoveNeverTouchesANewerOne() {
        val moved = teamMovedTo(teams[0], "1", "Fun")
        assertEquals("vgc", moveUndone(moved, "1", "vgc", "Fun").folder)
        assertEquals("New", moveUndone(moved.copy(folder = "New"), "1", "vgc", "Fun").folder)
        assertEquals("Fun", moveUndone(teams[2], "1", "vgc", "Fun").folder) // another team
        assertEquals("Moved Rain to Fun", movedWords("Rain", "vgc", "Fun"))
        assertEquals("Took Rain out of vgc", movedWords("Rain", "vgc", null))
    }

    @Test fun folderNamesAreCleaned() {
        assertNull(cleanFolderName("   "))
        assertEquals("VGC", cleanFolderName("  VGC "))
        assertEquals(FOLDER_NAME_MAX_CHARS, cleanFolderName("x".repeat(100))!!.length)
    }

    private fun vm(store: TeamsStore, saver: TeamSaver = TeamSaver(store, CoroutineScope(Dispatchers.Default))) = TeamsViewModel(RealData.data, store, saver)

    private suspend fun folders(store: TeamsStore, want: List<String?>) =
        withTimeout(5_000) { store.teams.first { s -> s.teams.map { it.folder } == want } }

    @Test fun moveRenameAndDeleteFolderNeverDeleteTeams() = runBlocking<Unit> {
        val store = TeamsStore(FlakyStore(), io = Dispatchers.Unconfined)
        store.update { teams }
        val vm = vm(store)
        vm.moveToFolder("2", " New ")
        folders(store, listOf("vgc", "New", "Fun", "vgc"))
        val saved = CompletableDeferred<String>()
        vm.renameFolder("vgc", " Fun ") { saved.complete(it) } // onto an existing name: the two merge
        assertEquals("Fun", withTimeout(5_000) { saved.await() }) // the list keeps the renamed folder chosen by it
        folders(store, listOf("Fun", "New", "Fun", "Fun"))
        vm.deleteFolder("Fun")
        assertEquals(listOf("1", "2", "3", "4"), folders(store, listOf(null, "New", null, null)).teams.map { it.id })
        vm.moveToFolder("2", "")
        folders(store, listOf(null, null, null, null))
    }

    /** Undo of a delete goes between the old neighbours, also after teams were added, moved or deleted. */
    @Test fun aDeletedTeamComesBackBetweenItsNeighbours() {
        fun list(vararg ids: String) = ids.map { Team(it, it) }
        fun back(now: List<Team>) = restoredTo(now, removedFrom(list("a", "b", "c", "d"), "c", null)!!.second).map { it.id }
        assertEquals(listOf("a", "b", "c", "d"), back(list("a", "b", "d")))
        assertEquals(listOf("new", "a", "b", "c", "d"), back(list("new", "a", "b", "d")))
        assertEquals(listOf("a", "c", "d"), back(list("a", "d")))
        assertEquals(listOf("new", "c", "d"), back(list("new", "d")))
        assertEquals(listOf("x", "y", "c", "z"), back(list("x", "y", "z")))
        assertEquals(listOf("a", "c"), back(list("a", "c")))
    }

    @Test fun aFolderHasRenameAndDeleteWithWhatHappensToItsTeams() {
        val done = mutableListOf<String>()
        val actions = folderActions("Rename folder", "Rain", 2, { done += "rename $it" }, { done += "delete $it" })
        assertEquals(listOf("Rename folder", "Delete folder"), actions.map { it.label })
        assertEquals("Its 2 teams stay", actions[1].detail)
        assertEquals("Its team stays", folderActions("Rename", "Rain", 1, {}, {})[1].detail)
        actions.forEach { it.onClick() }
        assertEquals(listOf("rename Rain", "delete Rain"), done)
    }

    @Test fun aSaverWriteNeverChangesTheStoredFolder() = runBlocking<Unit> {
        val store = TeamsStore(FlakyStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A", folder = "New")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default))
        saver.save(Team("a", "A", note = "edit", folder = "Old"))
        val saved = withTimeout(5_000) { store.teams.first { it.teams.single().note == "edit" } }.teams.single()
        assertEquals("New", saved.folder)
    }

    @Test fun aStaleEditorDoesNotUndoAMoveOrARename() = runBlocking<Unit> {
        val store = TeamsStore(FlakyStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "Old")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default))
        val editor = TeamEditorViewModel(RealData.data, store, saver, "a", work = Dispatchers.Unconfined)
        withTimeout(5_000) { editor.state.first { it is TeamEditorScreenState.Ready } }
        // Editor kept alive on another tab's stack while the list moves and renames the team.
        val list = vm(store, saver)
        list.moveToFolder("a", "Rain")
        list.rename("a", "New")
        withTimeout(5_000) { store.teams.first { it.teams.single().let { t -> t.folder == "Rain" && t.name == "New" } } }
        withTimeout(5_000) { editor.state.first { (it as? TeamEditorScreenState.Ready)?.ui?.team?.name == "New" } }
        editor.onNote("Back in the editor")
        val saved = withTimeout(5_000) { store.teams.first { it.teams.single().note == "Back in the editor" } }.teams.single()
        assertEquals("Rain", saved.folder)
        assertEquals("New", saved.name)
    }

    @Test fun deleteFolderCanBeUndone() = runBlocking<Unit> {
        val store = TeamsStore(FlakyStore(), io = Dispatchers.Unconfined)
        store.update { teams }
        val vm = vm(store)
        val ids = kotlinx.coroutines.CompletableDeferred<List<String>>()
        vm.deleteFolder("vgc") { ids.complete(it) }
        assertEquals(listOf("1", "4"), withTimeout(5_000) { ids.await() })
        folders(store, listOf(null, null, "Fun", null))
        vm.undoDeleteFolder("vgc", ids.await())
        folders(store, listOf("vgc", null, "Fun", "vgc"))
    }

    @Test fun aMoveIsNotUndoneByAnOlderPendingEditorCopy() = runBlocking<Unit> {
        val flaky = FlakyStore()
        val store = TeamsStore(flaky)
        store.update { listOf(Team("a", "Old")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 500L }
        flaky.failWrites.set(Int.MAX_VALUE)
        saver.save(Team("a", "Old", note = "edited"))
        withTimeout(5_000) { saver.failing.first { "a" in it } }
        flaky.failWrites.set(0)
        vm(store, saver).moveToFolder("a", "VGC")
        withTimeout(5_000) { saver.pending.first { it.isEmpty() } }
        val saved = withTimeout(5_000) { store.teams.first { it.teams.single().note == "edited" } }.teams.single()
        assertEquals("VGC", saved.folder)
    }
}
