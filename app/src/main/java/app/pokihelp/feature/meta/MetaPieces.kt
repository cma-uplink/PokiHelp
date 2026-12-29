package app.pokihelp.feature.meta

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyph
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.ChangeNumber
import app.pokihelp.core.designsystem.components.HelpQuestion
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.components.drawnSize
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToLong

/** The 48dp line that takes the source line's place when something is missing: a mark, the words and at most one small button. */
@Composable
internal fun MetaStatusLine(
    text: String, modifier: Modifier = Modifier, glyph: Glyph = Glyphs.watch, tone: StatusTone = StatusTone.WARN, style: TextStyle = MaterialTheme.pokiType.body,
    action: (@Composable () -> Unit)? = null,
) = Row(modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    PixelGlyph(glyph, tint = statusInk(tone))
    Text(text, Modifier.weight(1f), style = style)
    action?.invoke()
}

/** Where a Meta tab's numbers come from and how old they are, on one underlined line 24dp high in a 48dp target; a tap opens "About this data". */
@Composable
internal fun MetaSourceLine(text: String, onOpen: () -> Unit, modifier: Modifier = Modifier, spoken: String = text) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.fillMaxWidth().drawnHeight(24.dp).heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = ABOUT_DATA, onClick = onOpen)
            .semantics(mergeDescendants = true) { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        PixelGlyph(Glyphs.external, tint = soft)
        Text(text, style = MaterialTheme.pokiType.caption, color = soft, textDecoration = TextDecoration.Underline)
    }
}

/** A bar icon at the end of a row: its 48dp target reaches 12dp past the content's edge, so the glyph lines up with it. */
internal fun Modifier.pastEdge(): Modifier = padding(start = 12.dp).drawnSize(24.dp, 48.dp)

/** A Meta tab's "?", at the end of its first row. */
@Composable
internal fun MetaHelp(onOpen: () -> Unit) = HelpQuestion(ABOUT_DATA, onOpen, Modifier.pastEdge())

/** A mover's change without its unit: "+5.8" or "−2.3" share points, "3" places on the live ladder, "New"; and whether it rose (null: neither). */
internal fun changeOf(m: MoverRow): Pair<String, Boolean?> {
    if (m.kind == Mover.NEW) return "New" to null
    val up = m.kind == Mover.RISING
    val n = if (m.places) "${abs(m.delta).roundToLong()}" else (if (up) "+" else "−") + String.format(Locale.ROOT, "%.1f", abs(m.delta) * 100)
    return n to up
}

/** [changeOf] in the good or the problem colour with its triangle. Decorative: the row says it. */
@Composable
internal fun MoverChange(m: MoverRow, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.pokiType.caption) {
    val (text, up) = changeOf(m)
    ChangeNumber(text, up, modifier.clearAndSetSemantics {}, style)
}

/** The design's sparkline: a stepped teal line, 2dp, no baseline. Decorative: rows speak their trend. Draws nothing under two months. */
@Composable
internal fun TrendLine(trend: List<Double?>, modifier: Modifier = Modifier, width: Dp = 56.dp, height: Dp = 22.dp) {
    val color = MaterialTheme.pokiColors.value
    val points = trendPoints(trend) ?: return
    val max = points.max()
    val min = points.min()
    Canvas(modifier.size(width, height).clipToBounds()) { // the last step's 2dp stroke would overshoot the edge
        val line = round(2.dp.toPx())
        val step = size.width / points.size
        // Scaled between the lowest and highest month so small moves still show; a flat line sits in the middle.
        fun y(p: Double) = round(if (max == min) (size.height - line) / 2 else ((size.height - line) * (1 - (p - min) / (max - min))).toFloat())
        points.forEachIndexed { i, p ->
            val x = round(i * step)
            val yy = y(p)
            drawRect(color, Offset(x, yy), Size(round(step) + line, line))
            if (i > 0) { val py = y(points[i - 1]); drawRect(color, Offset(x, minOf(py, yy)), Size(line, abs(py - yy) + line)) }
        }
    }
}
