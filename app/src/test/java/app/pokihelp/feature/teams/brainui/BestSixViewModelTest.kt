package app.pokihelp.feature.teams.brainui

import app.pokihelp.MemoryPrefsStore
import app.pokihelp.RealData
import app.pokihelp.core.data.CollectionState
import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.domain.brain.AnchorProfile
import app.pokihelp.core.domain.brain.BestSixOptions
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.StubTeamBrain
import app.pokihelp.core.domain.brain.TeamBrain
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

    private fun vm(brain: TeamBrain, store: TeamsStore = TeamsStore(MemoryPrefsStore())) =
        BestSixViewModel(flowOf(brain), flowOf(CollectionState(owned)), store, newId = { "new" })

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
        assertEquals("new", vm.savedId.value)
    }

    @Test fun aSecondSaveOpensTheSavedTeamWithoutACopyAndABuildClearsIt() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore())
        var n = 0
        val vm = BestSixViewModel(flowOf(stub), flowOf(CollectionState(owned)), store, newId = { "t${++n}" })
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        val opened = java.util.Collections.synchronizedList(mutableListOf<String>())
        vm.save { opened += it }
        withTimeout(5_000) { vm.savedId.first { it != null } }
        vm.save { opened += it }
        // The first save's callback can run after the second's: wait for both, not for the order.
        withTimeout(5_000) { while (opened.size < 2) delay(5) }
        assertEquals(listOf("t1", "t1"), opened.toList())
        assertEquals(1, store.teams.first().teams.size)
        vm.build()
        assertEquals(null, vm.savedId.value)
    }

    @Test fun buildPassesTheAnchor() = runBlocking {
        val profile = AnchorProfile("garchomp", null, emptyList(), emptyList(), listOf("Fake Out"))
        var asked: BestSixOptions? = null
        val recording = object : TeamBrain by stub {
            override fun anchorProfile(speciesId: String) = profile.takeIf { speciesId == "garchomp" }
            override fun bestSix(options: BestSixOptions, checkCancel: () -> Unit, onProgress: (Float) -> Unit): BestTeam {
                asked = options
                return stub.bestSix(options, checkCancel, onProgress)
            }
        }
        val vm = vm(recording)
        assertEquals(null, vm.anchor.value)
        vm.setAnchor("garchomp")
        assertEquals("garchomp", vm.anchor.value)
        assertEquals(profile, withTimeout(5_000) { vm.profile.first { it != null } })
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        assertEquals("garchomp", asked?.anchor)
        // Without… and Keep… keep building around it.
        vm.rebuildWithout(setOf("incineroar"))
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        assertEquals("garchomp", asked?.anchor)
    }

    @Test fun savedNameSaysBuiltAround() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore())
        val vm = BestSixViewModel(flowOf(stub), flowOf(CollectionState(owned)), store, newId = { "new" }, initialAnchor = "garchomp", nameOf = { displayName(data, it) })
        assertEquals("garchomp", vm.anchor.value)
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        vm.save { }
        val saved = withTimeout(5_000) { store.teams.first { it.teams.isNotEmpty() } }.teams.single()
        assertEquals("Built around Garchomp", saved.name)
    }

    @Test fun clearingTheAnchorGoesBackToBestSix() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore())
        val slow = Slow(stub).apply { release.countDown() }
        val vm = BestSixViewModel(flowOf(slow), flowOf(CollectionState(owned)), store, newId = { "new" }, initialAnchor = "garchomp", nameOf = { displayName(data, it) })
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        vm.setAnchor(null)
        assertEquals(null, vm.anchor.value)
        assertEquals(BestSixState.Idle, vm.state.value)
        assertEquals(null, vm.profile.value)
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        assertEquals(null, slow.options?.anchor)
        vm.save { }
        assertEquals(BEST_SIX_NAME, withTimeout(5_000) { store.teams.first { it.teams.isNotEmpty() } }.teams.single().name)
    }

    @Test fun aBrainErrorFailsWithoutCrashing() = runBlocking {
        val broken = object : TeamBrain by stub {
            override fun bestSix(options: BestSixOptions, checkCancel: () -> Unit, onProgress: (Float) -> Unit): BestTeam = error("engine bug")
        }
        val vm = vm(broken)
        vm.build()
        assertEquals(BestSixState.Failed, withTimeout(5_000) { vm.state.first { it == BestSixState.Failed } })
    }

    // Best 6 controls (spec 2026-12-25 idea 4): Leave out, Must have and "Skip the 10 most used".
    private val top12 = listOf("incineroar", "garchomp", "rillaboom", "amoonguss", "kingambit", "sneasler", "whimsicott", "dragonite", "gholdengo", "pelipper", "archaludon", "sinistcha")

    @Test fun buildPassesLeaveOutTopTenAndMustHave() = runBlocking {
        val slow = Slow(stub).apply { release.countDown() }
        val vm = BestSixViewModel(flowOf(slow), flowOf(CollectionState(owned)), TeamsStore(MemoryPrefsStore()), usageIds = flowOf(top12), initialAnchor = "garchomp")
        vm.toggleLeaveOut("tyranitar")
        vm.toggleLeaveOut("rillaboom")
        vm.toggleMustHave("amoonguss")
        vm.setSkipTop(true)
        assertEquals(listOf("tyranitar", "rillaboom"), vm.leaveOut.value)
        assertEquals(listOf("amoonguss"), vm.mustHave.value)
        assertEquals(true, vm.skipTop.value)
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        // exclude = leave out + top 10 - must have - anchor: the anchor and the must-have are never left out, 11th and 12th stay in.
        val expected = (setOf("tyranitar", "rillaboom") + top12.take(10)) - setOf("amoonguss", "garchomp")
        assertEquals(expected, slow.options?.exclude)
        assertEquals(setOf("amoonguss"), slow.options?.mustInclude)
        assertEquals("garchomp", slow.options?.anchor)
        // Switch off: only the leave-outs.
        vm.setSkipTop(false)
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        assertEquals(setOf("tyranitar", "rillaboom"), slow.options?.exclude)
    }

    @Test fun excludeNeverHoldsTheMegaAnchorsTeamSpecies() {
        val baseOf = { id: String -> if (id == "charizardmegay") "charizard" else id }
        assertEquals(setOf("incineroar"), bestSixExclude(listOf("incineroar"), true, listOf("charizard"), emptyList(), "charizardmegay", baseOf))
        assertEquals(emptySet<String>(), bestSixExclude(emptyList(), false, top12, emptyList(), null))
    }

    @Test fun mustHaveCapsAtFiveAndNeverTheAnchor() = runBlocking {
        val vm = BestSixViewModel(flowOf(stub), flowOf(CollectionState(owned)), TeamsStore(MemoryPrefsStore()), initialAnchor = "garchomp")
        vm.toggleMustHave("garchomp")
        assertEquals(emptyList<String>(), vm.mustHave.value)
        top12.filter { it != "garchomp" }.take(7).forEach(vm::toggleMustHave)
        assertEquals(MUST_HAVE_MAX, vm.mustHave.value.size)
        assertEquals(5, MUST_HAVE_MAX)
        assertEquals(listOf("incineroar", "rillaboom", "amoonguss", "kingambit", "sneasler"), vm.mustHave.value)
        // A tap on a chosen one takes it off again.
        vm.toggleMustHave("incineroar")
        assertEquals(listOf("rillaboom", "amoonguss", "kingambit", "sneasler"), vm.mustHave.value)
    }

    @Test fun leaveOutAndMustHaveNeverHoldTheSamePokemon() = runBlocking {
        val vm = vm(stub)
        vm.toggleLeaveOut("incineroar")
        vm.toggleMustHave("incineroar")
        assertEquals(emptyList<String>(), vm.leaveOut.value)
        assertEquals(listOf("incineroar"), vm.mustHave.value)
        vm.toggleLeaveOut("incineroar")
        assertEquals(listOf("incineroar"), vm.leaveOut.value)
        assertEquals(emptyList<String>(), vm.mustHave.value)
    }

    @Test fun aNewAnchorLeavesTheMustHaves() = runBlocking {
        val vm = vm(stub)
        vm.toggleMustHave("incineroar")
        vm.toggleLeaveOut("garchomp")
        vm.setAnchor("incineroar")
        assertEquals(emptyList<String>(), vm.mustHave.value)
        vm.setAnchor("garchomp")
        assertEquals(emptyList<String>(), vm.leaveOut.value)
    }

    @Test fun rebuildsAddToTheChoices() = runBlocking {
        val slow = Slow(stub).apply { release.countDown() }
        val vm = BestSixViewModel(flowOf(slow), flowOf(CollectionState(owned)), TeamsStore(MemoryPrefsStore()), usageIds = flowOf(top12))
        vm.toggleLeaveOut("tyranitar")
        vm.toggleMustHave("amoonguss")
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        vm.rebuildWithout(setOf("rillaboom"))
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        assertEquals(setOf("tyranitar", "rillaboom"), slow.options?.exclude)
        assertEquals(setOf("amoonguss"), slow.options?.mustInclude)
        // Keep… keeps the must-haves too.
        vm.rebuildKeeping(setOf("incineroar"))
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        assertEquals(setOf("incineroar", "amoonguss"), slow.options?.mustInclude)
        assertEquals(setOf("tyranitar", "rillaboom"), slow.options?.exclude)
    }

    @Test fun topUsageIdsMapsMegasToTheirTeamSpecies() {
        val format = MetaFixtures.format(
            MetaFixtures.mon("garchomp", 3, 0.2),
            MetaFixtures.mon("charizardmegay", 1, 0.4, base = "charizard"),
            MetaFixtures.mon("charizard", 2, 0.3),
            MetaFixtures.mon("kangaskhanmega", 4, 0.1), // no base field (live ranks): the lookup maps it
            MetaFixtures.mon("incineroar", 5, 0.1),
        )
        val baseOf = { id: String -> if (id == "kangaskhanmega") "kangaskhan" else id }
        assertEquals(listOf("charizard", "garchomp", "kangaskhan", "incineroar"), topUsageIds(format, baseOf))
        assertEquals(listOf("charizard", "garchomp"), topUsageIds(format, baseOf, n = 2))
        assertEquals(emptyList<String>(), topUsageIds(null, baseOf))
        // The real lookup: a Mega form's team species.
        assertEquals("charizard", teamSpeciesOf(data, "charizardmegay"))
        assertEquals("garchomp", teamSpeciesOf(data, "garchomp"))
    }
}
