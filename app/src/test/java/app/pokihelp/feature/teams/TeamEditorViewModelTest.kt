package app.pokihelp.feature.teams

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamHistoryRecorder
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.teams.page.Conditions
import app.pokihelp.feature.teams.page.DamagePair
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.SheetField
import app.pokihelp.feature.teams.page.TeamAnalysis
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.feature.teams.page.isUnfinished
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.runBlocking
import app.pokihelp.releaseMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TeamEditorViewModelTest {
    private val data = RealData.data

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined) // real dispatching: DataStore resumes on its own threads
    @After fun tearDown() = releaseMain()

    private suspend fun screen(vm: TeamEditorViewModel) = withTimeout(5_000) { vm.state.first { it !is TeamEditorScreenState.Loading } }
    private suspend fun ready(vm: TeamEditorViewModel) = (screen(vm) as TeamEditorScreenState.Ready).ui

    private fun vm(store: TeamsStore, id: String = "a", saver: TeamSaver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }) =
        TeamEditorViewModel(data, store, saver, id)

    @Test fun editsShowAtOnceRespectSpLimitsAndAreSaved() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val vm = vm(store)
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
        val saved = withTimeout(5_000) { store.teams.first { it.teams.single().slots[0] == slot } }
        assertEquals(slot, saved.teams.single().slots[0])
    }

    /** Venusaur's first ability is the one almost nobody runs, so a pick must not choose for the player. */
    @Test fun aNewPokemonStartsWithNoAbilityUnlessItHasOnlyOne() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val vm = vm(store)
        ready(vm)
        vm.onSpecies(0, "venusaur")
        val slot = ready(vm).team.slots[0]
        assertNull(slot.ability)
        assertTrue(isUnfinished(ready(vm).slots[0], data.rules))
        assertTrue(TeamWarning(0, "Venusaur has no ability yet.", SheetField.ABILITY) in validateTeam(ready(vm).team, data))
        val only = teamRoster(data).first { abilityIds(it).size == 1 }
        vm.onSpecies(1, only.id)
        assertEquals(only.abilities.slot0, ready(vm).team.slots[1].ability)
        saved(store, vm)
    }

    @Test fun failedSaveIsShownAndRetriedUntilTheLatestEditIsSaved() = runBlocking {
        val flaky = FlakyStore()
        val store = TeamsStore(flaky, io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val vm = vm(store)
        ready(vm)
        flaky.failWrites.set(Int.MAX_VALUE) // disk full
        vm.onSpecies(0, "garchomp")
        withTimeout(5_000) { vm.saveFailed.first { it } }
        vm.onRename("Rain  ") // a newer edit while the old one is failing; trailing spaces are trimmed on save
        flaky.failWrites.set(0) // space freed
        withTimeout(5_000) { vm.saveFailed.first { !it } }
        val saved = withTimeout(5_000) { store.teams.first { it.teams.single().name == "Rain" } }.teams.single()
        assertEquals("garchomp", saved.slots[0].speciesId)
        assertEquals("Rain  ", ready(vm).team.name) // the field keeps what was typed
    }

    @Test fun missingTeamSaysSo() = runBlocking {
        assertEquals(TeamEditorScreenState.Missing, screen(vm(TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined), "gone")))
    }

    @Test fun unreadableStoreSaysSo() = runBlocking {
        val ds = MemoryPrefsStore()
        ds.edit { it[stringPreferencesKey("teams_json")] = "{not json" }
        assertEquals(TeamEditorScreenState.Unreadable, screen(vm(TeamsStore(ds, io = Dispatchers.Unconfined))))
        assertEquals(TeamEditorScreenState.Unreadable, screen(vm(TeamsStore(FlakyStore(failReads = true), io = Dispatchers.Unconfined))))
    }

    @Test fun reopeningDuringFailingSavesShowsTheUnsavedCopyAndTheNewestEditWins() = runBlocking {
        val flaky = FlakyStore()
        val store = TeamsStore(flaky, io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }
        val first = vm(store, saver = saver)
        ready(first)
        flaky.failWrites.set(Int.MAX_VALUE) // disk full
        first.onSpecies(0, "garchomp") // v1, not saved
        withTimeout(5_000) { first.saveFailed.first { it } }
        // The user leaves (first is abandoned) and opens the team again: the unsaved v1 is there, not the stored v0.
        val second = vm(store, saver = saver)
        assertEquals("garchomp", ready(second).team.slots[0].speciesId)
        assertEquals(true, second.saveFailed.value)
        second.onSpecies(1, "incineroar") // v2, built on v1
        flaky.failWrites.set(0) // space freed
        withTimeout(5_000) { second.saveFailed.first { !it } }
        val saved = withTimeout(5_000) { store.teams.first { it.teams.single().slots[1].speciesId != null } }.teams.single()
        assertEquals(listOf("garchomp", "incineroar"), saved.slots.take(2).map { it.speciesId })
        kotlinx.coroutines.delay(100) // no stale retry may land afterwards
        assertEquals(saved, store.teams.first().teams.single())
        assertEquals(emptyMap<String, Team>(), saver.pending.value)
    }

    private fun <T> part(vm: TeamEditorViewModel, read: (TeamAnalysis) -> T?): T = runBlocking {
        withTimeout(5_000) { vm.analysis.mapNotNull { it?.let(read) }.first() }
    }

    @Test fun theAnalysisFollowsEditsTheFormatAndTheFoes() = runBlocking<Unit> {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(teamOf(weavileSlot).copy(id = "a")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }
        val vm = TeamEditorViewModel(data, store, saver, "a", format = flowOf(BattleFormat.SINGLES), topFoes = { Foes.Top(listOf("garchomp"), "Smogon") })
        assertNull(vm.analysis.value) // loading
        val first = part(vm) { a -> a.takeIf { it.pending.isEmpty() } }
        assertFalse(first.input.doubles)
        assertEquals(18, first.offense!!.types.size)
        assertEquals(ThreatLevel.WATCH, first.threats!!.rows.single().summary.level)
        assertEquals(listOf("weavile"), first.speed!!.members.map { it.species.id })
        vm.onFoes(Foes.Team("Rival", teamOf(snorlaxSlot, weavileSlot).slots))
        assertEquals(listOf("weavile", "snorlax"), part(vm) { a -> a.threats?.rows?.map { it.species.id }?.takeIf { it.size == 2 } })
        vm.onFoe("1")
        assertEquals("weavile", part(vm) { a -> a.damage?.foe?.species?.id?.takeIf { it == "weavile" } })
        vm.onConditions(Conditions(crit = true))
        vm.onFoeSet("1", snorlaxSlot) // the set changes; the pair and the conditions stay
        val changed = part(vm) { a -> a.damage?.takeIf { it.foe?.species?.id == "snorlax" && it.pair.conditions.crit } }
        assertTrue(changed.foe!!.edited)
        assertTrue(changed.duel!!.field.crit)
        vm.onFoeSet("1", null)
        assertFalse(part(vm) { a -> a.damage?.foe?.takeIf { it.species.id == "weavile" } }.edited)
        vm.onFoeSet("garchomp", snorlaxSlot)
        vm.onFoes(null) // back to the top list, from its first, and without the old foes' changes
        assertEquals("garchomp", part(vm) { a -> a.damage?.foe?.species?.id?.takeIf { it == "garchomp" } })
        vm.onClearSlot(0)
        part(vm) { a -> a.takeIf { it.pending.isEmpty() && it.speed!!.members.isEmpty() && it.threats!!.rows.isEmpty() } }
        saved(store, vm)
    }

    /** Review I1: two quick choices both count, and the chosen member moves with its card, also on Undo and Redo. */
    @Test fun theViewModelKeepsThePairItself() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(teamOf(weavileSlot, snorlaxSlot).copy(id = "a")) }
        val vm = vm(store)
        ready(vm)
        vm.onMine(1)
        vm.onFoe("garchomp")
        assertEquals(DamagePair(1, "garchomp"), vm.pair.value)
        vm.onSwap(0, 1)
        assertEquals(listOf("snorlax", "weavile"), ready(vm).team.slots.take(2).map { it.speciesId })
        assertEquals(DamagePair(0, "garchomp"), vm.pair.value)
        vm.onUndo()
        assertEquals(1, vm.pair.value.mine)
        vm.onRedo()
        assertEquals(0, vm.pair.value.mine)
        vm.onFoes(Foes.Team("Rival", teamOf(weavileSlot).slots))
        assertEquals(DamagePair(0, null), vm.pair.value) // other foes: their first
        saved(store, vm)
    }

    @Test fun theOpenTabIsRememberedPerTeam() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A"), Team("b", "B")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }
        val memory = object : TeamTabMemory {
            val kept = mutableMapOf<String, TeamTab>()
            override suspend fun load(teamId: String) = kept[teamId]
            override suspend fun save(teamId: String, tab: TeamTab) { kept[teamId] = tab }
        }
        fun open(id: String) = TeamEditorViewModel(data, store, saver, id, tabs = memory)
        assertEquals(TeamTab.SUMMARY, open("a").tab.value)
        open("a").onTab(TeamTab.SPEED)
        assertEquals(TeamTab.SPEED, open("a").tab.value)
        assertEquals(TeamTab.SUMMARY, open("b").tab.value)
    }

    @Test fun deleteHandsBackTheNewestCopyAndFoldersComeFromTheStore() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("x", "X", folder = "Rain"), Team("a", "A")) }
        val vm = vm(store)
        ready(vm)
        vm.onMoveToFolder(" Sun ") { error("not saved") }
        assertEquals(TeamFolderState("Sun", listOf("Rain", "Sun")), withTimeout(5_000) { vm.folders.first { it.current == "Sun" } })
        vm.onRename("Newer")
        var removed: RemovedTeam? = null
        vm.onDelete({ removed = it }) { error("not deleted") }
        withTimeout(5_000) { store.teams.first { s -> s.teams.map { it.id } == listOf("x") } }
        assertEquals(RemovedTeam(Team("a", "Newer", folder = "Sun"), 1), removed)
        store.update { restoredTo(it, removed!!) }
        assertEquals(listOf("X", "Newer"), store.teams.first().teams.map { it.name })
    }

    @Test fun aFailedDeleteOrMoveSaysSo() = runBlocking {
        val flaky = FlakyStore()
        val store = TeamsStore(flaky, io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val vm = vm(store)
        ready(vm)
        flaky.failWrites.set(Int.MAX_VALUE)
        var failures = 0
        vm.onDelete({ error("deleted") }) { failures++ }
        vm.onMoveToFolder("Sun") { failures++ }
        assertEquals(2, failures)
    }

    /** Waits for the editor's latest copy to be written, so no save lands after the test resets Dispatchers.Main. */
    private suspend fun saved(store: TeamsStore, vm: TeamEditorViewModel) {
        val t = ready(vm).team.let { it.copy(name = it.name.trim()) }
        withTimeout(5_000) { store.teams.first { s -> s.teams.any { it == t } } }
    }

    @Test fun applySlotReplacesTheWholeSlotAndRejectsNonTeamSpecies() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val vm = vm(store)
        ready(vm)
        vm.onSpecies(0, "garchomp")
        vm.onItem(0, "lifeorb")
        val build = TeamSlot("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL, Stats(32, 0, 2, 0, 32, 0), listOf("fakeout", "flareblitz"))
        vm.onApplySlot(0, build)
        assertEquals(build.copy(moves = listOf("fakeout", "flareblitz", null, null)), ready(vm).team.slots[0]) // nothing kept from Garchomp
        vm.onApplySlot(1, TeamSlot("garchompmega"))
        assertNull(ready(vm).team.slots[1].speciesId)
        saved(store, vm)
    }

    @Test fun replaceTeamKeepsThisEditorsId() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val vm = vm(store)
        ready(vm)
        vm.onReplaceTeam(Team("other", "Restored", note = "old"))
        assertEquals(Team("a", "Restored", note = "old"), ready(vm).team)
        saved(store, vm)
    }

    @Test fun historyHearsTheFirstOpenAndEveryEdit() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val opened = mutableListOf<Team>()
        val edited = mutableListOf<Team>()
        val recorder = object : TeamHistoryRecorder {
            override fun onEdited(team: Team) { edited += team }
            override fun onOpened(team: Team) { opened += team }
        }
        val vm = TeamEditorViewModel(data, store, TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }, "a", history = recorder)
        ready(vm)
        vm.onRename("Rain ")
        vm.onRename("Rain ") // no change, nothing recorded
        vm.onNote("Lead Pelipper")
        assertEquals(listOf(Team("a", "A")), opened)
        assertEquals(listOf("Rain", "Rain"), edited.map { it.name }) // recorded as saved: trimmed
        assertEquals("Lead Pelipper", edited.last().note)
        saved(store, vm)
    }

    @Test fun undoAndRedoGoThroughTheEditPath() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val vm = vm(store)
        ready(vm)
        assertFalse(vm.canUndo.value)
        vm.onRename("B")
        vm.onUndo()
        assertEquals("A", ready(vm).team.name)
        assertFalse(vm.canUndo.value)
        assertTrue(vm.canRedo.value)
        vm.onRedo()
        assertEquals("B", ready(vm).team.name)
        assertTrue(vm.canUndo.value)
        assertFalse(vm.canRedo.value)
        saved(store, vm)
    }
}
