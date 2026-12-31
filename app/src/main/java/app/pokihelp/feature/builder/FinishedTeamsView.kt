package app.pokihelp.feature.builder

import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.GradeSize
import app.pokihelp.core.designsystem.components.GradeTile
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.builder.FinishedTeams
import app.pokihelp.core.domain.builder.SurprisePlan
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.EngineTimeout
import app.pokihelp.feature.teams.brainui.MarkedLine
import app.pokihelp.feature.teams.brainui.TermText
import app.pokihelp.feature.teams.brainui.buildSummary
import app.pokihelp.feature.teams.brainui.gradeView
import app.pokihelp.feature.teams.page.gradeLines
import kotlin.math.roundToInt

/**
 * Up to three finished teams and a Surprise one, the one on screen with its grade, how it plays, what it beats, its risks and its six sets: the one place they
 * show, whether the team was built around a Pokémon or from nothing. [onMore]: the search stopped at the time limit and can go on.
 */
@Composable
internal fun FinishedTeamsView(f: FinishedTeams, shown: Int, data: GameData, onShow: (Int) -> Unit, onMore: () -> Unit) = Column {
    val t = MaterialTheme.pokiType
    Text(headline(f), Modifier.padding(vertical = Spacing.xs).semantics { heading() }, style = t.title)
    if (f.teams.size > 1) TeamCells(f, shown, onShow)
    f.teams.getOrNull(shown)?.let { team ->
        Box(Modifier.tourSpot(TourSpot.FinishedGrade)) { GradeRow(team.score) }
        Column(Modifier.tourSpot(TourSpot.FinishedWhy)) {
            TermText(team.plays, Modifier.padding(bottom = Spacing.xs))
            team.differs?.let { Text(it, Modifier.padding(bottom = Spacing.xs), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            team.surprise?.let { SurpriseLines(it) }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                team.beats.forEach { MarkedLine(it, StatusTone.GOOD) }
                team.risks.forEach { MarkedLine(it, StatusTone.WARN) }
            }
        }
        SectionLabel("The six", Modifier.padding(top = Spacing.sm))
        team.slots.forEach { MemberRow(it, data, emptyList()) }
    }
    if (f.teams.isNotEmpty()) f.fewer?.let { Text(it, Modifier.padding(vertical = Spacing.sm), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    else MarkedLine(f.fewer ?: NO_TEAM, StatusTone.WARN, Modifier.padding(vertical = Spacing.sm))
    if (f.timedOut) EngineTimeout(KEEP_LOOKING, onMore, spoken = "Keep looking for more teams")
}

@Composable
private fun TeamCells(f: FinishedTeams, shown: Int, onShow: (Int) -> Unit) {
    // Large text: two in a row, so every name can be read whole.
    val perRow = if (LocalDensity.current.fontScale > LARGE_TEXT) 2 else f.teams.size
    Column(Modifier.tourSpot(TourSpot.FinishedTeams).fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        f.teams.indices.chunked(perRow).forEach { TeamRow(f, it, shown, onShow) }
    }
}

private const val LARGE_TEXT = 1.3f

@Composable
private fun TeamRow(f: FinishedTeams, places: List<Int>, shown: Int, onShow: (Int) -> Unit) = Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    val pick = MaterialTheme.selection
    val c = MaterialTheme.colorScheme
    places.forEach { i ->
        val team = f.teams[i]
        val on = i == shown
        val ink = if (on) pick.content else c.onSurface
        val view = gradeView(team.score)
        val name = if (team.surprise != null) "Surprise" else "Team ${i + 1}"
        Box(
            Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp).selectable(on, role = Role.RadioButton) { onShow(i) }
                .pixelSurface(PixelShapes.c4, if (on) pick.fill else MaterialTheme.pokiColors.raisedFill, if (on) pick.fill else c.outline)
                .semantics(mergeDescendants = true) { contentDescription = "$name, ${view.spoken}" },
            contentAlignment = Alignment.Center,
        ) {
            if (on) Box(Modifier.matchParentSize()) { SelectedNotch(pick.notch) }
            Column(Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(name, style = MaterialTheme.pokiType.caption, color = ink, maxLines = 1)
                Text("${view.square} · ${team.score.total.roundToInt()}", style = MaterialTheme.pokiType.cardTitle, color = ink, maxLines = 1)
            }
        }
    }
}

private fun headline(f: FinishedTeams): String = when {
    f.teams.isEmpty() -> "No team found"
    f.safe < f.teams.size -> "${f.safe} ${if (f.safe == 1) "team" else "teams"} and a surprise"
    f.safe > 1 -> "${f.safe} teams that play differently"
    else -> "Your team"
}

/** The plan of the Surprise team: the turns in order, what it costs and what stops it. */
@Composable
private fun SurpriseLines(p: SurprisePlan) = Column(Modifier.padding(bottom = Spacing.sm), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    SectionLabel("The plan")
    p.turns.forEachIndexed { i, line -> Text("${i + 1}. $line", style = MaterialTheme.pokiType.body) }
    if (p.costs.isNotEmpty()) SectionLabel("What it costs")
    p.costs.forEach { MarkedLine(it, StatusTone.WARN) }
    SectionLabel("What stops it")
    p.stops.forEach { MarkedLine(it, StatusTone.WARN) }
}

/** A member with its whole set in a line, and what its Stat Points are for. */
@Composable
internal fun MemberRow(slot: TeamSlot, data: GameData, points: List<String>) {
    val form = battleSpecies(data, slot) ?: return
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SpriteSlot(form.spriteId, form.types.first(), Sprites.row, contentDescription = null)
        Column(Modifier.weight(1f)) {
            Text(displayName(form), style = MaterialTheme.pokiType.cardTitle)
            Text(buildSummary(slot, data), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            points.forEach { Text(it, style = MaterialTheme.pokiType.body) }
        }
    }
    PixelDivider()
}

@Composable
internal fun GradeRow(score: TeamScore) {
    val view = gradeView(score)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        GradeTile(view.square, view.tone, GradeSize.Large)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(view.headline, style = MaterialTheme.pokiType.cardTitle)
            gradeLines(score).forEach { Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
