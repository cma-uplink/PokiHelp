package app.pokihelp.feature.teams.brainui

import app.pokihelp.MemoryPrefsStore
import app.pokihelp.RealData
import app.pokihelp.core.data.CollectionState
import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.domain.brain.BestSixOptions
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.StubTeamBrain
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamPlan
import app.pokihelp.feature.teams.validateTeam
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import app.pokihelp.releaseMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean

@OptIn(ExperimentalCoroutinesApi::class)
class BestSixViewModelTest {
    private val data = RealData.data
    private val meta = SampleRepository { File("src/main/assets/sample/$it").readText() }.metaTeams()

    /** Owned: every sample meta team member with its sample build (Garchomp three times, items repeated across teams). */
    private val owned = meta.flatMap { it.slots }.groupBy { it.speciesId!! }.map { (id, builds) ->
        OwnedEntry(id, builds.mapIndexed { i, s -> OwnedBuild("b$i", "Sample $i", s) })
    }
    private val stub = StubTeamBrain(BrainContext(data, true, owned, meta))

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = releaseMain()

    /** Reports half way, then spins (calling checkCancel) until [release] or cancellation. */
    private class Slow(private val real: TeamBrain) : TeamBrain by real {
        val release = CountDownLatch(1)
        val cancelled = AtomicBoolean(false)
        var options: BestSixOptions? = null
        override fun bestSix(options: BestSixOptions, checkCancel: () -> Unit, onProgress: (Float) -> Unit): BestTeam {
            this.options = options
            onProgress(0.5f)
            try { while (release.count > 0) { checkCancel(); Thread.sleep(5) } } catch (e: CancellationException) { cancelled.set(true); throw e }
            return real.bestSix(options, checkCancel, onProgress)
        }
    }

    private fun vm(
        brain: TeamBrain, store: TeamsStore = TeamsStore(MemoryPrefsStore()), saved: String? = null, kept: MutableList<String> = mutableListOf(),
        collection: List<OwnedEntry> = owned,
    ) = BestSixViewModel(flowOf(brain), flowOf(CollectionState(collection)), store, flowOf(saved), { kept += it }, newId = { "new" })

    @Test fun idleThenRunningWithProgressThenDone() = runBlocking {
        val slow = Slow(stub)
        val vm = vm(slow)
        assertEquals(BestSixState.Idle, vm.state.value)
        assertEquals(owned.size, withTimeout(5_000) { vm.ownedCount.first { it != null } })
        vm.build()
        assertEquals(BestSixState.Running(0.5f), withTimeout(5_000) { vm.state.first { it == BestSixState.Running(0.5f) } })
        slow.release.countDown()
        val done = withTimeout(5_000) { vm.state.first { it is BestSixState.Done } } as BestSixState.Done
        assertEquals(6, done.team.slots.size)
        assertEquals(true, slow.options?.ownedOnly)
    }

    @Test fun cancelStopsTheSearchAndGoesBackToIdle() = runBlocking {
        val slow = Slow(stub)
        val vm = vm(slow)
        vm.build()
        // Wait for the search's own progress report, so cancel lands while the search runs (not before it starts).
        withTimeout(5_000) { vm.state.first { it == BestSixState.Running(0.5f) } }
        vm.cancel()
        assertEquals(BestSixState.Idle, vm.state.value)
        withTimeout(5_000) { while (!slow.cancelled.get()) delay(5) }
        delay(50)
        assertEquals(BestSixState.Idle, vm.state.value) // a late progress report doesn't bring it back
    }

    @Test fun rebuildOptionsAddUp() = runBlocking {
        val slow = Slow(stub).apply { release.countDown() }
        val vm = vm(slow)
        vm.setOwnedOnly(false)
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        vm.rebuildWithout(setOf("garchomp"))
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        assertEquals(BestSixOptions(ownedOnly = false, exclude = setOf("garchomp")), slow.options)
        vm.rebuildKeeping(setOf("incineroar", "garchomp"))
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        assertEquals(BestSixOptions(ownedOnly = false, mustInclude = setOf("incineroar", "garchomp")), slow.options)
    }

