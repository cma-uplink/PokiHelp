package app.pokihelp.feature.dex

import androidx.lifecycle.SavedStateHandle
import app.pokihelp.RealData
import app.pokihelp.core.domain.DexSort
import app.pokihelp.core.domain.ParsedQuery
import app.pokihelp.core.domain.parseQuery
import app.pokihelp.releaseMain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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

/** Items 9 and 34 on the Dex: the list is worked out in the view model off the main thread, and the search survives process death. */
@OptIn(ExperimentalCoroutinesApi::class)
class DexOffMainTest {
    private val dispatcher = StandardTestDispatcher()
    private val data = RealData.data

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = releaseMain()

    /** What DexContent worked out in composition before 0.20. */
    private fun oldInComposition(f: DexFilters, owned: Set<String> = emptySet(), favourites: Set<String> = emptySet()): Pair<ParsedQuery, DexRows> {
        val parsed = if (f.tab == DexTab.POKEMON) parseQuery(f.query, data) else ParsedQuery(f.query, emptyList())
        return parsed to dexRows(data, f, parsed, owned, favourites)
    }

    private fun vm(handle: SavedStateHandle = SavedStateHandle()) = DexViewModel(handle, work = Dispatchers.Unconfined)

    @Test fun theViewModelsRowsMatchTheOldOnes() = runTest(dispatcher) {
        val owned = setOf("garchomp")
        val favourites = setOf("gardevoir")
        val cases = listOf(
            DexFilters(),
            DexFilters(query = "garchmp"),
            DexFilters(query = "type:fire spe>100", sort = DexSort.SPEED),
            DexFilters(query = "move:earthqake"),
            DexFilters(query = "spe >"),
            DexFilters(ownedOnly = true),
            DexFilters(favouritesOnly = true, sort = DexSort.NAME),
            DexFilters(tab = DexTab.MOVES, query = "earthqake", categories = setOf("Physical")),
            DexFilters(tab = DexTab.ABILITIES, query = "intim"),
            DexFilters(tab = DexTab.ITEMS, query = "choice"),
        )
        for (f in cases) {
            val vm = vm(SavedStateHandle(mapOf<String, Any?>("dex-filters" to saveFilters(f))))
            vm.setSources(data, owned, favourites)
            runCurrent()
            val r = vm.results.value!!
            assertEquals(f, r.filters)
            val (parsed, rows) = oldInComposition(f, owned, favourites)
            assertEquals("for $f", parsed, r.parsed)
            assertEquals("for $f", rows, r.rows)
            assertEquals(dexResults(data, f, owned, favourites), r)
        }
    }

    @Test fun typingWaitsForAPauseButATabSwitchDoesNot() = runTest(dispatcher) {
        val vm = vm()
        assertNull(vm.results.value) // nothing is worked out before the screen hands over the data
        vm.setSources(data, emptySet(), emptySet())
        runCurrent()
        assertEquals("", vm.results.value!!.filters.query)
        for (q in listOf("g", "ga", "gar", "garc")) { vm.onQuery(q); advanceTimeBy(100) }
        assertEquals("garc", vm.filters.value.query) // the box shows every key at once
        assertEquals("", vm.results.value!!.filters.query) // the list waits while keys keep coming
        advanceTimeBy(60); runCurrent()
        assertEquals("garc", vm.results.value!!.filters.query) // the last key wins
        assertTrue(vm.results.value!!.rows.species.any { it.id == "garchomp" })
        vm.onTab(DexTab.MOVES)
        runCurrent()
        assertEquals(DexTab.MOVES, vm.results.value!!.filters.tab) // no wait for a tab
        vm.onTab(DexTab.POKEMON)
        vm.onQuery("garc type:dragon") // a filter chip added: more than one key, so no wait
        runCurrent()
        assertEquals("garc type:dragon", vm.results.value!!.filters.query)
    }

    @Test fun typingSteps() {
        assertTrue(isTypingStep("ga", "gar"))
        assertTrue(isTypingStep("gar", "ga"))
        assertTrue(isTypingStep("gr", "gar")) // a key in the middle
        assertTrue(isTypingStep("", "g"))
        assertFalse(isTypingStep("gar", "gar"))
        assertFalse(isTypingStep("ga", "garc"))
        assertFalse(isTypingStep("gar", "gat"))
        val s = DexSources(data, emptySet(), emptySet())
        assertEquals(0L, dexRowsDelay(null, DexFilters(query = "g") to s, 150))
        assertEquals(150L, dexRowsDelay(DexFilters(query = "g") to s, DexFilters(query = "ga") to s, 150))
        assertEquals(0L, dexRowsDelay(DexFilters(query = "g") to s, DexFilters(query = "ga", sort = DexSort.NAME) to s, 150))
        assertEquals(0L, dexRowsDelay(DexFilters(query = "g") to s, DexFilters(query = "ga") to s.copy(owned = setOf("garchomp")), 150))
    }

    @Test fun searchFiltersAndTabComeBackAfterProcessDeath() {
        val handle = SavedStateHandle()
        val vm = vm(handle)
        vm.onQuery("gar spe>90"); vm.onTypes(setOf("Dragon")); vm.onFavouritesOnly(); vm.onSort(DexSort.SPEED)
        vm.onTab(DexTab.MOVES); vm.onQuery("quake"); vm.onCategory("Physical"); vm.onKind(MoveKind.CONTACT)
        val restored = vm(SavedStateHandle(mapOf<String, Any?>("dex-filters" to handle.get<String>("dex-filters"))))
        assertEquals(vm.filters.value, restored.filters.value)
        assertEquals(mapOf(DexTab.POKEMON to "gar spe>90"), restored.filters.value.savedQueries)
        // Unreadable or old saved data starts fresh instead of crashing; unknown names are dropped.
        assertEquals(DexFilters(), vm(SavedStateHandle(mapOf<String, Any?>("dex-filters" to "{bad"))).filters.value)
        val old = saveFilters(DexFilters(query = "x")).replace("\"POKEMON\"", "\"REPLAY\"")
        assertEquals(DexFilters(query = "x"), restoreFilters(old))
    }
}
