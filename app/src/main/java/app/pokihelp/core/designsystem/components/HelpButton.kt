package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelArt
import app.pokihelp.core.designsystem.pokiType
import kotlin.math.hypot

/**
 * What a "?" button explains: a [title], about three plain [lines], and one worked [example]. Each track defines its topics
 * next to its screen, e.g. `HelpTopic("Compare", listOf("Pin a calc as A.", "Change anything: that is B.", "Rows show what differs."), "Life Orb → Choice Band: +9% damage.")`.
 */
data class HelpTopic(val title: String, val lines: List<String>, val example: String)

/**
 * A 48dp [PixelIconButton] with an HD "?" glyph, read as "Help: <title>", that opens a small [PixelBottomSheet] with the
 * [topic]'s title, lines and example. Put it at the end of a card header or top bar.
 */
@Composable
fun HelpButton(topic: HelpTopic, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    PixelIconButton(HelpGlyph.question, "Help: ${topic.title}", { open = true }, modifier)
    if (open) HelpSheet(topic) { open = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HelpSheet(topic: HelpTopic, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(topic.title, Modifier.semantics { heading() }, style = t.title)
        topic.lines.forEach { Text(it, style = t.body) }
        DashedDivider()
        Text("Example", style = t.label, color = c.onSurfaceVariant)
        Text(topic.example, style = t.body)
    }
}

/** The HD "?" utility glyph: single colour on the 32 grid (tinted by the button), 4px strokes. */
internal object HelpGlyph {
    val question: ImageVector by lazy {
        // 20x28: a hook (a ring missing its lower-left quarter) curling into a stem, then a dot.
        val rows = PixelArt.shape(20, 28) { x, y ->
            val d = hypot(x - 9.5, y - 9.0)
            val hook = d in 5.4..9.6 && !(x < 9.5 && y > 9.0) && !(x >= 9.5 && y > 15.0 && x > 13)
            val stem = x in 8..11 && y in 14..20
            val dot = x in 8..11 && y in 24..27
            hook || stem || dot
        }
        PixelArt.icon("help-hd", rows, PixelArt.ICON_GRID)
    }
}

@Composable
internal fun HelpButtonSamples() = HelpButton(HelpTopic("Speed line", listOf("Your final Speed.", "Counts Tailwind and Scarf.", "Compared with the top 50."), "152 Speed outspeeds 71% of the top 50."))

@Preview(showBackground = true) @Composable private fun HelpLight() = PokiHelpTheme(darkTheme = false) { Surface { HelpButtonSamples() } }
