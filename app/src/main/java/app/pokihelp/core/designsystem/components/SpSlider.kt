package app.pokihelp.core.designsystem.components

import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.pokiType
import kotlin.math.roundToInt

internal fun spFraction(value: Int, max: Int): Float = value.toFloat() / max

internal fun spFromFraction(f: Float, max: Int): Int = (f * max).roundToInt().coerceIn(0, max)

/**
 * Stat Points for one stat (A9-08): label, 0..[max] slider, number box, on one 48dp row. The caller enforces the total budget.
 * The box takes a typed number too: tap it, type, Done (the slider and the box show what the caller kept). [spoken] is the label's whole
 * word for TalkBack; [end] stands after the box, such as the stat it makes.
 *
 * [compact] (the slot editor's Stat Points): no visible label (the row it edits shows the stat, and [label] is still what TalkBack
 * says), and bare − and + steps of 1 around the slider. [canRaise] false greys + when the caller's total budget has no room left.
 */
@Composable
fun SpSlider(
    label: String, value: Int, onValueChange: (Int) -> Unit, modifier: Modifier = Modifier, max: Int = 32, compact: Boolean = false, canRaise: Boolean = true,
    boxWidth: Dp = 56.dp, spoken: String = label, end: (@Composable () -> Unit)? = null,
) {
    val box: @Composable () -> Unit = { NumberBox(value, max, onValueChange, "$spoken Stat Points, $value of $max. Type a number", width = boxWidth, hint = if (compact) "0 to $max" else null) }
    val slider: @Composable (Modifier) -> Unit = { m -> PixelSlider(value, onValueChange, max, spoken, "$value of $max SP", m) }
    if (compact) Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        StepButton(false, "Lower $label", { onValueChange(value - 1) }, enabled = value > 0, raised = false)
        slider(Modifier.weight(1f))
        StepButton(true, "Raise $label", { onValueChange(value + 1) }, enabled = value < max && canRaise, raised = false)
        box()
    } else Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.widthIn(min = 28.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        slider(Modifier.weight(1f))
        box()
        end?.invoke()
    }
}
