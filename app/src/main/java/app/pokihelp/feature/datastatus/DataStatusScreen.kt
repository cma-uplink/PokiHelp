package app.pokihelp.feature.datastatus

import app.pokihelp.core.designsystem.components.StatusMark
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.DataSourceLine
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.feature.settings.ActionSettingRow
import app.pokihelp.feature.settings.DataCheckState
import app.pokihelp.feature.settings.OfflineStatus
import app.pokihelp.feature.settings.SettingButton
import app.pokihelp.feature.settings.SettingsGroup
import app.pokihelp.feature.settings.dataCheckText
import app.pokihelp.feature.settings.offlineStatus
import app.pokihelp.ui.LocalAppContainer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.feature.settings.SettingButtonView
import java.time.Instant
import java.time.ZoneOffset

/**
 * Settings › Data › Data status, also opened from the "data is old / couldn't load" notes: every data source the app uses, live
 * or saved, how old, and a Retry that keeps the load limits. Reads files only; a request goes out only on Retry or Check data.
 */
@Composable
fun DataStatusScreen(data: GameData?, modifier: Modifier = Modifier) {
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
    DataStatusContent(
        doubles = format == BattleFormat.DOUBLES, files = files, retry = retry, fileCheck = fileCheck,
        usage = usage, tournaments = tournaments, teamLists = teamLists, dataVersion = data?.dataVersion, regulation = data?.regulation,
        pictures = offlineStatus(pictures), onRetryLive = vm::retryLive, onCheckFiles = vm::checkFiles,
        onDownloadPictures = container.sprites::downloadNow, modifier = modifier,
    )
}

@Composable
internal fun DataStatusContent(
    doubles: Boolean, files: DataStatusFiles, retry: Map<Boolean, LiveRetryState>, fileCheck: DataCheckState,
    usage: UsageFile?, tournaments: TournamentFile?, teamLists: TeamListFile?, dataVersion: Long?, regulation: String?,
    pictures: OfflineStatus, onRetryLive: (Boolean) -> Unit, onCheckFiles: () -> Unit, onDownloadPictures: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val now = files.now
    val wide = Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()
    HelpInTopBar(DATA_STATUS_HELP) // wave 3 item 6: the page's explainers sit behind the top bar's "?"
    LazyColumn(
        modifier, contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = 4.dp, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            SettingsGroup("Live data", IconMeaning.Meta, wide) {
                // The app's format first: its ladder is the one every screen shows.
                listOf(doubles, !doubles).forEachIndexed { i, d ->
                    if (i > 0) PixelDivider()
                    LiveRankingsRow(d, files, retry[d] ?: LiveRetryState(), onRetryLive, selected = i == 0)
                }
                PixelDivider()
                SourceRow(liveSetsStatus(formatName(doubles), files.live[doubles], now))
                // The credit, exact and linked, whenever a saved ladder is described here.
                files.live[doubles]?.rankingsBuiltAt?.let { built ->
                    PixelDivider()
                    DataSourceLine(sourceLabel(live = true, updated = dateText(Instant.ofEpochMilli(built).atOffset(ZoneOffset.UTC).toLocalDate().toString())), null, null, format = formatName(doubles))
                }
            }
        }
        item {
            SettingsGroup("App data files", IconMeaning.GameData, wide) {
                SourceRow(gameDataStatus(dataVersion, regulation, files.game.downloadSavedAt, files.game.lastCheckAt, now))
                PixelDivider()
                SourceRow(smogonStatus(usage, files.origin("usage.json"), doubles, now))
                PixelDivider()
                SourceRow(tournamentStatus(tournaments, teamLists, files.origin("tournaments.json"), now))
                PixelDivider()
                val checking = fileCheck == DataCheckState.Checking
                ActionSettingRow(
                    "Check for new files", filesCheckedShort(files.game.lastCheckAt, files.metaCheckAt, now),
                    SettingButton(if (checking) "Checking…" else "Check data", onCheckFiles, enabled = !checking, spokenText = if (checking) "Checking…" else "Check for new data files"),
                    below = if (dataCheckText(fileCheck).isEmpty()) null else ({ Text(dataCheckText(fileCheck), style = MaterialTheme.pokiType.body) }),
                )
            }
        }
        item {
            SettingsGroup("Pictures", IconMeaning.Appearance, wide) {
                ActionSettingRow(
                    "Offline pictures", pictures.text,
                    if (pictures.canDownload) SettingButton("Download now", onDownloadPictures, shorter = listOf("Download")) else null,
                    below = if (pictures.note == null) null else ({ Text(pictures.note, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }),
                )
            }
        }
    }
}

