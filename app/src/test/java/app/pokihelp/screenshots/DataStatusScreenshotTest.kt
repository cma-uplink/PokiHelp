package app.pokihelp.screenshots

import app.pokihelp.core.data.GameDataFileStatus
import app.pokihelp.core.data.meta.LiveCacheInfo
import app.pokihelp.core.data.meta.MetaFileOrigin
import app.pokihelp.core.data.meta.parseTournamentFile
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.data.sprites.SpriteProgress
import app.pokihelp.feature.datastatus.DataStatusContent
import app.pokihelp.feature.datastatus.DataStatusFiles
import app.pokihelp.feature.settings.DataCheckState
import app.pokihelp.feature.settings.offlineStatus
import org.junit.Test
import java.io.File

/**
 * Settings › Data status: Doubles live and fetched today, Singles never fetched (it loads when Singles is chosen), the bundled
 * usage and tournament files (usage marked downloaded), and the offline pictures done. Fixed clock, so the ages never change.
 */
class DataStatusScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun dataStatus() = snap("data_status") {
        DataStatusContent(
            doubles = true, files = files, retry = emptyMap(), fileCheck = DataCheckState.Idle,
            usage = parseUsageFile(File("src/main/assets/meta/usage.json").readText()),
            tournaments = parseTournamentFile(File("src/test/resources/meta/tournaments-2026-12-21.json").readText()), teamLists = null, dataVersion = 202612132, regulation = "Reg M-D",
            pictures = offlineStatus(SpriteProgress(800, 800, 1_334_603, running = false)),
            onRetryLive = {}, onCheckFiles = {}, onDownloadPictures = {},
        )
    }

    private companion object {
        const val NOW = 1_798_286_400_000L // 26 Dec 2026, 12:00 UTC
        const val HOUR = 3_600_000L
        val files = DataStatusFiles(
            now = NOW,
            live = mapOf(true to LiveCacheInfo(NOW - 3 * HOUR, NOW - 10 * HOUR, 18, NOW - 2 * HOUR), false to null),
            origins = listOf(MetaFileOrigin("usage.json", loaded = true, downloaded = true, savedAt = NOW - 3 * 24 * HOUR)),
            metaCheckAt = NOW - 2 * HOUR,
            game = GameDataFileStatus(NOW - 2 * HOUR, null),
        )
    }
}
