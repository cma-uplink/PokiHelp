package app.pokihelp.feature.datastatus

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.GameDataFileStatus
import app.pokihelp.core.data.meta.LiveCacheInfo
import app.pokihelp.core.data.meta.MetaFileOrigin
import app.pokihelp.core.data.meta.TeamListFile
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.core.data.sprites.SpriteProgress
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.settings.ActionSettingRow
import app.pokihelp.feature.settings.DataCheckState
import app.pokihelp.feature.settings.SettingButton
import app.pokihelp.feature.settings.offlineStatus
import app.pokihelp.ui.LocalAppContainer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.feature.settings.SettingButtonView
import java.time.Instant
import java.time.ZoneOffset
import androidx.compose.foundation.layout.fillMaxSize
import app.pokihelp.core.designsystem.components.FactLine
import app.pokihelp.core.designsystem.components.FoldLine
import app.pokihelp.core.designsystem.components.LiveSourceBlock
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.feature.settings.RowMark
import app.pokihelp.feature.settings.RowMarkGlyph
import app.pokihelp.feature.settings.SettingsPage
import app.pokihelp.feature.settings.settingsEdge
import app.pokihelp.feature.settings.settingsPadding
import app.pokihelp.core.data.meta.liveSourceLines

/**
 * Settings › Data › Data status, also opened from the "data is old / couldn't load" notes: every data source the app uses, live
 * or saved, how old, and a Try again that keeps the load limits. Reads files only; a request goes out only on Try again or Check data.
 */
@Composable
fun DataStatusScreen(data: GameData?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val vm: DataStatusViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                DataStatusViewModel(
                    now = System::currentTimeMillis,
                    liveInfo = container.meta::liveCacheInfo,
                    backoffUntil = container.meta::liveBackoffUntil,
                    refreshLive = { d -> container.meta.refreshLive(d) }, // never forced: the day cache and back-off apply
                    origins = container.meta::fileOrigins,
                    metaCheckAt = container.meta::lastFileCheck,
                    gameFile = container.repository::fileStatus,
                    checkFiles = { mergeChecks(listOf(container.repository.checkForUpdate(force = true), container.meta.checkForUpdate(force = true))) },
                )
            }
        },
    )
    val files by vm.files.collectAsStateWithLifecycle()
    val retry by vm.retry.collectAsStateWithLifecycle()
    val fileCheck by vm.fileCheck.collectAsStateWithLifecycle()
    val usage by container.meta.usage.collectAsStateWithLifecycle()
    val tournaments by container.meta.tournaments.collectAsStateWithLifecycle()
    val teamLists by container.meta.teamLists.collectAsStateWithLifecycle()
    val format by container.preferences.format.collectAsStateWithLifecycle(BattleFormat.DOUBLES)
    val pictures by container.sprites.progress.collectAsStateWithLifecycle()
    SettingsPage(DATA_STATUS_TITLE, onBack, modifier, help = DATA_STATUS_HELP) {
        DataStatusContent(
            doubles = format == BattleFormat.DOUBLES, files = files, retry = retry, fileCheck = fileCheck,
            usage = usage, tournaments = tournaments, teamLists = teamLists, dataVersion = data?.dataVersion, regulation = data?.regulation,
            pictures = pictures, onRetryLive = vm::retryLive, onCheckFiles = vm::checkFiles,
            onDownloadPictures = container::downloadPictures, onStopPictures = container::stopPictures,
        )
    }
}

