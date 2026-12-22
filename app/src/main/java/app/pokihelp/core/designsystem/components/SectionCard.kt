package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.designsystem.pokiType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.IconMeaning

/** Section header in the eyebrow style (caps) on a PixelCard. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SectionCard(
    title: String?,
    modifier: Modifier = Modifier,
    icon: IconMeaning? = null,
    trailing: (@Composable () -> Unit)? = null,
    hero: Boolean = false,
    band: Color = Color.Unspecified,
    content: @Composable ColumnScope.() -> Unit,
) {
    PixelCard(modifier, kind = if (hero) CardKind.Hero else CardKind.Flat, band = band) {
        if (title != null || trailing != null) {
            // FlowRow: the trailing piece drops below a long title instead of squeezing it; the title wraps at words, never ellipsizes.
            FlowRow(
                Modifier.fillMaxWidth(), itemVerticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (title != null) Arrangement.SpaceBetween else Arrangement.End,
            ) {
                if (title != null) Row(
                    Modifier.semantics(mergeDescendants = true) { heading() },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    if (icon != null) AppIcon(icon, null, size = AppIconSize.tile)
                    title.uppercase().let { caps -> PixelText(caps, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.eyebrowNow(caps), maxLines = Int.MAX_VALUE, spokenText = title) }
                }
                trailing?.invoke()
            }
        }
        content()
    }
}

@Preview(showBackground = true) @Composable private fun CardLight() =
    PokiHelpTheme(darkTheme = false) { Surface { SectionCard("Meta snapshot") { Text("Body", style = MaterialTheme.typography.bodyMedium) } } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun CardDark() =
    PokiHelpTheme(darkTheme = true) { Surface { SectionCard("Meta snapshot") { Text("Body", style = MaterialTheme.typography.bodyMedium) } } }
