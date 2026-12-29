package app.pokihelp.feature.builder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.GradeSize
import app.pokihelp.core.designsystem.components.GradeTile
import app.pokihelp.core.designsystem.components.DialogTitle
import app.pokihelp.core.designsystem.components.MiniTag
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.anchorTarget
import app.pokihelp.core.domain.builder.BuildStep
import app.pokihelp.core.domain.builder.FinishedTeams
import app.pokihelp.core.domain.builder.OwnFit
import app.pokihelp.core.domain.builder.OwnVerdict
import app.pokihelp.core.domain.builder.SpeedChoice
import app.pokihelp.core.domain.builder.Stopper
import app.pokihelp.core.domain.builder.pointsPlace
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.AccentToggle
import app.pokihelp.feature.teams.brainui.AnchorHeader
import app.pokihelp.feature.teams.brainui.EDIT_SET
import app.pokihelp.feature.teams.brainui.EngineFailed
import app.pokihelp.feature.teams.brainui.EngineLinkRow
import app.pokihelp.feature.teams.brainui.EngineProgress
import app.pokihelp.feature.teams.brainui.EngineTimeout
import app.pokihelp.feature.teams.brainui.MarkedLine
import app.pokihelp.feature.teams.brainui.buildSummary
import app.pokihelp.feature.teams.brainui.gradeView
import app.pokihelp.feature.teams.page.gradeLines
import kotlin.math.roundToInt

/** Lines a step shows before the rest folds. */
private const val LINES_SHOWN = 3

private fun toneOf(t: Tone) = when (t) { Tone.GOOD -> StatusTone.GOOD; Tone.WARN -> StatusTone.WARN; Tone.BAD -> StatusTone.BAD; else -> StatusTone.NEUTRAL }

/** What stands under the six places. */
@Composable
internal fun ColumnScope.BuildBody(ui: BuildUi, data: GameData, act: BuildActions) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    ui.progress?.let { p -> return EngineProgress(p.trying ?: "Filling the rest…", "${(p.share * 100).roundToInt()}%", p.share, null, countAfterWords = true) }
    ui.trouble?.let { EngineFailed("Couldn't work this out. Your picks are kept.", act.onRetry, Modifier.padding(vertical = Spacing.sm)) }
    if (ui.saveFailed) MarkedLine("Couldn't save the team. Try again.", StatusTone.BAD, Modifier.padding(vertical = Spacing.sm))
    ui.finished?.let { return Finished(it, ui.shown, data, act) }
    Text(ui.step.label, Modifier.padding(top = Spacing.xs).semantics { heading() }, style = t.title)
    val v = ui.view
    v?.formNote?.let { Text(it, style = t.caption, color = soft) }
    if (ui.step == BuildStep.SET && ui.main != null) SetHead(ui, data, act)
    if (v == null) { if (ui.trouble == null) SkeletonRows(count = 3); return }
    when (ui.step) {
        BuildStep.SET -> { SectionLabel("What it does"); Lines(v.lines, all = true) }
        BuildStep.SPEED -> Speeds(v.speeds, ui, act)
        BuildStep.STOPS -> { v.stoppers.forEach { StopperRow(it) }; Lines(v.lines, all = true) }
        BuildStep.HELP, BuildStep.SUPPORT, BuildStep.GAPS -> {
            Lines(v.lines)
            if (ui.full) Text("All six are chosen", Modifier.padding(vertical = Spacing.sm), style = t.body, color = soft)
            v.choices.forEach { ChoiceCards(it, data, act.onAdd, act.onNotForMe, act.onOwn) }
        }
        BuildStep.FINISH -> FinishStep(ui, data, v.lines)
    }
}

