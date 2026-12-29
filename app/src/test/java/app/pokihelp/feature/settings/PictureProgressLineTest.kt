package app.pokihelp.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class PictureProgressLineTest {
    private fun text(done: Int, total: Int, bytes: Long, speed: Long) = pictureProgressLine(done, total, bytes, speed).text

    @Test fun countAndPercentWithoutAGuess() {
        val line = pictureProgressLine(done = 835, total = 1600, bytes = 10_276_045, bytesPerSec = 0)
        assertEquals("835 of 1600", line.text) // no speed measured yet: no guess
        assertEquals(52, line.percent)
        assertEquals(835 / 1600f, line.fraction, 0.0001f)
    }

    /** 765 left at the 20 KB each seen so far, 50 KB/s: 306 s, said as whole minutes rounded up. */
    @Test fun timeLeftWhileRunning() = assertEquals("835 of 1600 · 6 minutes left", text(835, 1600, 835 * 20_000L, 50_000))
    @Test fun underAMinuteInTensOfSeconds() {
        assertEquals("1590 of 1600 · 10 seconds left", text(1590, 1600, 1590 * 20_000L, 50_000)) // 4 s
        assertEquals("231 of 370 · 40 seconds left", text(231, 370, 231 * 20_000L, 80_000)) // 34.75 s
        assertEquals("1470 of 1600 · 1 minute left", text(1470, 1600, 1470 * 20_000L, 50_000)) // 52 s
    }
    @Test fun hoursLeftRoundUp() = assertEquals("100 of 1600 · 2 hours left", text(100, 1600, 100 * 20_000L, 5_000)) // 6000 s

    @Test fun percentNeverReads100BeforeTheEnd() {
        assertEquals(99, pictureProgressLine(1599, 1600, 32_505_856, 0).percent)
        val done = pictureProgressLine(1600, 1600, 32_505_856, 50_000)
        assertEquals(100, done.percent)
        assertEquals("1600 of 1600", done.text)
        assertEquals(1f, done.fraction, 0f)
    }

    @Test fun nothingSavedYetHasNoSizeToGoOn() = assertEquals("0 of 1600", text(0, 1600, 0, 50_000))
    @Test fun aFewBytesNeverReadZero() {
        assertEquals("0 MB", tenthsOfMegabytes(0))
        assertEquals("0.1 MB", tenthsOfMegabytes(1_000))
        assertEquals("9.8 MB", tenthsOfMegabytes(10_276_045))
    }
    @Test fun noTotalIsEmptyNotACrash() = assertEquals(0f, pictureProgressLine(0, 0, 0, 0).fraction, 0f)
}
