package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.narrowPad
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.pokiType
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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

/** Visible button height; the target stays 48dp. */
private val BUTTON_TILE = 36.dp

/**
 * Index of the first label (longest first) whose one-line width fits [roomPx]; the last (shortest) when none does,
 * which then wraps at spaces.
 */
internal fun pickButtonLabel(widthsPx: List<Int>, roomPx: Int): Int = firstFitting(widthsPx, roomPx).let { if (it >= 0) it else widthsPx.lastIndex }

/**
 * Primary = gold primaryContainer, secondary = surfaceContainerLowest; c4, 2dp slab (Low), 36dp tile in a 48dp target.
 * [shorter] are fallback wordings, longest first: the first label (of [text] then [shorter]) that fits on one line is
 * shown, so a word never breaks; TalkBack always hears [spokenText] ([text] unless given, e.g. "Change Garchomp" for a
 * "Change" button). Without a fit the label wraps at spaces.
 */
@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PixelButtonStyle = PixelButtonStyle.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    pressed: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
    shorter: List<String> = emptyList(),
    spokenText: String = text,
) {
    val c = MaterialTheme.colorScheme
    val fill = if (style == PixelButtonStyle.Primary) c.primaryContainer else c.surfaceContainerLowest
    val padH = narrowPad(10.dp, 8.dp)
    PixelSurface(
        modifier, shape = PixelShapes.c4, color = fill,
        contentColor = if (style == PixelButtonStyle.Primary) c.onPrimaryContainer else c.onSurface,
        shadow = 2.dp, onClick = onClick, enabled = enabled, pressed = pressed, tileHeight = BUTTON_TILE,
    ) {
        @Composable
        fun Label(label: String) = Row(
            Modifier.align(Alignment.Center).padding(horizontal = padH, vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) PixelIcon(icon, null)
            PixelText(label, style = MaterialTheme.pokiType.label.forLabel(label), maxLines = maxLines, spokenText = spokenText)
        }
        if (shorter.isEmpty()) Label(text)
        else {
            val measurer = rememberTextMeasurer()
            val labelStyle = MaterialTheme.pokiType.label
            val density = LocalDensity.current
            val labels = remember(text, shorter) { listOf(text) + shorter }
            // Each label is measured in the face it will be drawn in (long ones fall back to Inter).
            val widths = remember(labels, labelStyle, measurer) { labels.map { measurer.measure(it, labelStyle.forLabel(it), softWrap = false, maxLines = 1).size.width } }
            BoxWithConstraints(Modifier.align(Alignment.Center)) {
                // Room for the words: tile width less the side padding and the icon with its gap.
                val chromePx = with(density) { (padH * 2 + if (icon != null) Dense.glyph + 8.dp else 0.dp).roundToPx() }
                val room = if (constraints.hasBoundedWidth) constraints.maxWidth - chromePx else Int.MAX_VALUE
                Label(labels[pickButtonLabel(widths, room)])
            }
        }
    }
}

/** 36dp c4 tile inside a 48dp target, 24dp glyph, 2dp slab depth (Low). Selected = gold (and the night glow). */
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
