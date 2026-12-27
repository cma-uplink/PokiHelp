package app.pokihelp.core.data.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.Fetcher
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileNotFoundException
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger

/**
 * Fixtures in src/test/resources/battledata/ are real API responses recorded 2026-12-21, trimmed to keep them small:
 * the Doubles rankings keep their first 30 entries, and each battle response keeps 4 rows per category.
 */
class BattleDataTest {
    @get:Rule val tmp = TemporaryFolder()
    private val data = RealData.data
    private val builtAt = Instant.parse("2026-12-22T01:21:37.862Z").toEpochMilli() // the rankings fixture's generatedAt
    private var clock = builtAt + HOUR_MS
    private val served = mutableMapOf<String, String?>()
    private val fetched = mutableListOf<String>()
    private lateinit var store: File

    private fun fixture(name: String) = javaClass.getResource("/battledata/$name")!!.readText()
    private val rankings = fixture("rankings-doubles.json")
    private val rankingsUrl = "$BATTLE_DATA_BASE/rankings?format=Doubles"
    private fun battleUrl(id: String, format: String = "Doubles") = "$BATTLE_DATA_BASE/battle/$format/$id"
    private val recording = Fetcher { url -> fetched += url; served[url] }
    private fun source(fetcher: Fetcher = recording) = BattleDataSource(fetcher, store, { clock }, { data })

    private val smogon = MetaFixtures.usageFile(doubles = format(mon("garchomp", 1, 0.3)))
    private fun repo(src: BattleDataSource = source()) = MetaRepository(
        bundled = { n -> if (n == "usage.json") GameJson.encodeToString(UsageFile.serializer(), smogon) else throw FileNotFoundException(n) },
        dir = tmp.root.resolve("meta"), fetcher = { null }, baseUrl = "https://example.test/data", now = { clock }, live = src,
    ).apply { load() }

    /** The rankings with the first [n] Showdown ids swapped for ids no game data has. */
    private fun withUnknown(n: Int): String {
        var i = 0
        return Regex("\"showdownId\": \"[a-z0-9]+\"").replace(rankings) { m -> if (i++ < n) "\"showdownId\": \"notamon$i\"" else m.value }
    }

    @Before fun setUp() { store = tmp.newFolder("battledata") }

    @Test fun rankingsMapToTheAppsUsageShape() {
        val f = mapRankings(rankings, data)!!
        assertEquals("Reg M-D", f.regulation)
        assertEquals("2026-12", f.month)
        assertEquals(30, f.pokemon.size)
        assertEquals((1..30).toList(), f.pokemon.map { it.rank })
        assertEquals(listOf("rillaboom", "sneasler", "heatran"), f.pokemon.take(3).map { it.id })
        assertTrue(f.pokemon.all { it.id in data.speciesById })
        assertEquals(emptyList<String>(), usageProblems(UsageFile(META_SCHEMA, 0, "", "live", "", "", doubles = f))) // every share within 0..1
        assertTrue(f.rankOnly) // no usage share per species: screens must not show usage 0.0 as 0%
        assertFalse(smogon.doubles!!.rankOnly)
    }

    @Test fun battleRowsMapToSets() = runTest {
        served[rankingsUrl] = rankings
        served[battleUrl("garchomp")] = fixture("battle-doubles-garchomp.json")
        val src = source()
        src.rankings(true)
        val chomp = src.details(true, "garchomp")!!
        assertEquals(11, chomp.rank)
        assertEquals(listOf("protect", "dragonclaw", "rockslide", "stompingtantrum"), chomp.moves.map { it.id })
        assertEquals("lifeorb", chomp.items.first().id)
        assertEquals(0.286, chomp.items.first().p, 1e-9)
        assertEquals(listOf("roughskin", "sandveil"), chomp.abilities.map { it.id })
        // The API lists natures apart from SP spreads, and teammates without a share: neither is made up, so both stay empty.
        assertEquals(emptyList<SpreadShare>(), chomp.spreads)
        assertEquals(0.0, chomp.otherSpreads, 0.0)
        assertEquals(emptyList<Share>(), chomp.teammates)
        // Teammates keep the API's rank order only (owner 2026-12-26: ranks, never made-up shares).
        assertEquals(listOf("rillaboom", "sneasler", "heatran", "whimsicott"), chomp.teammateRanks)
        assertEquals(1 - chomp.items.sumOf { it.p }, chomp.otherItems, 1e-9)
        assertEquals(emptyList<String>(), usageProblems(UsageFile(META_SCHEMA, 0, "", "live", "", "", doubles = format(chomp))))
    }

