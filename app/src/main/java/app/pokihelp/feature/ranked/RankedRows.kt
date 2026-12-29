package app.pokihelp.feature.ranked

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** A label on one line: it shrinks step by step to 80% of its size, then ends in an ellipsis. It never wraps or cuts a letter. */
@Composable
internal fun OneLineText(text: String, modifier: Modifier = Modifier, style: TextStyle, color: Color = Color.Unspecified, textAlign: TextAlign? = null) {
    var scale by remember(text, style) { mutableFloatStateOf(1f) }
    Text(
        text, modifier, color = color, textAlign = textAlign, style = style.copy(fontSize = style.fontSize * scale), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (it.hasVisualOverflow && scale > 0.8f) scale = (scale - 0.05f).coerceAtLeast(0.8f) },
    )
}

/** [OneLineText] for styled spans (the legend's coloured squares): same shrink-then-ellipsis rule. */
@Composable
internal fun OneLineText(text: AnnotatedString, modifier: Modifier = Modifier, style: TextStyle, color: Color = Color.Unspecified, textAlign: TextAlign? = null) {
    var scale by remember(text, style) { mutableFloatStateOf(1f) }
    Text(
        text, modifier, color = color, textAlign = textAlign, style = style.copy(fontSize = style.fontSize * scale), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (it.hasVisualOverflow && scale > 0.8f) scale = (scale - 0.05f).coerceAtLeast(0.8f) },
    )
}
