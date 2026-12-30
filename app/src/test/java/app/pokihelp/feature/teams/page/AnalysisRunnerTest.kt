package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.feature.teams.weavileSlot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Order, cancelling and "the last answer stays" (spec 8), with parts that only carry which team they were worked out for. */
@OptIn(ExperimentalCoroutinesApi::class)
class AnalysisRunnerTest {
    private fun input(vararg species: String) = AnalysisInput(RealData.data, emptySet(), species.map { TeamSlot(it) }, true, null, Foes.Top(emptyList()))
    private fun part(input: AnalysisInput) = SpeedPart(input.foes, input.slots.mapIndexed { i, s -> SpeedMember(i, s, RealData.data.speciesById.getValue(s.speciesId!!), Stats.ZERO, Stats.ZERO) }, emptyList())
    private fun SpeedPart?.names() = this?.members?.map { it.species.id }

    private fun TestScope.runner(compute: suspend (TeamTab, AnalysisInput) -> Any) =
        AnalysisRunner(StandardTestDispatcher(testScheduler), debounceMs = 100) { tab, i, _, _ -> compute(tab, i) }

    /** Background work doesn't hold up advanceUntilIdle, so time is moved well past the debounce instead. */
    private fun TestScope.settle() { testScheduler.advanceTimeBy(1_000); runCurrent() }

    private fun part(tab: TeamTab, i: AnalysisInput): Any = when (tab) {
        TeamTab.SUMMARY -> SummaryPart(null, emptyList(), emptyList())
        TeamTab.DEFENSE -> DefensePart(emptyList())
        TeamTab.OFFENSE -> OffensePart(emptyList())
        TeamTab.THREATS -> ThreatsPart(i.foes, true, emptyList())
        TeamTab.SPEED -> part(i)
        TeamTab.DAMAGE -> DamagePart(i.foes, i.pair, i.doubles)
    }

    @Test fun theOpenTabIsWorkedOutFirstAndATabOpenedMeanwhileIsNext() = runTest {
        val order = mutableListOf<TeamTab>()
        val open = MutableStateFlow(TeamTab.SPEED)
        val r = runner { tab, i -> order += tab; if (tab == TeamTab.SPEED) open.value = TeamTab.DAMAGE; part(tab, i) }
        val seen = mutableListOf<TeamAnalysis>()
        backgroundScope.launch { r.run(MutableStateFlow(input("garchomp")), open).collect { seen += it } }
        settle()
        assertEquals(listOf(TeamTab.SPEED, TeamTab.DAMAGE, TeamTab.SUMMARY, TeamTab.DEFENSE, TeamTab.OFFENSE, TeamTab.THREATS), order)
        assertEquals(listOf("garchomp"), seen.first().speed.names()) // shown before the rest is ready
        assertNull(seen.first().defense)
        assertEquals(emptySet<TeamTab>(), seen.last().pending)
    }

    @Test fun aNewEditCancelsTheOldRunAndTheLastAnswerStaysUntilTheNewOne() = runTest {
        val first = input("garchomp"); val stuck = input("weavile"); val newest = input("snorlax")
        var cancelled = false
        val r = runner { tab, i ->
            if (i == stuck && tab == TeamTab.SPEED) try { awaitCancellation() } finally { cancelled = true }
            part(tab, i)
        }
        val inputs = MutableStateFlow(first)
        var last: TeamAnalysis? = null
        backgroundScope.launch { r.run(inputs, MutableStateFlow(TeamTab.SPEED)).collect { last = it } }
        settle()
        inputs.value = stuck
        settle()
        assertEquals(listOf("garchomp"), last!!.speed.names()) // the old answer is still there
        inputs.value = newest
        settle()
        assertTrue(cancelled)
        assertEquals(listOf("snorlax"), last!!.speed.names())
        assertEquals(newest, last!!.input)
        assertEquals(emptySet<TeamTab>(), last!!.pending)
    }

    @Test fun aBurstOfEditsIsOneRun() = runTest {
        var runs = 0
        val r = runner { tab, i -> if (tab == TeamTab.SPEED) runs++; part(tab, i) }
        val inputs = MutableStateFlow(input("garchomp"))
        backgroundScope.launch { r.run(inputs, MutableStateFlow(TeamTab.SPEED)).collect {} }
        settle()
        listOf("weavile", "snorlax", "incineroar").forEach { inputs.value = input(it); testScheduler.advanceTimeBy(50) }
        settle()
        assertEquals(2, runs)
    }

    @Test fun anotherPairOnlyWorksOutDamageAgain() = runTest {
        val order = mutableListOf<TeamTab>()
        val r = runner { tab, i -> order += tab; part(tab, i) }
        val inputs = MutableStateFlow(input("garchomp"))
        backgroundScope.launch { r.run(inputs, MutableStateFlow(TeamTab.DAMAGE)).collect {} }
        settle()
        order.clear()
        inputs.value = inputs.value.copy(pair = DamagePair(foe = "weavile"))
        settle()
        assertEquals(listOf(TeamTab.DAMAGE), order)
    }

    @Test fun aPartThatFailsSaysSoAndTheOthersStillCome() = runTest {
        val r = runner { tab, i -> if (tab == TeamTab.DEFENSE) error("boom") else part(tab, i) }
        var last: TeamAnalysis? = null
        backgroundScope.launch { r.run(MutableStateFlow(input("garchomp")), MutableStateFlow(TeamTab.SUMMARY)).collect { last = it } }
        settle()
        assertEquals(setOf(TeamTab.DEFENSE), last!!.failed)
        assertNull(last!!.defense)
        assertEquals(listOf("garchomp"), last!!.speed.names())
    }

