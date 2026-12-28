package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/**
 * One option and its share (A9-13): the name on one line, a 120 dp bar and the number in value, in a 24 dp row. [fraction] is 0..1,
 * [value] its text ("63%"), [spoken] what TalkBack says for the row; [leading] is a small sprite before the name.
 */
@Composable
fun UsageBar(label: String, fraction: Float, value: String, spoken: String, modifier: Modifier = Modifier, leading: (@Composable () -> Unit)? = null) {
    val v = MaterialTheme.pokiColors.value
    val t = MaterialTheme.pokiColors.track
    Row(
        modifier.fillMaxWidth().heightIn(min = 24.dp).clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        leading?.invoke()
        Text(label, Modifier.weight(1f), style = MaterialTheme.pokiType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val shown = rememberBarFill(fraction.coerceIn(0f, 1f)) // fills block by block (item 12)
        Canvas(Modifier.width(120.dp).height(BarHeight)) { drawValueBar(shown(), v, t) }
        Text(value, Modifier.widthIn(min = 40.dp), style = MaterialTheme.pokiType.numberDense, color = v, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
    }
}
