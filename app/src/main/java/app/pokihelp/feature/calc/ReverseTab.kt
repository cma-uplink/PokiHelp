package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.LoadingDots
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SkeletonCard
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.page.NatureChange

/** "What does Garchomp need to survive 3 hits of Incineroar’s Darkest Lariat?", "What does Garchomp need to OHKO Incineroar with Earthquake?" */
fun reverseQuestion(goal: ReverseGoal, hits: Int, attacker: String, move: String, defender: String): String = when {
    // "2 hits of Close Combat": move names don't all take a plural "s" ("Psychics", "Knock Offs").
    goal == ReverseGoal.SURVIVE -> "What does $defender need to survive ${if (hits == 1) "1 hit" else "$hits hits"} of $attacker’s $move?"
    hits == 1 -> "What does $attacker need to OHKO $defender with $move?"
    else -> "What does $attacker need to KO $defender with $hits hits of $move?"
}

/**
 * Reverse (C10): the same two sides and move, what is asked (survive or KO, in how many hits), and the answer as one table of natures.
 * Under it whether the defender can live the hit and OHKO back, and whether it lives a second foe's hit in the same turn. The searches run
 * off the main thread; produceState stops a running one whenever a key changes, so they never overlap.
 */
@Composable
internal fun ReverseTab(
    state: CalcUiState, actions: CalcActions, modifier: Modifier = Modifier, onPickMove: () -> Unit = {}, onChangePokemon: (CalcSide) -> Unit = {}, startHits: Int = 1,
    onOpenOptimizer: (() -> Unit)? = null,
) {
    var goal by rememberSaveable { mutableStateOf(ReverseGoal.SURVIVE) }
    var hits by rememberSaveable { mutableIntStateOf(startHits) }
    var myTailwind by rememberSaveable { mutableStateOf(false) }
    val t = MaterialTheme.pokiType
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // The side that is searched is the picked one: the defender survives, the attacker KOs.
        SideSwitch(
            state, if (goal == ReverseGoal.SURVIVE) CalcSide.DEFENDER else CalcSide.ATTACKER, { goal = if (it == CalcSide.DEFENDER) ReverseGoal.SURVIVE else ReverseGoal.KO },
            onChangePokemon, actions::onSwap,
        )
        if (state.noMove) SelectRow("Move", "Choose a move", onPickMove, labelShown = false, empty = true)
        else SelectRow("Move", state.move.name, onPickMove, labelShown = false, leading = { TypeIcon(state.move.type, size = 16.dp, nameOnLongPress = false) })
        SegmentedControl(listOf("Survive", "KO"), goal.ordinal, { goal = ReverseGoal.entries[it] }, Modifier.fillMaxWidth(), allowStack = false)
        SegmentedControl(listOf("1 hit", "2 hits", "3 hits"), hits - 1, { hits = it + 1 }, Modifier.fillMaxWidth(), allowStack = false)
        if (state.noMove) return@Column
        Text(
            reverseQuestion(goal, hits, displayName(state.attacker.species), state.move.name, displayName(state.defender.species)),
            Modifier.padding(top = 8.dp, bottom = 4.dp).semantics { heading() },
            style = t.title.copy(fontSize = 16.sp, lineHeight = 20.sp, lineBreak = LineBreak.Heading),
        )
        // The answer with the inputs it was asked for, so Other ways never pairs an old answer with new inputs.
        val answer by produceState<Pair<CalcInputs, ReverseResult>?>(null, state.inputs, goal, hits) {
            value = null
            val asked = state.inputs
            value = actions.reverse(asked, goal, hits)?.let { asked to it }
        }
        val a = answer
        if (a == null) SkeletonCard(lines = 3) else ReverseAnswer(a.second, state, actions)
        val back = HitBackPart(state, actions, myTailwind)
        BothHitsPart(state, actions, myTailwind) { myTailwind = it }
        Column {
            PixelDivider()
            ReverseOtherWays(a, back, state, actions)
            PixelDivider()
        }
        onOpenOptimizer?.let { PixelButton("Open optimizer", it, style = PixelButtonStyle.Secondary, icon = appIconVector(IconMeaning.Optimizer), spokenText = "Open Spread optimizer") }
    }
}

