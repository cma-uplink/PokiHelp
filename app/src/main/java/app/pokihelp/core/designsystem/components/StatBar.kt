package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pokiColors
import kotlin.math.round

/** Stat bar: 12dp, one teal fill for [base], the SP gain up to [value] in success. One colour for every stat: length carries the value. */
@Composable
fun StatBar(base: Int, value: Int, modifier: Modifier = Modifier, max: Int = 255) {
    require(max > 0)
    val c = MaterialTheme.colorScheme
    val gain = MaterialTheme.pokiColors.success
    val v = MaterialTheme.pokiColors.value
    val t = MaterialTheme.pokiColors.track
    // Item 12: the bar fills block by block to [value]; the base part keeps its share of whatever is shown.
    val end = value.toFloat() / max
    val shown = rememberBarFill(end)
    Canvas(modifier.fillMaxWidth().height(12.dp)) {
        val s = shown()
        val k = if (end > 0f) s / end else 0f
        drawValueBar(minOf(base, value).toFloat() / max * k, s, v, gain, t, c.outline)
    }
}

/** What a stretch of a stat bar means: the stat itself, Stat Points gained, a +10% nature's gain, or what a -10% nature takes away. */
enum class BarSegmentKind { BASE, SP, NATURE_UP, NATURE_DOWN }

/** One stretch of a stat bar, as fractions of the full bar (0..1). */
data class BarSegment(val kind: BarSegmentKind, val from: Float, val to: Float)

/**
 * The segments of a stat bar, left to right. [zero] is the stat at 0 SP and a neutral nature, [withSp] the stat with the SP and
 * a neutral nature, [now] the stat with the nature too (the level-50 formula, see statsAt50), all against a bar [max] wide.
 * A raised nature adds NATURE_UP past [withSp]; a lowered one ends the bar at [now] and shows the loss as NATURE_DOWN up to [withSp].
 * Empty stretches are left out.
 */
fun statBarSegments(zero: Int, withSp: Int, now: Int, max: Int = 255): List<BarSegment> {
    require(max > 0)
    fun f(v: Int) = (v.toFloat() / max).coerceIn(0f, 1f)
    val baseEnd = minOf(zero, now)
    val spEnd = minOf(withSp, now)
    val out = ArrayList<BarSegment>(4)
    fun add(kind: BarSegmentKind, from: Int, to: Int) { if (to > from) out += BarSegment(kind, f(from), f(to)) }
    add(BarSegmentKind.BASE, 0, baseEnd)
    add(BarSegmentKind.SP, baseEnd, spEnd)
    add(BarSegmentKind.NATURE_UP, spEnd, now)
    add(BarSegmentKind.NATURE_DOWN, now, withSp)
    return out
}

/**
 * Stat bar with its parts coloured: [base] teal, Stat Points green, a nature raise gold, a nature drop as a hatched red stretch.
 * [baseColor], when given, paints the base part instead of teal (the Pokémon page's stat tiers, B9).
 */
@Composable
fun StatBar(segments: List<BarSegment>, modifier: Modifier = Modifier, baseColor: Color = Color.Unspecified) {
    val c = MaterialTheme.colorScheme
    val p = MaterialTheme.pokiColors
    // Item 12: the whole bar fills block by block to its end, and on a change stretches from the old end to the new one.
    val end = segments.maxOfOrNull { it.to } ?: 0f
    val shown = rememberBarFill(end)
    Canvas(modifier.fillMaxWidth().height(12.dp)) {
        val k = if (end > 0f) shown() / end else 0f
        val b = PixelLines.outline.toPx().let { round(it).coerceAtLeast(1f) }
        drawRect(c.outline)
        val w = size.width - 2 * b; val h = size.height - 2 * b
        drawRect(p.track, Offset(b, b), Size(w, h))
        if (k > 0f) segments.forEach { s ->
            val x0 = b + minOf(w, round(w * s.from * k))
            // A stretch narrower than 1 px is drawn 1 px wide, so it can overdraw the next one by 1 px (only for a tiny SP).
            val x1 = b + minOf(w, maxOf(round(w * s.to * k), x0 - b + 1f))
            if (x1 <= x0) return@forEach
            val color = when (s.kind) {
                BarSegmentKind.BASE -> if (baseColor.isSpecified) baseColor else p.value
                BarSegmentKind.SP -> p.success
                BarSegmentKind.NATURE_UP -> p.accentStep
                BarSegmentKind.NATURE_DOWN -> c.error
            }
            if (s.kind == BarSegmentKind.NATURE_DOWN) drawHatched(color, x0, x1, b, h)
            else drawRect(color, Offset(x0, b), Size(x1 - x0, h))
            // Gold alone is faint on the light track: an edge makes the nature gain read.
            if (s.kind == BarSegmentKind.NATURE_UP) drawRect(c.outline, Offset(x0, b), Size(x1 - x0, h), style = Stroke(1.dp.toPx()))
        }
    }
}

/** Light red wash with diagonal stripes: reads as "missing", not as a gain. */
private fun DrawScope.drawHatched(color: Color, x0: Float, x1: Float, top: Float, h: Float) {
    drawRect(color.copy(alpha = 0.28f), Offset(x0, top), Size(x1 - x0, h))
    clipRect(x0, top, x1, top + h) {
        val step = 4.dp.toPx()
        var x = x0 - h
        while (x < x1) {
            drawLine(color, Offset(x, top + h), Offset(x + h, top), strokeWidth = 1.5f.dp.toPx().coerceAtLeast(1f))
            x += step
        }
    }
}

@Composable
internal fun StatBarSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    StatBar(150, 150)
    StatBar(150, 200)
    StatBar(150, 135)
    StatBar(statBarSegments(150, 182, 200))
    StatBar(statBarSegments(150, 150, 135))
}

@Preview(showBackground = true) @Composable private fun StatBarLight() = PokiHelpTheme(darkTheme = false) { Surface { StatBarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun StatBarDark() = PokiHelpTheme(darkTheme = true) { Surface { StatBarSamples() } }
