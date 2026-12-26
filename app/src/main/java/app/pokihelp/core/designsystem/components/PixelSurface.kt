package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.sharedPath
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
import app.pokihelp.core.designsystem.disabledLook
import app.pokihelp.core.designsystem.art.PixelIcons
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import app.pokihelp.core.designsystem.SlabRamp
import app.pokihelp.core.designsystem.depthForShadow
import app.pokihelp.core.designsystem.slabRampFor
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberPixelPressed
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.rememberFeedback

/**
 * The one raised pixel element every control is made of: fill, the 3dp slab edge inside the box (any [shadow] or a raised
 * [depth]) and a 1dp stepped border. Clickable when [onClick] is set: no ripple; the press swaps the slab at once and
 * [feedback] fires once per click. Disabled: a quiet tile ([disabledLook]), no slab and no fade.
 */
@Composable
fun PixelSurface(
    modifier: Modifier = Modifier,
    shape: PixelCornerShape = PixelShapes.c6,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor: Color = contentColorFor(color),
    border: Color = MaterialTheme.colorScheme.outline,
    shadow: Dp = 0.dp,
    depth: SlabDepth = depthForShadow(shadow),
    ramp: SlabRamp? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    pressed: Boolean = false,
    role: Role? = Role.Button,
    tileHeight: Dp = Dp.Unspecified,
    tileWidth: Dp = Dp.Unspecified,
    toggleState: androidx.compose.ui.state.ToggleableState? = null,
    feedback: Feedback? = Feedback.Tap,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val live = rememberPixelPressed(interaction)
    val down = pressed || (onClick != null && live)
    val quiet = if (enabled) null else disabledLook(MaterialTheme.colorScheme)
    val surfaceMod = Modifier.pixelSurface(
        shape = shape, fill = quiet?.fill ?: color, borderColor = quiet?.border ?: border, pressed = down, enabled = enabled,
        depth = depth, ramp = ramp ?: slabRampFor(color),
    )
    val ink = quiet?.content ?: contentColor
    val inner: @Composable BoxScope.() -> Unit = { CompositionLocalProvider(LocalContentColor provides ink) { content() } }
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
 * c8 card (wardeko.css c8). Flat by default (1dp outlineVariant edge); tappable cards sit on the slab with an outline edge and,
 * with [chevron], a trailing chevron; a Hero card is flat with a [band]-coloured 5dp leading edge and content 18dp in.
 * Selected item cards get the ink border and the selection's corner notch (UI audit A1: no gold for selection).
 */
@Composable
fun PixelCard(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    kind: CardKind = if (onClick != null) CardKind.Tappable else CardKind.Flat,
    band: Color = Color.Unspecified,
    chevron: Boolean = false,
    /** Null pads Dense.cardPad (narrow windows cardPadNarrow) on every side; a card with its own rhythm passes its padding. */
    contentPadding: PaddingValues? = null,
    contentGap: Dp = LocalDenseTokens.current.cardGap,
    content: @Composable ColumnScope.() -> Unit,
) {
    val look = cardLook(kind)
    val c = MaterialTheme.colorScheme
    val fill = if (color != Color.Unspecified) color else if (kind == CardKind.Hero) c.surfaceContainer else MaterialTheme.pokiColors.cardFill
    val edge = if (selected) c.onSurface else if (kind == CardKind.Flat) c.outlineVariant else c.outline
    PixelSurface(
        modifier.fillMaxWidth(), shape = PixelShapes.c8, color = fill, contentColor = c.onSurface,
        border = edge, depth = look.depth, onClick = onClick,
    ) {
        if (selected) SelectedNotch(c.onSurface)
        val banded = look.bandWidth > 0.dp && band != Color.Unspecified
        val bandMod = if (banded) {
            // Drawn from the leading edge so RTL mirrors it. Clipped to the card shape and inset by the ink border,
            // so the band sits inside the outline, not over it.
            Modifier.drawBehind {
                val w = look.bandWidth.toPx()
                val b = PixelLines.outline.toPx()
                clipPath(PixelShapes.c8.sharedPath(size, density, inset = b)) {
                    val r = bandRect(size, w, b, layoutDirection == LayoutDirection.Rtl)
                    drawRect(band, topLeft = r.topLeft, size = r.size)
                }
            }
        } else Modifier
        val pad = narrowPad(Dense.cardPad, Dense.cardPadNarrow)
        val inset = contentPadding ?: if (banded) PaddingValues(start = HERO_CONTENT_START, top = pad, end = pad, bottom = pad) else PaddingValues(pad)
        val gap = Arrangement.spacedBy(contentGap)
        if (chevron && onClick != null) {
            Row(Modifier.fillMaxWidth().then(bandMod).padding(inset), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = gap, content = content)
                // The glyph points right; RTL flips it to point at the trailing edge.
                val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                PixelIcon(PixelIcons.chevronRight, null, Modifier.graphicsLayer { scaleX = if (rtl) -1f else 1f }, tint = c.onSurfaceVariant)
            }
        } else {
            Column(Modifier.fillMaxWidth().then(bandMod).padding(inset), verticalArrangement = gap, content = content)
        }
    }
}

/** Where a Hero card's content starts, from the card's outer edge: past the 5dp band. */
private val HERO_CONTENT_START = 18.dp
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
