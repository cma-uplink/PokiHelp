package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.components.LoadingDots
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SelectValue
import app.pokihelp.core.designsystem.components.SkeletonCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.toggleFeedback
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.displayName

/** A second foe for both hits in one turn: its set, its "Basculegion-M \u00b7 Wave Crash" label and its picture. */
data class SecondFoe(val side: Side, val label: String, val spriteId: String? = null, val type: String = "normal")

fun secondFoe(data: GameData, side: Side): SecondFoe {
    val species = data.speciesById[side.speciesId]
    val move = side.moveId?.let { data.movesById[it]?.name } ?: "no attack"
    return SecondFoe(side, "${species?.let { displayName(it) } ?: side.speciesId} \u00b7 $move", species?.spriteId, species?.types?.firstOrNull()?.lowercase() ?: "normal")
}

/** The hit back's badge: it does both now, a change gets there, or nothing in the budget does. */
internal fun tradeBadge(r: TradeResult): Pair<String, StatusTone> = when {
    r.alreadyMet -> "Yes" to StatusTone.GOOD
    r.plan != null || r.options.isNotEmpty() || r.hint != null -> "Not yet" to StatusTone.WARN
    else -> "No" to StatusTone.BAD
}

/** "Can Garchomp live Incineroar’s Flare Blitz and OHKO back with Earthquake?" */
fun tradeQuestion(me: String, foe: String, foeMove: String, myMove: String): String = "Can $me live $foe’s $foeMove and OHKO back with $myMove?"

/** The near miss without "To KO back:" or "To live it:" when only one of them is missing. */
internal fun nearMissWords(hint: String): String = if (" \u00b7 To KO back: " in hint) hint else hint.removePrefix("To KO back: ").removePrefix("To live it: ")

