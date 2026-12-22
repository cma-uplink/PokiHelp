package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.domain.displayName
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector



import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.art.FieldIcon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import app.pokihelp.core.designsystem.pokiExpandEnter
import app.pokihelp.core.designsystem.pokiExpandExit
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Ability
import app.pokihelp.core.designsystem.components.PixelSlider
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.feature.teams.AbilityField
import app.pokihelp.core.designsystem.art.StatusIcon
import app.pokihelp.core.domain.StatusRules
import app.pokihelp.feature.teams.ItemField
import app.pokihelp.feature.teams.ItemSheet
import app.pokihelp.feature.teams.NatureField
import app.pokihelp.feature.teams.NatureSheet
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.SpriteDisc
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.defenseStat
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.toggleFeedback

@Composable
internal fun AttackerCard(
    state: CalcUiState, actions: CalcActions, onPickSpecies: () -> Unit, onPickMove: () -> Unit, modifier: Modifier = Modifier,
) {
    val side = state.inputs.attacker
    val physical = state.move.category == "Physical"
    val stat = offenseStat(state.move) // Body Press attacks with Def: its stat, SP and stepper are Def's
    // Foul Play uses the target's Attack, so the user's own Attack and its SP are not the numbers in play.
    val targetAttack = state.move.id in TARGET_ATTACK
    SectionCard(title = null, modifier) {
        CardLabel("ATTACKER") { SideTools(state, CalcSide.ATTACKER, actions) }
        MetaSetNote(state, CalcSide.ATTACKER)
        val statLine = if (targetAttack) "Target ${Stat.ATK.short} ${state.defender.stats[Stat.ATK]}" else "${stat.short} ${state.attacker.stats[stat]}"
        SpeciesRow(state.attacker, side, statLine, onPickSpecies, shownShiny(CalcSide.ATTACKER, side))
        MoveRow(state.move, state.inputs.field.doubles, onPickMove)
        Stepper(boostLabel(state.move), side.boost, actions::onBoost)
        state.hitRange?.takeIf { it.min < it.max }?.let { r ->
            // 2–5 hit moves: Showdown's odds or a fixed count, as chips; longer ranges (Population Bomb) keep the stepper.
            if (r.min == 2 && r.max == 5) HitChips(side.hits, actions::onHitsSet)
            else Stepper("Hits", state.hits, actions::onHits, range = r.min..r.max, signed = false)
        }
        NaturePicker(side.nature) { actions.onNature(CalcSide.ATTACKER, it) }
        if (!targetAttack) CalcSpSlider("${stat.short} SP", side.sp[stat]) { actions.onSp(CalcSide.ATTACKER, stat, it) }
        AllSpSection(side.sp, state.maxSpTotal) { stat, v -> actions.onSp(CalcSide.ATTACKER, stat, v) }
        ItemPicker(state.attacker, side.item, state.items) { actions.onItem(CalcSide.ATTACKER, it) }
        AbilityPicker(state.attacker, state.allAbilities) { actions.onAbility(CalcSide.ATTACKER, it) }
        MoreConditions(side, state.attacker, CalcSide.ATTACKER, actions) {
            state.attackerToggle?.let { SwitchRow(it, null, side.abilityOn, onChange = actions::onAbilityOn) }
            state.counter?.let { k -> Stepper(k.label, counterValue(side, k), { actions.onCounter(k, counterValue(side, k) + it) }, range = 0..k.max, signed = false) }
        }
    }
}

