package app.pokihelp.feature.calc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Move
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelStepper
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.StepperLook
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pokiExpandEnter
import app.pokihelp.core.designsystem.pokiExpandExit
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.defenseStat
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.feature.teams.page.natureEffect

/** The soft words beside the move's name: "100 BP · spread", "25 BP each" for a move with several [hits]. */
internal fun moveFacts(move: Move, doubles: Boolean, hits: Boolean): String = listOfNotNull(
    if (move.power > 0) "${move.power} BP" + (if (hits) " each" else "") else null,
    if (doubles && move.target in SPREAD_TARGETS) "spread" else null,
).joinToString(" · ")

/** The stages a side's More conditions show, by stat: the attacker's own attack stat is its stepper's. */
internal fun shownStage(side: Side, stat: Stat, stepper: Stat?, attacker: Boolean): Int = if (attacker && stat == stepper) side.boost else side.stages[stat] ?: 0

/** One side's whole panel (C1, C1a): its spread, the move, the sliders this move uses, item, ability, nature, one stage stepper, and two rows that open. */
@Composable
internal fun SidePanel(state: CalcUiState, actions: CalcActions, side: CalcSide, onPickMove: () -> Unit, modifier: Modifier = Modifier, conditionsOpen: Boolean = false, usage: SlotUsage? = null) {
    val attacker = side == CalcSide.ATTACKER
    val s = if (attacker) state.inputs.attacker else state.inputs.defender
    val view = if (attacker) state.attacker else state.defender
    val move = state.move
    val stat = if (attacker) offenseStat(move) else defenseStat(move) // Body Press attacks with Def; Psyshock hits Def
    val targetAttack = move.id in TARGET_ATTACK // Foul Play uses the target's Attack
    val stepper = stat.takeIf { !(attacker && targetAttack) }
    val large = isLargeText()
    // Both sides' open sections are held here, so each side keeps its own when the switch moves between them.
    val allSpA = rememberSaveable("allSpA") { mutableStateOf(false) }
    val moreA = rememberSaveable("moreA") { mutableStateOf(conditionsOpen) }
    val allSpD = rememberSaveable("allSpD") { mutableStateOf(false) }
    val moreD = rememberSaveable("moreD") { mutableStateOf(conditionsOpen) }
    var allSp by if (attacker) allSpA else allSpD
    var more by if (attacker) moreA else moreD
    Column(modifier.fillMaxWidth()) {
        val statLine = when {
            !attacker -> "${stat.short} ${view.stats[stat]}"
            targetAttack -> "Target ${Stat.ATK.short} ${state.defender.stats[Stat.ATK]}"
            else -> "${stat.short} ${view.stats[stat]}"
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val soft = MaterialTheme.colorScheme.onSurfaceVariant
            Column(Modifier.weight(1f)) {
                Text(
                    buildAnnotatedString {
                        append(spOnly(s.sp))
                        withStyle(SpanStyle(color = soft)) { append(" → ") }
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(statLine) }
                    },
                    Modifier.semantics { contentDescription = "${spSpoken(s.sp)}. $statLine" }, style = MaterialTheme.pokiType.body, fontWeight = FontWeight.Medium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                MetaSetNote(state, side)
            }
            SideTools(state, side, actions, Modifier.offset(x = 12.dp))
        }
        if (attacker) {
            MoveField(state, onPickMove)
            if (!more) MoveHits(state, actions)
            if (!targetAttack) CalcSpSlider(stat.short, s.sp[stat]) { actions.onSp(side, stat, it) }
        } else {
            CalcSpSlider(Stat.HP.short, s.sp.hp) { actions.onSp(side, Stat.HP, it) }
            CalcSpSlider(stat.short, s.sp[stat]) { actions.onSp(side, stat, it) }
            // Foul Play attacks with this Pokémon's Attack.
            if (targetAttack) CalcSpSlider(Stat.ATK.short, s.sp.atk) { actions.onSp(side, Stat.ATK, it) }
        }
        ItemAndAbility(state, view, s.item, large, usage, { actions.onItem(side, it) }) { actions.onAbility(side, it) }
        NaturePicker(s.nature, Modifier.padding(top = 8.dp), usage, stat, { natureEffect(view.species.baseStats, s.sp, it, state.maxSpPerStat) }) { actions.onNature(side, it) }
        PixelStepper(
            // Foul Play's stepper is the target's Attack.
            if (attacker) boostLabel(move) else stageLabel(stat), if (attacker) s.boost else shownStage(s, stat, stat, false),
            { if (attacker) actions.onBoost(it) else actions.onStage(side, stat, it) }, look = StepperLook.Wide,
        )
        PixelDivider()
        // Two halves of one line; one under the other with large text. What opens stands under both.
        val sp = @Composable { m: Modifier -> AllSpHeader(s.sp, state.maxSpTotal, allSp, { allSp = !allSp }, m) }
        val conditions = @Composable { m: Modifier -> MoreConditionsHeader(s, stepper, more, { more = !more }, m) }
        if (large) {
            sp(Modifier)
            OpenPart(allSp) { AllSpBody(s.sp) { st, v -> actions.onSp(side, st, v) } }
            conditions(Modifier)
        } else {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp)) { sp(Modifier.weight(1f)); conditions(Modifier.weight(1f)) }
            OpenPart(allSp) { AllSpBody(s.sp) { st, v -> actions.onSp(side, st, v) } }
        }
        OpenPart(more) { MoreConditionsBody(state, side, stepper, actions) }
    }
}

@Composable
private fun OpenPart(open: Boolean, content: @Composable () -> Unit) = AnimatedVisibility(open, enter = pokiExpandEnter(), exit = pokiExpandExit()) { content() }

/** The move: its type, name and power. A set without an attack asks for one. */
@Composable
private fun MoveField(state: CalcUiState, onPick: () -> Unit) {
    val move = state.move
    if (state.noMove) return SelectRow("Move", "Choose a move", onPick, labelShown = false, empty = true)
    SelectRow("Move", onPick, labelShown = false, leading = { TypeIcon(move.type, size = 16.dp, nameOnLongPress = false) }) { colour ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(move.name, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.cardTitle, color = colour, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(moveFacts(move, state.inputs.field.doubles, state.hitRange != null), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        }
    }
}

/** Item and Ability side by side while both values fit on their line, else one under the other. */
@Composable
private fun ItemAndAbility(state: CalcUiState, view: SideView, item: String?, large: Boolean, usage: SlotUsage?, onItem: (String?) -> Unit, onAbility: (String) -> Unit) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val type = MaterialTheme.pokiType.body
    val value = type.copy(fontWeight = FontWeight.Medium)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val pair = !large && fieldsPairFit(
            maxWidth.value, fieldNeedDp(measurer.widthDp("Item", type, density), measurer.widthDp(view.itemName, value, density)),
            fieldNeedDp(measurer.widthDp("Ability", type, density), measurer.widthDp(view.ability.name, value, density)),
        )
        val first = @Composable { m: Modifier -> ItemPicker(view, item, state.items, m, usage, onItem) }
        val second = @Composable { m: Modifier -> AbilityPicker(view, state.allAbilities, m, usage, onAbility) }
        if (pair) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { first(Modifier.weight(1f)); second(Modifier.weight(1f)) }
        else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { first(Modifier); second(Modifier) }
    }
}
