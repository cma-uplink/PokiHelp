package app.pokihelp.feature.battle

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.CheckKind
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.TeamPickerRow
import app.pokihelp.feature.teams.brainui.ReasonLine
import app.pokihelp.feature.teams.teamLabel
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest

/** The label column; two team columns share the rest. */
private const val LABEL_SHARE = 122f
private const val VALUE_SHARE = 95f

internal val COMPARE_TEAMS_HELP = HelpTopic(
    "Compare teams",
    listOf("Two of your teams side by side, with the same score as on their pages.", "✓ marks the better value; equal values have no mark.", "Tap a group of rows for what they mean, and for the names behind the counts."),
)

/** Route TEAM_COMPARE (wave 2, item 4): two teams side by side. [aId]: the team it opened from; [bId]: null picks another team. */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun CompareTeamsScreen(data: GameData, aId: String?, bId: String?) {
    val container = LocalAppContainer.current
    val vm: CompareTeamsViewModel = viewModel(
        key = "compareteams-$aId-$bId", // no data version: an update must not drop the two choices
        factory = viewModelFactory {
            initializer {
                val game = MutableStateFlow(data)
                CompareTeamsViewModel(
                    savedTeams(container.teams.teams, container.teamSaver.pending), game.flatMapLatest { container.brainHub.brains(it) }, aId, bId,
                    saved = createSavedStateHandle(), game = game,
                )
            }
        },
    )
    LaunchedEffect(vm, data) { vm.onData(data) }
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state
    if (s == null) SkeletonPage(Modifier.padding(screenPadding()))
    else CompareTeamsContent(data, s, vm::onA, vm::onB, vm::onSwap)
}

/** The four groups of rows; a tap on one opens what its rows mean. */
private enum class RowGroup(val label: String) { GRADE("Grade"), GAPS("Gaps"), THREATS("Meta threats"), SPEED("Speed") }

@Composable
fun CompareTeamsContent(
    data: GameData, state: CompareUiState, onA: (String) -> Unit, onB: (String) -> Unit, onSwap: () -> Unit, modifier: Modifier = Modifier,
) {
    HelpInTopBar(COMPARE_TEAMS_HELP)
    var opened by rememberSaveable { mutableStateOf<RowGroup?>(null) }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Spacing.xs, bottom = Spacing.lg)) {
        if (state.teams.isEmpty()) {
            EmptyState(BittoPose.NoTeams, "No teams yet", "Make a team in Teams first.")
            return@Column
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                TeamPickerRow(state.teams, state.aId, onA, label = "Team A")
                TeamPickerRow(state.teams, state.bId, onB, label = "Team B")
            }
            PixelSurface(
                Modifier.width(48.dp).height(104.dp).semantics { contentDescription = "Swap sides" }, PixelShapes.c4,
                MaterialTheme.pokiColors.raisedFill, MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.outline, shadow = 2.dp, onClick = onSwap,
            ) { PixelIcon(PixelIcons.compare, null, Modifier.align(Alignment.Center), size = 16.dp) }
        }
        state.message?.let { ReasonLine(Reason("compare:message", it), Modifier.padding(top = Spacing.lg)) }
        val a = state.a
        val b = state.b
        if (a == null || b == null) return@Column
        val nameA = teamLabel(a.team.name)
        val nameB = teamLabel(b.team.name)
        Group(RowGroup.GRADE, { opened = it }) {
            Columns({ SectionLabel(RowGroup.GRADE.label, Modifier.offset(y = Spacing.sm)) }, { Six(data, a.team) }, { Six(data, b.team) }, Modifier.padding(top = Spacing.md, bottom = Spacing.sm), Alignment.Bottom)
            gradeRows(a, b).forEach { RowView(it, nameA, nameB) }
        }
        Section(RowGroup.GAPS, { opened = it }) {
            val rows = gapRows(a, b)
            if (rows.isEmpty()) Text("No gaps on either team.", style = MaterialTheme.pokiType.body) else rows.forEach { RowView(it, nameA, nameB) }
        }
        Section(RowGroup.THREATS, { opened = it }) { threatRows(a, b).forEach { RowView(it, nameA, nameB) } }
        Section(RowGroup.SPEED, { opened = it }) { speedRows(a, b).forEach { RowView(it, nameA, nameB) } }
    }
    val a = state.a
    val b = state.b
    opened?.let { g -> if (a != null && b != null) MeaningSheet(g, a, b) { opened = null } }
}

/**
 * A group of 26dp rows with one tap for all of them: a single row is too low for a 48dp target. The tap is a gesture and TalkBack
 * gets the action on the group's label, so each row stays its own line to read.
 */
