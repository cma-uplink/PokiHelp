package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.PixelLines
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.round
import kotlin.math.roundToInt
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.rememberFeedback

// The control stays 48dp tall for touch; the track is 8dp and the thumb 8x24 (A9-08).
private val THUMB_W = 8.dp
private val THUMB_H = 24.dp

/** Whole value 0..[max] under a touch at [x] on a [widthPx] control whose thumb is [thumbPx] wide; mirrored in RTL. */
internal fun sliderValueAt(x: Float, widthPx: Float, thumbPx: Float, max: Int, rtl: Boolean): Int {
    val f = ((x - thumbPx / 2f) / (widthPx - thumbPx).coerceAtLeast(1f)).coerceIn(0f, 1f)
    return spFromFraction(if (rtl) 1f - f else f, max)
}

/** The thumb's left edge in px for [value]. */
internal fun sliderThumbX(value: Int, max: Int, widthPx: Float, thumbPx: Float, rtl: Boolean): Float {
    val f = spFraction(value, max)
    return (widthPx - thumbPx) * (if (rtl) 1f - f else f)
}

/**
 * The slider's haptic tick: one Step per whole-value change, never per pixel. It keeps the last value it sent, so the pointer
 * events that land before the new value is drawn do not tick again for the same step. [sync] takes the value on screen.
 */
internal class SliderStepper(private val fire: (Feedback) -> Unit) {
    private var last: Int? = null

    fun sync(value: Int) { last = value }

    fun step(next: Int, onChange: (Int) -> Unit) {
        if (next == last) return
        last = next
        fire(Feedback.Step)
        onChange(next)
    }
}

/**
 * Value after a key press (spec §6.1): left/right arrows (and D-pad) -1/+1, mirrored in RTL so the thumb moves the way the
 * arrow points; Page Up/Down +4/-4; clamped to 0..[max]. Null for any other key.
 */
internal fun sliderKeyValue(key: Key, value: Int, max: Int, rtl: Boolean): Int? {
    val delta = when (key) {
        Key.DirectionRight -> if (rtl) -1 else 1
        Key.DirectionLeft -> if (rtl) 1 else -1
        Key.PageUp -> 4
        Key.PageDown -> -4
        else -> return null
    }
    return (value + delta).coerceIn(0, max)
}

/**
 * Pixel slider for whole values 0..[max] (A9-08): a flat 8dp track, the value-coloured fill and an 8x24dp ink thumb that lands on
 * whole steps. Tap, drag, or focus it and use the arrow and Page keys (a 2dp primary ring marks focus). Same semantics as the M3
 * slider it replaces: [label], [stateText], a stepped range and setProgress (TalkBack swipe-to-adjust). 48dp tall.
 */
@Composable
internal fun PixelSlider(value: Int, onValueChange: (Int) -> Unit, max: Int, label: String, stateText: String, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val fill = MaterialTheme.pokiColors.value
    val track = MaterialTheme.pokiColors.track
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val current by rememberUpdatedState(value)
    val onChange by rememberUpdatedState(onValueChange)
    val fire by rememberUpdatedState(rememberFeedback())
    val focus = remember { MutableInteractionSource() }
    val focused by focus.collectIsFocusedAsState()
    // One Step per value change from a user (drag, tap, keys, TalkBack adjust); the player rate-limits the sound.
    val stepper = remember { SliderStepper { fire(it) } }
    SideEffect { stepper.sync(value) }
    fun emit(v: Int) = stepper.step(v) { onChange(it) }
    Canvas(
        modifier.fillMaxWidth().height(48.dp)
            .semantics {
                contentDescription = label
                stateDescription = stateText
                progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), 0f..max.toFloat(), steps = (max - 1).coerceAtLeast(0))
                setProgress { target -> emit(target.roundToInt().coerceIn(0, max)); true }
            }
            .pointerInput(max, rtl) { detectTapGestures { emit(sliderValueAt(it.x, size.width.toFloat(), THUMB_W.toPx(), max, rtl)) } }
            .pointerInput(max, rtl) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    emit(sliderValueAt(change.position.x, size.width.toFloat(), THUMB_W.toPx(), max, rtl))
                }
            }
            // Before focusable, so it sees the key events of the focused slider.
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                val next = sliderKeyValue(e.key, current, max, rtl) ?: return@onKeyEvent false
                emit(next)
                true
            }
            .focusable(interactionSource = focus),
    ) {
        val thumbW = round(THUMB_W.toPx())
        val thumbH = round(THUMB_H.toPx())
        val trackH = round(BarHeight.toPx())
        val trackTop = round((size.height - trackH) / 2f)
        val ring = round(PixelLines.focus.toPx()).coerceAtLeast(1f)
        val fillW = valueBarFill(spFraction(value, max), size.width)
        drawRect(track, Offset(0f, trackTop), Size(size.width, trackH))
        // The fill starts at the start edge, the right one in RTL.
        if (fillW > 0f) drawRect(fill, Offset(if (rtl) size.width - fillW else 0f, trackTop), Size(fillW, trackH))
        val x = round(sliderThumbX(value, max, size.width, thumbW, rtl))
        val y = round((size.height - thumbH) / 2f)
        // Keyboard focus: a hard 2dp primary ring around the thumb (a filled block under it, no stroke).
        if (focused) drawRect(c.primary, Offset(x - ring, y - ring), Size(thumbW + 2 * ring, thumbH + 2 * ring))
        drawRect(c.onSurface, Offset(x, y), Size(thumbW, thumbH))
    }
}
