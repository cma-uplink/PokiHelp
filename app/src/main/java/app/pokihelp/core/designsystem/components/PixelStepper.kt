package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.disabledLook
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.rememberPixelPressed
import app.pokihelp.core.designsystem.slabRampFor
import kotlinx.coroutines.delay

/** One held step button: a single press is one step, a press held past [PokiMotion.repeatStartMs] steps on until it is let go or [atLimit]. */
internal class HeldSteps(private val step: () -> Unit) {
    private var held = false

    /** The press went down: repeats until cancelled. */
    suspend fun hold(atLimit: () -> Boolean) {
        held = false
        delay(PokiMotion.repeatStartMs)
        while (!atLimit()) { held = true; step(); delay(PokiMotion.repeatMs) }
    }

    /** The click at the end of the press: the one step, unless holding already stepped. */
    fun click() { if (held) held = false else step() }
}

/**
 * A − or + in a 48dp target: raised and 40dp ([width] wide), or the bare glyph beside a slider ([raised] false). [room] is what it takes in its row. At the limit it is disabled; held
 * down it repeats, one Step haptic each time.
 */
@Composable
fun StepButton(plus: Boolean, spoken: String, onStep: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, raised: Boolean = true, width: Dp = 40.dp, room: Dp = 48.dp) {
    val on by rememberUpdatedState(enabled)
    val step by rememberUpdatedState(onStep)
    val fire by rememberUpdatedState(rememberFeedback())
    val steps = remember { HeldSteps { fire(Feedback.Step); step() } }
    val press = remember { MutableInteractionSource() }
    val held by press.collectIsPressedAsState()
    if (held) LaunchedEffect(Unit) { steps.hold { !on } }
    val c = MaterialTheme.colorScheme
    val glyph = if (plus) Glyphs.plus else Glyphs.minus
    Box(
        modifier.size(room, 48.dp).clickable(press, indication = null, enabled = enabled, role = Role.Button) { steps.click() }
            .semantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        if (raised) {
            val quiet = if (enabled) null else disabledLook(c)
            val fill = quiet?.fill ?: MaterialTheme.pokiColors.raisedFill
            Box(
                Modifier.size(width, 40.dp).pixelSurface(
                    PixelShapes.c4, fill, quiet?.border ?: c.outline, pressed = rememberPixelPressed(press), enabled = enabled,
                    depth = SlabDepth.Raised, ramp = slabRampFor(fill),
                ),
                contentAlignment = Alignment.Center,
            ) { PixelGlyph(glyph, tint = quiet?.content ?: c.onSurface) }
        } else PixelGlyph(glyph, tint = c.onSurface.copy(alpha = if (enabled) 1f else DISABLED_ALPHA))
    }
}

/** [Row]: the sheet's stepper. [Wide]: a page row, 48dp buttons and an ink label (C1). [Tight]: two steppers share a line (C3). */
enum class StepperLook { Row, Wide, Tight }

/**
 * A stepper row (A9-08): [label], then −, the value and +. [onDelta] gets −1 or +1. The buttons stop at the ends of [range];
 * [signed] writes "+1". TalkBack reads the label with its value.
 */
@Composable
fun PixelStepper(
    label: String, value: Int, onDelta: (Int) -> Unit, modifier: Modifier = Modifier, range: IntRange = -6..6, signed: Boolean = true,
    lowerSpoken: String = "Lower $label", raiseSpoken: String = "Raise $label", look: StepperLook = StepperLook.Row,
) {
    val shown = if (signed && value > 0) "+$value" else if (value < 0) "\u2212${-value}" else "$value"
    val plain = look == StepperLook.Row
    val tight = look == StepperLook.Tight
    val button = if (look == StepperLook.Wide) 48.dp else 40.dp
    // Two to a line: the buttons keep the line's 40dp and their 48dp targets reach into the gaps beside them.
    val target = if (tight) Modifier.drawnSize(40.dp, 48.dp) else Modifier
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (look == StepperLook.Wide) 8.dp else 4.dp),
    ) {
        Text(
            label, Modifier.weight(1f).semantics(mergeDescendants = true) { stateDescription = shown },
            style = MaterialTheme.pokiType.body, color = if (plain) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        StepButton(false, lowerSpoken, { onDelta(-1) }, target, enabled = value > range.first, width = button)
        Text(shown, Modifier.widthIn(min = if (tight) 24.dp else 40.dp).clearAndSetSemantics {}, style = if (tight) MaterialTheme.pokiType.cardTitle else MaterialTheme.pokiType.title, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
        // The button's edge, not its target's, meets the end of the row.
        StepButton(true, raiseSpoken, { onDelta(1) }, target.offset(x = if (plain) 4.dp else 0.dp), enabled = value < range.last, width = button)
    }
}
