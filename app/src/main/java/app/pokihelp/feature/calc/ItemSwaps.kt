package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.designsystem.components.SelectedNotch
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider

/**
 * The design's `.pick` row: at least 48dp, c4. [framed] (Pro's table), selected: `surfaceContainerHigh` fill, on the start edge a
 * 6dp bar in the selection ink (UI audit A1: not gold; mirrored in RTL), an `outline` border and a 1dp `outline` line after the bar.
 * On the page (Calc's Item swaps, wave 3 item 9), selected is the app's one selection look: the ink fill (cream by night) with the
 * corner notch, its words in the selection's own ink ([LocalContentColor]). Unselected: no frame.
 * One choice of a group, so a radio button.
 */
@Composable
internal fun PickedRowFrame(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, framed: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    val edge = MaterialTheme.selection.fill
    val shape = PixelShapes.c4
    val bar = 6.dp
    val line = 1.dp
    val pick = MaterialTheme.selection
    val inked = selected && !framed
    Box(
        modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape)
            .then(if (inked) Modifier.background(pick.fill) else if (selected) Modifier.background(c.surfaceContainerHigh) else Modifier)
            .selectable(selected, role = Role.RadioButton, onClick = onClick),
    ) {
        if (selected && framed) Box(Modifier.matchParentSize().pixelBorder(color = c.outline, shape = shape))
        if (inked) SelectedNotch(pick.notch)
        CompositionLocalProvider(LocalContentColor provides if (inked) pick.content else LocalContentColor.current) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .then(
                    if (!selected || inked) Modifier else Modifier.drawBehind {
                        val w = bar.toPx()
                        val l = line.toPx()
                        val rtl = layoutDirection == LayoutDirection.Rtl
                        drawRect(edge, Offset(if (rtl) size.width - w else 0f, 0f), Size(w, size.height))
                        if (framed) drawRect(c.outline, Offset(if (rtl) size.width - w - l else w, 0f), Size(l, size.height))
                    },
                ),
            verticalAlignment = Alignment.CenterVertically, content = content,
        )
        }
    }
}

/** The caption under the "Item swaps" label: says whose item it is when the defender's panel is open; nothing on the attacker's. */
internal fun itemSwapsCaption(side: CalcSide, attacker: String, move: String): String? =
    if (side == CalcSide.DEFENDER) "For $attacker's $move" else null

/** The verdict moves under the range when the longest name, the range and the verdict can't share one [rowDp] line. */
internal fun swapRowStacked(rowDp: Float, nameDp: Float, rangeDp: Float, verdictDp: Float, gapDp: Float = 8f): Boolean =
    nameDp + gapDp + rangeDp + gapDp + verdictDp > rowDp

/**
 * The attacker's item swaps as a section on the page ([CalcSection]): the label, [caption] under it on one line, then a table of
 * name, damage range and verdict. Nothing for a Mega (it holds its stone).
 */
@Composable
internal fun ItemSwapTable(options: List<ItemOption>, selected: String?, caption: String?, onSelect: (String?) -> Unit, modifier: Modifier = Modifier) {
    if (options.isEmpty()) return
    val c = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    CalcSection({
        // The caption sits tight under the label (one face per row), on one line that shrinks, then ends in "…".
        Column {
            SectionLabel("Item swaps")
            caption?.let { FitText(it, MaterialTheme.pokiType.caption.copy(fontWeight = FontWeight.Normal), color = c.onSurfaceVariant) }
        }
    }, modifier) {
        Column {
            val nameStyle = MaterialTheme.pokiType.body
            val rangeStyle = MaterialTheme.pokiType.numberDense.copy(letterSpacing = (-0.02).em)
            val verdictStyle = MaterialTheme.pokiType.caption.copy(fontWeight = FontWeight.Normal)
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current
            // A least width that grows with the text size, so the verdicts line up.
            val verdictMin = 100 * fontScale
            // Measured, not left to the Row: an unweighted verdict took its full width and squeezed names to a letter a line.
            BoxWithConstraints {
                val stacked = swapRowStacked(
                    maxWidth.value - 16f - 8f,
                    options.maxOf { measurer.widthDp(it.name, nameStyle.copy(fontWeight = FontWeight.SemiBold), density) },
                    options.maxOf { measurer.widthDp(formatRange(it.minPercent, it.maxPercent), rangeStyle, density) },
                    maxOf(verdictMin, options.maxOf { measurer.widthDp(it.verdict, verdictStyle, density) }),
                )
                Column {
                    options.forEach { o ->
                        val on = o.id == selected
                        // On the selected row's ink fill the verdict takes the selection's ink, a little softer than the name.
                        val quiet = if (on) MaterialTheme.selection.content.copy(alpha = 0.8f) else c.onSurfaceVariant
                        PickedRowFrame(on, { onSelect(o.id) }, framed = false) {
                            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FitText(o.name, nameStyle, Modifier.weight(1f), fontWeight = if (on) FontWeight.SemiBold else null)
                                val range: @Composable () -> Unit = { Text(formatRange(o.minPercent, o.maxPercent), style = rangeStyle, softWrap = false) }
                                if (stacked) {
                                    Column(Modifier.padding(vertical = 4.dp), horizontalAlignment = Alignment.End) {
                                        range()
                                        Text(o.verdict, style = verdictStyle, color = quiet, textAlign = TextAlign.End)
                                    }
                                } else {
                                    range()
                                    Text(o.verdict, Modifier.widthIn(min = verdictMin.dp), style = verdictStyle, color = quiet, textAlign = TextAlign.End)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
