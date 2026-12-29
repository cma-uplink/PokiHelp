package app.pokihelp.feature.dex

import androidx.lifecycle.SavedStateHandle
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.RealData
import app.pokihelp.core.data.Preferences
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import app.pokihelp.core.domain.Stat
import app.pokihelp.releaseMain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Items 8, 26 and 34 on the Pokémon page: work off the main thread, the remembered tab, and the tab after process death. */
@OptIn(ExperimentalCoroutinesApi::class)
class DetailTabMemoryTest {
    private val dispatcher = StandardTestDispatcher()
    private val data = RealData.data
    private val meta = MutableStateFlow(DetailMeta(true, usageFile(doubles = format(mon("garchomp", 1, 0.187))), null))
    private val remembered = mutableListOf<DetailTab>()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = releaseMain()

    private fun vm(
        requested: DetailTab? = null, rememberedTab: DetailTab? = null, lastTab: Flow<DetailTab?> = flowOf(null),
        saved: SavedStateHandle = SavedStateHandle(), work: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Unconfined,
    ) = DetailViewModel(
        data, "garchomp", meta, flowOf(emptySet()), { _, _ -> true }, initialTab = requested, saved = saved,
        rememberedTab = rememberedTab, lastTab = lastTab, saveLastTab = { remembered += it }, work = work,
    )

    @Test fun opensOnTheRememberedTabAtOnce() {
        assertEquals(DetailTab.MOVES, vm(rememberedTab = DetailTab.MOVES).state.value.inputs.tab)
    }

    @Test fun theFirstPageMovesToTheStoredTabOnceRead() = runTest(dispatcher) {
        val v = vm(lastTab = flowOf(DetailTab.MATCHUPS))
        assertEquals(DetailTab.STATS, v.state.value.inputs.tab)
        runCurrent()
        assertEquals(DetailTab.MATCHUPS, v.state.value.inputs.tab)
        assertEquals(emptyList<DetailTab>(), remembered) // reading it back is not a new pick
    }

    @Test fun aTabPickedBeforeTheReadIsKept() = runTest(dispatcher) {
        val v = vm(lastTab = flowOf(DetailTab.MATCHUPS))
        v.onTab(DetailTab.USAGE)
        runCurrent()
        assertEquals(DetailTab.USAGE, v.state.value.inputs.tab)
    }

    @Test fun aRequestedTabWinsAndIsNotRemembered() = runTest(dispatcher) {
        val v = vm(requested = DetailTab.USAGE, rememberedTab = DetailTab.MOVES, lastTab = flowOf(DetailTab.MOVES))
        runCurrent()
        assertEquals(DetailTab.USAGE, v.state.value.inputs.tab)
        assertEquals(emptyList<DetailTab>(), remembered)
        v.onTab(DetailTab.MATCHUPS) // a tab picked afterwards is remembered
        runCurrent()
        assertEquals(listOf(DetailTab.MATCHUPS), remembered)
    }

    @Test fun theTabComesBackAfterProcessDeath() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        vm(saved = handle).onTab(DetailTab.MOVES)
        assertEquals("MOVES", handle.get<String>("detail-tab"))
        // Android hands the saved values to a new view model; the request and memory of the old run are gone.
        val restored = vm(saved = SavedStateHandle(mapOf<String, Any?>("detail-tab" to handle.get<String>("detail-tab"))), rememberedTab = DetailTab.STATS)
        assertEquals(DetailTab.MOVES, restored.state.value.inputs.tab)
        // A requested tab is saved too, so the page comes back where it was.
        val asked = SavedStateHandle()
        vm(requested = DetailTab.USAGE, saved = asked)
        assertEquals("USAGE", asked.get<String>("detail-tab"))
        // A name from another version is ignored.
        assertEquals(DetailTab.STATS, vm(saved = SavedStateHandle(mapOf<String, Any?>("detail-tab" to "REPLAY"))).state.value.inputs.tab)
    }

    @Test fun sliderEditsShowAtOnceAndTheLastOneWins() = runTest(dispatcher) {
        val v = vm(work = StandardTestDispatcher(testScheduler))
        advanceUntilIdle()
        val before = v.state.value.stats.first { it.stat == Stat.ATK }.value
        for (sp in 1..32) v.onSp(Stat.ATK, sp)
        // The thumb follows each tick before the numbers behind it are worked out.
        assertEquals(32, v.state.value.inputs.sp.atk)
        assertEquals(before, v.state.value.stats.first { it.stat == Stat.ATK }.value)
        advanceUntilIdle()
        assertEquals(32, v.state.value.inputs.sp.atk)
        assertEquals(182, v.state.value.stats.first { it.stat == Stat.ATK }.withSp)
        assertEquals(34, v.state.value.spLeft)
    }

    @Test fun preferencesKeepTheLastTab() = runBlocking {
        val p = Preferences(MemoryPrefsStore())
        assertNull(p.detailTabNow()) // not read yet
        assertNull(p.detailTab.first())
        p.setDetailTab("MOVES")
        assertEquals("MOVES", p.detailTabNow())
        assertEquals("MOVES", p.detailTab.first())
        val fresh = Preferences(p.let { MemoryPrefsStore() })
        assertNull(fresh.detailTabNow())
        assertTrue(detailTabOf("USAGE") == DetailTab.USAGE && detailTabOf(null) == null && detailTabOf("x") == null)
    }

    @Test fun aStoredTabIsKnownOnceReadAndTheAppReadsItAtStart() = runBlocking {
        val store = MemoryPrefsStore()
        Preferences(store).setDetailTab("USAGE")
        val p = Preferences(store) // a new run
        assertNull(p.detailTabNow())
        p.detailTab.first()
        assertEquals("USAGE", p.detailTabNow())
    }

    @Test fun thePokemonPageOpensOnStatsNotTheLastTabPicked() {
        // Owner 2026-12-26: opening a Pokémon from the Dex must land on Stats; only an asked-for tab or a restored page differs.
        val screen = java.io.File("src/main/java/app/pokihelp/feature/dex/DetailScreen.kt").readText()
        assertFalse(screen.contains("rememberedTab ="))
        assertFalse(screen.contains("lastTab ="))
        assertFalse(screen.contains("setDetailTab"))
        assertEquals(DetailTab.STATS, vm().state.value.inputs.tab)
    }
}
