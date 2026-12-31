package app.pokihelp.feature.calc

import androidx.lifecycle.viewModelScope
import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.calcDamage
import app.pokihelp.feature.calc.calcAttackerFromSlot
import app.pokihelp.releaseMain
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CalcViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val data = RealData.data

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = releaseMain()

    private fun vm() = CalcViewModel(data, flowOf(BattleFormat.DOUBLES), work = Dispatchers.Unconfined)

    @Test fun megaHandoffKeepsTheMegaAndTheSet() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        val golurk = TeamSlot("golurk", "ironfist", "golurkite", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), listOf("highhorsepower", "poltergeist", "drainpunch", "protect"), shiny = true)
        vm.onAttackerSide(calcAttackerFromSlot(data, golurk)!!)
        runCurrent()
        assertEquals("golurkmega", vm.state.value!!.attacker.species.id)
        assertEquals(4, vm.state.value!!.inputs.attacker.setMoves.size)
    }

    @Test fun teamSetHandoffShowsTheEditorStatsAndAppliesOnce() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        val slot = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", null, null, null))
        vm.onAttackerSide(calcAttackerFromSlot(data, slot)!!)
        runCurrent()
        assertEquals(Stats(185, 200, 115, 90, 105, 154), vm.state.value!!.attacker.stats)
        assertFalse(vm.state.value!!.inputs.attacker.intimidate)
        val applied = vm.state.value
        runCurrent() // a later collection of the state does not re-apply it
        assertEquals(applied, vm.state.value)
    }

    /** Review M7: a calc left on the back stack must not start the top-50 load later; it waits only while its screen is open. */
    @Test fun theSetLoadWaitsOnlyWhileTheScreenIsOpen() = runTest(dispatcher) {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        var started = 0
        var stopped = 0
        var done = 0
        val vm = CalcViewModel(data, flowOf(BattleFormat.DOUBLES), work = Dispatchers.Unconfined, loadSets = {
            started++
            try { gate.await(); done++ } catch (e: kotlinx.coroutines.CancellationException) { stopped++; throw e }
        })
        runCurrent()
        assertEquals(1, started) // the screen that made it is open
        vm.onScreen(false)
        runCurrent()
        assertEquals(1, stopped)
        gate.complete(Unit) // live ranks arrive while the user is on another tab: nothing starts
        runCurrent()
        assertEquals(0, done)
        vm.onScreen(true)
        runCurrent()
        assertEquals(2, started)
        assertEquals(1, done)
        vm.onScreen(false); vm.onScreen(true) // asked once per format: a done load is not asked again
        runCurrent()
        assertEquals(2, started)
    }

    @Test fun inputsStayWhenLiveSetsArrive() = runTest(dispatcher) {
        val usage = MutableStateFlow<app.pokihelp.core.data.meta.BestUsagePair?>(null)
        val vm = CalcViewModel(data, flowOf(BattleFormat.DOUBLES), usage = usage, work = Dispatchers.Unconfined)
        runCurrent()
        val smogon = app.pokihelp.core.data.meta.MetaFixtures.usageFile(doubles = app.pokihelp.core.data.meta.MetaFixtures.format(app.pokihelp.core.data.meta.MetaFixtures.mon("garchomp", 1, 0.3, 0.3)))
        usage.value = smogon.let { app.pokihelp.core.data.meta.BestUsagePair(it.doubles.let { f -> app.pokihelp.core.data.meta.BestUsage(f, "Smogon") }, app.pokihelp.core.data.meta.BestUsage(null, "Smogon")) }
        runCurrent()
        val before = vm.state.value!!.inputs
        usage.value = app.pokihelp.core.data.meta.BestUsagePair(
            app.pokihelp.core.data.meta.BestUsage(smogon.doubles, app.pokihelp.core.data.meta.BATTLE_DATA_NAME, "2026-12-22"), app.pokihelp.core.data.meta.BestUsage(null, null),
        )
        runCurrent()
        assertTrue(vm.state.value!!.usage!!.live)
        assertEquals(before, vm.state.value!!.inputs)
    }

    @Test fun opensOnTheHandoffExample() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        val s = vm.state.value!!
        assertEquals(94, s.result.min)
        assertEquals(112, s.result.max)
        assertEquals("7.8% chance to 2HKO", s.verdict.text)
        assertTrue(s.inputs.field.doubles)
    }

    @Test fun singlesUserNeverSeesDoublesFirst() = runTest(dispatcher) {
        val vm = CalcViewModel(data, flowOf(BattleFormat.SINGLES), work = Dispatchers.Unconfined)
        assertNull(vm.state.value)
        runCurrent()
        assertFalse(vm.state.value!!.inputs.field.doubles)
    }

    @Test fun formatDrivesSpreadAndReflect() = runTest(dispatcher) {
        val format = MutableStateFlow(BattleFormat.DOUBLES)
        val vm = CalcViewModel(data, format, work = Dispatchers.Unconfined)
        runCurrent()
        vm.onField(vm.state.value!!.inputs.field.copy(reflect = true))
        val doublesRolls = vm.state.value!!.result.rolls
        format.value = BattleFormat.SINGLES
        runCurrent()
        val s = vm.state.value!!
        assertFalse(s.inputs.field.doubles)
        assertTrue(s.inputs.field.reflect)
        val eq = data.movesById.getValue("earthquake")
        val expected = calcDamage(
            attackerBattler(data, s.inputs.attacker, eq, true), defenderBattler(data, s.inputs.defender), eq,
            Field(doubles = false, reflect = true), data.typeChart,
        )
        assertEquals(expected.rolls, s.result.rolls)
        assertNotEquals(doublesRolls, s.result.rolls)
    }

    @Test fun onFieldCannotOverrideTheFormat() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onField(Field(doubles = false, crit = true))
        assertTrue(vm.state.value!!.inputs.field.doubles)
        assertTrue(vm.state.value!!.inputs.field.crit)
    }

    @Test fun boostClampsToPlusMinusSix() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        repeat(8) { vm.onBoost(1) }
        assertEquals(6, vm.state.value!!.inputs.attacker.boost)
        repeat(20) { vm.onBoost(-1) }
        assertEquals(-6, vm.state.value!!.inputs.attacker.boost)
    }

    @Test fun movesItCannotLearnAreIgnored() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onSpecies(CalcSide.ATTACKER, "machamp")
        vm.onMove("counter")
        assertEquals("counter", vm.state.value!!.inputs.attacker.moveId) // asks which hit it returns: supported since 0.67.0
        vm.onMove("lowkick") // weight-based: supported now
        assertEquals("lowkick", vm.state.value!!.inputs.attacker.moveId)
        vm.onMove("thunderbolt") // not in Machamp's learnset
        assertEquals("lowkick", vm.state.value!!.inputs.attacker.moveId)
    }

    @Test fun speciesChangeSetsIntimidateFromAbilities() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onSpecies(CalcSide.DEFENDER, "garchomp")
        assertFalse(vm.state.value!!.inputs.defender.intimidate)
        vm.onSpecies(CalcSide.DEFENDER, "incineroar")
        assertTrue(vm.state.value!!.inputs.defender.intimidate)
        vm.onIntimidate(false)
        assertFalse(vm.state.value!!.inputs.defender.intimidate)
    }

    @Test fun dittoCanDefendButNotAttack() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onSpecies(CalcSide.ATTACKER, "ditto")
        assertEquals("garchomp", vm.state.value!!.inputs.attacker.speciesId)
        vm.onSpecies(CalcSide.DEFENDER, "ditto")
        assertEquals("ditto", vm.state.value!!.inputs.defender.speciesId)
        assertFalse(vm.state.value!!.canSwap)
        vm.onSwap()
        assertEquals("garchomp", vm.state.value!!.inputs.attacker.speciesId)
    }

    @Test fun swapExchangesSides() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onSwap()
        val s = vm.state.value!!
        assertEquals("incineroar", s.inputs.attacker.speciesId)
        assertEquals("garchomp", s.inputs.defender.speciesId)
        assertFalse(s.inputs.defender.intimidate) // Garchomp has no Intimidate
    }

    @Test fun itemsAreLimitedAndOwnStonesMegaEvolve() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        val a = { vm.state.value!!.inputs.attacker }
        vm.onItem(CalcSide.ATTACKER, "charizarditex") // another Pokémon's Mega Stone does nothing
        assertEquals("lifeorb", a().item)
        vm.onItem(CalcSide.ATTACKER, "nosuchitem")
        assertEquals("lifeorb", a().item)
        vm.onItem(CalcSide.ATTACKER, "leftovers") // any other item: Knock Off and Poltergeist care
        assertEquals("leftovers", a().item)
        vm.onItem(CalcSide.ATTACKER, "choiceband")
        assertEquals("choiceband", a().item)
        val build = a()
        // Owner, 0.43: its own stone makes it the Mega, with its build; another item, or none, makes it the base form again.
        vm.onItem(CalcSide.ATTACKER, "garchompite")
        assertEquals("garchompmega" to "garchompite", a().speciesId to a().item)
        assertEquals(build.nature to build.sp, a().nature to a().sp)
        assertEquals(build.moveId, a().moveId)
        assertTrue(vm.state.value!!.itemStrip.any { it.id == "garchompite" } && vm.state.value!!.itemStrip.any { it.id == "lifeorb" })
        vm.onItem(CalcSide.ATTACKER, "lifeorb")
        assertEquals("garchomp" to "lifeorb", a().speciesId to a().item)
        vm.onItem(CalcSide.ATTACKER, "garchompite")
        vm.onItem(CalcSide.ATTACKER, null)
        assertEquals("garchomp" to null, a().speciesId to a().item)
        vm.onSpecies(CalcSide.ATTACKER, "garchompmega")
        assertEquals("garchompite", a().item)
        vm.onSpecies(CalcSide.ATTACKER, "garchomp")
        assertNull(a().item)
    }

    @Test fun charizardYsStoneSetsTheSun() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onSpecies(CalcSide.DEFENDER, "charizard")
        vm.onItem(CalcSide.DEFENDER, "charizarditey")
        assertEquals("charizardmegay", vm.state.value!!.inputs.defender.speciesId)
        assertEquals(Weather.SUN, vm.state.value!!.inputs.field.weather) // Drought, as on switching in
        vm.onItem(CalcSide.DEFENDER, "charizarditex")
        assertEquals("charizardmegax", vm.state.value!!.inputs.defender.speciesId)
    }

    @Test fun spEditsRespectTheBudget() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onSp(CalcSide.ATTACKER, Stat.DEF, 10) // 2/32/0/0/0/32 already spends 66
        assertEquals(0, vm.state.value!!.inputs.attacker.sp.def)
        vm.onSp(CalcSide.DEFENDER, Stat.HP, 0)
        assertEquals(202 - 32, vm.state.value!!.defender.stats.hp)
    }

    @Test fun raisingSpaAfterTheDefaultSpreadClampsToZero() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onSp(CalcSide.ATTACKER, Stat.SPA, 20) // budget is spent: 2+32+32 = 66
        assertEquals(0, vm.state.value!!.inputs.attacker.sp.spa)
        assertEquals(66, vm.state.value!!.inputs.attacker.sp.total)
    }

    @Test fun loweringSpeFreesRoomForSpa() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onSp(CalcSide.ATTACKER, Stat.SPE, 22) // frees 10
        vm.onSp(CalcSide.ATTACKER, Stat.SPA, 20) // wants 20, only 10 free
        val sp = vm.state.value!!.inputs.attacker.sp
        assertEquals(10, sp.spa)
        assertEquals(66, sp.total)
        vm.onSp(CalcSide.DEFENDER, Stat.SPE, 99) // per-stat cap 32, defender has 2 spare
        assertEquals(2, vm.state.value!!.inputs.defender.sp.spe)
    }

    @Test fun statusHpAbilityAndHitsInputs() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onStatus(CalcSide.DEFENDER, Status.PARALYSIS)
        assertEquals(Status.PARALYSIS, vm.state.value!!.inputs.defender.status)
        vm.onStatus(CalcSide.ATTACKER, Status.BURN)
        assertEquals(Status.BURN, vm.state.value!!.inputs.attacker.effectiveStatus)
        vm.onHp(CalcSide.DEFENDER, 0)
        assertEquals(1, vm.state.value!!.inputs.defender.hpPercent) // 1..100
        vm.onAbility(CalcSide.ATTACKER, "nosuchability")
        assertEquals(null, vm.state.value!!.inputs.attacker.ability)
        vm.onAbility(CalcSide.ATTACKER, "roughskin")
        assertEquals("roughskin", vm.state.value!!.attacker.ability.id)
        vm.onAbility(CalcSide.DEFENDER, "drought") // a weather setter sets the field
        assertEquals(Weather.SUN, vm.state.value!!.inputs.field.weather)
        assertEquals("Drought sets Sun", vm.state.value!!.setterNote)
        vm.onHitsSet(4) // Earthquake has no hit range: ignored
        assertEquals(null, vm.state.value!!.inputs.attacker.hits)
    }

    @Test fun allSixStatsStayWithinCapsOnBothSides() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        for (side in CalcSide.entries) {
            Stat.entries.forEach { vm.onSp(side, it, 0) }
            Stat.entries.forEach { vm.onSp(side, it, 99) } // HP, Atk, Def, SpA, SpD, Spe in order
        }
        for (side in listOf(vm.state.value!!.inputs.attacker, vm.state.value!!.inputs.defender)) {
            val sp = side.sp
            assertEquals(listOf(32, 32, 2, 0, 0, 0), listOf(sp.hp, sp.atk, sp.def, sp.spa, sp.spd, sp.spe))
            assertEquals(66, sp.total)
        }
    }

    @Test fun detailPresetsTheAttacker() = runTest(dispatcher) {
        val vm = vm()
        runCurrent() // the saved format must load first, or onSpecies is ignored
        assertNotEquals("garchompmega", vm.state.value!!.inputs.attacker.speciesId)
        vm.onSpecies(CalcSide.ATTACKER, "garchompmega")
        assertEquals("garchompmega", vm.state.value!!.inputs.attacker.speciesId)
        assertEquals("garchompite", vm.state.value!!.inputs.attacker.item)
        vm.onSpecies(CalcSide.ATTACKER, "zeraoramega") // upcoming: detail dims its calc button for this reason
        assertEquals("garchompmega", vm.state.value!!.inputs.attacker.speciesId)
    }

    @Test fun restoresTheSavedCalc() = runTest(dispatcher) {
        val saved = swapSides(defaultInputs(data), data)
        val vm = CalcViewModel(data, flowOf(BattleFormat.DOUBLES), flowOf(encodeLastCalc(saved)), work = Dispatchers.Unconfined)
        runCurrent()
        assertEquals(saved, vm.state.value!!.inputs)
    }

    @Test fun restoreFollowsTheCurrentFormat() = runTest(dispatcher) {
        val saved = defaultInputs(data) // saved in Doubles
        val vm = CalcViewModel(data, flowOf(BattleFormat.SINGLES), flowOf(encodeLastCalc(saved)), work = Dispatchers.Unconfined)
        runCurrent()
        assertFalse(vm.state.value!!.inputs.field.doubles)
        assertEquals(saved.attacker, vm.state.value!!.inputs.attacker)
    }

    @Test fun staleOrUnreadableSavedCalcStartsFromDefaults() = runTest(dispatcher) {
        val stale = defaultInputs(data).let { it.copy(attacker = it.attacker.copy(speciesId = "missingno")) }
        for (saved in listOf(flowOf(encodeLastCalc(stale)), flowOf("{oops"), flow<String?> { throw IOException("read failed") })) {
            val vm = CalcViewModel(data, flowOf(BattleFormat.DOUBLES), saved, work = Dispatchers.Unconfined)
            runCurrent()
            assertEquals(defaultInputs(data), vm.state.value!!.inputs)
        }
    }

    @Test fun savesEditsAfterAPauseButNotTheOpeningState() = runTest(dispatcher) {
        val saved = mutableListOf<String>()
        val vm = CalcViewModel(data, flowOf(BattleFormat.DOUBLES), flowOf(null), saveCalc = { saved += it }, work = Dispatchers.Unconfined)
        runCurrent()
        advanceTimeBy(1_000); runCurrent()
        assertTrue(saved.isEmpty()) // opening the calc is not an edit
        vm.onBoost(1); runCurrent()
        advanceTimeBy(400); runCurrent()
        vm.onBoost(1); runCurrent()
        advanceTimeBy(400); runCurrent()
        assertTrue(saved.isEmpty()) // still editing
        advanceTimeBy(200); runCurrent()
        assertEquals(1, saved.size)
        assertEquals(vm.state.value!!.inputs, decodeLastCalc(saved.single(), data))
    }

    /** A set of status moves only: the calc comes back with it after the app was closed, but it is no recent calc. */
    @Test fun aCalcWithoutAMoveIsSavedToo() = runTest(dispatcher) {
        val saved = mutableListOf<String>()
        var history: String? = null
        val vm = CalcViewModel(data, flowOf(BattleFormat.DOUBLES), flowOf(null), saveCalc = { saved += it }, updateCalcHistory = { f -> history = f(history) }, work = Dispatchers.Unconfined)
        runCurrent()
        vm.onTeamSet(CalcSide.ATTACKER, defaultInputs(data).attacker.copy(moveId = null)); runCurrent()
        advanceTimeBy(1_000); runCurrent()
        assertTrue(vm.state.value!!.noMove)
        assertEquals(null, decodeLastCalc(saved.single(), data)!!.attacker.moveId)
        assertNull(history)
    }

    @Test fun hitsStepperClampsAndAMoveChangeResetsIt() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onMove("scaleshot")
        assertTrue(vm.state.value!!.hitsRandom)
        vm.onHitsSet(3)
        assertEquals(3, vm.state.value!!.hits)
        vm.onHitsSet(7) // outside 2..5: ignored
        assertEquals(3, vm.state.value!!.hits)
        repeat(5) { vm.onHits(1) }
        assertEquals(5, vm.state.value!!.hits)
        repeat(9) { vm.onHits(-1) }
        assertEquals(2, vm.state.value!!.hits)
        vm.onMove("earthquake")
        assertNull(vm.state.value!!.inputs.attacker.hits)
        vm.onHits(1) // a one-hit move has no hit count
        assertNull(vm.state.value!!.inputs.attacker.hits)
    }

    @Test fun clearingTheFieldKeepsTheFormat() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onField(vm.state.value!!.inputs.field.copy(weather = Weather.SUN))
        vm.onTrickRoom(true)
        assertEquals(Weather.SUN, vm.state.value!!.inputs.field.weather)
        assertTrue(vm.state.value!!.inputs.trickRoom)
        vm.onClearField()
        assertEquals(Field(doubles = true), vm.state.value!!.inputs.field)
        assertFalse(vm.state.value!!.inputs.trickRoom)
        vm.onTrickRoom(true)
        assertTrue(vm.state.value!!.inputs.trickRoom)
    }

    @Test fun compareSwapAndClose() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onCompare()
        vm.onMove("dragonclaw")
        assertEquals("earthquake", vm.state.value!!.inputs.compare!!.moveId)
        val view = vm.compare(vm.state.value!!.inputs)!!
        assertEquals(listOf("Earthquake", "Dragon Claw"), listOf(view.a, view.b).map { it.move.name })
        vm.onSwapCompare()
        assertEquals("earthquake", vm.state.value!!.inputs.attacker.moveId)
        assertEquals("dragonclaw", vm.state.value!!.inputs.compare!!.moveId)
        vm.onCloseCompare()
        assertNull(vm.state.value!!.inputs.compare)
        assertNull(vm.state.value!!.inputs.compareField)
        assertNull(vm.compare(vm.state.value!!.inputs))
        vm.onCompare()
        vm.onCompare() // the button reads as on, so a second tap turns Compare off
        assertNull(vm.state.value!!.inputs.compare)
    }

    /** An in-memory string store with the same read-change-write contract as Preferences.updateSavedCalcs. */
    private class FakeList(start: String? = null) {
        val flow = MutableStateFlow(start)
        suspend fun update(change: (String?) -> String?) { change(flow.value)?.let { flow.value = it } }
    }

    private var ids = 0
    private fun savingVm(saved: FakeList, history: FakeList = FakeList()) = CalcViewModel(
        data, flowOf(BattleFormat.DOUBLES),
        savedCalcs = saved.flow, updateSavedCalcs = saved::update,
        calcHistory = history.flow, updateCalcHistory = history::update,
        now = { 42L }, newId = { "id${ids++}" },
    work = Dispatchers.Unconfined)

    @Test fun saveAddsOnceAndLoadKeepsTheFormat() = runTest(dispatcher) {
        val vm = savingVm(FakeList())
        val messages = mutableListOf<String>()
        backgroundScope.launch { vm.messages.collect { messages += it } }
        runCurrent()
        vm.onSave(); runCurrent()
        vm.onSave(); runCurrent()
        assertEquals(listOf("Calc saved", "Already saved"), messages)
        val row = vm.saved.value.single()
        assertEquals("Garchomp into Incineroar", row.title)
        vm.onMove("dragonclaw")
        vm.onLoad(row.inputs.copy(field = row.inputs.field.copy(doubles = false)))
        assertEquals("earthquake", vm.state.value!!.inputs.attacker.moveId)
        assertTrue(vm.state.value!!.inputs.field.doubles) // the app's format wins
    }

    /** Review: after Save nothing on the calc changed. The button reads "Saved" while the calc on screen is in the list. */
    @Test fun theSaveButtonKnowsWhenThisCalcIsSaved() = runTest(dispatcher) {
        val vm = savingVm(FakeList())
        runCurrent()
        assertFalse(isSaved(vm.saved.value, vm.state.value!!.inputs))
        vm.onSave(); runCurrent()
        assertTrue(isSaved(vm.saved.value, vm.state.value!!.inputs))
        vm.onMove("dragonclaw")
        assertFalse(isSaved(vm.saved.value, vm.state.value!!.inputs)) // a changed calc is a new one
        vm.onMove("earthquake")
        assertTrue(isSaved(vm.saved.value, vm.state.value!!.inputs))
    }

    @Test fun settledEditsGoToHistoryOncePerMatchup() = runTest(dispatcher) {
        val vm = savingVm(FakeList(), FakeList())
        runCurrent()
        vm.onBoost(1); advanceTimeBy(600); runCurrent()
        vm.onBoost(1); advanceTimeBy(600); runCurrent()
        assertEquals(1, vm.history.value.size)
        vm.onMove("dragonclaw"); advanceTimeBy(600); runCurrent()
        assertEquals(listOf("Garchomp Dragon Claw into Incineroar", "Garchomp Earthquake into Incineroar"), vm.history.value.map { it.title })
        vm.onClearHistory(); runCurrent()
        assertTrue(vm.history.value.isEmpty())
    }

    /** Item 31: "Clear" on the recent list hands back what it held; Undo puts it back. An empty list offers no Undo. */
    @Test fun clearRecentThenUndo() = runTest(dispatcher) {
        val vm = savingVm(FakeList(), FakeList())
        runCurrent()
        vm.onBoost(1); advanceTimeBy(600); runCurrent()
        vm.onMove("dragonclaw"); advanceTimeBy(600); runCurrent()
        assertEquals(2, vm.history.value.size)
        var cleared: SavedCalcList? = null
        vm.clearHistory { cleared = it }; runCurrent()
        assertTrue(vm.history.value.isEmpty())
        assertEquals(2, cleared!!.entries.size)
        var again: SavedCalcList? = null
        vm.clearHistory { again = it }; runCurrent() // a second tap on an empty list
        assertNull(again)
        assertTrue(vm.undoClearHistory(cleared!!)); runCurrent()
        assertEquals(2, vm.history.value.size)
    }

    /** Item 31: "Clear all" on the field can be undone; the Pokémon picked since stay. */
    @Test fun clearFieldThenUndo() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        assertNull(vm.clearFieldForUndo()) // nothing on the field: nothing to undo
        vm.onTailwind(true)
        vm.onField(vm.state.value!!.inputs.field.copy(weather = Weather.RAIN))
        val before = vm.clearFieldForUndo()!!
        assertFalse(vm.state.value!!.inputs.tailwind)
        vm.onSpecies(CalcSide.DEFENDER, "rotomwash")
        vm.undoClearField(before)
        val i = vm.state.value!!.inputs
        assertTrue(i.tailwind)
        assertEquals(Weather.RAIN, i.field.weather)
        assertEquals("rotomwash", i.defender.speciesId)
    }

    @Test fun deleteThenUndo() = runTest(dispatcher) {
        val vm = savingVm(FakeList())
        runCurrent()
        vm.onSave(); runCurrent()
        var undo: Pair<SavedCalc, Int>? = null
        vm.deleteSaved(vm.saved.value.single().id) { e, i -> undo = e to i }
        runCurrent()
        assertTrue(vm.saved.value.isEmpty())
        vm.restoreSaved(undo!!.first, undo!!.second); runCurrent()
        assertEquals(1, vm.saved.value.size)
    }

    @Test fun undoWorksAfterLeavingCalc() = runTest(dispatcher) {
        val list = FakeList()
        val vm = savingVm(list)
        runCurrent()
        vm.onSave(); runCurrent()
        var undo: Pair<SavedCalc, Int>? = null
        vm.deleteSaved(vm.saved.value.single().id) { e, i -> undo = e to i }
        runCurrent()
        vm.viewModelScope.cancel() // the snackbar outlives the screen; its Undo must still save
        assertTrue(vm.restoreSaved(undo!!.first, undo!!.second))
        assertEquals(1, decodeSavedCalcs(list.flow.value)!!.entries.size)
    }

    @Test fun anUndoThatCantBeSavedSaysSoToItsCaller() = runTest(dispatcher) {
        assertFalse(savingVm(FakeList("not json")).restoreSaved(SavedCalc("c", 1, defaultInputs(data)), 0))
    }

    @Test fun anUnreadableSavedListIsNeverOverwritten() = runTest(dispatcher) {
        val saved = FakeList("not json")
        val vm = savingVm(saved)
        val messages = mutableListOf<String>()
        backgroundScope.launch { vm.messages.collect { messages += it } }
        runCurrent()
        vm.onSave(); runCurrent()
        assertEquals("not json", saved.flow.value)
        assertEquals(listOf(SAVE_CALC_FAILED), messages)
    }

    @Test fun aFailedDeleteSaysDelete() = runTest(dispatcher) {
        val saved = FakeList("not json")
        val vm = savingVm(saved)
        val messages = mutableListOf<String>()
        backgroundScope.launch { vm.messages.collect { messages += it } }
        runCurrent()
        vm.deleteSaved("id0") { _, _ -> error("nothing was deleted") }; runCurrent()
        assertEquals(listOf(DELETE_CALC_FAILED), messages)
        assertEquals("Couldn't delete the calc. Try again.", DELETE_CALC_FAILED)
    }

    @Test fun applyBuildSetsNatureAndSpWithinTheRules() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onApplyBuild(CalcSide.DEFENDER, SpPlan(Nature.BOLD, Stats(10, 0, 20, 0, 0, 0)))
        assertEquals(Nature.BOLD, vm.state.value!!.inputs.defender.nature)
        assertEquals(Stats(10, 0, 20, 0, 0, 0), vm.state.value!!.inputs.defender.sp)
        vm.onApplyBuild(CalcSide.DEFENDER, SpPlan(Nature.BOLD, Stats(40, 0, 0, 0, 0, 0))) // over the per-stat cap: ignored
        assertEquals(Stats(10, 0, 20, 0, 0, 0), vm.state.value!!.inputs.defender.sp)
        assertEquals(32, vm.state.value!!.maxSpPerStat)
    }

    @Test fun applyWaySetsTheItemAndTheBuild() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        val inputs = vm.state.value!!.inputs
        val base = vm.reverse(inputs, ReverseGoal.KO, 1)
        val ways = vm.otherWays(inputs, ReverseGoal.KO, 1, base)!!
        val band = OtherWay(WayChange.HeldItem("choiceband", "Choice Band"), SpPlan(Nature.JOLLY, Stats(2, 20, 0, 0, 0, 32)), 20, null)
        vm.onApplyWay(ways, band)
        val attacker = vm.state.value!!.inputs.attacker
        assertEquals("choiceband", attacker.item)
        assertEquals(Nature.JOLLY, attacker.nature)
        assertEquals(Stats(2, 20, 0, 0, 0, 32), attacker.sp)
        vm.onApplyWay(ways, band.copy(change = WayChange.HeldItem("lifeorb", "Life Orb"), plan = SpPlan(Nature.JOLLY, Stats(40, 0, 0, 0, 0, 0)))) // over the cap: ignored
        assertEquals("choiceband", vm.state.value!!.inputs.attacker.item)
        // A defender's setup row gives it the build and the stage.
        val defending = OtherWays(CalcSide.DEFENDER, ReverseGoal.SURVIVE, Stat.DEF, emptyList(), null)
        vm.onApplyWay(defending, OtherWay(WayChange.Setup("bulkup", "Bulk Up", Stat.DEF, 1), SpPlan(Nature.IMPISH, Stats(10, 0, 10, 0, 0, 0)), 20, "needs a turn"))
        val set = vm.state.value!!.inputs.defender
        assertEquals(Stats(10, 0, 10, 0, 0, 0), set.sp)
        assertEquals(mapOf(Stat.DEF to 1), set.stages)
    }

    @Test fun abilityPickerSetsIntimidateAndTheSetterField() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onAbility(CalcSide.DEFENDER, "blaze")
        assertFalse(vm.state.value!!.inputs.defender.intimidate)
        vm.onAbility(CalcSide.DEFENDER, "intimidate")
        assertTrue(vm.state.value!!.inputs.defender.intimidate)
        val expected = withAbility(vm.state.value!!.inputs, data, CalcSide.DEFENDER, "drought")
        vm.onAbility(CalcSide.DEFENDER, "drought")
        assertEquals(Weather.SUN, vm.state.value!!.inputs.field.weather)
        assertEquals(expected.defender.ability, vm.state.value!!.inputs.defender.ability)
    }
}
