package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.designsystem.pokiColors
import kotlin.math.round

/** The base stat that fills a bar (A9-13): the few above it (Blissey's 255 HP) are full too. */
const val FULL_BASE_STAT = 200

/** One stat as a bar in the value colour, [value] of [max]. */
@Composable
fun StatBar(value: Int, modifier: Modifier = Modifier, max: Int = FULL_BASE_STAT) {
    require(max > 0)
    val v = MaterialTheme.pokiColors.value
    val t = MaterialTheme.pokiColors.track
    val shown = rememberBarFill((value.toFloat() / max).coerceIn(0f, 1f)) // fills block by block (item 12)
    Canvas(modifier.fillMaxWidth().height(BarHeight)) { drawValueBar(shown(), v, t) }
}

/** The base stat that fills one side of a [TwoSidedBar]; the few above it are full too. */
const val FULL_SIDE_STAT = 150

/**
 * One half of a two-sided bar that compares a stat of two Pokémon: [value] grows from the middle, to the left with [toLeft]. The better side is in the
 * value colour, the other quiet, and there is no track behind.
 */
@Composable
fun TwoSidedBar(value: Int, better: Boolean, toLeft: Boolean, modifier: Modifier = Modifier, max: Int = FULL_SIDE_STAT) {
    val ink = if (better) MaterialTheme.pokiColors.value else MaterialTheme.colorScheme.outlineVariant
    val shown = rememberBarFill((value.toFloat() / max).coerceIn(0f, 1f))
    Canvas(modifier.fillMaxWidth().height(BarHeight)) {
        val w = round(size.width * shown())
        drawRect(ink, Offset(if (toLeft) size.width - w else 0f, 0f), Size(w, size.height))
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

/** The colour of a stretch of a stat bar: the stat in value, Stat Points green, a nature's gain amber, its loss a faint red. */
@Composable
internal fun statSegmentColor(kind: BarSegmentKind): Color {
    val p = MaterialTheme.pokiColors
    return when (kind) {
        BarSegmentKind.BASE -> p.value
        BarSegmentKind.SP -> p.success
        BarSegmentKind.NATURE_UP -> p.warning // the same amber as the raised number beside it
        BarSegmentKind.NATURE_DOWN -> MaterialTheme.colorScheme.error.copy(alpha = LOSS_ALPHA)
    }
}

/** A nature's loss is drawn faint: it is what the stat would have had, not part of it. */
internal const val LOSS_ALPHA = 0.45f

/**
 * A stat bar with its parts in flat colours ([statSegmentColor]). [baseColor], when given, paints the base part instead of value
 * (the Pokémon page's stat tiers, B9). [height] 4 dp under a number in the slot editor, 8 everywhere else.
 */
@Composable
fun StatBar(segments: List<BarSegment>, modifier: Modifier = Modifier, baseColor: Color = Color.Unspecified, height: Dp = BarHeight) {
    val track = MaterialTheme.pokiColors.track
    val colors = BarSegmentKind.entries.associateWith { if (it == BarSegmentKind.BASE && baseColor.isSpecified) baseColor else statSegmentColor(it) }
    // Item 12: the whole bar fills block by block to its end, and on a change stretches from the old end to the new one.
    val end = segments.maxOfOrNull { it.to } ?: 0f
    val shown = rememberBarFill(end)
    Canvas(modifier.fillMaxWidth().height(height)) {
        drawRect(track)
        val k = if (end > 0f) shown() / end else 0f
        if (k <= 0f) return@Canvas
        val w = size.width
        segments.forEach { s ->
            val x0 = minOf(w, round(w * s.from * k))
            val x1 = minOf(w, maxOf(round(w * s.to * k), x0 + 1f)) // a sliver still shows 1 px
            if (x1 > x0) drawRect(colors.getValue(s.kind), Offset(x0, 0f), Size(x1 - x0, size.height))
        }
    }
}
