package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SkeletonCard
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scales
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.displayName

/** The Reverse calc's four questions (S1, S2): the two it always had, then "Hit back" (live it, then KO) and "2 foes" (two hits). */
val REVERSE_MODES = listOf("Survive", "KO", "Hit back", "2 foes")

/** A second foe for "2 foes": its set and its "Charizard · Heat Wave" label. */
data class SecondFoe(val side: Side, val label: String)

fun secondFoe(data: GameData, side: Side): SecondFoe {
    val name = data.speciesById[side.speciesId]?.let { displayName(it) } ?: side.speciesId
    val move = side.moveId?.let { data.movesById[it]?.name } ?: "no attack"
    return SecondFoe(side, "$name · $move")
}

/** Mode indexes for the two new questions. */
const val MODE_TRADE = 2
const val MODE_TWO = 3

/** The trade answer's badge: done, a build gets there, or not possible. */
internal fun tradeBadge(r: TradeResult): ReverseBadge = when {
    r.alreadyMet -> ReverseBadge.SURVIVES
    r.plan != null -> ReverseBadge.NOT_YET
    else -> ReverseBadge.NOT_POSSIBLE
}

/** "Can Incineroar live Kingambit's Kowtow Cleave and OHKO back with Flare Blitz?" */
fun tradeQuestion(me: String, foe: String, foeMove: String, myMove: String): String = "Can $me live $foe's $foeMove and OHKO back with $myMove?"

/**
 * S1's answer card (compact: question, badge and order on top, the result line, the plan as the Reverse table with Use, then the
 * closest, the reason, Other ways and the near miss as one-line captions).
 */
