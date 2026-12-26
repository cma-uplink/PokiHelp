package app.pokihelp.feature.datastatus

import app.pokihelp.core.data.meta.LiveCacheInfo
import org.junit.Assert.assertEquals
import org.junit.Test

/** Wave 3 item 18: the app fetches only its format's live ladder, so the other one says when it loads. */
class LiveSinglesStatusTest {
    private val now = 1_798_286_400_000L

    @Test fun theOtherFormatSaysWhenItLoads() {
        val s = liveRankingsStatus("Singles", null, now, selected = false)
        assertEquals(SourceState.NONE, s.state)
        assertEquals(listOf("Loads when you choose Singles as the format, or now with Try again.", "Until then Singles uses the Smogon file."), s.lines)
        assertEquals(s.lines, liveRankingsStatus("Singles", LiveCacheInfo(null, null, 0, null), now, selected = false).lines)
    }

    @Test fun theAppsOwnFormatKeepsItsWaitingLine() {
        assertEquals(listOf("Nothing fetched yet. The Smogon file is shown until it arrives."), liveRankingsStatus("Doubles", null, now).lines)
    }

    @Test fun aFetchedOtherFormatShowsItsAgeAsBefore() {
        val hour = 3_600_000L
        val s = liveRankingsStatus("Singles", LiveCacheInfo(now - 3 * hour, now - 10 * hour, 0, null), now, selected = false)
        assertEquals(SourceState.LIVE, s.state)
    }
}
