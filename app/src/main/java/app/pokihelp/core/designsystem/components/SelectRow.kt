package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/**
 * The one select row (A9-07): the label in soft ink, a small picture ([leading], in a column of at least [leadingWidth]), the value, and the arrow; the whole
 * 48dp row opens its pop-up. [value] draws the value in the colour it is given. [labelShown] false: a section label above already
 * names the row, so the label is only spoken. Not [enabled] it shows its value, without the arrow, and does not open.
 */
@Composable
fun SelectRow(
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, labelShown: Boolean = true,
    leading: (@Composable () -> Unit)? = null, leadingWidth: Dp = 20.dp, value: @Composable (colour: Color) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    PixelSurface(
        modifier.fillMaxWidth().heightIn(min = Dense.rowMin).then(if (labelShown) Modifier else Modifier.semantics { contentDescription = label }),
        shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, depth = SlabDepth.Raised, onClick = onClick, enabled = enabled,
    ) {
        Row(
            Modifier.fillMaxWidth().align(Alignment.CenterStart).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (labelShown) Text(label, style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant, maxLines = 1, softWrap = false)
            leading?.let { Box(Modifier.widthIn(min = leadingWidth), contentAlignment = Alignment.Center) { it() } }
            Box(Modifier.weight(1f)) { value(if (enabled) c.onSurface else c.onSurfaceVariant) }
            if (enabled) PixelGlyph(Glyphs.chevronDown, tint = c.onSurface)
        }
    }
}

/** [SelectRow] with its value as one line of text; [empty] writes it in soft ink ("Add a move"). */
@Composable
fun SelectRow(
    label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, labelShown: Boolean = true,
    empty: Boolean = false, leading: (@Composable () -> Unit)? = null, leadingWidth: Dp = 20.dp,
) = SelectRow(label, onClick, modifier, enabled, labelShown, leading, leadingWidth) { colour -> SelectValue(value, if (empty) MaterialTheme.colorScheme.onSurfaceVariant else colour) }

/** The value of a [SelectRow]: one line in 500, "…" when it does not fit; the whole of it is spoken. */
@Composable
fun SelectValue(value: String, colour: Color, modifier: Modifier = Modifier) =
    Text(value, modifier, style = MaterialTheme.pokiType.body, fontWeight = FontWeight.Medium, color = colour, maxLines = 1, overflow = TextOverflow.Ellipsis)
