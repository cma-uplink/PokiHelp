package app.pokihelp.core.data.meta

import androidx.lifecycle.ViewModelStore
import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Fetcher
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.domain.MetaSpeed
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.drills.DrillMode
import app.pokihelp.core.domain.drills.drillSet
import app.pokihelp.core.domain.pro.StubBattleEngine
import app.pokihelp.core.domain.pro.infer.DefaultSetInference
import app.pokihelp.core.domain.pro.prep.MassCalcs
import app.pokihelp.core.domain.pro.prep.StubMassCalc
import app.pokihelp.feature.calc.CalcViewModel
import app.pokihelp.feature.calc.attackerRoster
import app.pokihelp.feature.calc.buildState
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.feature.calc.newSpeciesSide
import app.pokihelp.feature.dex.itemUsers
import app.pokihelp.feature.export.calcNote
import app.pokihelp.feature.export.sheetContent
import app.pokihelp.feature.home.metaNow
import app.pokihelp.feature.meta.bestSourceText
import app.pokihelp.feature.meta.buildMetaState
import app.pokihelp.feature.meta.watchCandidates
import app.pokihelp.feature.teams.CounterChoice
import app.pokihelp.feature.teams.CounterViewModel
import app.pokihelp.feature.teams.MOST_USED_SET
import app.pokihelp.feature.teams.buildCounterState
import app.pokihelp.feature.teams.counterSetLoader
import app.pokihelp.feature.teams.page.LIVE_GUESS_NOTE
import app.pokihelp.feature.teams.page.LIVE_SET_NOTE
import app.pokihelp.releaseMain
import java.io.File
import java.io.FileNotFoundException
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Phase 2: every feature that reads usage takes live battle data when it is usable, and the Smogon file only as the fallback. */
@OptIn(ExperimentalCoroutinesApi::class)
class LiveEverywhereTest {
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
        mon("garchomp", 2, 0.30, items = listOf(Share("lifeorb", 0.2)), moves = listOf(Share("earthquake", 0.9)), spreads = listOf(SpreadShare("Adamant:0/32/2/0/0/32", 0.4))),
        mon("pelipper", 3, 0.20, items = listOf(Share("lifeorb", 0.9))),
    ).copy(month = "2026-11")
    private val smogon = MetaFixtures.usageFile(doubles = smogonFormat)

    private fun repo(store: File = tmp.root.resolve("battledata"), snapshots: RankSnapshots? = null) = MetaRepository(
        bundled = { n -> if (n == "usage.json") GameJson.encodeToString(UsageFile.serializer(), smogon) else throw FileNotFoundException(n) },
        dir = tmp.root.resolve("meta"), fetcher = { null }, baseUrl = "https://example.test/data", now = { clock },
        live = BattleDataSource(fetcher, store, { clock }, { data }), snapshots = snapshots,
    ).apply { load() }

    private suspend fun liveRepo(n: Int = 50) = repo().apply { refreshLive(true); loadLiveSets(true, data, n) }

    private val credit = "Battle data provided by Pokémon Champions Battle Data · updated 22 Dec 2026"

    @Test fun calcDefaultSetIsLiveMostCommon() = runBlocking {
        val best = liveRepo().bestUsage(true, data, 50)
        assertTrue(best.live)
        val chomp = data.speciesById.getValue("garchomp")
        val side = newSpeciesSide(data, defaultInputs(data).attacker, chomp, best.format)
        assertEquals("lifeorb", side.item)
        assertEquals(Nature.JOLLY, side.nature)
        assertEquals(Stats(2, 32, 0, 0, 0, 32), side.sp)
        val pair = BestUsagePair(best, smogon.asBest(false))
        val i = defaultInputs(data).let { it.copy(attacker = side, field = it.field.copy(doubles = true)) }
        val s = buildState(i, data, usage = pair)
        assertEquals("$BATTLE_DATA_NAME, updated 22 Dec 2026", s.meta!!.source) // the Meta set button and its message
        assertEquals(best, s.usage)
        // A species with a rank but no loaded set gets the plain build, never a bare rank as a "meta set".
        val outside = data.speciesById.getValue(ladder.last())
        assertNull(app.pokihelp.feature.calc.metaSet(data, best.format!!, defaultInputs(data).defender.copy(speciesId = outside.id)))
    }

    @Test fun metaSpeedCountsLiveTop50ByRank() = runBlocking {
        val best = liveRepo().bestUsage(true, data, 50)
        val m = MetaSpeed.outspeedShare(100, data, best.format)!!
        assertEquals(50, m.total)
        val all = m.outspeeds + m.ties + m.outspedBy
        assertEquals(ladder.take(50).toSet(), all.map { it.id }.toSet())
        assertEquals(m.outspeeds.size / 50.0, m.share, 1e-9) // each counts once: no usage weight
        assertTrue(all.all { it.rank in 1..50 }) // the sheet shows ranks, never a made-up 0%
        assertEquals(m.outspeeds.sortedBy { it.rank }, m.outspeeds)
        // Smogon still lists its shares.
        assertEquals(0.40, MetaSpeed.outspeedShare(100, data, smogonFormat)!!.let { it.outspeeds + it.ties + it.outspedBy }.first { e -> e.id == "incineroar" }.usage, 1e-9)
    }

    @Test fun inferenceUsesRankWeightsWhenLive() {
        val live = format(
            mon("charizard", 3, 0.0, null, moves = listOf(Share("flamethrower", 0.9)), items = listOf(Share("charcoal", 0.5))),
            mon("charizardmegay", 1, 0.0, null, base = "charizard", moves = listOf(Share("flamethrower", 0.9)), items = listOf(Share("charizarditey", 1.0))),
        ).copy(rankOnly = true)
        val forms = DefaultSetInference(data, live).forms("charizard")
        // Rank weights 1/(rank+1): #1 gets 1/2, #3 gets 1/4, so the Mega is twice as likely.
        assertEquals(2.0, forms.getValue("charizardmegay").weight / forms.getValue("charizard").weight, 1e-9)
        assertEquals(1.0 / 2, rankWeight(1), 1e-12)
        assertTrue((1..300).zipWithNext().all { (a, b) -> rankWeight(a) > rankWeight(b) && rankWeight(b) > 0 })
        val stub = StubBattleEngine(data, live).prior("charizard")
        assertTrue(stub.sets.all { it.p > 0 } && stub.sets.sumOf { it.p } > 0.99)
        assertTrue(stub.moves.first { it.moveId == "flamethrower" }.p > 0) // usage 0.0 would zero every move
    }

    @Test fun inferenceZeroGuardKeepsEqualWeights() {
        val flat = format(
            mon("charizard", 1, 0.0, null, moves = listOf(Share("flamethrower", 0.9))),
            mon("charizardmegay", 2, 0.0, null, base = "charizard", moves = listOf(Share("flamethrower", 0.9))),
        ) // a Smogon file with no shares: equal weights, never NaN
        val forms = DefaultSetInference(data, flat).forms("charizard")
        assertEquals(forms.getValue("charizard").weight, forms.getValue("charizardmegay").weight, 1e-12)
        val stub = StubBattleEngine(data, flat).prior("charizard")
        assertTrue(stub.sets.none { it.p.isNaN() } && stub.sets.sumOf { it.p } > 0.99)
        assertTrue(stub.moves.none { it.p.isNaN() })
    }

    @Test fun itemUsersFromLiveSets() = runBlocking {
        val r = liveRepo(n = 20)
        r.loadLiveSetsOf(true, listOf(ladder[25])) // a species outside the top 20 opened earlier (a Counter or Pokémon page)
        val best = r.bestUsage(true, data)
        assertTrue(best.format!!.pokemon.any { it.id == ladder[25] && hasSets(it) })
        val users = itemUsers(best.format!!, "lifeorb", data)
        // Every loaded species holds Life Orb at the same share, so rank decides the order; bare ranks are no users, and what was
        // browsed before never adds one: only the top 20, whose sets bestUsage holds.
        assertEquals(ladder.take(20), users.map { it.species.id })
        assertEquals(0.286, users.first().share, 0.001) // garchomp's recorded Life Orb share
        // Smogon weighs usage by share.
        assertEquals(listOf("pelipper", "garchomp"), itemUsers(smogonFormat, "lifeorb", data).map { it.species.id })
    }

    @Test fun counterScreenJudgesLiveSet() = runBlocking {
        val best = liveRepo(n = 20).bestUsage(true, data)
        val s = buildCounterState(data, CounterChoice("garchomp", null), emptyList(), true, emptyList(), best)
        assertTrue(s.fromUsage)
        assertEquals("lifeorb", s.build!!.item)
        assertEquals(Nature.JOLLY, s.build.nature)
        assertEquals(BATTLE_DATA_NAME, s.sourceLabel)
        assertEquals(credit, s.sourceText)
        assertEquals(BATTLE_DATA_SITE, s.sourceUrl)
        assertEquals(LIVE_SET_NOTE, s.setNote) // the ladder's choices, never "Most used set"
        val outside = buildCounterState(data, CounterChoice(ladder.last(), null), emptyList(), true, emptyList(), best)
        assertFalse(outside.fromUsage) // a rank alone: the default build
        // Ladder rows with no natures: the nature and SP are a typical build, and the note says so.
        val bare = best.format!!.pokemon.first { it.id == "garchomp" }.copy(natures = emptyList())
        val guessed = best.copy(format = best.format!!.copy(pokemon = listOf(liveSetMon(bare, null, data))))
        assertEquals(LIVE_GUESS_NOTE, buildCounterState(data, CounterChoice("garchomp", null), emptyList(), true, emptyList(), guessed).setNote)
        assertEquals(MOST_USED_SET, buildCounterState(data, CounterChoice("garchomp", null), emptyList(), true, emptyList(), smogon.asBest(true)).setNote)
    }

    /** Review I1: a Counter left before live ranks arrive never fetches once they do; the wait ends with the screen. */
    @Test fun counterLeftBeforeRanksNeverFetches() = runBlocking {
        val r = repo() // no live ranks yet: offline, stale, or a cold start before the rankings answer
        val app = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        fun counter() = CounterViewModel(data, flowOf(TeamsState(emptyList())), flowOf(BattleFormat.DOUBLES), r.bestUsageFlow(data), "garchomp", null, counterSetLoader(r, app, data))
        val page = ViewModelStore()
        val vm = counter()
        page.put("counter", vm)
        val shown = launch(Dispatchers.Unconfined) { vm.askSets() } // the screen's effect while it is shown
        shown.cancel()
        page.clear() // the user leaves Counter
        r.refreshLive(true) // hours later, the next foreground brings the ranks
        delay(500)
        assertEquals(0, battleRequests())
        // An open Counter does ask, so the check above could see a request.
        val open = counter()
        val asking = launch(Dispatchers.Unconfined) { open.askSets() }
        withTimeout(5_000) { while (battleRequests() == 0) delay(10) }
        asking.cancel()
        app.cancel()
    }

    /** Re-review N1: a Counter kept on a saved tab stack never fetches when the format is switched on another screen. */
    @Test fun hiddenCounterIgnoresFormatSwitches() = runBlocking {
        val r = repo()
        r.refreshLive(true) // Doubles ranks shown; Singles has none
        val app = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val format = MutableStateFlow(BattleFormat.SINGLES)
        val vm = CounterViewModel(data, flowOf(TeamsState(emptyList())), format, r.bestUsageFlow(data), "garchomp", null, counterSetLoader(r, app, data))
        val shown = launch(Dispatchers.Unconfined) { vm.askSets() } // opened on Singles: it waits for Singles ranks
        shown.cancel() // the user switches tab; the view model stays on the saved stack
        format.value = BattleFormat.DOUBLES // the top bar's toggle on Home; nothing collects the Counter's state
        delay(500)
        assertEquals(0, battleRequests())
        // Back on Counter: the ask runs again for the current format.
        val back = launch(Dispatchers.Unconfined) { vm.askSets() }
        withTimeout(5_000) { while (battleRequests() == 0) delay(10) }
        back.cancel()
        app.cancel()
    }

    @Test fun drillsAndCheatSheetUseBestUsage() = runBlocking {
        val r = liveRepo(n = 40)
        val best = r.bestUsage(true, data, 40)
        assertTrue(best.live)
        val drills = drillSet(data, best.format, null, null, DrillMode.SPEED, seed = 7)
        val top40 = ladder.take(40).toHashSet() // Drill.sprites holds species ids
        assertTrue(drills.isNotEmpty() && drills.all { d -> d.sprites.all { it in top40 } })
        val team = Team("t", "Mine", listOf(TeamSlot("garchomp", moves = listOf("earthquake", null, null, null))))
        val sheet = sheetContent(team, data, true, r.bestUsage(true, data), MassCalcs.create(), full = false, cheat = true, player = "", date = "")
        assertEquals("$credit · https://championsbattledata.com/", sheet.cheat!!.source) // paper cannot link: the address is printed
        assertEquals(calcNote(MassCalcs.create(), live = true), sheet.cheat.calcNote)
        assertTrue("typical nature and SP" in calcNote(MassCalcs.create(), live = true) && "typical nature and SP" in calcNote(StubMassCalc, live = true))
        assertTrue(sheet.cheat.tiers.any { !it.mine })
        assertEquals(credit, bestSourceText(best))
    }

    @Test fun snapshotStoredOncePerDayAndPruned() = runBlocking {
        val dir = tmp.newFolder("snapshots")
        val snaps = RankSnapshots(dir)
        val f = format(mon("garchomp", 1, 0.0, null), mon("incineroar", 2, 0.0, null)).copy(rankOnly = true)
        fun day(d: LocalDate) = LiveRankings(f, d.toString(), 0L)
        val start = LocalDate.parse("2026-11-01")
        snaps.record(true, day(start))
        snaps.record(true, day(start)) // a second refresh the same day writes nothing new
        assertEquals(listOf("2026-11-01"), snaps.days(true))
        for (i in 1..40L) snaps.record(true, day(start.plusDays(i)))
        val days = snaps.days(true)
        assertEquals(30, days.size) // at most 30 days: the newest and the 29 before it
        assertEquals(start.plusDays(11).toString(), days.first())
        assertEquals(start.plusDays(40).toString(), days.last())
        assertTrue(snaps.days(false).isEmpty()) // per format
        // Ids and ranks only, inside the given (no-backup) folder.
        assertTrue(dir.walk().filter { it.isFile }.all { it.readText().none { c -> c == '%' } })
        assertEquals(mapOf("garchomp" to 1, "incineroar" to 2), snaps.all(true).last().ranks)
    }

    /** Review M2: a garbled line or file is skipped (never "every species is new"), and the next day's record repairs the file. */
    @Test fun corruptSnapshotsAreSkipped() = runBlocking {
        val dir = tmp.newFolder("corrupt")
        val file = File(dir, "ranks-doubles.txt")
        val good = (1..20).joinToString(",") { "mon$it:$it" }
        val half = (1..10).joinToString(",") { "mon$it:$it" } + "," + (11..20).joinToString(",") { "mon$it" }
        file.writeText("2026-12-10 $good\n2026-12-11 \n2026-12-12 $half\n2026-12-13 ,:,x:y\nnot a day $good\n\u0000\u0001junk\n")
        val snaps = RankSnapshots(dir)
        assertEquals(listOf("2026-12-10"), snaps.days(true))
        assertEquals(20, snaps.all(true).single().ranks.size)
        snaps.record(true, LiveRankings(format(mon("garchomp", 1, 0.0, null)).copy(rankOnly = true), "2026-12-14", 0L))
        assertEquals(listOf("2026-12-10", "2026-12-14"), snaps.days(true))
        assertEquals(2, file.readLines().size) // the bad lines are gone from the file
        // A wholly broken file: no snapshots, so the surfaces keep the Smogon movers.
        File(dir, "ranks-singles.txt").writeBytes(ByteArray(64) { (it * 37).toByte() })
        assertTrue(snaps.all(false).isEmpty())
        assertNull(liveMovers(liveRanks("garchomp", "pelipper"), snaps.all(false)))
    }

    /** Review M3: species the app learns about in a data update are not read as everyone below them falling. */
    @Test fun liveMoversIgnoreNewlyKnownSpecies() {
        val base = RankSnapshot("2026-12-15", mapOf("garchomp" to 1, "pelipper" to 2, "rillaboom" to 3, "incineroar" to 4, "sneasler" to 5))
        // Three species the app did not know then now rank above them; Sneasler really climbed past the other four.
        val now = liveRanks("kingambit", "amoonguss", "dragonite", "sneasler", "garchomp", "pelipper", "rillaboom", "incineroar")
        val m = liveMovers(now, listOf(base))!!
        assertTrue(m.rows.none { it.kind == Mover.FALLING })
        assertEquals(listOf("sneasler"), m.rows.filter { it.kind == Mover.RISING }.map { it.mon.id })
        assertEquals(4.0, m.rows.first { it.mon.id == "sneasler" }.delta, 0.0)
        assertEquals(setOf("kingambit", "amoonguss", "dragonite"), m.rows.filter { it.kind == Mover.NEW }.map { it.mon.id }.toSet())
    }

    private fun liveRanks(vararg ids: String, day: String = "2026-12-22") =
        LiveRankings(format(*ids.mapIndexed { i, id -> mon(id, i + 1, 0.0, null) }.toTypedArray()).copy(rankOnly = true), day, builtAt)

    @Test fun liveMoversNeedSevenDaysElseSmogon() = runBlocking {
        val now = liveRanks("garchomp", "pelipper", "rillaboom", "incineroar", "sneasler")
        val six = RankSnapshot("2026-12-16", mapOf("incineroar" to 1, "pelipper" to 2, "rillaboom" to 3, "sneasler" to 4, "garchomp" to 5))
        assertNull(liveMovers(now, listOf(six))) // under 7 days of history
        val seven = six.copy(day = "2026-12-15")
        val m = liveMovers(now, listOf(seven, six))!!
        assertEquals("2026-12-15", m.since)
        val chomp = m.rows.first { it.mon.id == "garchomp" }
        assertEquals(Mover.RISING, chomp.kind)
        assertTrue(chomp.places)
        assertEquals(4.0, chomp.delta, 0.0) // up 4 places
        assertEquals(Mover.FALLING, m.rows.first { it.mon.id == "incineroar" }.kind)
        // The Meta tab: Smogon movers under the Smogon header until then, live ones after.
        val shown = ShownUsage(now.format, live = true, updated = "2026-12-22")
        val before = buildMetaState(data, smogon, null, true, shown, movers = null)
        assertNull(before.liveMovers)
        assertTrue(before.movers.falling.isNotEmpty() || before.movers.rising.isNotEmpty() || before.movers.new.isNotEmpty() || before.format != null)
        val after = buildMetaState(data, smogon, null, true, shown, movers = m)
        assertEquals("2026-12-15", after.liveMovers!!.since)
        assertEquals(listOf("garchomp"), after.liveMovers.sections.rising.map { it.id }.take(1))
        assertTrue((after.liveMovers.sections.rising + after.liveMovers.sections.falling).all { it.rankOnly && it.mover!!.places })
    }

    @Test fun moversCardNeverMixesSources() = runBlocking {
        val now = liveRanks("garchomp", "pelipper", "rillaboom", "incineroar", "sneasler")
        val m = liveMovers(now, listOf(RankSnapshot("2026-12-14", mapOf("incineroar" to 1, "pelipper" to 2, "rillaboom" to 3, "sneasler" to 4, "garchomp" to 5))))!!
        val shown = ShownUsage(now.format, live = true, updated = "2026-12-22")
        val home = metaNow(data, smogon, null, true, shown, movers = m)!!
        assertTrue(home.movers.isNotEmpty())
        assertTrue(home.movers.all { it.mover!!.places }) // every row is a ladder move
        assertTrue(BATTLE_DATA_CREDIT in home.source)
        assertEquals(BATTLE_DATA_SITE, home.sourceUrl)
        // Without live history: the Smogon card is Smogon only, as before.
        val moving = MetaFixtures.usageFile(doubles = smogonFormat.copy(pokemon = smogonFormat.pokemon.mapIndexed { i, m -> m.copy(prevUsage = m.usage - 0.05 * (i + 1)) }))
        val smogonOnly = metaNow(data, moving, null, true, ShownUsage(moving.doubles, live = false, updated = null), movers = null)!!
        assertTrue(smogonOnly.movers.isNotEmpty())
        assertTrue(smogonOnly.movers.none { it.mover!!.places })
        assertTrue(smogonOnly.source.startsWith("Smogon"))
        // Watchlist risers: live sets with live movers, never Smogon's.
        val best = liveRepo(n = 20).bestUsage(true, data)
        val candidates = watchCandidates(best.format!!, data, m.rows)
        assertTrue(candidates.filter { it.kind != null }.all { it.id in ladder.take(20) })
        assertTrue(watchCandidates(best.format, data).none { it.kind != null }) // no live history yet: top 12 only
    }

    @Test fun passiveSurfacesDoNotFetch() = runBlocking {
        val snaps = RankSnapshots(tmp.newFolder("snaps"))
        val r = repo(snapshots = snaps)
        r.refreshLive(true)
        assertEquals(listOf("2026-12-22"), snaps.days(true)) // refreshLive keeps the day's ranks
        fetched.clear()
        r.bestUsage(true, data, 50)
        r.cachedBestUsage(true, data, 50)
        r.bestUsageFlow(data, 50).first()
        r.liveMovers(true)
        assertEquals(0, fetched.size)
        // Home and the search filters never ask for sets; only screens the user opens do.
        fun src(path: String) = File("src/main/java/app/pokihelp/$path").readText()
        for (path in listOf("feature/home/HomeScreen.kt", "feature/home/HomeViewModel.kt", "feature/dex/SearchUi.kt", "feature/teams/page/PokemonPicker.kt"))
            assertFalse(path, Regex("""loadLiveSets|loadWhenRanked""").containsMatchIn(src(path)))
        // rememberBestUsage fetches only when asked, so a passive surface that leaves fetch out never fetches.
        assertTrue(Regex("""fun rememberBestUsage\([^)]*fetch: Boolean = false\)""").containsMatchIn(src("feature/meta/BestUsageUi.kt")))
        val fetches = Regex("""\bfetch\s*=(?!\s*false\b)""")
        for (path in listOf("feature/home/HomeScreen.kt", "feature/home/HomeViewModel.kt", "feature/dex/SearchUi.kt", "feature/teams/TeamEditorScreen.kt", "feature/teams/page/PokemonPicker.kt")) {
            // The whole call, however many lines: a passive caller leaves fetch out or passes the literal false.
            assertTrue("$path fetches through rememberBestUsage", callsOf(src(path), "rememberBestUsage").none { fetches.containsMatchIn(it) })
        }
        // The one Team page fetcher (set builder plan 2, owner decision): a member's sheet asks for its own species' sets when it opens.
        val page = File("src/main/java/app/pokihelp/feature/teams/page").listFiles()!!.filter { it.extension == "kt" }
        assertEquals(listOf("SheetLiveSets.kt"), page.filter { Regex("""loadLiveSets|loadWhenRanked""").containsMatchIn(it.readText()) }.map { it.name })
        assertTrue("sources.LoadSets(" in src("feature/teams/page/PokemonSheet.kt") && "LoadSheetSets(" in src("feature/teams/page/SlotSources.kt"))
        assertFalse(Regex("""loadLiveSetsOf|loadWhenRanked""").containsMatchIn(src("feature/teams/TeamEditorScreen.kt")))
        // The guard itself: it sees a call across lines, and any fetch argument but the literal false.
        assertEquals(listOf("rememberBestUsage(a,\n b, fetch = flag)"), callsOf("x rememberBestUsage(a,\n b, fetch = flag) y", "rememberBestUsage"))
        assertTrue(fetches.containsMatchIn("rememberBestUsage(a, b,\n fetch = flag)") && !fetches.containsMatchIn("rememberBestUsage(a, fetch = false)"))
        // A wait for live ranks never runs in the app's scope (review I1): it must end when its screen goes.
        val waitsInApp = Regex("""appScope\.launch\s*\{\s*loadWhenRanked""")
        File("src/main/java/app/pokihelp").walk().filter { it.extension == "kt" }.forEach { f -> assertFalse(f.path, waitsInApp.containsMatchIn(f.readText())) }
    }

    /** Each call of [name] in [text], from its name to the matching closing parenthesis. */
    private fun callsOf(text: String, name: String): List<String> = Regex(Regex.escape(name) + """\(""").findAll(text).map { m ->
        var depth = 0
        var end = m.range.last
        while (end < text.length) { if (text[end] == '(') depth++ else if (text[end] == ')' && --depth == 0) break; end++ }
        text.substring(m.range.first, (end + 1).coerceAtMost(text.length))
    }.toList()

    @Test fun top50LoadsAtMostOncePerSpeciesPerDay() = runBlocking {
        val r = repo()
        r.refreshLive(true)
        val vm = CalcViewModel(data, flowOf(app.pokihelp.core.data.BattleFormat.DOUBLES), usage = r.bestUsageFlow(data, 50), loadSets = { d -> r.loadLiveSets(d, data, 50) }, work = Dispatchers.Unconfined)
        withTimeout(5_000) { vm.state.first { it?.usage?.live == true } }
        repeat(3) { r.loadLiveSets(true, data, 50) } // the calc and the Speed tool opened again
        r.loadLiveSets(true, data) // a team page: its 20 are already held
        assertEquals(50, battleRequests())
        assertEquals(50, fetched.filter { "/battle/" in it }.distinct().size)
        val again = repo() // a restart the same day: the disk cache answers
        again.refreshLive(true)
        again.loadLiveSets(true, data, 50)
        assertEquals(50, battleRequests())
        assertTrue(again.bestUsage(true, data, 50).live)
        assertTrue(vm.state.value!!.metaSpeed!!.total == 50)
    }

    /** Each migrated surface, read through its own function, with live data stale (over 7 days) or offline. */
    @Test fun everySurfaceFallsBackToSmogonWhenStaleOrOffline() = runBlocking {
        online = false
        val offline = repo(tmp.root.resolve("offline"))
        offline.refreshLive(true)
        offline.loadLiveSets(true, data, 50)
        online = true
        val stale = liveRepo()
        clock = builtAt + 8 * 24 * 3_600_000L
        for (r in listOf(offline, stale)) {
            val best = r.bestUsage(true, data, 50)
            assertFalse(best.live)
            assertEquals(smogonFormat, best.format)
            assertEquals("Smogon", best.label)
            val surfaces = mapOf<String, String?>(
                "calc" to buildState(defaultInputs(data).let { it.copy(field = it.field.copy(doubles = true)) }, data, usage = BestUsagePair(best, best)).meta?.source,
                "counter" to buildCounterState(data, CounterChoice("garchomp", null), emptyList(), true, emptyList(), best).sourceLabel,
                "sheet" to sheetContent(Team("t", "Mine", listOf(TeamSlot("garchomp"))), data, true, best, MassCalcs.create(), false, true, "", "").cheat?.source,
                "source line" to bestSourceText(best),
            )
            assertEquals("Smogon, Nov 2026", surfaces["calc"])
            assertEquals("Smogon", surfaces["counter"])
            for (k in listOf("sheet", "source line")) assertTrue(k, surfaces[k]!!.startsWith("Smogon · "))
            assertEquals(listOf("pelipper", "garchomp"), itemUsers(best.format!!, "lifeorb", data).map { it.species.id })
            assertEquals(Nature.ADAMANT, buildCounterState(data, CounterChoice("garchomp", null), emptyList(), true, emptyList(), best).build!!.nature)
            assertTrue(metaNow(data, smogon, null, true, null, movers = r.liveMovers(true))?.movers.orEmpty().none { it.mover!!.places })
        }
        assertNull(stale.liveNow(true)) // over 7 days old: not shown
    }
}
