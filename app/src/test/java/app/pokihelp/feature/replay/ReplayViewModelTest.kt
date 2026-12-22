package app.pokihelp.feature.replay

import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.pro.MAX_MATCHES
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.MatchSource
import app.pokihelp.core.domain.pro.ProFixtures
import app.pokihelp.feature.teams.PasteFetch
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import app.pokihelp.releaseMain
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class ReplayViewModelTest {
    private val json = File("src/test/resources/replay/synthetic_doubles.json").readText()
    private val link = "https://replay.pokemonshowdown.com/gen9championsvgc2026regmd-1000000001"
    private val dispatcher = UnconfinedTestDispatcher()
    private val fetched = mutableListOf<String>()
    private var log = listOf<MatchRecord>()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = releaseMain()

    private fun vm(reply: PasteFetch = PasteFetch.Text(json), name: String = "alice", saves: Boolean = true, unreadable: Int = 0) = ReplayViewModel(
        RealData.data, { fetched += it; reply }, { _ -> app.pokihelp.core.data.meta.BestUsage(ProFixtures.usage, "Smogon") }, { name },
        { change -> if (saves) { log = change(log); true } else false }, { "new-id" }, dispatcher, { unreadable },
    )

    @Test fun aTextWithoutAReplayLinkIsRefusedWithoutFetching() {
        val v = vm()
        v.read("https://evil.example/gen9ou-1")
        assertEquals(ReplayState.Problem(NOT_A_LINK), v.state.value)
        assertTrue(fetched.isEmpty())
    }

    @Test fun fetchProblemsMapToTheSpecMessages() {
        val nf = vm(PasteFetch.NotFound); nf.read(link)
        assertEquals(ReplayState.Problem(NOT_FOUND), nf.state.value)
        val off = vm(PasteFetch.Failed); off.read(link)
        assertEquals(ReplayState.Problem(NO_NETWORK, retry = true), off.state.value)
        off.retry()
        assertEquals(listOf("gen9championsvgc2026regmd-1000000001", "gen9championsvgc2026regmd-1000000001"), fetched.takeLast(2))
        val other = vm(PasteFetch.Text(json)); other.read("replay.pokemonshowdown.com/gen9ou-5") // a JSON for another id
        assertEquals(ReplayState.Problem(NOT_FOUND), other.state.value)
        val junk = vm(PasteFetch.Text("<html>")); junk.read(link)
        assertEquals(ReplayState.Problem(NOT_FOUND), junk.state.value)
    }

    @Test fun aPrivateReplayLinkReadsTheJsonThatCarriesTheBareId() {
        // Showdown keeps the password apart from the id: the JSON for "<id>-<password>pw" says "id": "<id>".
        val v = vm()
        v.read("$link-abc123pw")
        assertEquals("gen9championsvgc2026regmd-1000000001-abc123pw", fetched.last()) // the password goes into the fetch
        assertEquals("gen9championsvgc2026regmd-1000000001", (v.state.value as ReplayState.Ready).review.id)
        val other = vm(); other.read("replay.pokemonshowdown.com/gen9ou-5-abc123pw") // a JSON for another id
        assertEquals(ReplayState.Problem(NOT_FOUND), other.state.value)
    }

    @Test fun theShowdownNamePicksTheSideAndSetsFollowIt() {
        val v = vm(name = " ALICE ")
        v.read(link)
        val s = v.state.value as ReplayState.Ready
        assertEquals(0, s.review.mySide)
        assertEquals(6, s.sets.size)
        v.pickSide(null)
        assertTrue((v.state.value as ReplayState.Ready).sets.isEmpty())
        val unknown = vm(name = "carol"); unknown.read(link)
        assertEquals(null, (unknown.state.value as ReplayState.Ready).review.mySide)
    }

    @Test fun savingGoesThroughTheStoreOnceAndOpensTheEntry() = runBlocking {
        val v = vm()
        v.read(link)
        val messages = mutableListOf<ReplayMessage>()
        val job = kotlinx.coroutines.CoroutineScope(dispatcher).launchCollect(v, messages)
        v.saveToLog()
        assertEquals(1, log.size)
        assertEquals(MatchSource.REPLAY, log[0].source)
        assertEquals(ReplayMessage("Saved to your match log.", "new-id", openNow = true), messages.last())
        v.saveToLog() // the same replay again: open the logged one, add nothing
        assertEquals(1, log.size)
        assertEquals(ReplayMessage("Already in your match log.", "new-id"), messages.last())
        val failing = vm(saves = false).also { it.read(link) }
        log = emptyList()
        val failed = mutableListOf<ReplayMessage>()
        val job2 = kotlinx.coroutines.CoroutineScope(dispatcher).launchCollect(failing, failed)
        failing.saveToLog()
        assertEquals("Couldn't save to the match log.", failed.last().text)
        job.cancel(); job2.cancel()
    }

    @Test fun theSavedMessageWaitsForTheScreenThatComesBackAfterARotation() = runBlocking {
        val v = vm()
        v.read(link)
        v.saveToLog() // nobody collects: the screen is being rebuilt
        assertEquals(ReplayMessage("Saved to your match log.", "new-id", openNow = true), withTimeout(5_000) { v.messages.first() })
    }

    @Test fun anOlderReadStillLoadingNeverOverwritesANewerOne() {
        val replies = ArrayDeque(listOf(CompletableDeferred<PasteFetch>(), CompletableDeferred()))
        val gates = replies.toList()
        val v = ReplayViewModel(RealData.data, { replies.removeFirst().await() }, { _ -> app.pokihelp.core.data.meta.BestUsage(ProFixtures.usage, "Smogon") }, { "alice" }, { true }, { "new-id" }, dispatcher)
        v.read("replay.pokemonshowdown.com/gen9ou-5")
        v.read(link)
        gates[1].complete(PasteFetch.Text(json))
        gates[0].complete(PasteFetch.NotFound)
        assertTrue(v.state.value is ReplayState.Ready)
        // A text without a link stops the read still loading, so its replay doesn't show up over the message.
        val gate = CompletableDeferred<PasteFetch>()
        val w = ReplayViewModel(RealData.data, { gate.await() }, { _ -> app.pokihelp.core.data.meta.BestUsage(ProFixtures.usage, "Smogon") }, { "alice" }, { true }, { "new-id" }, dispatcher)
        w.read(link)
        assertEquals(ReplayState.Loading, w.state.value)
        w.read("no link here")
        gate.complete(PasteFetch.Text(json))
        assertEquals(ReplayState.Problem(NOT_A_LINK), w.state.value)
    }

    @Test fun aFullLogRefusesTheReplayInsteadOfDroppingTheOldestMatch() = runBlocking {
        log = List(MAX_MATCHES) { MatchRecord("m$it", it.toLong(), BattleFormat.DOUBLES, MatchResult.WIN) }
        val before = log
        val v = vm()
        v.read(link)
        val messages = mutableListOf<ReplayMessage>()
        val job = kotlinx.coroutines.CoroutineScope(dispatcher).launchCollect(v, messages)
        v.saveToLog()
        assertEquals(before, log)
        assertEquals("Your match log is full. Delete a match first, then save this one.", messages.last().text)
        job.cancel()
    }

    @Test fun unreadableMatchesCountTowardTheFullLog() = runBlocking {
        log = List(MAX_MATCHES - 1) { MatchRecord("m$it", it.toLong(), BattleFormat.DOUBLES, MatchResult.WIN) }
        val v = vm(unreadable = 1)
        v.read(link)
        v.saveToLog()
        assertEquals(MAX_MATCHES - 1, log.size)
        assertTrue(log.none { it.id == "new-id" })
    }

    @Test fun aReplayLoggedMeanwhileByAnotherScreenIsNotAddedTwice() = runBlocking {
        val v = vm()
        v.read(link)
        val messages = mutableListOf<ReplayMessage>()
        val job = kotlinx.coroutines.CoroutineScope(dispatcher).launchCollect(v, messages)
        val other = vm().also { it.read(link) }
        other.saveToLog()
        log = log.map { it.copy(id = "from-the-other-screen") }
        v.saveToLog()
        assertEquals(1, log.size)
        assertEquals(ReplayMessage("Already in your match log.", "from-the-other-screen"), messages.last())
        job.cancel()
    }

    @Test fun aMegaEvolvedPokemonAsksForItsBaseFormsSets() {
        // The guesses read the base form (charizard): its live sets must be asked for, not only the Mega's.
        val asked = mutableListOf<String>()
        val v = ReplayViewModel(
            RealData.data, { PasteFetch.Text(json) }, { _ -> app.pokihelp.core.data.meta.BestUsage(ProFixtures.usage, "Smogon") }, { "alice" }, { true }, { "new-id" }, dispatcher,
            loadSets = { _, ids -> asked += ids },
        )
        v.read(link)
        assertTrue(asked.toString(), "charizard" in asked)
        assertTrue(asked.toString(), "charizardmegay" in asked)
        assertEquals(asked.distinct(), asked)
    }

    @Test fun theReviewShowsAtOnceAndRefinesWhenLiveSetsArrive() {
        val smogon = app.pokihelp.core.data.meta.BestUsage(ProFixtures.usage, "Smogon")
        val live = app.pokihelp.core.data.meta.BestUsage(ProFixtures.usage, app.pokihelp.core.data.meta.BATTLE_DATA_NAME, "2026-12-22", app.pokihelp.core.data.meta.BATTLE_DATA_SITE)
        var current = smogon
        val gate = CompletableDeferred<Unit>()
        val v = ReplayViewModel(RealData.data, { PasteFetch.Text(json) }, { _ -> current }, { "alice" }, { true }, { "new-id" }, dispatcher, loadSets = { _, _ -> gate.await() })
        v.read(link)
        val first = v.state.value as ReplayState.Ready // no wait for the battle-data requests
        assertEquals(smogon, first.usage)
        assertEquals(6, first.sets.size)
        current = live
        gate.complete(Unit)
        val refined = v.state.value as ReplayState.Ready
        assertEquals(live, refined.usage)
        assertEquals(0, refined.review.mySide)
        assertEquals(6, refined.sets.size)
    }

    /** Re-review N2: live sets landing while a side pick is still being worked out keep the pick, not the side shown before it. */
    @Test fun theRefineKeepsASidePickStillInProgress() {
        val work = kotlinx.coroutines.test.StandardTestDispatcher(dispatcher.scheduler)
        val smogon = app.pokihelp.core.data.meta.BestUsage(ProFixtures.usage, "Smogon")
        val live = app.pokihelp.core.data.meta.BestUsage(ProFixtures.usage, app.pokihelp.core.data.meta.BATTLE_DATA_NAME, "2026-12-22", app.pokihelp.core.data.meta.BATTLE_DATA_SITE)
        var current = smogon
        val gate = CompletableDeferred<Unit>()
        val v = ReplayViewModel(RealData.data, { PasteFetch.Text(json) }, { _ -> current }, { "alice" }, { true }, { "new-id" }, work, loadSets = { _, _ -> gate.await() })
        v.read(link)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(0, (v.state.value as ReplayState.Ready).review.mySide)
        current = live
        gate.complete(Unit) // the sets land: the refine's read of the usage waits its turn on the work dispatcher
        v.pickSide(1) // picked meanwhile: still being worked out, so state shows side 0 when the refine looks
        dispatcher.scheduler.advanceUntilIdle()
        val s = v.state.value as ReplayState.Ready
        assertEquals(1, s.review.mySide)
        assertEquals(live, s.usage)
        v.pickSide(0)
        v.linkTeam(null) // a link right after a pick keeps that pick
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(0, (v.state.value as ReplayState.Ready).review.mySide)
    }

    @Test fun aFailedSetLoadKeepsTheReview() {
        val v = ReplayViewModel(
            RealData.data, { PasteFetch.Text(json) }, { _ -> app.pokihelp.core.data.meta.BestUsage(ProFixtures.usage, "Smogon") }, { "alice" }, { true }, { "new-id" }, dispatcher,
            loadSets = { _, _ -> throw java.io.IOException("offline") },
        )
        v.read(link)
        assertEquals("Smogon", (v.state.value as ReplayState.Ready).usage?.label)
    }

    @Test fun placeholdersAreNeverPickedAndSymbolNamesMatchExactly() {
        assertEquals(null, sideOf("Side 1", listOf("Side 1", "Side 2")))
        assertEquals(null, sideOf("", listOf("Alice", "Bob")))
        assertEquals(1, sideOf("~~", listOf("Alice", "~~")))
        assertEquals(null, sideOf("!!", listOf("??", "~~"))) // both have an empty toID
        assertEquals(1, sideOf("a-b", listOf("ab", "A-B"))) // the exact name beats the same toID
        assertEquals(0, sideOf("al ice", listOf("Alice", "Bob")))
    }

    @Test fun onlyTheReplaysOwnLinkGoesIntoTheRoute() {
        assertEquals(link, replayLinkFor("Look at this game! $link?p2 " + "blah ".repeat(50_000)))
        assertEquals(null, replayLinkFor("no link here"))
    }

    @Test fun rowKeysAreUniqueEvenForIdenticalPokemon() {
        val o = kotlinx.serialization.json.Json.parseToJsonElement(json) as kotlinx.serialization.json.JsonObject
        val log = "|poke|p1|Garchomp|\n|poke|p2|Foo|\n|poke|p2|Foo|\n|poke|p2|Kingambit|\n|poke|p2|Kingambit|\n|start\n|turn|1\n|win|Alice"
        val twins = kotlinx.serialization.json.JsonObject(o + ("log" to kotlinx.serialization.json.JsonPrimitive(log))).toString()
        for (text in listOf(json, twins)) {
            val v = vm(PasteFetch.Text(text)); v.read(link)
            val s = v.state.value as ReplayState.Ready
            for (tab in 0..3) replayRows(s, tab).map { it.key }.let { assertEquals(it.size, it.toSet().size) }
            if (text == twins) assertEquals(4, replayRows(s, 2).size)
        }
        assertEquals("Side 2 · Bob", sideChipLabel(1, "Bob"))
        assertEquals("Side 1", sideChipLabel(0, "Side 1"))
    }

    private fun kotlinx.coroutines.CoroutineScope.launchCollect(v: ReplayViewModel, into: MutableList<ReplayMessage>) =
        launch { v.messages.collect { into += it } }

    @Test fun fetchKeepsToTheCapAndMapsStatuses() = runBlocking {
        fun client(code: Int, body: String, location: String? = null) = OkHttpClient.Builder().addInterceptor { chain ->
            assertEquals("https://replay.pokemonshowdown.com/gen9ou-1.json", chain.request().url.toString())
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("t")
                .apply { location?.let { header("Location", it) } }.body(body.toResponseBody()).build()
        }.build()
        assertEquals(PasteFetch.Text("{}"), fetchReplay(client(200, "{}"), "gen9ou-1"))
        assertEquals(PasteFetch.NotFound, fetchReplay(client(404, ""), "gen9ou-1"))
        assertEquals(PasteFetch.Failed, fetchReplay(client(500, ""), "gen9ou-1"))
        assertEquals(PasteFetch.Failed, fetchReplay(client(302, "", "https://evil.example/"), "gen9ou-1")) // never followed
        assertEquals(PasteFetch.Failed, fetchReplay(client(200, "x".repeat(2_000_001)), "gen9ou-1"))
    }
}
