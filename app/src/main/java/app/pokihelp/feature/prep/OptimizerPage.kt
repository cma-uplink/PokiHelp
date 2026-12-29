package app.pokihelp.feature.prep

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.LoadingDots
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.toggleFeedback
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.pro.prep.Goal
import app.pokihelp.core.domain.pro.prep.MAX_GOALS
import app.pokihelp.core.domain.pro.prep.SpreadPlan
import app.pokihelp.feature.calc.CalcKeyCard
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.teams.page.NatureChange

/** The page's "?". */
internal val OPTIMIZER_HELP = HelpTopic(
    "Optimize SP",
    listOf(
        "Add up to $MAX_GOALS goals: survive a hit, KO a Pokémon, or outspeed one. Tap a goal to change it.",
        "Must: every plan meets that goal. The others are met when points are left.",
        "Points no goal needs go to the stats under Leftover to, in that order.",
        "Exact for these goals with the calc\u2019s damage rules: the abilities and items it models count, others don\u2019t. Other matchups can change with a new spread.",
    ),
)

/** What stands where a plan's "Use" does. */
internal sealed interface UsePlan {
    /** Saves the spread to the team slot; [spoken] names the team. */
    data class Button(val spoken: String) : UsePlan
    data class Done(val text: String) : UsePlan
    data class Note(val text: String) : UsePlan
    /** The set is from the calc: "To calc" is the only way out. */
    data object None : UsePlan
}

/** What the page draws. [answer]: null before the search and after any change. */
internal data class OptimizerUi(
    val me: Side, val goals: List<Goal>, val order: List<Stat>, val answer: SpreadAnswer? = null, val running: Boolean = false, val failed: Boolean = false, val notice: String? = null,
)

internal interface OptimizerActions {
    fun onChange() {}
    fun onAddGoal() {}
    fun onEditGoal(index: Int) {}
    fun onMust(index: Int, on: Boolean) {}
    fun onRemoveGoal(index: Int) {}
    fun onLeftover() {}
    fun onFind() {}
    fun onUse(plan: Int) {}
    fun onCalc(plan: SpreadPlan) {}
}

/** Optimize SP (C16): the set, the goals, where leftover points go, "Find spread" and its plans. One gold button at a time: Find spread, then the first "Use". */
@Composable
internal fun OptimizerPage(data: GameData, ui: OptimizerUi, actions: OptimizerActions, use: (Int, SpreadPlan) -> UsePlan, foot: (@Composable () -> Unit)? = null) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = 16.dp)) {
        PrepSetRow(data, ui.me, actions::onChange)
        ui.notice?.let { Text(it, Modifier.padding(vertical = 4.dp), style = t.caption, color = soft) }
        SectionLabel("Goals", Modifier.padding(top = 4.dp))
        ui.goals.forEachIndexed { i, g ->
            if (i > 0) PixelDivider()
            GoalRow(goalWords(data, g), g.must, { actions.onEditGoal(i) }, { actions.onMust(i, it) }) { actions.onRemoveGoal(i) }
        }
        val full = ui.goals.size >= MAX_GOALS
        PixelButton(
            "Add goal", actions::onAddGoal, Modifier.fillMaxWidth().padding(bottom = 4.dp), style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, icon = PixelIcons.plus,
            maxLines = 1, enabled = !full, disabledReason = if (full) "Remove a goal to add another." else null,
        )
        SelectRow("Leftover to", leftoverWords(ui.order), actions::onLeftover)
        PixelButton(
            "Find spread", actions::onFind, Modifier.fillMaxWidth().padding(top = 8.dp), style = if (ui.answer == null) PixelButtonStyle.Primary else PixelButtonStyle.Secondary,
            enabled = ui.goals.isNotEmpty() && !ui.running, disabledReason = findSpreadReason(ui.goals.size, ui.running), maxLines = 1,
        )
        if (ui.running) Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.Center) { LoadingDots() }
        if (ui.failed) Text(PREP_ERROR, Modifier.padding(top = 12.dp), style = t.body)
        ui.answer?.let { PlanList(data, ui.me, it, actions, use) }
        foot?.invoke()
    }
}