/** [startOpen]: the title of the row that is open at first. */
@Composable
internal fun DataStatusContent(
    doubles: Boolean, files: DataStatusFiles, retry: Map<Boolean, LiveRetryState>, fileCheck: DataCheckState,
    usage: UsageFile?, tournaments: TournamentFile?, teamLists: TeamListFile?, dataVersion: Long?, regulation: String?,
    pictures: SpriteProgress, onRetryLive: (Boolean) -> Unit, onCheckFiles: () -> Unit, onDownloadPictures: () -> Unit, onStopPictures: () -> Unit,
    modifier: Modifier = Modifier, startOpen: String? = null,
) {
    val now = files.now
    var open by rememberSaveable { mutableStateOf(startOpen) } // one at a time
    val toggle = { title: String -> open = title.takeIf { it != open } }
    LazyColumn(modifier.fillMaxSize(), contentPadding = settingsPadding()) {
        item(key = "live") {
            Column {
                SectionLabel("Live data", Modifier.padding(top = 4.dp), icon = IconMeaning.StatTiers)
                // The app's format first: its ladder is the one every screen shows.
                listOf(doubles, !doubles).forEachIndexed { i, d -> LiveRankingsRow(d, files, retry[d] ?: LiveRetryState(), onRetryLive, selected = i == 0, open, toggle) }
                SourceRow(liveSetsStatus(formatName(doubles), files.live[doubles], now), open, toggle)
            }
        }
        item(key = "files") {
            Column {
                SectionLabel("App data files", Modifier.padding(top = 16.dp), icon = IconMeaning.GameData)
                SourceRow(gameDataStatus(dataVersion, regulation, files.game.downloadSavedAt, files.game.lastCheckAt, now, files.game.bytes), open, toggle)
                SourceRow(smogonStatus(usage, files.origin("usage.json"), doubles, now), open, toggle)
                SourceRow(tournamentStatus(tournaments, teamLists, files.origin("tournaments.json"), now), open, toggle)
                FileCheckRow(fileCheck, filesCheckedShort(files.game.lastCheckAt, files.metaCheckAt, now), onCheckFiles)
            }
        }
        item(key = "pictures") {
            Column {
                SectionLabel("Pictures", Modifier.padding(top = 16.dp), icon = IconMeaning.Appearance)
                val offline = offlineStatus(pictures)
                pictureStatus(pictures).forEach { s ->
                    val button = when {
                        s.state != SourceState.NONE -> null
                        offline.canStop -> SettingButton("Stop", onStopPictures, "Stop downloading pictures")
                        offline.canDownload -> SettingButton("Download", onDownloadPictures, "Download the pictures")
                        else -> null
                    }
                    SourceRow(s, open, toggle, button = button)
                }
            }
        }
        // The credit, exact and linked, whenever a saved ladder is described here.
        val built = files.live[doubles]?.rankingsBuiltAt
        if (built != null) item(key = "credit") {
            val day = dateText(Instant.ofEpochMilli(built).atOffset(ZoneOffset.UTC).toLocalDate().toString())
            liveSourceLines(sourceLabel(live = true, updated = day), formatName(doubles))?.let { LiveSourceBlock(it, Modifier.padding(top = 12.dp), stacked = true) }
        }
    }
}

private fun formatName(doubles: Boolean) = if (doubles) "Doubles" else "Singles"

/** What the page's rows leave out, behind the top bar's "?". */
internal val DATA_STATUS_HELP = HelpTopic(
    DATA_STATUS_TITLE,
    listOf(
        "What the app shows, where it comes from and how old it is. Nothing here sends a request unless you tap Try again or Check data.",
        "Tap a row for its details.",
        "Live sets: $LIVE_SETS_NOTE",
        AUTO_CHECK_NOTE,
        "Sprites come from Pokémon Showdown when first shown and stay on the phone.",
    ),
)

internal fun stateMark(state: SourceState): RowMark = when (state) {
    SourceState.LIVE -> RowMark.Good
    SourceState.SAVED, SourceState.BUILT_IN -> RowMark.Plain
    SourceState.OLD -> RowMark.Look
    SourceState.NONE -> RowMark.Missing
}

/**
 * A live ladder with its Try again: there while the ladder is not today's, and in the open row. It sends only when [liveRetry] allows it;
 * otherwise it is off and the note says when it may.
 */
@Composable
private fun LiveRankingsRow(doubles: Boolean, files: DataStatusFiles, state: LiveRetryState, onRetry: (Boolean) -> Unit, selected: Boolean, open: String?, onToggle: (String) -> Unit) {
    val status = liveRankingsStatus(formatName(doubles), files.live[doubles], files.now, selected)
    val gate = liveRetry(files.live[doubles]?.rankingsFetchedAt, files.backoffUntil, files.now)
    val shown = status.state != SourceState.LIVE || state.running || open == status.title
    SourceRow(
        status, open, onToggle, note = state.result ?: liveRetryWait(gate).takeIf { shown },
        button = if (!shown) null else SettingButton(
            "Try again", { onRetry(doubles) }, if (state.running) "Loading live rankings, ${formatName(doubles)}" else "Try live rankings again, ${formatName(doubles)}",
            busy = state.running, enabled = gate == LiveRetry.Allowed,
        ),
    )
}

