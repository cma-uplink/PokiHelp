package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.CollectionState
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.usageBrain
import app.pokihelp.feature.teams.slotWithSpecies
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Plan 2 Task 5: per-species usage reaches the brain and lifts the moves players run. */
class UsageScoringTest {
    private val file = parseUsageFile(File("src/main/assets/meta/usage.json").readText())
    private val inputs = UsageInputs(file, null, null)

    @Test fun usageLiftsWhatPlayersRun() {
        val p = usageBrain().builds.propose(TeamSlot("farigiraf", ability = "armortail"), emptyList()).picks.map { it.move.id }
        assertTrue(p.toString(), "trickroom" in p && "helpinghand" in p)
    }

    @Test fun unlistedStatusTakesItsValueFromUsage() {
        val form = data.speciesById.getValue("farigiraf"); val imprison = data.movesById.getValue("imprison")
        val adv = usageBrain().builds; val needs = adv.needs(emptyList())
        val u = usageBrain().context.usageFor("farigiraf")
        assertEquals(5.0, adv.utility(imprison, emptyList(), form, "armortail", needs, false, false).value, 0.0)
        assertTrue(adv.utility(imprison, emptyList(), form, "armortail", needs, false, false, usage = u).value > 5.0)
    }

    @Test fun noUsageIsTheFixedScorer() { // 30 roster species: the default advisor and one with NoUsage agree exactly
        val b = brain(); val plain = BuildAdvisor(data, true, b.threats); val none = BuildAdvisor(data, true, b.threats, usageFor = NoUsage)
        b.roster.take(30).forEach { s -> val slot = slotWithSpecies(TeamSlot(), s); assertEquals(s.id, plain.propose(slot, emptyList()), none.propose(slot, emptyList())) }
    }

    @Test fun lookupBuildsEachSpeciesOnce() { val l = SlotUsageLookup(inputs, true, data); assertSame(l("farigiraf"), l("farigiraf")); assertNull(l("clawitzer")) }

    @Test fun hubKeepsOneBrainPerUsageSnapshot() = runBlocking {
        val snap = MutableStateFlow(UsageInputs(file, null, null))
        val hub = BrainHub(flowOf(CollectionState(emptyList())), flowOf(BattleFormat.DOUBLES), flowOf(emptyList()), usage = snap)
        val a = hub.brains(data).first(); val b = hub.brains(data).first()
        assertSame(a, b)
        snap.value = UsageInputs(file, null, null) // new live sets merged: a new snapshot
        assertNotSame(a, hub.brains(data).first())
    }
}
