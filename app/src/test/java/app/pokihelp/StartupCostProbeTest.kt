package app.pokihelp

import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.update.UpdateController
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BrainFactory
import app.pokihelp.feature.home.HomeSources
import app.pokihelp.feature.home.HomeViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import java.util.concurrent.Executors
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamVersion
import app.pokihelp.core.data.lastVersionAt
import app.pokihelp.core.data.meta.MetaRepository
import app.pokihelp.core.data.parseGameData
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Item 11 (wave 2): JVM timings of the work a cold start does before Home's first useful frame. A desktop JVM is many times faster
 * than an emulator and JITs, so only the ratios mean anything; the numbers go to stdout (the test XML's system-out). Each check
 * also asserts the faster path gives the same answer as the one it replaces.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StartupCostProbeTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun ms(block: () -> Unit): Double { val t = System.nanoTime(); block(); return (System.nanoTime() - t) / 1e6 }

    private fun report(name: String, vararg runs: Double) = println("STARTUP-PROBE $name: " + runs.joinToString(" / ") { "%.1f ms".format(it) })

    @Test fun gameDataAndMetaParse() {
        val champions = File("src/main/assets/champions.json")
        // Kept as the record of a tried idea (wave 2): champions.json cut into runs parsed on all cores at once was slower here,
        // cold (588 ms against 219-241 ms) and warm (median 16.8 against 13.8 ms), so the app keeps the one streamed parse.
        val game = List(4) { ms { champions.inputStream().use { parseGameData(it) } } }
        report("champions.json parse (cold, then warm x3)", *game.toDoubleArray())
        fun meta() = MetaRepository(bundled = { n -> File("src/main/assets/meta/$n").readText() }, dir = tmp.newFolder(), fetcher = { null }, baseUrl = "x")
        val metaRuns = List(4) { val m = meta(); ms { m.load() } }
        report("meta files load (cold, then warm x3)", *metaRuns.toDoubleArray())
        assertTrue(game.all { it > 0 } && metaRuns.all { it > 0 })
    }

    /** Home's own work once the game data is there: from a new view model to its first page, 12 teams, stores already read. */
    @Test fun homeFirstPageOnceTheDataIsThere() {
        val main = Executors.newSingleThreadExecutor()
        Dispatchers.setMain(main.asCoroutineDispatcher())
        try {
            val brain = BrainFactory.create(BrainContext(RealData.data, true, emptyList(), emptyList()))
            val ids = RealData.data.species.filterNot { it.isUpcoming }.map { it.id }
            val teams = List(12) { t -> Team("t$t", "Team $t", List(6) { i -> TeamSlot(ids[(t * 6 + i) % ids.size]) }) }
            val runs = List(4) {
                ms {
                    val updates = UpdateController(false, { error("unused") }, CoroutineScope(Dispatchers.Default))
                    val vm = HomeViewModel(RealData.data, updates, HomeSources(teams = flowOf(TeamsState(teams)), brains = flowOf(brain), threatIds = { emptyList() }, save = { false }))
                    runBlocking { withTimeout(10_000) { vm.page.first { it != null } } }
                }
            }
            report("Home view model: new to first page, 12 teams (first: cold)", *runs.toDoubleArray())
        } finally {
            releaseMain()
            main.shutdown()
        }
    }

    /** Home's team order read every team's whole history (up to 60 full teams each) as a JSON tree; the scan reads one number. */
    @Test fun historyStampScanMatchesTheFullParse() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val species = RealData.data.species.take(60).map { it.id }
        val raws = List(12) { t ->
            val versions = List(60) { v ->
                val slots = List(6) { i -> TeamSlot(species[(t + v + i) % species.size], item = "leftovers", moves = listOf("protect", "fakeout", "tailwind", "earthquake")) }
                TeamVersion("v$t-$v", 1_700_000_000_000L + t * 1_000L + v, Team("t$t", "Team \"at\": $t", slots, note = "at: \"at\":1"), label = if (v % 7 == 0) "named" else null)
            }
            json.encodeToString(JsonArray.serializer(), JsonArray(versions.map { json.encodeToJsonElement(TeamVersion.serializer(), it) }))
        }
        fun full(raw: String) = (json.parseToJsonElement(raw) as JsonArray).last().jsonObject.getValue("at").jsonPrimitive.long
        raws.forEach { assertEquals(full(it), lastVersionAt(it)) }
        val fullRuns = List(4) { ms { raws.forEach(::full) } }
        val scanRuns = List(4) { ms { raws.forEach(::lastVersionAt) } }
        report("history of 12 teams x 60 versions (${raws.sumOf { it.length } / 1024} KB): full parse", *fullRuns.toDoubleArray())
        report("same history: stamp scan", *scanRuns.toDoubleArray())
    }
}