private fun formatName(doubles: Boolean) = if (doubles) "Doubles" else "Singles"

/** Wave 3 item 6: what the page used to say in open paragraphs, behind the top bar's "?". */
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

/** A live ladder row with its Retry: the button sends only when [liveRetry] allows it; otherwise the note says when it may. */
@Composable
private fun LiveRankingsRow(doubles: Boolean, files: DataStatusFiles, state: LiveRetryState, onRetry: (Boolean) -> Unit, selected: Boolean) {
    val status = liveRankingsStatus(formatName(doubles), files.live[doubles], files.now, selected)
    val gate = liveRetry(files.live[doubles]?.rankingsFetchedAt, files.backoffUntil, files.now)
    val note = state.result ?: liveRetryNote(gate)
    var open by rememberSaveable(status.title) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            SourceHead(status, open, { open = !open }, Modifier.weight(1f))
            SettingButtonView(
                SettingButton(
                    if (state.running) "Fetching…" else "Try again", { onRetry(doubles) }, enabled = !state.running && gate == LiveRetry.Allowed,
                    shorter = listOf("Retry"), spokenText = "Try live rankings again, ${formatName(doubles)}",
                ),
            )
        }
        if (open) SourceLines(status)
        if (note != null) OneLineText(note, Modifier.padding(top = 4.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A source with no action (wave 3): its title over one status line; a tap opens the full lines under it. */
@Composable
private fun SourceRow(status: SourceStatus) {
    var open by rememberSaveable(status.title) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        SourceHead(status, open, { open = !open }, Modifier.fillMaxWidth().heightIn(min = 48.dp))
        if (open) SourceLines(status)
    }
}

/**
 * The row's head: the title, then the badge (the status ✓ / ▲ glyph and a word, never colour alone; neutral states a word only)
 * with the age, one line each. Tapping it opens or closes the lines; the chevron says which.
 */
@Composable
private fun SourceHead(status: SourceStatus, open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val tone = sourceTone(status.state)
    Row(
        modifier.pixelClickable(role = Role.Button, onClickLabel = if (open) "Hide details" else "Show details", onClick = onToggle)
            .semantics(mergeDescendants = true) { stateDescription = if (open) "Details shown" else "Details hidden" },
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            OneLineText(status.title, style = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.Medium))
            Row(
                Modifier.padding(top = 2.dp).clearAndSetSemantics { contentDescription = "Status: ${status.state.word}. ${sourceSummary(status).substringAfter(" · ", "")}" },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatusMark(tone)
                OneLineText(sourceSummary(status), style = MaterialTheme.pokiType.body, color = if (tone == StatusTone.NEUTRAL) c.onSurfaceVariant else c.onSurface)
            }
        }
        PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null, size = 16.dp, tint = c.onSurfaceVariant)
    }
}

/** The full lines of an opened row, plain and wrapped (details, so they may take two lines). */
@Composable
private fun SourceLines(status: SourceStatus) = Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
    status.lines.forEach { Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

private const val PREVIEW_NOW = 1_798_286_400_000L // 26 Dec 2026, 12:00 UTC

@Composable
private fun DataStatusPreview(dark: Boolean, files: DataStatusFiles, retry: Map<Boolean, LiveRetryState> = emptyMap()) = PokiHelpTheme(darkTheme = dark) {
    Surface {
        DataStatusContent(
            doubles = true, files = files, retry = retry, fileCheck = DataCheckState.Idle, usage = null, tournaments = null, teamLists = null,
            dataVersion = 202612132, regulation = "Reg M-D", pictures = offlineStatus(SpriteProgress(800, 800, 1_334_603, running = false)),
            onRetryLive = {}, onCheckFiles = {}, onDownloadPictures = {},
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
