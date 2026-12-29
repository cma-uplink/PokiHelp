package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.PixelCornerShape
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiExtendedColors
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyph
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.disabledLook
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.rememberPixelPressed
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.designsystem.slabInsets

/** Primary is the one gold action of a screen, Secondary every other one, Delete a plain button whose icon and label are in the problem colour. */
enum class PixelButtonStyle { Primary, Secondary, Delete }

/** Regular is 48dp; Compact (card headers, wardeko.css .btn.sm) is 40dp with tighter padding. Both are minimums. */
enum class PixelButtonSize { Regular, Compact }

/** Fill, label ink and edge of a button. Disabled is a quiet neutral tile, never a faded gold. */
data class ButtonColors(val fill: Color, val ink: Color, val border: Color)

fun buttonColors(style: PixelButtonStyle, enabled: Boolean, scheme: ColorScheme, ext: PokiExtendedColors): ButtonColors = when {
    !enabled -> disabledLook(scheme).let { ButtonColors(it.fill, it.content, it.border) }
    style == PixelButtonStyle.Primary -> ButtonColors(scheme.primaryContainer, scheme.onPrimaryContainer, scheme.outline)
    style == PixelButtonStyle.Delete -> ButtonColors(ext.raisedFill, scheme.error, scheme.outline)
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

/**
 * Index of the first label (longest first) whose one-line width fits [roomPx]; the last (shortest) when none does,
 * which then wraps at spaces.
 */
internal fun pickButtonLabel(widthsPx: List<Int>, roomPx: Int): Int = firstFitting(widthsPx, roomPx).let { if (it >= 0) it else widthsPx.lastIndex }

/** The room of a button's icon: a 16dp glyph in a 20dp column. */
private val ICON_COLUMN = 20.dp
private val ICON_GAP = 8.dp
/** The same in a tight button. */
private val TIGHT_ICON = 10.dp

/** The same with a side padding of its own ([PixelButton]'s pad). */
private val TIGHT_ICON_COLUMN = 16.dp
private val TIGHT_GAP = 6.dp

/**
 * c4, a 3dp step, at least 48dp tall (40dp [PixelButtonSize.Compact]; Pro mode 36dp), 16dp of side padding (12dp compact); see [PixelButtonStyle].
 * [shorter] are fallback wordings, longest first: the first label (of [text] then [shorter]) that fits on one line is
 * shown, so a word never breaks; TalkBack always hears [spokenText] ([text] unless given, e.g. "Change Garchomp" for a
 * "Change" button). Without a fit the label wraps at spaces. Disabled is a neutral tile (see [buttonColors]); with
 * [disabledReason] the reason shows as a caption under it and is spoken after the label.
 * [loading]: three dots take the icon's place, the width stays what it was and taps do nothing; a button without an icon shows them
 * before its label, or before the first of [shorter] that leaves room for them ("Try again" becomes dots and "Try"). It grows only when
 * no wording leaves room, and shows the dots alone when it cannot grow.
 * [pad]: the design's tight form for several buttons on one line: this side padding, and 6dp from the words to the icon or the
 * chevron. [opensList] draws "▾" after the words: the button opens a menu or a list.
 */
@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PixelButtonStyle = PixelButtonStyle.Primary,
    icon: ImageVector? = if (style == PixelButtonStyle.Delete) Glyphs.trash.icon else null,
    enabled: Boolean = true,
    pressed: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
    shorter: List<String> = emptyList(),
    spokenText: String = text,
    disabledReason: String? = null,
    size: PixelButtonSize = PixelButtonSize.Regular,
    loading: Boolean = false,
    feedback: Feedback? = Feedback.Tap, // Success for an action that changes the team at once (Apply, Autofill, Fit team)
    pad: Dp? = null,
    opensList: Boolean = false,
    tight: Boolean = false, // 10dp of side padding and the icon at its own width with a 6dp gap, for a button that shares its line with text
) {
    val colors = buttonColors(style, enabled, MaterialTheme.colorScheme, MaterialTheme.pokiColors)
    val compact = size == PixelButtonSize.Compact
    val dense = LocalDenseTokens.current
    val padH = pad ?: if (tight) 10.dp else if (compact) narrowPad(12.dp, 8.dp) else narrowPad(16.dp, 10.dp)
    val iconRoom = if (tight) TIGHT_ICON else if (pad != null) TIGHT_ICON_COLUMN else ICON_COLUMN
    val iconGap = if (tight || pad != null) TIGHT_GAP else ICON_GAP
    val tile = if (compact) minOf(dense.buttonTile, Dense.buttonCompact) else dense.buttonTile
    val reason = disabledReason?.takeIf { !enabled }
    val spoken = buttonSpokenLabel(spokenText, enabled, disabledReason)
    // Buttons in one [LabelGroup] row share its face; alone, each decides by its own label.
    val groupPixel = LocalLabelGroupPixel.current
    val live = enabled && !loading
    // The tile stays "enabled" for drawing (it is its own quiet tile); the click is withheld and the semantics say disabled.
    val given = remember { BooleanArray(1) } // whether the tile's width comes from outside (weight, fillMaxWidth); written and read while measuring
    @Composable
    fun Tile(m: Modifier) = PixelSurface(
        m.layout { tile, k -> given[0] = k.hasFixedWidth; tile.measure(k).let { layout(it.width, it.height) { it.place(0, 0) } } }.then(if (live) Modifier else Modifier.semantics(mergeDescendants = true) { role = Role.Button; disabled(); if (loading) stateDescription = "Loading" }),
        shape = PixelShapes.c4, color = colors.fill, contentColor = colors.ink, border = colors.border,
        shadow = if (enabled) 2.dp else 0.dp, onClick = if (live) onClick else null, pressed = pressed && enabled, tileHeight = tile,
        feedback = feedback,
    ) {
        @Composable
        fun Label(label: String, lead: (@Composable () -> Unit)?) = Row(horizontalArrangement = Arrangement.spacedBy(iconGap), verticalAlignment = Alignment.CenterVertically) {
            if (label.isEmpty()) { // the dots alone
                Box(Modifier.semantics { contentDescription = spoken }) { lead?.invoke() }
                return@Row
            }
            lead?.invoke()
            // With an arrow behind it, words that wrap leave the arrow its room.
            PixelText(label, if (opensList) Modifier.weight(1f, fill = false) else Modifier, style = MaterialTheme.pokiType.label.forLabel(label, groupPixel).copy(textAlign = TextAlign.Center), maxLines = maxLines, spokenText = spoken)
            if (opensList) PixelGlyph(Glyphs.chevronDown)
        }
        @Composable
        fun Face(label: String) {
            val rest: @Composable () -> Unit = {
                Label(label, icon?.let { { if (loading) LoadingDots() else if (it === Glyphs.external.icon) LinkGlyph(colors.ink, quiet = style == PixelButtonStyle.Secondary && enabled) else Box(if (tight) Modifier.drawnSize(iconRoom, Dense.glyph) else Modifier.width(iconRoom), contentAlignment = Alignment.Center) { PixelIcon(it, null, size = Dense.glyph, fine = false) } } })
            }
            // A disabled tile has no step; its words stay where they were on the one that has.
            val face = Modifier.align(Alignment.Center).padding(bottom = if (enabled) 0.dp else 3.dp).padding(horizontal = padH, vertical = Spacing.xs)
            val words = listOf(label) + shorter.drop(shorter.indexOf(label) + 1)
            if (loading && icon == null) LoadingFace(face, { given[0] }, rest, words.map { w -> { Label(w) { LoadingDots() } } }, { LoadingDots() }) else Box(face) { rest() }
        }
        if (shorter.isEmpty()) Face(text)
        else {
            val measurer = rememberTextMeasurer()
            val labelStyle = MaterialTheme.pokiType.label
            val density = LocalDensity.current
            val labels = remember(text, shorter) { listOf(text) + shorter }
            // Each label is measured in the face it will be drawn in (long ones fall back to Inter).
            val widths = remember(labels, labelStyle, measurer, groupPixel) { labels.map { measurer.measure(it, labelStyle.forLabel(it, groupPixel), softWrap = false, maxLines = 1).size.width } }
            BoxWithConstraints(Modifier.align(Alignment.Center)) {
                // Room for the words: tile width less the side padding and the icon with its gap.
                val chromePx = with(density) { (padH * 2 + (if (icon != null) iconRoom + iconGap else 0.dp) + if (opensList) iconGap + Glyphs.chevronDown.width.dp else 0.dp).roundToPx() }
                val room = if (constraints.hasBoundedWidth) constraints.maxWidth - chromePx else Int.MAX_VALUE
                Face(labels[pickButtonLabel(widths, room)])
            }
        }
    }
    // A button that can carry a reason is always a column (full width), so it never jumps when it enables.
    if (disabledReason == null) Tile(modifier)
    else Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Tile(Modifier.fillMaxWidth())
        if (reason != null) PixelText(
            reason, Modifier.padding(top = 6.dp), style = MaterialTheme.pokiType.caption.copy(textAlign = TextAlign.Center),
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, spokenText = "",
        )
    }
}

