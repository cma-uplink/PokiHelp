package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector



import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
import app.pokihelp.core.designsystem.art.StatusIcon
import app.pokihelp.core.domain.StatusRules
import app.pokihelp.feature.teams.ItemSheet
import app.pokihelp.feature.teams.NatureSheet
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.toggleFeedback
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp

/** A 48 dp switch row. [oneLineTitle]: the title stays on one line, shrinking to the caption size, then "…" (else it wraps). */
@Composable
internal fun SwitchRow(
    title: String, subtitle: String?, checked: Boolean, icon: ImageVector? = null, oneLineTitle: Boolean = false, onChange: (Boolean) -> Unit,
) {
    val fire = rememberFeedback()
    Column(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch) { fire(toggleFeedback(it)); onChange(it) },
        verticalArrangement = Arrangement.Center,
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (icon != null) FieldIcon(icon)
            if (oneLineTitle) Text(
                title, Modifier.weight(1f), style = MaterialTheme.pokiType.body, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = MaterialTheme.pokiType.caption.fontSize, maxFontSize = MaterialTheme.pokiType.body.fontSize, stepSize = 0.5.sp),
            )
            else Text(title, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
            PixelSwitch(checked, null)
        }
        if (subtitle != null) Text(subtitle, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Shiny shows on the attacker card only: the defender is always someone else's Pokémon. */
internal fun shownShiny(side: CalcSide, s: Side): Boolean = side == CalcSide.ATTACKER && s.shiny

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
            style = MaterialTheme.pokiType.body,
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
internal fun NaturePicker(nature: Nature, fit: NatureFit, modifier: Modifier = Modifier, onPick: (Nature) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    CalcNatureField(nature, fit, { open = true }, modifier)
    if (open) NatureSheet(nature, { onPick(it); open = false }, { open = false })
}

/**
 * Item field that opens the shared item sheet: every item, the species' own Mega Stones at the top ([SideView.stones]; Charizard has
 * X and Y) and its top items under Popular. Picking a stone makes it the Mega; on a Mega, the stone is the pinned item, and any other
 * item or its × makes it the base form again (CalcViewModel.onItem).
 */
@Composable
internal fun ItemPicker(view: SideView, item: String?, items: List<Item>, modifier: Modifier = Modifier, paired: Boolean = false, onPick: (String?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val mega = view.species.isMega
    // A Mega's own types are its stone's colours.
    CalcItemField(item, view.itemName, if (mega) view.species.types else null, { open = true }, modifier, paired = paired)
    val all = remember(view.stones, items) { view.stones + items }
    if (open) ItemSheet(all, item, view.megaTypes, { onPick(it); open = false }, { open = false }, popular = view.popular)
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
            .pixelClickable(role = Role.Button, onClickLabel = if (open) "Collapse $what" else "Expand $what", onClick = onToggle)
            .semantics(mergeDescendants = true) { stateDescription = if (open) "Expanded" else "Collapsed" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // FlowRow: the trailing text drops under the title when there is no room, never breaking a word.
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.padding(end = Spacing.sm), style = MaterialTheme.pokiType.body)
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
        Text("Hits", style = MaterialTheme.pokiType.body)
        PixelFilterChip("2–5 odds", hits == null, { onPick(null) })
        (2..5).forEach { n -> PixelFilterChip("$n", hits == n, { onPick(n) }, Modifier.semantics { contentDescription = "$n hits" }) }
    }
}

/** Ability field that opens the calc's ability sheet: the species' own, the rest behind "Show all abilities". */
@Composable
internal fun AbilityPicker(view: SideView, all: List<Ability>, modifier: Modifier = Modifier, paired: Boolean = false, onPick: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    CalcAbilityField(view.ability, { open = true }, modifier, paired)
    if (open) CalcAbilitySheet(all, view.abilities, view.ability.id, { onPick(it); open = false }, { open = false })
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
            Text("Status", style = MaterialTheme.pokiType.body)
            Status.entries.forEach { s ->
                PixelFilterChip(
                    s.label, s == status, { actions.onStatus(which, s) },
                    Modifier.semantics { reasons[s]?.let { stateDescription = it } }, enabled = reasons[s] == null,
                    leading = { StatusIcon(s) }, // Healthy is a heart; the chip's own check marks the selected one
                )
            }
        }
        reasons.values.filterNotNull().distinct().forEach { r ->
            // Why a status chip is off: a muted line, no info glyph (wave 3, item 7: the status glyphs are ✓ / ! / ▲ only).
            Text(r, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HpSlider(side.hpPercent) { actions.onHp(which, it) }
        extra()
    }
}

/** Current HP, 1–100%: Multiscale needs 100, Blaze and friends 33 or less, Eruption scales with it. */
@Composable
private fun HpSlider(percent: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text("HP", Modifier.widthIn(min = 52.dp), style = MaterialTheme.pokiType.body)
        PixelSlider(percent, { onChange(it.coerceAtLeast(1)) }, 100, "Current HP", "$percent%", Modifier.weight(1f))
        Text("$percent%", Modifier.widthIn(min = 48.dp).clearAndSetSemantics {}, textAlign = TextAlign.End, style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.Medium)
    }
}
