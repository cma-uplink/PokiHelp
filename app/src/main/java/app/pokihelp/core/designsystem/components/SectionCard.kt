package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.designsystem.pokiType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.dp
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

/**
 * Section header in the eyebrow style (caps) on a PixelCard. [footer] (UI audit A4) is the card's quiet last line, under a
 * hairline: the place for a [DataSourceLine] so the card's answer comes first.
 */
@Composable
fun SectionCard(
    title: String?,
    modifier: Modifier = Modifier,
    icon: IconMeaning? = null,
    trailing: (@Composable () -> Unit)? = null,
    hero: Boolean = false,
    band: Color = Color.Unspecified,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    PixelCard(modifier, kind = if (hero) CardKind.Hero else CardKind.Flat, band = band) {
        if (title != null || trailing != null) HeaderRow(title, icon, Modifier, trailing?.let { t -> { t() } })
        content()
        if (footer != null) {
            PixelDivider()
            footer()
        }
    }
}

/** A card's header: the eyebrow on the left, [actions] on the right; as tall as its tallest piece (no empty band round an eyebrow). */
@Composable
fun CardHeader(title: String, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}) =
    HeaderRow(title, null, modifier, actions)

/** FlowRow: the actions drop below a long title instead of squeezing it; the title wraps at words, never ellipsizes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeaderRow(title: String?, icon: IconMeaning?, modifier: Modifier, actions: (@Composable RowScope.() -> Unit)?) {
    FlowRow(
        // Owner rule (2026-12-26): no empty band above and below a lone eyebrow; actions bring their own 48dp height.
        modifier.fillMaxWidth().heightIn(min = 20.dp), itemVerticalAlignment = Alignment.CenterVertically, verticalArrangement = Arrangement.Center,
        horizontalArrangement = if (title != null) Arrangement.SpaceBetween else Arrangement.End,
    ) {
        if (title != null) Row(
            Modifier.semantics(mergeDescendants = true) { heading() },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (icon != null) AppIcon(icon, null, size = AppIconSize.tile)
            title.uppercase().let { caps -> PixelText(caps, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.eyebrowNow(caps), maxLines = Int.MAX_VALUE, spokenText = title) }
        }
        if (actions != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), content = actions)
    }
}
@Preview(showBackground = true) @Composable private fun CardLight() =
    PokiHelpTheme(darkTheme = false) { Surface { SectionCard("Meta snapshot") { Text("Body", style = MaterialTheme.pokiType.body) } } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun CardDark() =
    PokiHelpTheme(darkTheme = true) { Surface { SectionCard("Meta snapshot") { Text("Body", style = MaterialTheme.pokiType.body) } } }
