package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.depthForShadow
import app.pokihelp.core.designsystem.disabledLook
import app.pokihelp.core.designsystem.slabRampFor
import app.pokihelp.core.designsystem.LabelSp
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.labelsFitPixel
import app.pokihelp.core.designsystem.pokiColors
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
private val TRACK_PADDING = 3.dp
private val SEGMENT_SLACK = 8.dp // breathing room around a label inside its segment

/**
 * True when every segment (equal width) can show its whole label side by side.
 * [extraPerSegmentPx] is the inner padding of a segment; [trackPaddingPx] the border and padding of the track.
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
private val SEGMENT_LABEL_STEPS = listOf(13, 12, 11)
/** The row (and each segment's target) is 48dp; the visible track is [LocalDenseTokens] segmentTrack (Pro 36dp). */
private val TARGET = 48.dp

/** Index of the first label size (biggest first) whose labels fit side by side, or -1 when even the smallest does not. */
internal fun segmentStyleIndex(availablePx: Float, widthsPerStyle: List<List<Float>>, extraPerSegmentPx: Float, trackPaddingPx: Float): Int =
    widthsPerStyle.indexOfFirst { segmentsFitSideBySide(availablePx, it, extraPerSegmentPx, trackPaddingPx) }

/**
 * Segmented control: a 48dp (Pro 36dp) c6 track (1dp outline, raisedFill, 3dp inner padding, no slab) in a 48dp-tall row, so each
 * segment is a full 48dp target. The selected block is a raised gold c4 slab with a 2dp ink edge, so selection is never colour alone.
 * Disabled is the quiet tile, never faded. Labels (the pixel tag) step 13 -> 12 -> 11sp
 * to stay side by side; only when even 11sp cannot fit do the segments stack in rows (no orphan), so a label is never cut.
 */
@Composable
fun SegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    selectedContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    selectedContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    contentDescriptions: List<String>? = null,
    /** False keeps segments side by side at any width (labels may ellipsize; the full label stays in each segment's semantics). For fixed-height bars. */
    allowStack: Boolean = true,
    enabled: Boolean = true,
) {
    val c = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val base = MaterialTheme.pokiType.tag
    val styles = remember(base) { SEGMENT_LABEL_STEPS.map { base.scaledBy(it / LabelSp) } }
    val fire = rememberFeedback()
    val density = LocalDensity.current
    // One face for every segment: the body face for all when one label needs it.
    val groupPixel = remember(options) { labelsFitPixel(options) }
    // Per style, each label as drawn.
    val widthsPerStyle = remember(options, styles, measurer) {
        styles.map { st -> options.map { o -> measurer.measure(o, st.forLabel(o, groupPixel), maxLines = 1).size.width.toFloat() } }
    }
    BoxWithConstraints(modifier) {
        val extra = with(density) { SEGMENT_SLACK.toPx() }
        val track = with(density) { ((TRACK_BORDER + TRACK_PADDING) * 2).toPx() }
        val avail = if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else Float.POSITIVE_INFINITY
        val fitIndex = segmentStyleIndex(avail, widthsPerStyle, extra, track).let { if (it < 0 && !allowStack) styles.lastIndex else it }
        val sideBySide = fitIndex >= 0
        val labelStyle = styles[if (sideBySide) fitIndex else 0]
        val quiet = if (enabled) null else disabledLook(c)
        val trackChrome = Modifier.pixelSurface(
            shape = PixelShapes.c6, fill = quiet?.fill ?: MaterialTheme.pokiColors.raisedFill, borderColor = quiet?.border ?: c.outline, )
        @Composable
        fun Segment(i: Int, label: String, m: Modifier, inset: androidx.compose.ui.unit.Dp) {
            val on = i == selected
            Box(m.selectable(on, enabled = enabled, role = Role.RadioButton, onClick = { selectFeedback(on)?.let(fire); onSelect(i) }), contentAlignment = Alignment.Center) {
                if (on) Box(
                    Modifier.matchParentSize().padding(vertical = inset).pixelSurface(
                        shape = PixelShapes.c4, fill = quiet?.fill ?: selectedContainerColor, borderColor = quiet?.border ?: c.outline,
                        enabled = enabled, depth = depthForShadow(2.dp), ramp = slabRampFor(selectedContainerColor),
                    ),
                ) { SelectedEdge(PixelShapes.c4) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val fg = quiet?.content ?: if (on) selectedContentColor else c.onSurfaceVariant
                    // The segment's own description wins when given, so the label text is hidden from TalkBack then.
                    PixelText(label, style = labelStyle.forLabel(label, groupPixel), color = fg, spokenText = contentDescriptions?.get(i) ?: label)
                }
            }
        }
        val fill = if (constraints.hasBoundedWidth) Modifier.fillMaxWidth() else Modifier
        if (sideBySide) {
            val visualInset = ((TARGET - LocalDenseTokens.current.segmentTrack) / 2).coerceAtLeast(0.dp)
            // A minimum, not fixed (Q22); the min is passed down so the segments still fill 48dp.
            Box(fill.heightIn(min = TARGET).selectableGroup(), propagateMinConstraints = true) {
                Box(Modifier.matchParentSize().padding(vertical = visualInset).then(trackChrome))
                Row(fill.fillMaxHeight().padding(horizontal = TRACK_BORDER + TRACK_PADDING)) {
                    // fillMaxHeight is a no-op in a scrolling page (unbounded height), so each segment also takes the 48dp minimum itself.
                    options.forEachIndexed { i, label -> Segment(i, label, Modifier.weight(1f).fillMaxHeight().heightIn(min = TARGET), visualInset + TRACK_BORDER + TRACK_PADDING) }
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
    SegmentedControl(listOf("Base", "Mega", "Mega Z"), 0, {}, Modifier.fillMaxWidth())
    SegmentedControl(listOf("Base", "Mega", "Mega Z"), 1, {}, Modifier.fillMaxWidth())
    SegmentedControl(listOf("2v2", "1v1"), 0, {}, Modifier.width(120.dp), contentDescriptions = listOf("Doubles", "Singles"))
}

@Preview(showBackground = true) @Composable private fun SegLight() = PokiHelpTheme(darkTheme = false) { Surface { SegmentedSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SegDark() = PokiHelpTheme(darkTheme = true) { Surface { SegmentedSamples() } }
