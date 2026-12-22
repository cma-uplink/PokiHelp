package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.LabelSp
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scaledBy
import androidx.compose.runtime.remember
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.selectFeedback

private val TRACK_BORDER = PixelLines.outline
private val TRACK_PADDING = 2.dp
private val CHECK_ICON = 16.dp // PixelIcon default size
private val CHECK_GAP = 4.dp // spacedBy gap between check and label
private val SEGMENT_SLACK = 8.dp // breathing room around a label inside its segment

/**
 * True when every segment (equal width) can show its whole label side by side.
 * [extraPerSegmentPx] is the check icon, gap and inner padding; [trackPaddingPx] the border and padding of the track.
 */
internal fun segmentsFitSideBySide(availablePx: Float, labelWidthsPx: List<Float>, extraPerSegmentPx: Float, trackPaddingPx: Float): Boolean {
    if (labelWidthsPx.isEmpty() || availablePx.isInfinite()) return true
    return (labelWidthsPx.max() + extraPerSegmentPx) * labelWidthsPx.size + trackPaddingPx <= availablePx
}

/** Columns per row for the segments: all of them side by side, else 2 when there are more than 2 and two fit, else 1. */
internal fun segmentColumns(availablePx: Float, labelWidthsPx: List<Float>, extraPerSegmentPx: Float, trackPaddingPx: Float): Int {
    if (segmentsFitSideBySide(availablePx, labelWidthsPx, extraPerSegmentPx, trackPaddingPx)) return labelWidthsPx.size.coerceAtLeast(1)
    if (labelWidthsPx.size > 2 && (labelWidthsPx.max() + extraPerSegmentPx) * 2 + trackPaddingPx <= availablePx) return 2
    return 1
}

/** Cells per row: full rows of [cols], then a shorter last row whose cells stretch to share the whole row (no orphan, no empty slot). */
internal fun segmentRowSizes(count: Int, cols: Int): List<Int> {
    val c = cols.coerceAtLeast(1)
    return List(count / c) { c } + listOfNotNull((count % c).takeIf { it > 0 })
}

/** Label sizes the segments step down through (sp at font 1.0) before they stack. */
private val SEGMENT_LABEL_STEPS = listOf(14, 13, 12)
/** Visible track height; the row (and each segment's target) is 48dp. */
private val TRACK_VISUAL = 36.dp
private val TARGET = 48.dp

/** Index of the first label size (biggest first) whose labels fit side by side, or -1 when even the smallest does not. */
internal fun segmentStyleIndex(availablePx: Float, widthsPerStyle: List<List<Float>>, extraPerSegmentPx: Float, trackPaddingPx: Float): Int =
    widthsPerStyle.indexOfFirst { segmentsFitSideBySide(availablePx, it, extraPerSegmentPx, trackPaddingPx) }

/**
 * Compact segmented control: a 40dp flat track (1dp border, no slab) in a 48dp-tall row, so each segment is a full 48dp
 * target. The selected block has a 1dp ink outline and [showCheck] adds a check icon, so selection is never colour alone. Labels step 14 -> 13 -> 12sp
 * to stay side by side; only when even 12sp cannot fit do the segments stack in rows (no orphan), so a label is never cut.
 */
