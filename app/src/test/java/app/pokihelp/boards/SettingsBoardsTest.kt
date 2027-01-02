package app.pokihelp.boards

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.pokihelp.RealData
import app.pokihelp.core.data.Block
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.data.BlocksState
import app.pokihelp.core.data.GameDataFileStatus
import app.pokihelp.core.data.meta.LiveCacheInfo
import app.pokihelp.core.data.meta.MetaFileOrigin
import app.pokihelp.core.data.meta.parseTournamentFile
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.data.sprites.SpriteProgress
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.components.PixelSnackbar
import app.pokihelp.core.notify.NotifyKind
import app.pokihelp.feature.backup.BackupChoiceSheet
import app.pokihelp.feature.backup.BadFileSheet
import app.pokihelp.feature.backup.DamagedDialog
import app.pokihelp.feature.backup.DamagedPart
import app.pokihelp.feature.backup.RestoreReport
import app.pokihelp.feature.backup.RestoredSheet
import app.pokihelp.feature.datastatus.DATA_STATUS_HELP
import app.pokihelp.feature.datastatus.DATA_STATUS_TITLE
import app.pokihelp.feature.datastatus.DataStatusContent
import app.pokihelp.feature.datastatus.DataStatusFiles
import app.pokihelp.feature.settings.CreditsPage
import app.pokihelp.feature.settings.DataCheckState
import app.pokihelp.feature.settings.DataVersionRow
import app.pokihelp.feature.settings.DontSuggestPage
import app.pokihelp.feature.settings.FeedbackSheet
import app.pokihelp.feature.settings.LastCrashPage
import app.pokihelp.feature.settings.LegalPage
import app.pokihelp.feature.settings.LegalScreen
import app.pokihelp.feature.settings.SettingsActions
import app.pokihelp.feature.settings.SettingsLayout
import app.pokihelp.feature.settings.SettingsPage
import app.pokihelp.feature.settings.SettingsSection
import app.pokihelp.feature.settings.SettingsState
import app.pokihelp.feature.settings.SectionRows
import app.pokihelp.feature.settings.VersionRow
import app.pokihelp.feature.settings.blockRows
import app.pokihelp.feature.settings.offlineStatus
import app.pokihelp.feature.settings.parseNotices
import app.pokihelp.feature.teams.ExtrasRestored
import app.pokihelp.feature.teams.MergeResult
import app.pokihelp.feature.teams.NOT_A_BACKUP
import app.pokihelp.feature.collection.OwnedAdded
import app.pokihelp.feature.teams.PartAdded
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.ui.BarTab
import org.junit.Test
import java.io.File
import java.time.LocalDate

/** Batch 12: Settings and the pages it opens. */
class SettingsBoardsTest(look: String) : BoardTest(look) {
    private val saved = offlineStatus(SpriteProgress(800, 800, 1_334_603, running = false, extraBytes = 16_446_591))
    private val state = SettingsState(
        blocks = BlocksState(listOf("incineroar", "kingambit", "whimsicott", "farigiraf").map { Block(BlockKind.POKEMON, it) }), notify = setOf(NotifyKind.UPDATE, NotifyKind.REGULATION),
        dataText = "Reg M-D · built 13 Dec", dataStatus = "Live, updated 26 Dec 2026", versionName = "0.51.0", lastCrash = "24 Dec, 21:14", pictures = saved,
    )