/** The hit-back card, drawn while its answer is worked out as a skeleton, with its details under it. */
@Composable
internal fun HitBackPart(state: CalcUiState, actions: CalcActions, myTailwind: Boolean) {
    val r by produceState<TradeResult?>(null, state.inputs, myTailwind) { value = null; value = actions.liveThenKo(state.inputs, myTailwind) }
    val v = r
    if (state.inputs.defender.moveId == null) Text("${displayName(state.defender.species)} has no attack to hit back with", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    else if (v == null) SkeletonCard(lines = 3) else Column {
        HitBackCard(v, actions)
        // Who moves first, why it falls short and what else would do it.
        (listOfNotNull(v.order.text, v.reason) + v.options).forEach {
            Text(it, Modifier.padding(top = 4.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Live it, then OHKO back: the question, the badge with the hit back's damage, what happens now, the closest change with its Use and the near miss. */
@Composable
internal fun HitBackCard(r: TradeResult, actions: CalcActions) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val (badge, tone) = tradeBadge(r)
    val band = when (tone) {
        StatusTone.GOOD -> MaterialTheme.pokiColors.success
        StatusTone.BAD -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.pokiColors.warning
    }
    CalcKeyCard(band, inner = Modifier.padding(start = 16.dp, top = 12.dp, end = 12.dp, bottom = 10.dp)) {
        Text(tradeQuestion(r.myName, r.foeName, r.foeMove, r.myMove), Modifier.semantics { heading() }, style = t.cardTitle)
        BadgeLine(badge, tone, r.backRange?.let { "${r.myMove} does $it" } ?: "${r.myMove} has no effect", modifier = Modifier.padding(vertical = 8.dp))
        Text(r.line, style = t.body, color = soft)
        r.step?.let { step ->
            PixelDivider(Modifier.padding(top = 10.dp))
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(step.label, style = t.caption, color = soft)
                    Text(step.title, style = t.cardTitle)
                }
                PixelButton(
                    "Use", { step.plan?.let { actions.onApplyBuild(CalcSide.DEFENDER, it) } ?: actions.onSwapItem(step.item, step.title.substringBefore(" \u00b7 "), CalcSide.DEFENDER) },
                    style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, maxLines = 1, spokenText = "Use ${step.title}",
                )
            }
        }
        r.hint?.let { Text("Near miss: ${nearMissWords(it)}", Modifier.padding(top = 6.dp), style = t.caption, color = soft) }
    }
}

/**
 * Live both hits in one turn: the second foe with its attack (chosen like the calc's own Pokémon and move), my partner's Intimidate and my
 * side's Tailwind, and the answer with the build that lives both.
 */
@Composable
internal fun BothHitsPart(state: CalcUiState, actions: CalcActions, myTailwind: Boolean, onTailwind: (Boolean) -> Unit) {
    var intimidate by rememberSaveable { mutableStateOf(false) }
    var foeId by rememberSaveable { mutableStateOf<String?>(null) }
    var foeMove by rememberSaveable { mutableStateOf<String?>(null) }
    var picking by rememberSaveable { mutableIntStateOf(0) } // 1: the Pokémon, 2: its attack
    val inputs = state.inputs
    // The top foes' first until one is chosen. Null while it is looked up.
    val second by produceState<Result<SecondFoe?>?>(null, inputs.attacker.speciesId, inputs.defender.speciesId, inputs.field, foeId, foeMove) {
        value = Result.success(foeId?.let { actions.chosenFoe(inputs, it, foeMove) } ?: actions.secondFoes(inputs).firstOrNull())
    }
    val foe = second?.getOrNull()
    val r by produceState<TwoHitResult?>(null, inputs, foe, intimidate) { value = null; value = foe?.let { actions.twoHits(inputs, it.side, intimidate) } }
    Column {
        SelectRow(
            "Second attacker", { picking = 1 },
        ) { colour ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                foe?.let { SpriteSlot(it.spriteId, it.type, 32.dp, contentDescription = null) }
                SelectValue(foe?.label ?: if (second == null) "\u2026" else "Choose a Pokémon", if (foe == null) MaterialTheme.colorScheme.onSurfaceVariant else colour)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            SmallSwitch("Intimidate", "Your partner's Intimidate", intimidate, { intimidate = it }, Modifier.weight(1f))
            SmallSwitch("Tailwind", "Your side's Tailwind", myTailwind, onTailwind, Modifier.weight(1f))
        }
        val v = r
        if (foe != null && v == null) Row(Modifier.heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) { LoadingDots() }
        if (foe != null && v != null) BothHitsAnswer(v, if (myTailwind) actions.turnOrder(inputs, foe.side, true) else null, state, actions)
    }
    if (picking == 1) SpeciesPickerSheet(state.attackerRoster, { foeId = it; foeMove = null; picking = 2 }, { picking = 0 }, title = "Choose second foe", usage = state.usage?.format)
    if (picking == 2) foeId?.let { id ->
        val moves = remember(id) { actions.attacksOf(id) }
        // Closing it keeps the attack that hits hardest.
        MovePickerSheet(moves, { foeMove = it; picking = 0 }, { picking = 0 }, doubles = inputs.field.doubles, setMoves = foe?.side?.setMoves.orEmpty(), current = foe?.side?.moveId)
    }
}

@Composable
internal fun BothHitsAnswer(r: TwoHitResult, order: String?, state: CalcUiState, actions: CalcActions) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val done = r.nowLives == 256
    val sp = r.sp
    val (badge, tone) = when { done -> "Survives" to StatusTone.GOOD; sp != null -> "Not yet" to StatusTone.WARN; else -> "Not possible" to StatusTone.BAD }
    BadgeLine(badge, tone, if (done) "No change needed" else "Now ${r.nowLives} of 256 roll pairs", modifier = Modifier.heightIn(min = 32.dp))
    Text(r.line, Modifier.padding(top = 4.dp), style = t.body, color = soft)
    order?.let { Text(it, Modifier.padding(top = 4.dp), style = t.caption, color = soft) }
    if (sp != null) {
        val nature = state.inputs.defender.nature
        // The points that are left over go into bulk too, so Use never leaves some unspent.
        val needs = spNeeds(sp, listOf(Stat.HP, Stat.DEF, Stat.SPD))
        UseRow("${nature.displayName} \u00b7 $needs", "Use ${nature.displayName}, $needs", { actions.onApplyBuild(CalcSide.DEFENDER, SpPlan(nature, sp)) }) {
            Text("All ${sp.total} SP spent", style = t.caption, color = soft)
        }
    }
    r.hint?.let { Text("Near miss: $it", Modifier.padding(top = 4.dp), style = t.caption, color = soft) }
}

/** A word and its switch in half a line, 48dp high. */
@Composable
internal fun SmallSwitch(text: String, spoken: String, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val fire = rememberFeedback()
    Row(
        modifier.heightIn(min = 48.dp).toggleable(on, role = Role.Switch) { fire(toggleFeedback(it)); onChange(it) }.semantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f).clearAndSetSemantics {}, style = MaterialTheme.pokiType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
        PixelSwitch(on, null)
    }
}
