package app.pokihelp.feature.teams

import app.pokihelp.feature.teams.page.AnalysisRunner
import androidx.datastore.core.DataStore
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
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.StubTeamBrain
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.teams.page.Conditions
import app.pokihelp.feature.teams.page.DamagePair
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.SheetField
import app.pokihelp.feature.teams.page.TeamAnalysis
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.feature.teams.page.asFoes
import app.pokihelp.feature.teams.page.isUnfinished
import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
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

    private fun vm(store: TeamsStore, id: String = "a", saver: TeamSaver = TeamSaver(store, CoroutineScope(Dispatchers.Unconfined)) { 10L }) =
        TeamEditorViewModel(data, store, saver, id, work = Dispatchers.Unconfined, runner = AnalysisRunner(Dispatchers.Unconfined))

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

    @Test fun theTopListAsksForLiveSetsOncePerFormat() = runBlocking<Unit> {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(teamOf(weavileSlot).copy(id = "a")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }
        val asked = java.util.concurrent.CopyOnWriteArrayList<Boolean>()
        val vm = TeamEditorViewModel(
            data, store, saver, "a", format = flowOf(BattleFormat.SINGLES), topFoes = { _, _ -> Foes.Top(listOf("garchomp"), "Smogon") }, loadThreats = { d, _ -> asked += d; true },
            work = Dispatchers.Unconfined, runner = AnalysisRunner(Dispatchers.Unconfined),
        )
        assertTrue(asked.isEmpty()) // nothing is asked until a tab shows the analysis
        part(vm) { a -> a.takeIf { it.pending.isEmpty() } }
        TeamTab.entries.forEach { vm.onTab(it) } // switching tabs asks nothing more
        vm.onFoes(Foes.Team("Rival", teamOf(snorlaxSlot).slots))
        vm.onFoes(null)
        part(vm) { a -> a.takeIf { it.pending.isEmpty() && it.input.foes is Foes.Top } }
        assertEquals(listOf(false), asked.toList())
        saved(store, vm)
    }

    @Test fun theChosenSizeReachesTheTopListAndAsksForItsSets() = runBlocking<Unit> {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(teamOf(weavileSlot).copy(id = "a")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }
        val pool = listOf("garchomp", "incineroar", "snorlax", "weavile", "kingambit")
        val count = kotlinx.coroutines.flow.MutableStateFlow(app.pokihelp.core.data.TEAM_FOE_COUNT_DEFAULT)
        val asked = java.util.concurrent.CopyOnWriteArrayList<Int>()
        val saves = java.util.concurrent.CopyOnWriteArrayList<Int>()
        val vm = TeamEditorViewModel(
            data, store, saver, "a", format = flowOf(BattleFormat.SINGLES),
            topFoes = { _, n -> Foes.Top(pool.take(n / 10), "Smogon") }, loadThreats = { _, n -> asked += n; true },
            foesCount = count, saveFoesCount = { saves += it; count.value = it },
            work = Dispatchers.Unconfined, runner = AnalysisRunner(Dispatchers.Unconfined),
        )
        assertEquals(2, part(vm) { a -> a.threats?.rows?.size?.takeIf { a.pending.isEmpty() } }) // Top 20 by default
        vm.onFoesCount(50)
        assertEquals(5, part(vm) { a -> a.threats?.rows?.size?.takeIf { a.pending.isEmpty() && it == 5 } })
        vm.onFoesCount(25) // not a choice: ignored
        vm.onFoes(Foes.Team("Rival", teamOf(snorlaxSlot).slots))
        assertEquals(1, part(vm) { a -> a.threats?.rows?.size?.takeIf { a.pending.isEmpty() && a.input.foes is Foes.Team } })
        vm.onFoesCount(10) // a size switches back to the top list
        assertEquals(1, part(vm) { a -> a.threats?.rows?.size?.takeIf { a.pending.isEmpty() && a.input.foes is Foes.Top && it == 1 } })
        assertEquals(listOf(50, 10), saves.toList())
        assertEquals(listOf(20, 50, 10), asked.toList()) // each new size asks once for its live sets
        saved(store, vm)
    }

    @Test fun aFormatWithoutLiveRanksIsAskedAgainOnTheNextRefresh() = runBlocking<Unit> {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(teamOf(weavileSlot).copy(id = "a")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }
        val asked = java.util.concurrent.CopyOnWriteArrayList<Boolean>()
        val refresh = kotlinx.coroutines.flow.MutableStateFlow(0)
        var ranks = false // no live ranks yet: the first ask finds nothing to ask for
        val vm = TeamEditorViewModel(
            data, store, saver, "a", format = flowOf(BattleFormat.SINGLES), topFoes = { _, _ -> Foes.Top(listOf("garchomp"), "Smogon") },
            foesRefresh = refresh, loadThreats = { d, _ -> asked += d; ranks },
            work = Dispatchers.Unconfined, runner = AnalysisRunner(Dispatchers.Unconfined),
        )
        part(vm) { a -> a.takeIf { it.pending.isEmpty() } }
        assertEquals(listOf(false), asked.toList())
        ranks = true
        refresh.value = 1 // the ranks arrive
        withTimeout(5_000) { while (asked.size < 2) kotlinx.coroutines.delay(10) }
        refresh.value = 2 // later refreshes ask nothing more
        part(vm) { a -> a.takeIf { it.pending.isEmpty() } }
        assertEquals(listOf(false, false), asked.toList())
        saved(store, vm)
    }

    @Test fun ranksArrivingWithoutSetsMakeThePageAskForSetsAgain() = runBlocking<Unit> {
        // The screen's own wiring: a real repository, threatsRefresh and loadLiveSets, as TeamEditorScreen passes them.
        val res = { name: String -> javaClass.getResource("/battledata/$name")!!.readText() }
        val rankings = res("rankings-doubles.json")
        val garchomp = res("battle-doubles-garchomp.json")
        val battle = java.util.concurrent.atomic.AtomicInteger()
        val clock = java.time.Instant.parse("2026-12-22T02:21:37Z").toEpochMilli() // an hour after the fixture was built
        val fetcher = app.pokihelp.core.data.Fetcher { url ->
            when {
                url.endsWith("/rankings?format=Doubles") -> rankings
                "/battle/Doubles/" in url -> { battle.incrementAndGet(); garchomp.replace("\"showdownId\": \"garchomp\"", "\"showdownId\": \"${url.substringAfterLast('/')}\"") }
                else -> null
            }
        }
        val dir = java.nio.file.Files.createTempDirectory("ranks-arrive").toFile()
        try {
            val meta = app.pokihelp.core.data.meta.MetaRepository(
                bundled = { n -> if (n == "usage.json") java.io.File("src/test/resources/meta/usage-2026-11.json").readText() else throw java.io.FileNotFoundException(n) },
                dir = dir.resolve("meta"), fetcher = { null }, baseUrl = "https://example.test/data", now = { clock },
                live = app.pokihelp.core.data.meta.BattleDataSource(fetcher, dir.resolve("battledata"), { clock }, { data }),
            ).apply { load() }
            val samples = app.pokihelp.core.data.sample.SampleRepository { java.io.File("src/main/assets/sample/$it").readText() }
            val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
            store.update { listOf(teamOf(weavileSlot).copy(id = "a")) }
            val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }
            val answers = java.util.concurrent.CopyOnWriteArrayList<Boolean>()
            val vm = TeamEditorViewModel(
                data, store, saver, "a", format = flowOf(BattleFormat.DOUBLES),
                topFoes = { d, n -> meta.topThreats(d, data, samples, n).asFoes() },
                foesRefresh = threatsRefresh(meta, data, samples), loadThreats = { d, n -> meta.loadLiveSets(d, data, n).also { answers += it } },
                work = Dispatchers.Unconfined, runner = AnalysisRunner(Dispatchers.Unconfined),
            )
            part(vm) { a -> a.takeIf { it.pending.isEmpty() } }
            withTimeout(5_000) { while (answers.isEmpty()) kotlinx.coroutines.delay(10) }
            assertEquals(listOf(false), answers.toList()) // opened offline or at a cold start: no ranks, nothing asked
            meta.refreshLive(true) // the ranks arrive; no sets are held, so the top list is still Smogon's
            withTimeout(5_000) { while (battle.get() == 0) kotlinx.coroutines.delay(10) }
            withTimeout(5_000) { while (answers.size < 2) kotlinx.coroutines.delay(10) }
            assertEquals(listOf(false, true), answers.toList())
            assertEquals(app.pokihelp.core.data.meta.BATTLE_DATA_NAME, part(vm) { a -> (a.input.foes as? Foes.Top)?.label?.takeIf { it == app.pokihelp.core.data.meta.BATTLE_DATA_NAME } })
            saved(store, vm)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun theAnalysisFollowsEditsTheFormatAndTheFoes() = runBlocking<Unit> {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(teamOf(weavileSlot).copy(id = "a")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }
        val vm = TeamEditorViewModel(data, store, saver, "a", format = flowOf(BattleFormat.SINGLES), topFoes = { _, _ -> Foes.Top(listOf("garchomp"), "Smogon") }, work = Dispatchers.Unconfined, runner = AnalysisRunner(Dispatchers.Unconfined))
        assertNull(vm.analysis.value) // loading
        val first = part(vm) { a -> a.takeIf { it.pending.isEmpty() } }
        assertFalse(first.input.doubles)
        assertEquals(18, first.offense!!.types.size)
        assertEquals(ThreatLevel.WATCH, first.threats!!.rows.single().level)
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
        fun open(id: String) = TeamEditorViewModel(data, store, saver, id, tabs = memory, work = Dispatchers.Unconfined, runner = AnalysisRunner(Dispatchers.Unconfined))
        assertEquals(TeamTab.SUMMARY, open("a").tab.value)
        open("a").onTab(TeamTab.SPEED)
        assertEquals(TeamTab.SPEED, open("a").tab.value)
        assertEquals(TeamTab.SUMMARY, open("b").tab.value)
    }

    @Test fun backAfterALinkToAnotherTabGoesBackToTheTabItCameFrom() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(teamOf(weavileSlot).copy(id = "a")) }
        val vm = vm(store)
        ready(vm)
        vm.onTab(TeamTab.THREATS)
        vm.onJump(TeamTab.DAMAGE) // a Threats row opens its matchup on Damage
        assertEquals(TeamTab.DAMAGE, vm.tab.value)
        assertEquals(TeamTab.THREATS, vm.jumpedFrom.value)
        assertTrue(vm.onJumpBack())
        assertEquals(TeamTab.THREATS, vm.tab.value)
        assertNull(vm.jumpedFrom.value)
        assertFalse(vm.onJumpBack()) // the next Back leaves the page
        vm.onJump(TeamTab.DAMAGE)
        vm.onTab(TeamTab.SPEED) // a tab picked by hand ends the link
        assertNull(vm.jumpedFrom.value)
        saved(store, vm)
    }

    @Test fun deleteHandsBackTheNewestCopyAndFoldersComeFromTheStore() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("x", "X", folder = "Rain"), Team("a", "A")) }
        val vm = vm(store)
        ready(vm)
        vm.onMoveToFolder(" Sun ") { error("not saved") }
        assertEquals(TeamFolderState("Sun", mapOf("Rain" to 1, "Sun" to 1)), withTimeout(5_000) { vm.folders.first { it.current == "Sun" } })
        vm.onRename("Newer")
        var removed: RemovedTeam? = null
        vm.onDelete({ removed = it; true }) { error("not deleted") }
        withTimeout(5_000) { store.teams.first { s -> s.teams.map { it.id } == listOf("x") } }
        assertEquals(RemovedTeam(Team("a", "Newer", folder = "Sun"), 1, above = listOf("x")), removed)
        store.update { restoredTo(it, removed!!) }
        assertEquals(listOf("X", "Newer"), store.teams.first().teams.map { it.name })
    }

    private suspend fun editor(vararg slots: TeamSlot): Pair<TeamsStore, TeamEditorViewModel> {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(teamOf(*slots).copy(id = "a")) }
        return store to vm(store).also { ready(it) }
    }

    private suspend fun ids(vm: TeamEditorViewModel) = ready(vm).team.slots.map { it.speciesId }

    /** Review I5: Remove, then move or pick another Pokémon into that slot, then Undo: nobody is lost. */
    @Test fun undoAfterRemoveNeverWipesAnotherPokemon() = runBlocking {
        val (store, vm) = editor(weavileSlot, snorlaxSlot)
        vm.onClearSlot(1)
        vm.onSwap(0, 1) // Weavile now sits where Snorlax was
        assertNull(vm.onPutBack(1, snorlaxSlot))
        assertEquals(listOf("snorlax", "weavile", null, null, null, null), ids(vm))
        vm.onClearSlot(0)
        vm.onSpecies(0, "garchomp")
        assertNull(vm.onPutBack(0, snorlaxSlot))
        assertEquals(listOf("garchomp", "weavile", "snorlax", null, null, null), ids(vm))
        vm.onClearSlot(2)
        assertNull(vm.onPutBack(2, snorlaxSlot)) // its own slot is free: back where it was
        assertEquals("snorlax", ids(vm)[2])
        assertNull(vm.onPutBack(2, snorlaxSlot)) // already back, through the bar's Undo: not a second one
        assertEquals(1, ids(vm).count { it == "snorlax" })
        saved(store, vm)
    }

    /** Review M4: a Snorlax put in after Remove is not joined by the removed one: Species Clause, said in words. */
    @Test fun undoNeverPutsBackASecondOfTheSamePokemon() = runBlocking {
        val (store, vm) = editor(weavileSlot, snorlaxSlot)
        vm.onClearSlot(1)
        vm.onSpecies(2, "snorlax")
        assertEquals("Snorlax is already on the team.", vm.onPutBack(1, snorlaxSlot))
        assertEquals(1, ids(vm).count { it == "snorlax" })
        saved(store, vm)
    }

    @Test fun aFullTeamKeepsWhatItHasAndSaysSo() = runBlocking {
        val (store, vm) = editor(weavileSlot, TeamSlot("garchomp"), TeamSlot("incineroar"), TeamSlot("kingambit"), TeamSlot("whimsicott"), TeamSlot("venusaur"))
        val before = ids(vm)
        assertEquals(TEAM_FULL, vm.onPutBack(0, snorlaxSlot))
        assertEquals(before, ids(vm))
        saved(store, vm)
    }

    @Test fun undoOfASwapPutsBothCardsBack() = runBlocking {
        val (store, vm) = editor(weavileSlot, snorlaxSlot)
        vm.onSwap(0, 4)
        assertEquals(listOf(null, "snorlax", null, null, "weavile", null), ids(vm))
        vm.onUndo()
        assertEquals(teamOf(weavileSlot, snorlaxSlot).slots, ready(vm).team.slots)
        saved(store, vm)
    }

    /** Review I8: the page may be gone before the write ends; the delete still reports, so Undo is still offered. */
    @Test fun leavingDuringADeleteStillOffersUndo() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val ds = object : DataStore<androidx.datastore.preferences.core.Preferences> {
            val real = MemoryPrefsStore()
            var slow = false
            override val data = real.data
            override suspend fun updateData(transform: suspend (t: androidx.datastore.preferences.core.Preferences) -> androidx.datastore.preferences.core.Preferences) =
                real.updateData { p -> transform(p).also { if (slow) gate.await() } }
        }
        val store = TeamsStore(ds, io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val page = ViewModelStore()
        val vm = TeamEditorViewModel(data, store, TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }, "a", appScope = CoroutineScope(Dispatchers.Unconfined), work = Dispatchers.Unconfined, runner = AnalysisRunner(Dispatchers.Unconfined))
        page.put("a", vm)
        ready(vm)
        ds.slow = true
        var removed: RemovedTeam? = null
        vm.onDelete({ removed = it; false }) { error("not deleted") }
        assertNull(removed)
        page.clear() // Back
        gate.complete(Unit)
        assertEquals("a", removed?.team?.id)
        assertTrue(store.teams.first().teams.isEmpty())
    }

    @Test fun aPageLeftOpenAfterItsDeleteSaysTheTeamIsGoneAndTakesNoEdits() = runBlocking {
        val (store, vm) = editor(weavileSlot)
        vm.onDelete({ false }) { error("not deleted") } // false: the page could not be closed
        assertEquals(TeamEditorScreenState.Missing, vm.state.value)
        val (_, closing) = editor(weavileSlot)
        closing.onDelete({ true }) { error("not deleted") }
        assertTrue(closing.state.value is TeamEditorScreenState.Ready) // fading out: no "Team not found" in between
        closing.onRename("Late")
        assertEquals("Test", ready(closing).team.name)
        assertTrue(store.teams.first().teams.isEmpty())
    }

    /** Review M5: a brain that is slow to come holds up no other tab, and the grade waits instead of calling itself unavailable. */
    @Test fun theTabsDontWaitForTheBrain() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(teamOf(weavileSlot).copy(id = "a")) }
        val brains = MutableSharedFlow<TeamBrain?>(replay = 1)
        val vm = TeamEditorViewModel(data, store, TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }, "a", brains = brains, work = Dispatchers.Unconfined, runner = AnalysisRunner(Dispatchers.Unconfined))
        val early = part(vm) { a -> a.takeIf { it.pending.isEmpty() } }
        assertEquals(18, early.defense!!.types.size)
        assertTrue(early.summary!!.brainPending)
        brains.emit(StubTeamBrain(BrainContext(data, true, emptyList(), emptyList())))
        assertFalse(part(vm) { a -> a.summary?.takeIf { it.score != null } }.brainPending)
        brains.emit(null) // it can't be made
        assertFalse(part(vm) { a -> a.summary?.takeIf { it.score == null } }.brainPending)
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
        val vm = TeamEditorViewModel(data, store, TeamSaver(store, CoroutineScope(Dispatchers.Default)) { 10L }, "a", history = recorder, work = Dispatchers.Unconfined, runner = AnalysisRunner(Dispatchers.Unconfined))
        ready(vm)
        vm.onRename("Rain ")
        vm.onRename("Rain ") // no change, nothing recorded
        vm.onNote("Lead Pelipper")
        assertEquals(listOf(Team("a", "A")), opened)
        assertEquals(listOf("Rain", "Rain"), edited.map { it.name }) // recorded as saved: trimmed
        assertEquals("Lead Pelipper", edited.last().note)
        saved(store, vm)
    }

    @Test fun undoKeepsARenameMadeInTheTeamsList() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val saver = TeamSaver(store, CoroutineScope(Dispatchers.Unconfined)) { 10L }
        val vm = vm(store, saver = saver)
        ready(vm)
        vm.onSpecies(0, "garchomp")
        saved(store, vm)
        // Renamed from the Teams list while this editor stays open on another tab (as TeamsViewModel.rename does it).
        saver.rename("a", "Rain")
        store.update { list -> list.map { it.copy(name = "Rain") } }
        withTimeout(5_000) { vm.state.first { (it as? TeamEditorScreenState.Ready)?.ui?.team?.name == "Rain" } }
        vm.onUndo()
        assertNull(ready(vm).team.slots[0].speciesId)
        assertEquals("Rain", ready(vm).team.name)
        vm.onRedo()
        assertEquals("garchomp", ready(vm).team.slots[0].speciesId)
        assertEquals("Rain", ready(vm).team.name)
        saved(store, vm)
    }

    @Test fun shinyToggleIsSavedAndUndone() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val vm = vm(store)
        ready(vm)
        vm.onSpecies(0, "garchomp")
        vm.onShiny(0, true)
        assertTrue(ready(vm).team.slots[0].shiny); assertTrue(ready(vm).slots[0].slot.shiny)
        saved(store, vm)
        assertTrue(store.teams.first().teams.single().slots[0].shiny)
        vm.onUndo()
        assertFalse(ready(vm).team.slots[0].shiny); assertFalse(ready(vm).slots[0].slot.shiny)
        assertEquals("garchomp", ready(vm).team.slots[0].speciesId)
        vm.onShiny(1, true) // an empty slot has nothing to be shiny
        assertFalse(ready(vm).team.slots[1].shiny)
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

    /** A move fits one place of a slot: the same move in another place changes nothing; its own place and clearing still work. */
    @Test fun aMoveCanBeInOnePlaceOnly() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore(), io = Dispatchers.Unconfined)
        store.update { listOf(Team("a", "A")) }
        val vm = vm(store)
        ready(vm)
        vm.onSpecies(0, "garchomp")
        vm.onMove(0, 0, "earthquake")
        vm.onMove(0, 2, "earthquake") // already in place 0
        assertEquals(listOf("earthquake", null, null, null), ready(vm).team.slots[0].moves)
        vm.onMove(0, 0, "earthquake") // its own place
        vm.onMove(0, 2, "rockslide")
        assertEquals(listOf("earthquake", null, "rockslide", null), ready(vm).team.slots[0].moves)
        vm.onMove(0, 0, null)
        assertEquals(listOf(null, null, "rockslide", null), ready(vm).team.slots[0].moves)
    }
}
