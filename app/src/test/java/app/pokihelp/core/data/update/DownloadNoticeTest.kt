package app.pokihelp.core.data.update

import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The notification of a download whose pop-up is hidden. */
@OptIn(ExperimentalCoroutinesApi::class)
class DownloadNoticeTest {
    private val release = AppRelease("0.51.0", 5100, "", "https://x")

    @Test fun saysWhatIsDownloadedAndHowItEnded() {
        assertEquals(DownloadNote("Downloading 0.51.0", "2.9 of 4.6 MB", 63, true), downloadNote(UpdateRun.Downloading(2_900_000, 4_600_000), "0.51.0"))
        assertEquals(DownloadNote("Downloading 0.51.0", "2.9 MB", null, true), downloadNote(UpdateRun.Downloading(2_900_000, -1), "0.51.0"))
        assertEquals("Wardeko 0.51.0 is ready", downloadNote(UpdateRun.Ready(File("x"), release), "0.51.0")?.title)
        assertEquals(UpdateFailure.Network.message, downloadNote(UpdateRun.Failed(UpdateFailure.Network), "0.51.0")?.text)
        assertNull(downloadNote(UpdateRun.Idle, "0.51.0"))
    }

    @Test fun movesOncePerPercentAndEndsWithTheResult() = runTest(UnconfinedTestDispatcher()) {
        val state = MutableStateFlow<UpdateRun>(UpdateRun.Downloading(10, 1_000))
        val shown = mutableListOf<DownloadNote?>()
        val notice = DownloadNotice(state, backgroundScope) { n, _ -> shown += n }
        notice.follow(release)
        state.value = UpdateRun.Downloading(12, 1_000) // still 1%
        state.value = UpdateRun.Downloading(20, 1_000)
        state.value = UpdateRun.Ready(File("x"), release)
        state.value = UpdateRun.Installing // after its last word it says nothing more
        assertEquals(listOf(1, 2, null), shown.map { it?.percent })
        assertEquals(listOf(true, true, false), shown.map { it?.running })
    }

    @Test fun movesOncePerMegabyteWhenTheSizeIsNotKnown() = runTest(UnconfinedTestDispatcher()) {
        val state = MutableStateFlow<UpdateRun>(UpdateRun.Downloading(0, -1))
        val shown = mutableListOf<DownloadNote?>()
        DownloadNotice(state, backgroundScope) { n, _ -> shown += n }.follow(release)
        for (kb in 100L..2_100L step 100) state.value = UpdateRun.Downloading(kb * 1_000, -1)
        assertEquals(listOf("0.0 MB", "1.0 MB", "2.0 MB"), shown.map { it?.text })
    }

    @Test fun goesAwayWhenThePopUpOpensAgainOrTheDownloadIsCancelled() = runTest(UnconfinedTestDispatcher()) {
        val state = MutableStateFlow<UpdateRun>(UpdateRun.Downloading(10, 1_000))
        val shown = mutableListOf<DownloadNote?>()
        val notice = DownloadNotice(state, backgroundScope) { n, _ -> shown += n }
        notice.stop() // an earlier run of the app may have left one: it goes too
        assertEquals(listOf<DownloadNote?>(null), shown)
        shown.clear()
        notice.follow(release)
        notice.stop()
        state.value = UpdateRun.Downloading(500, 1_000)
        assertEquals(listOf(1, null), shown.map { it?.percent })
        assertNull(shown.last())
        notice.follow(release)
        state.value = UpdateRun.Idle
        assertNull(shown.last())
    }
}