    @Composable private fun Page(bar: Boolean = true, content: @Composable () -> Unit) = Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
        if (bar) BottomBar(BarTab.Home)
    }
    @Composable private fun Settings(bar: Boolean = true) = Page(bar) { SettingsLayout(state, SettingsActions(), {}) { _, _ -> } }
    @Composable private fun Rows(content: @Composable () -> Unit) = Column(Modifier.padding(horizontal = 16.dp)) { content() }

    @Test @Board("S1-settings") fun settings() = board { Settings() }
    @Test @Board("S1-settings-font-1.3") fun large() = board { Settings() }
    @Test @Board("S1-settings-tablet") fun tablet() = board {
        CompositionLocalProvider(LocalWidthClass provides WidthClass.Expanded) { WithRail(BarTab.Home) { SettingsLayout(state, SettingsActions(), {}) { _, _ -> } } }
    }
    @Test @Board("S1a-settings-pictures-running") fun pictures() = board {
        Rows { androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 6.dp)); OfflineRow(offlineStatus(SpriteProgress(231, 370, 231 * 20_000L, running = true, bytesPerSec = 80_000))) }
    }
    @Composable private fun OfflineRow(s: app.pokihelp.feature.settings.OfflineStatus) = app.pokihelp.feature.settings.OfflinePicturesRow(s, {}, {})

    private val release = AppRelease("0.51.1", 511, "", "https://github.com/cma-uplink/PokiHelp/releases")
    @Test @Board("S1b-settings-update-found") fun found() = board {
        Rows { VersionRow("0.51.0", true, UpdateState.Available(release), {}, {}); DataVersionRow("Reg M-D", DataCheckState.Idle, 202612271, {}) }
    }
    @Test @Board("S1c-settings-check-states") fun checks() = board {
        CompositionLocalProvider(LocalInspectionMode provides true) {
            Rows {
                listOf("Checking" to UpdateState.Checking, "Up to date" to UpdateState.UpToDate, "Failed" to UpdateState.Failed("")).forEachIndexed { i, (label, s) ->
                    SectionLabel(label, Modifier.padding(top = if (i == 0) 2.dp else 8.dp)); VersionRow("0.51.0", true, s, {}, {})
                }
            }
        }
    }
    @Test @Board("S1d-settings-alerts-off") fun alertsOff() = board {
        Rows { SectionLabel("Alerts", Modifier.padding(top = 22.dp), icon = SettingsSection.Alerts.icon); SectionRows(SettingsSection.Alerts, state.copy(notifyBlocked = true), SettingsActions()) }
    }

    private val blocks = listOf(Block(BlockKind.POKEMON, "farigiraf", "a")) + listOf("whimsicott", "incineroar", "kingambit").map { Block(BlockKind.POKEMON, it) }
    @Composable private fun Blocked(list: List<Block> = blocks, warning: String? = null) =
        DontSuggestPage(BlocksState(list), blockRows(RealData.data, list, mapOf("a" to "Rain Balance")), warning, {}, {}, {}, { true })

    @Test @Board("S2-dont-suggest-list") fun blocked() = board { Page { Blocked() } }
    @Test @Board("S2a-dont-suggest-empty") fun blockedNone() = board { CompositionLocalProvider(LocalInspectionMode provides true) { Page { Blocked(emptyList()) } } }
    @Test @Board("S2b-dont-suggest-too-many") fun blockedTooMany() = board { Page { Blocked(warning = "Your Don't suggest list leaves 4 Pokémon.") } }
    @Test @Board("S2c-dont-suggest-removed") fun blockedRemoved() = board {
        Page { Box { Blocked(blocks.filter { it.id != "incineroar" }); PixelSnackbar("Incineroar can be suggested again", Modifier.align(Alignment.BottomCenter), actionLabel = "Undo") } }
    }
    @Test @Board("S2d-dont-suggest-clear") fun blockedClear() { show { Blocked() }; compose.onNodeWithText("Clear all", useUnmergedTree = true).performClick(); save() }

    private val now = 1_798_459_200_000L // 28 Dec 2026, 12:00 UTC
    private val hour = 3_600_000L
    private val files = DataStatusFiles(
        now, mapOf(true to LiveCacheInfo(now - 3 * hour, now - 50 * hour, 95, now - 2 * hour, rankingsBytes = 40_000, setsBytes = 1_258_291), false to null),
        origins = listOf(MetaFileOrigin("usage.json", loaded = true, downloaded = true, savedAt = now - 72 * hour)), metaCheckAt = now - 2 * hour, game = GameDataFileStatus(now - 2 * hour, null),
    )
    @Composable private fun Status(open: String? = null) = DataStatusContent(
        true, files, emptyMap(), DataCheckState.Idle, parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText()),
        parseTournamentFile(File("src/test/resources/meta/tournaments-2026-12-21.json").readText()), null, 202612132, "Reg M-D",
        SpriteProgress(800, 800, 1_334_603, running = false, extraBytes = 16_446_591), {}, {}, {}, {}, startOpen = open,
    )
    @Test @Board("S3-data-status") fun status() = board { Page { SettingsPage(DATA_STATUS_TITLE, {}, help = DATA_STATUS_HELP) { Status() } } }
    @Test @Board("S3a-data-status-open", height = 400) fun statusOpen() = board { Status("Live sets · Doubles") }
    @Test @Board("S3b-data-status-fetched", height = 300) fun statusFetched() = board { Status("Live rankings · Doubles") }

    @Test @Board("S4-backup") fun backup() = board { Settings(false); BackupChoiceSheet({}, {}, null, {}) }
    @Test @Board("S4-backup", extra = "damaged-file") fun backupDamaged() = board { Settings(false); BackupChoiceSheet({}, {}, {}, {}) }
    @Test @Board("S4a-backup-restored") fun restored() = board {
        Settings(false)
        RestoredSheet(
            RestoreReport(
                MergeResult(emptyList(), 3, 0, 1), owned = OwnedAdded(emptyList(), 42, 0),
                extras = ExtrasRestored(listOf(PartAdded("matches", 18), PartAdded("settings"))), savedAt = LocalDate.of(2026, 12, 14),
            ), {},
        )
    }
    @Test @Board("S4b-backup-wrong-file") fun wrongFile() = board { Settings(false); BadFileSheet(NOT_A_BACKUP, {}, {}) }
    @Test @Board("S4c-data-damaged") fun damaged() = board {
        CompositionLocalProvider(LocalInspectionMode provides true) {
            TabPage(BarTab.Home, bars = false) { app.pokihelp.feature.home.HomeSkeleton(Modifier.padding(16.dp)) }
            DamagedDialog(listOf(DamagedPart.Teams, DamagedPart.Matches), {}, {}, {}, {})
        }
    }

    @Test @Board("S5-send-feedback") fun feedback() = board { Settings(false); FeedbackSheet("0.51.0", {}, null) {} }
    @Test @Board("S5-send-feedback", extra = "log") fun feedbackLog() = board { Settings(false); FeedbackSheet("0.51.0", {}, "Crash log") {} }
    @Test @Board("S6-last-crash") fun crash() = board {
        val log = """OneO 0.51.0 (510)
            |Android 15, Pixel 8
            |24 Dec 2026, 21:14
            |
            |java.lang.IllegalStateException:
            |  Slot 7 of 6
            |  at TeamStore.move(TeamStore.kt:214)
            |  at SlotStrip.onDrop(SlotStrip.kt:88)
            |  at SlotStrip.access(SlotStrip.kt:31)
            |  at Drag.finish(Drag.kt:140)
            |  at android.os.Handler.dispatch
            |  at android.os.Looper.loop""".trimMargin()
        Page { LastCrashPage(log, {}, {}, {}, {}) }
    }
    @Test @Board("S7-terms") fun terms() = board { Page { LegalScreen(LegalPage.Terms, {}) } }
    @Test @Board("S7a-privacy") fun privacy() = board { Page { LegalScreen(LegalPage.Privacy, {}) } }
    @Test @Board("S8-credits") fun credits() = board { Page { CreditsPage(parseNotices(File("src/main/assets/licenses/notices.json").readText()), {}, startOpen = "Pokémon Showdown") } }
}
