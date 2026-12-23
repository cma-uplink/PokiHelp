package app.pokihelp.feature.settings

import app.pokihelp.core.data.sprites.HOME_AVG_BYTES
import app.pokihelp.core.data.sprites.SpriteProgress
import org.junit.Assert.assertEquals
import org.junit.Test

class OfflineStatusTest {
    private val mb = 1_048_576L

    @Test fun partlySaved() = assertEquals(
        OfflineStatus(
            OfflineIcon.Waiting, "38% · 612 of 1580 · 31.0 MB", canDownload = true,
            progress = PictureProgressLine(612 / 1580f, "38% · 612 of 1580 · 31.0 MB", null),
        ),
        offlineStatus(SpriteProgress(saved = 612, total = 1580, bytes = 31 * mb, running = false)),
    )

    /** The phone's row: a bar, the percent, the count and the size, the time left, and Stop instead of Download now. */
    @Test fun downloading() = assertEquals(
        OfflineStatus(
            OfflineIcon.Downloading, "38% · 612 of 1580 · 31.0 MB", canDownload = false, canStop = true,
            progress = pictureProgressLine(612, 1580, 31 * mb, 100_000, waitingForWifi = false),
        ),
        offlineStatus(SpriteProgress(612, 1580, 31 * mb, running = true, bytesPerSec = 100_000)),
    )

    @Test fun downloadingShowsTimeLeft() =
        assertEquals("About 9 min left", offlineStatus(SpriteProgress(612, 1580, 31 * mb, running = true, bytesPerSec = 100_000)).progress?.detail)

    @Test fun theAutomaticPassWaitsForWifiAndDownloadNowSaysItUsesMobileData() {
        val s = offlineStatus(SpriteProgress(418, 800, 700_000, running = false, waitingForWifi = true, metered = true))
        assertEquals(OfflineIcon.Waiting, s.icon)
        assertEquals("Waiting for Wi-Fi", s.progress?.detail)
        assertEquals(true, s.canDownload)
        assertEquals("Download now uses mobile data.", s.note)
    }

    @Test fun theLargePicturesNoteSaysMobileDataWhenMetered() = assertEquals(
        "Download now adds the large pictures, about 16 MB, over mobile data.",
        offlineStatus(SpriteProgress(800, 800, 1_334_603, running = false, extraBytes = 800 * HOME_AVG_BYTES, metered = true)).note,
    )

    @Test fun stopWhileThePassForTheLargePicturesRuns() {
        val s = offlineStatus(SpriteProgress(800, 800, 1_334_603, running = true, extraBytes = 800 * HOME_AVG_BYTES))
        assertEquals(true, s.canStop)
        assertEquals(false, s.canDownload)
    }

    @Test fun dataCheckEndsInWords() {
        assertEquals("Up to date", dataCheckText(DataCheckState.UpToDate))
        assertEquals("Updated", dataCheckText(DataCheckState.Updated))
        assertEquals("Couldn't check for new data", dataCheckText(DataCheckState.Failed))
    }

    @Test fun allSaved() = assertEquals(
        OfflineStatus(OfflineIcon.Saved, "All saved · 58 MB", canDownload = false),
        offlineStatus(SpriteProgress(1580, 1580, 58 * mb, running = false)),
    )

    /** The measured sizes: 1.3 MB of pixel sprites, 16.4 MB more behind Download now. */
    @Test fun pixelSpritesSavedOffersTheLargePicturesWithTheirSize() = assertEquals(
        OfflineStatus(OfflineIcon.Saved, "Pixel sprites saved · 2 MB", canDownload = true, note = "Download now adds the large pictures, about 16 MB."),
        offlineStatus(SpriteProgress(800, 800, 1_334_603, running = false, extraBytes = 800 * HOME_AVG_BYTES)),
    )

    @Test fun allSavedWinsWhileThePassWindsDown() =
        assertEquals(OfflineIcon.Saved, offlineStatus(SpriteProgress(1580, 1580, 58 * mb, running = true)).icon)

    @Test fun beforeTheFirstPass() = assertEquals(
        OfflineStatus(OfflineIcon.Waiting, "Checking…", canDownload = false),
        offlineStatus(SpriteProgress()),
    )

    @Test fun megabytesRoundUp() {
        assertEquals("0 MB", megabytes(0))
        assertEquals("1 MB", megabytes(300_000))
        assertEquals("1 MB", megabytes(mb))
        assertEquals("2 MB", megabytes(mb + 1))
    }
}
