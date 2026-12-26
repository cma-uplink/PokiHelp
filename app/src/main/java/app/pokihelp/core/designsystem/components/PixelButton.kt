package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.narrowPad
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.pokiType
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.offset
import app.pokihelp.core.designsystem.rememberPixelPressed
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.slabInsets
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.semantics.disabled
import androidx.compose.material3.ColorScheme
import app.pokihelp.core.designsystem.PokiExtendedColors
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pokiColors
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import app.pokihelp.core.designsystem.PixelCornerShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.WardekoIcons
import app.pokihelp.core.designsystem.selection

enum class PixelButtonStyle { Primary, Secondary }

/** Regular is 48dp; Compact (card headers, wardeko.css .btn.sm) is 40dp with tighter padding. Both are minimums. */
enum class PixelButtonSize { Regular, Compact }

/** Fill, label ink and edge of a button. Disabled is a quiet neutral tile, never a faded gold. */
data class ButtonColors(val fill: Color, val ink: Color, val border: Color)

fun buttonColors(style: PixelButtonStyle, enabled: Boolean, scheme: ColorScheme, ext: PokiExtendedColors): ButtonColors = when {
    !enabled -> ButtonColors(scheme.surfaceContainerHigh, scheme.onSurfaceVariant, scheme.outlineVariant)
    style == PixelButtonStyle.Primary -> ButtonColors(scheme.primaryContainer, scheme.onPrimaryContainer, scheme.outline)
    else -> ButtonColors(ext.raisedFill, scheme.onSurface, scheme.outline)
}

/** What TalkBack hears: the label, plus why it is disabled when we know. */
internal fun buttonSpokenLabel(spoken: String, enabled: Boolean, disabledReason: String?): String =
    if (!enabled && disabledReason != null) "$spoken. $disabledReason" else spoken

/**
 * The 2dp edge of a gold selection: the ink on gold, so it shows on the fill in both themes. Kept for screens that still draw a
 * gold selection; shared controls use the ink selection and [SelectedNotch] (UI audit A1).
 */
@Composable
internal fun BoxScope.SelectedEdge(shape: PixelCornerShape) {
    Box(Modifier.matchParentSize().pixelBorder(width = 2.dp, color = MaterialTheme.colorScheme.onPrimaryContainer, shape = shape))
}

/** The leading icon: a registry (16-px-grid) icon draws at [AppIconSize.button]; a one-colour utility glyph stays [Dense.glyph]. */
internal fun buttonIconSize(icon: ImageVector): Dp = if (WardekoIcons.all.any { it === icon }) AppIconSize.button else Dense.glyph

/**
 * Index of the first label (longest first) whose one-line width fits [roomPx]; the last (shortest) when none does,
 * which then wraps at spaces.
 */
internal fun pickButtonLabel(widthsPx: List<Int>, roomPx: Int): Int = firstFitting(widthsPx, roomPx).let { if (it >= 0) it else widthsPx.lastIndex }

/**
 * Primary = gold primaryContainer, secondary = raisedFill; c4, 2dp slab (Low), at least 48dp tall (40dp [PixelButtonSize.Compact]; Pro mode 36dp).
 * [shorter] are fallback wordings, longest first: the first label (of [text] then [shorter]) that fits on one line is
 * shown, so a word never breaks; TalkBack always hears [spokenText] ([text] unless given, e.g. "Change Garchomp" for a
 * "Change" button). Without a fit the label wraps at spaces. Disabled is a neutral tile (see [buttonColors]); with
 * [disabledReason] the reason shows as a caption under it and is spoken after the label.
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
    disabledReason: String? = null,
    size: PixelButtonSize = PixelButtonSize.Regular,
    feedback: Feedback? = Feedback.Tap, // Success for an action that changes the team at once (Apply, Autofill, Fit team)
) {
    val colors = buttonColors(style, enabled, MaterialTheme.colorScheme, MaterialTheme.pokiColors)
    val compact = size == PixelButtonSize.Compact
    val dense = LocalDenseTokens.current
    val padH = if (compact) narrowPad(10.dp, 8.dp) else narrowPad(14.dp, 10.dp)
    val gap = if (compact) 6.dp else 8.dp
    val tile = if (compact) minOf(dense.buttonTile, Dense.buttonCompact) else dense.buttonTile
    val iconSize = icon?.let { buttonIconSize(it) } ?: Dense.glyph
    val reason = disabledReason?.takeIf { !enabled }
    val spoken = buttonSpokenLabel(spokenText, enabled, disabledReason)
    // Buttons in one [LabelGroup] row share its face; alone, each decides by its own label.
    val groupPixel = LocalLabelGroupPixel.current
    // The tile stays "enabled" for drawing (no 45% fade); the click is withheld and the semantics say disabled.
    @Composable
    fun Tile(m: Modifier) = PixelSurface(
        m.then(if (enabled) Modifier else Modifier.semantics(mergeDescendants = true) { role = Role.Button; disabled() }),
        shape = PixelShapes.c4, color = colors.fill, contentColor = colors.ink, border = colors.border,
        shadow = if (enabled) 2.dp else 0.dp, onClick = if (enabled) onClick else null, pressed = pressed && enabled, tileHeight = tile,
        feedback = feedback,
    ) {
        @Composable
        fun Label(label: String) = Row(
            Modifier.align(Alignment.Center).padding(horizontal = padH, vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) PixelIcon(icon, null, size = iconSize)
            PixelText(label, style = MaterialTheme.pokiType.label.forLabel(label, groupPixel), maxLines = maxLines, spokenText = spoken)
        }
        if (shorter.isEmpty()) Label(text)
        else {
            val measurer = rememberTextMeasurer()
            val labelStyle = MaterialTheme.pokiType.label
            val density = LocalDensity.current
            val labels = remember(text, shorter) { listOf(text) + shorter }
            // Each label is measured in the face it will be drawn in (long ones fall back to Inter).
            val widths = remember(labels, labelStyle, measurer, groupPixel) { labels.map { measurer.measure(it, labelStyle.forLabel(it, groupPixel), softWrap = false, maxLines = 1).size.width } }
            BoxWithConstraints(Modifier.align(Alignment.Center)) {
                // Room for the words: tile width less the side padding and the icon with its gap.
                val chromePx = with(density) { (padH * 2 + if (icon != null) iconSize + gap else 0.dp).roundToPx() }
                val room = if (constraints.hasBoundedWidth) constraints.maxWidth - chromePx else Int.MAX_VALUE
                Label(labels[pickButtonLabel(widths, room)])
            }
        }
    }
    // A button that can carry a reason is always a column (full width), so it never jumps when it enables.
    if (disabledReason == null) Tile(modifier)
    else Column(modifier) {
        Tile(Modifier.fillMaxWidth())
        if (reason != null) PixelText(reason, Modifier.padding(top = Spacing.xs), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, spokenText = "")
    }
}

/**
 * 48dp (Pro 36dp) c4 tile, 24dp glyph, 2dp slab depth (Low). Selected = the selection ink with a corner notch (UI audit A1);
 * the default tile is neutral. A close or dismiss cross ([PixelIcons.cross]) is drawn as the ink [PixelIcons.close] (A7: red
 * is only for destructive actions, which are labelled buttons or sheet rows, never a bare cross).
 * [feedback] fires once per click on both the boxed tile and the bar glyph; null when the caller fires its own (a toggle).
 */
