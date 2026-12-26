package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.depthForShadow
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import kotlin.math.roundToInt

internal fun spFraction(value: Int, max: Int): Float = value.toFloat() / max

internal fun spFromFraction(f: Float, max: Int): Int = (f * max).roundToInt().coerceIn(0, max)

/** A typed Stat Points number: digits only, clamped to 0..[max]; null while the box is empty (nothing to apply yet). */
internal fun spTyped(text: String, max: Int): Int? = text.filter(Char::isDigit).take(3).toIntOrNull()?.coerceIn(0, max)

/**
 * Stat Points for one stat: label, 0..[max] slider, value box, on one 48dp row. The caller enforces the total budget.
 * The box takes a typed number too: tap it, type, Done (the slider and the box show what the caller kept).
 */
@Composable
fun SpSlider(label: String, value: Int, onValueChange: (Int) -> Unit, modifier: Modifier = Modifier, max: Int = 32, height: Dp = 48.dp) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(label, Modifier.widthIn(min = 52.dp), style = MaterialTheme.pokiType.body)
        PixelSlider(value, onValueChange, max, label, "$value of $max SP", Modifier.weight(1f), height, fill = ext.success) // green, as Stat Points are on the stat bars
        SpNumberBox(label, value, max, onValueChange)
    }
}

/** The boxed number: 48dp to tap, selects all on focus so typing replaces it, tabular so the row does not shift. */
@Composable
private fun SpNumberBox(label: String, value: Int, max: Int, onValueChange: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    var field by remember { mutableStateOf(TextFieldValue(value.toString())) }
    // Dragging the slider (or the caller keeping a smaller number for the budget) shows here; while typing, an empty box stays empty.
    LaunchedEffect(value, focused) { if (!focused || spTyped(field.text, max) != null) field = TextFieldValue(value.toString(), if (focused) TextRange(value.toString().length) else TextRange.Zero) }
    Box(
        // The 48 dp area takes taps for the field, without a second node: TalkBack (and ATF) meet the labelled field alone.
        Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp).pointerInput(focus) { detectTapGestures { focus.requestFocus() } },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.widthIn(min = 40.dp).heightIn(min = 32.dp).pixelSurface(
            shape = PixelShapes.c4, fill = ext.cardFill, borderColor = if (focused) c.primary else c.outline, depth = depthForShadow(0.dp),
        ), contentAlignment = Alignment.Center) {
            BasicTextField(
                field,
                { new ->
                    val digits = new.text.filter(Char::isDigit).take(3)
                    val n = spTyped(digits, max)
                    // Past the most a stat takes, the box says the most at once (32, not 99).
                    field = if (n != null && n.toString() != digits) TextFieldValue(n.toString(), TextRange(n.toString().length)) else new.copy(text = digits)
                    if (n != null && n != value) onValueChange(n)
                },
                Modifier.widthIn(min = 28.dp, max = 44.dp).padding(horizontal = 6.dp).focusRequester(focus)
                    .onFocusChanged { f ->
                        if (f.isFocused && !focused) field = field.copy(selection = TextRange(0, field.text.length))
                        focused = f.isFocused
                    }
                    .semantics { contentDescription = "$label Stat Points, $value of $max. Type a number" },
                textStyle = MaterialTheme.pokiType.numberDense.copy(color = c.onSurface, textAlign = TextAlign.Center),
                singleLine = true,
                cursorBrush = SolidColor(c.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            )
        }
    }
}

@Composable
internal fun SpSliderSamples() = Column(Modifier.padding(16.dp)) {
    SpSlider("Atk", 20, {})
    SpSlider("HP", 0, {})
}

@Preview(showBackground = true) @Composable private fun SpSliderLight() = PokiHelpTheme(darkTheme = false) { Surface { SpSliderSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SpSliderDark() = PokiHelpTheme(darkTheme = true) { Surface { SpSliderSamples() } }
