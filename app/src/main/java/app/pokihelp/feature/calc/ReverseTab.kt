package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.components.SkeletonCard
import app.pokihelp.core.domain.displayName
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import app.pokihelp.core.designsystem.rememberReducedMotion
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.components.PixelDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.scales
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.mascot.MascotRow
import app.pokihelp.core.designsystem.mascot.MascotScreen
import app.pokihelp.core.designsystem.mascot.calcCue
import app.pokihelp.core.designsystem.mascot.rememberMascotState

/** The four plain questions the reverse calc answers: (goal, hits). */
val REVERSE_QUESTIONS = listOf(ReverseGoal.SURVIVE to 1, ReverseGoal.SURVIVE to 2, ReverseGoal.KO to 1, ReverseGoal.KO to 2)

/** "How much bulk does Incineroar need to survive 2 Earthquakes?", "How much power does Garchomp need to OHKO Incineroar?" */
fun reverseQuestion(goal: ReverseGoal, hits: Int, attacker: String, move: String, defender: String): String {
    if (goal == ReverseGoal.KO) return "How much power does $attacker need to ${if (hits == 1) "OHKO" else "${hits}HKO"} $defender?"
    // "2 hits of Close Combat": move names don't all take a plural "s" ("Psychics", "Knock Offs").
    val what = if (hits == 1) "1 hit of $move" else "$hits hits of $move"
    return "How much bulk does $defender need to survive $what?"
}

/** The answer's verdict word and tone (frame 24): what the badge says, so the card never leans on colour alone. */
internal enum class ReverseBadge(val text: String, val tone: StatusTone) {
    SURVIVES("Survives", StatusTone.GOOD), KOS("KOs", StatusTone.GOOD), NOT_YET("Not yet", StatusTone.WARN), NOT_POSSIBLE("Not possible", StatusTone.BAD),
}

internal fun reverseBadge(r: ReverseResult): ReverseBadge = when {
    r.immune -> if (r.goal == ReverseGoal.SURVIVE) ReverseBadge.SURVIVES else ReverseBadge.NOT_POSSIBLE
    r.stat == null -> ReverseBadge.NOT_POSSIBLE
    r.alreadyMet -> if (r.goal == ReverseGoal.SURVIVE) ReverseBadge.SURVIVES else ReverseBadge.KOS
    r.plans.isEmpty() -> ReverseBadge.NOT_POSSIBLE
    else -> ReverseBadge.NOT_YET
}

/** Only the first build gets the gold main action (colour meaning). */
internal fun planUseStyle(index: Int): PixelButtonStyle = if (index == 0) PixelButtonStyle.Primary else PixelButtonStyle.Secondary

// The badge's glyph is its tone's own (StatusBadge): ✓ done, ! not yet (a build gets there), ▲ not possible.

/**
 * Spec 4, on the live calc: pick a plain question; the answer is a compact table per build. The search runs off the main
 * thread (CalcActions.reverse); produceState cancels a running search whenever a key changes, so searches never overlap.
 */
@Composable
internal fun ReverseTab(state: CalcUiState, actions: CalcActions, modifier: Modifier = Modifier, onOpenOptimizer: (() -> Unit)? = null) {
    // S1/S2: Survive and KO are the first two modes (the old goal); Hit back and 2 foes ask the trade questions.
    var mode by rememberSaveable { mutableIntStateOf(0) }
    val goal = if (mode == 1) ReverseGoal.KO else ReverseGoal.SURVIVE
    var hits by rememberSaveable { mutableIntStateOf(1) }
    val plain = mode < MODE_TRADE
    // The answer with the inputs it was asked for, so Other ways never pairs an old answer with new inputs.
    val answer by produceState<Pair<CalcInputs, ReverseResult>?>(null, state.inputs, goal, hits, plain) {
        value = null
        if (!plain) return@produceState
        val asked = state.inputs
        value = actions.reverse(asked, goal, hits)?.let { asked to it }
    }
    val result = answer?.second
    // The answer shows first; the wider sweep follows it and is cancelled with it.
    val others by produceState<OtherWays?>(null, answer) {
        value = null
        value = answer?.let { (asked, r) -> actions.otherWays(asked, r.goal, r.hits, r) }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        if (!plain) {
            ReverseTradePart(mode, state, actions)
            SectionCard("Reverse calc") { ReverseModes(mode) { mode = it } }
            return@Column
        }
        // The answer first (frame 24), then the two choices that ask it.
        val r = result
        if (r == null) SkeletonCard(lines = 3) else ReverseAnswer(r, state, actions)
        // The card keeps its place while the sweep runs, so the controls below don't move under the thumb.
        val ways = others
        val reduced = rememberReducedMotion()
        // The placeholder growing into rows (and back) eases instead of jumping; snaps under reduced motion.
        Box(Modifier.fillMaxWidth().animateContentSize(if (reduced) snap() else spring())) {
            when {
                ways != null -> {
                    val searched = if (ways.side == CalcSide.DEFENDER) state.defender.species else state.attacker.species
                    OtherWaysCard(ways, searched.baseStats, state.maxSpPerStat, { actions.onApplyWay(ways, it) })
                }
                r == null || otherWaysApply(r.goal, state.inputs.attacker.moveId.orEmpty(), r) -> OtherWaysPending()
            }
        }
        SectionCard("Reverse calc") {
            ReverseModes(mode) { mode = it }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("In how many hits", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SegmentedControl(listOf("1 hit", "2 hits"), hits - 1, { hits = it + 1 }, Modifier.fillMaxWidth(), allowStack = false)
            }
        }
        onOpenOptimizer?.let { PixelButton("Open optimizer", it, style = PixelButtonStyle.Secondary, icon = appIconVector(IconMeaning.Optimizer), spokenText = "Open Spread optimizer") }
    }
}

