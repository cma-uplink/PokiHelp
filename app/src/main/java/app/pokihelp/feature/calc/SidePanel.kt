package app.pokihelp.feature.calc

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.pokiExpandEnter
import app.pokihelp.core.designsystem.pokiExpandExit
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.GuessTag
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.defenseStat
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.feature.teams.page.LIVE_GUESS_NOTE

/** Two fields share a row only on a normal text size and when both minimums plus the gap fit. */
internal fun pairFits(availableDp: Float, firstMinDp: Float, secondMinDp: Float, fontScale: Float, gapDp: Float = 8f): Boolean =
    fontScale <= 1.15f && firstMinDp + gapDp + secondMinDp <= availableDp

/** The move shows its name next to the type when there is room; at 360dp or large text just the symbol. */
internal fun moveChipSize(availableDp: Float, fontScale: Float): ChipSize = if (availableDp / fontScale >= 340f) ChipSize.Full else ChipSize.Symbol

/** True when this side's set is a typical-nature guess on live data (the Guess tag shows beside the SP and the nature). */
internal fun sideIsGuess(state: CalcUiState, side: CalcSide): Boolean =
    (if (side == CalcSide.ATTACKER) state.meta?.attackerNote else state.meta?.defenderNote) == LIVE_GUESS_NOTE

@Composable
private fun FieldPair(fits: Boolean, first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    if (fits) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.Top) { first(Modifier.weight(1f)); second(Modifier.weight(1f)) }
    else Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) { first(Modifier.fillMaxWidth()); second(Modifier.fillMaxWidth()) }
}