@Composable
fun PixelIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    pressed: Boolean = false,
    container: Color = MaterialTheme.pokiColors.tileFill,
    boxed: Boolean = true,
    feedback: Feedback? = Feedback.Tap,
) {
    val glyph = closeGlyph(icon)
    val pick = MaterialTheme.selection
    if (!boxed) { // the design's "Icon, bar": no tile, the glyph centred in the 48dp target
        val bar = MaterialTheme.colorScheme
        val interaction = remember { MutableInteractionSource() }
        val down = pressed || rememberPixelPressed(interaction)
        // Same Tap the boxed tile gets from PixelSurface: through rememberFeedback, so the Haptics/Sounds settings apply.
        val fire = rememberFeedback()
        // Selected: the selection fill and notch of the boxed tile. Pressed: the glyph drops by the slab edge, as boxed content does.
        Box(
            modifier.size(48.dp).clickable(interaction, indication = null, enabled = enabled, role = Role.Button) { feedback?.let(fire); onClick() }
                .semantics { this.contentDescription = contentDescription; if (selected) this.selected = true }
                .then(if (selected) Modifier.background(pick.fill, PixelShapes.c4) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) SelectedNotch(pick.notch)
            // Disabled bar glyph (UI audit A7, e.g. Undo with nothing to undo): the faint glyph at 38%, no box; a coloured glyph keeps only that alpha.
            val ink = if (!enabled) bar.onSurface.copy(alpha = 0.38f) else if (selected) pick.content else LocalContentColor.current
            Box(Modifier.offset(y = slabInsets(raised = true, pressed = down && enabled).shift)) { PixelIcon(glyph, null, size = Dense.glyphButton, tint = ink) }
        }
        return
    }
    val c = MaterialTheme.colorScheme
    PixelSurface(
        // Selected only when it is: an always-set false reads as "not checked" on Back, Close and Clear.
        modifier.semantics { this.contentDescription = contentDescription; if (selected) this.selected = true },
        shape = PixelShapes.c4, color = if (selected) pick.fill else container,
        contentColor = if (selected) pick.content else c.onSurface,
        shadow = 2.dp, onClick = onClick, enabled = enabled, pressed = pressed, feedback = feedback,
        tileHeight = LocalDenseTokens.current.iconTile, tileWidth = LocalDenseTokens.current.iconTile,
    ) {
        if (selected && enabled) SelectedNotch(pick.notch)
        Box(Modifier.align(Alignment.Center)) { PixelIcon(glyph, null, size = Dense.glyphButton) }
    }
}

/** A bare icon button's cross is a dismiss, so it draws as the ink [PixelIcons.close]; every other glyph is unchanged. */
internal fun closeGlyph(icon: ImageVector): ImageVector = if (icon === PixelIcons.cross) PixelIcons.close else icon

@Composable
internal fun PixelButtonSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PixelButton("Primary", {}, icon = PixelIcons.check)
        PixelButton("Pressed", {}, pressed = true)
        PixelButton("Disabled", {}, enabled = false)
        PixelButton("Secondary", {}, style = PixelButtonStyle.Secondary)
        PixelButton("Compact", {}, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact)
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
