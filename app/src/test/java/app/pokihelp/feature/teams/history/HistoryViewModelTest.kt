package app.pokihelp.feature.teams.history

import androidx.lifecycle.viewModelScope
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.RealData
import app.pokihelp.SlowStore
import app.pokihelp.core.data.HistoryState
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamHistoryStore
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamVersion
import app.pokihelp.core.data.TeamsState
import app.pokihelp.releaseMain
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class HistoryViewModelTest {
    private val data = RealData.data
    private val stored = Team("t", "Stored", folder = "Rain")
    private val teams = TeamsState(listOf(stored))

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = releaseMain()

    @Test fun pendingCopyIsTheCurrentTeamAndRowsAreNewestFirstWithChanges() {
        val v1 = TeamVersion("1", 1, Team("t", "A"))
        val v2 = TeamVersion("2", 2, Team("t", "A", listOf(TeamSlot("garchomp"))))
        val ui = buildHistoryUi(data, "t", teams, mapOf("t" to Team("t", "Pending")), HistoryState(listOf(v1, v2)))
        assertEquals("Pending", ui.current!!.name)
        assertEquals(listOf("2", "1"), ui.versions.map { it.id })
        assertEquals(listOf("Added Garchomp"), ui.changes["2"])
        assertEquals(emptyList<String>(), ui.changes["1"])
        assertEquals(null, buildHistoryUi(data, "gone", teams, emptyMap(), HistoryState(emptyList())).current)
    }

    @Test fun diffResolvesVersionsNowAndMissingCases() {
        val v1 = TeamVersion("1", 1, Team("t", "A"))
        val h = HistoryState(listOf(v1))
        val now = buildDiffUi(data, "t", "1", "now", teams, emptyMap(), h) as DiffUi.Ready
        assertEquals(null, now.toAt)
        assertEquals(listOf("Name: A → Stored", "Folder: No folder → Rain"), summaryLines(now.diff))
        assertTrue((buildDiffUi(data, "t", "1", "1", teams, emptyMap(), h) as DiffUi.Ready).diff.isEmpty) // with itself: No changes
        assertEquals(DiffUi.VersionMissing, buildDiffUi(data, "t", "9", "now", teams, emptyMap(), h))
        assertEquals(DiffUi.TeamMissing, buildDiffUi(data, "gone", "1", "now", teams, emptyMap(), h))
        assertEquals(DiffUi.TeamsUnreadable, buildDiffUi(data, "t", "1", "now", TeamsState(emptyList(), error = true), emptyMap(), h))
    }

    @Test fun restoreRecordsBothVersionsThenAppliesWithIdAndFolderKept() = runBlocking {
        val store = TeamHistoryStore(MemoryPrefsStore(), flowOf(teams), CoroutineScope(Dispatchers.Default), debounceMs = 0)
        val old = Team("old-id", "Old", listOf(TeamSlot("garchomp")))
        assertTrue(store.restore(Team("t", "Seed"), TeamVersion("x", 0, old)) != null) // seeds one "restore" version
        val version = store.versions("t").first().versions.last()
        val applied = mutableListOf<Team>()
        val vm = HistoryViewModel(data, "t", flowOf(teams), MutableStateFlow(emptyMap()), store, work = Dispatchers.Unconfined) { applied += it }
        val collector = CoroutineScope(Dispatchers.Default).launchCollect(vm)
        withTimeout(5_000) { vm.state.filterNotNull().first { it.current != null } }
        val message = async(Dispatchers.Default) { withTimeout(5_000) { vm.messages.first() } }
        vm.restore(version, "Today 14:32")
        assertEquals("Restored the version from Today 14:32.", message.await().text)
        assertEquals(stored, message.await().undo) // what Undo puts back
        assertEquals(listOf(Team("t", "Old", listOf(TeamSlot("garchomp")), folder = "Rain")), applied)
        assertEquals(listOf("before-restore", "restore", "before-restore", "restore"), store.versions("t").first().versions.map { it.kind })
        collector.cancel()
        vm.viewModelScope.cancel() // its WhileSubscribed stop timer would otherwise fire later on the released Main
    }

    @Test fun undoPutsTheTeamBackOnlyWhileNothingElseChanged() = runBlocking {
        val store = TeamHistoryStore(MemoryPrefsStore(), flowOf(teams), CoroutineScope(Dispatchers.Default), debounceMs = 0)
        val pending = MutableStateFlow<Map<String, Team>>(emptyMap())
        val vm = HistoryViewModel(data, "t", flowOf(teams), pending, store, work = Dispatchers.Unconfined) { pending.value = mapOf("t" to it) }
        val collector = CoroutineScope(Dispatchers.Default).launchCollect(vm)
        withTimeout(5_000) { vm.state.filterNotNull().first { it.current != null } }
        val message = async(Dispatchers.Default) { withTimeout(5_000) { vm.messages.first() } }
        vm.restore(TeamVersion("x", 0, Team("t", "Old")), "Today 14:32")
        val restored = message.await()
        withTimeout(5_000) { vm.state.filterNotNull().first { it.current?.name == "Old" } }
        vm.undoRestore(restored)
        withTimeout(5_000) { vm.state.filterNotNull().first { it.current == stored } }
        // A newer edit is never overwritten.
        val edited = stored.copy(name = "Newer")
        pending.value = mapOf("t" to edited)
        withTimeout(5_000) { vm.state.filterNotNull().first { it.current == edited } }
        val told = async(Dispatchers.Default) { withTimeout(5_000) { vm.messages.first() } }
        vm.undoRestore(restored)
        assertTrue(told.await().text.startsWith("Your team changed since"))
        assertEquals(edited, pending.value["t"])
        collector.cancel()
        vm.viewModelScope.cancel()
    }

    @Test fun theNewestVersionIsNowWhileItIsTheTeamAsItStands() {
        val v1 = TeamVersion("1", 1, Team("t", "A"), kind = "opened")
        val v2 = TeamVersion("2", 2, stored.copy(folder = null))
        val ui = buildHistoryUi(data, "t", teams, emptyMap(), HistoryState(listOf(v1, v2)))
        assertEquals("2", ui.nowId)
        assertEquals("Team made", ui.lines["1"])
        assertEquals("Name: Stored", ui.lines["2"])
        assertEquals(null, buildHistoryUi(data, "t", teams, mapOf("t" to Team("t", "Pending")), HistoryState(listOf(v1, v2))).nowId)
    }

    @Test fun leavingMidRestoreStillAppliesTheTeam() = runBlocking {
        val slow = SlowStore()
        val store = TeamHistoryStore(slow, flowOf(teams), CoroutineScope(Dispatchers.Default))
        val applied = CompletableDeferred<Team>()
        val vm = HistoryViewModel(data, "t", flowOf(teams), MutableStateFlow(emptyMap()), store, work = Dispatchers.Unconfined) { applied.complete(it) }
        val collector = CoroutineScope(Dispatchers.Default).launchCollect(vm)
        withTimeout(5_000) { vm.state.filterNotNull().first { it.current != null } }
        vm.restore(TeamVersion("x", 0, Team("t", "Old")), "Today 14:32")
        vm.viewModelScope.cancel()
        slow.gate.complete(Unit)
        assertEquals("Old", withTimeout(5_000) { applied.await() }.name)
        collector.cancel()
    }

    @Test fun restoringTheSameTeamChangesNothing() = runBlocking {
        val store = TeamHistoryStore(MemoryPrefsStore(), flowOf(teams), CoroutineScope(Dispatchers.Default))
        val applied = mutableListOf<Team>()
        val vm = HistoryViewModel(data, "t", flowOf(teams), MutableStateFlow(emptyMap()), store, work = Dispatchers.Unconfined) { applied += it }
        val collector = CoroutineScope(Dispatchers.Default).launchCollect(vm)
        withTimeout(5_000) { vm.state.filterNotNull().first { it.current != null } }
        val message = async(Dispatchers.Default) { withTimeout(5_000) { vm.messages.first() } }
        vm.restore(TeamVersion("v", 0, stored.copy(folder = null)), "Today 14:32")
        assertEquals("This version is the same as the team now.", message.await().text)
        assertEquals(emptyList<Team>(), applied)
        collector.cancel()
        vm.viewModelScope.cancel() // its WhileSubscribed stop timer would otherwise fire later on the released Main
    }

    /** Compare: a score that can't be worked out is said, instead of a tile that loads for ever. */
    @Test fun aFailedScoreIsSaid() = runBlocking {
        val store = TeamHistoryStore(MemoryPrefsStore(), flowOf(teams), CoroutineScope(Dispatchers.Default), debounceMs = 0)
        store.restore(Team("t", "Seed"), TeamVersion("x", 0, Team("t", "Old")))
        val id = store.versions("t").first().versions.last().id
        val vm = TeamDiffViewModel(data, "t", id, "now", flowOf(teams), flowOf(emptyMap()), store, flow { error("no brain") }, work = Dispatchers.Unconfined)
        assertTrue(withTimeout(5_000) { vm.scoreFailed.first { it } })
        assertEquals(null, vm.score.value)
        assertEquals(listOf("The score can't be worked out right now."), noGradeWords(null, true, "20 Dec", "Now"))
        assertEquals(emptyList<String>(), noGradeWords(null, false, "20 Dec", "Now"))
        assertEquals(listOf(null, "1 Pokémon unchanged", "4 Pokémon unchanged"), listOf(0, 1, 4).map(::unchangedWords))
        vm.viewModelScope.cancel()
    }

    @Test fun aSideWithoutAGradeSaysWhy() {
        val brain = app.pokihelp.core.domain.brain.BrainFixtures.usageBrain()
        val two = brain.score(listOf(TeamSlot("garchomp"), TeamSlot("rillaboom")) + List(4) { TeamSlot() })
        assertEquals(listOf("20 Dec: no grade with 2 of 6 Pokémon", "Now: no grade with 2 of 6 Pokémon"), noGradeWords(ScoreChange(two, two, emptyList()), false, "20 Dec", "Now"))
    }

    /** state is WhileSubscribed: keep one subscriber so it stays up. */
    private fun CoroutineScope.launchCollect(vm: HistoryViewModel) = launch(Dispatchers.Default) { vm.state.collect {} }
}