@Composable
fun SegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    selectedContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    selectedContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    showCheck: Boolean = true,
    contentDescriptions: List<String>? = null,
    /** False keeps segments side by side at any width (labels may ellipsize; the full label stays in each segment's semantics). For fixed-height bars. */
    allowStack: Boolean = true,
) {
    val c = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val base = MaterialTheme.pokiType.label
    val styles = remember(base) { SEGMENT_LABEL_STEPS.map { base.scaledBy(it / LabelSp) } }
    val fire = rememberFeedback()
    val density = LocalDensity.current
    // Per style, each label as drawn; only the selected segment shows the check, so only its label is widened by it.
    val widthsPerStyle = remember(options, selected, showCheck, styles, measurer, density) {
        val checkPx = with(density) { (CHECK_ICON + CHECK_GAP).toPx() }
        styles.map { st -> options.mapIndexed { i, o -> measurer.measure(o, st.forLabel(o), maxLines = 1).size.width + if (showCheck && i == selected) checkPx else 0f } }
    }
    BoxWithConstraints(modifier) {
        val extra = with(density) { SEGMENT_SLACK.toPx() }
        val track = with(density) { ((TRACK_BORDER + TRACK_PADDING) * 2).toPx() }
        val avail = if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else Float.POSITIVE_INFINITY
        val fitIndex = segmentStyleIndex(avail, widthsPerStyle, extra, track).let { if (it < 0 && !allowStack) styles.lastIndex else it }
        val sideBySide = fitIndex >= 0
        val labelStyle = styles[if (sideBySide) fitIndex else 0]
        val trackChrome = Modifier.pixelSurface(
            shape = PixelShapes.c4, fill = c.surfaceContainerHighest, borderColor = c.outline, shadowColor = Color.Transparent,
            shadowOffset = 0.dp, bevel = false, bevelHi = Color.Transparent, bevelLo = Color.Transparent,
        )
        @Composable
        fun Segment(i: Int, label: String, m: Modifier, inset: androidx.compose.ui.unit.Dp) {
            val on = i == selected
            Box(m.selectable(on, role = Role.RadioButton, onClick = { selectFeedback(on)?.let(fire); onSelect(i) }), contentAlignment = Alignment.Center) {
                if (on) Box(Modifier.matchParentSize().padding(vertical = inset).background(selectedContainerColor, PixelShapes.c2).pixelBorder(color = c.outline, shape = PixelShapes.c2))
                Row(horizontalArrangement = Arrangement.spacedBy(CHECK_GAP), verticalAlignment = Alignment.CenterVertically) {
                    val fg = if (on) selectedContentColor else c.onSurfaceVariant
                    if (on && showCheck) PixelIcon(PixelIcons.check, null, tint = fg)
                    // The segment's own description wins when given, so the label text is hidden from TalkBack then.
                    PixelText(label, style = labelStyle.forLabel(label), color = fg, spokenText = contentDescriptions?.get(i) ?: label)
                }
            }
        }
        val fill = if (constraints.hasBoundedWidth) Modifier.fillMaxWidth() else Modifier
        if (sideBySide) {
            val visualInset = (TARGET - TRACK_VISUAL) / 2
            Box(fill.height(TARGET).selectableGroup()) {
                Box(Modifier.matchParentSize().padding(vertical = visualInset).then(trackChrome))
                Row(fill.fillMaxHeight().padding(horizontal = TRACK_BORDER + TRACK_PADDING)) {
                    options.forEachIndexed { i, label -> Segment(i, label, Modifier.weight(1f).fillMaxHeight(), visualInset + TRACK_BORDER + TRACK_PADDING) }
                }
            }
        } else {
            val cols = segmentColumns(avail, widthsPerStyle[0], extra, track)
            Column(Modifier.fillMaxWidth().selectableGroup().then(trackChrome).padding(TRACK_BORDER + TRACK_PADDING)) {
                var next = 0
                segmentRowSizes(options.size, cols).forEach { n ->
                    val row = (next until next + n).toList().also { next += n }
                    Row(Modifier.fillMaxWidth().heightIn(min = TARGET)) {
                        row.forEach { i -> Segment(i, options[i], Modifier.weight(1f).heightIn(min = TARGET), 2.dp) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SegmentedSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    SegmentedControl(listOf("Base", "Mega", "Mega Z"), 0, {}, Modifier.fillMaxWidth(), showCheck = false)
    SegmentedControl(listOf("Base", "Mega", "Mega Z"), 1, {}, Modifier.fillMaxWidth())
    SegmentedControl(listOf("2v2", "1v1"), 0, {}, Modifier.width(120.dp), showCheck = false, contentDescriptions = listOf("Doubles", "Singles"))
}

@Preview(showBackground = true) @Composable private fun SegLight() = PokiHelpTheme(darkTheme = false) { Surface { SegmentedSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SegDark() = PokiHelpTheme(darkTheme = true) { Surface { SegmentedSamples() } }
