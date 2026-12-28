package app.pokihelp.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiExtendedColors
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.disabledLook
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.designsystem.snapPx
import app.pokihelp.core.designsystem.toggleFeedback
import kotlin.math.round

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

/** The colours of a [PixelSwitch]: a null [knobFill] is a hollow knob with a 2dp [knobEdge]. */
internal data class SwitchLook(val trackFill: Color, val trackEdge: Color, val knobFill: Color?, val knobEdge: Color, val check: Color?)

/**
 * Off = the raised fill with a hollow knob on the start side; on = the value (teal) track and a card-coloured knob on the end side
 * with a check in the same teal. Disabled is the quiet tile with a soft knob. The knob's side, its fill and the check all say the state.
 */
internal fun switchLook(checked: Boolean, enabled: Boolean, c: ColorScheme, x: PokiExtendedColors): SwitchLook = when {
    !enabled -> disabledLook(c).let { q -> SwitchLook(q.fill, q.border, if (checked) q.border else null, q.border, if (checked) q.content else null) }
    checked -> SwitchLook(x.value, c.outline, x.cardFill, x.cardFill, x.value)
    else -> SwitchLook(x.raisedFill, c.outline, null, c.outline, null)
}

/**
 * Square pixel switch (spec §4): a 44x26dp track and a blocky 18dp knob that moves in 2 steps (instantly under reduced
 * motion). Off, on and disabled per [switchLook].
 * No On/Off text: the state is `stateDescription`. No slab.
 * Disabled is the quiet tile, never faded. [onCheckedChange]
 * null = display only: the row owns the toggle, as with M3's `Switch(onCheckedChange = null)`, and the state is not read twice.
 */
@Composable
fun PixelSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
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
        val look = switchLook(checked, enabled, c, ext)
        Canvas(Modifier.size(44.dp, 26.dp)) {
            val b = PixelLines.outline.snapPx(density)
            val inset = b + round(3.dp.toPx())
            val knob = size.height - 2 * inset
            val off = switchKnobX(false, size.width, knob, inset, rtl)
            val on = switchKnobX(true, size.width, knob, inset, rtl)
            val knobAt = Offset(round(off + (on - off) * t), inset)
            drawRect(look.trackEdge)
            drawRect(look.trackFill, Offset(b, b), Size(size.width - 2 * b, size.height - 2 * b))
            if (look.knobFill == null) frame(look.knobEdge, knobAt, Size(knob, knob), 2 * b)
            else {
                drawRect(look.knobFill, knobAt, Size(knob, knob))
                look.check?.let { ink -> drawCheck(ink, knobAt, knob) }
            }
        }
    }
}

/** The flat check in the middle of a [side] box at [at], in whole pixels; the switch's knob. */
private fun DrawScope.drawCheck(ink: Color, at: Offset, side: Float) {
    val rows = Glyphs.check.rows
    val cell = PixelLines.outline.snapPx(density)
    val x0 = at.x + round((side - rows[0].length * cell) / 2); val y0 = at.y + round((side - rows.size * cell) / 2)
    rows.forEachIndexed { y, row -> row.forEachIndexed { x, ch -> if (ch == '#') drawRect(ink, Offset(x0 + x * cell, y0 + y * cell), Size(cell, cell)) } }
}

/**
 * A 24dp c2 tick box in a 48dp target: the raised fill when off, the selection ink with a check when on. [onCheckedChange] null =
 * display only: the row owns the toggle and says the state. [label] is what TalkBack calls a box that stands without a row.
 */
@Composable
fun PixelCheckbox(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true, label: String? = null) {
    val c = MaterialTheme.colorScheme
    val pick = MaterialTheme.selection
    val quiet = if (enabled) null else disabledLook(c)
    val fire = rememberFeedback()
    val toggle = if (onCheckedChange == null) Modifier else Modifier.minimumInteractiveComponentSize()
        .semantics { if (label != null) contentDescription = label }
        .toggleable(checked, enabled = enabled, role = Role.Checkbox) { fire(toggleFeedback(it)); onCheckedChange(it) }
    Box(modifier.then(toggle), contentAlignment = Alignment.Center) {
        val on = checked && enabled
        Box(
            Modifier.size(24.dp).pixelSurface(
                PixelShapes.c2, fill = if (on) pick.fill else quiet?.fill ?: MaterialTheme.pokiColors.raisedFill,
                borderColor = if (on) pick.fill else quiet?.border ?: c.outline,
            ),
            contentAlignment = Alignment.Center,
        ) { if (checked) PixelGlyph(Glyphs.check, tint = if (on) pick.content else c.onSurfaceVariant) }
    }
}
