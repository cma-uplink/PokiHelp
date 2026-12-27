package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.filterLabelWidth
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.GoalOption
import app.pokihelp.core.domain.brain.MadeSpread
import app.pokihelp.core.domain.brain.SpreadGoal
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.makeSpread
import app.pokihelp.core.domain.brain.spreadGoals
import app.pokihelp.core.domain.brain.threatSource
import app.pokihelp.feature.teams.brainui.StatusGlyph
import app.pokihelp.feature.teams.brainui.spreadText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The Stat Points card's button and the dialog's title (coach item 4). */
internal const val MAKE_SPREAD = "Make spread"

/** The dialog's one gold action. */
internal const val APPLY_SPREAD = "Apply spread"

/** Goals one spread aims for at most. */
internal const val SPREAD_GOALS_MAX = 3

/** The goal rows' labels, in order. */
private const val ROW_SURVIVE = "Survive"
private const val ROW_SPEED = "Speed"
private const val ROW_KO = "KO"

/**
 * "Make spread" under the Stat Points grid: a quiet button that opens the goal picker for slot [index] of [team]. [onApply] gets the
 * made Stat Points (one Undo step). Nothing without the brain.
 */
@Composable
internal fun MakeSpreadButton(brain: TeamBrain?, team: List<TeamSlot>, index: Int, onApply: (Stats) -> Unit) {
    val b = brain as? DefaultTeamBrain ?: return
    var open by rememberSaveable(index) { mutableStateOf(false) }
    PixelButton(MAKE_SPREAD, { open = true }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, icon = PixelIcons.sparkle)
    if (open) MakeSpreadDialog(b, team, index, { open = false }) { onApply(it); open = false }
}

@Composable
private fun MakeSpreadDialog(b: DefaultTeamBrain, team: List<TeamSlot>, index: Int, onDismiss: () -> Unit, onApply: (Stats) -> Unit) {
    val options by produceState<List<GoalOption>?>(null, b, team, index) {
        value = withContext(Dispatchers.Default) { runCatching { spreadGoals(b, team, index) }.getOrDefault(emptyList()) }
    }
    var chosen by remember(index) { mutableStateOf(emptyList<SpreadGoal>()) }
    val made by produceState<MadeSpread?>(null, b, team, index, chosen) {
        value = null
        if (chosen.isNotEmpty()) value = withContext(Dispatchers.Default) { runCatching { makeSpread(b, team, index, chosen) }.getOrNull() }
    }
    PickerDialog(MAKE_SPREAD, onDismiss) {
        MakeSpreadBody(
            options, chosen, made, team[index].sp, makeSpreadSource(b),
            { g -> chosen = if (g in chosen) chosen - g else if (chosen.size < SPREAD_GOALS_MAX) chosen + g else chosen },
            onApply,
        )
    }
}

/** Where the goals come from: "Goals vs Battle data · updated 22 Dec 2026 top 20 and its move ranks". */
internal fun makeSpreadSource(b: TeamBrain): String = "Goals vs ${b.context.threatSource().line}"

/**
 * The dialog's content without the brain, for screenshots: one line per goal kind (threat names as chips, "+N ▾" for the rest), the
 * picked goals with their results (✓ met with the numbers, ! not met and why), the new spread against the old, where the rest went,
 * the gold [APPLY_SPREAD] and the [source].
 */
@Composable
internal fun MakeSpreadBody(
    options: List<GoalOption>?, chosen: List<SpreadGoal>, made: MadeSpread?, current: Stats, source: String,
    onToggle: (SpreadGoal) -> Unit, onApply: (Stats) -> Unit,
) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        when {
            options == null -> Text("Reading the top threats…", style = t.body, color = muted)
            options.isEmpty() -> Text("No goal to aim for: no top threat it can newly survive, outspeed or KO with Stat Points.", style = t.body, color = muted)
            else -> {
                Text("Pick up to $SPREAD_GOALS_MAX goals · ${chosen.size} of $SPREAD_GOALS_MAX", style = t.caption, color = muted)
                val rows = listOf(
                    ROW_SURVIVE to options.filter { it.goal is SpreadGoal.Survive },
                    ROW_SPEED to options.filter { it.goal is SpreadGoal.Outspeed },
                    ROW_KO to options.filter { it.goal is SpreadGoal.Ko },
                ).filter { it.second.isNotEmpty() }
                val width = filterLabelWidth(rows.map { it.first })
                rows.forEach { (label, opts) ->
                    CompactFilterRow(label, opts.map { o ->
                        val on = o.goal in chosen
                        FilterOption(o.chip, on, { onToggle(o.goal) }, spoken = "${o.label}, ${o.now}", enabled = on || chosen.size < SPREAD_GOALS_MAX)
                    }, labelWidth = width, title = "$label goals")
                }
                if (chosen.isNotEmpty()) PixelDivider()
                chosen.forEach { g ->
                    val result = made?.results?.firstOrNull { it.goal == g }
                    val option = options.firstOrNull { it.goal == g }
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Top) {
                        StatusGlyph(if (result?.met == false) StatusTone.WARN else StatusTone.GOOD, keepSpace = true, spoken = if (result?.met == false) "Not met" else "Met")
                        Text(result?.text ?: option?.let { "${it.label} (${it.now})" } ?: "", Modifier.weight(1f), style = t.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                made?.let { m ->
                    Text("New: ${spreadText(m.sp)}", style = t.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("Was: ${spreadText(current)} · ${m.rest}", style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                PixelButton(
                    APPLY_SPREAD, { made?.let { onApply(it.sp) } }, Modifier.padding(top = 4.dp).fillMaxWidth(), icon = PixelIcons.check,
                    enabled = made != null && made.sp != current,
                    disabledReason = if (chosen.isEmpty()) "Pick a goal first" else if (made?.sp == current) "The spread already meets these goals" else null,
                )
            }
        }
        Text(source, style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