@Composable
internal fun TradeAnswer(r: TradeResult, state: CalcUiState, actions: CalcActions) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val badge = tradeBadge(r)
    val band = when (badge.tone) {
        StatusTone.GOOD -> MaterialTheme.scales.ko.getValue(KoBand.SURVIVES).band
        StatusTone.BAD -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outline
    }
    PixelCard(kind = CardKind.Hero, band = band) {
        Text(tradeQuestion(r.myName, r.foeName, r.foeMove, r.myMove), Modifier.semantics { heading() }, style = t.cardTitle)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusBadge(if (badge == ReverseBadge.SURVIVES) "Does both" else badge.text, badge.tone)
            Text(r.order.text, Modifier.weight(1f), style = t.body)
        }
        Text(r.line, style = t.body)
        if (!r.alreadyMet) {
            Text("Now: " + tradeLine(r.now, r.order.order != TradeOrder.ME_FIRST, r.foeName, r.foeMove, r.myMove, r.multiHit), style = t.caption, color = muted)
        }
        r.reason?.let { Text(it, style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        val plan = r.plan
        if (plan != null && !r.alreadyMet) {
            PixelDivider()
            val changed = setOfNotNull(Stat.HP, r.defStat, r.offStat)
            PlanTable(SpPlan(plan.nature, plan.sp), state.defender.species.baseStats, state.maxSpPerStat, changed) {
                PixelButton("Use", { actions.onApplyBuild(CalcSide.DEFENDER, SpPlan(plan.nature, plan.sp)) }, Modifier.widthIn(min = 88.dp), spokenText = "Use ${plan.nature.displayName} ${spWords(plan.sp)}")
            }
        }
        r.closest?.let { c -> Text("Closest: ${c.nature.displayName} ${spWords(c.sp)}: lives ${c.lives} of 16, OHKOs ${c.kos} of 16", style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        r.options.forEach { Text(it, style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        r.hint?.let { Text("Near miss: $it", style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    }
}

/** S1's one control row: the user's own Tailwind (the calc's Tailwind is the attacker's, the foe here). */
@Composable
internal fun TradeControls(myTailwind: Boolean, onTailwind: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text("Speed", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PixelFilterChip("Your Tailwind", myTailwind, { onTailwind(!myTailwind) }, spoken = "Your side has Tailwind")
    }
}

/** S2's answer card: the question, the two-hit line, the build that lives both with Use, and the near miss. */
@Composable
internal fun TwoHitAnswer(r: TwoHitResult, state: CalcUiState, actions: CalcActions) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val done = r.nowLives == 256
    val tone = when { done -> StatusTone.GOOD; r.sp != null -> StatusTone.WARN; else -> StatusTone.BAD }
    val band = when (tone) {
        StatusTone.GOOD -> MaterialTheme.scales.ko.getValue(KoBand.SURVIVES).band
        StatusTone.BAD -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outline
    }
    PixelCard(kind = CardKind.Hero, band = band) {
        Text("Can ${displayName(state.defender.species)} live both hits in one turn?", Modifier.semantics { heading() }, style = t.cardTitle)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusBadge(when (tone) { StatusTone.GOOD -> "Survives"; StatusTone.WARN -> "Not yet"; else -> "Not possible" }, tone)
            Text(if (done) "No change needed" else "Now ${r.nowLives} of 256 roll pairs", Modifier.weight(1f), style = t.body)
        }
        Text(r.line, style = t.body)
        r.sp?.let { sp ->
            PixelDivider()
            val nature = state.inputs.defender.nature
            PlanTable(SpPlan(nature, sp), state.defender.species.baseStats, state.maxSpPerStat, setOf(Stat.HP, Stat.DEF, Stat.SPD)) {
                PixelButton("Use", { actions.onApplyBuild(CalcSide.DEFENDER, SpPlan(nature, sp)) }, Modifier.widthIn(min = 88.dp), spokenText = "Use ${spWords(sp)}")
            }
        }
        r.hint?.let { Text("Near miss: $it", style = t.caption, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** S2's controls on one line: the second foe as a chip opening the list, and my partner's Intimidate. */
@Composable
internal fun TwoHitControls(foes: List<SecondFoe>?, second: SecondFoe?, onSecond: (SecondFoe) -> Unit, intimidate: Boolean, onIntimidate: (Boolean) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text("With", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val label = second?.let { "${it.label} ▾" } ?: if (foes == null) "Reading the top foes…" else "No usage data"
        PixelFilterChip(label, second != null, { if (!foes.isNullOrEmpty()) open = true }, Modifier.weight(1f, fill = false), role = Role.Button, spoken = "Second foe: $label. Change")
        PixelFilterChip("Intimidate", intimidate, { onIntimidate(!intimidate) }, spoken = "Your partner's Intimidate")
    }
    if (open && foes != null) PickerDialog("Second foe", { open = false }) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md, vertical = Spacing.sm)) {
            foes.forEach { f ->
                val on = f == second
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(on, role = Role.RadioButton) { onSecond(f); open = false },
                    verticalAlignment = Alignment.CenterVertically,
                ) { Text(f.label, Modifier.weight(1f), style = MaterialTheme.pokiType.body) }
            }
        }
    }
}

/** The S1 / S2 part of the Reverse tab: its answer (a skeleton while it works) then its control row. */
@Composable
internal fun ReverseTradePart(mode: Int, state: CalcUiState, actions: CalcActions) {
    var myTailwind by rememberSaveable { mutableStateOf(false) }
    var intimidate by rememberSaveable { mutableStateOf(false) }
    var secondId by rememberSaveable { mutableStateOf<String?>(null) }
    val data = state.inputs
    if (mode == MODE_TRADE) {
        val r by produceState<TradeResult?>(null, data, myTailwind) { value = null; value = actions.liveThenKo(data, myTailwind) }
        val v = r
        if (state.inputs.defender.moveId == null) Text("${displayName(state.defender.species)} has no attack to hit back with.", style = MaterialTheme.pokiType.body)
        else if (v == null) SkeletonCard(lines = 3) else TradeAnswer(v, state, actions)
        TradeControls(myTailwind) { myTailwind = it }
    } else {
        val foes by produceState<List<SecondFoe>?>(null, data.attacker.speciesId, data.defender.speciesId) { value = null; value = actions.secondFoes(data) }
        val list = foes
        val second = list?.firstOrNull { it.side.speciesId == secondId } ?: list?.firstOrNull()
        val r by produceState<TwoHitResult?>(null, data, second, intimidate) { value = null; value = second?.let { actions.twoHits(data, it.side, intimidate) } }
        val v = r
        when {
            second == null && list != null -> Text("No usage data yet: the second foe comes from the top foes.", style = MaterialTheme.pokiType.body)
            v == null || second == null -> SkeletonCard(lines = 3)
            else -> TwoHitAnswer(v, state, actions)
        }
        TwoHitControls(list, second, { secondId = it.side.speciesId }, intimidate, { intimidate = it })
    }
}