    @Test fun aSinglesAnswerIsNotTakenForDoubles() = runTest {
        served[rankingsUrl] = rankings
        served[battleUrl("garchomp")] = fixture("battle-singles-garchomp.json")
        val src = source()
        src.rankings(true)
        assertNull(src.details(true, "garchomp"))
        served[battleUrl("garchomp", "Singles")] = fixture("battle-singles-garchomp.json")
        served["$BATTLE_DATA_BASE/rankings?format=Singles"] = rankings.replace("\"format\": \"Doubles\"", "\"format\": \"Singles\"")
        clock += 2 * HOUR_MS // past the failure's back-off
        assertEquals(1, src.rankings(false)!!.pokemon.count { it.id == "garchomp" })
        assertEquals("earthquake", src.details(false, "garchomp")!!.moves.first().id)
    }

    @Test fun badResponseFallsBackToSmogon() = runTest {
        assertNull(mapRankings("{not json", data))
        assertNull(mapRankings("<!DOCTYPE html><html><head><title>Just a moment...</title></head><body></body></html>", data))
        assertNull(mapRankings(rankings.replace(Regex("\"rankings\": \\[.*]", RegexOption.DOT_MATCHES_ALL), "\"rankings\": []"), data))
        assertNull(mapRankings(withUnknown(7), data)) // 7 of 30 unknown: over 20%
        assertNull(mapRankings(rankings.replace("\"showdownId\"", "\"id\""), data)) // a renamed field
        served[rankingsUrl] = "<!DOCTYPE html><html><body>Checking your browser</body></html>"
        val r = repo()
        r.refreshLive(true)
        assertEquals(smogon.doubles, r.usageFor(true).first())
        assertFalse(r.shownUsage(true).first().live)
    }

    @Test fun setInferenceStaysOnSmogon() = runTest {
        served[rankingsUrl] = rankings
        val r = repo()
        r.refreshLive(true)
        assertTrue(r.shownUsage(true).first().live)
        assertEquals(smogon.doubles, r.usageFor(true).first()) // Set guesses need Smogon's sets and shares
    }

    @Test fun liveDataOlderThanAWeekIsRejected() = runTest {
        fun fresh(): BattleDataSource { store = tmp.newFolder(); return source() } // its own cache and back-off
        served[rankingsUrl] = rankings
        clock = builtAt + 8 * DAY_MS // fetched just now, but the site built it 8 days ago
        assertNull(fresh().rankings(true))
        clock = builtAt - 2 * DAY_MS // built "in the future"
        assertNull(fresh().rankings(true))
        clock = builtAt + HOUR_MS
        served[rankingsUrl] = rankings.replace(Regex("\"generatedAt\": \"[^\"]*\", "), "")
        assertNull(fresh().rankings(true)) // no build date at all
        served[rankingsUrl] = rankings
        val src = fresh()
        assertNotNull(src.rankings(true))
        clock = builtAt + 7 * DAY_MS + HOUR_MS // the cached answer aged past a week while the site kept serving it
        assertNull(src.rankings(true))
    }

    @Test fun unknownSpeciesAreSkipped() {
        val f = mapRankings(withUnknown(1), data)!!
        assertEquals(29, f.pokemon.size)
        assertEquals((1..29).toList(), f.pokemon.map { it.rank })
        assertEquals("sneasler", f.pokemon.first().id)
        assertTrue(f.pokemon.none { it.id.startsWith("notamon") })
    }

    @Test fun futureTimestampIsStale() = runTest {
        served[rankingsUrl] = rankings
        clock += HOUR_MS
        assertNotNull(source().rankings(true))
        clock -= HOUR_MS // the phone clock jumped back: the cache now looks written in the future
        served[rankingsUrl] = null
        assertNull(source().rankings(true))
        assertEquals(2, fetched.size) // the cache was not trusted, so it tried again
    }

