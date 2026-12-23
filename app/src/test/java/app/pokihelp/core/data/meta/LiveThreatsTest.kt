package app.pokihelp.core.data.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.Fetcher
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.asFoes
import app.pokihelp.feature.teams.page.foesLabel
import app.pokihelp.feature.teams.page.topSetNote
import app.pokihelp.feature.teams.prefillBuild
import app.pokihelp.feature.teams.defaultBuild
import app.pokihelp.feature.teams.usageMon
import app.pokihelp.feature.teams.DEFAULT_BUILD_NOTE
import app.pokihelp.feature.teams.page.LIVE_SET_NOTE
import app.pokihelp.feature.teams.page.LIVE_GUESS_NOTE
import app.pokihelp.feature.teams.page.foeNote
import app.pokihelp.feature.teams.page.speedFoesNote
import app.pokihelp.feature.teams.page.topFoe
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileNotFoundException
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList

/** The threat list and its sets come from the live ladder when it is shown, and from the Smogon file otherwise, never both. */
class LiveThreatsTest {
    @get:Rule val tmp = TemporaryFolder()
    private val data = RealData.data
    private val samples = SampleRepository { File("src/main/assets/sample/$it").readText() }
    private val builtAt = Instant.parse("2026-12-22T01:21:37.862Z").toEpochMilli() // the rankings fixture's generatedAt
    private var clock = builtAt + 3_600_000L

    private fun fixture(name: String) = javaClass.getResource("/battledata/$name")!!.readText()
    private val rankings = fixture("rankings-doubles.json")
    private val garchomp = fixture("battle-doubles-garchomp.json")
    /** The ladder's ids in rank order, as the fixture lists them. */
    private val ladder = Regex("\"showdownId\": \"([a-z0-9]+)\"").findAll(rankings).map { it.groupValues[1] }.toList()

    private val fetched = CopyOnWriteArrayList<String>()
    private var online = true
    private var failing: Set<String> = emptySet()
    /** Garchomp's recorded sets answer for every species, under that species' id; [failing] ids get no answer. */
    private val fetcher = Fetcher { url ->
        fetched += url
        val id = url.substringAfterLast('/')
        // The failing answer waits until the 4 permits are all out (itself and 3 others), so those 3 sets always arrive and the back-off
        // written by this failure cannot race ahead of them.
        if ("/battle/Doubles/" in url && id in failing) withTimeoutOrNull(5_000) { while (battleRequests() < 4) yield() }
        when {
            !online -> null
            url.endsWith("/rankings?format=Doubles") -> rankings
            "/battle/Doubles/" in url && id !in failing -> garchomp.replace("\"showdownId\": \"garchomp\"", "\"showdownId\": \"$id\"")
            else -> null
        }
    }
    private fun battleRequests() = fetched.count { "/battle/" in it }

    private val smogonFormat = format(
        mon("incineroar", 1, 0.40), mon("garchomp", 2, 0.30, spreads = listOf(SpreadShare("Jolly:0/32/2/0/0/32", 0.4))), mon("pelipper", 3, 0.20),
    ).copy(month = "2026-11")
    private val smogon = MetaFixtures.usageFile(doubles = smogonFormat)

    private fun repo(store: File = tmp.root.resolve("battledata")) = MetaRepository(
        bundled = { n -> if (n == "usage.json") GameJson.encodeToString(UsageFile.serializer(), smogon) else throw FileNotFoundException(n) },
        dir = tmp.root.resolve("meta"), fetcher = { null }, baseUrl = "https://example.test/data", now = { clock },
        live = BattleDataSource(fetcher, store, { clock }, { data }),
    ).apply { load() }

    private val smogonIds = listOf("incineroar", "garchomp", "pelipper")

    private fun assertSmogon(t: TopThreats) {
        assertEquals(smogonIds, t.ids)
        assertEquals("Smogon", t.label)
        assertNull(t.updated)
        assertEquals(smogonFormat, t.format)
        assertTrue(foesLabel(t.asFoes()), foesLabel(t.asFoes()).startsWith("Top 3 · Smogon"))
    }

    @Test fun liveThreatsComeFromLadderRanks() = runBlocking {
        val r = repo()
        r.refreshLive(true)
        r.loadLiveSets(true, data)
        val t = r.topThreats(true, data, samples)
        assertEquals(ladder.filter { it in data.speciesById }.take(TOP_THREATS), t.ids)
        assertEquals(TOP_THREATS, t.ids.size)
        assertEquals(BATTLE_DATA_NAME, t.label)
        assertEquals("2026-12-22", t.updated)
        // By rank, not by list order, and only Pokémon the data knows.
        val shuffled = format(mon("heatran", 3, 0.0), mon("notamon", 1, 0.0), mon("rillaboom", 1, 0.0), mon("sneasler", 2, 0.0))
        assertEquals(listOf("rillaboom", "sneasler"), liveThreatIds(shuffled, data, 2))
    }

