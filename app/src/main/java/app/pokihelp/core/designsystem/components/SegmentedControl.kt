package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.pokiType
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
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.depthForShadow
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.slabRampFor
import app.pokihelp.core.designsystem.pokiColors

private val TRACK_BORDER = 2.dp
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

/**
 * At least 52dp track (2dp border + 2dp padding) so each segment is a full 48dp tall target. [showCheck] adds a check icon to the selected segment (icon + word, not color alone).
 * When the labels cannot fit side by side (narrow width or large text) the segments stack vertically, so a label is never cut.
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
    val ext = MaterialTheme.pokiColors
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.pokiType.pixel16
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        // Only the selected segment shows the check, so only its label is widened by it.
        val checkPx = with(density) { (CHECK_ICON + CHECK_GAP).toPx() }
        val widths = options.mapIndexed { i, o -> measurer.measure(o.uppercase(), labelStyle, maxLines = 1).size.width + if (showCheck && i == selected) checkPx else 0f }
        val extra = with(density) { SEGMENT_SLACK.toPx() }
        val track = with(density) { ((TRACK_BORDER + TRACK_PADDING) * 2).toPx() }
        val cols = if (!allowStack) options.size else segmentColumns(if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else Float.POSITIVE_INFINITY, widths, extra, track)
        val sideBySide = cols >= options.size
        val chrome = Modifier.selectableGroup().pixelSurface(
            shape = PixelShapes.c4, fill = c.surfaceContainerHighest, borderColor = c.outline, shadowColor = ext.shadow,
            shadowOffset = 2.dp, bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
            depth = depthForShadow(2.dp), ramp = slabRampFor(c.surfaceContainerHighest),
        ).padding(TRACK_PADDING)
        @Composable
        fun Segment(i: Int, label: String, m: Modifier) {
            val on = i == selected
            Box(
                m.then(if (on) Modifier.background(selectedContainerColor, PixelShapes.c2) else Modifier)
                    .selectable(on, role = Role.RadioButton, onClick = { onSelect(i) }),
                contentAlignment = Alignment.Center,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(CHECK_GAP), verticalAlignment = Alignment.CenterVertically) {
                    val fg = if (on) selectedContentColor else c.onSurfaceVariant
                    if (on && showCheck) PixelIcon(PixelIcons.check, null, tint = fg)
                    // The segment's own description wins when given, so the label text is hidden from TalkBack then.
                    PixelText(label, color = fg, spokenText = contentDescriptions?.get(i) ?: label)
                }
            }
        }
        if (sideBySide) {
            Row(Modifier.then(if (constraints.hasBoundedWidth) Modifier.fillMaxWidth() else Modifier).heightIn(min = 52.dp).height(IntrinsicSize.Min).then(chrome)) {
                options.forEachIndexed { i, label -> Segment(i, label, Modifier.weight(1f).fillMaxHeight()) }
            }
        } else {
            Column(Modifier.fillMaxWidth().then(chrome)) {
                var next = 0
                segmentRowSizes(options.size, cols).forEach { n ->
                    val row = (next until next + n).toList().also { next += n }
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        row.forEach { i -> Segment(i, options[i], Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)) }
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
