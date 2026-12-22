package app.pokihelp.feature.calc

import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.components.DashedDivider
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import app.pokihelp.core.designsystem.Dense
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SkeletonBlock

/** The four plain questions the reverse calc answers: (goal, hits). */
val REVERSE_QUESTIONS = listOf(ReverseGoal.SURVIVE to 1, ReverseGoal.SURVIVE to 2, ReverseGoal.KO to 1, ReverseGoal.KO to 2)

/** "How much bulk does Incineroar need to survive 2 Earthquakes?", "How much power does Garchomp need to OHKO Incineroar?" */
fun reverseQuestion(goal: ReverseGoal, hits: Int, attacker: String, move: String, defender: String): String {
    if (goal == ReverseGoal.KO) return "How much power does $attacker need to ${if (hits == 1) "OHKO" else "${hits}HKO"} $defender?"
    // "2 hits of Close Combat": move names don't all take a plural "s" ("Psychics", "Knock Offs").
    val what = if (hits == 1) "1 hit of $move" else "$hits hits of $move"
    return "How much bulk does $defender need to survive $what?"
}

/**
 * Spec 4, on the live calc: pick a plain question; the answer is a compact table per build. The search runs off the main
 * thread (CalcActions.reverse); produceState cancels a running search whenever a key changes, so searches never overlap.
 */
@Composable
internal fun ReverseTab(state: CalcUiState, actions: CalcActions, modifier: Modifier = Modifier, onOpenOptimizer: (() -> Unit)? = null) {
    var goal by rememberSaveable { mutableStateOf(ReverseGoal.SURVIVE) }
    var hits by rememberSaveable { mutableIntStateOf(1) }
    val result by produceState<ReverseResult?>(null, state.inputs, goal, hits) {
        value = null
        value = actions.reverse(state.inputs, goal, hits)
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionCard("Reverse calc") {
            Column(Modifier.selectableGroup()) {
                REVERSE_QUESTIONS.forEach { (g, h) ->
                    val q = reverseQuestion(g, h, displayName(state.attacker.species), state.move.name, displayName(state.defender.species))
                    val on = g == goal && h == hits
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(on, role = Role.RadioButton) { goal = g; hits = h },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        // The chosen question carries a check and medium weight; the others keep the check's room, so text lines up.
                        if (on) PixelIcon(PixelIcons.check, null) else Spacer(Modifier.size(Dense.glyph))
                        Text(q, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = if (on) FontWeight.Medium else FontWeight.Normal)
                    }
                }
            }
        }
        val r = result
        if (r == null) SkeletonBlock(Modifier.fillMaxWidth().height(140.dp)) else ReverseAnswer(r, state, actions)
        onOpenOptimizer?.let { PixelButton("Open optimizer", it, style = PixelButtonStyle.Secondary, icon = appIconVector(IconMeaning.Optimizer), spokenText = "Open Spread optimizer") }
    }
}

@Composable
private fun ReverseAnswer(r: ReverseResult, state: CalcUiState, actions: CalcActions) {
    val side = if (r.goal == ReverseGoal.SURVIVE) CalcSide.DEFENDER else CalcSide.ATTACKER
    val species = if (side == CalcSide.DEFENDER) state.defender.species else state.attacker.species
    SectionCard(title = null) {
        // Icon + words: met, impossible (or SP can't change it), or the answer.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelIcon(if (r.alreadyMet) PixelIcons.check else if (r.plans.isEmpty()) PixelIcons.warn else PixelIcons.info, null)
            Text(reverseStatus(r, state.move.name, state.maxSpPerStat, state.maxSpTotal), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        }
        r.closest?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        val stat = r.stat ?: return@SectionCard
        r.plans.forEach { plan ->
            DashedDivider()
            PlanTable(plan, species.baseStats, state.maxSpPerStat, changed = if (r.goal == ReverseGoal.SURVIVE) setOf(Stat.HP, stat) else setOf(stat)) {
                PixelButton("Use", { actions.onApplyBuild(side, plan) }, style = PixelButtonStyle.Secondary, spokenText = "Use: ${planLine(plan, stat, r.goal, species.baseStats, state.maxSpPerStat)}")
            }
        }
    }
}

/** Nature and Use on top; then SP and final stats per stat, the searched stats in medium weight. */
@Composable
private fun PlanTable(plan: SpPlan, base: Stats, maxSpPerStat: Int, changed: Set<Stat>, use: @Composable () -> Unit) {
    val stats = statsAt50(base, plan.sp, plan.nature, maxSpPerStat)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(plan.nature.displayName, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            use()
        }
        // Seven columns need about 28dp each per unit of font scale; when they don't fit (320dp at 1.5) the table turns on its side.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val wide = maxWidth >= (7 * 28).dp * LocalDensity.current.fontScale
            val cell = MaterialTheme.pokiType.numberDense
            @Composable fun weightOf(st: Stat) = if (st in changed) FontWeight.Medium else FontWeight.Normal
            if (wide) Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                @Composable fun line(label: String, value: (Stat) -> String, color: Color = Color.Unspecified) = Row(Modifier.fillMaxWidth()) {
                    Text(label, Modifier.weight(1.3f), style = cell, color = muted, softWrap = false)
                    Stat.entries.forEach { st -> Text(value(st), Modifier.weight(1f), style = cell, color = color, softWrap = false, textAlign = TextAlign.End, fontWeight = weightOf(st)) }
                }
                line("", { it.short }, muted)
                line("SP", { "${plan.sp[it]}" })
                line("Stat", { "${stats[it]}" })
            } else Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Stat.entries.forEach { st ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(st.short, Modifier.weight(1f), style = cell, color = muted)
                        Text("${plan.sp[st]} SP", Modifier.weight(1f), style = cell, textAlign = TextAlign.End, fontWeight = weightOf(st))
                        Text("${stats[st]}", Modifier.weight(1f), style = cell, textAlign = TextAlign.End, fontWeight = weightOf(st))
                    }
                }
            }
        }
    }
}
