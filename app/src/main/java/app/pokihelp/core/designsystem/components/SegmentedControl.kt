package app.pokihelp.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Block
import app.pokihelp.core.designsystem.LabelSp
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.disabledLook
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.labelsFitPixel
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.scaledBy
import app.pokihelp.core.designsystem.selectFeedback
import app.pokihelp.core.designsystem.selection
import kotlin.math.roundToInt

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

/** How long the chosen block takes to its new place. */
private const val SEGMENT_SLIDE_MS = 200

/** Label sizes the segments step down through (sp at font 1.0) before they stack. */
private val SEGMENT_LABEL_STEPS = listOf(13, 12, 11)
/** The row (and each segment's target) is 48dp; the visible track is [LocalDenseTokens] segmentTrack (Pro 36dp). */
private val TARGET = 48.dp

/** One option in a control of several rows; the touch area reaches 48dp past its edge. */
private val ROW_SEGMENT = 40.dp

/** Index of the first label size (biggest first) whose labels fit side by side, or -1 when even the smallest does not. */
internal fun segmentStyleIndex(availablePx: Float, widthsPerStyle: List<List<Float>>, extraPerSegmentPx: Float, trackPaddingPx: Float): Int =
    widthsPerStyle.indexOfFirst { segmentsFitSideBySide(availablePx, it, extraPerSegmentPx, trackPaddingPx) }

/**
 * Segmented control: a 48dp (Pro 36dp) c4 track (1dp outline, raisedFill, 3dp inner padding, no slab) in a 48dp-tall row, so each
 * segment is a full 48dp target. The selected block is a flat c2 block in the selection ink with cream words and
 * a corner notch ([SelectedNotch]), so selection is never colour alone; it slides to a new choice in 200 ms (at once under reduced
 * motion). At most four options.
 * Disabled is the quiet tile, never faded. Labels (the tag, the body face since A2) step 13 -> 12 -> 11sp
 * to stay side by side; [rows] over 1 puts the options in that many equal rows of 40dp in one track (the six stats). Only when even 11sp cannot fit do the segments stack in rows (no orphan), so a label is never cut.
 */
@Composable
fun SegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    selectedContainerColor: Color = MaterialTheme.selection.fill,
    selectedContentColor: Color = MaterialTheme.selection.content,
    contentDescriptions: List<String>? = null,
    /** False keeps segments side by side at any width (labels may ellipsize; the full label stays in each segment's semantics). For fixed-height bars. */
    allowStack: Boolean = true,
    enabled: Boolean = true,
    rows: Int = 1,
    /** Holding a segment, for a choice behind it; [holdLabel] is what TalkBack calls it. */
    onHold: ((Int) -> Unit)? = null,
    holdLabel: String? = null,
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
            shape = PixelShapes.c4, fill = quiet?.fill ?: MaterialTheme.pokiColors.raisedFill, borderColor = quiet?.border ?: c.outline, )
        @Composable
        fun Block(m: Modifier) = Box(m.pixelSurface(shape = PixelShapes.c2, fill = quiet?.fill ?: selectedContainerColor, borderColor = quiet?.border ?: selectedContainerColor)) {
            SelectedNotch(quiet?.content ?: selectedContentColor)
        }

        @Composable
        fun Segment(i: Int, label: String, m: Modifier, blockInset: androidx.compose.ui.unit.Dp?) {
            val on = i == selected
            val pick = { selectFeedback(on)?.let(fire); onSelect(i) }
            val tap = if (onHold == null) Modifier.selectable(on, enabled = enabled, role = Role.RadioButton, onClick = pick)
            else Modifier.combinedClickable(enabled = enabled, role = Role.RadioButton, onLongClickLabel = holdLabel, onLongClick = { onHold(i) }, onClick = pick).semantics { this.selected = on }
            Box(m.then(tap), contentAlignment = Alignment.Center) {
                if (on && blockInset != null) Block(Modifier.matchParentSize().padding(vertical = blockInset))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val fg = quiet?.content ?: if (on) selectedContentColor else c.onSurfaceVariant
                    // The segment's own description wins when given, so the label text is hidden from TalkBack then.
                    PixelText(label, style = labelStyle.forLabel(label, groupPixel), color = fg, spokenText = contentDescriptions?.get(i) ?: label)
                }
            }
        }
        val bounded = constraints.hasBoundedWidth
        val fill = if (bounded) Modifier.fillMaxWidth() else Modifier
        if (rows > 1) Column(Modifier.fillMaxWidth().selectableGroup().then(trackChrome).padding(TRACK_BORDER + TRACK_PADDING)) {
            val perRow = (options.size + rows - 1) / rows
            options.indices.chunked(perRow).forEach { row ->
                Row(Modifier.fillMaxWidth()) { row.forEach { i -> Segment(i, options[i], Modifier.weight(1f).heightIn(min = ROW_SEGMENT), 0.dp) } }
            }
        } else if (sideBySide) {
            val visualInset = ((TARGET - LocalDenseTokens.current.segmentTrack) / 2).coerceAtLeast(0.dp)
            // A minimum, not fixed (Q22); the min is passed down so the segments still fill 48dp.
            Box(fill.heightIn(min = TARGET).selectableGroup(), propagateMinConstraints = true) {
                Box(Modifier.matchParentSize().padding(vertical = visualInset).then(trackChrome))
                // One block for the whole track, so it can slide from the old choice to the new one.
                val slides = bounded && selected in options.indices
                if (slides) {
                    val at by animateFloatAsState(selected.toFloat(), if (rememberReducedMotion()) snap() else tween(SEGMENT_SLIDE_MS), label = "segment")
                    Box(Modifier.matchParentSize().padding(horizontal = TRACK_BORDER + TRACK_PADDING, vertical = visualInset + TRACK_BORDER + TRACK_PADDING).layout { m, k ->
                        val w = k.maxWidth.toFloat() / options.size
                        val block = m.measure(Constraints.fixed(w.roundToInt(), k.maxHeight))
                        layout(k.maxWidth, k.maxHeight) { block.placeRelative((w * at).roundToInt(), 0) }
                    }) { Block(Modifier.fillMaxSize()) }
                }
                Row(fill.padding(horizontal = TRACK_BORDER + TRACK_PADDING)) {
                    // Each segment takes the 48dp minimum itself: a scrolling page has no height to fill, and any other would give all of its own.
                    options.forEachIndexed { i, label -> Segment(i, label, Modifier.weight(1f).heightIn(min = TARGET), if (slides) null else visualInset + TRACK_BORDER + TRACK_PADDING) }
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