    @Test fun saveWritesAValidNewTeamAndOpensIt() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore())
        val vm = vm(stub, store)
        vm.build()
        val done = withTimeout(5_000) { vm.state.first { it is BestSixState.Done } } as BestSixState.Done
        var opened: String? = null
        vm.save { opened = it }
        val saved = withTimeout(5_000) { store.teams.first { it.teams.isNotEmpty() } }.teams.single()
        withTimeout(5_000) { while (opened == null) delay(5) }
        assertEquals("new", opened)
        assertEquals(BEST_SIX_NAME, saved.name)
        assertEquals(done.team.slots, saved.slots)
        val clauses = validateTeam(saved, data).filter { "Clause" in it.text }
        assertTrue(clauses.toString(), clauses.isEmpty())
        assertTrue(saved.slots.all { it.speciesId != null })
    }

    @Test fun aBrainErrorFailsWithoutCrashing() = runBlocking {
        val broken = object : TeamBrain by stub {
            override fun bestSix(options: BestSixOptions, checkCancel: () -> Unit, onProgress: (Float) -> Unit): BestTeam = error("engine bug")
        }
        val vm = vm(broken)
        vm.build()
        assertEquals(BestSixState.Failed, withTimeout(5_000) { vm.state.first { it == BestSixState.Failed } })
    }

    @Test fun theChosenPlanGoesToTheEngineAndIsRemembered() = runBlocking {
        val slow = Slow(stub).apply { release.countDown() }
        val kept = mutableListOf<String>()
        val vm = vm(slow, kept = kept)
        assertEquals(PlanChoice(), vm.choice.value) // Best overall is the default
        vm.choose(TeamPlan.TRICK_ROOM)
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        assertEquals(TeamPlan.TRICK_ROOM, slow.options?.plan)
        withTimeout(5_000) { while (kept.isEmpty()) delay(5) }
        assertEquals(listOf("TRICK_ROOM"), kept)
        // Rebuilds keep the plan; Change plan goes back to the plans with the choice kept.
        vm.rebuildWithout(setOf("garchomp"))
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        assertEquals(TeamPlan.TRICK_ROOM, slow.options?.plan)
        vm.changePlan()
        assertEquals(BestSixState.Idle, vm.state.value)
        assertEquals(TeamPlan.TRICK_ROOM, vm.choice.value.plan)
    }

    @Test fun theLastPlanIsTheStartingChoice() = runBlocking {
        val vm = vm(stub, saved = "AROUND:garchomp")
        assertEquals(PlanChoice(TeamPlan.AROUND, "garchomp"), withTimeout(5_000) { vm.choice.first { it.plan == TeamPlan.AROUND } })
        assertEquals(PlanChoice(), PlanChoice.of("NOT_A_PLAN"))
        assertEquals(PlanChoice.of("SUN"), PlanChoice(TeamPlan.SUN))
    }

    @Test fun aroundNeedsItsPokemonFirst() = runBlocking {
        val slow = Slow(stub).apply { release.countDown() }
        val vm = vm(slow)
        vm.choose(TeamPlan.AROUND)
        vm.build()
        assertEquals(BestSixState.Idle, vm.state.value) // nothing chosen yet
        vm.choose(TeamPlan.AROUND, "incineroar")
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        assertEquals("incineroar", slow.options?.around)
    }

    @Test fun readinessFillsInAndIsEmptyWithNothingOwned() = runBlocking {
        val vm = vm(stub)
        assertEquals(TeamPlan.entries.toSet(), withTimeout(5_000) { vm.readiness.first { it.isNotEmpty() } }.keys)
        val none = vm(stub, collection = emptyList())
        withTimeout(5_000) { none.ownedCount.first { it == 0 } }
        delay(50)
        assertTrue(none.readiness.value.isEmpty())
    }

    @Test fun savedTeamsAreNamedAfterThePlan() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore())
        store.update { listOf(app.pokihelp.core.data.Team("old", "Sun 1")) }
        val vm = vm(stub, store)
        vm.choose(TeamPlan.SUN)
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        var opened: String? = null
        vm.save { opened = it }
        withTimeout(5_000) { while (opened == null) delay(5) }
        assertEquals("Sun 2", store.teams.first().teams.first().name)
        assertEquals(BEST_SIX_NAME, planTeamName(TeamPlan.OVERALL, null, emptyList()))
        assertEquals("Around Garchomp 1", planTeamName(TeamPlan.AROUND, "Garchomp", emptyList()))
    }
}
