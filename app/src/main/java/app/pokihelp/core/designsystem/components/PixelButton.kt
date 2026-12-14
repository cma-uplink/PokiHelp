package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.narrowPad
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons

enum class PixelButtonStyle { Primary, Secondary }

/** Primary = gold primaryContainer, secondary = surfaceContainerLowest; c4, 4dp slab depth (High), 48dp tall. */
@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PixelButtonStyle = PixelButtonStyle.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    pressed: Boolean = false,
    maxLines: Int = 1,
) {
    val c = MaterialTheme.colorScheme
    val fill = if (style == PixelButtonStyle.Primary) c.primaryContainer else c.surfaceContainerLowest
    PixelSurface(
        modifier.heightIn(min = 48.dp), shape = PixelShapes.c4, color = fill,
        contentColor = if (style == PixelButtonStyle.Primary) c.onPrimaryContainer else c.onSurface,
        shadow = 4.dp, onClick = onClick, enabled = enabled, pressed = pressed,
    ) {
        Row(
            Modifier.align(Alignment.Center).padding(horizontal = narrowPad(16.dp, 12.dp), vertical = Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) PixelIcon(icon, null)
            PixelText(text, maxLines = maxLines)
        }
    }
}

/** 40dp c4 tile inside a 48dp target, 24dp glyph, 2dp slab depth (Low). Selected = gold (and the night glow). */
@Composable
fun PixelIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    pressed: Boolean = false,
    container: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
) {
    val c = MaterialTheme.colorScheme
    PixelSurface(
        modifier.semantics { this.contentDescription = contentDescription; this.selected = selected },
        shape = PixelShapes.c4, color = if (selected) c.primaryContainer else container,
        contentColor = if (selected) c.onPrimaryContainer else c.onSurface,
        shadow = 2.dp, onClick = onClick, enabled = enabled, pressed = pressed,
        tileHeight = Dense.iconTile, tileWidth = Dense.iconTile, glow = selected,
    ) {
        Box(Modifier.align(Alignment.Center)) { PixelIcon(icon, null, size = Dense.glyphButton) }
    }
}

@Composable
internal fun PixelButtonSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PixelButton("Primary", {}, icon = PixelIcons.check)
        PixelButton("Pressed", {}, pressed = true)
        PixelButton("Disabled", {}, enabled = false)
        PixelButton("Secondary", {}, style = PixelButtonStyle.Secondary)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PixelIconButton(PixelIcons.star, "Add to favorites", {})
        PixelIconButton(PixelIcons.starFilled, "Remove from favorites", {}, selected = true)
        PixelIconButton(PixelIcons.swap, "Swap", {}, pressed = true)
        PixelIconButton(PixelIcons.compare, "Compare", {}, enabled = false)
    }
}

@Preview(showBackground = true) @Composable private fun ButtonsLight() = PokiHelpTheme(darkTheme = false) { Surface { PixelButtonSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun ButtonsDark() = PokiHelpTheme(darkTheme = true) { Surface { PixelButtonSamples() } }
