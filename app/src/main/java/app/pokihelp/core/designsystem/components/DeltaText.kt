package app.pokihelp.core.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import app.pokihelp.core.designsystem.deltaNumber
import java.util.Locale
import kotlin.math.abs

/** A change in points: the triangle and "+5.8" in good, "−0.6" in problem, "0.0" in soft ink when it rounds to nothing. The triangle is the signal, not the colour. */
@Composable
fun DeltaText(d: Double, modifier: Modifier = Modifier) =
    ChangeNumber(deltaNumber(d), if (abs(d) < 0.05) null else d > 0, modifier.clearAndSetSemantics { contentDescription = deltaSpoken(d) })

/** What TalkBack hears: "up 5.8 points", "down 0.6 points", "no change". */
internal fun deltaSpoken(d: Double): String {
    val n = String.format(Locale.ROOT, "%.1f", abs(d))
    return when { n == "0.0" -> "no change"; d > 0 -> "up $n points"; else -> "down $n points" }
}
