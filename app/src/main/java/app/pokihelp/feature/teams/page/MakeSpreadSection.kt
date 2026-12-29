package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_FOE_COUNT_DEFAULT
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCheckbox
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.filterLabelWidth
import app.pokihelp.core.designsystem.components.filterRowFit
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.GoalOption
import app.pokihelp.core.domain.brain.GoalState
import app.pokihelp.core.domain.brain.MadeSpread
import app.pokihelp.core.domain.brain.SpeedMode
import app.pokihelp.core.domain.brain.SpreadGoal
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.makeSpread
import app.pokihelp.core.domain.brain.spreadGoals
import app.pokihelp.core.domain.brain.threatSource
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.feature.teams.brainui.spreadText
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The Stat Points card's button and the dialog's title (coach item 4). */
internal const val MAKE_SPREAD = "Make spread"

/** The dialog's one gold action. */
internal const val APPLY_SPREAD = "Apply spread"

/** Goals one spread aims for at most. */
internal const val SPREAD_GOALS_MAX = 3

/** The way from Make spread (own goals) into Optimize vs meta (role presets) for the same member. */
internal const val OPTIMIZE_BY_ROLE = "Or optimize by role ▾"

/** The goal rows' labels, in order (owner 2026-12-27: always all three). */
internal const val ROW_SURVIVE = "Survive"
internal const val ROW_SPEED = "Move before"
internal const val ROW_KO = "KO"
/** S1 and S2 rows: live a hit then OHKO back; live two foes' hits in one turn. */
internal const val ROW_TRADE = "Hit back"
internal const val ROW_TWO = "2 foes"

/**
 * "Make spread" under the Stat Points grid: a quiet button that opens the goal picker for slot [index] of [team]. [onApply] gets the
 * made Stat Points (one Undo step). With [onApplySlot], the picker also leads into Optimize vs meta for this member alone (role
 * presets: nature, Stat Points and item), previewed before [onApplySlot] gets the new set. Nothing without the brain.
 */
