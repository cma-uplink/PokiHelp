package app.pokihelp.feature.dex

import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.flow.first
import app.pokihelp.RealData
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import app.pokihelp.core.designsystem.components.natureButtonLabel
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import app.pokihelp.releaseMain
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DetailViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val data = RealData.data
    private val meta = MutableStateFlow(DetailMeta(true, usageFile(doubles = format(mon("garchomp", 1, 0.187))), null))
    private val favorites = MutableStateFlow<Set<String>>(emptySet())

    @Test fun aFavoriteThatCantBeSavedSaysSo() = runTest(UnconfinedTestDispatcher()) {
        val vm = DetailViewModel(data, "garchomp", meta, favorites, { _, _ -> false }, work = Dispatchers.Unconfined)
        vm.onFavorite()
        assertEquals("Couldn't save that favorite. Try again.", vm.messages.first())
    }

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = releaseMain()

    private fun vm(id: String = "garchomp") = DetailViewModel(data, id, meta, favorites, { sid, on ->
        favorites.value = if (on) favorites.value + sid else favorites.value - sid
        true
    }, work = Dispatchers.Unconfined)

    private fun atk(vm: DetailViewModel) = vm.state.value.stats.first { it.stat == Stat.ATK }

    @Test fun shinyIsRememberedPerSpecies() = runTest(dispatcher) {
        val shiny = MutableStateFlow(setOf("garchomp"))
        val saved = mutableListOf<Pair<String, Boolean>>()
        val v = DetailViewModel(data, "garchomp", meta, favorites, { _, _ -> true }, shinySpecies = shiny, setShiny = { id, on -> saved += id to on }, work = Dispatchers.Unconfined)
        advanceUntilIdle()
        assertTrue(v.state.value.inputs.shiny)
        v.onShiny(false)
        advanceUntilIdle()
        assertEquals(listOf("garchomp" to false), saved)
        assertFalse(v.state.value.inputs.shiny)
        shiny.value = setOf("garchomp", "garchompmega")
        advanceUntilIdle()
        v.onForm("garchompmega")
        assertTrue(v.state.value.inputs.shiny)
        v.onForm("garchomp")
        assertTrue(v.state.value.inputs.shiny)
        shiny.value = setOf("garchomp")
        advanceUntilIdle()
        v.onForm("garchompmega")
        assertFalse(v.state.value.inputs.shiny)
    }

    @Test fun opensOnZeroSpNeutralStats() {
        val s = vm().state.value
        assertEquals(listOf(183, 150, 115, 100, 105, 122), s.stats.map { it.value })
        assertEquals(600, s.bst)
        assertEquals(DetailTab.STATS, s.inputs.tab)
        assertEquals(66, s.spLeft)
        assertFalse(s.inputs.shiny)
    }

    @Test fun spAndNatureMatchTheStatsMock() {
        val vm = vm()
        vm.onSp(Stat.ATK, 32)
        vm.onNature(Nature.ADAMANT)
        assertEquals(StatRow(Stat.ATK, 200, 150, 130, 182), atk(vm))
        assertEquals(34, vm.state.value.spLeft)
        assertEquals("Adamant", vm.state.value.nature?.displayName)
        vm.onNature(Nature.HARDY)
        assertNull(vm.state.value.nature)
        assertNull(vm.state.value.inputs.plus)
        assertNull(vm.state.value.inputs.minus)
    }

    @Test fun neutralNaturePickShowsThatNature() {
        val hardy = vm(); hardy.onSp(Stat.ATK, 32); hardy.onNature(Nature.HARDY)
        val vm = vm(); vm.onSp(Stat.ATK, 32); vm.onNature(Nature.DOCILE)
        assertEquals(Nature.DOCILE, vm.state.value.inputs.picked)
        assertEquals("Nature: Docile · neutral", natureButtonLabel(vm.state.value.inputs.picked))
        assertEquals(hardy.state.value.stats, vm.state.value.stats)
        assertEquals(hardy.state.value.spLeft, vm.state.value.spLeft)
    }

    @Test fun pickingNatureKeepsSp() {
        val vm = vm()
        vm.onSp(Stat.ATK, 32)
        vm.onSp(Stat.SPE, 2)
        val sp = vm.state.value.inputs.sp
        val left = vm.state.value.spLeft
        vm.onNature(Nature.JOLLY)
        assertEquals(sp, vm.state.value.inputs.sp)
        assertEquals(left, vm.state.value.spLeft)
        assertEquals(Stat.SPE, vm.state.value.inputs.plus)
        assertEquals(Stat.SPA, vm.state.value.inputs.minus)
    }

    @Test fun megaKeepsTheSpPreview() {
        val vm = vm()
        vm.onSp(Stat.ATK, 32)
        vm.onNature(Nature.ADAMANT)
        vm.onForm("garchompmega")
        assertEquals("Mega Garchomp", vm.state.value.name)
        assertEquals(244, atk(vm).value)
        assertEquals(700, vm.state.value.bst)
        vm.onForm("charizard") // not in Garchomp's group
        assertEquals("garchompmega", vm.state.value.species.id)
    }

    @Test fun spRespectsTheBudget() {
        val vm = vm()
        vm.onSp(Stat.HP, 32)
        vm.onSp(Stat.ATK, 32)
        vm.onSp(Stat.DEF, 10)
        assertEquals(2, vm.state.value.inputs.sp.def)
        assertEquals(0, vm.state.value.spLeft)
        vm.onSp(Stat.DEF, 40)
        assertEquals(2, vm.state.value.inputs.sp.def)
    }

    @Test fun favoriteTogglesThroughTheStore() = runTest(dispatcher) {
        val vm = vm("garchompmega")
        runCurrent()
        vm.onFavorite()
        runCurrent()
        assertEquals(setOf("garchomp"), favorites.value)
        assertTrue(vm.state.value.favorite)
        vm.onFavorite()
        runCurrent()
        assertFalse(vm.state.value.favorite)
    }

    @Test fun moveFilters() {
        val vm = vm()
        vm.onTab(DetailTab.MOVES)
        vm.onMoveTypes(setOf("Dragon"))
        vm.onMoveCategory("Physical")
        val shown = vm.state.value.shownMoves
        assertTrue(shown.isNotEmpty() && shown.all { it.type == "Dragon" && it.category == "Physical" })
        vm.onMoveCategory("Physical") // toggles off
        assertTrue(vm.state.value.shownMoves.any { it.id == "dracometeor" })
        vm.onMoveTypes(emptySet())
        assertEquals(vm.state.value.moves, vm.state.value.shownMoves)
    }

    @Test fun openInCalcFollowsTheCalcRoster() {
        assertTrue(vm("garchomp").state.value.canOpenInCalc)
        assertTrue(vm("garchompmega").state.value.canOpenInCalc)
        assertFalse(vm("zeraoramega").state.value.canOpenInCalc) // upcoming
        assertTrue(vm("aegislashblade").state.value.canOpenInCalc) // a battle form opens its base
        assertEquals("aegislash", vm("aegislashblade").state.value.calcId)
        assertFalse(vm("ditto").state.value.canOpenInCalc) // no damaging move
    }

    @Test fun usageFollowsTheMetaFilesAndTheFormat() = runTest(dispatcher) {
        val vm = vm("garchomp")
        assertTrue(vm.state.value.usageLoading) // nothing read yet
        runCurrent()
        assertFalse(vm.state.value.usageLoading)
        assertEquals(0.187, vm.state.value.usage!!.entry!!.usage, 0.0)
        meta.value = meta.value.copy(doubles = false)
        runCurrent()
        assertNull(vm.state.value.usage) // the file has no Singles numbers
        assertNull(vm("incineroar").also { runCurrent() }.state.value.usage)
    }

    @Test fun aColdStartShowsTheSkeletonNotNoData() = runTest(dispatcher) {
        meta.value = DetailMeta(true, null, null) // the repository hasn't loaded yet
        val vm = vm("garchomp")
        runCurrent()
        assertTrue(vm.state.value.usageLoading)
        meta.value = DetailMeta(true, usageFile(doubles = format(mon("garchomp", 1, 0.187))), null)
        runCurrent()
        assertFalse(vm.state.value.usageLoading)
        meta.value = DetailMeta(true, null, null)
        advanceTimeBy(3_001)
        runCurrent()
        assertFalse(vm.state.value.usageLoading) // after the grace, no file is a real "no data"
    }

    @Test fun opensOnTheRequestedTab() {
        val vm = DetailViewModel(data, "garchomp", meta, favorites, { _, _ -> true }, initialTab = DetailTab.USAGE, work = Dispatchers.Unconfined)
        assertEquals(DetailTab.USAGE, vm.state.value.inputs.tab)
    }

    @Test fun upcomingMegaWithoutMoves() {
        val s = vm("zygardemega").state.value
        assertTrue(s.species.isUpcoming)
        assertTrue(s.moves.isEmpty())
        assertEquals(listOf("zygardemega"), s.group.map { it.id })
    }

    @Test fun openingWritesTheOpenedIdToRecents() = runTest(dispatcher) {
        val opened = mutableListOf<String>()
        DetailViewModel(data, "garchompmega", meta, favorites, { _, _ -> true }, addRecent = { opened += it }, work = Dispatchers.Unconfined)
        runCurrent()
        assertEquals(listOf("garchompmega"), opened) // the id as opened, form included
    }
}
