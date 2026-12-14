package app.pokihelp.feature.settings

import app.pokihelp.core.data.sprites.SpriteProgress
import org.junit.Assert.assertEquals
import org.junit.Test

class OfflineStatusTest {
    private val mb = 1_048_576L

    @Test fun partlySaved() = assertEquals(
        OfflineStatus(OfflineIcon.Waiting, "612 of 1580 saved · 31 MB", canDownload = true),
        offlineStatus(SpriteProgress(saved = 612, total = 1580, bytes = 31 * mb, running = false)),
    )

    @Test fun downloading() = assertEquals(
        OfflineStatus(OfflineIcon.Downloading, "Downloading · 612 of 1580", canDownload = false),
        offlineStatus(SpriteProgress(612, 1580, 31 * mb, running = true)),
    )

    @Test fun allSaved() = assertEquals(
        OfflineStatus(OfflineIcon.Saved, "All saved · 58 MB", canDownload = false),
        offlineStatus(SpriteProgress(1580, 1580, 58 * mb, running = false)),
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
