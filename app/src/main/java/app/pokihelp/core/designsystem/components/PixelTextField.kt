package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.height
import androidx.compose.ui.text.font.FontFamily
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/**
 * The one text field (A9-08, Z10a): [label] as a caption above a 48dp box without a step; [placeholder] shows while it is empty.
 * [error] turns the edge to the problem colour and says what to do under the box; set it after the field is left or Save is
 * pressed, never while typing. More than one line ([singleLine] false) makes the box [minHeight] or taller. [startSelected]: the field takes
 * the focus (and the keyboard) when it first shows, with all of its text selected, so typing replaces a name at once.
 * [labelShown] false: something above names it already. [boxHeight]: the least and the most a box of several lines takes; past that it scrolls.
 * [code]: a team as text, in even letters, in a box that stays [minHeight] high and scrolls; its label is only spoken.
 */
@Composable
fun PixelTextField(
    value: String, onValueChange: (String) -> Unit, label: String, placeholder: String = "", modifier: Modifier = Modifier, error: String? = null,
    singleLine: Boolean = true, keyboardOptions: KeyboardOptions = KeyboardOptions.Default, keyboardActions: KeyboardActions = KeyboardActions.Default,
    startSelected: Boolean = false, labelShown: Boolean = true, boxHeight: ClosedRange<Dp>? = null,
    minHeight: Dp = 96.dp, code: Boolean = false,
) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    var own by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(value, TextRange(0, value.length))) }
    val focus = remember { FocusRequester() }
    if (startSelected) LaunchedEffect(Unit) { focus.requestFocus() }
    Column(modifier.fillMaxWidth()) {
        // The field itself speaks its label.
        if (labelShown && !code) Text(label, Modifier.padding(bottom = 4.dp).clearAndSetSemantics {}, style = t.caption, color = c.onSurfaceVariant)
        val box = Modifier.fillMaxWidth().then(if (code) Modifier.height(minHeight) else Modifier.heightIn(boxHeight?.start ?: if (singleLine) Dense.searchHeight else minHeight, boxHeight?.endInclusive ?: Dp.Unspecified))
            .semantics { contentDescription = label; if (error != null) error(error) }
            .pixelSurface(PixelShapes.c4, MaterialTheme.pokiColors.raisedFill, if (error != null) c.error else c.outline)
        val decoration: @Composable (@Composable () -> Unit) -> Unit = { inner ->
            Box(Modifier.padding(horizontal = 12.dp, vertical = if (singleLine) 0.dp else 12.dp), contentAlignment = if (singleLine || minHeight <= Dense.searchHeight) Alignment.CenterStart else Alignment.TopStart) {
                if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, style = t.body, color = c.onSurfaceVariant)
                inner()
            }
        }
        val text = (if (code) t.caption.copy(fontFamily = FontFamily.Monospace) else t.body).copy(color = c.onSurface)
        if (startSelected) BasicTextField(
            if (own.text == value) own else own.copy(value), { own = it; if (it.text != value) onValueChange(it.text) }, box.focusRequester(focus),
            textStyle = text, singleLine = singleLine, cursorBrush = SolidColor(c.onSurface),
            keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, decorationBox = decoration,
        )
        else BasicTextField(
            value, onValueChange, box,
            textStyle = text, singleLine = singleLine, cursorBrush = SolidColor(c.onSurface),
            keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, decorationBox = decoration,
        )
        if (error != null) Row(Modifier.padding(top = 4.dp).clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PixelGlyph(Glyphs.problem, 10.dp, tint = c.error)
            Text(error, style = t.caption, color = c.error)
        }
    }
}

/**
 * The 56x40 number box in its 48dp target (A9-08): digits only, up to three, with the number keyboard. A tap selects what is in it, so
 * typing replaces it. [text] is what it shows; [onText] gets the digits typed (empty while the box is empty). [spoken] is its
 * TalkBack label. [hint] ("0 to 32") stands beside the box while it is being typed in (Z10b). [suffix] ("%") follows the number, except while the hint says it.
 */
