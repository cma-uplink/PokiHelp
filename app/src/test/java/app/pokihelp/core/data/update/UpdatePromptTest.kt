package app.pokihelp.core.data.update

import org.junit.Assert.*
import org.junit.Test

class UpdatePromptTest {
    private fun rel(code: Int) = AppRelease("x", code, "", "p")
    private val now = 10 * UPDATE_LATER_MS
    // "Later" was tapped on 1800 unless a test says otherwise: it holds back only that version.
    private fun show(last: Long? = null, skipped: Int? = null, latest: AppRelease? = rel(1800), current: Int = 1700, at: Long = now, laterCode: Int? = 1800) =
        shouldShowUpdateDialog(at, last, skipped, latest, current, laterCode)

    @Test fun firstTimeShows() = assertTrue(show())
    @Test fun withinThreeDaysHides() = assertFalse(show(last = now - UPDATE_LATER_MS + 1))
    @Test fun exactlyThreeDaysShows() = assertTrue(show(last = now - UPDATE_LATER_MS))
    @Test fun clockSetBackCountsAsDue() = assertTrue(show(last = now + 5 * UPDATE_LATER_MS))
    @Test fun skippedVersionHides() = assertFalse(show(skipped = 1800))
    @Test fun newerThanSkippedShows() = assertTrue(show(skipped = 1700, latest = rel(1801)))
    @Test fun notNewerHides() {
        assertFalse(show(latest = rel(1700)))
        assertFalse(show(latest = rel(1600)))
    }
    @Test fun nullLatestHides() = assertFalse(show(latest = null))

    /** Owner, 0.19.1: a new version shows once on the next launch, even when "Later" was tapped on an older one days ago. */
    @Test fun laterOnAnOlderVersionDoesNotHoldBackANewOne() {
        assertTrue(show(last = now - 1, latest = rel(1801), laterCode = 1800))
        assertTrue(show(last = now - 1, latest = rel(1801), laterCode = null)) // a "Later" saved before 0.19.2 names no version
        assertFalse(show(last = now - 1, latest = rel(1801), laterCode = 1801))
    }

    @Test fun notifyOncePerVersion() {
        assertTrue(shouldNotifyUpdate(rel(1800), 1700, null, null))
        assertFalse(shouldNotifyUpdate(rel(1800), 1700, null, 1800))
        assertTrue(shouldNotifyUpdate(rel(1801), 1700, null, 1800))
    }
    @Test fun notifySkippedAndNewerAfterSkip() {
        assertFalse(shouldNotifyUpdate(rel(1800), 1700, 1800, null))
        assertTrue(shouldNotifyUpdate(rel(1801), 1700, 1800, null))
        assertFalse(shouldNotifyUpdate(rel(1700), 1700, null, null))
        assertFalse(shouldNotifyUpdate(null, 1700, null, null))
    }
}
