package app.pokihelp.feature.datastatus

import app.pokihelp.core.designsystem.components.StatusTone
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 3: Data status rows are one status line each, the details behind a tap, the explainers behind the "?". */
class DataStatusRowsTest {
    private val hour = 3_600_000L
    private val now = 1_798_286_400_000L

    @Test fun summaryIsTheWordAndTheAge() {
        assertEquals("Live · Fetched 3 h ago", sourceSummary(SourceStatus("Live rankings · Doubles", SourceState.LIVE, listOf("Built 25 Dec 2026 · Fetched 3 h ago", "Ranks only"))))
        assertEquals("Built in · Nov 2026", sourceSummary(SourceStatus("Smogon usage file", SourceState.BUILT_IN, listOf("Smogon · Reg M-C · Nov 2026", "Built into this version of the app"))))
        assertEquals("Not loaded", sourceSummary(SourceStatus("Live rankings · Singles", SourceState.NONE, listOf("Nothing fetched yet. The Smogon file is shown until it arrives."))))
        assertEquals("Too old", sourceSummary(SourceStatus("x", SourceState.OLD, emptyList())))
    }

    @Test fun tonesFollowTheOneStatusSet() {
        assertEquals(StatusTone.GOOD, sourceTone(SourceState.LIVE))
        assertEquals(StatusTone.BAD, sourceTone(SourceState.OLD))
        for (s in listOf(SourceState.SAVED, SourceState.BUILT_IN, SourceState.NONE)) assertEquals(StatusTone.NEUTRAL, sourceTone(s))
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
        assertTrue("HelpInTopBar(DATA_STATUS_HELP)" in screen)
        assertFalse("PixelIcons.info" in screen)
        assertFalse("PixelIcons.warn" in screen)
    }
}
