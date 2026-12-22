package app.pokihelp.core.designsystem.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import app.pokihelp.core.designsystem.deltaText
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import java.util.Locale
import kotlin.math.abs

/** A change in points ("▲ +5.8", "▼ −0.6"): success colour up, error colour down, muted when it rounds to nothing. The arrow is the signal, not the colour. */
@Composable
fun DeltaText(d: Double, modifier: Modifier = Modifier) {
    val ext = MaterialTheme.pokiColors
    val text = deltaText(d)
    val color = when {
        abs(d) < 0.05 -> MaterialTheme.colorScheme.onSurfaceVariant
        d > 0 -> ext.success
        else -> MaterialTheme.colorScheme.error
    }
    Text(
        text, modifier.clearAndSetSemantics { contentDescription = deltaSpoken(d) }, style = MaterialTheme.pokiType.numberDense,
        fontWeight = FontWeight.Medium, color = color, maxLines = 1, softWrap = false,
    )
}

/** What TalkBack hears: "up 5.8 points", "down 0.6 points", "no change". */
internal fun deltaSpoken(d: Double): String {
    val n = String.format(Locale.ROOT, "%.1f", abs(d))
    return when { n == "0.0" -> "no change"; d > 0 -> "up $n points"; else -> "down $n points" }
}