@Composable
internal fun DefenderCard(state: CalcUiState, actions: CalcActions, onPickSpecies: () -> Unit, modifier: Modifier = Modifier) {
    val side = state.inputs.defender
    val stat = defenseStat(state.move) // Psyshock: Def
    val stats = state.defender.stats
    SectionCard(title = null, modifier) {
        CardLabel("DEFENDER") { SideTools(state, CalcSide.DEFENDER, actions) }
        MetaSetNote(state, CalcSide.DEFENDER)
        SpeciesRow(state.defender, side, "HP ${stats.hp} · ${stat.short} ${stats[stat]}", onPickSpecies, shownShiny(CalcSide.DEFENDER, side))
        NaturePicker(side.nature) { actions.onNature(CalcSide.DEFENDER, it) }
        CalcSpSlider("HP SP", side.sp.hp) { actions.onSp(CalcSide.DEFENDER, Stat.HP, it) }
        CalcSpSlider("${stat.short} SP", side.sp[stat]) { actions.onSp(CalcSide.DEFENDER, stat, it) }
        // Foul Play attacks with this Pokémon's Attack.
        if (state.move.id in TARGET_ATTACK) CalcSpSlider("${Stat.ATK.short} SP", side.sp.atk) { actions.onSp(CalcSide.DEFENDER, Stat.ATK, it) }
        AllSpSection(side.sp, state.maxSpTotal) { stat, v -> actions.onSp(CalcSide.DEFENDER, stat, v) }
        ItemPicker(state.defender, side.item, state.items) { actions.onItem(CalcSide.DEFENDER, it) }
        AbilityPicker(state.defender, state.allAbilities) { actions.onAbility(CalcSide.DEFENDER, it) }
        // Intimidate is an ability now: its switch shows only while Intimidate is the ability in use.
        if (state.defender.ability.id == "intimidate") SwitchRow("Intimidate", "Lowers the attacker's Attack by 1 stage", side.intimidate, onChange = actions::onIntimidate)
        MoreConditions(side, state.defender, CalcSide.DEFENDER, actions)
    }
}

@Composable
internal fun SwapButton(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        PixelIconButton(PixelIcons.swap, "Swap attacker and defender", onClick, enabled = enabled)
    }
}

/** Title with the switch at the end; the description runs full width underneath, never beside the switch. */
@Composable
internal fun SwitchRow(title: String, subtitle: String?, checked: Boolean, icon: ImageVector? = null, onChange: (Boolean) -> Unit) {
    val fire = rememberFeedback()
    Column(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch) { fire(toggleFeedback(it)); onChange(it) },
        verticalArrangement = Arrangement.Center,
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (icon != null) FieldIcon(icon)
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            PixelSwitch(checked, null)
        }
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardLabel(text: String, action: (@Composable () -> Unit)? = null) {
    // FlowRow: the action drops below the title when there is no room, so the title never breaks mid-word.
    FlowRow(
        Modifier.fillMaxWidth().heightIn(min = if (action != null) 40.dp else 0.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(text, style = MaterialTheme.typography.labelMedium.forLabel(text), color = MaterialTheme.colorScheme.primary, softWrap = false)
        }
        action?.invoke()
    }
}