    @Test fun offlineFirstLaunchUsesBundledFile() = runTest {
        val r = repo()
        r.refreshLive(true)
        assertEquals(smogon.doubles, r.usageFor(true).first())
        assertEquals(ShownUsage(smogon.doubles, live = false, updated = null), r.shownUsage(true).first())
        assertEquals(listOf(rankingsUrl), fetched)
    }

    @Test fun staleLiveDataFallsBack() = runTest {
        served[rankingsUrl] = rankings
        val r = repo()
        r.refreshLive(true)
        assertEquals(ShownUsage(mapRankings(rankings, data), live = true, updated = "2026-12-22"), r.shownUsage(true).first())
        served[rankingsUrl] = null
        clock += 2 * DAY_MS
        r.refreshLive(true)
        assertTrue(r.shownUsage(true).first().live) // under 7 days old: kept while the site is down
        clock += 6 * DAY_MS
        r.refreshLive(true)
        assertEquals(smogon.doubles, r.usageFor(true).first())
    }

    @Test fun everyForegroundRefreshesWithinTheDailyLimit() = runBlocking {
        served[rankingsUrl] = rankings
        val r = repo()
        val open = MutableStateFlow(false)
        val format = MutableStateFlow(true)
        val done = Channel<Boolean>(Channel.UNLIMITED)
        val watching = launch(Dispatchers.Unconfined) { refreshOnForeground(open, format) { d -> r.refreshLive(d); done.send(d) } }
        fun foreground() { open.value = false; open.value = true }
        foreground()
        assertTrue(withTimeout(5_000) { done.receive() })
        assertEquals(1, fetched.size)
        clock += 2 * HOUR_MS
        foreground() // a second foreground the same day: the 24h cache answers
        withTimeout(5_000) { done.receive() }
        assertEquals(1, fetched.size)
        clock += 23 * HOUR_MS
        foreground() // a day later: one new request
        withTimeout(5_000) { done.receive() }
        assertEquals(2, fetched.size)
        open.value = false
        format.value = false // no refresh while the app is in the background
        assertTrue(done.tryReceive().isFailure)
        watching.cancel()
    }

    @Test fun inMemoryLiveDataOlderThanAWeekShowsSmogon() = runTest {
        served[rankingsUrl] = rankings
        val r = repo()
        r.refreshLive(true)
        assertTrue(r.shownUsage(true).first().live)
        clock = builtAt + 7 * DAY_MS + HOUR_MS // the process lived on with no refresh since
        assertEquals(ShownUsage(smogon.doubles, live = false, updated = null), r.shownUsage(true).first())
        clock = builtAt - 2 * HOUR_MS // the phone clock went back: built "in the future"
        assertFalse(r.shownUsage(true).first().live)
    }

    @Test fun rankingsFetchedAtMostOncePerDay() = runTest {
        served[rankingsUrl] = rankings
        val src = source()
        src.rankings(true)
        clock += 23 * HOUR_MS
        assertNotNull(src.rankings(true))
        assertNotNull(source().rankings(true)) // a restart reads the cache too
        assertEquals(1, fetched.size)
        clock += 2 * HOUR_MS
        src.rankings(true)
        assertEquals(2, fetched.size)
    }

    @Test fun detailsCachedForADay() = runTest {
        served[rankingsUrl] = rankings
        served[battleUrl("garchomp")] = fixture("battle-doubles-garchomp.json")
        val src = source()
        src.rankings(true)
        src.details(true, "garchomp")
        clock += 23 * HOUR_MS
        assertNotNull(src.details(true, "garchomp"))
        assertEquals(1, fetched.count { it == battleUrl("garchomp") })
        clock += 2 * HOUR_MS
        src.details(true, "garchomp")
        assertEquals(2, fetched.count { it == battleUrl("garchomp") })
        assertNull(src.details(true, "pikachu")) // not on the ladder: never asked for
        assertNull(src.details(true, "../rankings-doubles"))
        assertEquals(0, fetched.count { "pikachu" in it || ".." in it })
    }