/** One source: its state with a mark and a word, never colour alone; a tap opens the facts under it. */
@Composable
private fun SourceRow(status: SourceStatus, open: String?, onToggle: (String) -> Unit, note: String? = null, button: SettingButton? = null) = FoldLine(
    status.title, open == status.title, { onToggle(status.title) }, state = status.state.word, caption = status.tail, captionMark = { RowMarkGlyph(stateMark(status.state)) },
    note = note, edge = settingsEdge(), lined = true, trailing = button?.let { b -> { SettingButtonView(b) } },
) {
    status.facts.forEach { (label, value) -> FactLine(label, value) }
    if (status.note != null) Text(status.note, Modifier.padding(top = 4.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun FileCheckRow(state: DataCheckState, checked: String, onCheck: () -> Unit) {
    val button = SettingButton("Check data", onCheck, "Check for new data files")
    val title = "Check for new files"
    when (state) {
        DataCheckState.Idle -> ActionSettingRow(title, checked, button)
        DataCheckState.Checking -> ActionSettingRow(title, "Checking…", button.copy(spokenText = "Checking…", busy = true))
        DataCheckState.UpToDate -> ActionSettingRow(title, "Up to date", button, RowMark.Good)
        DataCheckState.Updated -> ActionSettingRow(title, "Updated", button, RowMark.Good)
        DataCheckState.Failed -> ActionSettingRow(title, "Could not check", SettingButton("Try again", onCheck, "Check for new data files again"), RowMark.Look)
    }
}

private const val PREVIEW_NOW = 1_798_286_400_000L // 26 Dec 2026, 12:00 UTC

@Composable
private fun DataStatusPreview(dark: Boolean, files: DataStatusFiles, retry: Map<Boolean, LiveRetryState> = emptyMap()) = PokiHelpTheme(darkTheme = dark) {
    Surface {
        DataStatusContent(
            doubles = true, files = files, retry = retry, fileCheck = DataCheckState.Idle, usage = null, tournaments = null, teamLists = null,
            dataVersion = 202612132, regulation = "Reg M-D", pictures = SpriteProgress(800, 800, 1_334_603, running = false),
            onRetryLive = {}, onCheckFiles = {}, onDownloadPictures = {}, onStopPictures = {},
        )
    }
}

private val previewFiles = DataStatusFiles(
    now = PREVIEW_NOW,
    live = mapOf(
        true to LiveCacheInfo(PREVIEW_NOW - 3 * 3_600_000L, PREVIEW_NOW - 10 * 3_600_000L, 18, PREVIEW_NOW - 2 * 3_600_000L),
        false to LiveCacheInfo(PREVIEW_NOW - 50 * 3_600_000L, PREVIEW_NOW - 60 * 3_600_000L, 0, null),
    ),
    backoffUntil = PREVIEW_NOW + 25 * 60_000L,
    origins = listOf(MetaFileOrigin("usage.json", loaded = true, downloaded = true, savedAt = PREVIEW_NOW - 86_400_000L * 3)),
    metaCheckAt = PREVIEW_NOW - 2 * 3_600_000L,
    game = GameDataFileStatus(PREVIEW_NOW - 2 * 3_600_000L, null),
)

@Preview(widthDp = 360, heightDp = 1400, fontScale = 1.3f) @Composable private fun DataStatusLargeText() = DataStatusPreview(false, previewFiles)
@Preview(widthDp = 360, heightDp = 1400) @Composable private fun DataStatusDark() =
    DataStatusPreview(true, previewFiles, mapOf(false to LiveRetryState(result = "Couldn't reach the live data. Next try in 25 min.")))
@Preview(widthDp = 360, heightDp = 1000) @Composable private fun DataStatusEmpty() = DataStatusPreview(false, DataStatusFiles(PREVIEW_NOW))