/** Shiny shows on the attacker card only: the defender is always someone else's Pokémon. */
internal fun shownShiny(side: CalcSide, s: Side): Boolean = side == CalcSide.ATTACKER && s.shiny

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpeciesRow(view: SideView, side: Side, statLine: String, onClick: () -> Unit, shiny: Boolean) {
    // FlowRow: the stat column drops below when narrow, so the name never squeezes to a sliver.
    FlowRow(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClickLabel = "Change Pokémon", onClick = onClick).heightIn(min = Dense.rowMin),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SpriteDisc(view.species.spriteId, view.species.types.first(), Sprites.row, contentDescription = null, shiny = shiny)
            Column {
                Text(breakAfterHyphen(displayName(view.species)), Modifier.realName(displayName(view.species)), style = MaterialTheme.typography.titleMedium)
                Text(
                    "${view.itemName} · ${side.nature.displayName}",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // weight(1f): on one line the stats sit at the row end; when wrapped they fill the line and stay end-aligned.
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text(spSummary(side.sp), Modifier.semantics { contentDescription = spSpoken(side.sp) }, style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(statLine, style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.Medium)
        }
    }
}

/** The move field: a flat c4 tile (design `.fld`), name, type chip (just its symbol when narrow), BP line, chevron. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MoveRow(move: Move, doubles: Boolean, onClick: () -> Unit, chip: ChipSize = ChipSize.Full) {
    val c = MaterialTheme.colorScheme
    PixelSurface(
        Modifier.fillMaxWidth(), shape = PixelShapes.c4, color = c.surfaceContainerHigh, border = c.outline, onClick = onClick,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = LocalDenseTokens.current.rowMin).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            // One line when it fits: name, type chip, BP. Each piece is whole, so a narrow row wraps between them, never mid-word.
            TypeChipFlow(Modifier.weight(1f).padding(vertical = Spacing.xs), gap = Spacing.sm, lineGap = 2.dp) {
                Text(move.name, style = MaterialTheme.pokiType.body, fontWeight = FontWeight.SemiBold)
                TypeChip(move.type, size = chip)
                Text(moveLine(move, doubles = doubles), style = MaterialTheme.pokiType.numberDense, color = c.onSurfaceVariant)
            }
            PixelIcon(PixelIcons.chevronDown, "Change move")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Stepper(label: String, value: Int, onDelta: (Int) -> Unit, range: IntRange = -6..6, signed: Boolean = true) {
    val shown = if (signed && value > 0) "+$value" else "$value"
    // FlowRow: the controls drop below the label when narrow instead of touching it; weight(1f) keeps them end-aligned.
    FlowRow(
        Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        // Label and value read as one: "Attack boost, +1".
        Text(
            label, Modifier.semantics(mergeDescendants = true) { stateDescription = shown },
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            PixelIconButton(PixelIcons.minus, "Lower $label", { onDelta(-1) }, enabled = value > range.first)
            Text(
                shown, Modifier.widthIn(min = 32.dp).clearAndSetSemantics {},
                textAlign = TextAlign.Center, style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.Medium,
            )
            PixelIconButton(PixelIcons.plus, "Raise $label", { onDelta(1) }, enabled = value < range.last)
        }
    }
}

/** The attacker's boost as the design draws it: minus, a centred "Attack boost" over the value, plus; at least 170dp wide. */
@Composable
internal fun BoostStepper(label: String, value: Int, onDelta: (Int) -> Unit, modifier: Modifier = Modifier) {
    val shown = if (value > 0) "+$value" else "$value"
    Row(modifier.widthIn(min = 170.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelIconButton(PixelIcons.minus, "Lower $label", { onDelta(-1) }, enabled = value > -6)
        // Label and value read as one: "Attack boost, +1".
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { stateDescription = shown }, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.pokiType.caption.copy(fontWeight = FontWeight.Normal), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Text(shown, Modifier.clearAndSetSemantics {}, style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.SemiBold)
        }
        PixelIconButton(PixelIcons.plus, "Raise $label", { onDelta(1) }, enabled = value < 6)
    }
}

/** Nature field that opens the shared nature sheet (the one the team editor uses). */
@Composable
internal fun NaturePicker(nature: Nature, modifier: Modifier = Modifier, onPick: (Nature) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    NatureField(nature, { open = true }, modifier)
    if (open) NatureSheet(nature, { onPick(it); open = false }, { open = false })
}

/** Item field that opens the shared item sheet. A Mega holds its stone: the field shows it, locked, and does not open. */
@Composable
internal fun ItemPicker(view: SideView, item: String?, items: List<Item>, modifier: Modifier = Modifier, onPick: (String?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val mega = view.species.isMega
    Column(modifier) {
        // A Mega's own types are its stone's colours.
        ItemField(item, view.itemName, if (mega) view.species.types else null, { open = true }, enabled = !mega)
        if (mega) Text("Megas hold their stone", Modifier.padding(start = 12.dp, top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open && !mega) ItemSheet(items, item, emptyMap(), { onPick(it); open = false }, { open = false })
}

@Composable
internal fun AllSpSection(sp: Stats, maxTotal: Int, onSp: (Stat, Int) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column {
        AllSpHeader(sp, maxTotal, open, { open = !open })
        AnimatedVisibility(open, enter = pokiExpandEnter(), exit = pokiExpandExit()) { AllSpBody(sp, onSp) }
    }
}

/** The "All SP · N SP left" row alone, so the side panel can set it beside More conditions. */
@Composable
internal fun AllSpHeader(sp: Stats, maxTotal: Int, open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) =
    ExpandRow("All SP", open, onToggle, "all SP", modifier, trailing = "${maxTotal - sp.total} SP left")

/** The six SP sliders. */
@Composable
internal fun AllSpBody(sp: Stats, onSp: (Stat, Int) -> Unit) {
    Column { Stat.entries.forEach { stat -> CalcSpSlider("${stat.short} SP", sp[stat]) { onSp(stat, it) } } }
}

/** One 48dp row that opens and closes a section: title, optional muted [trailing] text at the end, chevron. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExpandRow(title: String, open: Boolean, onToggle: () -> Unit, what: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClickLabel = if (open) "Collapse $what" else "Expand $what", onClick = onToggle)
            .semantics(mergeDescendants = true) { stateDescription = if (open) "Expanded" else "Collapsed" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // FlowRow: the trailing text drops under the title when there is no room, never breaking a word.
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.padding(end = Spacing.sm), style = MaterialTheme.typography.bodyMedium)
            if (trailing != null) Text(trailing, style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
    }
}

/** One SP row at the slider's own 48dp height (the 40dp compact rows are gone). */
@Composable
internal fun CalcSpSlider(label: String, value: Int, onChange: (Int) -> Unit) = SpSlider(label, value, onChange)

/** "Hits  [2–5 odds] [2] [3] [4] [5]": null is Showdown's odds (35/35/15/15). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HitChips(hits: Int?, onPick: (Int?) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Hits", style = MaterialTheme.typography.bodyMedium)
        PixelFilterChip("2–5 odds", hits == null, { onPick(null) })
        (2..5).forEach { n -> PixelFilterChip("$n", hits == n, { onPick(n) }, Modifier.semantics { contentDescription = "$n hits" }) }
    }
}

/** Ability field that opens the calc's ability sheet: the species' own, the rest behind "Show all abilities". */
@Composable
internal fun AbilityPicker(view: SideView, all: List<Ability>, modifier: Modifier = Modifier, onPick: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    AbilityField(view.ability, { open = true }, modifier)
    if (open) CalcAbilitySheet(all, view.abilities, view.ability.id, { onPick(it); open = false }, { open = false })
}

/**
 * "More conditions": status and current HP for this side, plus [extra] (the attacker's ability switch and count input).
 * Folded by default so the card stays short; the row's trailing text says what is set.
 */
@Composable
internal fun MoreConditions(side: Side, view: SideView, which: CalcSide, actions: CalcActions, extra: @Composable () -> Unit = {}) {
    var open by rememberSaveable(which) { mutableStateOf(false) }
    Column {
        MoreConditionsHeader(side, open, { open = !open })
        AnimatedVisibility(open, enter = pokiExpandEnter(), exit = pokiExpandExit()) { MoreConditionsBody(side, view, which, actions, extra) }
    }
}

/** The "More conditions" row alone (its trailing text says what is set), so the side panel can set it beside All SP. */
@Composable
internal fun MoreConditionsHeader(side: Side, open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val status = side.effectiveStatus
    val summary = listOfNotNull(status.takeIf { it != Status.NONE }?.label, "${side.hpPercent}% HP".takeIf { side.hpPercent < 100 }).joinToString(" · ")
    ExpandRow("More conditions", open, onToggle, "more conditions", modifier, trailing = summary.ifEmpty { null })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MoreConditionsBody(side: Side, view: SideView, which: CalcSide, actions: CalcActions, extra: @Composable () -> Unit = {}) {
    val status = side.effectiveStatus
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        // HD glyph and word on each chip; a status the game blocks is greyed, and why is said once below (B4).
        val reasons = Status.entries.associateWith { StatusRules.blockReason(it, view.species.types, view.ability.id) }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Status", style = MaterialTheme.typography.bodyMedium)
            Status.entries.forEach { s ->
                PixelFilterChip(
                    s.label, s == status, { actions.onStatus(which, s) },
                    Modifier.semantics { reasons[s]?.let { stateDescription = it } }, enabled = reasons[s] == null,
                    leading = { StatusIcon(s) }, // Healthy is a heart; the chip's own check marks the selected one
                )
            }
        }
        reasons.values.filterNotNull().distinct().forEach { r ->
            Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(PixelIcons.info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(r, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        HpSlider(side.hpPercent) { actions.onHp(which, it) }
        extra()
    }
}

/** Current HP, 1–100%: Multiscale needs 100, Blaze and friends 33 or less, Eruption scales with it. */
@Composable
private fun HpSlider(percent: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text("HP", Modifier.widthIn(min = 52.dp), style = MaterialTheme.typography.bodyMedium)
        PixelSlider(percent, { onChange(it.coerceAtLeast(1)) }, 100, "Current HP", "$percent%", Modifier.weight(1f))
        Text("$percent%", Modifier.widthIn(min = 48.dp).clearAndSetSemantics {}, textAlign = TextAlign.End, style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.Medium)
    }
}
