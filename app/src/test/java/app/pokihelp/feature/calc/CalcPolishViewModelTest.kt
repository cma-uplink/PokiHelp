package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.damage.Status
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/** The view model's Release J actions: blocked statuses (B4), meta set (B1), Showdown paste and spread partners. */
@OptIn(ExperimentalCoroutinesApi::class)
class CalcPolishViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val data = RealData.data
    private val usage = parseUsageFile(File("src/main/assets/meta/usage.json").readText())

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm() = CalcViewModel(data, flowOf(BattleFormat.DOUBLES), usageFile = flowOf(usage))

    @Test fun blockedStatusIsIgnoredAndDroppedOnChange() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onStatus(CalcSide.DEFENDER, Status.BURN) // Incineroar is Fire
        assertEquals(Status.NONE, vm.state.value!!.inputs.defender.status)
        vm.onStatus(CalcSide.ATTACKER, Status.BURN)
        assertEquals(Status.BURN, vm.state.value!!.inputs.attacker.status)
        vm.onSpecies(CalcSide.ATTACKER, "charizard")
        assertEquals(Status.NONE, vm.state.value!!.inputs.attacker.status)
    }

    @Test fun metaSetAndPasteFillASide() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        val meta = vm.state.value!!.meta!!
        assertNotNull(meta.defender)
        vm.onMetaSet(CalcSide.DEFENDER)
        assertEquals(meta.defender, vm.state.value!!.inputs.defender)
        vm.onPasteSet(CalcSide.ATTACKER, "Rillaboom @ Choice Band\nAbility: Grassy Surge\nEVs: 32 Atk / 32 Spe\nAdamant Nature\n- Wood Hammer\n")
        val a = vm.state.value!!.inputs.attacker
        assertEquals("rillaboom", a.speciesId)
        assertEquals("choiceband", a.item)
        assertEquals("woodhammer", a.moveId)
        vm.onPasteSet(CalcSide.ATTACKER, "not a set")
        assertEquals("rillaboom", vm.state.value!!.inputs.attacker.speciesId) // nothing changes
        // A real set that can't attack says why, not "copy a set first".
        val messages = mutableListOf<String>()
        val job = backgroundScope.launch { vm.messages.collect { messages += it } }
        runCurrent()
        vm.onPasteSet(CalcSide.ATTACKER, "Ditto @ Choice Scarf\nAbility: Imposter\nHardy Nature\n- Transform\n")
        runCurrent()
        assertTrue(messages.last(), messages.last().startsWith("Ditto has no attack"))
        job.cancel()
    }

    @Test fun partnersCanBeAddedAndRemoved() = runTest(dispatcher) {
        val vm = vm()
        runCurrent()
        vm.onPartner(Partner.FOE2, "rillaboom")
        assertEquals("rillaboom", vm.state.value!!.inputs.foe2!!.speciesId)
        assertEquals(listOf("Foe 2"), vm.state.value!!.spread!!.map { it.role })
        vm.onPartner(Partner.FOE2, null)
        assertNull(vm.state.value!!.inputs.foe2)
    }
}