/** A step's lines: the first three, the rest behind "+N more" unless [all] are wanted. */
@Composable
private fun Lines(lines: List<Reason>, all: Boolean = false) {
    if (lines.isEmpty()) return
    var more by rememberSaveable(lines.first().key) { mutableStateOf(false) }
    val rest = if (all) 0 else lines.size - LINES_SHOWN
    Column(Modifier.padding(vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        (if (more || rest <= 0) lines else lines.take(LINES_SHOWN)).forEach { MarkedLine(it.text, toneOf(it.tone)) }
    }
    if (rest > 0) AccentToggle(if (more) "Show less" else "+$rest more", more, "$rest more lines") { more = !more }
}

// ---------------------------------------------------------------- 1: the set

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetHead(ui: BuildUi, data: GameData, act: BuildActions) {
    val main = ui.main ?: return
    val species = anchorTarget(data, main)?.speciesId
    val slot = ui.slots.firstOrNull { it.speciesId == species }
    AnchorHeader(data, main, slot, act.onChange)
    if (slot == null || slot.moves.all { it == null }) return
    SectionLabel("Tap to lock")
    slot.moves.indices.chunked(if (LocalDensity.current.fontScale >= 1.5f) 1 else 2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            pair.forEach { i ->
                val name = slot.moves[i]?.let { data.movesById[it]?.name }
                Box(Modifier.weight(1f)) { if (name != null) LockChip(name, i in slot.keep, Modifier.fillMaxWidth()) { act.onKeepMove(i) } }
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        LockPart.entries.forEach { p ->
            val l = slot.locks
            LockChip(p.label, when (p) { LockPart.ITEM -> l.item; LockPart.ABILITY -> l.ability; LockPart.NATURE -> l.nature; LockPart.POINTS -> l.points }) { act.onKeepPart(p) }
        }
    }
    EngineLinkRow(EDIT_SET, null, act.onEditSet)
    PixelDivider()
}

@Composable
private fun LockChip(label: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) =
    PixelFilterChip(label, on, onClick, modifier, leading = if (on) ({ PixelGlyph(Glyphs.lock) }) else null, maxLines = 1, spoken = "Lock $label")

// ---------------------------------------------------------------- 2: the speed plan

@Composable
private fun Speeds(speeds: List<SpeedChoice>, ui: BuildUi, act: BuildActions) = Column(Modifier.padding(top = Spacing.sm).selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    val mine = speeds.firstOrNull { it.style == ui.style } ?: speeds.firstOrNull { it.advised }
    speeds.forEach { SpeedRow(it, it === mine) { act.onStyle(it.style) } }
}

private fun planName(s: SpeedChoice) = if (s.plan == app.pokihelp.core.domain.brain.SpeedPlan.NONE) "Neither" else s.style.label

/** One plan: how many of the top it moves before; the chosen one stands open with what it wins and loses. */
@Composable
private fun SpeedRow(s: SpeedChoice, on: Boolean, onClick: () -> Unit) {
    val pick = MaterialTheme.selection
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    val ink = if (on) pick.content else c.onSurface
    val count = "Moves before ${s.firstAfter} of the top ${s.of}" + if (s.firstAfter == s.firstBefore) "" else ", now ${s.firstBefore}"
    Column {
        Box(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).selectable(on, role = Role.RadioButton, onClick = onClick)
                .pixelSurface(PixelShapes.c4, if (on) pick.fill else MaterialTheme.pokiColors.raisedFill, if (on) pick.fill else c.outline)
                .semantics(mergeDescendants = true) {},
            contentAlignment = Alignment.CenterStart,
        ) {
            if (on) Box(Modifier.matchParentSize()) { SelectedNotch(pick.notch) }
            Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(planName(s), style = t.cardTitle, color = ink)
                    Text(count, style = t.caption, color = ink)
                }
                if (s.advised) MiniTag("Advised", dense = true)
            }
        }
        if (on) Column(Modifier.padding(vertical = Spacing.sm), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            s.good.forEach { MarkedLine(it, StatusTone.GOOD) }
            s.bad.forEach { MarkedLine(it, StatusTone.WARN) }
        }
    }
}

// ---------------------------------------------------------------- 3: what stops it