/** The table, or why there is none: no spread reaches the goal (C10a), or SP does not count for this hit. */
@Composable
private fun ReverseAnswer(r: ReverseResult, state: CalcUiState, actions: CalcActions) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    reverseNote(r, state.move.name)?.let { Text(it, style = t.body, color = soft) }
    val near = r.near
    if (near != null) CalcKeyCard(MaterialTheme.colorScheme.error, inner = Modifier.padding(start = 16.dp, top = 12.dp, end = 12.dp, bottom = 12.dp)) {
        StatusBadge("Not possible", StatusTone.BAD, Modifier.padding(bottom = 8.dp))
        Text(noSpread(r.goal, r.hits), style = MaterialTheme.pokiType.body, fontWeight = FontWeight.Medium)
        Text(nearLine(r, near), Modifier.padding(top = 4.dp), style = t.caption, color = soft)
    }
    if (r.rows.isEmpty()) return
    val side = if (r.goal == ReverseGoal.SURVIVE) CalcSide.DEFENDER else CalcSide.ATTACKER
    val stats = searchedStats(r.goal, r.stat)
    val done = if (r.goal == ReverseGoal.SURVIVE) "Survives" else "KOs"
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // The columns stand side by side from 312dp; on less, or with large text, the numbers go under the nature.
        val wide = maxWidth >= 312.dp * scale
        Column {
            Row(Modifier.fillMaxWidth().height(24.dp * scale).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val head = t.eyebrow.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.sp)
                Text("Nature", Modifier.weight(1f), style = head, color = soft)
                if (wide) {
                    Text("SP needed", Modifier.width(84.dp), style = head, color = soft, textAlign = TextAlign.End)
                    Text(done, Modifier.width(56.dp), style = head, color = soft, textAlign = TextAlign.End)
                    Spacer(Modifier.width(68.dp))
                }
            }
            PixelDivider(color = MaterialTheme.colorScheme.outline) // stronger on purpose: the rule under the column heads
            r.rows.forEachIndexed { i, (plan, share) ->
                if (i > 0) PixelDivider()
                val needs = spNeeds(plan.sp, stats)
                Row(Modifier.fillMaxWidth().heightIn(min = 55.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "${plan.nature.displayName}, needs $needs, $done $share%" },
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(plan.nature.displayName, style = t.cardTitle, maxLines = 1)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { NatureChange(plan.nature, t.caption) }
                            if (!wide) Text("$needs \u00b7 $share%", style = t.numberDense)
                        }
                        if (wide) {
                            Text(needs, Modifier.width(84.dp).clearAndSetSemantics {}, style = t.numberDense, textAlign = TextAlign.End)
                            Text("$share%", Modifier.width(56.dp).clearAndSetSemantics {}, style = t.numberDense, textAlign = TextAlign.End)
                        }
                    }
                    // Only the first build gets the gold main action (colour meaning).
                    PixelButton(
                        "Use", { actions.onApplyBuild(side, plan) }, Modifier.padding(start = 4.dp).widthIn(min = 64.dp),
                        style = if (i == 0) PixelButtonStyle.Primary else PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, maxLines = 1, spokenText = "Use ${plan.nature.displayName}, $needs",
                    )
                }
            }
        }
    }
}

/** A badge and what it means on one line. */
@Composable
internal fun BadgeLine(badge: String, tone: StatusTone, text: String, weight: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier) = Row(
    modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    StatusBadge(badge, tone)
    Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body, fontWeight = weight)
}

/** Other ways to the goal (one change each, worked out once it is open) and what else would let the defender hit back. */
@Composable
private fun ReverseOtherWays(answer: Pair<CalcInputs, ReverseResult>?, back: TradeResult?, state: CalcUiState, actions: CalcActions) {
    var open by rememberSaveable { mutableStateOf(false) }
    ExpandRow("Other ways", open, { open = !open }, "other ways")
    if (!open) return
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    // Null while it works; the answer's own null (nothing to try) reads as no rows.
    val others by produceState<Result<OtherWays?>?>(null, answer) {
        value = null
        value = answer?.let { (asked, r) -> Result.success(if (otherWaysApply(r.goal, asked.attacker.moveId.orEmpty(), r)) actions.otherWays(asked, r.goal, r.hits, r) else null) }
    }
    val done = others
    if (done == null) Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) { LoadingDots() }
    else OtherWaysRows(done.getOrNull(), (if (done.getOrNull()?.side == CalcSide.DEFENDER) state.defender else state.attacker).species.baseStats, state.maxSpPerStat) { w -> done.getOrNull()?.let { actions.onApplyWay(it, w) } }
    val lines = back?.let { listOfNotNull(it.order.text, it.reason) + it.options }.orEmpty()
    if (lines.isNotEmpty()) {
        PixelDivider()
        Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Hit back", style = t.cardTitle)
            lines.forEach { Text(it, style = t.caption, color = soft) }
        }
    }
}
