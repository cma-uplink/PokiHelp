package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow

/** One line in the first of [options] that fits, longest first; the last one when none does. TalkBack reads the first. */
@Composable
fun FirstFitText(options: List<String>, modifier: Modifier = Modifier, style: TextStyle, color: Color = Color.Unspecified) = BoxWithConstraints(modifier) {
    val measurer = rememberTextMeasurer()
    val room = constraints.maxWidth
    val shown = remember(options, style, room, measurer) {
        options[firstFitting(options.map { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width }, room).let { if (it < 0) options.lastIndex else it }]
    }
    Text(shown, if (shown == options.first()) Modifier else Modifier.semantics { contentDescription = options.first() }, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
