package app.pokihelp.core.data.sprites

import app.pokihelp.TestData
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.art.OwnSprites
import app.pokihelp.core.domain.Sprites
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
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
    private val netFlow = MutableStateFlow(NetworkState(NetworkKind.Unmetered, validated = true))
    private var net: NetworkKind
        get() = netFlow.value.kind
        set(v) { netFlow.value = NetworkState(v, validated = v != NetworkKind.None) }
    private val network = object : NetworkCheck {
        override fun current() = netFlow.value
        override fun changes() = netFlow
    }
    private val known = SpriteSet.Gen5.url(KNOWN_ID)
    /** Every request but the known file's, which is counted in [knownAsked]. */
    private val urls = mutableListOf<String>()
    private var knownAsked = 0
    private var inFlight = 0
    private var maxInFlight = 0
    private val picture: (String) -> SpriteFetch = { SpriteFetch.Body(if (it.endsWith(".gif")) GIF else PNG) }
    private var answer: (String) -> SpriteFetch = picture
    private var knownAnswer: () -> SpriteFetch = { SpriteFetch.Body(PNG) }
    private var onCall: (Int) -> Unit = {}
    private var clock = 1_000_000_000_000L

    /** Every request takes 10ms of virtual time; records order and how many run at once. */
    private val fetcher = SpriteFetcher { url ->
        if (url == known) { knownAsked++; return@SpriteFetcher knownAnswer() }
        urls += url
        onCall(urls.size)
        inFlight++
        maxInFlight = maxOf(maxInFlight, inFlight)
        try { delay(10); answer(url) } finally { inFlight-- }
    }

    private val one = TestData.data(listOf(TestData.garchomp))
    private val two = TestData.data(listOf(TestData.garchomp, TestData.gardevoir)) // 4 pixel sprites, 8 with HOME
    private val five = TestData.data().let { d -> d.copy(species = d.species.filter { OwnSprites.baseOf(it.spriteId) == null }) }
    private val fiveForms get() = neededIds(five).size
    private val open = MutableStateFlow(true)

    @Before fun setUp() { store = SpriteStore(tmp.newFolder("sprites")) }

    private fun TestScope.downloader() = SpriteDownloader(store, fetcher, network, StandardTestDispatcher(testScheduler)) { clock }

    /** Opens the app, then leaves it: a pass that stops waits for the app to come back instead of retrying on the test clock. */
    private fun TestScope.start(d: SpriteDownloader, data: Flow<GameData?>): Job {
        open.value = true
        return backgroundScope.launch { d.runInBackground(data, open) }.also { runCurrent(); open.value = false }
    }

    /** Long enough for any pass here to finish; background jobs don't count for advanceUntilIdle. */
    private fun TestScope.settle() = advanceTimeBy(5_000)

    private fun savedCount() = SpriteSet.entries.sumOf { store.savedIds(it).size }

    // ---- What is downloaded ----

    @Test fun automaticRunSavesPixelSpritesOnlyAndDownloadNowTheRest() = runTest {
        val d = downloader()
        assertEquals(PassEnd.Complete, d.pass(two, manual = false))
        assertEquals(listOf("garchomp", "gardevoir").let { ids -> ids.map(SpriteSet.Gen5::url) + ids.map(SpriteSet.Gen5Shiny::url) }, urls)
        assertEquals(SpriteProgress(4, 4, 4L * PNG.size, running = false, extraBytes = 4 * HOME_AVG_BYTES), d.progress.value)
        urls.clear()
        assertEquals(PassEnd.Complete, d.pass(two, manual = true))
        assertEquals(listOf("garchomp", "gardevoir").let { ids -> ids.map(SpriteSet.Home::url) + ids.map(SpriteSet.HomeShiny::url) }, urls)
        assertEquals(SpriteProgress(8, 8, 8L * PNG.size, running = false, extraBytes = 0), d.progress.value)
    }

    @Test fun aFormWithNoPixelSpriteGetsItsStandInsInTheSamePassAndTheTotalStays() = runTest {
        answer = { if (it == SpriteSet.Gen5.url("garchomp")) SpriteFetch.NotFound else picture(it) }
        val d = downloader()
        val totals = mutableSetOf<Int>()
        onCall = { totals += d.progress.value.total }
        assertEquals(PassEnd.Complete, d.pass(two, manual = false))
        // Its ani still comes before any shiny sprite; its HOME render last.
        assertEquals(
            listOf(
                SpriteSet.Gen5.url("garchomp"), SpriteSet.Gen5.url("gardevoir"), SpriteSet.Ani.url("garchomp"),
                SpriteSet.Gen5Shiny.url("garchomp"), SpriteSet.Gen5Shiny.url("gardevoir"), SpriteSet.Home.url("garchomp"),
            ), urls,
        )
        assertEquals(setOf(4), totals)
        assertEquals(4, d.progress.value.saved)
    }

    /** Showdown's HOME files for Floette-Eternal are its grey placeholder: never fetched, and never counted as left to do. */
    @Test fun aPlaceholderHomePictureIsNotDownloaded() = runTest {
        val d = downloader()
        assertEquals(PassEnd.Complete, d.pass(TestData.data(listOf(TestData.flabebe.copy(spriteId = "floette-eternal"))), manual = true))
        assertEquals(listOf(SpriteSet.Gen5.url("floette-eternal"), SpriteSet.Gen5Shiny.url("floette-eternal")), urls)
        assertEquals(SpriteProgress(4, 4, 2L * PNG.size, running = false, extraBytes = 0), d.progress.value)
    }

    /** The first-run offer's count is the total Download now's progress will show, before any pass has run. */
    @Test fun offerCountIsDownloadNowsTotal() = runTest {
        val data = TestData.data(listOf(TestData.garchomp, TestData.garchompMega.copy(spriteId = "darkrai-mega")))
        assertEquals(12, offlinePictureCount(data)) // 3 forms (Darkrai drawn for the Mega stand-in) x gen5, shiny, HOME, HOME shiny
        val d = downloader()
        d.pass(data, manual = true)
        assertEquals(offlinePictureCount(data), d.progress.value.total)
    }

    @Test fun standInBaseFormsAreDownloadedToo() {
        val data = TestData.data(listOf(TestData.garchomp, TestData.garchompMega.copy(spriteId = "darkrai-mega")))
        assertEquals(listOf("garchomp", "darkrai-mega", "darkrai"), neededIds(data)) // Darkrai itself is not in the data
    }

    @Test fun automaticRunWaitsForUnmetered() = runTest {
        net = NetworkKind.Metered
        val d = downloader()
        assertEquals(PassEnd.WaitingForWifi, d.pass(two, manual = false))
        assertEquals(0, urls.size)
        assertEquals(0 to 4, d.progress.value.let { it.saved to it.total })
        net = NetworkKind.None
        assertEquals(PassEnd.Stopped, d.pass(two, manual = true))
        assertEquals(0, urls.size)
    }

    @Test fun theSilentPassSendsTwoAndDownloadNowTen() = runTest {
        downloader().pass(forty, manual = false)
        assertEquals(MAX_IN_FLIGHT, maxInFlight)
        maxInFlight = 0
        downloader().pass(forty, manual = true)
        assertEquals(MAX_IN_FLIGHT_NOW, maxInFlight)
    }

    @Test fun cancellingStopsWithoutHalfFilesAndTheNextPassResumes() = runTest {
        val d = downloader()
        val job = launch { d.pass(five, manual = false) }
        advanceTimeBy(15) // two finished at 10ms, two more in flight
        assertTrue(d.progress.value.running)
        job.cancel()
        advanceUntilIdle()
        assertEquals(2, savedCount())
        assertFalse(d.progress.value.running)
        assertTrue(tmp.root.walk().none { it.name.endsWith(".part") })
        val saved = SpriteSet.entries.flatMap { set -> store.savedIds(set).map(set::url) }
        urls.clear()
        downloader().pass(five, manual = false) // the next launch
        assertTrue(urls.none { it in saved })
        assertEquals(fiveForms * 2 - 2, urls.size)
    }

    // ---- 1. A 404 is never permanent, and is only believed from Showdown ----

    @Test fun a404IsAskedAgainAfterAWeekOrADataUpdate() = runTest {
        answer = { if ("garchomp" in it) SpriteFetch.NotFound else picture(it) }
        val d = downloader()
        assertEquals(PassEnd.Complete, d.pass(one, manual = false))
        urls.clear()
        clock += RECHECK_MS - 1
        assertEquals(PassEnd.Complete, d.pass(one, manual = false))
        assertEquals(0, urls.size) // still remembered
        clock += 1
        d.pass(one, manual = false)
        assertEquals(6, urls.size) // a week: all six folders are asked again
        urls.clear()
        val updated = one.copy(dataVersion = one.dataVersion + 1)
        answer = picture // Showdown has added them
        assertEquals(PassEnd.Complete, d.pass(updated, manual = false))
        assertTrue(SpriteSet.Gen5.url("garchomp") in urls && SpriteSet.Gen5Shiny.url("garchomp") in urls)
        assertTrue("garchomp" in store.savedIds(SpriteSet.Gen5) && store.missingIds(SpriteSet.Gen5).isEmpty())
        assertFalse(Sprites.isGen5Missing(SpriteSet.Gen5.url("garchomp")))
    }

    @Test fun a404IsRecordedOnlyOnAValidatedNetworkWhereTheKnownFileLoads() = runTest {
        answer = { SpriteFetch.NotFound }
        fun recorded() = SpriteSet.entries.flatMap { store.missingIds(it) }
        // Some other server answers: the known file is missing too, or comes back as a sign-in page.
        for (bad in listOf(SpriteFetch.NotFound, SpriteFetch.Failed, SpriteFetch.Body("<html>".toByteArray()))) {
            knownAnswer = { bad }
            assertEquals(PassEnd.Stopped, downloader().pass(five, manual = false))
            assertEquals(emptyList<String>(), recorded())
        }
        knownAnswer = { SpriteFetch.Body(PNG) }
        netFlow.value = NetworkState(NetworkKind.Unmetered, validated = false)
        assertEquals(PassEnd.Stopped, downloader().pass(five, manual = false))
        assertEquals(emptyList<String>(), recorded())
        net = NetworkKind.Unmetered
        knownAsked = 0
        downloader().pass(two, manual = false)
        assertEquals(setOf("garchomp", "gardevoir"), store.missingIds(SpriteSet.Gen5))
        assertEquals(1, knownAsked) // once a pass
    }

    @Test fun a404DoesNotResetTheFailureCount() = runTest {
        // Every second answer is a real 404, the rest fail: the failures still add up to the cap.
        answer = { if (urls.size % 2 == 0) SpriteFetch.NotFound else SpriteFetch.Failed }
        assertEquals(PassEnd.Stopped, downloader().pass(TestData.data((1..40).map { TestData.garchomp.copy(id = "m$it", spriteId = "m$it") }), manual = false))
        assertTrue("${urls.size} requests", urls.size <= MAX_FAILURES_IN_A_ROW * 2 + MAX_IN_FLIGHT)
    }

    // ---- 2. A stopped pass starts again by itself ----

    @Test fun aStoppedPassRetriesAfterAGrowingDelayWhileOpen() = runTest {
        answer = { SpriteFetch.Failed }
        backgroundScope.launch { downloader().runInBackground(MutableStateFlow(five), open) }
        advanceTimeBy(1_000)
        val perPass = urls.size
        assertTrue("$perPass requests", perPass in MAX_FAILURES_IN_A_ROW..MAX_FAILURES_IN_A_ROW + 1)
        advanceTimeBy(FIRST_RETRY_MS)
        assertEquals(2 * perPass, urls.size)
        advanceTimeBy(FIRST_RETRY_MS) // the second wait is twice as long
        assertEquals(2 * perPass, urls.size)
        answer = picture
        advanceTimeBy(FIRST_RETRY_MS + 1_000)
        assertEquals(fiveForms * 2, savedCount())
    }

    @Test fun aStoppedPassRestartsOnReopening() = runTest {
        answer = { SpriteFetch.Failed }
        start(downloader(), MutableStateFlow(one))
        settle()
        answer = picture
        advanceTimeBy(MAX_RETRY_MS * 2) // left: no retries in the background
        assertEquals(0, savedCount())
        open.value = true
        advanceTimeBy(1_000)
        assertEquals(2, savedCount())
    }

    @Test fun aStoppedPassRestartsWhenTheNetworkBecomesValidated() = runTest {
        netFlow.value = NetworkState(NetworkKind.Unmetered, validated = false)
        answer = { SpriteFetch.Failed }
        start(downloader(), MutableStateFlow(one))
        settle()
        assertEquals(0, savedCount())
        answer = picture
        net = NetworkKind.Unmetered // signed in: same network, now validated
        settle()
        assertEquals(2, savedCount())
    }

    @Test fun startsWhenWifiArrivesAndAfterADataUpdate() = runTest {
        net = NetworkKind.Metered
        val data = MutableStateFlow<GameData?>(null)
        start(downloader(), data)
        data.value = one
        settle()
        assertEquals(0, urls.size)
        net = NetworkKind.Unmetered // no data change, no tap
        settle()
        assertEquals(2, urls.size)
        data.value = two
        settle()
        assertEquals(4, urls.size) // only the new form's two sprites
        assertEquals(urls.distinct(), urls)
    }

    // ---- 3. Download now stays manual until its pass finishes ----

    @Test fun downloadNowSurvivesANetworkChangeUntilItsPassFinishes() = runTest {
        net = NetworkKind.Metered
        val d = downloader()
        val data = MutableStateFlow<GameData?>(two)
        start(d, data)
        d.downloadNow()
        advanceTimeBy(15)
        assertEquals(2, savedCount())
        net = NetworkKind.None // drops mid-pass, then mobile data comes back
        settle()
        net = NetworkKind.Metered
        settle()
        assertEquals(8, savedCount()) // still the full set, still on mobile data
        data.value = five
        settle()
        assertEquals(8, savedCount()) // finished: the next pass is automatic again and waits for Wi-Fi
    }

    // ---- 4. Starts with the app on screen; an error never escapes ----

    @Test fun nothingRunsUntilTheAppFirstOpens() = runTest {
        open.value = false
        backgroundScope.launch { downloader().runInBackground(MutableStateFlow(one), open) }
        advanceTimeBy(60_000)
        assertEquals(0, urls.size)
        open.value = true
        advanceTimeBy(1_000)
        assertEquals(2, savedCount())
    }

    @Test fun anUnexpectedErrorStopsThePassNotTheApp() = runTest {
        answer = { error("boom") }
        val job = launch { downloader().runInBackground(MutableStateFlow(one), open) }
        advanceTimeBy(1_000)
        assertTrue(job.isActive)
        answer = picture
        advanceTimeBy(FIRST_RETRY_MS)
        assertEquals(2, savedCount())
        job.cancel()
    }

    // ---- 5. Phone networks (0.16.0 on LTE: 835 to 840 in 2 minutes) ----

    private val forty = TestData.data((1..40).map { TestData.garchomp.copy(id = "m$it", spriteId = "m$it") })

    /**
     * The crawl: a weak signal drops a few requests in a row, so the pass stops at the failure cap. A pass that saved pictures
     * used to double the wait anyway (30 s, 60 s, 2 min ... 30 min), so the pictures came in short bursts between ever longer
     * waits. Now a pass that saved something tries again soon and the wait starts over.
     */
    @Test fun shortDropsOnAPhoneNetworkDoNotGrowTheWait() = runTest {
        // Every 12 requests, 6 fail in a row (past the cap, with both workers) and the other 6 load.
        answer = { url -> if ((urls.size - 1) % 12 < MAX_FAILURES_IN_A_ROW + 1) SpriteFetch.Failed else picture(url) }
        backgroundScope.launch { downloader().runInBackground(MutableStateFlow(forty), open) }
        advanceTimeBy(3 * 60_000L)
        assertEquals(80, savedCount())
    }

    @Test fun aPassThatSavedNothingStillBacksOff() = runTest {
        answer = { SpriteFetch.Failed }
        backgroundScope.launch { downloader().runInBackground(MutableStateFlow(forty), open) }
        advanceTimeBy(1_000)
        val perPass = urls.size
        advanceTimeBy(QUICK_RETRY_MS * 2)
        assertEquals(perPass, urls.size) // not the quick retry: nothing loaded
    }

    /** A server that lets one request through per pass gets the usual growing wait, not a retry every 5 s. */
    @Test fun aPassThatSavedOnlyAFewPicturesDoesNotRetryQuickly() = runTest {
        // One answer in six loads. With two in flight a pass saves two (one lands after the other worker stopped), then stops.
        var answered = 0
        answer = { url -> if (answered++ % (MAX_FAILURES_IN_A_ROW + 1) == 0) picture(url) else SpriteFetch.Failed }
        backgroundScope.launch { downloader().runInBackground(MutableStateFlow(forty), open) }
        advanceTimeBy(60_000)
        // Passes at 0 s and 30 s only (the next wait is 60 s); a retry every 5 s would have made about a dozen passes.
        assertEquals(4, savedCount())
    }

    /** On mobile data the automatic pass waits for a network change, not on a timer. */
    @Test fun waitingForWifiDoesNotLoopOnATimer() = runTest {
        net = NetworkKind.Metered
        backgroundScope.launch { downloader().runInBackground(MutableStateFlow(two), open) }
        advanceTimeBy(1_000)
        val loops = Sprites.retries.value
        advanceTimeBy(MAX_RETRY_MS * 2)
        assertEquals(loops, Sprites.retries.value)
        net = NetworkKind.Unmetered
        settle()
        assertEquals(4, savedCount())
    }

    @Test fun theAutomaticPassOnMobileDataSaysItIsWaitingForWifi() = runTest {
        net = NetworkKind.Metered
        val d = downloader()
        assertEquals(PassEnd.WaitingForWifi, d.pass(two, manual = false))
        assertEquals(0, urls.size)
        assertTrue(d.progress.value.waitingForWifi)
        assertTrue(d.progress.value.metered)
        d.pass(two, manual = true) // Download now uses mobile data, and says so
        assertFalse(d.progress.value.waitingForWifi)
        assertTrue(d.progress.value.metered)
        net = NetworkKind.Unmetered
        d.pass(five, manual = false)
        assertFalse(d.progress.value.waitingForWifi || d.progress.value.metered)
    }

    @Test fun stopEndsThePassUntilDownloadNow() = runTest {
        val d = downloader()
        backgroundScope.launch { d.runInBackground(MutableStateFlow(forty), open) }
        d.downloadNow()
        advanceTimeBy(15) // ten saved, ten in flight
        assertTrue(d.progress.value.running)
        d.stop()
        advanceTimeBy(MAX_RETRY_MS * 2)
        assertEquals(MAX_IN_FLIGHT_NOW, savedCount()) // in-flight calls were cancelled, nothing ran after
        assertFalse(d.progress.value.running)
        d.downloadNow()
        settle()
        assertEquals(40 * 4, savedCount())
    }

    @Test fun downloadNowCarriesOnAfterTheAppWasClosed() = runTest {
        val d = downloader()
        val app = backgroundScope.launch { d.runInBackground(MutableStateFlow(forty), open) }
        d.downloadNow()
        advanceTimeBy(15)
        app.cancel() // closed halfway
        runCurrent()
        val before = savedCount()
        assertTrue("$before", before in 1 until 40 * 4)
        net = NetworkKind.Metered // also away from Wi-Fi: it was asked for
        backgroundScope.launch { downloader().runInBackground(MutableStateFlow(forty), open) }
        settle()
        assertEquals(40 * 4, savedCount())
        assertFalse(store.askedForAll) // done: nothing left to remember
    }

    @Test fun aStoppedDownloadNowStaysStoppedAfterTheAppWasClosed() = runTest {
        net = NetworkKind.Metered
        val d = downloader()
        val app = backgroundScope.launch { d.runInBackground(MutableStateFlow(forty), open) }
        d.downloadNow()
        advanceTimeBy(15)
        assertTrue(store.askedForAll)
        d.stop()
        runCurrent()
        app.cancel()
        val before = savedCount()
        backgroundScope.launch { downloader().runInBackground(MutableStateFlow(forty), open) }
        settle()
        assertEquals(before, savedCount())
    }

    @Test fun stopHoldsUntilTheAppOpensAgain() = runTest {
        val d = downloader()
        backgroundScope.launch { d.runInBackground(MutableStateFlow(five), open) }
        advanceTimeBy(15)
        d.stop()
        settle()
        assertEquals(2, savedCount())
        open.value = false
        runCurrent()
        open.value = true
        settle()
        assertEquals(fiveForms * 2, savedCount())
    }

    /** Bytes per second over the running pass, for the time left; nothing until a second has passed, and 0 once it stops. */
    @Test fun speedIsMeasuredWhileRunning() = runTest {
        val many = TestData.data((1..200).map { TestData.garchomp.copy(id = "m$it", spriteId = "m$it") })
        val d = SpriteDownloader(store, fetcher, network, StandardTestDispatcher(testScheduler), ticks = { testScheduler.currentTime }) { clock }
        val job = launch { d.pass(many, manual = false) }
        advanceTimeBy(500)
        assertEquals(0L, d.progress.value.bytesPerSec)
        advanceTimeBy(1_000)
        // Two 12-byte files every 10 ms.
        assertEquals(2_400.0, d.progress.value.bytesPerSec.toDouble(), 100.0)
        job.join()
        assertEquals(0L, d.progress.value.bytesPerSec)
    }
}
