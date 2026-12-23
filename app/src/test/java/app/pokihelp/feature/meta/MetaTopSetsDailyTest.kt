package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.Fetcher
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.meta.BattleDataSource
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaRepository
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.TOP_THREATS
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.releaseMain
import java.io.File
import java.io.FileNotFoundException
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Q89: the Usage tab asks for the live top 20's sets when opened, and the repository's cache keeps that to 20 requests a day. */
@OptIn(ExperimentalCoroutinesApi::class)
class MetaTopSetsDailyTest {
    @get:Rule val tmp = TemporaryFolder()
    private val data = RealData.data
    private val builtAt = Instant.parse("2026-12-22T01:21:37.862Z").toEpochMilli()
    private var clock = builtAt + 3_600_000L

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = releaseMain()

    private fun fixture(name: String) = javaClass.getResource("/battledata/$name")!!.readText()
    private val garchomp = fixture("battle-doubles-garchomp.json")

    /** 60 ladder ids the data knows, Garchomp first: the recorded rankings keep only 30. */
    private val ladder: List<String> = (listOf("garchomp") + data.species.filter { !it.isMega && it.id != "garchomp" && Regex("[a-z0-9]+").matches(it.id) }.map { it.id }).take(60)
    private val rankings = """{"generatedAt": "2026-12-22T01:21:37.862Z", "format": "Doubles", "rankings": [""" +
        ladder.mapIndexed { i, id -> """{"position": ${i + 1}, "showdownId": "$id"}""" }.joinToString(", ") + "]}"

    private val fetched = CopyOnWriteArrayList<String>()
    private var online = true
    /** Garchomp's recorded sets answer for every species, under that species' id. */
    private val fetcher = Fetcher { url ->
        fetched += url
        val id = url.substringAfterLast('/')
        when {
            !online -> null
            url.endsWith("/rankings?format=Doubles") -> rankings
            "/battle/Doubles/" in url -> garchomp.replace("\"showdownId\": \"garchomp\"", "\"showdownId\": \"$id\"")
            else -> null
        }
    }
    private fun battleRequests() = fetched.count { "/battle/" in it }

    private val smogonFormat = format(
        mon("incineroar", 1, 0.40, items = listOf(Share("sitrusberry", 0.5)), moves = listOf(Share("fakeout", 0.9))),
        mon("garchomp", 2, 0.30, items = listOf(Share("lifeorb", 0.2)), moves = listOf(Share("earthquake", 0.9))),
    ).copy(month = "2026-11")
    private val smogon = MetaFixtures.usageFile(doubles = smogonFormat)

    private fun repo(store: File = tmp.root.resolve("battledata")) = MetaRepository(
        bundled = { n -> if (n == "usage.json") GameJson.encodeToString(UsageFile.serializer(), smogon) else throw FileNotFoundException(n) },
        dir = tmp.root.resolve("meta"), fetcher = { null }, baseUrl = "https://example.test/data", now = { clock },
        live = BattleDataSource(fetcher, store, { clock }, { data }), snapshots = null,
    ).apply { load() }

    @Test fun usageTabAsksForTheTop20OncePerDay() = runBlocking {
        val r = repo(); r.refreshLive(true)
        repeat(3) { coroutineScope { loadWhenRanked(r, this, data, true, TOP_THREATS) } } // the tab opened three times
        assertEquals(20, battleRequests())
        val again = repo(); again.refreshLive(true) // a restart the same day: the disk cache answers
        coroutineScope { loadWhenRanked(again, this, data, true, TOP_THREATS) }
        assertEquals(20, battleRequests())
        clock += 24 * 3_600_000L + 1 // next day, still inside the 7-day window
        val tomorrow = repo(); tomorrow.refreshLive(true)
        coroutineScope { loadWhenRanked(tomorrow, this, data, true, TOP_THREATS) }
        assertEquals(40, battleRequests())
    }
}
