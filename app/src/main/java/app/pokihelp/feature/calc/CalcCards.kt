package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.StatusIcon
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.NumberBox
import app.pokihelp.core.designsystem.components.OptionsDialog
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSlider
import app.pokihelp.core.designsystem.components.PixelStepper
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StepperLook
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.toggleFeedback
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.StatusRules
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.domain.damage.RETURN_MOVES
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.ItemSheet
import app.pokihelp.feature.teams.page.SetNatureSheet
import app.pokihelp.feature.teams.page.StatDelta

/** A 48 dp switch row. [oneLineTitle]: the title stays on one line, shrinking to the caption size, then "…" (else it wraps). [strong]: a title of its own, not one of a group. */
@Composable
internal fun SwitchRow(
    title: String, subtitle: String?, checked: Boolean, icon: ImageVector? = null, oneLineTitle: Boolean = false, strong: Boolean = false, onChange: (Boolean) -> Unit,
) {
    val style = if (strong) MaterialTheme.pokiType.cardTitle else MaterialTheme.pokiType.body
    val fire = rememberFeedback()
    Column(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch) { fire(toggleFeedback(it)); onChange(it) },
        verticalArrangement = Arrangement.Center,
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (icon != null) FieldIcon(icon)
            if (oneLineTitle) Text(
                title, Modifier.weight(1f), style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = MaterialTheme.pokiType.caption.fontSize, maxFontSize = MaterialTheme.pokiType.body.fontSize, stepSize = 0.5.sp),
            )
            else Text(title, Modifier.weight(1f), style = style)
            PixelSwitch(checked, null)
        }
        if (subtitle != null) Text(subtitle, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Shiny shows on the attacker card only: the defender is always someone else's Pokémon. */
internal fun shownShiny(side: CalcSide, s: Side): Boolean = side == CalcSide.ATTACKER && s.shiny

/** Nature field that opens the shared nature sheet (the one the team editor uses): what players run on it by [usage], the natures for [first] before the others. */
@Composable
internal fun NaturePicker(
    nature: Nature, modifier: Modifier = Modifier, usage: SlotUsage? = null, effect: ((Nature) -> List<StatDelta>)? = null, onPick: (Nature) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    CalcNatureField(nature, { open = true }, modifier)
    if (open) SetNatureSheet(
        nature, usage, effect, { onPick(it); open = false }, { open = false },
    )
}

/**
 * Item field that opens the shared item sheet: every item, the species' own Mega Stones at the top ([SideView.stones]; Charizard has
 * X and Y) and its top items under "For this slot". Picking a stone makes it the Mega; on a Mega, the stone is the pinned item, and any other
 * item or its × makes it the base form again (CalcViewModel.onItem).
 */
@Composable
internal fun ItemPicker(view: SideView, item: String?, items: List<Item>, modifier: Modifier = Modifier, usage: SlotUsage? = null, onPick: (String?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    CalcItemField(view.itemName, { open = true }, modifier)
    val all = remember(view.stones, items) { view.stones + items }
    if (open) ItemSheet(all, item, view.megaTypes, { onPick(it); open = false }, { open = false }, popular = view.popular, usage = usage)
}

/** The "All SP · 0 left" row alone, so the side panel can set it beside More conditions. */
@Composable
internal fun AllSpHeader(sp: Stats, maxTotal: Int, open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) =
    ExpandRow("All SP", open, onToggle, "all SP", modifier, trailing = "${maxTotal - sp.total} left", smallTrailing = true)

/** The six SP sliders. */
@Composable
internal fun AllSpBody(sp: Stats, onSp: (Stat, Int) -> Unit) {
    Column { Stat.entries.forEach { stat -> CalcSpSlider(stat.short, sp[stat]) { onSp(stat, it) } } }
}

/** One 48dp row that opens and closes a section: the title, optional soft [trailing] text at the end ([smallTrailing]: the caption size), the arrow. */
@Composable
internal fun ExpandRow(
    title: String, open: Boolean, onToggle: () -> Unit, what: String, modifier: Modifier = Modifier, trailing: String? = null, smallTrailing: Boolean = false,
    trailingSpoken: String? = trailing, action: (@Composable () -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp)
            .pixelClickable(role = Role.Button, onClickLabel = if (open) "Collapse $what" else "Expand $what", onClick = onToggle)
            .semantics(mergeDescendants = action == null) { stateDescription = if (open) "Expanded" else "Collapsed" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(title, Modifier.weight(1f), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (trailing != null) Text(
            trailing, Modifier.widthIn(max = 200.dp).semantics { contentDescription = trailingSpoken ?: trailing }, style = if (smallTrailing) t.caption else t.body, color = c.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End,
        )
        action?.invoke()
        PixelGlyph(if (open) Glyphs.chevronUp else Glyphs.chevronDown, tint = c.onSurfaceVariant)
    }
}

/** One SP row at the slider's own 48dp height (the 40dp compact rows are gone). */
@Composable
internal fun CalcSpSlider(label: String, value: Int, onChange: (Int) -> Unit) = SpSlider(label, value, onChange)

/** "Hits [2 3 4 5]" for a 2–5 hit move. Null [hits] is the usual odds (35/35/15/15): no number is chosen, and the row says so. */
@Composable
internal fun HitsRow(hits: Int?, onPick: (Int?) -> Unit, modifier: Modifier = Modifier) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text("Hits", style = MaterialTheme.pokiType.body)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (hits == null) Text(USUAL_ODDS, style = MaterialTheme.pokiType.caption, color = soft, maxLines = 1)
            else TextLink(USUAL_ODDS, { onPick(null) }, spoken = "Use the usual odds, 2 to 5 hits", atEnd = false)
        }
        SegmentedControl(
            (2..5).map { "$it" }, (hits ?: 0) - 2, { onPick(it + 2) }, Modifier.widthIn(max = 224.dp).weight(2.6f), allowStack = false,
            contentDescriptions = (2..5).map { "$it hits" },
        )
    }
}
internal const val USUAL_ODDS = "Usual odds"