    @Test fun liveThreatSetUsesMostCommonChoices() = runBlocking {
        val r = repo()
        r.refreshLive(true)
        r.loadLiveSets(true, data)
        val stored = r.liveNow(true)!!.format.pokemon.first { it.id == "garchomp" }
        assertEquals(Share("jolly", 0.375), stored.natures.first()) // held apart, as the API lists them
        assertEquals(SpShare(listOf(2, 32, 0, 0, 0, 32), 0.325), stored.statPoints.first())
        assertTrue(stored.spreads.isEmpty()) // the data layer pairs nothing
        val (slot, fromUsage) = prefillBuild(data, "garchomp", r.topThreats(true, data, samples).format)!!
        assertTrue(fromUsage)
        assertEquals("lifeorb", slot.item)
        assertEquals("roughskin", slot.ability)
        assertEquals(Nature.JOLLY, slot.nature)
        assertEquals(Stats(2, 32, 0, 0, 0, 32), slot.sp)
        assertEquals(listOf("protect", "dragonclaw", "rockslide", "stompingtantrum"), slot.moves)
    }

    @Test fun missingSpreadFallsBackToSmogonSet() {
        val chomp = mon("garchomp", 1, 0.0, null, moves = listOf(Share("earthquake", 0.9)))
        val smogonChomp = smogonFormat.pokemon.first { it.id == "garchomp" }
        fun natureAndSp(m: UsageMon) = app.pokihelp.core.data.meta.topSet(m, data)!!.let { it.nature to it.sp }
        // Natures but no SP rows, or SP rows but no natures: the species' Smogon spread.
        val natureOnly = chomp.copy(natures = listOf(Share("modest", 0.6)))
        assertEquals(Nature.JOLLY to Stats(0, 32, 2, 0, 0, 32), natureAndSp(liveSetMon(natureOnly, smogonChomp, data)))
        val spOnly = chomp.copy(statPoints = listOf(SpShare(listOf(2, 0, 0, 32, 0, 32), 0.5)))
        assertEquals(Nature.JOLLY to Stats(0, 32, 2, 0, 0, 32), natureAndSp(liveSetMon(spOnly, smogonChomp, data)))
        // No Smogon set either: the app's default threat spread (a + nature and 32 SP on the better attack, 32 Speed, 2 HP).
        assertEquals(Nature.ADAMANT to Stats(2, 32, 0, 0, 0, 32), natureAndSp(liveSetMon(natureOnly, null, data)))
        // Both present: the most common of each, paired.
        val both = chomp.copy(natures = listOf(Share("adamant", 0.2), Share("modest", 0.6)), statPoints = listOf(SpShare(listOf(2, 0, 0, 32, 0, 32), 0.5)))
        assertEquals(Nature.MODEST to Stats(2, 0, 0, 32, 0, 32), natureAndSp(liveSetMon(both, smogonChomp, data)))
    }

    @Test fun staleOrOfflineUsesSmogonThreats() = runBlocking {
        online = false
        val offline = repo(tmp.root.resolve("offline"))
        assertFalse(offline.refreshLive(true))
        offline.loadLiveSets(true, data)
        assertSmogon(offline.topThreats(true, data, samples))
        assertEquals(0, battleRequests())
        online = true
        val r = repo()
        r.refreshLive(true)
        r.loadLiveSets(true, data)
        assertTrue(r.topThreats(true, data, samples).updated != null)
        clock = builtAt + 8 * 24 * 3_600_000L // the site built it over 7 days ago
        assertSmogon(r.topThreats(true, data, samples))
    }

    @Test fun noMixedSourcesInOneList() = runBlocking {
        failing = setOf("heatran") // one of the top 20 never answers
        val r = repo()
        r.refreshLive(true)
        r.loadLiveSets(true, data)
        assertTrue(r.liveNow(true)!!.format.pokemon.any { it.moves.isNotEmpty() }) // some live sets did arrive
        assertSmogon(r.topThreats(true, data, samples)) // still the whole Smogon list, under its label
        // With every set there, every foe and every set is the ladder's.
        val all = r.liveNow(true)!!.let { l -> l.copy(format = l.format.copy(pokemon = l.format.pokemon.map { it.copy(moves = listOf(Share("protect", 0.5))) })) }
        val u = liveUsage(all, smogonFormat, data)!!
        val ids = liveThreatIds(u.format!!, data)
        assertEquals(ladder.filter { it in data.speciesById }.take(TOP_THREATS), ids)
        assertTrue(u.format.format.startsWith("championsbattledata"))
        assertTrue(ids.all { id -> u.format.pokemon.first { it.id == id }.rank == ladder.filter { it in data.speciesById }.indexOf(id) + 1 })
    }

