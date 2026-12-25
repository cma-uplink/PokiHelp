package app.pokihelp.feature.teams.share

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import app.pokihelp.core.designsystem.PokiDarkExtended
import app.pokihelp.core.designsystem.PokiLightExtended
import app.pokihelp.core.designsystem.pokiTypeColors
import app.pokihelp.core.designsystem.spriteFrameFill
import kotlin.math.ceil

/** A drawn card that isn't the team card (Meta this week, Built around): its size and ops. */
data class PlainCardPage(override val width: Int, override val height: Int, override val ops: List<CardOp>) : CardPage

/**
 * What the Meta this week and Built around cards draw with: the team card's palette, frames, header and footer, so every card
 * the app shares has one look. Ops go into [ops] in drawing order; [finish] adds the footer and the card's own edge.
 */
internal class CardPen(val dark: Boolean, val measure: CardMeasure) {
    val s = CardSpec
    val pal = cardPalette(dark)
    val types = pokiTypeColors(dark)
    /** Index 0 is the card's own edge, sized by [finish] once the height is known. */
    val ops = mutableListOf<CardOp>(CardOp.Box(CardRect(0, 0, 0, 0), 0, 0, 0))
    /** A rise: the app's success green (as the Movers rows say it); a fall uses [CardPalette.down]. */
    val rise: Color = if (dark) PokiDarkExtended.success else PokiLightExtended.success
    /** A plain panel's fill: the app's card fill. */
    val cardFill: Color = if (dark) PokiDarkExtended.cardFill else PokiLightExtended.cardFill

    fun w(t: String, style: CardText): Float = measure(t, style)
    fun cw(t: String, style: CardText): Int = ceil(measure(t, style)).toInt()

    fun text(t: String, x: Int, y: Int, style: CardText, color: Color) {
        ops += CardOp.Text(t, x, y, style, color.toArgb())
    }

    /** [t] on one line in [maxPx] at ([x], [y]): the [big] face, else the label face, else cut with "…". Returns the face used. */
    fun oneLine(t: String, x: Int, y: Int, maxPx: Int, color: Color, big: CardText = CardText.Name): CardText {
        val (shown, style) = fitOneLine(t, maxPx.toFloat(), measure, big)
        text(shown, x, y, style, color)
        return style
    }

    /** [t] wrapped to [maxPx] in the label face, at most [max] lines (a cut last line ends in "…"). */
    fun labelLines(t: String, maxPx: Int, max: Int): List<String> {
        val fits = { x: String -> measure(x, CardText.Label) }
        return capLines(wrap(t, maxPx.toFloat(), fits), max, maxPx.toFloat(), fits)
    }

    /** A panel: the stepped frame with its hard shadow. */
    fun panel(r: CardRect, fill: Color) {
        ops += CardOp.Box(r, fill.toArgb(), pal.edge.toArgb(), s.BORDER, s.SHADOW, pal.shadow.toArgb())
    }

    /** A small framed tile (the grade). */
    fun tile(r: CardRect, fill: Color) {
        ops += CardOp.Box(r, fill.toArgb(), pal.edge.toArgb(), s.FRAME)
    }

    /** Sprite [member] in its [type]-tinted frame [r]; the silhouette when it didn't load. */
    fun sprite(r: CardRect, member: Int, type: String) {
        val frameFill = spriteFrameFill(type, dark)
        ops += CardOp.Box(r, frameFill.toArgb(), pal.edge.toArgb(), s.FRAME)
        ops += CardOp.Sprite(r, member, types[type].onTint.copy(alpha = 0.45f).compositeOver(frameFill).toArgb())
    }

    fun header(title: String, sub: String?): CardRect = cardHeader(ops, pal, measure, title, sub)

    /** The footer from [top] (no QR), then the card's edge round everything. */
    fun finish(top: Int): PlainCardPage {
        val (_, height) = cardFooter(ops, pal, measure, top, null)
        ops[0] = CardOp.Box(CardRect(0, 0, s.WIDTH, height), pal.page.toArgb(), pal.edge.toArgb(), s.BORDER)
        return PlainCardPage(s.WIDTH, height, ops.toList())
    }
}
