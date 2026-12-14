package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.PixelLines
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlin.math.round
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.toggleFeedback

/** Knob's left edge in px: [insetPx] from the start when off, [insetPx] from the end when on; start and end swap in RTL. */
internal fun switchKnobX(checked: Boolean, trackPx: Float, knobPx: Float, insetPx: Float, rtl: Boolean = false): Float {
    val x = if (checked) trackPx - insetPx - knobPx else insetPx
    return if (rtl) trackPx - knobPx - x else x
}

/**
 * Square pixel switch (spec §4): ON / OFF word, then a 40x24dp track with a 1dp outline and a blocky 16dp knob that moves
 * in 2 steps (instantly under reduced motion). [onCheckedChange] null = display only: the row owns the toggle, as with
 * M3's `Switch(onCheckedChange = null)`, and the word is hidden from TalkBack so the state is not read twice.
 */
@Composable
fun PixelSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = MaterialTheme.colorScheme
    val reduced = rememberReducedMotion()
    val fire = rememberFeedback()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl // a Canvas never mirrors by itself
    val t by animateFloatAsState(
        if (checked) 1f else 0f,
        if (reduced) snap() else tween(PokiMotion.releaseMs, easing = PokiMotion.stepEasing(2)), label = "switchKnob",
    )
    val toggle = if (onCheckedChange != null) {
        Modifier.minimumInteractiveComponentSize().toggleable(checked, enabled = enabled, role = Role.Switch) { fire(toggleFeedback(it)); onCheckedChange(it) }
    } else Modifier
    Row(
        modifier.then(toggle).alpha(if (enabled) 1f else 0.45f),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // Both words are laid out and one is shown, so the track never shifts.
        Box(Modifier.clearAndSetSemantics {}) {
            PixelText("Off", Modifier.alpha(if (checked) 0f else 1f), color = c.onSurfaceVariant)
            PixelText("On", Modifier.alpha(if (checked) 1f else 0f))
        }
        Canvas(Modifier.size(40.dp, 24.dp)) {
            val b = round(PixelLines.outline.toPx()).coerceAtLeast(1f)
            val inset = b + round(3.dp.toPx())
            val knob = size.height - 2 * inset
            drawRect(c.outline)
            drawRect(if (checked) c.primaryContainer else c.surfaceContainerHighest, Offset(b, b), Size(size.width - 2 * b, size.height - 2 * b))
            val off = switchKnobX(false, size.width, knob, inset, rtl)
            val on = switchKnobX(true, size.width, knob, inset, rtl)
            drawRect(
                if (checked) c.onPrimaryContainer else c.onSurfaceVariant,
                Offset(round(off + (on - off) * t), inset), Size(knob, knob),
            )
        }
    }
}