/** The four questions on one row: Survive, KO, Hit back (live it, then OHKO back), 2 foes (two hits in one turn). */
@Composable
private fun ReverseModes(mode: Int, onMode: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Goal", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SegmentedControl(REVERSE_MODES, mode, onMode, Modifier.fillMaxWidth(), allowStack = false)
    }
}

@Composable
private fun ReverseAnswer(r: ReverseResult, state: CalcUiState, actions: CalcActions) {
    val side = if (r.goal == ReverseGoal.SURVIVE) CalcSide.DEFENDER else CalcSide.ATTACKER
    val species = if (side == CalcSide.DEFENDER) state.defender.species else state.attacker.species
    val badge = reverseBadge(r)
    val c = MaterialTheme.colorScheme
    val band = when (badge.tone) {
        StatusTone.GOOD -> MaterialTheme.scales.ko.getValue(KoBand.SURVIVES).band
        StatusTone.BAD -> c.error
        else -> c.outline
    }
    val mascot = rememberMascotState(MascotScreen.CALC, autoLines = false)
    PixelCard(kind = CardKind.Hero, band = band) {
        MascotRow(calcCue(if (badge.tone == StatusTone.GOOD) KoBand.SURVIVES else KoBand.TWO_HKO, null, false), mascot) {
            Text(
                reverseQuestion(r.goal, r.hits, displayName(state.attacker.species), state.move.name, displayName(state.defender.species)),
                Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.cardTitle,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusBadge(badge.text, badge.tone)
            Text(reverseStatus(r, state.move.name, state.maxSpPerStat, state.maxSpTotal), Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        }
        r.closest?.let { Text(it, style = MaterialTheme.pokiType.body) }
        val stat = r.stat ?: return@PixelCard
        r.plans.forEachIndexed { index, plan ->
            PixelDivider()
            PlanTable(plan, species.baseStats, state.maxSpPerStat, changed = if (r.goal == ReverseGoal.SURVIVE) setOf(Stat.HP, stat) else setOf(stat)) {
                PixelButton(
                    "Use", { actions.onApplyBuild(side, plan) }, Modifier.widthIn(min = 88.dp), style = planUseStyle(index),
                    spokenText = "Use: ${planLine(plan, stat, r.goal, species.baseStats, state.maxSpPerStat)}",
                )
            }
        }
    }
}

/** Nature and Use on top; then SP and final stats per stat, the searched stats in medium weight. */
@Composable
internal fun PlanTable(plan: SpPlan, base: Stats, maxSpPerStat: Int, changed: Set<Stat>, use: @Composable () -> Unit) {
    val stats = statsAt50(base, plan.sp, plan.nature, maxSpPerStat)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(plan.nature.displayName, Modifier.weight(1f), style = MaterialTheme.pokiType.title)
            use()
        }
        // Seven columns need about 28dp each per unit of font scale; when they don't fit (320dp at 1.5) the table turns on its side.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val wide = maxWidth >= (7 * 28).dp * LocalDensity.current.fontScale
            val cell = MaterialTheme.pokiType.numberDense
            @Composable fun weightOf(st: Stat) = if (st in changed) FontWeight.SemiBold else FontWeight.Normal
            if (wide) Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                @Composable fun line(label: String, value: (Stat) -> String, color: Color = Color.Unspecified, labelColor: Color = muted) = Row(Modifier.fillMaxWidth()) {
                    Text(label, Modifier.weight(1.3f), style = cell, color = labelColor, softWrap = false)
                    Stat.entries.forEach { st -> Text(value(st), Modifier.weight(1f), style = cell, color = color, softWrap = false, textAlign = TextAlign.End, fontWeight = weightOf(st)) }
                }
                line("", { it.short }, muted)
                line("SP", { "${plan.sp[it]}" }, labelColor = muted)
                line("Stat", { "${stats[it]}" }, labelColor = muted)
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
