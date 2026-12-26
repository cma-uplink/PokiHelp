package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scaledBy
import app.pokihelp.core.designsystem.selection

/** The small chip's visual height; the touch area is still 48 dp ([PixelSurface]'s minimum interactive size). */
val SmallChipHeight = 32.dp

/** A leading icon's size in a [SmallFilterChip] (type, field and category glyphs). */
val SmallChipIcon = 16.dp

/** Every [CompactFilterRow] carries this tag, so a test can measure that no row wraps. */
const val FILTER_ROW_TAG = "compactFilterRow"

/** The longest a row's label column gets; a longer label wraps to a second line inside the 48 dp row. */
private val MAX_LABEL_WIDTH = 96.dp

/**
 * Owner rule (2026-12-26, no wasted space): the small filter chip for option panels. 32 dp tall, a flat 1 px pixel outline with
 * no slab, the tag face a step smaller, one line, never wrapped. Selected = the selection ink with the corner notch; the
 * big shadowed [PixelFilterChip] stays for primary choices. 48 dp to touch. [spoken] replaces the label for TalkBack.
 */
@Composable
fun SmallFilterChip(
    label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null, role: Role = Role.Checkbox, spoken: String? = null,
) {
    val pick = MaterialTheme.selection
    PixelSurface(
        modifier.semantics { this.selected = selected; if (spoken != null) contentDescription = spoken }, shape = PixelShapes.c4,
        color = if (selected) pick.fill else MaterialTheme.pokiColors.raisedFill,
        contentColor = if (selected) pick.content else MaterialTheme.colorScheme.onSurface,
        shadow = 0.dp, onClick = onClick, enabled = enabled, role = role, tileHeight = SmallChipHeight,
        toggleState = if (role == Role.Checkbox) ToggleableState(selected) else null, feedback = Feedback.Select,
    ) {
        if (selected && enabled) SelectedNotch(pick.notch, inset = 2.dp)
        Row(Modifier.align(Alignment.Center).padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            leading?.invoke()
            Text(label, style = smallChipStyle(label), maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun smallChipStyle(label: String) = MaterialTheme.pokiType.tag.scaledBy(SMALL_CHIP_TEXT).forLabel(label, LocalLabelGroupPixel.current)

/** The small chip's words: the tag size, 12 of its 13 sp. */
private const val SMALL_CHIP_TEXT = 12f / 13f

/**
 * One option of a [CompactFilterRow]: its [label], whether it is [selected], what a tap does ([onClick]), an optional [leading]
 * glyph, [spoken] words for TalkBack in place of the label, and [role] (null: the row's, a radio button in a one-choice row, else a
 * checkbox; [Role.Button] for a chip that opens a list of its own, which closes the options dialog first).
 */
@Immutable
class FilterOption(
    val label: String, val selected: Boolean, val onClick: () -> Unit, val leading: (@Composable () -> Unit)? = null,
    val spoken: String? = null, val enabled: Boolean = true, val role: Role? = null,
)

/**
 * One filter group on one line (owner rule, 2026-12-26: never sideways scrolling, never off-screen chips): a short [label] in a
 * fixed narrow column at the start ([labelWidth], from [filterLabelWidth] so every row of a panel lines up; null for a row with no
 * label), then as many of the [options] as fit on the line and, when some do not, a "+N ▾" chip that opens [OptionsDialog] with every
 * option of the row ([title], the label by default, heads it). Which show: see [filterRowFit] (picked ones first, then the rest in
 * order); they keep their order on the line. "+N ▾" is in the selection ink while a hidden option is picked. [single]: one choice (a
 * selectable group). [onClear]: the dialog's "Clear" for a several-choice row. TalkBack reads the label, then the row's chips, then
 * "N more Type options, opens list".
 */
@Composable
fun CompactFilterRow(
    label: String?, options: List<FilterOption>, modifier: Modifier = Modifier, labelWidth: Dp? = null, single: Boolean = false,
    title: String? = label, onClear: (() -> Unit)? = null,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(FILTER_ROW_TAG).semantics { isTraversalGroup = true }, verticalAlignment = Alignment.CenterVertically) {
        if (label != null) Text(
            label, (if (labelWidth != null) Modifier.width(labelWidth) else Modifier).padding(end = 8.dp).semantics { heading() },
            style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        FittedChips(options, single, title, Modifier.weight(1f)) { open = true }
    }
    if (open) OptionsDialog(title ?: label ?: "Options", options, single, { open = false }, onClear)
}

/** The words "+N ▾" says to TalkBack: how many more, of what ([title]), how many of them are picked, and that it opens a list. */
internal fun moreOptionsSpoken(hidden: Int, title: String?, hiddenPicked: Int): String {
    val what = if (title != null) "$title options" else "options"
    val picked = if (hiddenPicked > 0) ", $hiddenPicked selected" else ""
    return "$hidden more $what$picked, opens list"
}

/**
 * The row's chips, measured here: the ones [filterRowFit] keeps, in their order, then "+N ▾" for the rest. The measuring copies
 * carry no semantics and are never placed, so TalkBack and tests see only the chips on the line.
 */
@Composable
private fun FittedChips(options: List<FilterOption>, single: Boolean, title: String?, modifier: Modifier, onMore: () -> Unit) {
    val defaultRole = if (single) Role.RadioButton else Role.Checkbox
    @Composable
    fun Chip(o: FilterOption) = SmallFilterChip(o.label, o.selected, o.onClick, enabled = o.enabled, leading = o.leading, role = o.role ?: defaultRole, spoken = o.spoken)
    SubcomposeLayout(modifier.then(if (single) Modifier.selectableGroup() else Modifier)) { constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val gap = CHIP_GAP.roundToPx()
        val sizes = subcompose(Slot.Measure) {
            options.forEach { o -> Box(Modifier.clearAndSetSemantics {}) { Chip(o) } }
            Box(Modifier.clearAndSetSemantics {}) { MoreFilterChip(options.size, false, "") {} }
        }.map { it.measure(loose).width }
        val shown = filterRowFit(sizes.dropLast(1), options.map { it.selected }, gap, constraints.maxWidth, sizes.last())
        val hidden = options.indices.filter { it !in shown }
        val placeables = subcompose(Slot.Shown) {
            shown.forEach { Chip(options[it]) }
            if (hidden.isNotEmpty()) {
                val picked = hidden.count { options[it].selected }
                MoreFilterChip(hidden.size, picked > 0, moreOptionsSpoken(hidden.size, title, picked), onMore)
            }
        }.map { it.measure(loose) }
        val h = placeables.maxOfOrNull { it.height } ?: 0
        layout(constraints.maxWidth, maxOf(h, constraints.minHeight)) {
            var x = 0
            placeables.forEach { p -> p.placeRelative(x, (h - p.height) / 2); x += p.width + gap }
        }
    }
}

private enum class Slot { Measure, Shown }

/**
 * Which of a row's chips show on one line of [available] px, as indices in their order. All fit: every one, and no "+N" chip.
 * Otherwise, with room kept for the "+N" chip ([more] px, the widest it gets) and a [gap] after each chip: the [selected] ones first,
 * each that fits, then the others in order until the first that does not fit (so the line never skips one and shows a later one).
 * May be empty: then the row is its label and "+N ▾" alone.
 */
fun filterRowFit(widths: List<Int>, selected: List<Boolean>, gap: Int, available: Int, more: Int): List<Int> {
    if (widths.isEmpty()) return emptyList()
    if (widths.sum() + gap * (widths.size - 1) <= available) return widths.indices.toList()
    val room = available - more
    var used = 0
    val shown = sortedSetOf<Int>()
    for (i in widths.indices) if (selected[i] && used + widths[i] + gap <= room) { shown += i; used += widths[i] + gap }
    for (i in widths.indices) {
        if (selected[i]) continue
        if (used + widths[i] + gap > room) break
        shown += i; used += widths[i] + gap
    }
    return shown.toList()
}

/** "+N ▾": a [SmallFilterChip]'s look, a button that opens the row's options; in the selection ink while a hidden option is picked. */
@Composable
private fun MoreFilterChip(hidden: Int, picked: Boolean, spoken: String, onClick: () -> Unit) {
    val pick = MaterialTheme.selection
    PixelSurface(
        Modifier.semantics { contentDescription = spoken }, shape = PixelShapes.c4,
        color = if (picked) pick.fill else MaterialTheme.pokiColors.raisedFill,
        contentColor = if (picked) pick.content else MaterialTheme.colorScheme.onSurface,
        shadow = 0.dp, onClick = onClick, role = Role.Button, tileHeight = SmallChipHeight,
    ) {
        if (picked) SelectedNotch(pick.notch, inset = 2.dp)
        Row(Modifier.align(Alignment.Center).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            val text = "+$hidden"
            Text(text, style = smallChipStyle(text), maxLines = 1, softWrap = false)
            PixelIcon(PixelIcons.chevronDown, null, size = 14.dp)
        }
    }
}

internal val CHIP_GAP = 6.dp

/** The width of the widest of [labels] in the row label's style, capped at 96 dp: pass it to each [CompactFilterRow] of a panel. */
@Composable
fun filterLabelWidth(labels: List<String>): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.pokiType.caption
    val widest = labels.maxOfOrNull { measurer.measure(it, style).size.width } ?: 0
    return with(LocalDensity.current) { (widest.toDp() + 8.dp + 1.dp).coerceAtMost(MAX_LABEL_WIDTH) }
}

@Composable
internal fun CompactFilterSamples() = Column(Modifier.padding(16.dp)) {
    val w = filterLabelWidth(listOf("Category", "Type", "More"))
    CompactFilterRow("Category", listOf("Physical", "Special", "Status").map { FilterOption(it, it == "Physical", {}) }, labelWidth = w, single = true)
    CompactFilterRow("Type", listOf("Normal", "Fire", "Water", "Grass", "Electric", "Ice", "Fighting", "Poison").map { FilterOption(it, it == "Ice", {}) }, labelWidth = w)
    CompactFilterRow("More", listOf(FilterOption("STAB", false, {}, leading = { PixelIcon(PixelIcons.bolt, null, size = 14.dp) }), FilterOption("Priority", false, {})), labelWidth = w)
}

@Preview(showBackground = true, widthDp = 360) @Composable private fun CompactLight() = PokiHelpTheme(darkTheme = false) { Surface { CompactFilterSamples() } }
@Preview(showBackground = true, widthDp = 360, backgroundColor = 0xFF121430) @Composable private fun CompactDark() = PokiHelpTheme(darkTheme = true) { Surface { CompactFilterSamples() } }