/** The mark of a button that opens the browser: its own 13dp size without a column, quieter than the label on a plain button. */
@Composable
private fun LinkGlyph(ink: Color, quiet: Boolean) = PixelGlyph(Glyphs.external, 13.dp, tint = if (quiet) MaterialTheme.colorScheme.onSurfaceVariant else ink)

/** A loading button without an icon: as wide as its [rest] face, showing the first of [withLabel] that fits it. When none does it takes the width the last one needs, and only without that room shows [dots] alone. */
@Composable
private fun LoadingFace(modifier: Modifier, widthGiven: () -> Boolean, rest: @Composable () -> Unit, withLabel: List<@Composable () -> Unit>, dots: @Composable () -> Unit) = Layout(
    listOf({ Box(Modifier.clearAndSetSemantics {}) { rest() } }, { withLabel.forEach { w -> Box { w() } } }, { Box(contentAlignment = Alignment.Center) { dots() } }), modifier,
) { (restM, labelM, dotsM), k ->
    val loose = k.copy(minWidth = 0, minHeight = 0)
    val r = restM.first().measure(loose)
    // A tile whose width is given has all of it for the dots and the words; any other keeps the width it had.
    val need = labelM.last().maxIntrinsicWidth(loose.maxHeight)
    // A tight tile lets the words use half of its side padding before they go.
    val spare = 2 * Spacing.sm.roundToPx()
    val tight = need > k.maxWidth && need <= k.maxWidth + spare
    val room = if (k.hasBoundedWidth && (widthGiven() || tight)) k.maxWidth else if (need <= k.maxWidth) maxOf(r.width, need) else r.width
    val most = if (widthGiven() || tight) room + spare else room
    val fits = labelM.firstOrNull { it.maxIntrinsicWidth(loose.maxHeight) <= most }
    val shown = (fits ?: dotsM.first()).measure(loose.copy(maxWidth = most))
    layout(room, maxOf(r.height, shown.height)) { shown.placeRelative((room - shown.width) / 2, (maxOf(r.height, shown.height) - shown.height) / 2) }
}