    // Real threads and real time: the cache reads hop to Dispatchers.IO, which virtual time would race past.
    @Test fun noMoreThanFourAtOnce() = runBlocking(Dispatchers.Default) {
        val active = AtomicInteger()
        val most = AtomicInteger()
        val battle = fixture("battle-doubles-garchomp.json")
        val counting = Fetcher { url ->
            if (url == rankingsUrl) return@Fetcher rankings
            most.accumulateAndGet(active.incrementAndGet()) { a, b -> maxOf(a, b) }
            delay(300)
            active.decrementAndGet()
            val id = url.substringAfterLast('/')
            battle.replace("\"showdownId\": \"garchomp\"", "\"showdownId\": \"$id\"")
        }
        val src = source(counting)
        val ids = src.rankings(true)!!.pokemon.take(10).map { it.id }
        val got = coroutineScope { ids.map { async { src.details(true, it) } }.awaitAll() }
        assertEquals(10, got.count { it != null })
        assertEquals(4, most.get())
    }

    // Real threads and real time, as in noMoreThanFourAtOnce.
    @Test fun backOffStopsQueuedRequests() = runBlocking(Dispatchers.Default) {
        val calls = AtomicInteger()
        val failing = Fetcher { url ->
            if (url == rankingsUrl) return@Fetcher rankings
            calls.incrementAndGet()
            delay(300)
            null
        }
        val src = source(failing)
        val ids = src.rankings(true)!!.pokemon.take(10).map { it.id }
        coroutineScope { ids.map { async { src.details(true, it) } }.awaitAll() }
        assertTrue("${calls.get()} requests", calls.get() <= 4) // the queued 6 see the failure and stay quiet
        val before = calls.get()
        clock += 11 * MINUTE_MS // one burst is one failure: a 10 min wait, not a doubled one
        src.details(true, ids.first())
        assertEquals(before + 1, calls.get())
    }

    @Test fun backsOffAfterFailure() = runTest {
        val src = source()
        assertNull(src.rankings(true))
        clock += 5 * MINUTE_MS
        served[rankingsUrl] = rankings
        assertNull(src.rankings(true))
        assertEquals(1, fetched.size) // inside the 10 min: no request
        served[rankingsUrl] = null
        clock += 6 * MINUTE_MS
        src.rankings(true)
        assertEquals(2, fetched.size)
        clock += 15 * MINUTE_MS // a second failure doubles the wait to 20 min
        src.rankings(true)
        assertEquals(2, fetched.size)
        assertNull(source().rankings(true)) // the wait survives a restart
        assertEquals(2, fetched.size)
        clock += 6 * MINUTE_MS
        served[rankingsUrl] = rankings
        assertNotNull(src.rankings(true))
        assertEquals(3, fetched.size)
    }

    @Test fun theWaitNeverPassesTwoHours() = runTest {
        val src = source()
        repeat(8) { clock += 3 * HOUR_MS; assertNull(src.rankings(true)) } // eight failures in a row
        val before = fetched.size
        clock += 2 * HOUR_MS + MINUTE_MS
        served[rankingsUrl] = rankings
        assertNotNull(src.rankings(true))
        assertEquals(before + 1, fetched.size)
    }

    @Test fun checkNowSkipsTheWait() = runTest {
        val src = source()
        assertNull(src.rankings(true))
        served[rankingsUrl] = rankings
        clock += MINUTE_MS
        assertNull(src.liveRankings(true)) // the automatic refresh waits
        assertNotNull(src.liveRankings(true, force = true)) // a tap on Check now asks again
    }

    @Test fun liveDetailsFillTheirSpecies() = runTest {
        served[rankingsUrl] = rankings
        served[battleUrl("garchomp")] = fixture("battle-doubles-garchomp.json")
        val r = repo()
        r.refreshLive(true)
        assertTrue(r.shownUsage(true).first().format!!.pokemon.single { it.id == "garchomp" }.moves.isEmpty())
        r.liveDetails(true, listOf("garchomp"))
        val chomp = r.shownUsage(true).first().format!!.pokemon.single { it.id == "garchomp" }
        assertEquals(11, chomp.rank)
        assertEquals("protect", chomp.moves.first().id)
        r.refreshLive(true)
        assertEquals("protect", r.shownUsage(true).first().format!!.pokemon.single { it.id == "garchomp" }.moves.first().id) // kept on a refresh
    }

    private companion object {
        const val MINUTE_MS = 60_000L
        const val HOUR_MS = 60 * MINUTE_MS
        const val DAY_MS = 24 * HOUR_MS
    }
}
