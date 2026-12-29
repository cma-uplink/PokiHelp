package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.pokiType

/** A leading icon's size in a chip (type, field and category glyphs). */
val SmallChipIcon = 16.dp

/** Every [CompactFilterRow] carries this tag, so a test can measure that no row wraps. */
const val FILTER_ROW_TAG = "compactFilterRow"

/** The longest a row's label column gets; a longer label wraps to a second line inside the 48 dp row. */
private val MAX_LABEL_WIDTH = 96.dp

/**
 * One option of a [CompactFilterRow]: its [label], whether it is [selected], what a tap does ([onClick]), an optional [leading]
 * glyph, [spoken] words for TalkBack in place of the label, and [role] (null: the row's, a radio button in a one-choice row, else a
 * checkbox; [Role.Button] for a chip that opens a list of its own, which closes the options dialog first). [onHold]: what holding the
 * chip does, named [holdLabel] for TalkBack (a folder's menu); an option behind "+N" has it once it is chosen and moves to the line.
 */
@Immutable
class FilterOption(
    val label: String, val selected: Boolean, val onClick: () -> Unit, val leading: (@Composable () -> Unit)? = null,
    val spoken: String? = null, val enabled: Boolean = true, val role: Role? = null,
    val holdLabel: String = "Options", val onHold: (() -> Unit)? = null,
)

/**
 * One filter group on one line (owner rule, 2026-12-26: never sideways scrolling, never off-screen chips): a short [label] in a
 * fixed narrow column at the start ([labelWidth], from [filterLabelWidth] so every row of a panel lines up; null for a row with no
 * label), then as many of the [options] as fit on the line and, when some do not, a "+N ▾" chip that opens [OptionsDialog] with every
 * option of the row ([title], the label by default, heads it). Which show: see [filterRowFit] (picked ones first, then the rest in
 * order); a picked one from behind "+N" stands at the front. "+N ▾" is in the selection ink while a hidden option is picked. [single]: one choice (a
 * selectable group). [onClear]: the dialog's "Clear" for a several-choice row. TalkBack reads the label, then the row's chips, then
 * "N more Type options, opens list". [chipPad] is the chips' side padding, [chipGap] the room between them; [pickedFirst] puts what is picked at the front of the line.
 */
@Composable
fun CompactFilterRow(
    label: String?, options: List<FilterOption>, modifier: Modifier = Modifier, labelWidth: Dp? = null, single: Boolean = false,
    title: String? = label, onClear: (() -> Unit)? = null, chipPad: Dp = CHIP_PAD, pickedFirst: Boolean = false, chipGap: Dp = CHIP_GAP,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(FILTER_ROW_TAG).semantics { isTraversalGroup = true }, verticalAlignment = Alignment.CenterVertically) {
        if (label != null) Text(
            label, (if (labelWidth != null) Modifier.width(labelWidth) else Modifier).padding(end = 8.dp).semantics { heading() },
            style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        FittedChips(if (pickedFirst) options.sortedBy { !it.selected } else options, single, title, Modifier.weight(1f), chipPad, chipGap) { open = true }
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
private fun FittedChips(options: List<FilterOption>, single: Boolean, title: String?, modifier: Modifier, pad: Dp, between: Dp, onMore: () -> Unit) {
    val defaultRole = if (single) Role.RadioButton else Role.Checkbox
    @Composable
    fun Chip(o: FilterOption) = PixelFilterChip(o.label, o.selected, o.onClick, o.onHold?.let { Modifier.longPressAction(o.holdLabel, it) } ?: Modifier, enabled = o.enabled, leading = o.leading, role = o.role ?: defaultRole, spoken = o.spoken, maxLines = 1, pad = pad)
    SubcomposeLayout(modifier.then(if (single) Modifier.selectableGroup() else Modifier)) { constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val gap = between.roundToPx()
        val sizes = subcompose(Slot.Measure) {
            options.forEach { o -> Box(Modifier.clearAndSetSemantics {}) { Chip(o) } }
            Box(Modifier.clearAndSetSemantics {}) { MoreChip("+${options.size}", false, "", pad = pad) {} }
        }.map { it.measure(loose).width }
        val shown = filterRowFit(sizes.dropLast(1), options.map { it.selected }, gap, constraints.maxWidth, sizes.last())
        val hidden = options.indices.filter { it !in shown }
        val placeables = subcompose(Slot.Shown) {
            shown.forEach { Chip(options[it]) }
            if (hidden.isNotEmpty()) {
                val picked = hidden.count { options[it].selected }
                MoreChip("+${hidden.size}", false, moreOptionsSpoken(hidden.size, title, picked), picked = picked > 0, pad = pad, onClick = onMore)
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
 * each that fits, then the others in order, each that still fits (a wide one is skipped so a shorter later one can use the room: no
 * empty end of line). A selected one that would have been behind "+N" comes first on the line; the rest keep their order. May be empty:
 * then the row is its label and "+N ▾" alone.
 */
fun filterRowFit(widths: List<Int>, selected: List<Boolean>, gap: Int, available: Int, more: Int): List<Int> {
    if (widths.isEmpty()) return emptyList()
    if (widths.sum() + gap * (widths.size - 1) <= available) return widths.indices.toList()
    val room = available - more
    var used = 0
    val shown = sortedSetOf<Int>()
    // Where the line would end if nothing were picked: the picked ones past it move to the front.
    var plain = 0
    val inOrder = widths.indices.filter { i -> (plain + widths[i] + gap <= room).also { if (it) plain += widths[i] + gap } }
    for (i in widths.indices) if (selected[i] && used + widths[i] + gap <= room) { shown += i; used += widths[i] + gap }
    for (i in widths.indices) if (!selected[i] && used + widths[i] + gap <= room) { shown += i; used += widths[i] + gap }
    return shown.sortedBy { if (selected[it] && it !in inOrder) 0 else 1 }
}

/** Between two chips of one line. */
internal val CHIP_GAP = 8.dp

/** The width of the widest of [labels] in the row label's style, capped at 96 dp: pass it to each [CompactFilterRow] of a panel. */
@Composable
fun filterLabelWidth(labels: List<String>): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.pokiType.caption
    val widest = labels.maxOfOrNull { measurer.measure(it, style).size.width } ?: 0
    return with(LocalDensity.current) { (widest.toDp() + 8.dp + 1.dp).coerceAtMost(MAX_LABEL_WIDTH) }
}
