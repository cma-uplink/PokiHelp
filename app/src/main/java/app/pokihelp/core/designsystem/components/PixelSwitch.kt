package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.PixelLines
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.pokihelp.core.designsystem.disabledLook
import app.pokihelp.core.designsystem.pokiColors
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlin.math.round
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.toggleFeedback
import app.pokihelp.core.designsystem.bestContrast
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance

/** A [w]-thick outline of the rect at [topLeft] with [size], drawn as four bars (nothing inside). */
private fun DrawScope.frame(color: Color, topLeft: Offset, size: Size, w: Float) {
    drawRect(color, topLeft, Size(size.width, w))
    drawRect(color, Offset(topLeft.x, topLeft.y + size.height - w), Size(size.width, w))
    drawRect(color, Offset(topLeft.x, topLeft.y + w), Size(w, size.height - 2 * w))
    drawRect(color, Offset(topLeft.x + size.width - w, topLeft.y + w), Size(w, size.height - 2 * w))
}

/** Knob's left edge in px: [insetPx] from the start when off, [insetPx] from the end when on; start and end swap in RTL. */
internal fun switchKnobX(checked: Boolean, trackPx: Float, knobPx: Float, insetPx: Float, rtl: Boolean = false): Float {
    val x = if (checked) trackPx - insetPx - knobPx else insetPx
    return if (rtl) trackPx - knobPx - x else x
}

/** The colours of a [PixelSwitch]: [trackFill] null is a hollow track; [knobFill] null a hollow knob. */
internal data class SwitchLook(val trackFill: Color?, val trackEdge: Color, val knobFill: Color?, val knobEdge: Color, val check: Color?)

/**
 * UI audit A7: off = a hollow track with a 2dp outline and a hollow knob on the start side (nothing filled, so off never looks
 * "on"); on = the teal (value) track and a solid knob on the end side with a pixel check. The knob is the cream or the page
 * colour, whichever stands out more on the teal (cream by day, the navy page by night), and the check is the teal on it.
 */
internal fun switchLook(checked: Boolean, outline: Color, value: Color, cream: Color, page: Color): SwitchLook =
    if (!checked) SwitchLook(null, outline, null, outline, null)
    else bestContrast(value, cream, page).let { knob -> SwitchLook(value, outline, knob, outline, value) }

/** The pixel check on the on knob, in rows of whole steps: a short stroke down, then the long one up. */
internal val SWITCH_CHECK = listOf("....#", "...#.", "#.#..", ".#...")

/**
 * Square pixel switch (spec §4): a 44x26dp track and a blocky 18dp knob that moves in 2 steps (instantly under reduced
 * motion). Off and on per [switchLook] (UI audit A7: hollow when off, teal with a checked knob when on; both edges at least 3:1).
 * No On/Off text: the state is `stateDescription`. No slab.
 * Disabled is the quiet tile, never faded. [onCheckedChange]
 * null = display only: the row owns the toggle, as with M3's `Switch(onCheckedChange = null)`, and the state is not read twice.
 */
@Composable
fun PixelSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    val quiet = if (enabled) null else disabledLook(c)
    val reduced = rememberReducedMotion()
    val fire = rememberFeedback()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl // a Canvas never mirrors by itself
    val t by animateFloatAsState(
        if (checked) 1f else 0f,
        if (reduced) snap() else tween(PokiMotion.releaseMs, easing = PokiMotion.stepEasing(2)), label = "switchKnob",
    )
    val toggle = if (onCheckedChange != null) {
        Modifier.minimumInteractiveComponentSize().semantics { stateDescription = if (checked) "On" else "Off" }
            .toggleable(checked, enabled = enabled, role = Role.Switch) { fire(toggleFeedback(it)); onCheckedChange(it) }
    } else Modifier
    Row(
        modifier.then(toggle),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        val look = switchLook(checked, c.outline, ext.value, ext.cardFill.takeIf { it.luminance() > 0.5f } ?: c.onSurface, c.background)
        Canvas(Modifier.size(44.dp, 26.dp)) {
            val b = round(PixelLines.outline.toPx()).coerceAtLeast(1f)
            val inset = b + round(3.dp.toPx())
            val knob = size.height - 2 * inset
            val off = switchKnobX(false, size.width, knob, inset, rtl)
            val on = switchKnobX(true, size.width, knob, inset, rtl)
            val knobAt = Offset(round(off + (on - off) * t), inset)
            if (quiet != null) {
                // Disabled: the quiet tile, filled, as before.
                drawRect(quiet.border)
                drawRect(quiet.fill, Offset(b, b), Size(size.width - 2 * b, size.height - 2 * b))
                drawRect(quiet.content, knobAt, Size(knob, knob))
                return@Canvas
            }
            val track = look.trackFill
            if (track != null) {
                drawRect(look.trackEdge)
                drawRect(track, Offset(b, b), Size(size.width - 2 * b, size.height - 2 * b))
            } else frame(look.trackEdge, Offset.Zero, size, 2 * b) // hollow: a 2dp outline, nothing inside
            val knobFill = look.knobFill
            if (knobFill != null) {
                drawRect(look.knobEdge, knobAt, Size(knob, knob))
                drawRect(knobFill, knobAt + Offset(b, b), Size(knob - 2 * b, knob - 2 * b))
                look.check?.let { ink ->
                    val step = round(2.dp.toPx()).coerceAtLeast(1f)
                    val w = SWITCH_CHECK[0].length * step; val h = SWITCH_CHECK.size * step
                    val x0 = knobAt.x + round((knob - w) / 2); val y0 = knobAt.y + round((knob - h) / 2)
                    SWITCH_CHECK.forEachIndexed { row, cells -> cells.forEachIndexed { col, ch ->
                        val x = if (rtl) x0 + w - (col + 1) * step else x0 + col * step
                        if (ch == '#') drawRect(ink, Offset(x, y0 + row * step), Size(step, step))
                    } }
                }
            } else frame(look.knobEdge, knobAt, Size(knob, knob), 2 * b) // hollow knob
        }
    }
}
