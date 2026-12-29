package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Fetcher
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.UpdateResult
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.LiveSourceLines
import app.pokihelp.core.data.meta.Share
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.awt.Font
import java.awt.font.FontRenderContext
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
    }

    @Test fun theSmogonFallbackSaysLiveRanksDidNotLoad() {
        assertFalse(showsLiveFallbackNote(buildMetaState(data, smogon, null, doubles = true, shown = live)))
        assertTrue(showsLiveFallbackNote(buildMetaState(data, smogon, null, doubles = true, shown = ShownUsage(smogon.doubles, live = false, updated = null))))
        assertTrue("Smogon" in LIVE_FALLBACK_NOTE && "not loaded" in LIVE_FALLBACK_NOTE && "Tap ?" !in LIVE_FALLBACK_NOTE) // wave 3 item 11: one line, Retry beside it
    }

    @Test fun liveHeaderShowsTheVerbatimCredit() {
        assertEquals(LiveSourceLines("Battle data provided by Pokémon Champions Battle Data", "Doubles · updated 22 Dec 2026"), liveHeaderLines("2026-12-22", doubles = true))
        assertEquals("Singles · updated 22 Dec 2026", liveHeaderLines("2026-12-22", doubles = false).detail)
        // The Meta tab's source line is short on screen; TalkBack hears the whole credit, and the sheet behind it names and links the source.
        val words = liveWords("2026-12-22")
        assertEquals("Battle data · updated 22 Dec 2026", words.text)
        assertEquals("$BATTLE_DATA_CREDIT, updated 22 Dec 2026", words.spoken)
        val info = liveInfo("2026-12-22", doubles = true, since = null)
        assertEquals(BATTLE_DATA_NAME to BATTLE_DATA_SITE, info.source to info.url)
    }

    /** The credit's caption face (Roboto Medium 12sp) on the phone; the closed header gives it the whole content width. */
    private val captionFont = Font.createFont(Font.TRUETYPE_FONT, File("src/test/fonts/Roboto-Medium.ttf"))
    private val frc = FontRenderContext(null, true, true)

    /** Lines [text] takes when wrapped at spaces in [roomDp], at [scale]; 2% is added for rendering differences. */
    private fun lines(text: String, roomDp: Float, scale: Float): Int {
        val font = captionFont.deriveFont(12f * scale)
        fun w(s: String) = font.getStringBounds(s, frc).width.toFloat() * 1.02f
        var count = 1
        var line = ""
        for (word in text.split(' ')) {
            val next = if (line.isEmpty()) word else "$line $word"
            if (w(next) <= roomDp || line.isEmpty()) line = next else { count++; line = word }
        }
        return count
    }

    @Test fun formatNameComesFromLiveAndSmogonIds() {
        assertEquals("Doubles", formatNameOfId("championsbattledata-doubles"))
        assertEquals("Singles", formatNameOfId("championsbattledata-singles"))
        assertEquals("Doubles", formatNameOfId("gen9championsvgc2026regmc"))
        assertEquals("Singles", formatNameOfId("gen9championsbssregmc"))
        assertNull(formatNameOfId("something-else"))
    }

    @Test fun liveCreditAndDateFitASmallPhone() {
        val l = liveHeaderLines("2026-12-22", doubles = true)
        // 360dp: 328dp content less the 48dp info button and 8dp gap, less the 16dp glyph and its 8dp gap = 248dp; 411dp gives 299dp
        assertTrue(lines(l.credit, 248f, 1.3f) <= 2)
        assertTrue(lines(l.credit, 248f, 1f) <= 2)
        assertEquals(1, lines(l.detail, 248f, 1.3f))
        assertTrue(lines(l.credit, 299f, 1.3f) <= 2)
    }

    @Test fun tabsWithLiveRanksOnlySayWhatIsMissing() {
        val liveOnly = buildMetaState(data, null, null, doubles = true, shown = live)
        assertEquals(MetaBody.USAGE, metaBody(liveOnly, 0))
        assertEquals(MetaBody.MOVERS, metaBody(liveOnly, 1)) // "Not enough days yet"
        assertTrue(moversTooEarly(liveOnly))
        assertEquals(MetaBody.NO_MONTHLY, metaBody(liveOnly, 3))
        assertEquals(MetaBody.TEAMS, metaBody(liveOnly, 2))
        val nothing = buildMetaState(data, null, null, doubles = true)
        assertEquals(MetaBody.LOAD_PROBLEM, metaBody(nothing, 1))
        assertEquals(MetaBody.LOAD_PROBLEM, metaBody(nothing, 0))
        val both = buildMetaState(data, smogon, null, doubles = true, shown = live)
        assertEquals(listOf(MetaBody.USAGE, MetaBody.MOVERS, MetaBody.TEAMS, MetaBody.WATCHLIST), (0..3).map { metaBody(both, it) })
        assertEquals(MetaBody.LOADING, metaBody(null, 0))
    }

    @Test fun checkNowIsHonestAboutLiveRanks() = runBlocking {
        assertEquals("Meta data is up to date", checkMessage(UpdateResult.UP_TO_DATE, live = false))
        for (r in listOf(UpdateResult.UP_TO_DATE, UpdateResult.SKIPPED_RECENT, UpdateResult.UPDATED)) {
            val text = checkMessage(r, live = true)
            assertFalse(text, "Meta data is up to date" in text)
            assertTrue(text, "Live ranks refresh once a day." in text)
        }
        // Check now under live ranks also asks for them again, within Task 1's limits.
        val refreshed = mutableListOf<Boolean>()
        val vm = MetaViewModel(
            data, flowOf(smogon), flowOf(null), flowOf(BattleFormat.DOUBLES), flowOf(TeamsState(emptyList())), flowOf(emptyMap()), { emptyFlow() },
            { UpdateResult.UP_TO_DATE }, { true }, { }, { null }, { _, _ -> }, { "id" }, work = Dispatchers.Unconfined,
            shown = { flowOf(live) }, refreshLive = { refreshed += it; true },
        )
        val collecting = launch(Dispatchers.Unconfined) { vm.state.collect { } }
        val message = async(Dispatchers.Unconfined) { vm.messages.first() }
        vm.onCheck()
        assertEquals(checkMessage(UpdateResult.UP_TO_DATE, live = true), message.await().text)
        assertEquals(listOf(true), refreshed)
        collecting.cancel()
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
            // This count can't tell a display read from a maths read: the behaviour tests (metaUsageTabListsLiveRanks,
            // moversHiddenForLiveRankOnly, detailShowsSmogonUntilLiveSetsArrive) are the real check.
            val smogonReads = Regex("""meta\.usage\b""").findAll(text).count()
            assertTrue("$path reads the Smogon file $smogonReads times", smogonReads <= 1)
        }
    }

    @Test fun usageStampIsNotASmogonDisplayRead() {
        val count = { s: String -> Regex("""meta\.usage\b""").findAll(s).count() }
        assertEquals(0, count("container.meta.usageStamp"))
        assertEquals(1, count("container.meta.usage"))
        assertEquals(1, count("container.meta.usage.map { it }"))
    }

    /**
     * Every feature that needs sets reads bestUsage (live once its sets are held, else the Smogon file), or for the speed tiers
     * speedUsage (live as soon as the ranks show), never the file directly.
     */
    @Test fun featuresWithSetsReadBestUsage() = runBlocking {
        val migrated = listOf(
            "feature/calc/CalcScreen.kt", "feature/drills/DrillsScreen.kt", "feature/export/TeamSheetScreen.kt",
            "feature/speed/SpeedScreen.kt", "feature/dex/ItemPage.kt", "feature/dex/SearchUi.kt", "feature/teams/CounterScreen.kt", "feature/prep/MassCalcScreen.kt",
            "feature/prep/OptimizerScreen.kt", "feature/tracker/TrackerScreen.kt",
        )
        for (path in migrated) {
            val text = src(path)
            assertTrue("$path must read bestUsage", Regex("""bestUsage|rememberBestUsage|bestUsageFlow|speedUsageFlow""").containsMatchIn(text))
            assertFalse("$path reads the Smogon file for maths", Regex("""meta\.usage\b|meta\.usageFor\(|rememberUsage\(""").containsMatchIn(text))
            assertFalse("$path shows ranks where it needs sets", "shownUsage" in text)
        }
        // Screens that keep one Smogon read for another reason (the Watchlist's file version and Usage tab, the team page's
        // per-slot fallback, Home's glance fallback) still take their sets from bestUsage.
        val looser = mapOf(
            "feature/meta/MetaScreen.kt" to "bestUsageFlow",
            "feature/teams/TeamEditorScreen.kt" to "rememberBestUsage", "feature/home/HomeScreen.kt" to "cachedLiveThreats", "feature/home/HomeViewModel.kt" to "liveThreats",
        )
        for ((path, read) in looser) assertTrue("$path must read bestUsage ($read)", read in src(path))
        // The Watchlist's usage is bestUsage, handed to the view model where the screen builds it.
        assertTrue(Regex("""watchUsage\s*=\s*\{[^}]*meta\.bestUsageFlow\(""").containsMatchIn(src("feature/meta/MetaScreen.kt")))
        val r = repo()
        r.refreshLive(true)
        assertTrue(r.shownUsage(true).first().live)
        assertEquals(smogon.doubles, r.bestUsage(true, data).format) // ranks without their sets: the Smogon file, whole
        assertFalse(r.bestUsage(true, data).live)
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
        val asked = CopyOnWriteArrayList<Collection<String>>()
        fun open() = DetailViewModel(data, "garchomp", meta, flowOf(emptySet()), { _, _ -> true }, initialTab = DetailTab.USAGE, liveDetails = { d, ids -> asked += ids; r.liveDetails(d, ids) }, work = kotlinx.coroutines.Dispatchers.Unconfined)
        val first = open()
        waitFor("live sets") { first.state.value.usage?.rankOnly == true }
        val chomp = first.state.value.usage!!
        assertEquals(BATTLE_DATA_SITE, chomp.url)
        assertEquals(11, chomp.entry!!.rank)
        assertEquals("protect", chomp.entry.moves.first().id)
        val second = open()
        waitFor("the second page") { second.state.value.usage?.rankOnly == true }
        // The second page finds the sets in memory and never asks; the ask is made at once on the main thread, so no wait is needed.
        assertEquals(listOf(listOf("garchomp")), asked.toList())
        assertEquals(1, fetched.count { "/battle/" in it })
    }

    @Test fun checkNowRecoversLiveRanksAfterAnOfflineFirstLaunch() = runBlocking {
        var clock = builtAt + 3_600_000L
        var online = false
        val asked = CopyOnWriteArrayList<String>()
        val src = BattleDataSource(Fetcher { url -> asked += url; if (online) served[url] else null }, tmp.newFolder("offline"), { clock }, { data })
        val r = MetaRepository(
            bundled = { n -> if (n == "usage.json") GameJson.encodeToString(UsageFile.serializer(), smogon) else throw FileNotFoundException(n) },
            dir = tmp.root.resolve("meta3"), fetcher = { null }, baseUrl = "https://example.test/data", now = { clock }, live = src,
        ).apply { load() }
        assertFalse(r.refreshLive(true)) // offline first launch: Smogon shows, and the 1h back-off starts
        val vm = MetaViewModel(
            data, r.usage, flowOf(null), flowOf(BattleFormat.DOUBLES), flowOf(TeamsState(emptyList())), flowOf(emptyMap()), { emptyFlow() },
            { UpdateResult.UP_TO_DATE }, { true }, { }, { null }, { _, _ -> }, { "id" }, work = Dispatchers.Unconfined,
            shown = r::shownUsage, refreshLive = r::refreshLive,
        )
        val collecting = launch(Dispatchers.Unconfined) { vm.state.collect { } }
        assertNull(vm.state.value!!.live)
        online = true
        clock += 2 * 3_600_000L // past the back-off
        val message = async(Dispatchers.Unconfined) { vm.messages.first() }
        vm.onCheck() // no live ranks shown, yet Check now asks for them
        assertEquals(checkMessage(UpdateResult.UP_TO_DATE, live = true), withTimeout(5_000) { message.await() }.text)
        assertEquals(2, asked.count { "/rankings" in it })
        assertTrue(r.shownUsage(true).first().live)
        collecting.cancel()
    }

    @Test fun switchingTabsWhileSetsLoadAsksOnce() = runBlocking {
        val now = builtAt + 3_600_000L
        val hanging = CopyOnWriteArrayList<String>()
        // Rankings answer; a species' sets never do, so every tab switch happens while the first ask is still open.
        val src = BattleDataSource(Fetcher { url -> hanging += url; if ("/battle/" in url) awaitCancellation() else served[url] }, tmp.newFolder("hanging"), { now }, { data })
        val r = MetaRepository(
            bundled = { n -> if (n == "usage.json") GameJson.encodeToString(UsageFile.serializer(), smogon) else throw FileNotFoundException(n) },
            dir = tmp.root.resolve("meta2"), fetcher = { null }, baseUrl = "https://example.test/data", now = { now }, live = src,
        ).apply { load() }
        r.refreshLive(true)
        val asked = CopyOnWriteArrayList<Collection<String>>()
        val vm = DetailViewModel(data, "garchomp", r.shownUsage(true).map { DetailMeta(true, smogon, null, null, it) }, flowOf(emptySet()), { _, _ -> true }, liveDetails = { d, ids -> asked += ids; r.liveDetails(d, ids) }, work = kotlinx.coroutines.Dispatchers.Unconfined)
        assertTrue(asked.isEmpty()) // the Stats tab never asks
        repeat(2) { vm.onTab(DetailTab.USAGE); vm.onTab(DetailTab.STATS) }
        vm.onTab(DetailTab.USAGE)
        waitFor("the request") { hanging.any { "/battle/" in it } }
        assertEquals(listOf(listOf("garchomp")), asked.toList())
        assertEquals(1, hanging.count { "/battle/" in it })
        assertEquals("Smogon", vm.state.value.usage!!.label) // the Smogon sets show while live ones load
    }

    /**
     * Review I4: each cold start shows Smogon, then live. "New on list" compares live with the last live list and Smogon with
     * the last Smogon one, never across sources.
     */
    @Test fun newOnListNeverComparesSmogonWithLive() = runBlocking {
        fun set(id: String, rank: Int, usage: Double, vararg moves: String) = mon(id, rank, usage, null, moves = moves.map { Share(it, 0.9) }, items = listOf(Share("sitrusberry", 0.5)))
        val smogonBest = BestUsage(format(set("incineroar", 1, 0.4, "fakeout", "flareblitz"), set("garchomp", 2, 0.3, "earthquake", "dragonclaw")), "Smogon")
        fun liveBest(day: String, vararg extra: String) = BestUsage(
            format(set("rillaboom", 1, 0.0, "fakeout", "woodhammer"), set("sneasler", 2, 0.0, "closecombat", "direclaw"), *extra.mapIndexed { i, id -> set(id, 3 + i, 0.0, "suckerpunch") }.toTypedArray()).copy(rankOnly = true),
            BATTLE_DATA_NAME, day, BATTLE_DATA_SITE,
        )
        val store = HashMap<String, app.pokihelp.feature.meta.WatchSeen>()
        val team = Team("t", "Mine", listOf(TeamSlot("pelipper"))) // one member: every threat is a row
        /** One visit (a cold start): the Watchlist shows each of [steps] in turn; the last list shown. */
        suspend fun visit(vararg steps: BestUsage): WatchUi.Ready {
            val best = MutableStateFlow(steps.first())
            val vm = MetaViewModel(
                data, flowOf(smogon.copy(version = 202612181L)), flowOf(null), flowOf(BattleFormat.DOUBLES), flowOf(TeamsState(listOf(team))), flowOf(emptyMap()), { emptyFlow() },
                { UpdateResult.UP_TO_DATE }, { true }, { }, { store[it] }, { k, v -> store[k] = v }, { "id" }, work = Dispatchers.Unconfined,
                watchUsage = { best },
            )
            var last: WatchUi.Ready? = null
            val job = launch(Dispatchers.Unconfined) { vm.watch.collect { if (it is WatchUi.Ready) last = it } }
            for (s in steps) { best.value = s; withTimeout(5_000) { while (last?.best != s) delay(10) } }
            job.cancel()
            return last!!
        }
        val first = visit(smogonBest, liveBest("2026-12-22"))
        assertEquals(setOf("rillaboom", "sneasler"), first.rows.map { it.candidate.id }.toSet())
        assertEquals(emptySet<String>(), first.newIds) // differs from Smogon's list, but the ladder gained nothing
        assertEquals(emptySet<String>(), visit(smogonBest, liveBest("2026-12-22")).newIds) // the next cold start, same day
        // A newer live list that really gained a Pokémon marks only that one.
        assertEquals(setOf("kingambit"), visit(smogonBest, liveBest("2026-12-23", "kingambit")).newIds)
    }

    @Test fun detailShowsSmogonUntilLiveSetsArrive() {
        val bare = DetailMeta(true, smogon, null, null, ShownUsage(live.format, live = true, updated = "2026-12-22"))
        val view = app.pokihelp.feature.dex.usageView(bare, data.speciesById.getValue("garchomp"), data)!!
        assertFalse(view.rankOnly) // live ranks without sets yet: the Smogon sets, under the Smogon label
        assertEquals("Smogon", view.label)
        assertEquals(0.30, view.entry!!.usage, 0.0)
    }
}
