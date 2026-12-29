package app.pokihelp.feature.builder

import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import androidx.compose.runtime.remember
import app.pokihelp.core.designsystem.components.filterLabelWidth
import app.pokihelp.core.designsystem.components.FoldRow
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.domain.builder.ChangeLimit
import app.pokihelp.core.domain.builder.BuilderTask
import app.pokihelp.core.domain.builder.BuilderStyle
import app.pokihelp.core.domain.builder.BuilderRequest
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.MiniTag
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.anchorTarget
import app.pokihelp.core.domain.builder.BuildStep
import app.pokihelp.core.domain.builder.SpeedChoice
import app.pokihelp.core.domain.builder.Stopper
import app.pokihelp.core.domain.builder.pointsPlace
import app.pokihelp.feature.teams.brainui.AccentToggle
import app.pokihelp.feature.teams.brainui.AnchorHeader
import app.pokihelp.feature.teams.brainui.EDIT_SET
import app.pokihelp.feature.teams.brainui.EngineFailed
import app.pokihelp.feature.teams.brainui.EngineLinkRow
import app.pokihelp.feature.teams.brainui.EngineProgress
import app.pokihelp.feature.teams.brainui.MarkedLine
import kotlin.math.roundToInt

/** Lines a step shows before the rest folds. */
private const val LINES_SHOWN = 3

private fun toneOf(t: Tone) = when (t) { Tone.GOOD -> StatusTone.GOOD; Tone.WARN -> StatusTone.WARN; Tone.BAD -> StatusTone.BAD; else -> StatusTone.NEUTRAL }

/** What stands under the six places. */
@Composable
internal fun ColumnScope.BuildBody(ui: BuildUi, data: GameData, act: BuildActions) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    ui.progress?.let { p ->
        EngineProgress(p.trying ?: if (ui.main == null) "Trying teams…" else "Filling the rest…", "${(p.share * 100).roundToInt()}%", p.share, null, countAfterWords = true)
        Text("It goes on when you leave this page.", Modifier.padding(vertical = Spacing.xs), style = t.caption, color = soft)
        return
    }
    ui.trouble?.let { EngineFailed("Couldn't work this out. Your picks are kept.", act.onRetry, Modifier.padding(vertical = Spacing.sm)) }
    if (ui.saveFailed) MarkedLine("Couldn't save the team. Try again.", StatusTone.BAD, Modifier.padding(vertical = Spacing.sm))
    ui.finished?.let { return FinishedTeamsView(it, ui.shown, data, act.onShow, act.onFinish) }
    Text(ui.step.label, Modifier.padding(top = Spacing.xs).semantics { heading() }, style = t.title)
    val v = ui.view
    v?.formNote?.let { Text(it, style = t.caption, color = soft) }
    if (ui.step == BuildStep.SET && ui.main != null) SetHead(ui, data, act)
    if (v == null) { if (ui.trouble == null) SkeletonRows(count = 3); return }
    when (ui.step) {
        BuildStep.SET -> Column(Modifier.tourSpot(TourSpot.BuilderJob)) { SectionLabel("What it does"); Lines(v.lines, all = true) }
        BuildStep.SPEED -> Speeds(v.speeds.filter { offered(it.style, ui.styles) }, ui, act)
        BuildStep.STOPS -> { Column(Modifier.tourSpot(TourSpot.BuilderStops)) { v.stoppers.forEach { StopperRow(it) } }; Lines(v.lines, all = true) }
        BuildStep.HELP, BuildStep.SUPPORT, BuildStep.GAPS -> {
            Column(Modifier.tourSpot(TourSpot.BuilderGaps.takeIf { ui.step == BuildStep.GAPS })) { Lines(v.lines) }
            if (ui.full) Text("All six are chosen", Modifier.padding(vertical = Spacing.sm), style = t.body, color = soft)
            v.choices.forEachIndexed { i, c ->
                if (i > 0) Spacer(Modifier.height(Spacing.lg))
                ChoiceCards(c, data, act.onAdd, act.onNotForMe, act.onOwn)
            }
            if (!ui.full) BuildLimits(ui, data, act)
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
    if (rest > 0) AccentToggle(if (more) "Show less" else "+$rest more", more, if (rest == 1) "1 more line" else "$rest more lines") { more = !more }
}

// ---------------------------------------------------------------- 1: the set

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetHead(ui: BuildUi, data: GameData, act: BuildActions) {
    val main = ui.main ?: return
    val species = anchorTarget(data, main)?.speciesId
    val slot = ui.slots.firstOrNull { it.speciesId == species }
    Column(Modifier.tourSpot(TourSpot.BuilderMain)) { AnchorHeader(data, main, slot, act.onChange) }
    if (slot == null || slot.moves.all { it == null }) return
    Column(Modifier.tourSpot(TourSpot.BuilderLocks)) {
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
            val locked = lockedParts(slot)
            SET_PARTS.forEach { p -> LockChip(p.label, p in locked) { act.onKeepPart(p) } }
        }
    }
    EngineLinkRow(EDIT_SET, null, act.onEditSet, Modifier.tourSpot(TourSpot.BuilderEditSet))
    PixelDivider()
}

