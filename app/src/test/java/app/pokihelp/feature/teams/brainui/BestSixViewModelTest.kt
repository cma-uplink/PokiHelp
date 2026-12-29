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
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.BestKind
import app.pokihelp.core.domain.brain.BestSixOptions
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BuildSource
import app.pokihelp.core.domain.brain.Candidate
import app.pokihelp.core.domain.brain.GapFill
import app.pokihelp.core.domain.brain.MemberPick
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Role
import app.pokihelp.core.domain.brain.Suggestion
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.feature.teams.slotWithSpecies
import app.pokihelp.core.domain.brain.StubTeamBrain
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.teams.validateTeam
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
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
    // Every view model made here: their work is cancelled before Main is reset, so none resumes on Main while it is set
    // ("Dispatchers.Main is used concurrently with setting it" failed tests at random once Best 6 got slower).
    private val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main) }
    @After fun tearDown() {
        scope.cancel()
        Thread.sleep(50)
        releaseMain()
    }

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

    private fun vm(brain: TeamBrain, store: TeamsStore = TeamsStore(MemoryPrefsStore())) = session(flowOf(brain), flowOf(CollectionState(owned)), store, newId = { "new" })

    private fun session(
        brains: Flow<TeamBrain>, collection: Flow<CollectionState>, store: TeamsStore, newId: () -> String = { "new" }, initialAnchor: String? = null,
        nameOf: (String) -> String = { it }, usageIds: Flow<List<String>> = flowOf(emptyList()),
    ) = BestSixSession(scope, brains, collection, store, newId = newId, initialAnchor = initialAnchor, nameOf = nameOf, usageIds = usageIds)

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
        // The setup shows what the rebuilds asked for: a kept Pokémon leaves Leave out again.
        assertEquals(emptyList<String>(), vm.leaveOut.value)
        assertEquals(setOf("incineroar", "garchomp"), vm.mustHave.value.toSet())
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
        val vm = session(flowOf(stub), flowOf(CollectionState(owned)), store, newId = { "t${++n}" })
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

    @Test fun playItAsIsRememberedPerAnchorAndRebuildsTheTeamOnScreen() = runBlocking {
        val asked = java.util.concurrent.CopyOnWriteArrayList<BestSixOptions>()
        val recording = object : TeamBrain by stub {
            override fun bestSix(options: BestSixOptions, checkCancel: () -> Unit, onProgress: (Float) -> Unit): BestTeam {
                asked += options
                return stub.bestSix(options, checkCancel, onProgress)
            }
        }
        val vm = vm(recording)
        vm.setRole(AnchorRole.SWEEP) // no anchor: nothing to play
        assertEquals(AnchorRole.AUTO, vm.role.value)
        vm.setAnchor("garchomp")
        vm.setRole(AnchorRole.SWEEP)
        assertEquals(AnchorRole.SWEEP, vm.role.value)
        assertEquals(BestSixState.Idle, vm.state.value) // nothing on screen yet, nothing to build again
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        assertEquals(AnchorRole.SWEEP, asked.last().anchorRole)
        vm.setRole(AnchorRole.LEAD)
        withTimeout(5_000) { while (asked.size < 2) delay(5); vm.state.first { it is BestSixState.Done } }
        assertEquals(AnchorRole.LEAD, asked.last().anchorRole)
        // Without… keeps the role; another anchor starts on Auto; coming back finds the choice again.
        vm.rebuildWithout(setOf("incineroar"))
        withTimeout(5_000) { while (asked.size < 3) delay(5); vm.state.first { it is BestSixState.Done } }
        assertEquals(AnchorRole.LEAD, asked.last().anchorRole)
        vm.setAnchor("incineroar")
        assertEquals(AnchorRole.AUTO, vm.role.value)
        vm.setAnchor("garchomp")
        assertEquals(AnchorRole.LEAD, vm.role.value)
    }

    @Test fun aRoleChangedWhileTheSearchRunsCancelsIt() = runBlocking {
        val slow = Slow(stub)
        val vm = vm(slow)
        vm.setAnchor("garchomp")
        vm.build()
        withTimeout(5_000) { vm.state.first { it == BestSixState.Running(0.5f) } }
        vm.setRole(AnchorRole.SUPPORT)
        withTimeout(5_000) { while (!slow.cancelled.get()) delay(5) }
        slow.release.countDown()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        assertEquals(AnchorRole.SUPPORT, slow.options?.anchorRole)
    }

    @Test fun theChooserShowsOneOfTheThreeAndSavesTheOneOnScreen() = runBlocking {
        val base = stub.bestSix(BestSixOptions())
        fun as_(k: BestKind, n: Double) = base.copy(kind = k, slots = base.slots.mapIndexed { i, s -> if (i == 5) s.copy(item = "leftovers$n") else s }, score = base.score.copy(total = n))
        val three = as_(BestKind.STRONGEST, 90.0).copy(alternatives = listOf(as_(BestKind.SAFEST, 88.0), as_(BestKind.DIFFERENT, 86.0)))
        var next = 0
        val store = TeamsStore(MemoryPrefsStore())
        val brain = object : TeamBrain by stub { override fun bestSix(options: BestSixOptions, checkCancel: () -> Unit, onProgress: (Float) -> Unit) = three }
        val vm = session(flowOf(brain), flowOf(CollectionState(owned)), store, newId = { "new${next++}" })
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        fun shown() = (vm.state.value as BestSixState.Done).team
        vm.save { }
        withTimeout(5_000) { vm.savedId.first { it == "new0" } }
        vm.showKind(BestKind.DIFFERENT)
        assertEquals(BestKind.DIFFERENT, shown().kind)
        assertEquals(listOf(BestKind.STRONGEST, BestKind.SAFEST), shown().alternatives.map { it.kind })
        assertEquals("Different is not saved yet", null, vm.savedId.value)
        vm.save { }
        withTimeout(5_000) { vm.savedId.first { it == "new1" } }
        assertEquals(three.alternatives[1].slots, store.teams.first().teams.first { it.id == "new1" }.slots)
        // Going back finds the first one saved, not to be saved twice.
        vm.showKind(BestKind.STRONGEST)
        assertEquals("new0", vm.savedId.value)
        assertEquals(90.0, shown().score.total, 0.0)
        vm.showKind(BestKind.STRONGEST) // the one on screen: nothing to do
        assertEquals("new0", vm.savedId.value)
    }

    @Test fun savedNameSaysBuiltAround() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore())
        val vm = session(flowOf(stub), flowOf(CollectionState(owned)), store, newId = { "new" }, initialAnchor = "garchomp", nameOf = { displayName(data, it) })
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
        val vm = session(flowOf(slow), flowOf(CollectionState(owned)), store, newId = { "new" }, initialAnchor = "garchomp", nameOf = { displayName(data, it) })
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
        val vm = session(flowOf(slow), flowOf(CollectionState(owned)), TeamsStore(MemoryPrefsStore()), usageIds = flowOf(top12), initialAnchor = "garchomp")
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
        val vm = session(flowOf(stub), flowOf(CollectionState(owned)), TeamsStore(MemoryPrefsStore()), initialAnchor = "garchomp")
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
        val vm = session(flowOf(slow), flowOf(CollectionState(owned)), TeamsStore(MemoryPrefsStore()), usageIds = flowOf(top12))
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

    // Other picks (spec 2026-12-25 idea 13): replacements per member, swapped in by a tap.
    private fun slot(id: String, item: String? = null) = slotWithSpecies(TeamSlot(item = item), data.speciesById.getValue(id))

    /** Garchomp, Incineroar, Sinistcha, Rillaboom, Mega Charizard Y (holding its stone) and Kingambit. */
    private val six = listOf(slot("garchomp", "lifeorb"), slot("incineroar", "sitrusberry"), slot("sinistcha"), slot("rillaboom"), slot("charizard", "charizarditey"), slot("kingambit"))
    private fun suggestion(s: TeamSlot, owned: Boolean) = Suggestion(Candidate(s, owned, if (owned) BuildSource.OWNED_BUILD else BuildSource.PROPOSED), 1.0, listOf(Reason("why:${s.speciesId}", "Why ${s.speciesId}")))

    /** Builds [six] every time; fillGaps offers a current member, a left-out one, a second Mega, owned and not-owned picks. */
    private inner class Fixed : TeamBrain by stub {
        var options: BestSixOptions? = null
        val asked = java.util.Collections.synchronizedList(mutableListOf<List<TeamSlot>>())
        override fun bestSix(options: BestSixOptions, checkCancel: () -> Unit, onProgress: (Float) -> Unit): BestTeam {
            this.options = options
            return BestTeam(six, stub.score(six), six.mapIndexed { i, s -> MemberPick(i, Candidate(s, true, BuildSource.OWNED_BUILD), listOf(Reason("m$i", "Member $i"))) }, 0, false, 10)
        }
        override fun fillGaps(slots: List<TeamSlot>, role: Role?, limit: Int, checkCancel: () -> Unit): GapFill {
            asked += slots
            val owned = listOf(slot("garchomp"), slot("tyranitar"), slot("gengar", "gengarite"), slot("whimsicott", "lifeorb"), slot("sneasler")).map { suggestion(it, true) }
            val notOwned = listOf(slot("dragonite"), slot("pelipper")).map { suggestion(it, false) }
            return GapFill(owned, notOwned, owned.size)
        }
    }

    private suspend fun picksFor(vm: BestSixSession, slot: Int): List<OtherPick> =
        (withTimeout(5_000) { vm.alternatives(slot).first { it !is Load.Loading } } as Load.Ready).value

    @Test fun otherPicksLeaveOutTheSixLeftOutSpeciesAndASecondMega() = runBlocking {
        val brain = Fixed()
        val vm = session(flowOf(brain), flowOf(CollectionState(owned)), TeamsStore(MemoryPrefsStore()))
        vm.toggleLeaveOut("tyranitar")
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        val picks = picksFor(vm, 1)
        val ids = picks.map { it.speciesId }
        // Garchomp is in the team, Tyranitar is left out, Gengar's stone would be a second Mega next to Charizard.
        assertTrue(ids.toString(), setOf("whimsicott", "sneasler", "dragonite", "pelipper").containsAll(ids))
        assertEquals(OTHER_PICKS_MAX, picks.size)
        // Only my Pokémon: owned picks first.
        assertEquals(listOf(true, true, false), picks.map { it.candidate.owned })
        // The engine judged the slot emptied: what the other five need.
        assertEquals(null, brain.asked.last()[1].speciesId)
        // Item Clause: Garchomp holds Life Orb, so Whimsicott never brings a second one.
        assertTrue(picks.first { it.speciesId == "whimsicott" }.candidate.slot.item != "lifeorb")
        // The Mega's own slot can take another Mega.
        assertTrue("gengar" in picksFor(vm, 4).map { it.speciesId })
        // The change is the whole team's score with the pick in, not a rounded one.
        val sneasler = picks.first { it.speciesId == "sneasler" }
        assertEquals(brain.score(six.mapIndexed { i, s -> if (i == 1) sneasler.candidate.slot else s }).total - brain.score(six).total, sneasler.change, 1e-9)
    }

    @Test fun swapInNeverTouchesTheAnchorAndRecomputesTheTeam() = runBlocking {
        val brain = Fixed()
        val vm = session(flowOf(brain), flowOf(CollectionState(owned)), TeamsStore(MemoryPrefsStore()), initialAnchor = "garchomp")
        listOf("tyranitar", "pelipper").forEach(vm::toggleLeaveOut) // three picks left, so the not-owned Dragonite is one
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        // The anchor has no other picks, and a swap on its slot does nothing.
        assertEquals(Load.Ready(emptyList<OtherPick>()), vm.alternatives(0).value)
        val pick = picksFor(vm, 1).first { it.speciesId == "dragonite" }
        vm.swapIn(0, pick)
        delay(50)
        assertEquals(emptySet<Int>(), vm.swapped.value)
        vm.swapIn(1, pick)
        withTimeout(5_000) { vm.swapped.first { 1 in it } }
        val team = (vm.state.value as BestSixState.Done).team
        assertEquals("garchomp", team.slots[0].speciesId)
        assertEquals("dragonite", team.slots[1].speciesId)
        assertEquals(brain.score(team.slots), team.score)
        assertEquals(1, team.notOwnedCount)
        assertEquals("dragonite", team.members.first { it.slotIndex == 1 }.candidate.speciesId)
        // The swapped-in member is out of every list now, and the one it replaced may come back.
        assertTrue("dragonite" !in picksFor(vm, 2).map { it.speciesId })
    }

    @Test fun saveSavesTheSwappedTeam() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore())
        var n = 0
        val vm = session(flowOf(Fixed()), flowOf(CollectionState(owned)), store, newId = { "t${++n}" })
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        vm.save { }
        withTimeout(5_000) { vm.savedId.first { it != null } }
        vm.swapIn(2, picksFor(vm, 2).first { it.speciesId == "sneasler" })
        withTimeout(5_000) { vm.swapped.first { 2 in it } }
        // An edited six is a new team: Save saves it, never opens the first one.
        assertEquals(null, vm.savedId.value)
        vm.save { }
        withTimeout(5_000) { vm.savedId.first { it == "t2" } }
        val saved = store.teams.first().teams.first { it.id == "t2" }
        assertEquals("sneasler", saved.slots[2].speciesId)
        assertEquals((vm.state.value as BestSixState.Done).team.slots, saved.slots)
    }

    @Test fun aSwapWhileTheTeamIsWrittenIsNotSaved() = runBlocking {
        val go = kotlinx.coroutines.CompletableDeferred<Unit>()
        val real = MemoryPrefsStore()
        val held = object : androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences> by real {
            override suspend fun updateData(transform: suspend (t: androidx.datastore.preferences.core.Preferences) -> androidx.datastore.preferences.core.Preferences) = run { go.await(); real.updateData(transform) }
        }
        val vm = session(flowOf(Fixed()), flowOf(CollectionState(owned)), TeamsStore(held), newId = { "new" })
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        var written: String? = null
        vm.save { written = it }
        vm.swapIn(2, picksFor(vm, 2).first { it.speciesId == "sneasler" })
        withTimeout(5_000) { vm.swapped.first { 2 in it } }
        go.complete(Unit)
        withTimeout(5_000) { while (written == null) delay(5) }
        assertEquals("the edited six is not the saved one", null, vm.savedId.value)
        vm.undoSwap(vm.undo.value!!)
        assertEquals("the one that was saved is", "new", vm.savedId.value)
    }

    @Test fun aSwapCanBeTakenBack() = runBlocking {
        val vm = session(flowOf(Fixed()), flowOf(CollectionState(owned)), TeamsStore(MemoryPrefsStore()))
        vm.build()
        val built = withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        vm.save { }
        val id = withTimeout(5_000) { vm.savedId.first { it != null } }
        val into = picksFor(vm, 2).first { it.speciesId == "sneasler" }.candidate.slot
        val before = (built as BestSixState.Done).team
        val slots = before.slots.mapIndexed { i, s -> if (i == 2) into else s }
        vm.useAnyway(app.pokihelp.core.domain.brain.WhyNot(slots, 2, before.score.total, before.score.total - 1, emptyList(), emptyList(), null))
        val undo = withTimeout(5_000) { vm.undo.first { it != null } }!!
        assertEquals("sneasler", undo.into)
        assertEquals(slots, (vm.state.value as BestSixState.Done).team.slots)
        vm.undoSwap(undo)
        assertEquals(built, vm.state.value)
        assertEquals("the saved team is on screen again", id, vm.savedId.value)
        assertEquals(emptySet<Int>(), vm.swapped.value)
        assertEquals(null, vm.undo.value)
        vm.undoSwap(undo) // too late: nothing happens
        assertEquals(built, vm.state.value)
    }

    @Test fun buildAgainClearsTheSwaps() = runBlocking {
        val brain = Fixed()
        val vm = session(flowOf(brain), flowOf(CollectionState(owned)), TeamsStore(MemoryPrefsStore()))
        vm.build()
        withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
        vm.swapIn(3, picksFor(vm, 3).first { it.speciesId == "sneasler" })
        withTimeout(5_000) { vm.swapped.first { 3 in it } }
        vm.build()
        assertEquals(emptySet<Int>(), vm.swapped.value)
        val team = (withTimeout(5_000) { vm.state.first { it is BestSixState.Done } } as BestSixState.Done).team
        assertEquals("rillaboom", team.slots[3].speciesId)
        // A new anchor clears them too.
        vm.swapIn(3, picksFor(vm, 3).first { it.speciesId == "sneasler" })
        withTimeout(5_000) { vm.swapped.first { 3 in it } }
        vm.setAnchor("garchomp")
        assertEquals(emptySet<Int>(), vm.swapped.value)
    }

    @Test fun otherPicksOnTheRealEngineKeepTheClauses() {
        val brain = app.pokihelp.core.domain.brain.BrainFixtures.brain()
        val best = brain.bestSix(BestSixOptions(ownedOnly = false, anchor = "charizardmegay"))
        val stones = data.species.mapNotNullTo(HashSet()) { it.megaItem }
        for (i in listOf(1, 4)) {
            val picks = otherPicks(brain, best, i, exclude = setOf("incineroar"), ownedOnly = false)
            assertTrue("slot $i has picks", picks.isNotEmpty())
            assertTrue(picks.size <= OTHER_PICKS_MAX)
            for (p in picks) {
                val slots = best.slots.mapIndexed { j, s -> if (j == i) p.candidate.slot else s }
                val nums = slots.map { data.speciesById.getValue(it.speciesId!!).num }
                assertEquals(p.speciesId, nums.distinct(), nums)
                val items = slots.mapNotNull { it.item }
                assertEquals(p.speciesId, items.distinct(), items)
                assertEquals(p.speciesId, 1, slots.count { it.item in stones }) // the anchor's stone, no second Mega
                assertTrue(p.speciesId != "incineroar")
            }
            assertEquals(picks.sortedByDescending { it.change + it.rank }, picks) // the change moved by the pick's fit with the team
        }
    }

    @Test fun aSecondTeamGetsANumberInItsName() = runBlocking {
        val store = TeamsStore(MemoryPrefsStore())
        var n = 0
        val vm = session(flowOf(stub), flowOf(CollectionState(owned)), store, newId = { "t${++n}" })
        repeat(2) { i ->
            vm.build()
            withTimeout(5_000) { vm.state.first { it is BestSixState.Done } }
            vm.save()
            withTimeout(5_000) { vm.savedId.first { it == "t${i + 1}" } }
        }
        assertEquals(setOf("Best 6", "Best 6 (2)"), store.teams.first().teams.mapTo(HashSet()) { it.name })
        assertEquals("Best 6 (2)", vm.savedName("t2"))
        assertTrue("the result stays after saving", vm.state.value is BestSixState.Done)
    }

    @Test fun freeNameSkipsTheTakenOnes() {
        assertEquals("Best 6", freeTeamName("Best 6", listOf("Rain")))
        assertEquals("Best 6 (3)", freeTeamName("Best 6", listOf("Best 6", "Best 6 (2)", "Best 6 (4)")))
    }

    @Test fun theChoicesComeBackWithoutWhatTheDataNoLongerKnows() = runBlocking {
        val first = vm(stub).apply { toggleMustHave("incineroar"); toggleLeaveOut("garchomp"); setSkipTop(true); setOwnedOnly(false) }
        val kept = first.choices.first().copy(leaveOut = listOf("garchomp", "gonemon"))
        val again = BestSixSession(scope, flowOf(stub), flowOf(CollectionState(owned)), TeamsStore(MemoryPrefsStore()), known = { it in data.speciesById })
        again.restore(kept)
        assertEquals(listOf("incineroar"), again.mustHave.value)
        assertEquals(listOf("garchomp"), again.leaveOut.value)
        assertEquals(true, again.skipTop.value)
        assertEquals(false, again.ownedOnly.value)
        assertEquals(BestSixState.Idle, again.state.value)
    }
}
