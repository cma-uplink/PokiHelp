package app.pokihelp.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PictureProgressLineTest {
    /** The owner's phone: 835 of 1600, 9.8 MB. */
    @Test fun percentCountAndMegabytesOnOneLine() {
        val line = pictureProgressLine(done = 835, total = 1600, bytes = 10_276_045, bytesPerSec = 0, waitingForWifi = false)
        assertEquals("52% · 835 of 1600 · 9.8 MB", line.text)
        assertEquals(835 / 1600f, line.fraction, 0.0001f)
        assertNull(line.detail) // no speed measured yet: no guess
    }

    /** 765 left at the 20 KB each seen so far, 50 KB/s: 306 s, said as whole minutes rounded up. */
    @Test fun timeLeftWhileRunning() = assertEquals(
        "About 6 min left",
        pictureProgressLine(835, 1600, bytes = 835 * 20_000L, bytesPerSec = 50_000, waitingForWifi = false).detail,
    )

    @Test fun underAMinuteLeft() = assertEquals(
        "Under a minute left",
        pictureProgressLine(1590, 1600, bytes = 1590 * 20_000L, bytesPerSec = 50_000, waitingForWifi = false).detail,
    )

    @Test fun hoursLeftRoundUp() = assertEquals(
        "About 2 h left",
        pictureProgressLine(100, 1600, bytes = 100 * 20_000L, bytesPerSec = 5_000, waitingForWifi = false).detail, // 6000 s
    )

    @Test fun waitingForWifiWinsOverTimeLeft() = assertEquals(
        "Waiting for Wi-Fi",
        pictureProgressLine(418, 800, bytes = 700_000, bytesPerSec = 50_000, waitingForWifi = true).detail,
    )

    @Test fun percentNeverReads100BeforeTheEnd() {
        assertEquals("99% · 1599 of 1600 · 31.0 MB", pictureProgressLine(1599, 1600, 32_505_856, 0, false).text)
        val done = pictureProgressLine(1600, 1600, 32_505_856, 50_000, false)
        assertEquals("100% · 1600 of 1600 · 31.0 MB", done.text)
        assertNull(done.detail)
        assertEquals(1f, done.fraction, 0f)
    }

    @Test fun smallSizes() {
        assertEquals("0% · 0 of 1600 · 0 MB", pictureProgressLine(0, 1600, 0, 0, false).text)
        assertEquals("0% · 1 of 1600 · 0.1 MB", pictureProgressLine(1, 1600, 1_000, 0, false).text) // a few bytes never read 0
        assertNull(pictureProgressLine(0, 1600, 0, 50_000, false).detail) // nothing saved yet: no size to go on
    }

    @Test fun noTotalIsEmptyNotACrash() = assertEquals(0f, pictureProgressLine(0, 0, 0, 0, false).fraction, 0f)
}