@Composable
private fun LockChip(label: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) =
    PixelFilterChip(label, on, onClick, modifier, leading = if (on) ({ PixelGlyph(Glyphs.lock) }) else null, maxLines = 1, spoken = "Lock $label")

/** Which Pokémon the choices may use, in one line until it is opened. */
@Composable
internal fun BuildLimits(ui: BuildUi, data: GameData, act: BuildActions, style: Boolean = false) = Column(Modifier.tourSpot(TourSpot.BuilderLimits)) {
    var open by rememberSaveable { mutableStateOf(false) }
    val r = remember(ui.slots, ui.style, ui.exclude, ui.ownedOnly) { BuilderRequest(BuilderTask.AROUND, ui.slots, limit = ChangeLimit.ANY, style = ui.style, ownedOnly = ui.ownedOnly, exclude = ui.exclude) }
    val width = filterLabelWidth(listOf("Style", "From", "Leave out"))
    if (style && ui.styles.size > 1) CompactFilterRow("Style", ui.styles.map { s -> FilterOption(s.label, ui.style == s, { act.onStyle(s) }) }, labelWidth = width, single = true, title = "Style")
    FoldRow(moreWords(r, data), open) { open = !open }
    if (open) PoolLimits(r, data, width, { act.onLimits(it.ownedOnly, it.exclude) }, act.onLeaveOut)
}

// ---------------------------------------------------------------- 2: the speed plan

@Composable
private fun Speeds(speeds: List<SpeedChoice>, ui: BuildUi, act: BuildActions) = Column(Modifier.tourSpot(TourSpot.BuilderSpeed).padding(top = Spacing.sm).selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    val mine = speeds.firstOrNull { it.style == ui.style } ?: speeds.firstOrNull { it.advised }
    speeds.forEach { SpeedRow(it, it === mine) { act.onStyle(it.style) } }
}

/** Both modes only when such a team can be built; the other plans are always a choice. */
internal fun offered(style: BuilderStyle, styles: List<BuilderStyle>): Boolean = style != BuilderStyle.BOTH || style in styles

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

// ---------------------------------------------------------------- 7: the sets

@Composable
private fun FinishStep(ui: BuildUi, data: GameData, lines: List<Reason>) {
    ui.score?.let { GradeRow(it); PixelDivider() }
    if (!ui.full) MarkedLine("${ui.slots.size - ui.filled} ${if (ui.slots.size - ui.filled == 1) "place is" else "places are"} still empty", StatusTone.WARN, Modifier.padding(vertical = Spacing.xs))
    val by = lines.groupBy(::pointsPlace)
    ui.slots.forEachIndexed { i, s -> if (s.speciesId != null) MemberRow(s, data, by[i].orEmpty().map { it.text }) }
    Lines(by[null].orEmpty(), all = true)
}