/** A type it is weak to with the attacks that bring it: the first two, the rest behind a tap. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StopperRow(s: Stopper) = Column(Modifier.padding(top = Spacing.sm)) {
    var more by rememberSaveable(s.type) { mutableStateOf(false) }
    FlowRow(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), itemVerticalAlignment = Alignment.CenterVertically) {
        TypeChip(s.type)
        Text(if (s.multiplier >= 4.0) "4× damage" else "2× damage", style = MaterialTheme.pokiType.cardTitle)
        Text(if (s.foes.size == 1) "1 top Pokémon brings it" else "${s.foes.size} top Pokémon bring it", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Column(Modifier.padding(vertical = Spacing.xs)) {
        s.foes.zip(s.damage).take(if (more) Int.MAX_VALUE else 2).forEach { (foe, hit) -> Text("$foe, $hit", style = MaterialTheme.pokiType.body) }
    }
    if (s.foes.size > 2) AccentToggle(if (more) "Show less" else "+${s.foes.size - 2} more", more, "${s.foes.size - 2} more with ${s.type} attacks") { more = !more }
    PixelDivider()
}

// ---------------------------------------------------------------- 7: the sets, and the finished teams

@Composable
private fun FinishStep(ui: BuildUi, data: GameData, lines: List<Reason>) {
    ui.score?.let { GradeRow(it); PixelDivider() }
    if (!ui.full) MarkedLine("${ui.slots.size - ui.filled} ${if (ui.slots.size - ui.filled == 1) "place is" else "places are"} still empty", StatusTone.WARN, Modifier.padding(vertical = Spacing.xs))
    val by = lines.groupBy(::pointsPlace)
    ui.slots.forEachIndexed { i, s -> if (s.speciesId != null) MemberRow(s, data, by[i].orEmpty().map { it.text }) }
    Lines(by[null].orEmpty(), all = true)
}

/** A member with its whole set in a line, and what its Stat Points are for. */
@Composable
private fun MemberRow(slot: TeamSlot, data: GameData, points: List<String>) {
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
private fun GradeRow(score: TeamScore) {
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

@Composable
private fun Finished(f: FinishedTeams, shown: Int, data: GameData, act: BuildActions) {
    val t = MaterialTheme.pokiType
    Text(if (f.teams.size > 1) "${f.teams.size} teams that play differently" else if (f.teams.isEmpty()) "No team found" else "Your team", Modifier.padding(vertical = Spacing.xs).semantics { heading() }, style = t.title)
    if (f.teams.size > 1) TeamCells(f, shown, act.onShow)
    f.teams.getOrNull(shown)?.let { team ->
        GradeRow(team.score)
        Text(team.plays, Modifier.padding(bottom = Spacing.xs), style = t.body)
        team.differs?.let { Text(it, Modifier.padding(bottom = Spacing.xs), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            team.beats.forEach { MarkedLine(it, StatusTone.GOOD) }
            team.risks.forEach { MarkedLine(it, StatusTone.WARN) }
        }
        SectionLabel("The six", Modifier.padding(top = Spacing.sm))
        team.slots.forEach { MemberRow(it, data, emptyList()) }
    }
    f.fewer?.let { Text(it, Modifier.padding(vertical = Spacing.sm), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    if (f.timedOut) EngineTimeout("Keep looking", act.onFinish)
}

@Composable
private fun TeamCells(f: FinishedTeams, shown: Int, onShow: (Int) -> Unit) = Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    val pick = MaterialTheme.selection
    val c = MaterialTheme.colorScheme
    f.teams.forEachIndexed { i, team ->
        val on = i == shown
        val ink = if (on) pick.content else c.onSurface
        val view = gradeView(team.score)
        Box(
            Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp).selectable(on, role = Role.RadioButton) { onShow(i) }
                .pixelSurface(PixelShapes.c4, if (on) pick.fill else MaterialTheme.pokiColors.raisedFill, if (on) pick.fill else c.outline)
                .semantics(mergeDescendants = true) { contentDescription = "Team ${i + 1}, ${view.spoken}" },
            contentAlignment = Alignment.Center,
        ) {
            if (on) Box(Modifier.matchParentSize()) { SelectedNotch(pick.notch) }
            Column(Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Team ${i + 1}", style = MaterialTheme.pokiType.caption, color = ink, maxLines = 1)
                Text("${view.square} · ${team.score.total.roundToInt()}", style = MaterialTheme.pokiType.cardTitle, color = ink, maxLines = 1)
            }
        }
    }
}

// ---------------------------------------------------------------- a Pokémon chosen by hand

/** What the builder thinks of a Pokémon the player named: both sides, and Add whatever it says. [v] null: still being worked out. */
@Composable
internal fun OwnDialog(v: OwnVerdict?, data: GameData, onAdd: () -> Unit, onDismiss: () -> Unit) = PixelDialog(onDismiss) { OwnBody(v, data, onAdd, onDismiss) }

@Composable
internal fun ColumnScope.OwnBody(v: OwnVerdict?, data: GameData, onAdd: () -> Unit, onDismiss: () -> Unit) {
    DialogTitle(v?.let { displayName(data, it.speciesId) } ?: "Your own pick", onDismiss)
    if (v == null) { EngineProgress("Trying it on the team…", null, null, null); return }
    val tone = when (v.fit) { OwnFit.GREAT -> StatusTone.GOOD; OwnFit.CATCH -> StatusTone.WARN; OwnFit.RISKY -> StatusTone.BAD }
    MarkedLine(v.impossible ?: v.fit.label, if (v.impossible != null) StatusTone.BAD else tone)
    Column(Modifier.padding(vertical = Spacing.sm), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        v.good.forEach { MarkedLine(it.text, StatusTone.GOOD) }
        v.catches.forEach { MarkedLine(it.text, StatusTone.WARN) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PixelButton("Cancel", onDismiss, Modifier.weight(1f), style = PixelButtonStyle.Secondary, maxLines = 1, pad = 8.dp)
        if (v.slots != null) PixelButton(if (v.fit == OwnFit.GREAT) "Add" else "Add anyway", onAdd, Modifier.weight(1f), shorter = listOf("Add"), maxLines = 1, pad = 8.dp)
    }
}
