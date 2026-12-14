package app.pokihelp.feature.teams

import app.pokihelp.FlakyStore
import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamsStore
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

@OptIn(ExperimentalCoroutinesApi::class)
class TeamFoldersTest {
    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = Dispatchers.resetMain()

    private val teams = listOf(Team("1", "A", folder = "vgc"), Team("2", "B"), Team("3", "C", folder = "Fun"), Team("4", "D", folder = "vgc"))

    @Test fun groupsAreFoldersAToZThenNoFolder() {
        val g = groupByFolder(teams) { it.folder }
        assertEquals(listOf("Fun", "vgc", null), g.map { it.folder })
        assertEquals(listOf("1", "4"), g[1].items.map { it.id }) // list order kept inside a folder
        assertEquals(listOf("Fun", "vgc"), folderNames(teams))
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
        val store = TeamsStore(FlakyStore())
        store.update { teams }
        val vm = vm(store)
        vm.moveToFolder("2", " New ")
        folders(store, listOf("vgc", "New", "Fun", "vgc"))
        vm.renameFolder("vgc", "Fun") // onto an existing name: the two merge
        folders(store, listOf("Fun", "New", "Fun", "Fun"))
        vm.deleteFolder("Fun")
        assertEquals(listOf("1", "2", "3", "4"), folders(store, listOf(null, "New", null, null)).teams.map { it.id })
        vm.moveToFolder("2", "")
        folders(store, listOf(null, null, null, null))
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
