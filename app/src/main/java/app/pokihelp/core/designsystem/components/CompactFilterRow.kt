package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.unit.LayoutDirection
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
 * One filter group on one line (owner rule, 2026-12-26): a short [label] in a fixed narrow column at the start ([labelWidth],
 * from [filterLabelWidth] so every row of a panel lines up; null for a row with no label), then the [chips] in a row that
 * scrolls sideways and never wraps, faintly faded at the end while more is off to that side. [single]: one choice (a selectable group).
 * TalkBack reads the label, then the row's chips.
 */
@Composable
fun CompactFilterRow(
    label: String?, modifier: Modifier = Modifier, labelWidth: Dp? = null, single: Boolean = false, chips: @Composable RowScope.() -> Unit,
) {
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(FILTER_ROW_TAG).semantics { isTraversalGroup = true }, verticalAlignment = Alignment.CenterVertically) {
        if (label != null) Text(
            label, (if (labelWidth != null) Modifier.width(labelWidth) else Modifier).padding(end = 8.dp).semantics { heading() },
            style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        FadingChipRow(Modifier.weight(1f).then(if (single) Modifier.selectableGroup() else Modifier), chips)
    }
}

/** [chips] in a sideways-scrolling row; the end fades (faintly, see [FADE_FLOOR]) while the row can still scroll that way. */
@Composable
fun FadingChipRow(modifier: Modifier = Modifier, chips: @Composable RowScope.() -> Unit) {
    val scroll = rememberScrollState()
    val fade = with(LocalDensity.current) { FADE.toPx() }
    Box(
        modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
            drawContent()
            if (scroll.canScrollForward) {
                val rtl = layoutDirection == LayoutDirection.Rtl
                val edge = if (rtl) 0f else size.width
                val start = if (rtl) fade else size.width - fade
                drawRect(
                    Brush.horizontalGradient(listOf(Color.Black, Color.Black.copy(alpha = FADE_FLOOR)), startX = start, endX = edge),
                    topLeft = Offset(if (rtl) 0f else start, 0f), size = androidx.compose.ui.geometry.Size(fade, size.height), blendMode = BlendMode.DstIn,
                )
            }
        },
    ) {
        Row(Modifier.horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(CHIP_GAP), verticalAlignment = Alignment.CenterVertically, content = chips)
    }
}

private val FADE = 24.dp

/**
 * How far the fade goes: words under it keep 70% of their ink, so they still pass the 4.5:1 text contrast in light and dark (a fade
 * to nothing failed the accessibility check on a chip that sat just inside the edge); the cut chip says the row goes on.
 */
private const val FADE_FLOOR = 0.7f
private val CHIP_GAP = 6.dp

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
    CompactFilterRow("Category", labelWidth = w, single = true) {
        SmallFilterChip("Physical", true, {}, role = Role.RadioButton); SmallFilterChip("Special", false, {}, role = Role.RadioButton)
        SmallFilterChip("Status", false, {}, role = Role.RadioButton)
    }
    CompactFilterRow("Type", labelWidth = w) {
        listOf("Normal", "Fire", "Water", "Grass", "Electric", "Ice").forEach { SmallFilterChip(it, it == "Fire", {}) }
    }
    CompactFilterRow("More", labelWidth = w) { SmallFilterChip("STAB", false, {}, leading = { PixelIcon(PixelIcons.bolt, null, size = 14.dp) }); SmallFilterChip("Priority", false, {}) }
}

@Preview(showBackground = true, widthDp = 360) @Composable private fun CompactLight() = PokiHelpTheme(darkTheme = false) { Surface { CompactFilterSamples() } }
@Preview(showBackground = true, widthDp = 360, backgroundColor = 0xFF121430) @Composable private fun CompactDark() = PokiHelpTheme(darkTheme = true) { Surface { CompactFilterSamples() } }
