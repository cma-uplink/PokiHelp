package app.pokihelp.feature.dex

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/** What a [DropButton] draws besides its words: 12 dp padding each side, a 6 dp gap and the 16 dp chevron. */
internal const val DROP_CHROME_DP = 12f * 2 + 6f + 16f

/** The words of a [DropButton]: the body face, semibold (A2: buttons and numbers in the body font). */
@Composable
internal fun dropLabelStyle(): TextStyle = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.SemiBold)

/** The widest of [texts] as a [DropButton] draws it, in dp. */
@Composable
internal fun rememberDropButtonDp(texts: List<String>): Float {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = dropLabelStyle()
    return remember(texts, style, density, measurer) {
        val widest = texts.maxOf { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width }
        with(density) { widest.toDp().value } + DROP_CHROME_DP
    }
}

/**
 * B6/B13: a raised 48 dp button that opens a list: "Sort: No. ▾", "Filters ▾". One line; a long label ends in "…" and is spoken
 * whole as [spoken]. [on] draws the selected look (something is set), as the picker chips do.
 */
@Composable
internal fun DropButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, spoken: String = text, on: Boolean = false) {
    val c = MaterialTheme.colorScheme
    PixelSurface(
        modifier.heightIn(min = 48.dp).semantics(mergeDescendants = true) { contentDescription = spoken },
        shape = PixelShapes.c4, color = if (on) c.inverseSurface else MaterialTheme.pokiColors.raisedFill,
        contentColor = if (on) c.inverseOnSurface else c.onSurface, border = c.outline, shadow = 2.dp, onClick = onClick,
    ) {
        Row(
            Modifier.align(Alignment.Center).padding(horizontal = 12.dp).clearAndSetSemantics {},
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(text, Modifier.weight(1f, fill = false), style = dropLabelStyle(), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            PixelIcon(PixelIcons.chevronDown, null, size = 16.dp)
        }
    }
}
