package app.pokihelp.feature.teams.history

import app.pokihelp.AppIdentity
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.feature.teams.share.ShareIcons
import app.pokihelp.feature.teams.SheetAction
import app.pokihelp.feature.teams.ActionSheet
import app.pokihelp.core.designsystem.components.PixelIconButton
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamVersion
import app.pokihelp.core.data.VERSION_LABEL_MAX
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.AppIcons
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelSnackbarHost
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.teams.StatusTag
import app.pokihelp.feature.teams.StatusTone
import app.pokihelp.ui.LocalAppContainer
import java.time.ZoneId

/** H15, route TEAM_HISTORY (spec 10.4): versions newest first, with Restore, Compare and Name. */
@Composable
fun HistoryScreen(data: GameData, teamId: String, onCompare: (a: String, b: String) -> Unit) {
    val container = LocalAppContainer.current
    val vm: HistoryViewModel = viewModel(
        key = "history-$teamId-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                HistoryViewModel(data, teamId, container.teams.teams, container.teamSaver.pending, container.teamHistory, apply = container.teamEdits::apply)
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }
    Box(Modifier.fillMaxSize()) {
        val s = state
        when {
            s == null -> SkeletonBlock(Modifier.fillMaxWidth().padding(screenPadding()).heightIn(min = 240.dp))
            s.teamsError -> EmptyState(BittoPose.Error, "Teams couldn't be read", "Your saved teams are kept and were not changed. Close and reopen ${AppIdentity.APP_NAME}, then try again.")
            s.current == null -> EmptyState(BittoPose.Error, "Team not found", "It may have been deleted.")
            else -> HistoryContent(s, onRestore = vm::restore, onName = { v, label -> vm.rename(teamId, v, label) }, onCompare = onCompare)
        }
        PixelSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/** Version time labels for this device: its zone and its 12/24 h setting. */
@Composable
internal fun rememberTimeLabel(): (Long) -> String {
    val is24h = DateFormat.is24HourFormat(LocalContext.current)
    val now = remember { System.currentTimeMillis() }
    return remember(is24h, now) { { at -> timeLabel(at, now, ZoneId.systemDefault(), is24h) } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryContent(
    state: HistoryUi,
    onRestore: (TeamVersion, String) -> Unit,
    onName: (TeamVersion, String) -> Unit,
    onCompare: (a: String, b: String) -> Unit,
    label: (Long) -> String = rememberTimeLabel(),
) {
    var picking by rememberSaveable { mutableStateOf<String?>(null) } // the first version chosen for Compare
    var naming by rememberSaveable { mutableStateOf<String?>(null) }
    val first = state.versions.firstOrNull { it.id == picking }
    Column(Modifier.fillMaxSize()) {
    // The compare banner stays above the list: picking a version far down must still show "Compare with now" and Cancel.
    if (first != null) PixelCard(Modifier.padding(start = screenPadding(), end = screenPadding(), top = Rhythm.block)) {
        Text("Pick a version to compare with, or compare with now", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.body)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PixelButton("Compare now", { onCompare(first.id, "now"); picking = null }, icon = PixelIcons.compare, shorter = listOf("With now"), spokenText = "Compare with now")
            PixelButton("Cancel", { picking = null }, style = PixelButtonStyle.Secondary)
        }
    }
    LazyColumn(
        Modifier.fillMaxWidth().weight(1f),
        contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = Rhythm.block, bottom = Spacing.xl + 64.dp), // room for the snackbar
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        if (state.historyError) item { InfoLine("Some earlier versions couldn't be read. New versions are still saved.") }
        if (state.versions.isEmpty()) item {
            EmptyState(BittoPose.Searching, "No versions yet", "Changes are saved here a few seconds after you stop editing.")
        }
        items(state.versions, key = { it.id }) { v ->
            VersionRow(
                v, label(v.at), state.changes[v.id].orEmpty(), isOldest = v === state.versions.last(), picking = first,
                onRestore = { onRestore(v, label(v.at)) },
                onCompare = { picking = v.id },
                onPick = {
                    val (a, b) = listOf(first!!, v).sortedBy { it.at }
                    onCompare(a.id, b.id)
                    picking = null
                },
                onName = { naming = v.id },
            )
        }
    }
    }
    state.versions.firstOrNull { it.id == naming }?.let { v ->
        NameSheet(v.label.orEmpty(), onSave = { onName(v, it); naming = null }, onDismiss = { naming = null })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VersionRow(
    v: TeamVersion, time: String, changes: List<String>, isOldest: Boolean, picking: TeamVersion?,
    onRestore: () -> Unit, onCompare: () -> Unit, onPick: () -> Unit, onName: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    PixelCard {
        // One options button per version (Restore, Compare, Name) keeps each entry to its time and change line.
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                FlowRow(
                    Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(time, style = MaterialTheme.pokiType.cardTitle)
                    if (v.label != null) StatusTag(v.label, PixelIcons.starFilled, StatusTone.NEUTRAL)
                    else StatusTag(kindWord(v.kind), PixelIcons.clock, StatusTone.NEUTRAL)
                }
                when {
                    changes.isNotEmpty() -> {
                        Text(changes.first(), Modifier.semantics { contentDescription = spokenArrows(changes.first()) }, style = MaterialTheme.pokiType.body)
                        if (changes.size > 1) Text(
                            "+ ${changes.size - 1} more ${if (changes.size == 2) "change" else "changes"}",
                            style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant,
                        )
                    }
                    isOldest -> Text("The oldest saved version", style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
                }
            }
            if (picking != null) PixelButton("Pick", onPick, style = PixelButtonStyle.Secondary, icon = PixelIcons.compare, spokenText = "Compare with the version from $time")
            else PixelIconButton(ShareIcons.more, "Options for the version from $time", { menu = true })
        }
    }
    if (menu) ActionSheet(time, listOf(
        SheetAction("Restore", AppIcons[IconMeaning.Restore], "Make this the current team. The current team is kept in History.", onRestore),
        SheetAction("Compare", PixelIcons.compare, "See what changed between this and another version.", onCompare),
        SheetAction(if (v.label == null) "Name" else "Rename", PixelIcons.star, "Give this version a name so it is easy to find.", onName),
    )) { menu = false }
}

@Composable
private fun InfoLine(text: String) = Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    StatusTag("Note", PixelIcons.info, StatusTone.WARN)
    Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
}

/** Name or rename a version, up to [VERSION_LABEL_MAX] characters; "Remove name" clears it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun NameSheet(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(current) }
    val c = MaterialTheme.colorScheme
    PixelBottomSheet(onDismiss) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            Text("Name this version", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            BasicTextField(
                name, { name = it.take(VERSION_LABEL_MAX) },
                Modifier.fillMaxWidth().heightIn(min = Dense.searchHeight).semantics { contentDescription = "Version name" }
                    .pixelSurface(shape = PixelShapes.c4, fill = MaterialTheme.pokiColors.raisedFill, shadowOffset = 2.dp),
                textStyle = MaterialTheme.pokiType.body.copy(color = c.onSurface), singleLine = true, cursorBrush = SolidColor(c.onSurface),
                decorationBox = { inner ->
                    Box(Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                        if (name.isEmpty()) Text("For example: Before the Rain swap", style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
                        inner()
                    }
                },
            )
            Text("${name.length} of $VERSION_LABEL_MAX characters", style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PixelButton("Save", { onSave(name) }, icon = PixelIcons.check, enabled = name.isNotBlank())
                if (current.isNotEmpty()) PixelButton("Remove name", { onSave("") }, style = PixelButtonStyle.Secondary)
            }
        }
    }
}

private fun sampleUi(): HistoryUi {
    val t = Team("t", "Rain")
    val vs = listOf(TeamVersion("b", 2, t, label = "Before the swap"), TeamVersion("a", 1, t, kind = "opened"))
    return HistoryUi(t, false, vs, mapOf("b" to listOf("Garchomp: item Life Orb → Choice Scarf", "Garchomp: Spe SP 30 → 32")), false)
}

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun HistoryLight() =
    PokiHelpTheme(darkTheme = false) { Surface { HistoryContent(sampleUi(), { _, _ -> }, { _, _ -> }, { _, _ -> }, label = { "Today 14:32" }) } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun HistoryDark() =
    PokiHelpTheme(darkTheme = true) { Surface { HistoryContent(sampleUi(), { _, _ -> }, { _, _ -> }, { _, _ -> }, label = { "Yesterday 09:10" }) } }
