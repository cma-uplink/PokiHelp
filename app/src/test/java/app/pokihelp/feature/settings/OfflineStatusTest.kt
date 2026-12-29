package app.pokihelp.feature.settings

import app.pokihelp.core.data.sprites.HOME_AVG_BYTES
import app.pokihelp.core.data.sprites.SpriteProgress
import org.junit.Assert.assertEquals
import org.junit.Test

class OfflineStatusTest {
    private val mb = 1_048_576L

    @Test fun partlySaved() = assertEquals(
        OfflineStatus("612 of 1580 saved", canDownload = true),
        offlineStatus(SpriteProgress(saved = 612, total = 1580, bytes = 31 * mb, running = false)),
    )

    /** The phone's row: a bar, the percent, the count, the time left, and Stop instead of Download. */
    @Test fun downloading() {
        val line = pictureProgressLine(612, 1580, 31 * mb, 100_000)
        assertEquals(OfflineStatus(line.text, canStop = true, progress = line), offlineStatus(SpriteProgress(612, 1580, 31 * mb, running = true, bytesPerSec = 100_000)))
        assertEquals("612 of 1580 · 9 minutes left", line.text)
    }

    @Test fun theAutomaticPassWaitsForWifi() {
        val s = offlineStatus(SpriteProgress(418, 800, 700_000, running = false, waitingForWifi = true, metered = true))
        assertEquals("418 of 800 · Waiting for Wi-Fi", s.text)
        assertEquals(true, s.canDownload)
    }

    @Test fun aDownloadOnMobileDataIsSaidBeforeTheTap() {
        assertEquals("418 of 800 saved · mobile data", offlineStatus(SpriteProgress(418, 800, 700_000, running = false, metered = true)).text)
        assertEquals("Large pictures · 16 MB · mobile data", offlineStatus(SpriteProgress(800, 800, 1_334_603, running = false, extraBytes = 800 * HOME_AVG_BYTES, metered = true)).text)
    }

    @Test fun stopWhileThePassForTheLargePicturesRuns() {
        val s = offlineStatus(SpriteProgress(800, 800, 1_334_603, running = true, extraBytes = 800 * HOME_AVG_BYTES))
        assertEquals(true, s.canStop)
        assertEquals(false, s.canDownload)
    }

    @Test fun dataCheckEndsInWords() {
        assertEquals("Reg M-D · built 13 Dec", dataCheckText(DataCheckState.Idle, "Reg M-D · built 13 Dec"))
        assertEquals("Up to date · Reg M-D", dataCheckText(DataCheckState.UpToDate, "Reg M-D"))
        assertEquals("Up to date · Reg M-D", dataCheckText(DataCheckState.Updated, "Reg M-D"))
    }

    @Test fun newDataIsNamedByItsDay() {
        assertEquals("New data, 27 Dec", foundText(202612271))
        assertEquals("New data", foundText(7))
    }

    @Test fun allSaved() = assertEquals(OfflineStatus("All saved · 58 MB", saved = true), offlineStatus(SpriteProgress(1580, 1580, 58 * mb, running = false)))

    /** The measured size: 16.4 MB more behind Download. */
    @Test fun pixelSpritesSavedOffersTheLargePicturesWithTheirSize() = assertEquals(
        OfflineStatus("Large pictures · 16 MB", canDownload = true),
        offlineStatus(SpriteProgress(800, 800, 1_334_603, running = false, extraBytes = 800 * HOME_AVG_BYTES)),
    )

    @Test fun allSavedWinsWhileThePassWindsDown() = assertEquals(true, offlineStatus(SpriteProgress(1580, 1580, 58 * mb, running = true)).saved)

    @Test fun beforeTheFirstPass() = assertEquals(OfflineStatus("Checking…"), offlineStatus(SpriteProgress()))

    @Test fun megabytesRoundUp() {
        assertEquals("0 MB", megabytes(0))
        assertEquals("1 MB", megabytes(300_000))
        assertEquals("1 MB", megabytes(mb))
        assertEquals("2 MB", megabytes(mb + 1))
    }
}
