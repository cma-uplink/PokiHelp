package app.pokihelp.feature.teams.history

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamVersion
import app.pokihelp.core.data.VERSION_LABEL_MAX
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.MiniTag
import app.pokihelp.core.designsystem.components.NotFoundPage
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.StatusText
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.teams.NameDialog
import app.pokihelp.feature.teams.share.ShareIcons
import app.pokihelp.ui.LocalAppContainer
import java.time.ZoneId

/** The view model of a team's versions, for the History page and the Compare page's "Restore this version". */
@Composable
internal fun historyViewModel(data: GameData, teamId: String): HistoryViewModel {
    val container = LocalAppContainer.current
    return viewModel(
        key = "history-$teamId-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                HistoryViewModel(data, teamId, container.teams.teams, container.teamSaver.pending, container.teamHistory, apply = container.teamEdits::apply)
            }
        },
    )
}

/** Shows what [vm] has to say; a restore offers Undo. */
@Composable
internal fun HistoryMessages(vm: HistoryViewModel, snackbar: SnackbarHostState) = LaunchedEffect(vm) {
    vm.messages.collect { m ->
        if (m.undo == null) snackbar.showSnackbar(m.text)
        else if (snackbar.showResult(m.text, ResultKind.Success, "Undo") == SnackbarResult.ActionPerformed) vm.undoRestore(m)
    }
}

