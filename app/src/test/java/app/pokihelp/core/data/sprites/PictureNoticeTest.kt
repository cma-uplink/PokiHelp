package app.pokihelp.core.data.sprites

import app.pokihelp.core.data.update.DownloadNote
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The silent notification while the pictures load. */
@OptIn(ExperimentalCoroutinesApi::class)
class PictureNoticeTest {
    private fun at(saved: Int, running: Boolean = true) = SpriteProgress(saved, 200, saved * 1_000L, running = running)

    @Test fun itSaysHowManyAndHowFar() {
        assertEquals(DownloadNote("Downloading pictures", "100 of 200", 50, running = true), pictureNote(at(100)))
        assertNull(pictureNote(at(100, running = false)))
        assertNull(pictureNote(SpriteProgress()))
    }

    @Test fun itMovesOncePerPercentAndGoesWhenAllAreSaved() = runTest(UnconfinedTestDispatcher()) {
        val progress = MutableStateFlow(at(0, running = false))
        val shown = mutableListOf<Int?>()
        PictureNotice(progress, backgroundScope) { shown += it?.percent }.follow()
        assertEquals("before the pass starts it says nothing", emptyList<Int?>(), shown)
        for (n in listOf(0, 1, 2, 3)) progress.value = at(n)
        progress.value = at(200, running = false)
        progress.value = at(200) // a later pass is not the tap's
        assertEquals(listOf(0, 1, null), shown)
    }

    @Test fun stopTakesItAway() = runTest(UnconfinedTestDispatcher()) {
        val progress = MutableStateFlow(at(4))
        val shown = mutableListOf<Int?>()
        val notice = PictureNotice(progress, backgroundScope) { shown += it?.percent }
        notice.follow()
        notice.stop()
        progress.value = at(20)
        assertEquals(listOf(2, null), shown)
    }
}