    @Test fun threatsFetchDetailsOncePerSpeciesPerDay() = runBlocking {
        val r = repo()
        r.refreshLive(true)
        repeat(2) { r.loadLiveSets(true, data) } // the Threats tab opened twice
        repeat(3) { r.loadLiveSets(true, data); r.cachedLiveThreats(true, data) } // three teams graded, on their pages and on Home
        assertEquals(TOP_THREATS, battleRequests())
        assertEquals(TOP_THREATS, fetched.filter { "/battle/" in it }.distinct().size)
        // The app restarts the same day: the cache on disk answers.
        val again = repo()
        again.refreshLive(true)
        again.loadLiveSets(true, data)
        assertEquals(TOP_THREATS, battleRequests())
        assertTrue(again.topThreats(true, data, samples).updated != null)
    }

    @Test fun homeGradeDoesNotFetch() = runBlocking {
        val r = repo()
        r.refreshLive(true)
        fetched.clear()
        assertNull(r.cachedLiveThreats(true, data)) // nothing cached: Home falls back
        assertSmogon(r.topThreats(true, data, samples))
        assertEquals(0, fetched.size)
        // Sets a threat surface cached earlier today serve Home after a restart, still without a request.
        r.loadLiveSets(true, data)
        val restarted = repo()
        restarted.refreshLive(true)
        fetched.clear()
        val home = restarted.cachedLiveThreats(true, data)!!
        assertEquals("2026-12-22", home.updated)
        assertEquals(TOP_THREATS, home.ids.size)
        assertEquals(0, fetched.size)
    }

    @Test fun bestUsageIsLiveWithItsSetsElseSmogon() = runBlocking {
        val r = repo()
        assertEquals(BestUsage(smogonFormat, "Smogon", url = smogon.sourceUrl), r.bestUsage(true, data)) // no live ranks yet
        r.refreshLive(true)
        assertEquals(BestUsage(smogonFormat, "Smogon", url = smogon.sourceUrl), r.bestUsage(true, data)) // ranks, but no sets yet: never mixed
        fetched.clear()
        assertEquals(BestUsage(smogonFormat, "Smogon", url = smogon.sourceUrl), r.cachedBestUsage(true, data)) // nothing cached, and no request
        assertEquals(0, fetched.size)
        r.loadLiveSets(true, data)
        val best = r.bestUsage(true, data)
        assertTrue(best.live)
        assertEquals(BATTLE_DATA_NAME, best.label)
        assertEquals("2026-12-22", best.updated)
        assertTrue(best.format!!.rankOnly)
        // Every species with sets carries its paired spread, ready for topSet: the same sets for every consumer.
        val chomp = best.format.pokemon.first { it.id == "garchomp" }
        assertEquals(listOf("JOLLY:2/32/0/0/0/32"), chomp.spreads.map { it.spread })
        assertEquals(Nature.JOLLY, topSet(chomp, data)!!.nature)
        assertEquals(best, r.cachedBestUsage(true, data))
        // The sample file keeps its label, so consumers can still say "Sample".
        val sample = MetaRepository(
            bundled = { n -> if (n == "usage.json") GameJson.encodeToString(UsageFile.serializer(), MetaFixtures.usageFile(label = SAMPLE_LABEL, doubles = smogonFormat)) else throw FileNotFoundException(n) },
            dir = tmp.root.resolve("meta-sample"), fetcher = { null }, baseUrl = "https://example.test/data", now = { clock },
        ).apply { load() }
        assertEquals(BestUsage(smogonFormat, SAMPLE_LABEL, url = smogon.sourceUrl), sample.bestUsage(true, data))
        assertNull(sample.topThreats(true, data, samples).label) // the threat list still reads the sample file as "no real usage"
    }

    @Test fun againstLabelNamesSource() {
        val ids = ladder.filter { it in data.speciesById }.take(TOP_THREATS)
        val live = TopThreats(ids, format(), BATTLE_DATA_NAME, "2026-12-22").asFoes()
        assertEquals("Top 20 · Pokémon Champions Battle Data, updated 22 Dec 2026", foesLabel(live))
        assertEquals("Top 20 · Smogon, Nov 2026", foesLabel(Foes.Top(ids, "Smogon", smogonFormat)))
        assertEquals("Most common choices on the ladder", topSetNote(live))
        assertEquals("Most used set: Smogon, Nov 2026", topSetNote(Foes.Top(ids, "Smogon", smogonFormat)))
    }

    /** The ladder's known ids past the top list: ranked, but no sets were asked for. */
    private fun outsideTheList() = ladder.filter { it in data.speciesById }.drop(TOP_THREATS)