/** H15, route TEAM_HISTORY (TH): the versions newest first; a tap compares one with the team now, "⋯" also restores and names it. */
@Composable
fun HistoryScreen(data: GameData, teamId: String, onCompare: (a: String, b: String) -> Unit) {
    val vm = historyViewModel(data, teamId)
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    HistoryMessages(vm, snackbar)
    Box(Modifier.fillMaxSize()) {
        val s = state
        when {
            s == null -> SkeletonRows(Modifier.padding(screenPadding()), sprite = false)
            s.teamsError -> EmptyState(BittoPose.Error, "Teams couldn't be read", "Your saved teams are kept and were not changed. Close and reopen ${AppIdentity.APP_NAME}, then try again.")
            s.current == null -> NotFoundPage()
            else -> HistoryContent(s, onRestore = vm::restore, onName = { v, label -> vm.rename(teamId, v, label) }, onCompare = onCompare)
        }
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/** Version time labels for this device: its zone and its 12/24 h setting. */
@Composable
internal fun rememberTimeLabel(now: Long = remember { System.currentTimeMillis() }, zone: ZoneId = ZoneId.systemDefault()): (Long) -> String {
    val is24h = DateFormat.is24HourFormat(LocalContext.current)
    return remember(is24h, now, zone) { { at -> timeLabel(at, now, zone, is24h) } }
}

/** The clock part of a version's time for this device, in its 12/24 h setting; the day is the card's heading. */
@Composable
internal fun rememberClockLabel(zone: ZoneId = ZoneId.systemDefault()): (Long) -> String {
    val is24h = DateFormat.is24HourFormat(LocalContext.current)
    return remember(is24h, zone) { { at -> clockLabel(at, zone, is24h) } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryContent(
    state: HistoryUi,
    onRestore: (TeamVersion, String) -> Unit,
    onName: (TeamVersion, String) -> Unit,
    onCompare: (a: String, b: String) -> Unit,
    now: Long = remember { System.currentTimeMillis() },
    zone: ZoneId = ZoneId.systemDefault(),
    // The same now and zone as the day headings, so overriding one cannot split them.
    label: (Long) -> String = rememberTimeLabel(now, zone),
    clock: (Long) -> String = rememberClockLabel(zone),
) {
    var picking by rememberSaveable { mutableStateOf<String?>(null) } // the first version chosen to compare with another
    var naming by rememberSaveable { mutableStateOf<String?>(null) }
    var menu by rememberSaveable { mutableStateOf<String?>(null) }
    val first = state.versions.firstOrNull { it.id == picking }
    val days = remember(state.versions, now, zone) { versionDays(state.versions, now, zone) }
    Column(Modifier.fillMaxSize()) {
        // Above the list: picking a version far down must still show Cancel.
        if (first != null) Row(
            Modifier.padding(start = screenPadding(), end = screenPadding(), top = Spacing.xs).heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Pick a version to compare with ${label(first.at)}", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.body)
            PixelButton("Cancel", { picking = null }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact)
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = Spacing.xs, bottom = Spacing.xl + 64.dp), // room for the message
        ) {
            if (state.historyError) item { StatusText("Some earlier versions couldn't be read. New versions are still saved.", StatusTone.WARN, Modifier.padding(vertical = Spacing.sm)) }
            if (state.versions.isEmpty()) item { EmptyState(BittoPose.Searching, "No versions yet", "Every change is kept here") }
            days.forEachIndexed { d, (day, vs) ->
                item(key = "$day-${vs.first().id}", contentType = "day") { SectionLabel(day, Modifier.padding(top = if (d == 0) 0.dp else Spacing.md)) }
                itemsIndexed(vs, key = { _, v -> v.id }, contentType = { _, _ -> "version" }) { i, v ->
                    val isNow = v.id == state.nowId
                    VersionRow(
                        v, clock(v.at), state.lines[v.id] ?: kindWord(v.kind), spokenArrows((listOf(label(v.at)) + listOfNotNull(v.label) + state.changes[v.id].orEmpty().ifEmpty { listOf(state.lines[v.id].orEmpty()) }).joinToString(", ")),
                        isNow = isNow, divider = i < vs.lastIndex, picking = first != null,
                        onOpen = {
                            when {
                                first != null -> if (first.id != v.id) { val (a, b) = listOf(first, v).sortedBy { it.at }; onCompare(a.id, b.id); picking = null }
                                isNow -> menu = v.id // the team as it is: only its name can change
                                else -> onCompare(v.id, "now")
                            }
                        },
                        onMenu = { menu = v.id },
                    )
                }
            }
        }
    }
    state.versions.firstOrNull { it.id == menu }?.let { v ->
        val time = label(v.at)
        val isNow = v.id == state.nowId
        ActionSheet(time, listOfNotNull(
            if (isNow) null else SheetAction("Compare with now", PixelIcons.compare) { onCompare(v.id, "now") },
            if (isNow) null else SheetAction("Restore", Glyphs.undo.icon, null, null) { onRestore(v, time) },
            SheetAction("Name", Glyphs.pencil.icon, null, null) { naming = v.id },
            if (v.label != null) SheetAction("Remove name", PixelIcons.cross, null, null) { onName(v, "") } else null,
            if (state.versions.size > 2) SheetAction("Compare with another version", PixelIcons.compare, null, null) { picking = v.id } else null,
        )) { menu = null }
    }
    state.versions.firstOrNull { it.id == naming }?.let { v ->
        NameDialog("Name this version", "Version name", "Save", { onName(v, it); naming = null }, { naming = null }, v.label.orEmpty(), emptyError = null, maxChars = VERSION_LABEL_MAX)
    }
}

/**
 * One version: its clock time, its name over what it changed, or what it changed alone; "Now" on the newest, "⋯" on the others. A restored
 * version says so under its change. [spoken]: everything, with every change by itself.
 */
@Composable
private fun VersionRow(v: TeamVersion, clock: String, line: String, spoken: String, isNow: Boolean, divider: Boolean, picking: Boolean, onOpen: () -> Unit, onMenu: () -> Unit) = Column {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val kind = kindWord(v.kind).takeIf { (v.kind == "restore" || v.kind == "before-restore") && it != line }
    val menu = !isNow && !picking
    Row(Modifier.fillMaxWidth().heightIn(min = if (menu) 64.dp else 56.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = 56.dp).pixelClickable(role = Role.Button, onClickLabel = if (picking) "Compare with this version" else if (isNow) "Name" else "Compare with now", onClick = onOpen)
                .semantics(mergeDescendants = true) { contentDescription = spoken + if (isNow) ", now" else "" },
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(clock, Modifier.widthIn(min = if (clock.length > 5) 56.dp else 40.dp).clearAndSetSemantics {}, style = t.numberDense, color = soft, maxLines = 1, softWrap = false)
            Column(Modifier.weight(1f).clearAndSetSemantics {}) {
                Text(v.label ?: line, style = if (v.label != null) t.cardTitle else t.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                listOfNotNull(line.takeIf { v.label != null }, kind).takeIf { it.isNotEmpty() }?.let { Text(it.joinToString(" · "), style = t.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            if (isNow) MiniTag("Now", Modifier.clearAndSetSemantics {})
        }
        if (menu) PixelIconButton(ShareIcons.more, "Actions for $spoken", onMenu, Modifier.offset(x = 12.dp), boxed = false)
    }
    if (divider) PixelDivider()
}

private fun sampleUi(): HistoryUi {
    val t = Team("t", "Rain")
    val vs = listOf(TeamVersion("b", 2, t, label = "Before the swap"), TeamVersion("a", 1, t, kind = "opened"))
    return HistoryUi(t, false, vs, mapOf("b" to listOf("Garchomp: item Life Orb → Choice Scarf", "Garchomp: Spe SP 30 → 32")), false, mapOf("b" to "Garchomp: Choice Scarf, Stat Points", "a" to "Team made"))
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun HistoryLight() =
    PokiHelpTheme(darkTheme = false) { Surface { HistoryContent(sampleUi(), { _, _ -> }, { _, _ -> }, { _, _ -> }, label = { "Today 14:32" }) } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun HistoryDark() =
    PokiHelpTheme(darkTheme = true) { Surface { HistoryContent(sampleUi(), { _, _ -> }, { _, _ -> }, { _, _ -> }, label = { "Yesterday 09:10" }) } }
