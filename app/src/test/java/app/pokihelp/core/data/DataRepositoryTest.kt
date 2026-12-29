package app.pokihelp.core.data

import app.pokihelp.TestData
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DataRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var dir: File
    private var clock = 1_000_000_000L
    private var served: String? = null
    private var fetchCount = 0

    private fun json(version: Long) = GameJson.encodeToString(GameData.serializer(), TestData.data().copy(dataVersion = version))
    private val bundledV1 = json(100)

    /** The data version of every copy load() fully parsed, in order. */
    private val parsed = mutableListOf<Long>()

    private fun repo() = DataRepository(
        bundled = { bundledV1.byteInputStream() }, dir = dir,
        fetcher = { fetchCount++; served }, url = "https://example.test/champions.json",
        now = { clock }, minLegal = 1,
        parse = { input -> parseGameData(input).also { parsed += it.dataVersion } },
    )

    @Before fun setUp() { dir = tmp.newFolder("data") }

    @Test fun loadsBundledWhenNothingDownloaded() {
        assertEquals(100L, repo().load().dataVersion)
    }

    @Test fun newerUpdateIsAcceptedPersistedAndPublished() = runTest {
        val r = repo(); r.load()
        served = json(200)
        assertEquals(UpdateResult.UPDATED, r.checkForUpdate())
        assertEquals(200L, r.data.value!!.dataVersion)
        assertEquals(200L, repo().load().dataVersion)   // survives restart
    }

    /** Settings: Check data says there is newer data, Load puts it in use. */
    @Test fun aFoundUpdateWaitsForLoad() = runTest {
        val r = repo(); r.load()
        served = json(200)
        assertEquals(UpdateResult.UP_TO_DATE, r.findUpdate())
        assertEquals(200L, r.found.value)
        assertEquals("nothing changes before Load", 100L, r.data.value!!.dataVersion)
        assertEquals(100L, repo().load().dataVersion)
        assertEquals(UpdateResult.UPDATED, r.loadFound())
        assertEquals(200L, r.data.value!!.dataVersion)
        assertEquals(null, r.found.value)
        assertEquals(200L, repo().load().dataVersion)
    }

    @Test fun nothingFoundLeavesNothingToLoad() = runTest {
        val r = repo(); r.load()
        served = json(100)
        assertEquals(UpdateResult.UP_TO_DATE, r.findUpdate())
        assertEquals(null, r.found.value)
        assertEquals(UpdateResult.UP_TO_DATE, r.loadFound())
        served = null
        assertEquals(UpdateResult.FAILED, r.findUpdate())
    }

    @Test fun theAutomaticCheckStillLoadsAtOnce() = runTest {
        val r = repo(); r.load()
        served = json(200); r.findUpdate()
        assertEquals(UpdateResult.UPDATED, r.checkForUpdate(force = true))
        assertEquals(null, r.found.value)
    }

    @Test fun olderOrSameVersionIsIgnored() = runTest {
        val r = repo(); r.load()
        served = json(100)
        assertEquals(UpdateResult.UP_TO_DATE, r.checkForUpdate())
        served = json(50)
        assertEquals(UpdateResult.UP_TO_DATE, r.checkForUpdate(force = true))
        assertEquals(100L, r.data.value!!.dataVersion)
    }

    @Test fun corruptOrInvalidUpdateFailsAndKeepsCurrent() = runTest {
        val r = repo(); r.load()
        served = "{not json"
        assertEquals(UpdateResult.FAILED, r.checkForUpdate())
        served = GameJson.encodeToString(GameData.serializer(), TestData.data().copy(dataVersion = 300, schemaVersion = 9))
        assertEquals(UpdateResult.FAILED, r.checkForUpdate(force = true))
        assertEquals(100L, r.data.value!!.dataVersion)
        assertEquals(100L, repo().load().dataVersion)
    }

    @Test fun networkFailureFails() = runTest {
        val r = repo(); r.load()
        served = null
        assertEquals(UpdateResult.FAILED, r.checkForUpdate())
    }

    @Test fun offlineCheckDoesNotStartTheInterval() = runTest {
        val r = repo(); r.load()
        served = null // opened offline
        assertEquals(UpdateResult.FAILED, r.checkForUpdate())
        served = json(200) // back online a minute later
        clock += 60_000
        assertEquals(UpdateResult.UPDATED, r.checkForUpdate())
        assertEquals(2, fetchCount)
    }

    @Test fun invalidDownloadDoesNotStartTheInterval() = runTest {
        val r = repo(); r.load()
        served = "{not json"
        assertEquals(UpdateResult.FAILED, r.checkForUpdate())
        served = json(200)
        assertEquals(UpdateResult.UPDATED, r.checkForUpdate())
    }

    @Test fun throttlesToSixHoursUnlessForced() = runTest {
        val r = repo(); r.load()
        served = json(100)
        r.checkForUpdate()
        assertEquals(UpdateResult.SKIPPED_RECENT, r.checkForUpdate())
        assertEquals(1, fetchCount)
        assertEquals(UpdateResult.UP_TO_DATE, r.checkForUpdate(force = true))
        clock += DataRepository.CHECK_INTERVAL_MS
        assertEquals(UpdateResult.UP_TO_DATE, r.checkForUpdate())
        assertEquals(3, fetchCount)
    }

    @Test fun futureLastCheckDoesNotSkip() = runTest {
        File(dir, "last_check.txt").writeText((clock + 10 * DataRepository.CHECK_INTERVAL_MS).toString())
        val r = repo(); r.load()
        served = json(100)
        assertEquals(UpdateResult.UP_TO_DATE, r.checkForUpdate())
    }

    @Test fun corruptDownloadedFileFallsBackToBundled() {
        File(dir, "champions.json").writeText("garbage")
        assertEquals(100L, repo().load().dataVersion)
    }

    @Test fun bundledNewerThanDownloadedWins() {
        File(dir, "champions.json").writeText(json(50))
        assertEquals(100L, repo().load().dataVersion)
    }

    @Test fun schemaOneFileParsesButBundledWins() {
        // A file saved by an older app: schema 1, no weights or move flags. It must not crash, and must not replace the bundled copy.
        val old = json(500).replace("\"schemaVersion\":2", "\"schemaVersion\":1").replace(Regex(",\"(weightkg|flags|recoil|secondary|willCrit|fling)\":[^,}]+"), "")
        assertEquals(1, parseGameData(old).schemaVersion)
        File(dir, "champions.json").writeText(old)
        assertEquals(100L, repo().load().dataVersion)
    }

    @Test fun fetcherExceptionFailsAndKeepsCurrent() = runTest {
        val r = DataRepository(
            bundled = { bundledV1.byteInputStream() }, dir = dir,
            fetcher = { throw RuntimeException("boom") }, url = "https://example.test/champions.json",
            now = { clock }, minLegal = 1,
        )
        r.load()
        assertEquals(UpdateResult.FAILED, r.checkForUpdate())
        assertEquals(100L, r.data.value!!.dataVersion)
    }

    @Test fun writeFailureFailsAndKeepsExistingDownloadedFile() = runTest {
        File(dir, "champions.json").writeText(json(150))
        val r = repo(); r.load()
        assertEquals(150L, r.data.value!!.dataVersion)
        File(dir, "champions.json.tmp").mkdir()   // makes writing the temp file throw
        served = json(200)
        assertEquals(UpdateResult.FAILED, r.checkForUpdate())
        assertEquals(150L, r.data.value!!.dataVersion)
        assertEquals(150L, repo().load().dataVersion)
    }

    @Test fun concurrentChecksDoNotCollide() = runTest {
        val gate = java.util.concurrent.CountDownLatch(2)
        val r = DataRepository(
            bundled = { bundledV1.byteInputStream() }, dir = dir,
            // Both callers meet here if the repository lets them overlap; with a lock the wait just times out.
            fetcher = { gate.countDown(); gate.await(300, java.util.concurrent.TimeUnit.MILLISECONDS); json(200) },
            url = "https://example.test/champions.json", now = { clock }, minLegal = 1,
        )
        r.load()
        val results = listOf(async { r.checkForUpdate(force = true) }, async { r.checkForUpdate(force = true) }).awaitAll()
        assertEquals(listOf(UpdateResult.UPDATED, UpdateResult.UP_TO_DATE), results.sortedBy { it.ordinal })
    }

    // 0.20 speed item 2: each copy's dataVersion is read first, and only the copy that wins is fully parsed.

    @Test fun bundledWinningParsesOnlyTheBundledCopy() {
        File(dir, "champions.json").writeText(json(50))
        assertEquals(100L, repo().load().dataVersion)
        assertEquals(listOf(100L), parsed)
    }

    @Test fun sameVersionDownloadParsesOnlyTheBundledCopy() {
        File(dir, "champions.json").writeText(json(100))
        assertEquals(100L, repo().load().dataVersion)
        assertEquals(listOf(100L), parsed)
    }

    @Test fun newerDownloadWinningParsesOnlyTheDownload() {
        File(dir, "champions.json").writeText(json(200))
        assertEquals(200L, repo().load().dataVersion)
        assertEquals(listOf(200L), parsed)
    }

    @Test fun nothingDownloadedParsesTheBundledCopyOnce() {
        assertEquals(100L, repo().load().dataVersion)
        assertEquals(listOf(100L), parsed)
    }

    @Test fun newerButInvalidDownloadFallsBackToBundled() {
        // It claims a newer version but fails the checks (unknown schema): the bundled copy is still used.
        File(dir, "champions.json").writeText(GameJson.encodeToString(GameData.serializer(), TestData.data().copy(dataVersion = 300, schemaVersion = 9)))
        assertEquals(100L, repo().load().dataVersion)
        assertEquals(listOf(300L, 100L), parsed)
    }

    @Test fun downloadCutOffAfterItsVersionFallsBackToBundled() {
        // The version can be read but the rest is missing: the full parse decides, and fails.
        val full = json(200)
        File(dir, "champions.json").writeText(full.substring(0, full.indexOf("\"species\"")))
        assertEquals(100L, repo().load().dataVersion)
    }

    @Test fun loadIsDoneOncePerRepository() {
        File(dir, "champions.json").writeText(json(200))
        val r = repo()
        val first = r.load()
        assertSame(first, r.load())
        assertEquals(listOf(200L), parsed)
    }

    @Test fun bundledCopyWithNoReadableVersionStillLoads() {
        // A bundled file the quick read cannot answer for (an escaped key) is parsed in full, as before.
        val r = DataRepository(
            bundled = { bundledV1.replace("\"dataVersion\":100", "\"data\\u0056ersion\":100").byteInputStream() }, dir = dir,
            fetcher = { null }, url = "https://example.test/champions.json", now = { clock }, minLegal = 1,
        )
        File(dir, "champions.json").writeText(json(200))
        assertEquals(200L, r.load().dataVersion)
    }
}
