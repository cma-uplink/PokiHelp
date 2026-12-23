package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Fetcher
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BattleDataSource
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaRepository
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.feature.teams.mostUsedFor
import app.pokihelp.releaseMain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileNotFoundException
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList

/** The member sheet asks for its own species' live sets when it opens: once a day, only that species, quietly. */
@OptIn(ExperimentalCoroutinesApi::class)
class SheetLiveFetchTest {
    @get:Rule val tmp = TemporaryFolder()
    private val data = RealData.data
    private val builtAt = Instant.parse("2026-12-22T01:21:37.862Z").toEpochMilli()
    private var clock = builtAt + 3_600_000L
    private val app = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() { app.cancel(); releaseMain() }

    private val garchomp = javaClass.getResource("/battledata/battle-doubles-garchomp.json")!!.readText()

    /** 60 ladder ids the data knows, Garchomp first. */
    private val ladder: List<String> = (listOf("garchomp") + data.species.filter { !it.isMega && it.id != "garchomp" && Regex("[a-z0-9]+").matches(it.id) }.map { it.id }).take(60)
    private val rankings = """{"generatedAt": "2026-12-22T01:21:37.862Z", "format": "Doubles", "rankings": [""" +
        ladder.mapIndexed { i, id -> """{"position": ${i + 1}, "showdownId": "$id"}""" }.joinToString(", ") + "]}"

    private val fetched = CopyOnWriteArrayList<String>()
    private var online = true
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
    /** The loader hands the request to the app's scope, which may still be running when it returns. */
    private suspend fun settle() = app.coroutineContext[Job]!!.children.toList().forEach { it.join() }
    private fun battleRequests() = fetched.count { "/battle/" in it }

    private val off = data.species.first { !it.isMega && it.id !in ladder && it.learnset.isNotEmpty() }
    private val smogonFormat = format(
        mon("garchomp", 2, 0.30, moves = listOf(Share("earthquake", 0.9))),
        mon(off.id, 4, 0.1, moves = listOf(Share(off.learnset.first(), 0.5))),
    ).copy(month = "2026-11")
    private val smogon = MetaFixtures.usageFile(doubles = smogonFormat)

    private fun repo(store: File = tmp.root.resolve("battledata")) = MetaRepository(
        bundled = { n -> if (n == "usage.json") GameJson.encodeToString(UsageFile.serializer(), smogon) else throw FileNotFoundException(n) },
        dir = tmp.root.resolve("meta"), fetcher = { null }, baseUrl = "https://example.test/data", now = { clock },
        live = BattleDataSource(fetcher, store, { clock }, { data }),
    ).apply { load() }

    private val credit = "Battle data provided by Pokémon Champions Battle Data · updated 22 Dec 2026"

    @Test fun openingASheetAsksForThatSpeciesOnlyOncePerDay() = runBlocking {
        val r = repo(); r.refreshLive(true); fetched.clear()
        val load = sheetSetLoader(r, app)
        load(true, listOf("garchomp")); settle(); load(true, listOf("garchomp")); settle() // opened, closed, opened again
        assertEquals(listOf("garchomp"), fetched.filter { "/battle/" in it }.map { it.substringAfterLast('/') })
        val again = repo(); again.refreshLive(true); sheetSetLoader(again, app)(true, listOf("garchomp")); settle() // restart, same day
        assertEquals(1, battleRequests())
        assertEquals(credit, mostUsedFor(TeamSlot("garchomp"), again.liveNow(true), smogon, true, data)!!.second)
    }

    @Test fun aSpeciesOffTheLadderAsksNothingAndUsesSmogon() = runBlocking {
        val r = repo(); r.refreshLive(true); fetched.clear()
        sheetSetLoader(r, app)(true, listOf(off.id)); settle()
        assertEquals(0, battleRequests())
        assertFalse(mostUsedFor(TeamSlot(off.id), r.liveNow(true), smogon, true, data)!!.first.live)
    }

    @Test fun offlineFallsBackSilently() = runBlocking {
        val r = repo(); r.refreshLive(true); fetched.clear()
        online = false
        sheetSetLoader(r, app)(true, listOf("garchomp")); settle() // no throw
        assertEquals("Smogon · Reg M-D · Nov 2026", mostUsedFor(TeamSlot("garchomp"), r.liveNow(true), smogon, true, data)!!.second)
    }

    @Test fun aClosedSheetStopsWaiting() = runBlocking {
        val r = repo() // no ranks yet
        val job = launch(Dispatchers.Unconfined) { sheetSetLoader(r, app)(true, listOf("garchomp")) }
        job.cancel() // the sheet closed before ranks came
        r.refreshLive(true); settle()
        assertEquals(0, battleRequests())
    }

    @Test fun idsAreTheBattleFormThenTheTeamForm() {
        assertEquals(listOf("golurkmega", "golurk"), sheetSetIds(data, TeamSlot("golurk", item = "golurkite")))
        assertEquals(listOf("golurk"), sheetSetIds(data, TeamSlot("golurk")))
        assertEquals(emptyList<String>(), sheetSetIds(data, TeamSlot()))
    }
}