@Composable
private fun Group(group: RowGroup, onOpen: (RowGroup) -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Column(
        modifier.fillMaxWidth().pointerInput(group) { detectTapGestures { onOpen(group) } }
            .semantics { customActions = listOf(CustomAccessibilityAction("What ${group.label} means") { onOpen(group); true }) },
    ) { content() }

@Composable
private fun Section(group: RowGroup, onOpen: (RowGroup) -> Unit, rows: @Composable () -> Unit) {
    Spacer(Modifier.height(Spacing.sm))
    PixelDivider()
    Group(group, onOpen) {
        SectionLabel(group.label, Modifier.padding(top = Spacing.sm))
        rows()
    }
}

@Composable
private fun Columns(label: @Composable () -> Unit, a: @Composable () -> Unit, b: @Composable () -> Unit, modifier: Modifier = Modifier, align: Alignment.Vertical = Alignment.CenterVertically) =
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = align) {
        Box(Modifier.weight(LABEL_SHARE)) { label() }
        Box(Modifier.weight(VALUE_SHARE)) { a() }
        Box(Modifier.weight(VALUE_SHARE)) { b() }
    }

/** The team's six in two rows of three; silent, the choice above names the team. */
@Composable
private fun Six(data: GameData, team: Team) = BoxWithConstraints {
    val side = minOf(28.dp, (maxWidth - Spacing.xs * 2) / 3) // a narrow phone: three smaller ones, not two and a sliver
    Column(Modifier.clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { team.slots.filter { it.speciesId != null }.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            row.forEach { s ->
                val sp = s.speciesId?.let(data.speciesById::get) ?: return@forEach
                SpriteSlot(sp.spriteId, sp.types.first(), side, shiny = s.shiny, contentDescription = displayName(sp), peekable = false, tapRetries = false)
            }
        }
    }
} }

/** The label, then the two values; the side ahead is in ink, bold, with a check. Spoken as one line ([compareSpoken]). */
@Composable
private fun RowView(row: CompareRow, nameA: String, nameB: String) =
    Box(Modifier.fillMaxWidth().heightIn(min = 26.dp).clearAndSetSemantics { contentDescription = compareSpoken(row, nameA, nameB) }, contentAlignment = Alignment.Center) {
        Columns({ Text(row.label, style = MaterialTheme.pokiType.body) }, { Value(row.a, row.ahead == Ahead.A) }, { Value(row.b, row.ahead == Ahead.B) })
    }

@Composable
private fun Value(text: String, ahead: Boolean) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.width(12.dp)) { if (ahead) StatusMark(StatusTone.GOOD) }
    val style = MaterialTheme.pokiType.body
    Text(text, style = if (ahead) style.copy(fontWeight = FontWeight.SemiBold) else style, color = if (ahead) c.onSurface else c.onSurfaceVariant)
}

/** What a group's rows mean; Meta threats and Speed also name what their counts count. */
@Composable
private fun MeaningSheet(group: RowGroup, a: CompareSide, b: CompareSide, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = group.label) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        when (group) {
            RowGroup.GRADE -> gradeRows(a, b).mapNotNull { r -> Part.entries.firstOrNull { it.label == r.label } }.forEach { Meaning(it.label, it.meaning) }
            RowGroup.GAPS -> gapRows(a, b).mapNotNull { r -> CheckKind.entries.firstOrNull { it.label == r.label } }.forEach { Meaning(it.label, it.meaning) }
            RowGroup.THREATS -> {
                Meaning("No answer", "Top threats none of the team beats.", a.team to a.noAnswer, b.team to b.noAnswer)
                Meaning("One answer", "Top threats only one member beats.", a.team to a.oneAnswer, b.team to b.oneAnswer)
            }
            RowGroup.SPEED -> {
                Meaning("Speed plan", "Trick Room or Tailwind when the team is built for it.")
                Meaning("Speed control", "Its moves and items that change who moves first.", a.team to a.speed.control, b.team to b.speed.control)
                Meaning("Fastest and slowest", "Speed in battle, with Choice Scarf and Iron Ball counted.")
            }
        }
    }
}

@Composable
private fun Meaning(label: String, text: String, vararg names: Pair<Team, List<String>>) = Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(label, style = MaterialTheme.pokiType.cardTitle)
    Text(text, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    names.forEach { (team, list) -> Text("${teamLabel(team.name)}: ${list.joinToString(", ").ifEmpty { "none" }}", style = MaterialTheme.pokiType.body) }
}