    /** Review I2: while the new foes are being worked out, the old rows keep the old foes' name. */
    @Test fun aPartStillWaitingKeepsItsOwnFoes() = runTest {
        val rival = Foes.Team("Rival", listOf(TeamSlot("weavile")))
        val r = runner { tab, i -> if (i.foes == rival && tab == TeamTab.THREATS) awaitCancellation(); part(tab, i) }
        val inputs = MutableStateFlow(input("garchomp"))
        var last: TeamAnalysis? = null
        backgroundScope.launch { r.run(inputs, MutableStateFlow(TeamTab.DEFENSE)).collect { last = it } }
        settle()
        inputs.value = inputs.value.copy(foes = rival)
        settle()
        assertEquals(rival, last!!.input.foes)
        assertTrue(TeamTab.THREATS in last!!.pending)
        assertEquals(Foes.Top(emptyList()), last!!.threats!!.foes)
    }

    @Test fun onlyThePokemonThatChangedIsWorkedOutAgain() = runTest {
        val worked = mutableListOf<Pair<String?, String?>>()
        val foes = listOf("weavile", "snorlax").map { TeamSlot(it) }
        val r = AnalysisRunner(StandardTestDispatcher(testScheduler), debounceMs = 100) { tab, i, cache, _ ->
            if (tab == TeamTab.THREATS) i.slots.forEach { m -> foes.forEach { f -> cache.pair(m, f, i.doubles) { worked += m.speciesId to f.speciesId; 1 } } }
            part(tab, i)
        }
        val inputs = MutableStateFlow(input("garchomp", "incineroar"))
        backgroundScope.launch { r.run(inputs, MutableStateFlow(TeamTab.THREATS)).collect {} }
        settle()
        assertEquals(4, worked.size)
        worked.clear()
        inputs.value = input("garchomp", "whimsicott")
        settle()
        assertEquals(listOf("whimsicott" to "weavile", "whimsicott" to "snorlax"), worked)
        worked.clear()
        inputs.value = input("whimsicott", "garchomp") // a swap changes no pair
        settle()
        assertEquals(emptyList<Any>(), worked)
        inputs.value = inputs.value.copy(doubles = false)
        settle()
        assertEquals(4, worked.size)
    }

    @Test fun comingBackToTheScreenShowsTheSameAnswerWithoutARun() = runTest {
        var runs = 0
        val r = runner { tab, i -> runs++; part(tab, i) }
        val inputs = MutableStateFlow(input("garchomp"))
        val open = MutableStateFlow(TeamTab.SUMMARY)
        val job = launch { r.run(inputs, open).collect {} }
        settle(); job.cancel()
        var again: TeamAnalysis? = null
        backgroundScope.launch { r.run(inputs, open).collect { again = it } }
        settle()
        assertEquals(TeamTab.entries.size, runs)
        assertEquals(listOf("garchomp"), again!!.speed.names())
    }

    private val brain = app.pokihelp.core.domain.brain.StubTeamBrain(app.pokihelp.core.domain.brain.BrainContext(RealData.data, true, emptyList(), emptyList()))
    private fun score(total: Double) = app.pokihelp.core.domain.brain.TeamScore(total, emptyList(), null, 1)

    /** Every grade the Summary showed, in order, for inputs that start as [first]; [kept] gets what was saved. */
    private fun TestScope.grades(first: AnalysisInput, kept: MutableList<Double>, then: (MutableStateFlow<AnalysisInput>) -> Unit = {}): List<Double?> {
        val r = AnalysisRunner(
            StandardTestDispatcher(testScheduler), 100, savedScore = { i -> score(70.0).takeIf { i.slots.first().speciesId == "garchomp" } }, keepScore = { _, s -> kept += s.total },
        ) { tab, i, _, _ -> if (tab == TeamTab.SUMMARY) SummaryPart(i.brain?.let { score(80.0) }, emptyList(), emptyList(), i.brainPending) else part(tab, i) }
        val seen = mutableListOf<Double?>()
        val inputs = MutableStateFlow(first)
        backgroundScope.launch { r.run(inputs, MutableStateFlow(TeamTab.SUMMARY)).collect { if (it.summary != null) seen += it.summary?.score?.total } }
        settle(); then(inputs); settle()
        return seen.fold(emptyList()) { l, x -> if (l.isNotEmpty() && l.last() == x) l else l + x }
    }

    @Test fun theSavedGradeShowsUntilTheBrainHasTheNewOne() = runTest {
        val kept = mutableListOf<Double>()
        val waiting = input("garchomp").copy(brainPending = true)
        assertEquals(listOf(70.0, 80.0), grades(waiting, kept) { it.value = waiting.copy(brain = brain, brainPending = false) })
        assertEquals(listOf(80.0), kept) // the saved one is never saved again
    }

    @Test fun theSavedGradeComesFirstAlsoWhenTheBrainIsThereAlready() = runTest {
        assertEquals(listOf(70.0, 80.0), grades(input("garchomp").copy(brain = brain), mutableListOf()))
    }

    @Test fun aTeamWithoutASavedGradeWaitsAndAFailedBrainShowsNone() = runTest {
        assertEquals(listOf(null, 80.0), grades(input("weavile").copy(brainPending = true), mutableListOf()) { it.value = input("weavile").copy(brain = brain) })
        assertEquals(listOf(70.0, null), grades(input("garchomp").copy(brainPending = true), mutableListOf()) { it.value = input("garchomp") })
    }
}