/** One side's whole panel (frames 21, 22): every control of the old attacker and defender cards, in the design's order. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SidePanel(state: CalcUiState, actions: CalcActions, side: CalcSide, onPickMove: () -> Unit, modifier: Modifier = Modifier) {
    val attacker = side == CalcSide.ATTACKER
    val s = if (attacker) state.inputs.attacker else state.inputs.defender
    val view = if (attacker) state.attacker else state.defender
    val guess = sideIsGuess(state, side)
    val fontScale = LocalDensity.current.fontScale
    val move = state.move
    val stat = if (attacker) offenseStat(move) else defenseStat(move) // Body Press attacks with Def; Psyshock hits Def
    val targetAttack = move.id in TARGET_ATTACK // Foul Play uses the target's Attack
    // Both sides' open sections are held here, so each side keeps its own when the switch moves between them.
    val allSpA = rememberSaveable("allSpA") { mutableStateOf(false) }
    val moreA = rememberSaveable("moreA") { mutableStateOf(false) }
    val allSpD = rememberSaveable("allSpD") { mutableStateOf(false) }
    val moreD = rememberSaveable("moreD") { mutableStateOf(false) }
    var allSp by if (attacker) allSpA else allSpD
    var more by if (attacker) moreA else moreD
    SectionCard(title = null, modifier) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val w = maxWidth.value
            // Field layout, measured here (outside any intrinsic-height row): pairs only when each value keeps one line at the floor size.
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val type = MaterialTheme.pokiType
            val floor = type.fieldFloor(type.body)
            val itemNeed = fieldNeedDp(measurer.widthDp("Item", type.body, density), measurer.widthDp(view.itemName, floor, density), if (s.item != null) ITEM_ICON else 0f)
            val abilityNeed = fieldNeedDp(measurer.widthDp("Ability", type.body, density), measurer.widthDp(view.ability.name, floor, density))
            val itemsPaired = fieldsPairFit(w, itemNeed, abilityNeed)
            val natureLabel = measurer.widthDp("Nature", type.body, density)
            val natureFloor = natureLineDp(measurer, s.nature, floor, density)
            // The boost stepper needs 170 dp; the nature beside it must still fit one line at the floor size.
            val naturePaired = attacker && fieldsPairFit(w, fieldNeedDp(natureLabel, natureFloor), 170f)
            val natureRoom = fieldValueRoomDp(if (naturePaired) (w - 8f) / 2f else w, natureLabel)
            val natureFit = natureFit(natureRoom, natureLineDp(measurer, s.nature, type.body, density), natureFloor)
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val statLine = when {
                    !attacker -> "HP ${view.stats.hp} · ${stat.short} ${view.stats[stat]}"
                    targetAttack -> "Target ${Stat.ATK.short} ${state.defender.stats[Stat.ATK]}"
                    else -> "${stat.short} ${view.stats[stat]}"
                }
                // FlowRow: the tools drop below the numbers when narrow.
                FlowRow(
                    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                spSummary(s.sp), Modifier.semantics { contentDescription = spSpoken(s.sp) },
                                style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (guess) GuessTag()
                        }
                        Text(statLine, style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.Medium)
                    }
                    SideTools(state, side, actions)
                }
                MetaSetNote(state, side)
                if (attacker) {
                    MoveRow(move, state.inputs.field.doubles, onPickMove, moveChipSize(w, fontScale))
                    state.hitRange?.takeIf { it.min < it.max }?.let { r ->
                        // 2–5 hit moves: Showdown's odds or a fixed count, as chips; longer ranges (Population Bomb) keep the stepper.
                        if (r.min == 2 && r.max == 5) HitChips(s.hits, actions::onHitsSet)
                        else Stepper("Hits", state.hits, actions::onHits, range = r.min..r.max, signed = false)
                    }
                    if (!targetAttack) CalcSpSlider("${stat.short} SP", s.sp[stat]) { actions.onSp(side, stat, it) }
                } else {
                    CalcSpSlider("HP SP", s.sp.hp) { actions.onSp(side, Stat.HP, it) }
                    CalcSpSlider("${stat.short} SP", s.sp[stat]) { actions.onSp(side, stat, it) }
                    // Foul Play attacks with this Pokémon's Attack.
                    if (targetAttack) CalcSpSlider("${Stat.ATK.short} SP", s.sp.atk) { actions.onSp(side, Stat.ATK, it) }
                }
                FieldPair(
                    itemsPaired,
                    { m -> ItemPicker(view, s.item, state.items, m) { actions.onItem(side, it) } },
                    { m -> AbilityPicker(view, state.allAbilities, m) { actions.onAbility(side, it) } },
                )
                if (attacker) {
                    FieldPair(
                        naturePaired,
                        { m -> Column(m, verticalArrangement = Arrangement.spacedBy(4.dp)) { NaturePicker(s.nature, natureFit) { actions.onNature(side, it) }; if (guess) GuessTag() } },
                        { m -> BoostStepper(boostLabel(move), s.boost, actions::onBoost, m) },
                    )
                } else {
                    // Intimidate is an ability now: its switch shows only while Intimidate is the ability in use.
                    if (view.ability.id == "intimidate") SwitchRow("Intimidate", "Lowers the attacker's Attack by 1 stage", s.intimidate, onChange = actions::onIntimidate)
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        NaturePicker(s.nature, natureFit, Modifier.fillMaxWidth()) { actions.onNature(side, it) }
                        if (guess) GuessTag()
                    }
                }
                val extra: @Composable () -> Unit = {
                    if (attacker) {
                        state.attackerToggle?.let { SwitchRow(it, null, s.abilityOn, onChange = actions::onAbilityOn) }
                        state.counter?.let { k -> Stepper(k.label, counterValue(s, k), { actions.onCounter(k, counterValue(s, k) + it) }, range = 0..k.max, signed = false) }
                    }
                }
                if (!allSp && !more && pairFits(w, 150f, 150f, fontScale, gapDp = 20f)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(20.dp), Alignment.CenterVertically) {
                        AllSpHeader(s.sp, state.maxSpTotal, false, { allSp = true }, Modifier.weight(1f))
                        MoreConditionsHeader(s, false, { more = true }, Modifier.weight(1f))
                    }
                } else {
                    // Opened content goes full width under its own row.
                    Column {
                        AllSpHeader(s.sp, state.maxSpTotal, allSp, { allSp = !allSp })
                        AnimatedVisibility(allSp, enter = pokiExpandEnter(), exit = pokiExpandExit()) { AllSpBody(s.sp) { st, v -> actions.onSp(side, st, v) } }
                    }
                    Column {
                        MoreConditionsHeader(s, more, { more = !more })
                        AnimatedVisibility(more, enter = pokiExpandEnter(), exit = pokiExpandExit()) { MoreConditionsBody(s, view, side, actions, extra) }
                    }
                }
            }
        }
    }
}
