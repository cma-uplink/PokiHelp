package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.Fetcher
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.meta.BATTLE_DATA_BASE
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.BattleDataSource
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaRepository
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.feature.dex.DetailMeta
import app.pokihelp.feature.dex.DetailTab
import app.pokihelp.feature.dex.DetailViewModel
import app.pokihelp.feature.home.metaNow
import app.pokihelp.releaseMain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileNotFoundException
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList

/** Task 2b: the meta screens show live ladder ranks, never a fake 0%, while the maths stays on the Smogon file. */
@OptIn(ExperimentalCoroutinesApi::class)
class LiveUsageScreensTest {
    @get:Rule val tmp = TemporaryFolder()
    private val data = RealData.data

    private val smogon = MetaFixtures.usageFile(
        doubles = format(mon("garchomp", 1, 0.30, 0.28), mon("incineroar", 2, 0.25, 0.35), mon("pelipper", 3, 0.20, null)),
    )
    private val live = ShownUsage(format(mon("rillaboom", 1, 0.0, null), mon("sneasler", 2, 0.0, null), mon("heatran", 3, 0.0, null), mon("garchomp", 4, 0.0, null)).copy(rankOnly = true), live = true, updated = "2026-12-22")

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = releaseMain()

    @Test fun rankOnlyHidesPercent() {
        val m = mon("garchomp", 3, 0.123)
        assertEquals("#3", usageValueText(m, rankOnly = true))
        assertFalse('%' in usageValueText(m, rankOnly = true))
        assertEquals("12.3%", usageValueText(m, rankOnly = false))
        val row = usageRows(live.format!!, data).first()
        assertTrue(row.rankOnly)
        assertEquals("Rank 1, Rillaboom", row.spoken) // TalkBack hears no "0 percent" either
        assertFalse(usageRows(smogon.doubles!!, data).first().rankOnly)
    }

    @Test fun metaUsageTabListsLiveRanks() {
        val s = buildMetaState(data, smogon, null, doubles = true, shown = live)
        assertEquals(listOf("rillaboom", "sneasler", "heatran", "garchomp"), s.live!!.rows.map { it.id })
        assertEquals("2026-12-22", s.live.updated)
        // Movers and the Watchlist keep the Smogon file, under its own header: no card mixes the two sources.
        assertEquals(listOf("garchomp", "incineroar", "pelipper"), s.rows.map { it.id })
        assertEquals(listOf("incineroar"), s.movers.falling.map { it.id })
        assertNull(buildMetaState(data, smogon, null, doubles = true, shown = ShownUsage(smogon.doubles, live = false, updated = null)).live)
        assertEquals(BATTLE_DATA_CREDIT + " · updated 22 Dec 2026", liveSourceShorts("2026-12-22").first())
    }

    @Test fun moversHiddenForLiveRankOnly() {
        val now = metaNow(data, smogon, null, true, live)!!
        assertTrue(now.movers.isEmpty())
        assertEquals(listOf("rillaboom", "sneasler", "heatran"), now.top.map { it.id })
        assertTrue(now.source, BATTLE_DATA_CREDIT in now.source && "22 Dec 2026" in now.source)
        assertEquals(BATTLE_DATA_SITE, now.sourceUrl)
        val smogonOnly = metaNow(data, smogon, null, true, ShownUsage(smogon.doubles, live = false, updated = null))!!
        assertTrue(smogonOnly.movers.isNotEmpty())
        assertTrue(smogonOnly.top.isEmpty())
    }

    private fun src(path: String) = File("src/main/java/app/pokihelp/$path").readText()

    @Test fun screensReadShownUsage() {
        for (path in listOf("feature/meta/MetaScreen.kt", "feature/home/HomeScreen.kt", "feature/dex/DetailScreen.kt")) {
            val text = src(path)
            assertTrue("$path must show shownUsage", "meta::shownUsage" in text || "meta.shownUsage(" in text)
            // One Smogon read stays per screen, for maths that needs sets and shares (Watchlist duels, Home's threat
            // glance, the Pokémon page's fallback sets); a second one would be a display read that skips live data.
            val smogonReads = Regex("""meta\.usage\b""").findAll(text).count()
            assertTrue("$path reads the Smogon file $smogonReads times", smogonReads <= 1)
        }
    }