/**
 * 48dp (Pro 36dp) c4 tile with a 3dp step, or no tile at all ([boxed] false, the design's form for bars). Selected = the selection ink with a corner notch (UI audit A1);
 * the default tile is neutral. A close or dismiss cross ([PixelIcons.cross]) is drawn as the ink [PixelIcons.close] (A7: red
 * is only for destructive actions, which are labelled buttons or sheet rows, never a bare cross).
 * [iconSize] is the glyph's height without a tile: 24dp in bars, 16dp beside a line of text.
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
    iconSize: Dp = Dense.glyphButton, // the drawing (16dp for the cross at the end of a list row); the tile and its target keep their size
) {
    val glyph = closeGlyph(icon)
    val pick = MaterialTheme.selection
    if (!boxed) { // the design's "Icon, bar": no tile, the glyph centred in the 48dp target
        val bar = MaterialTheme.colorScheme
        val interaction = remember { MutableInteractionSource() }
        val down = pressed || rememberPixelPressed(interaction)
        // Same Tap the boxed tile gets from PixelSurface: through rememberFeedback, so the Haptics/Sounds settings apply.
        val fire = rememberFeedback()
        // On: a 40dp tile in the selection ink with its notch. Disabled: the whole glyph at 40%. Pressed: the glyph drops by the slab edge, as boxed content does.
        Box(
            modifier.size(48.dp).clickable(interaction, indication = null, enabled = enabled, role = Role.Button) { feedback?.let(fire); onClick() }
                .semantics { this.contentDescription = contentDescription; if (selected) this.selected = true }
                .graphicsLayer { alpha = if (enabled) 1f else DISABLED_ALPHA },
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(40.dp).background(pick.fill, PixelShapes.c4)) { SelectedNotch(pick.notch) }
            val ink = if (selected) pick.content else LocalContentColor.current
            Box(Modifier.offset(y = slabInsets(raised = true, pressed = down && enabled).shift)) { BarGlyph(glyph, if (selected) AppIconSize.tile else iconSize, ink, onTile = selected) }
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
        Box(Modifier.align(Alignment.Center)) { BarGlyph(glyph, iconSize) }
    }
}

/** The bar glyphs the design draws at a size of their own, and their height: Back 18, Search 22, Close 20, "?" 22, the bell 21, the gear 22, a card's small cross and Share as image 12; at most [ON_TILE] on an ink tile. */
private val BAR_GLYPHS: List<Triple<ImageVector, Glyph, Dp>> by lazy {
    listOf(Triple(PixelIcons.back, Glyphs.back, 18.dp), Triple(PixelIcons.search, Glyphs.search, 22.dp), Triple(PixelIcons.close, Glyphs.close, 20.dp), Triple(HelpGlyph.question, Glyphs.help, 22.dp),
        Triple(PixelIcons.bell, Glyphs.bell, 21.dp), Triple(Glyphs.gear.icon, Glyphs.gear, 22.dp), Triple(Glyphs.clear.icon, Glyphs.clear, 12.dp),
        Triple(Glyphs.picture.icon, Glyphs.picture, 12.dp))
}

private val ON_TILE = 20.dp

/** The glyph of an icon button, in a [box] of 24dp: the design's exact size where it has one ([BAR_GLYPHS]), else the icon's own. Decorative. */
@Composable
internal fun BarGlyph(icon: ImageVector, box: Dp = Dense.glyphButton, tint: Color = LocalContentColor.current, onTile: Boolean = false) {
    val drawn = BAR_GLYPHS.firstOrNull { it.first === icon }
    if (drawn == null) PixelIcon(icon, null, size = box, tint = tint, fine = box != Dense.glyph) // at 16dp the 16-grid drawing, as the design has it
    else Box(Modifier.size(box), contentAlignment = Alignment.Center) { PixelGlyph(drawn.second, if (onTile) minOf(drawn.third, ON_TILE) else minOf(drawn.third, box), tint = tint) }
}

/** A disabled bar glyph (Undo with nothing to undo). */
internal const val DISABLED_ALPHA = 0.4f

/** A bare icon button's cross is a dismiss, so it draws as the ink [PixelIcons.close]; every other glyph is unchanged. */
internal fun closeGlyph(icon: ImageVector): ImageVector = if (icon === PixelIcons.cross) PixelIcons.close else icon