@Composable
internal fun MakeSpreadButton(
    brain: TeamBrain?, team: List<TeamSlot>, index: Int, onApplySlot: ((TeamSlot) -> Unit)? = null, onApply: (Stats) -> Unit,
) {
    val b = brain as? DefaultTeamBrain ?: return
    val container = LocalAppContainer.current
    val count by remember(container) { container.preferences.teamFoeCount }.collectAsStateWithLifecycle(TEAM_FOE_COUNT_DEFAULT)
    val onCount: (Int) -> Unit = { n -> container.appScope.launch { container.preferences.setTeamFoeCount(n) } }
    var open by rememberSaveable(index) { mutableStateOf(false) }
    val optimize = rememberTeamOptimizeRun()
    if (optimize.running) PixelButton("Stop optimizing", optimize::stop, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, icon = PixelIcons.close, maxLines = 1)
    else PixelButton(MAKE_SPREAD, { open = true }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, icon = PixelIcons.sparkle)
    optimize.progress?.let { (who, f) ->
        OneLineText("Optimizing $who", Modifier.fillMaxWidth(), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PixelProgressBar(f)
    }
    optimize.message?.let { OneLineText(it, Modifier.fillMaxWidth(), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    if (open) MakeSpreadDialog(
        b, team, index, count, onCount, { open = false }, onOptimize = onApplySlot?.let { { open = false; optimize.setup = true } },
    ) { onApply(it); open = false }
    if (optimize.setup && onApplySlot != null) OptimizeSetupDialog(b.data, team, count, onCount, { optimize.setup = false }, only = index) { chosen, keep ->
        val threats = optimizeThreats(container, b.doubles, b.data, count)
        if (threats.isEmpty()) { optimize.setup = false; optimize.message = "No usage data yet: the top foes are needed" }
        else optimize.start(b.data, team, chosen, threats, b.doubles, keep, b)
    }
    if (onApplySlot != null) optimize.preview?.let { p ->
        OptimizePreviewSheet(p, b.data, { chosen ->
            optimize.preview = null
            if (team == p.original && index in chosen) onApplySlot(p.team(chosen)[index])
            else if (team != p.original) optimize.message = "The team changed meanwhile: run it again"
        }, { optimize.preview = null }, scoreOf = { t -> b.score(t).total })
    }
}

@Composable
private fun MakeSpreadDialog(
    b: DefaultTeamBrain, team: List<TeamSlot>, index: Int, count: Int, onCount: (Int) -> Unit, onDismiss: () -> Unit,
    onOptimize: (() -> Unit)?, onApply: (Stats) -> Unit,
) {
    val options by produceState<List<GoalOption>?>(null, b, team, index, count) {
        value = null
        value = withContext(Dispatchers.Default) {
            runCatching { spreadGoals(b, team, index, count) }.getOrDefault(emptyList()) +
                runCatching { app.pokihelp.core.domain.brain.tradeGoals(b, team, index, count) }.getOrDefault(emptyList())
        }
    }
    var chosen by remember(index) { mutableStateOf(emptyList<SpreadGoal>()) }
    val made by produceState<MadeSpread?>(null, b, team, index, chosen) {
        value = null
        if (chosen.isNotEmpty()) value = withContext(Dispatchers.Default) { runCatching { makeSpread(b, team, index, chosen) }.getOrNull() }
    }
    PickerDialog(MAKE_SPREAD, onDismiss) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            MakeSpreadBody(
                options, chosen, made, team[index].sp, makeSpreadSource(b, count),
                { g -> chosen = if (g in chosen) chosen - g else if (chosen.size < SPREAD_GOALS_MAX) chosen + g else chosen },
                onApply, count = count, onCount = onCount, onOptimize = onOptimize,
            )
        }
    }
}

/** Where the goals come from: "Goals vs the top 20 of Battle data · updated 22 Dec 2026 …". */
internal fun makeSpreadSource(b: TeamBrain, top: Int = TEAM_FOE_COUNT_DEFAULT): String = "Goals vs the top $top of ${b.context.threatSource().line}"

/** The Speed row's list title, by the member's speed mode: under Trick Room, moving before means being slower. */
private fun speedTitle(options: List<GoalOption>): String = when ((options.firstOrNull { it.goal is SpreadGoal.Outspeed }?.goal as? SpreadGoal.Outspeed)?.mode) {
    SpeedMode.TRICK_ROOM -> "Move before under Trick Room (slower)"
    SpeedMode.TAILWIND -> "Move before under Tailwind"
    else -> "Move before"
}

/**
 * The dialog's content without the brain, for screenshots: the Top N row, then always the three goal rows (Survive, Move before, KO;
 * each threat a chip, the ones that fit on the line, then "+N ▾" for the full searchable list; a goal it already meets has a ✓, one no
 * spread meets is greyed and says why), the picked goals with their results (✓ met with the numbers, ! not met and why), the new spread
 * against the old with the points the goals didn't need, the gold [APPLY_SPREAD], the way into Optimize by role and the [source].
 */
@Composable
internal fun MakeSpreadBody(
    options: List<GoalOption>?, chosen: List<SpreadGoal>, made: MadeSpread?, current: Stats, source: String,
    onToggle: (SpreadGoal) -> Unit, onApply: (Stats) -> Unit, count: Int? = null, onCount: (Int) -> Unit = {},
    onOptimize: (() -> Unit)? = null, listOpen: String? = null,
) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var list by remember { mutableStateOf(listOpen) }
    Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        // One line: the count picked and the Top N choice as a compact "Top 20 ▾" (the five-way bar is too tall for this pop-up).
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            OneLineText(
                if (options == null) "Reading the top threats…" else "Pick up to $SPREAD_GOALS_MAX · ${chosen.size} of $SPREAD_GOALS_MAX · ✓ already met",
                Modifier.weight(1f), style = t.caption, color = muted,
            )
            if (count != null) TopCountButton(count, onCount)
        }
        if (options != null) {
            val rows = listOf(
                Triple(ROW_SURVIVE, "Survive", options.filter { it.goal is SpreadGoal.Survive }),
                Triple(ROW_SPEED, speedTitle(options), options.filter { it.goal is SpreadGoal.Outspeed }),
                Triple(ROW_KO, "KO", options.filter { it.goal is SpreadGoal.Ko }),
                Triple(ROW_TRADE, "Live it, then OHKO back", options.filter { it.goal is SpreadGoal.LiveThenKo }),
                Triple(ROW_TWO, "Live two hits in one turn", options.filter { it.goal is SpreadGoal.TwoHits }),
            )
            val width = filterLabelWidth(rows.map { it.first })
            rows.forEach { (label, title, opts) ->
                GoalRow(label, opts, chosen, width, onToggle, empty = if (label == ROW_KO || label == ROW_TRADE) "No attacking move to KO with" else "No top threat data") { list = label }
                if (list == label) GoalListDialog(title, opts, chosen, onToggle) { list = null }
            }
            if (chosen.isNotEmpty()) PixelDivider()
            chosen.forEach { g ->
                val result = made?.results?.firstOrNull { it.goal == g }
                val option = options.firstOrNull { it.goal == g }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Top) {
                    StatusMark(if (result?.met == false) StatusTone.WARN else StatusTone.GOOD, keepSpace = true, spoken = if (result?.met == false) "Not met" else "Met")
                    Column(Modifier.weight(1f)) {
                        Text(result?.text ?: option?.let { "${it.label} (${it.now})" } ?: "", style = t.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        result?.hint?.let { OneLineText("Near miss: $it", Modifier.fillMaxWidth(), style = t.caption, color = muted) }
                    }
                }
            }
            made?.let { m ->
                OneLineText("New: ${spreadText(m.sp)}", Modifier.fillMaxWidth(), style = t.body)
                Text(madeSpreadLine(m), style = t.caption, color = muted, maxLines = 3, overflow = TextOverflow.Ellipsis)
                OneLineText("Was: ${spreadText(current)}", Modifier.fillMaxWidth(), style = t.caption, color = muted)
            }
            PixelButton(
                APPLY_SPREAD, { made?.let { onApply(it.sp) } }, Modifier.padding(top = 4.dp).fillMaxWidth(), icon = PixelIcons.check,
                enabled = made != null && made.sp != current,
                disabledReason = if (chosen.isEmpty()) "Pick a goal first" else if (made?.sp == current) "The spread already meets these goals" else null,
            )
        }
        if (onOptimize != null) PixelButton(
            OPTIMIZE_BY_ROLE, onOptimize, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, maxLines = 1,
            spokenText = "Or optimize nature, Stat Points and item by role against the top foes",
        )
        Text(source, style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Where every point of a made spread goes, in one line (coordinator 2026-12-27: never "SP left" next to a full spread): "3 of 3 goals
 * met · Goals need HP 4 · Def 29; the other 33 SP go to SpA 32 · HP 1", and "No Speed under Trick Room" when that is why.
 */
internal fun madeSpreadLine(m: MadeSpread): String {
    val met = m.results.count { it.met }
    val added = Stats(m.sp.hp - m.need.hp, m.sp.atk - m.need.atk, m.sp.def - m.need.def, m.sp.spa - m.need.spa, m.sp.spd - m.need.spd, m.sp.spe - m.need.spe)
    val need = if (m.need.total == 0) "Goals need no points" else "Goals need ${spreadText(m.need)}"
    val rest = if (added.total > 0) "; the other ${added.total} SP go to ${spreadText(added)}" else ""
    val tr = if (m.rest.endsWith("no Speed under Trick Room")) " (no Speed under Trick Room)" else ""
    return "$met of ${m.results.size} goals met · $need$rest$tr"
}

/** "Top 20 ▾": the shared Top 10–50 choice as one compact button, its options in the centred pop-up. */
@Composable
internal fun TopCountButton(count: Int, onCount: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    PixelButton(
        "Top $count ▾", { open = true }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, maxLines = 1,
        spokenText = "Against the top $count. Change",
    )
    if (open) app.pokihelp.core.designsystem.components.OptionsDialog("Top foes", app.pokihelp.core.data.TEAM_FOE_COUNTS.map { n ->
        app.pokihelp.core.designsystem.components.FilterOption("Top $n", n == count, { onCount(n); open = false }, role = Role.RadioButton)
    }, single = true, onDismiss = { open = false }, below = { LearnRow() })
}

/**
 * A brain screen's scope on one line (owner 2026-12-27: every team feature reads the same Top N): the shared "Top N ▾" button, bound to
 * Preferences.teamFoeCount (the Threats tab's choice), then [source] ("Graded against Battle Data …"). A new N gives a new brain, and the
 * screen runs again against it.
 */
@Composable
internal fun TopScopeRow(source: String, wrap: Boolean = false) {
    // Previews and screenshot tests have no app container: the default Top N, read-only.
    if (androidx.compose.ui.platform.LocalInspectionMode.current) return TopScopeLine(source, TEAM_FOE_COUNT_DEFAULT, wrap) {}
    val container = LocalAppContainer.current
    val count by remember(container) { container.preferences.teamFoeCount }.collectAsStateWithLifecycle(TEAM_FOE_COUNT_DEFAULT)
    TopScopeLine(source, count, wrap) { n -> container.appScope.launch { container.preferences.setTeamFoeCount(n) } }
}

/** [TopScopeRow]'s line: the "Top N ▾" button, then [source] in two lines at most, or whole when [wrap]. */
@Composable
private fun TopScopeLine(source: String, count: Int, wrap: Boolean, onCount: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        TopCountButton(count, onCount)
        Text(
            source, Modifier.weight(1f), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (wrap) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A goal chip's words for TalkBack: the goal, where it stands, and why not when no spread meets it. */
private fun spokenGoal(o: GoalOption): String = when (o.state) {
    GoalState.MET -> "${o.label}, already met, ${o.now}"
    GoalState.REACH -> "${o.label}, ${o.now}"
    GoalState.NO -> o.why ?: o.label
}

/**
 * One goal kind on one line: its [label] in the shared label column, then the threats as chips (picked first, then in the list's order)
 * as many as fit, then "+N ▾" for the full list ([onMore]). Met goals carry a ✓; goals no spread meets are greyed. No goals at all: the
 * label and [empty], greyed.
 */
@Composable
private fun GoalRow(
    label: String, options: List<GoalOption>, chosen: List<SpreadGoal>, labelWidth: androidx.compose.ui.unit.Dp, onToggle: (SpreadGoal) -> Unit,
    empty: String, onMore: () -> Unit,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(labelWidth).padding(end = 8.dp).semantics { heading() }, style = MaterialTheme.pokiType.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (options.isEmpty()) {
            OneLineText(empty, Modifier.weight(1f), style = MaterialTheme.pokiType.caption, color = muted)
            return@Row
        }
        val full = chosen.size >= SPREAD_GOALS_MAX
        @Composable
        fun Chip(o: GoalOption) {
            val on = o.goal in chosen
            PixelFilterChip(
                (if (o.state == GoalState.MET) "✓ " else "") + o.chip, on, { onToggle(o.goal) },
                Modifier.then(if (o.state == GoalState.NO) Modifier.alpha(0.6f) else Modifier),
                enabled = o.state != GoalState.NO && (on || !full), spoken = spokenGoal(o),
            )
        }
        SubcomposeLayout(Modifier.weight(1f)) { constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val gap = 8.dp.roundToPx()
            val more = "+${options.size} ▾"
            val sizes = subcompose("measure") {
                options.forEach { o -> androidx.compose.foundation.layout.Box(Modifier.clearAndSetSemantics {}) { Chip(o) } }
                androidx.compose.foundation.layout.Box(Modifier.clearAndSetSemantics {}) { PixelFilterChip(more, false, {}) }
            }.map { it.measure(loose).width }
            val shown = filterRowFit(sizes.dropLast(1), options.map { it.goal in chosen }, gap, constraints.maxWidth, sizes.last())
            val hidden = options.size - shown.size
            val placeables = subcompose("shown") {
                shown.forEach { Chip(options[it]) }
                if (hidden > 0) {
                    val picked = options.indices.count { it !in shown && options[it].goal in chosen }
                    PixelFilterChip(
                        "+$hidden ▾", picked > 0, onMore, role = Role.Button,
                        spoken = "$hidden more $label goals${if (picked > 0) ", $picked selected" else ""}, opens list",
                    )
                }
            }.map { it.measure(loose) }
            val h = placeables.maxOfOrNull { it.height } ?: 0
            layout(constraints.maxWidth, maxOf(h, constraints.minHeight)) {
                var x = 0
                placeables.forEach { p -> p.placeRelative(x, (h - p.height) / 2); x += p.width + gap }
            }
        }
    }
}

/**
 * Every goal of one kind in a centred list with a search (owner 2026-12-27): the threat and its attack (or Speed), where the set
 * stands, a tick to pick it; a goal no spread meets is greyed with why. Searching matches the threat or the attack.
 */
@Composable
private fun GoalListDialog(title: String, options: List<GoalOption>, chosen: List<SpreadGoal>, onToggle: (SpreadGoal) -> Unit, onDismiss: () -> Unit) {
    PickerDialog(title, onDismiss) { GoalListBody(options, chosen, onToggle) }
}

@Composable
internal fun ColumnScope.GoalListBody(options: List<GoalOption>, chosen: List<SpreadGoal>, onToggle: (SpreadGoal) -> Unit, initialQuery: String = "") {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var query by remember { mutableStateOf(initialQuery) }
    PixelSearchBar(query, { query = it }, "Search ${options.size} Pokémon", Modifier.padding(horizontal = Spacing.md))
    val shown = options.filter { query.isBlank() || it.chip.contains(query.trim(), ignoreCase = true) || it.detail.contains(query.trim(), ignoreCase = true) }
    val full = chosen.size >= SPREAD_GOALS_MAX
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md, vertical = Spacing.sm)) {
        if (shown.isEmpty()) Text("No match", style = t.body, color = muted)
        shown.forEach { o ->
            val on = o.goal in chosen
            val enabled = o.state != GoalState.NO && (on || !full)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(on, enabled = enabled, role = Role.Checkbox) { onToggle(o.goal) }
                    .semantics { contentDescription = spokenGoal(o) }.then(if (o.state == GoalState.NO) Modifier.alpha(0.6f) else Modifier),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
            ) {
                PixelCheckbox(on, null)
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        OneLineText("${o.chip} · ${o.detail}", Modifier.weight(1f), style = t.body)
                        Text(if (o.state == GoalState.MET) "✓ ${o.now}" else o.now, style = t.caption, color = muted, maxLines = 1, softWrap = false)
                    }
                    o.why?.let { Text(it, style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    }
}