    @Test fun rankOnlyMonWithoutSetsIsNoUsageSet() = runBlocking {
        val r = repo()
        r.refreshLive(true)
        r.loadLiveSets(true, data)
        val best = r.bestUsage(true, data)
        assertTrue(best.live)
        val outside = outsideTheList().last() // about #30 on the ladder
        assertEquals(defaultBuild(data, data.speciesById.getValue(outside)) to false, prefillBuild(data, outside, best.format))
        // The rule holds on the bare ranks too: a rank alone is not a set.
        assertNull(usageMon(r.liveNow(true)!!.format, outside))
        assertTrue(best.format!!.pokemon.all(::hasSets)) // maths never sees a bare rank as a set
    }

    @Test fun damagePickOutsideTheListKeepsANonLadderNote() = runBlocking {
        val r = repo()
        r.refreshLive(true)
        r.loadLiveSets(true, data)
        val top = r.topThreats(true, data, samples).asFoes()
        val picked = topFoe(data, top, outsideTheList().first())!!
        assertFalse(picked.fromUsage)
        assertEquals(DEFAULT_BUILD_NOTE, foeNote(data, top, picked))
        assertEquals(LIVE_SET_NOTE, foeNote(data, top, topFoe(data, top, top.ids.first())!!)) // the recorded answer pairs a nature and SP
    }

    @Test fun fallbackSpreadIsNotCalledLadderChoices() {
        val chomp = mon("garchomp", 1, 0.0, null, moves = listOf(Share("earthquake", 0.9))).copy(natures = listOf(Share("jolly", 0.5))) // no SP rows
        val live = format(liveSetMon(chomp, null, data)).copy(rankOnly = true)
        val top = Foes.Top(listOf("garchomp"), BATTLE_DATA_NAME, live, updated = "2026-12-22")
        val foe = topFoe(data, top, "garchomp")!!
        assertTrue(foe.fromUsage)
        assertFalse(liveSpreadPaired(live.pokemon.first(), data))
        assertEquals(LIVE_GUESS_NOTE, foeNote(data, top, foe))
        assertTrue(speedFoesNote(data, top), "typical" in speedFoesNote(data, top))
        val paired = chomp.copy(statPoints = listOf(SpShare(listOf(2, 32, 0, 0, 0, 32), 0.4)))
        val pairedTop = top.copy(usage = format(liveSetMon(paired, null, data)).copy(rankOnly = true))
        assertEquals(LIVE_SET_NOTE, foeNote(data, pairedTop, topFoe(data, pairedTop, "garchomp")!!))
        assertEquals(" Foes use the most common choices on the ladder.", speedFoesNote(data, pairedTop))
    }

    @Test fun loadLiveSetsSaysWhetherLiveRanksWereThere() = runBlocking {
        val r = repo()
        assertFalse(r.loadLiveSets(true, data)) // no ranks yet: nothing could be asked
        assertEquals(0, battleRequests())
        r.refreshLive(true)
        assertTrue(r.loadLiveSets(true, data))
        assertTrue(r.loadLiveSets(true, data)) // all held: true, and nothing more is asked
        assertEquals(TOP_THREATS, battleRequests())
    }

    @Test fun outOfRangeNatureRowsAreDroppedNotTheSpecies() = runBlocking {
        val broken = garchomp.replace("\"percentage_value\": 37.5", "\"percentage_value\": 137.5") // Jolly over 100%
        assertTrue(broken != garchomp)
        val src = BattleDataSource({ url -> if (url.endsWith("/rankings?format=Doubles")) rankings else broken }, tmp.root.resolve("broken"), { clock }, { data })
        src.liveRankings(true)
        val chomp = src.details(true, "garchomp")!!
        assertFalse(chomp.natures.any { it.id == "jolly" })
        assertEquals("adamant", chomp.natures.first().id)
        assertEquals("protect", chomp.moves.first().id)
    }

    @Test fun summaryThreatsHeadlineNamesItsSource() {
        val ids = ladder.filter { it in data.speciesById }.take(3)
        val live = app.pokihelp.feature.teams.page.Foes.Top(ids, BATTLE_DATA_NAME, format(), updated = "2026-12-22")
        val slots = listOf(app.pokihelp.core.data.TeamSlot("garchomp", moves = listOf("earthquake", null, null, null)))
        val part = app.pokihelp.feature.teams.page.threatsPart(app.pokihelp.feature.teams.page.AnalysisInput(data, emptySet(), slots, true, null, live)) {}
        assertEquals("Top 3 · Pokémon Champions Battle Data, updated 22 Dec 2026", app.pokihelp.feature.teams.page.threatsHeadline(part, noMoves = false).source)
    }
}