@Composable
fun DigitsBox(
    text: String, onText: (String) -> Unit, spoken: String, modifier: Modifier = Modifier, width: Dp = 56.dp, hint: String? = null,
    onFocus: (Boolean) -> Unit = {}, onDone: (() -> Unit)? = null, suffix: String = "",
) {
    val c = MaterialTheme.colorScheme
    val requester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    var field by remember { mutableStateOf(TextFieldValue(text)) }
    // What the caller shows can change under the box: a drag on the slider, or a number it made smaller.
    LaunchedEffect(text) { if (field.text != text) field = TextFieldValue(text, if (focused) TextRange(text.length) else TextRange.Zero) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (focused && hint != null) Text(hint, style = MaterialTheme.pokiType.caption, color = c.onSurfaceVariant, maxLines = 1, softWrap = false)
        Box(
            // The 48dp area takes taps for the field, without a second node: TalkBack (and ATF) meet the labelled field alone.
            Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp).pointerInput(requester) { detectTapGestures { requester.requestFocus() } },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.widthIn(min = width).heightIn(min = 40.dp).pixelSurface(PixelShapes.c4, MaterialTheme.pokiColors.raisedFill, if (focused) c.onSurface else c.outline),
                contentAlignment = Alignment.Center,
            ) {
                BasicTextField(
                    field,
                    { new ->
                        val digits = new.text.filter(Char::isDigit).take(3)
                        field = new.copy(text = digits)
                        if (digits != text) onText(digits)
                    },
                    Modifier.widthIn(min = 28.dp, max = maxOf(44.dp, width - 12.dp)).padding(horizontal = 6.dp).focusRequester(requester)
                        .onFocusChanged { f ->
                            if (f.isFocused && !focused) field = field.copy(selection = TextRange(0, field.text.length))
                            if (f.isFocused != focused) { focused = f.isFocused; onFocus(focused) }
                        }
                        .semantics { contentDescription = spoken },
                    textStyle = MaterialTheme.pokiType.numberDense.copy(color = c.onSurface, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
                    singleLine = true, cursorBrush = SolidColor(c.onSurface),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onDone?.invoke() ?: focusManager.clearFocus() }),
                    visualTransformation = if (suffix.isEmpty() || focused && hint != null) VisualTransformation.None else SuffixText(suffix),
                )
            }
        }
    }
}

/** A typed number, Stat Points or any other: digits only, clamped to 0..[max]; null while the box is empty (nothing to apply yet). */
internal fun spTyped(text: String, max: Int): Int? = text.filter(Char::isDigit).take(3).toIntOrNull()?.coerceIn(0, max)

/** [DigitsBox] for a whole number 0..[max]: past the most it takes, the box says the most at once (32, not 99); left empty it shows the value again. */
@Composable
fun NumberBox(value: Int, max: Int, onValueChange: (Int) -> Unit, spoken: String, modifier: Modifier = Modifier, width: Dp = 56.dp, hint: String? = null, onLeave: () -> Unit = {}, suffix: String = "") {
    var text by remember { mutableStateOf(value.toString()) }
    var focused by remember { mutableStateOf(false) }
    // The value shows here when it changes from outside; an emptied box stays empty while it is being typed in.
    LaunchedEffect(value, focused) { if (!focused || spTyped(text, max) != null) text = value.toString() }
    DigitsBox(
        text,
        { digits ->
            val n = spTyped(digits, max)
            text = n?.toString() ?: digits
            if (n != null && n != value) onValueChange(n)
        },
        spoken, modifier, width, hint, onFocus = { focused = it; if (!it) onLeave() }, suffix = suffix,
    )
}

/** The digits with [suffix] ("%") after them; only drawn, never part of the number. */
private class SuffixText(private val suffix: String) : VisualTransformation {
    override fun filter(text: AnnotatedString) = TransformedText(
        AnnotatedString(if (text.isEmpty()) "" else text.text + suffix),
        object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = offset
            override fun transformedToOriginal(offset: Int) = offset.coerceAtMost(text.length)
        },
    )
}
