package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.narrowPad
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipPath
import app.pokihelp.core.designsystem.PixelLines
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelCornerShape
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.SlabRamp
import app.pokihelp.core.designsystem.depthForShadow
import app.pokihelp.core.designsystem.slabRampFor
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberPixelPressed
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.rememberFeedback

/**
 * The one raised pixel element every control is made of: a stepped slab side (depth from [shadow]: 0 flat, up to 2dp Low, more High),
 * fill, top highlight and 1dp stepped border. [shadowColor] and [bevel] only matter on the flat (depth None) path.
 * Clickable when [onClick] is set: no ripple; the press slides the surface down onto its slab, and [feedback] fires once per click.
 * [edge]: night-mode top-edge line (cards). [glow]: night-mode selected ring.
 */
@Composable
fun PixelSurface(
    modifier: Modifier = Modifier,
    shape: PixelCornerShape = PixelShapes.c6,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor: Color = contentColorFor(color),
    border: Color = MaterialTheme.colorScheme.outline,
    shadow: Dp = 0.dp,
    shadowColor: Color = MaterialTheme.pokiColors.shadow,
    depth: SlabDepth = depthForShadow(shadow),
    ramp: SlabRamp? = null,
    bevel: Boolean = false,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    pressed: Boolean = false,
    role: Role? = Role.Button,
    tileHeight: Dp = Dp.Unspecified,
    tileWidth: Dp = Dp.Unspecified,
    toggleState: androidx.compose.ui.state.ToggleableState? = null,
    edge: Boolean = false,
    glow: Boolean = false,
    feedback: Feedback? = Feedback.Tap,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val live = rememberPixelPressed(interaction)
    val press = if (pressed) 1f else if (onClick != null) live else 0f
    val ext = MaterialTheme.pokiColors
    val surfaceMod = ext.let {
        Modifier.pixelSurface(
            shape = shape, fill = color, borderColor = border, shadowColor = shadowColor, shadowOffset = shadow,
            bevel = bevel, enabled = enabled, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo, pressProgress = press,
            depth = depth, ramp = ramp ?: slabRampFor(color),
            edgeColor = if (edge) ext.cardEdge else Color.Unspecified, glowColor = if (glow) ext.selectedGlow else Color.Unspecified,
        )
    }
    val inner: @Composable BoxScope.() -> Unit = { CompositionLocalProvider(LocalContentColor provides contentColor) { content() } }
    val fire = rememberFeedback()
    val click = Modifier.clickable(interaction, indication = null, enabled = enabled, role = role) { feedback?.let(fire); onClick?.invoke() }
    val tiled = tileHeight != Dp.Unspecified
    if (tiled) {
        // The tile is the visual size (at least tileHeight, taller when its label wraps); the 48dp minimum is outermost so the
        // hit area reaches 48dp (clickable sits outside the tile). Min constraints pass through, so a fillMaxWidth/weight caller
        // gets a full-width tile while a wrap-content caller gets a content-width one.
        val tile = Modifier.heightIn(min = tileHeight).then(if (tileWidth != Dp.Unspecified) Modifier.width(tileWidth) else Modifier)
        Box(
            modifier.minimumInteractiveComponentSize().then(if (onClick != null) click else Modifier)
                .then(if (toggleState != null) Modifier.semantics { this.toggleableState = toggleState } else Modifier),
            contentAlignment = Alignment.Center, propagateMinConstraints = true,
        ) { Box(tile.then(surfaceMod), content = inner) }
    } else {
        Box(modifier.then(if (onClick != null) Modifier.minimumInteractiveComponentSize().then(click) else Modifier).then(surfaceMod), content = inner)
    }
}

/**
 * c6 card, compact padding (spec §6). Flat by default (1dp outlineVariant edge); tappable cards sit on a Low slab; a Hero card
 * is flat with a [band]-coloured 4dp leading edge. Selected item cards get a 1dp primary border and, at night, the glow.
 */
@Composable
fun PixelCard(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    kind: CardKind = if (onClick != null) CardKind.Tappable else CardKind.Flat,
    band: Color = Color.Unspecified,
    content: @Composable ColumnScope.() -> Unit,
) {
    val look = cardLook(kind)
    val c = MaterialTheme.colorScheme
    val fill = if (color != Color.Unspecified) color else if (kind == CardKind.Hero) c.surfaceContainer else MaterialTheme.pokiColors.cardFill
    val edge = if (selected) c.primary else if (kind == CardKind.Flat) c.outlineVariant else c.outline
    PixelSurface(
        modifier.fillMaxWidth(), shape = PixelShapes.c6, color = fill, contentColor = c.onSurface,
        border = edge, shadow = look.shadow, depth = look.depth, onClick = onClick, edge = true, glow = selected,
    ) {
        val banded = look.bandWidth > 0.dp && band != Color.Unspecified
        val bandMod = if (banded) {
            // Drawn from the leading edge so RTL mirrors it; the extra start padding keeps content clear of the band.
            // Clipped to the card shape and inset by the ink border, so the band sits inside the outline, not over it.
            Modifier.drawBehind {
                val w = look.bandWidth.toPx()
                val b = PixelLines.outline.toPx()
                clipPath(PixelShapes.c6.path(size, density, inset = b)) {
                    val r = bandRect(size, w, b, layoutDirection == LayoutDirection.Rtl)
                    drawRect(band, topLeft = r.topLeft, size = r.size)
                }
            }
        } else Modifier
        Column(
            Modifier.fillMaxWidth().then(bandMod).padding(narrowPad(Dense.cardPad, Dense.cardPadNarrow)).then(if (banded) Modifier.padding(start = look.bandWidth) else Modifier),
            verticalArrangement = Arrangement.spacedBy(LocalDenseTokens.current.cardGap), content = content,
        )
    }
}
/** The hero band inside a [size] card: [width] wide on the leading edge, inset by the [border] on its three outer sides. */
internal fun bandRect(size: Size, width: Float, border: Float, rtl: Boolean): Rect =
    Rect(Offset(if (rtl) size.width - border - width else border, border), Size(width, size.height - 2 * border))

@Composable
internal fun PixelCardSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
    PixelCard { Text("Card · rest", style = MaterialTheme.pokiType.cardTitle) }
    PixelCard(selected = true) { Text("Card · selected", style = MaterialTheme.pokiType.cardTitle) }
    PixelCard(onClick = {}) { Text("Card · tap me", style = MaterialTheme.pokiType.cardTitle) }
}

@Preview(showBackground = true) @Composable private fun PixelCardLight() = PokiHelpTheme(darkTheme = false) { Surface { PixelCardSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun PixelCardDark() = PokiHelpTheme(darkTheme = true) { Surface { PixelCardSamples() } }