/** The plans, or "No spread meets every Must goal." with the closest one (C16b). */
@Composable
internal fun PlanList(data: GameData, me: Side, answer: SpreadAnswer, actions: OptimizerActions, use: (Int, SpreadPlan) -> UsePlan) {
    if (answer.plans.isNotEmpty()) {
        SectionLabel("Plans", Modifier.padding(top = 16.dp))
        answer.plans.forEachIndexed { i, p ->
            if (i > 0) PixelDivider()
            PlanBlock(data, me, p, i, gold = i == 0, use(i, p), actions)
        }
        return
    }
    CalcKeyCard(MaterialTheme.colorScheme.error, Modifier.padding(top = 8.dp), Modifier.padding(start = 16.dp, top = 12.dp, end = 12.dp, bottom = 12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelGlyph(Glyphs.problem, 16.dp, tint = MaterialTheme.colorScheme.error)
            Text("No spread meets every Must goal.", Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
        }
    }
    answer.closest?.let {
        SectionLabel("Closest plan", Modifier.padding(top = 20.dp, bottom = 8.dp))
        PlanBlock(data, me, it, 0, gold = false, use(0, it), actions)
    }
}

/** One goal, 63dp: a tap on its words opens it again, "Must" is its switch, the cross removes it. */
@Composable
private fun GoalRow(words: String, must: Boolean, onEdit: () -> Unit, onMust: (Boolean) -> Unit, onRemove: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 63.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val t = MaterialTheme.pokiType
    Box(Modifier.weight(1f).heightIn(min = 63.dp).pixelClickable(role = Role.Button, onClickLabel = "Change this goal", onClick = onEdit).padding(vertical = 4.dp), contentAlignment = Alignment.CenterStart) {
        Text(words, style = t.body)
    }
    val fire = rememberFeedback()
    Row(
        Modifier.heightIn(min = 48.dp).toggleable(must, role = Role.Switch) { fire(toggleFeedback(it)); onMust(it) }.padding(start = 8.dp).semantics(mergeDescendants = true) { contentDescription = "Must: $words" },
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Must", Modifier.clearAndSetSemantics {}, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        PixelSwitch(must, null)
    }
    RemoveCross("Remove goal: $words", onRemove)
}

/** One plan: nature, spread, every goal met or missed, and the two ways to use it. The arrow turns the goals into their numbers. */
@Composable
private fun PlanBlock(data: GameData, me: Side, plan: SpreadPlan, index: Int, gold: Boolean, use: UsePlan, actions: OptimizerActions) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    val colours = MaterialTheme.pokiColors
    var numbers by rememberSaveable(plan.nature, plan.sp.toString()) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp)) {
        Column(
            Modifier.fillMaxWidth().pixelClickable(role = Role.Button, onClickLabel = if (numbers) "Hide the numbers" else "Show the numbers") { numbers = !numbers }
                .semantics(mergeDescendants = true) { stateDescription = if (numbers) "Expanded" else "Collapsed" },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(plan.nature.displayName, style = t.cardTitle)
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { NatureChange(plan.nature, t.label) }
                PixelGlyph(if (numbers) Glyphs.chevronUp else Glyphs.chevronDown, tint = c.onSurfaceVariant)
            }
            Text(if (numbers) spLine(plan.sp, data.rules.maxSpTotal) else spWords(plan.sp), Modifier.padding(top = 2.dp, bottom = 8.dp), style = t.body, color = c.onSurfaceVariant)
            plan.results.forEach { r ->
                Row(Modifier.fillMaxWidth().heightIn(min = 20.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val tone = if (r.met) colours.success else c.error
                    Row(Modifier.widthIn(min = 64.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (r.met) PixelGlyph(Glyphs.check, 9.dp, tint = tone) else PixelGlyph(Glyphs.problem, 10.dp, tint = tone)
                        Text(if (r.met) "Met" else "Missed", style = t.label, color = tone, maxLines = 1, softWrap = false)
                    }
                    if (numbers) Text(r.text, Modifier.weight(1f), style = t.body)
                    else Text(goalWords(data, r.goal, short = true), Modifier.weight(1f), style = t.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (use is UsePlan.Note) Text(use.text, Modifier.padding(top = 8.dp), style = t.caption, color = c.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            when (use) {
                is UsePlan.Button -> PixelButton("Use", { actions.onUse(index) }, Modifier.weight(1f), style = if (gold) PixelButtonStyle.Primary else PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, maxLines = 1, spokenText = use.spoken)
                is UsePlan.Done -> Row(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixelGlyph(Glyphs.check, 9.dp, tint = colours.success)
                    Text(use.text, style = t.label, color = colours.success, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                else -> {}
            }
            PixelButton(
                "To calc", { actions.onCalc(plan) }, Modifier.weight(1f), style = if (gold && use is UsePlan.None) PixelButtonStyle.Primary else PixelButtonStyle.Secondary, size = PixelButtonSize.Compact,
                icon = PixelIcons.calc, maxLines = 1, spokenText = "Open plan ${index + 1} in the calc",
            )
        }
    }
}

/** Where points no goal needs go: the stats in the order they were tapped. */
@Composable
internal fun LeftoverSheet(order: List<Stat>, onOrder: (List<Stat>) -> Unit, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = "Leftover to") {
    val t = MaterialTheme.pokiType
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
        Text("Tap the stats in the order they should fill up.", Modifier.padding(bottom = 8.dp), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Stat.entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { s ->
                    PixelFilterChip(
                        s.short, s in order, { onOrder(if (s in order) order - s else order + s) }, Modifier.weight(1f).heightIn(min = 48.dp),
                        leading = leftoverNumber(order, s)?.let { n -> { Text("$n", style = t.numberDense) } },
                    )
                }
            }
        }
        if (order.isEmpty()) Text("Leftover SP stay unspent.", Modifier.padding(top = 8.dp), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
