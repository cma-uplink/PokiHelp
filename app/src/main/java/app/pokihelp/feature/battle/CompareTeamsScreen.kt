package app.pokihelp.feature.battle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.feature.teams.TeamPickerRow
import app.pokihelp.feature.teams.brainui.GradeSquare
import app.pokihelp.feature.teams.brainui.ReasonLine
import app.pokihelp.feature.teams.brainui.gradeView
import app.pokihelp.feature.teams.teamLabel
import app.pokihelp.ui.LocalAppContainer

/** Names shown under a threat count before "+N more". */
private const val NAMES_SHOWN = 4

/** Route TEAM_COMPARE (wave 2, item 4): two teams side by side. [aId]: the team it opened from; [bId]: null picks another team. */
@Composable
fun CompareTeamsScreen(data: GameData, aId: String?, bId: String?) {
    val container = LocalAppContainer.current
    val vm: CompareTeamsViewModel = viewModel(
        key = "compareteams-$aId-$bId-${data.dataVersion}",
        factory = viewModelFactory {
            initializer { CompareTeamsViewModel(data, savedTeams(container.teams.teams, container.teamSaver.pending), container.brainHub.brains(data), aId, bId) }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state
    if (s == null) SkeletonPage(Modifier.padding(screenPadding()))
    else CompareTeamsContent(data, s, vm::onA, vm::onB, vm::onSwap)
}

@Composable
fun CompareTeamsContent(
    data: GameData, state: CompareUiState, onA: (String) -> Unit, onB: (String) -> Unit, onSwap: () -> Unit, modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding()).padding(top = Rhythm.block, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        if (state.teams.isEmpty()) {
            EmptyState(BittoPose.NoTeams, "No teams yet", "Make a team in Teams first.")
            return@Column
        }
        TeamPickerRow(state.teams, state.aId, onA, label = "Team A")
        TeamPickerRow(state.teams, state.bId, onB, label = "Team B")
        state.message?.let { ReasonLine(Reason("compare:message", it)) }
        val a = state.a
        val b = state.b
        if (a == null || b == null) return@Column
        val nameA = teamLabel(a.team.name)
        val nameB = teamLabel(b.team.name)
        PixelButton("Swap sides", onSwap, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.compare, shorter = listOf("Swap"))
        SectionCard("Grade") {
            Columns(
                { TeamHead(data, a.team, nameA); GradeSquare(gradeView(a.score)) },
                { TeamHead(data, b.team, nameB); GradeSquare(gradeView(b.score)) },
            )
            gradeRows(a, b).forEach { RowView(it, nameA, nameB) }
        }
        SectionCard("Gaps") {
            val rows = gapRows(a, b)
            if (rows.isEmpty()) Text("No gaps on either team.", style = MaterialTheme.pokiType.body)
            else rows.forEach { RowView(it, nameA, nameB) }
        }
        SectionCard("Meta threats") {
            val rows = threatRows(a, b)
            RowView(rows[0], nameA, nameB)
            Names(a.noAnswer, b.noAnswer)
            RowView(rows[1], nameA, nameB)
            Names(a.oneAnswer, b.oneAnswer)
        }
        SectionCard("Speed") {
            val rows = speedRows(a, b)
            RowView(rows[0], nameA, nameB)
            RowView(rows[1], nameA, nameB)
            Names(a.speed.control, b.speed.control)
            rows.drop(2).forEach { RowView(it, nameA, nameB) }
        }
    }
}

/** Two equal columns. */
@Composable
private fun Columns(left: @Composable () -> Unit, right: @Composable () -> Unit) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { left() }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { right() }
    }

/** The team's name on one line over its six sprites; the sprites are silent (the name speaks). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamHead(data: GameData, team: Team, name: String) {
    OneLineText(name, Modifier.semantics { contentDescription = name }, style = MaterialTheme.pokiType.cardTitle)
    FlowRow(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        team.slots.forEach { s ->
            val sp = s.speciesId?.let(data.speciesById::get) ?: return@forEach
            SpriteSlot(sp.spriteId, sp.types.first(), 32.dp, shiny = s.shiny, contentDescription = displayName(sp), peekable = false)
        }
    }
}

/** A label over the two values; the side ahead is in ink, bold, with a check. Spoken as one line ([compareSpoken]). */
@Composable
private fun RowView(row: CompareRow, nameA: String, nameB: String) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = 40.dp).clearAndSetSemantics { contentDescription = compareSpoken(row, nameA, nameB) },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        OneLineText(row.label, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Columns({ Value(row.a, row.ahead == Ahead.A) }, { Value(row.b, row.ahead == Ahead.B) })
    }
}

@Composable
private fun Value(text: String, ahead: Boolean) {
    val c = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (ahead) PixelIcon(PixelIcons.check, null, size = 12.dp)
        val style = MaterialTheme.pokiType.body.let { if (ahead) it.copy(fontWeight = FontWeight.Bold) else it }
        OneLineText(text, style = style, color = if (ahead) c.onSurface else c.onSurfaceVariant)
    }
}

/** Up to [NAMES_SHOWN] names per side, one a line, then "+N more". */
@Composable
private fun Names(a: List<String>, b: List<String>) {
    if (a.isEmpty() && b.isEmpty()) return
    @Composable
    fun list(names: List<String>) {
        names.take(NAMES_SHOWN).forEach { OneLineText(it, style = MaterialTheme.pokiType.body) }
        if (names.size > NAMES_SHOWN) OneLineText("+${names.size - NAMES_SHOWN} more", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Columns({ list(a) }, { list(b) })
}
