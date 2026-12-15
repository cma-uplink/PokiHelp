package app.pokihelp.core.data.sprites

import app.pokihelp.TestData
import app.pokihelp.core.data.GameData
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class SpriteDownloaderTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var store: SpriteStore
    private val netFlow = MutableStateFlow(NetworkKind.Unmetered)
    private var net: NetworkKind
        get() = netFlow.value
        set(v) { netFlow.value = v }
    private val network = object : NetworkCheck {
        override fun current() = netFlow.value
        override fun changes() = netFlow
    }
    private val urls = mutableListOf<String>()
    private var inFlight = 0
    private var maxInFlight = 0
    private var answer: (String) -> SpriteFetch = { SpriteFetch.Body(PNG) }
    private var onCall: (Int) -> Unit = {}

    /** Every request takes 10ms of virtual time; records order and how many run at once. */
    private val fetcher = SpriteFetcher { url ->
        urls += url
        onCall(urls.size)
        inFlight++
        maxInFlight = maxOf(maxInFlight, inFlight)
        try { delay(10); answer(url) } finally { inFlight-- }
    }

    private val two = TestData.data(listOf(TestData.garchomp, TestData.gardevoir)) // 8 pictures
    private val five = TestData.data() // 5 species, 20 pictures

    @Before fun setUp() { store = SpriteStore(tmp.newFolder("sprites")) }

    private fun TestScope.downloader() = SpriteDownloader(store, fetcher, network, StandardTestDispatcher(testScheduler))

    @Test fun automaticRunWaitsForUnmetered() = runTest {
        net = NetworkKind.Metered
        val d = downloader()
        d.pass(two, manual = false)
        assertEquals(0, urls.size)
        assertEquals(SpriteProgress(saved = 0, total = 8, bytes = 0, running = false), d.progress.value)
    }

    @Test fun downloadNowMayUseMeteredButNeedsANetwork() = runTest {
        val d = downloader()
        net = NetworkKind.None
        d.pass(two, manual = true)
        assertEquals(0, urls.size)
        net = NetworkKind.Metered
        d.pass(two, manual = true)
        assertEquals(8, urls.size)
        assertEquals(SpriteProgress(8, 8, 8L * PNG.size, running = false), d.progress.value)
    }

    @Test fun smallPixelSetsComeFirst() = runTest {
        downloader().pass(two, manual = false)
        val ids = listOf("garchomp", "gardevoir")
        assertEquals(SpriteSet.entries.filter { it.onlyIfMissing == null }.flatMap { set -> ids.map(set::url) }, urls)
    }

    @Test fun atMostTwoInFlight() = runTest {
        downloader().pass(five, manual = false)
        assertEquals(20, urls.size)
        assertEquals(MAX_IN_FLIGHT, maxInFlight)
    }

    @Test fun only404IsRecordedMissing() = runTest {
        answer = { url ->
            when (url) {
                SpriteSet.Gen5.url("garchomp") -> SpriteFetch.NotFound
                SpriteSet.Gen5.url("gardevoir") -> SpriteFetch.Failed
                else -> SpriteFetch.Body(PNG)
            }
        }
        val d = downloader()
        d.pass(two, manual = false)
        assertEquals(setOf("garchomp"), store.missingIds(SpriteSet.Gen5))
        assertTrue(store.savedIds(SpriteSet.Gen5).isEmpty())
        // The same pass's second round asks for the 404'd form's ani still (a PNG answer is refused: not a GIF).
        assertEquals(SpriteSet.Ani.url("garchomp"), urls.last())
        assertEquals(7, d.progress.value.saved) // 6 saved + 1 missing count as done; the ani still is still to fetch
        urls.clear()
        answer = { url -> SpriteFetch.Body(if (url.endsWith(".gif")) "GIF89a".toByteArray() else PNG) }
        d.pass(two, manual = false)
        // Resumed: the failures are retried on a later pass, the 404 is not.
        assertEquals(listOf(SpriteSet.Gen5.url("gardevoir"), SpriteSet.Ani.url("garchomp")), urls)
        assertEquals(setOf("garchomp"), store.savedIds(SpriteSet.Ani))
        assertEquals(9, d.progress.value.saved)
    }

    @Test fun progressStartsFromWhatIsAlreadyDone() = runTest {
        store.save(SpriteSet.Gen5, "garchomp", PNG)
        store.recordMissing(SpriteSet.HomeShiny, "gardevoir")
        val d = downloader()
        net = NetworkKind.None
        d.pass(two, manual = false)
        assertEquals(SpriteProgress(2, 8, PNG.size.toLong(), running = false), d.progress.value)
        net = NetworkKind.Unmetered
        d.pass(two, manual = false)
        assertEquals(6, urls.size)
        assertEquals(SpriteProgress(8, 8, 7L * PNG.size, running = false), d.progress.value)
    }

    @Test fun stopsQuietlyWhenTheNetworkDrops() = runTest {
        onCall = { if (it == 3) net = NetworkKind.None }
        val d = downloader()
        d.pass(five, manual = false)
        assertTrue("${urls.size} requests", urls.size in 3..4)
        assertFalse(d.progress.value.running)
    }

    @Test fun stopsAfterFailuresInARow() = runTest {
        answer = { SpriteFetch.Failed }
        val d = downloader()
        d.pass(five, manual = false)
        assertTrue("${urls.size} requests", urls.size >= MAX_FAILURES_IN_A_ROW)
        assertTrue("${urls.size} requests", urls.size <= MAX_FAILURES_IN_A_ROW + 1)
        assertFalse(d.progress.value.running)
    }

    @Test fun cancellingStopsWithoutHalfFiles() = runTest {
        val d = downloader()
        val job = launch { d.pass(five, manual = false) }
        advanceTimeBy(15) // two finished at 10ms, two more in flight
        assertTrue(d.progress.value.running)
        job.cancel()
        advanceUntilIdle()
        assertEquals(4, urls.size)
        assertEquals(2, SpriteSet.entries.sumOf { store.savedIds(it).size })
        assertFalse(d.progress.value.running)
        assertTrue(tmp.root.walk().none { it.name.endsWith(".part") })
    }

    @Test fun newSpeciesAndDownloadNowStartPasses() = runTest {
        net = NetworkKind.Metered
        val d = downloader()
        val data = MutableStateFlow<GameData?>(null)
        val job = launch { d.runInBackground(data) }
        data.value = TestData.data(listOf(TestData.garchomp))
        advanceUntilIdle()
        assertEquals(0, urls.size) // automatic run on a metered network
        d.downloadNow()
        advanceUntilIdle()
        assertEquals(4, urls.size) // Download now ignores the unmetered rule
        net = NetworkKind.Unmetered
        data.value = two
        advanceUntilIdle()
        assertEquals(8, urls.size) // a data update: only the new species' four pictures
        assertEquals(SpriteProgress(8, 8, 8L * PNG.size, running = false), d.progress.value)
        job.cancel()
    }

    @Test fun downloadNowOverrideLastsOneRun() = runTest {
        net = NetworkKind.Metered
        val d = downloader()
        val data = MutableStateFlow<GameData?>(TestData.data(listOf(TestData.garchomp)))
        val job = launch { d.runInBackground(data) }
        d.downloadNow()
        advanceUntilIdle()
        assertEquals(4, urls.size)
        data.value = two
        advanceUntilIdle()
        assertEquals(4, urls.size) // the data change is an automatic run again, still metered
        job.cancel()
    }

    @Test fun twoCollectorsNeverOverlapPasses() = runTest {
        val d = downloader()
        var fetchedWhileNotRunning = 0
        answer = { if (!d.progress.value.running) fetchedWhileNotRunning++; SpriteFetch.Body(PNG) }
        val data = MutableStateFlow<GameData?>(two)
        val old = launch { d.runInBackground(data) }
        advanceTimeBy(15) // the old activity's pass is mid-run when the new activity starts collecting
        val new = launch { d.runInBackground(data) }
        advanceUntilIdle()
        assertEquals(8, urls.size)
        assertEquals(urls.distinct(), urls) // no picture is fetched twice
        assertEquals(0, fetchedWhileNotRunning)
        assertEquals(SpriteProgress(8, 8, 8L * PNG.size, running = false), d.progress.value)
        old.cancel()
        new.cancel()
    }

    @Test fun blockedPassStartsWhenWifiArrives() = runTest {
        net = NetworkKind.Metered
        val d = downloader()
        val job = launch { d.runInBackground(MutableStateFlow(TestData.data(listOf(TestData.garchomp)))) }
        advanceUntilIdle()
        assertEquals(0, urls.size)
        net = NetworkKind.Unmetered // no data change, no tap
        advanceUntilIdle()
        assertEquals(4, urls.size)
        job.cancel()
    }

    @Test fun standInBaseFormsAreDownloadedToo() {
        val data = TestData.data(listOf(TestData.garchomp, TestData.garchompMega.copy(spriteId = "darkrai-mega")))
        assertEquals(listOf("garchomp", "darkrai-mega", "darkrai"), neededIds(data)) // Darkrai itself is not in the data
    }

    @Test fun aGen5404GetsItsAniStillInTheSamePass() = runTest {
        answer = { url ->
            when {
                url == SpriteSet.Gen5.url("garchomp") -> SpriteFetch.NotFound
                url.endsWith(".gif") -> SpriteFetch.Body("GIF89a".toByteArray())
                else -> SpriteFetch.Body(PNG)
            }
        }
        val d = downloader()
        d.pass(two, manual = false)
        assertEquals(setOf("garchomp"), store.savedIds(SpriteSet.Ani))
        assertEquals(SpriteProgress(9, 9, 7L * PNG.size + 6, running = false), d.progress.value)
    }

    @Test fun startsByItselfWithNoScreenAndResumesAfterAnInterruption() = runTest {
        val d = downloader()
        val data = MutableStateFlow<GameData?>(five) // first launch: no tap, no screen, unmetered
        val run = launch { d.runInBackground(data) }
        advanceTimeBy(15)
        run.cancel() // the process dies mid-run
        advanceUntilIdle()
        val saved = SpriteSet.entries.flatMap { set -> store.savedIds(set).map(set::url) }.toSet()
        assertTrue(saved.size in 1 until 20)
        urls.clear()
        val again = launch { d.runInBackground(data) } // next launch
        advanceUntilIdle()
        assertTrue(urls.none { it in saved }) // nothing saved is fetched again
        assertEquals(20 - saved.size, urls.size)
        assertEquals(SpriteProgress(20, 20, 20L * PNG.size, running = false), d.progress.value)
        again.cancel()
    }
}
