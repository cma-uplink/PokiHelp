package app.pokihelp.core.designsystem

import android.os.SystemClock
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One step of the press highlight: [alpha] of the content colour, held for [ms] before the next step (0 = the last step). */
data class PressStep(val alpha: Float, val ms: Long)

/** The pixel press (spec item 19): a flat, square tint of the content colour that switches on at once and steps off. */
object PixelPress {
    /** Full press: 14% of the content colour reads on cream and on the dark cards without touching text contrast (PixelPressTest). */
    const val PRESS_ALPHA = 0.14f

    /** Keyboard focus and mouse hover: half the press, so focus is visible but never looks like a held press. */
    const val FOCUS_ALPHA = 0.07f

    /** A quick tap in a scrolling list is pressed and released in one frame; the highlight still shows for this long. */
    const val MIN_HOLD_MS = 100L

    /** The one in-between step on the way off (two 8-bit frames' worth). */
    const val STEP_MS = 50L
}

/**
 * What the highlight does after a release that came [downMs] after the press: hold full until [PixelPress.MIN_HOLD_MS], then
 * one half step, then off. Reduced motion drops the half step (the hold stays: it is not movement, and without it a quick
 * tap shows nothing).
 */
fun pressReleaseSteps(downMs: Long, reduced: Boolean): List<PressStep> {
    val hold = (PixelPress.MIN_HOLD_MS - downMs).coerceAtLeast(0L)
    val full = PressStep(PixelPress.PRESS_ALPHA, hold)
    val off = PressStep(0f, 0L)
    return if (reduced) listOf(full, off) else listOf(full, PressStep(PixelPress.PRESS_ALPHA / 2, PixelPress.STEP_MS), off)
}

/**
 * The app-wide [androidx.compose.foundation.LocalIndication] (set in [PokiHelpTheme]): every plain `clickable`, `toggleable`
 * and `selectable` gets the pixel press instead of Material's round ripple. Components that pass their own indication
 * (null on the slab controls) keep it.
 */
object PixelIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PixelPressNode(interactionSource)
    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = -1
}

private class PixelPressNode(private val source: InteractionSource) :
    Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private var alpha = 0f
    private var pressedAt = 0L
    private var focused = false
    private var hovered = false
    private var steps: Job? = null

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collect { i ->
                when (i) {
                    is PressInteraction.Press -> { steps?.cancel(); pressedAt = SystemClock.uptimeMillis(); show(PixelPress.PRESS_ALPHA) }
                    is PressInteraction.Release, is PressInteraction.Cancel -> release()
                    is FocusInteraction.Focus -> { focused = true; invalidateDraw() }
                    is FocusInteraction.Unfocus -> { focused = false; invalidateDraw() }
                    is HoverInteraction.Enter -> { hovered = true; invalidateDraw() }
                    is HoverInteraction.Exit -> { hovered = false; invalidateDraw() }
                }
            }
        }
    }

    private fun release() {
        val reduced = currentValueOf(LocalReducedMotion) ?: false
        val plan = pressReleaseSteps(SystemClock.uptimeMillis() - pressedAt, reduced)
        steps = coroutineScope.launch { for (s in plan) { show(s.alpha); if (s.ms > 0) delay(s.ms) } }
    }

    private fun show(a: Float) {
        if (a != alpha) { alpha = a; invalidateDraw() }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val a = maxOf(alpha, if (focused || hovered) PixelPress.FOCUS_ALPHA else 0f)
        // Square and flat: the whole bounds, no rounding, no spreading circle.
        if (a > 0f) drawRect(currentValueOf(LocalContentColor).copy(alpha = a))
    }
}

/**
 * `clickable` for list rows and other plain tap targets: the theme's pixel press plus one [feedback] per click through
 * [LocalPokiFeedback] (what [rememberFeedback] returns), so the Haptics/Sounds settings apply. Pass `feedback = null` when the
 * click handler fires its own. No `composed`: a small node reads the feedback where the row sits, at click time.
 */
fun Modifier.pixelClickable(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    feedback: Feedback? = Feedback.Tap,
    onClick: () -> Unit,
): Modifier {
    val tap = TapFeedback(feedback)
    return this then TapFeedbackElement(tap) then Modifier.clickable(enabled = enabled, onClickLabel = onClickLabel, role = role) { tap.fire(); onClick() }
}

/** Joins one pixelClickable's click handler to its [TapFeedbackNode]; a new one per modifier call, like the handler itself. */
private class TapFeedback(val kind: Feedback?) {
    var node: TapFeedbackNode? = null
    fun fire() { kind?.let { k -> node?.send(k) } }
}

private class TapFeedbackElement(val tap: TapFeedback) : ModifierNodeElement<TapFeedbackNode>() {
    override fun create(): TapFeedbackNode = TapFeedbackNode().also { tap.node = it }
    override fun update(node: TapFeedbackNode) { tap.node = node }
    override fun equals(other: Any?): Boolean = other is TapFeedbackElement && other.tap === tap
    override fun hashCode(): Int = System.identityHashCode(tap)
    override fun InspectorInfo.inspectableProperties() {
        name = "pixelClickable"
        properties["feedback"] = tap.kind
    }
}

private class TapFeedbackNode : Modifier.Node(), CompositionLocalConsumerModifierNode {
    fun send(kind: Feedback) { if (isAttached) currentValueOf(LocalPokiFeedback)(kind) }
}
