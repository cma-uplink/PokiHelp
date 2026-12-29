package app.pokihelp.feature.datastatus

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import app.pokihelp.feature.settings.RowMark

/** Wave 3: Data status rows are one status line each, the details behind a tap, the explainers behind the "?". */
class DataStatusRowsTest {
    private val hour = 3_600_000L
    private val now = 1_798_286_400_000L

    @Test fun marksFollowTheOneStatusSet() {
        assertEquals(RowMark.Good, stateMark(SourceState.LIVE))
        assertEquals(RowMark.Look, stateMark(SourceState.OLD))
        assertEquals(RowMark.Missing, stateMark(SourceState.NONE))
        for (s in listOf(SourceState.SAVED, SourceState.BUILT_IN)) assertEquals(RowMark.Plain, stateMark(s))
    }

    /** Under Try again while it is off: only when, the reason is in the words before it. */
    @Test fun aHeldBackRetrySaysWhenItMaySend() {
        assertEquals("Next check in 21 h.", liveRetryWait(LiveRetry.FetchedToday(21 * hour)))
        assertEquals("Next try in 25 min.", liveRetryWait(LiveRetry.BackingOff(25 * 60_000L)))
        assertEquals(null, liveRetryWait(LiveRetry.Allowed))
    }

    @Test fun theFilesRowIsOneLineAndTheAutoCheckGoesToHelp() {
        assertEquals("Checked 1 h ago", filesCheckedShort(now - 5 * hour, now - hour, now))
        assertEquals("Not checked yet", filesCheckedShort(null, null, now))
        assertTrue(AUTO_CHECK_NOTE in DATA_STATUS_HELP.lines)
    }

    @Test fun retryResultsReadTheSameOnBothScreens() {
        assertEquals("Fetched just now.", liveRetryResult(ok = true, fetchedNow = true, gateAfter = LiveRetry.Allowed))
        assertEquals("Nothing new to fetch.", liveRetryResult(ok = true, fetchedNow = false, gateAfter = LiveRetry.Allowed))
        assertEquals("Couldn't reach the live data. Next try in 25 min.", liveRetryResult(false, false, LiveRetry.BackingOff(25 * 60_000L)))
        assertEquals("Couldn't reach the live data.", liveRetryResult(false, false, LiveRetry.Allowed))
    }

    @Test fun noOpenParagraphOrBlueInfoOnThePage() {
        val screen = File("src/main/java/app/pokihelp/feature/datastatus/DataStatusScreen.kt").readText()
        assertTrue("help = DATA_STATUS_HELP" in screen)
        assertFalse("PixelIcons.info" in screen)
        assertFalse("PixelIcons.warn" in screen)
    }
}