    @Test fun calcStillUsesSmogon() = runBlocking {
        assertTrue("usageFile = container.meta.usage" in src("feature/calc/CalcScreen.kt"))
        assertTrue("container.meta.usageFor(" in src("feature/replay/ReplayScreen.kt"))
        for (path in listOf("feature/calc/CalcScreen.kt", "feature/replay/ReplayScreen.kt", "feature/drills/DrillsScreen.kt", "feature/export/TeamSheetScreen.kt", "feature/speed/SpeedScreen.kt", "feature/dex/ItemPage.kt"))
            assertFalse(path, "shownUsage" in src(path))
        val r = repo()
        r.refreshLive(true)
        assertTrue(r.shownUsage(true).first().live)
        assertEquals(smogon.doubles, r.usageFor(true).first()) // set inference and the calc's meta sets
    }

    private val builtAt = Instant.parse("2026-12-22T01:21:37.862Z").toEpochMilli() // the rankings fixture's generatedAt
    private val fetched = CopyOnWriteArrayList<String>()
    private fun fixture(name: String) = javaClass.getResource("/battledata/$name")!!.readText()
    private val served by lazy {
        mapOf(
            "$BATTLE_DATA_BASE/rankings?format=Doubles" to fixture("rankings-doubles.json"),
            "$BATTLE_DATA_BASE/battle/Doubles/garchomp" to fixture("battle-doubles-garchomp.json"),
        )
    }

    private fun repo(): MetaRepository {
        val now = builtAt + 3_600_000L
        val source = BattleDataSource(Fetcher { url -> fetched += url; served[url] }, tmp.newFolder("battledata"), { now }, { data })
        return MetaRepository(
            bundled = { n -> if (n == "usage.json") GameJson.encodeToString(UsageFile.serializer(), smogon) else throw FileNotFoundException(n) },
            dir = tmp.root.resolve("meta"), fetcher = { null }, baseUrl = "https://example.test/data", now = { now }, live = source,
        ).apply { load() }
    }

    private fun waitFor(what: String, done: () -> Boolean) {
        val until = System.currentTimeMillis() + 5_000
        while (!done()) { assertTrue("timed out waiting for $what", System.currentTimeMillis() < until); Thread.sleep(10) }
    }

    @Test fun detailFetchesOnce() = runBlocking {
        val r = repo()
        r.refreshLive(true)
        val meta = r.shownUsage(true).map { DetailMeta(true, smogon, null, null, it) }
        fun open() = DetailViewModel(data, "garchomp", meta, flowOf(emptySet()), { _, _ -> true }, initialTab = DetailTab.USAGE, liveDetails = r::liveDetails)
        val first = open()
        waitFor("live sets") { first.state.value.usage?.rankOnly == true }
        val chomp = first.state.value.usage!!
        assertEquals(BATTLE_DATA_SITE, chomp.url)
        assertEquals(11, chomp.entry!!.rank)
        assertEquals("protect", chomp.entry.moves.first().id)
        val second = open()
        waitFor("the second page") { second.state.value.usage?.rankOnly == true }
        Thread.sleep(100) // room for a stray second request
        assertEquals(1, fetched.count { "/battle/" in it })
    }

    @Test fun detailShowsSmogonUntilLiveSetsArrive() {
        val bare = DetailMeta(true, smogon, null, null, ShownUsage(live.format, live = true, updated = "2026-12-22"))
        val view = app.pokihelp.feature.dex.usageView(bare, data.speciesById.getValue("garchomp"), data)!!
        assertFalse(view.rankOnly) // live ranks without sets yet: the Smogon sets, under the Smogon label
        assertEquals("Smogon", view.label)
        assertEquals(0.30, view.entry!!.usage, 0.0)
    }
}
