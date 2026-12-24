package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.designsystem.pokiType

/**
 * A page section's label, the team slot editor's look: the eyebrow style in caps, one line (it ends in an ellipsis), read as a
 * heading. [trailing] sits at the end of the line: a count such as "12 of 66 SP", or the section's "?" ([HelpButton] with
 * `boxed = false`). Sections sit straight on the page with a [PixelDivider] between them, not in cards.
 */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) =
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        text.uppercase().let { caps ->
            PixelText(caps, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.eyebrowNow(caps), color = MaterialTheme.colorScheme.onSurfaceVariant, spokenText = text)
        }
        trailing?.invoke()
    }

@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f) @Composable private fun SectionLabelNarrow() = PokiHelpTheme(darkTheme = false) {
    Surface {
        Column {
            SectionLabel("Stat Points") { Text("12 of 66 SP", style = MaterialTheme.pokiType.numberDense) }
            PixelDivider()
            SectionLabel("Damage taken") { HelpButton(HelpTopic("Damage taken", listOf("Neutral (×1) from the other 9 types."), "Fire hits it for ×2."), boxed = false) }
        }
    }
}
