package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.UpdateResult
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.feature.datastatus.LiveRetry
import app.pokihelp.releaseMain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Wave 3 item 11: the Usage tab's "live ranks not loaded" notice retries inline, under Data status's limits. */
class FallbackRetryTest {
    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = releaseMain()

    private fun vm(gate: () -> LiveRetry, retry: (Boolean) -> Boolean, sent: MutableList<Boolean>, fresh: Boolean = true) = MetaViewModel(
        RealData.data, flowOf(null), flowOf(null), flowOf(BattleFormat.DOUBLES), flowOf(TeamsState(emptyList())), flowOf(emptyMap()), { emptyFlow() },
        { UpdateResult.UP_TO_DATE }, { true }, { }, { null }, { _, _ -> }, { "id" }, work = Dispatchers.Unconfined,
        liveGate = { gate() }, retryLive = { d -> sent += d; retry(d) }, fetchedJustNow = { fresh },
    )

    @Test fun theNoticeIsOneLineWithNoDetour() {
        assertFalse("Tap ?" in LIVE_FALLBACK_NOTE)
        assertFalse("\n" in LIVE_FALLBACK_NOTE)
        assertEquals("Retry", RETRY)
    }

    @Test fun retrySendsOnlyWhenTheGateAllowsIt() {
        val sent = mutableListOf<Boolean>()
        val held = vm({ LiveRetry.BackingOff(25 * 60_000L) }, { true }, sent)
        held.readFallbackGate(true)
        assertFalse(held.fallbackRetry.value.allowed)
        assertEquals("The last try failed. Next try in 25 min.", held.fallbackRetry.value.note)
        held.onFallbackRetry(true)
        assertTrue(sent.isEmpty()) // a held-back tap sends nothing
        val fetchedToday = vm({ LiveRetry.FetchedToday(3_600_000L) }, { true }, sent)
        fetchedToday.onFallbackRetry(false)
        assertTrue(sent.isEmpty())
        assertEquals("Fetched once today. Next check in 1 h.", fetchedToday.fallbackRetry.value.note)
    }

    @Test fun anAllowedRetrySendsOnceAndSaysHowItEnded() {
        val sent = mutableListOf<Boolean>()
        var gate: LiveRetry = LiveRetry.Allowed
        val v = vm({ gate }, { gate = LiveRetry.FetchedToday(86_400_000L); true }, sent)
        v.readFallbackGate(true)
        assertTrue(v.fallbackRetry.value.allowed)
        assertNull(v.fallbackRetry.value.note)
        v.onFallbackRetry(true)
        assertEquals(listOf(true), sent)
        assertEquals("Fetched just now.", v.fallbackRetry.value.note)
        assertFalse(v.fallbackRetry.value.allowed) // fetched today: the next one waits, as on Data status
    }

    @Test fun aPullAsksForLiveRanksOnlyWithinTheirLimits() {
        val sent = mutableListOf<Boolean>()
        val held = vm({ LiveRetry.FetchedToday(3_600_000L) }, { true }, sent)
        val said = mutableListOf<MetaMessage>()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        scope.launch { held.messages.collect { said += it } }
        held.onRefresh()
        assertTrue(sent.isEmpty()) // once a day holds for the pull too
        assertEquals(listOf("Already the newest"), said.map { it.text })
        assertFalse(held.refreshing.value)
        val failed = vm({ LiveRetry.Allowed }, { false }, sent)
        scope.launch { failed.messages.collect { said += it } }
        failed.onRefresh()
        assertEquals(listOf(true), sent)
        assertEquals(ResultKind.Failure, said.last().kind)
        scope.cancel()
    }

    @Test fun aPullSaysWhatItBrought() {
        fun said(day: String? = null, files: UpdateResult = UpdateResult.UP_TO_DATE, gate: LiveRetry? = LiveRetry.Allowed, live: Boolean? = true) = refreshMessage(day, files, gate, live, null)
        assertEquals("Loaded ${dateText("2026-12-26")}", said(day = "2026-12-26").text)
        assertEquals(ResultKind.Failure, said(files = UpdateResult.FAILED).kind)
        assertEquals("The last try failed. Next try in 25 min.", said(gate = LiveRetry.BackingOff(25 * 60_000L), live = null).text)
        assertEquals("Already the newest", said().text)
    }

    @Test fun aFailedRetrySaysWhenItMayTryAgain() {
        val sent = mutableListOf<Boolean>()
        var gate: LiveRetry = LiveRetry.Allowed
        val v = vm({ gate }, { gate = LiveRetry.BackingOff(60 * 60_000L); false }, sent, fresh = false)
        v.onFallbackRetry(true)
        assertEquals("Couldn't reach the live data. Next try in 1 h.", v.fallbackRetry.value.note)
    }
}