/** One range's hits: [HitsRow] for a 2–5 hit move, a stepper for a longer one (Population Bomb); nothing for a move with a set count. */
@Composable
internal fun MoveHits(state: CalcUiState, actions: CalcActions) {
    val r = state.hitRange?.takeIf { it.min < it.max } ?: return
    if (r.min == 2 && r.max == 5) HitsRow(state.inputs.attacker.hits, actions::onHitsSet)
    else PixelStepper("Hits", state.hits, actions::onHits, range = r.min..r.max, signed = false, look = StepperLook.Wide)
}

/**
 * What only this move asks for, under the move itself: the switch that doubles it, Spit Up's Stockpiles, who helps with Beat Up, and for a
 * hit it gives back ([RETURN_MOVES]) which hit that is.
 */
@Composable
internal fun MoveAsks(state: CalcUiState, actions: CalcActions, onPickHelper: () -> Unit) {
    if (state.noMove) return
    val side = state.inputs.attacker
    state.moveSwitch?.let { ConditionSwitch(it, side.moveOn, actions::onMoveOn) }
    if (state.counter == Counter.STOCKPILES) CounterStepper(Counter.STOCKPILES, side, actions)
    state.helpers?.let { HelpersRow(it, state.maxHelpers, onPickHelper, actions::onRemoveHelper) }
    state.moveNote?.let { Text(it, Modifier.fillMaxWidth().padding(vertical = 4.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
private fun CounterStepper(k: Counter, side: Side, actions: CalcActions) =
    PixelStepper(k.label, counterValue(side, k), { actions.onCounter(k, counterValue(side, k) + it) }, range = k.min..k.max, signed = false, look = StepperLook.Wide)

/** "Who helps?": Beat Up hits once more for each healthy Pokémon brought. Tap one to take it out, the plus to add one. */
@Composable
private fun HelpersRow(helpers: List<Species>, max: Int, onAdd: () -> Unit, onRemove: (Int) -> Unit) {
    val t = MaterialTheme.pokiType
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Who helps?", style = t.body)
            Text(if (helpers.isEmpty()) "Each one you brought adds a hit" else "Tap one to take it out", style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        helpers.forEachIndexed { i, s ->
            SpriteSlot(
                s.spriteId, s.types.first(), 48.dp, Modifier.pixelClickable(role = Role.Button, onClickLabel = "Take it out") { onRemove(i) }, contentDescription = "${displayName(s)} helps",
            )
        }
        if (helpers.size < max) PixelIconButton(PixelIcons.plus, "Add a helper", onAdd)
    }
}

/** Ability field that opens the calc's ability sheet: the species' own, the rest behind "Show all abilities". */
@Composable
internal fun AbilityPicker(view: SideView, all: List<Ability>, modifier: Modifier = Modifier, usage: SlotUsage? = null, onPick: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    CalcAbilityField(view.ability, { open = true }, modifier)
    if (open) CalcAbilitySheet(all, view.abilities, view.ability.id, { onPick(it); open = false }, { open = false }, usage)
}

/** What a side's More conditions hold, in words: "Burned", "50% HP", "Def +1". [stepper]: the stat whose stage the panel shows itself. */
internal fun conditionWords(side: Side, stepper: Stat?): List<String> = listOfNotNull(
    side.effectiveStatus.takeIf { it != Status.NONE }?.label, "${side.hpPercent}% HP".takeIf { side.hpPercent < 100 },
) + Stat.entries.filter { it != stepper && (side.stages[it] ?: 0) != 0 }.map { "${it.short} ${stageText(side.stages.getValue(it))}" }

/** The "More conditions" row alone, so the side panel can set it beside All SP. What is set shows as its number ("2 set") and is read out whole. */
@Composable
internal fun MoreConditionsHeader(side: Side, stepper: Stat?, open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val set = conditionWords(side, stepper)
    ExpandRow(
        "More conditions", open, onToggle, "more conditions", modifier, trailing = if (set.isEmpty() || open) null else if (set.size == 1 && set[0].length <= 7) set[0] else "${set.size} set",
        smallTrailing = true, trailingSpoken = set.joinToString(", ").ifEmpty { null },
    )
}

/**
 * More conditions, open (C3): current HP, status, the stages of the stats the panel has no stepper for, and what only this Pokémon's
 * move or ability asks (its hits, the counter and its switches).
 */
@Composable
internal fun MoreConditionsBody(state: CalcUiState, which: CalcSide, shown: Stat?, actions: CalcActions) {
    val attacker = which == CalcSide.ATTACKER
    val side = if (attacker) state.inputs.attacker else state.inputs.defender
    val view = if (attacker) state.attacker else state.defender
    Column(Modifier.fillMaxWidth()) {
        HpSlider(side.hpPercent) { actions.onHp(which, it) }
        StatusRow(side.effectiveStatus, view, Modifier) { actions.onStatus(which, it) }
        SectionLabel("Stat stages", Modifier.padding(top = 12.dp))
        val stats = NATURE_ORDER.filter { it != shown }
        // Two steppers to a line; one under the other with large text.
        stats.chunked(if (isLargeText()) 1 else 2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                pair.forEach { stat ->
                    PixelStepper(
                        stat.short, shownStage(side, stat, shown, attacker), { actions.onStage(which, stat, it) }, Modifier.weight(1f), look = StepperLook.Tight,
                        lowerSpoken = "Lower the ${stat.short} stage", raiseSpoken = "Raise the ${stat.short} stage",
                    )
                }
                if (pair.size == 1 && !isLargeText()) Spacer(Modifier.weight(1f))
            }
        }
        if (attacker) {
            // Stockpiles stand under the move itself ([MoveAsks]).
            state.counter?.takeIf { it != Counter.STOCKPILES }?.let { k -> PixelDivider(); CounterStepper(k, side, actions) }
            state.attackerToggle?.let { PixelDivider(); ConditionSwitch(it, side.abilityOn, actions::onAbilityOn) }
        } else if (view.ability.id == "intimidate") {
            // Intimidate counts only while it is the ability in use, so the switch shows only then.
            PixelDivider(); ConditionSwitch(INTIMIDATE_SWITCH, side.intimidate, actions::onIntimidate)
        }
    }
}
private val NATURE_ORDER = listOf(Stat.ATK, Stat.DEF, Stat.SPA, Stat.SPD, Stat.SPE)
internal const val INTIMIDATE_SWITCH = "Intimidate: attacker's Attack \u22121"

/** One yes-or-no condition: its words in the row face and the switch. */
@Composable
internal fun ConditionSwitch(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val fire = rememberFeedback()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch) { fire(toggleFeedback(it)); onChange(it) },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
        PixelSwitch(checked, null)
    }
}

/** "Status  None ▾": its pop-up greys what this Pokémon can't have and says why. */
@Composable
private fun StatusRow(status: Status, view: SideView, modifier: Modifier = Modifier, onPick: (Status) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    fun word(s: Status) = if (s == Status.NONE) "None" else s.label
    SelectRow("Status", word(status), { open = true }, modifier, leading = if (status == Status.NONE) null else ({ StatusIcon(status) }))
    if (!open) return
    val reasons = Status.entries.associateWith { StatusRules.blockReason(it, view.species.types, view.ability.id) }
    OptionsDialog(
        "Status",
        Status.entries.map { s ->
            FilterOption(word(s), s == status, { onPick(s); open = false }, leading = if (s == Status.NONE) null else ({ StatusIcon(s) }), spoken = reasons[s]?.let { "${word(s)}, $it" }, enabled = reasons[s] == null)
        },
        single = true, onDismiss = { open = false },
        below = {
            Column { reasons.values.filterNotNull().distinct().forEach { Text(it, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        },
    )
}

/** Current HP, 1–100%: Multiscale needs 100, Blaze and friends 33 or less, Eruption scales with it. */
@Composable
private fun HpSlider(percent: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("HP", Modifier.widthIn(min = 28.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PixelSlider(percent, { onChange(it.coerceAtLeast(1)) }, 100, "Current HP", "$percent%", Modifier.weight(1f))
        NumberBox(percent, 100, { onChange(it.coerceAtLeast(1)) }, "Current HP, $percent percent. Type a number", suffix = "%")
    }
}
