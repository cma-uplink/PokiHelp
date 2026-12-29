package app.pokihelp.feature.teams.share

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import app.pokihelp.AppIdentity
import app.pokihelp.core.designsystem.PokiDarkColors
import app.pokihelp.core.designsystem.PokiDarkExtended
import app.pokihelp.core.designsystem.PokiLightColors
import app.pokihelp.core.designsystem.PokiLightExtended
import app.pokihelp.core.designsystem.art.DataOrbIcon
import app.pokihelp.core.designsystem.art.ItemIcons
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pokiTypeColors
import app.pokihelp.core.designsystem.spriteFrameFill
import app.pokihelp.core.qr.QrCode
import app.pokihelp.feature.settings.shortDisclaimer
import kotlin.math.ceil

/** The picture's colours, from the app's light (parchment) or dark (night) theme; the QR code is black on white in both. */
class CardPalette(val dark: Boolean) {
    private val scheme = if (dark) PokiDarkColors else PokiLightColors
    private val more = if (dark) PokiDarkExtended else PokiLightExtended
    val page: Color = scheme.background
    val edge: Color = scheme.outline
    val soft: Color = scheme.outlineVariant
    val panel: Color = more.raisedFill
    val badge: Color = more.cardFill
    val text: Color = scheme.onSurface
    val muted: Color = scheme.onSurfaceVariant
    val value: Color = more.value
    val track: Color = more.track
    val up: Color = more.success
    val down: Color = scheme.error

    /** The grade tile's fill, edge and letter. */
    fun tone(t: StatusTone): Triple<Color, Color, Color> = when (t) {
        StatusTone.GOOD -> Triple(more.successContainer, more.success, more.onSuccessContainer)
        StatusTone.WARN -> Triple(more.warningContainer, more.warning, more.onWarningContainer)
        StatusTone.BAD -> Triple(scheme.errorContainer, scheme.error, scheme.onErrorContainer)
        else -> Triple(more.cardFill, scheme.outline, scheme.onSurface)
    }
}

/** A drawn picture that needs no more than its ops. */
data class PlainCardPage(override val ops: List<CardOp>) : CardPage

/**
 * What every shared picture (team, tiers, Meta this week, Build around) is drawn with, so they have one look: the page, its header, its
 * footer and the parts in between. Ops go into [ops] in drawing order. All sizes are whole px, three to a dp of the design ([CardSpec.U]).
 */
internal class CardPen(val dark: Boolean, val measure: CardMeasure) {
    val s = CardSpec
    val pal = CardPalette(dark)
    private val types = pokiTypeColors(dark)
    val left = s.EDGE
    val right = s.WIDTH - s.EDGE
    val ops = mutableListOf<CardOp>(CardOp.Fill(CardRect(0, 0, s.WIDTH, s.HEIGHT), pal.page.toArgb()))

    fun w(t: String, style: CardText): Int = ceil(measure(t, style)).toInt()

    fun text(t: String, x: Int, y: Int, style: CardText, color: Color, scale: Float = 1f) {
        ops += CardOp.Text(t, x, y, style, color.toArgb(), scale)
    }

    /** [t] on one line in [max] px: as it is, else smaller, and only a name longer than that ends in "…". Its end stands at [x] with [end]. */
    fun line(t: String, x: Int, y: Int, max: Int, style: CardText, color: Color, end: Boolean = false) {
        val (shown, k) = fitLine(t, max.toFloat(), style, measure)
        text(shown, if (end) x - ceil(measure(shown, style) * k).toInt() else x, y, style, color, k)
    }

    /** [t] wrapped to [max] px in [style], at most [lines] lines. */
    fun wrapped(t: String, max: Int, style: CardText, lines: Int): List<String> {
        val fits = { x: String -> measure(x, style) }
        return capLines(wrap(t, max.toFloat(), fits), lines, max.toFloat(), fits)
    }

    fun rule(y: Int, x: Int = left, w: Int = right - left) { ops += CardOp.Fill(CardRect(x, y, w, s.LINE), pal.soft.toArgb()) }

    fun panel(r: CardRect) { ops += CardOp.Box(r, pal.panel.toArgb(), pal.soft.toArgb(), s.LINE, 4) }

    /** Sprite [member] in its [type]-tinted frame, with the type's line along the bottom; the silhouette when it didn't load. */
    fun sprite(r: CardRect, member: Int, type: String, shiny: Boolean = false, itemId: String? = null, itemMegaTypes: List<String>? = null) {
        val fill = spriteFrameFill(type, dark)
        ops += CardOp.Box(r, fill.toArgb(), pal.edge.toArgb(), s.LINE, 2)
        ops += CardOp.Fill(CardRect(r.x + 2 * s.LINE, r.bottom - 3 * s.LINE, r.w - 4 * s.LINE, 2 * s.LINE), types[type].chip.toArgb())
        ops += CardOp.Sprite(r, member, types[type].chip.copy(alpha = 0.8f).compositeOver(fill).toArgb())
        if (shiny) pixels(shinyArt(dark), r.x + 2 * s.LINE, r.y + 2 * s.LINE, 2)
        if (itemId != null) {
            val b = CardRect(r.right - 12 * s.U, r.bottom - 14 * s.U, 16 * s.U, 16 * s.U)
            ops += CardOp.Box(b, pal.badge.toArgb(), pal.edge.toArgb(), s.LINE, 2)
            pixels(ItemIcons.forItem(itemId, itemMegaTypes), b.x + (b.w - 32) / 2, b.y + (b.h - 32) / 2, 1, itemId)
        }
    }

    private fun pixels(v: androidx.compose.ui.graphics.vector.ImageVector, x: Int, y: Int, k: Int, itemId: String? = null) {
        val w = v.viewportWidth.toInt()
        val h = v.viewportHeight.toInt()
        ops += CardOp.Pixels(CardRect(x, y, w * k, h * k), w, h, vectorPixels(v), itemId)
    }

    /** A share's bar: [part] (0 to 1) of the groove [r]. */
    fun bar(r: CardRect, part: Float) {
        ops += CardOp.Fill(r, pal.track.toArgb())
        ops += CardOp.Fill(r.copy(w = (r.w * part.coerceIn(0f, 1f)).toInt()), pal.value.toArgb())
    }

    /** The small stepped arrow of a change, 7 cells wide, its middle at [cy]. */
    fun arrow(up: Boolean, x: Int, cy: Int, color: Color) {
        for (i in 0..3) ops += CardOp.Fill(CardRect(x + (3 - i) * s.LINE, cy + (if (up) i - 2 else 1 - i) * s.LINE, (2 * i + 1) * s.LINE, s.LINE), color.toArgb())
    }

    /** The 40 dp tile with a grade's letter, in its verdict colours. */
    fun grade(letter: String, tone: StatusTone, x: Int, y: Int) {
        val (fill, edge, ink) = pal.tone(tone)
        val side = GRADE
        ops += CardOp.Box(CardRect(x, y, side, side), fill.toArgb(), edge.toArgb(), s.LINE, 2)
        text(letter, x + (side - w(letter, CardText.Grade)) / 2, y + (side - CardText.Grade.lineHeight) / 2, CardText.Grade, ink)
    }

    /** A type's badge at ([x], [y]), 24 dp high; returns its right edge. */
    fun typeTag(type: String, x: Int, y: Int): Int {
        val c = types[type]
        val name = type.uppercase()
        val width = 5 * s.U + 48 + 6 * s.U + w(name, CardText.Tag) + 8 * s.U
        ops += CardOp.Box(CardRect(x, y, width, 24 * s.U), c.chip.toArgb(), c.rim.toArgb(), s.LINE, 2)
        ops += CardOp.Pixels(CardRect(x + 5 * s.U, y + 4 * s.U, 48, 48), CardSpec.GLYPH, CardSpec.GLYPH, typeGlyph(type))
        text(name, x + 11 * s.U + 48, y + (24 * s.U - CardText.Tag.lineHeight) / 2, CardText.Tag, c.onChip)
        return x + width
    }

    /**
     * The top of the page: [title] (at most two lines) with [sub] under it, a [grade] tile before them and a [score] ("82") with "of 100"
     * at the end. Returns its bottom.
     */
    fun header(title: String, sub: String?, grade: Pair<String, StatusTone>? = null, score: String? = null, gradeAtEnd: Boolean = false): Int {
        val top = s.EDGE
        val scoreW = if (score == null) 0 else maxOf(w(score, CardText.Title), w(OF_100, CardText.Cap))
        var end = right - scoreW
        if (score != null) {
            line(score, right, top, scoreW, CardText.Title, pal.text, end = true)
            line(OF_100, right, top + CardText.Title.lineHeight, scoreW, CardText.Cap, pal.muted, end = true)
            end -= 12 * s.U
        }
        var x = left
        if (grade != null) {
            if (gradeAtEnd) { grade(grade.first, grade.second, end - GRADE, top); end -= GRADE + 12 * s.U }
            else { grade(grade.first, grade.second, left, top); x += GRADE + 12 * s.U }
        }
        var y = top
        for (t in wrapped(title, end - x, CardText.Title, TITLE_MAX_LINES)) { text(t, x, y, CardText.Title, pal.text); y += CardText.Title.lineHeight }
        if (!sub.isNullOrBlank()) { line(sub, x, y, end - x, CardText.Cap, pal.muted); y += CardText.Cap.lineHeight }
        return if (grade != null) maxOf(y, top + GRADE) else y
    }

    /** What the foot of the page needs above its bottom edge, its line and the 8 dp under that included, with [notes] and a code [qrSide] px wide. */
    fun footerHeight(notes: List<String>, qrSide: Int = 0): Int = s.LINE + FOOT_PAD + maxOf(qrSide, footText(notes, qrSide).height)

    private class Foot(val notes: List<String>, val legal: List<String>, val height: Int)

    private fun footText(notes: List<String>, qrSide: Int): Foot {
        val max = right - left - if (qrSide > 0) qrSide + 12 * s.U else 0
        val n = notes.flatMap { wrapped(it, max, CardText.Cap, NOTE_LINES) }
        val legal = wrapped(shortDisclaimer(AppIdentity.APP_NAME), max, CardText.Legal, 9)
        return Foot(n, legal, ORB + 9 + (if (n.isEmpty()) 0 else n.size * CardText.Cap.lineHeight + 9) + legal.size * CardText.Legal.lineHeight)
    }

    /** The foot of the page: a line, the [code] with [cell] px a module, the Data orb with "Made with", the [notes] and the legal line. Returns the code's place. */
    fun footer(notes: List<String>, code: QrCode? = null, cell: Int = 0): CardRect? {
        val qrSide = if (code == null) 0 else cell * (code.size + 2 * s.QR_QUIET)
        val bottom = s.HEIGHT - s.EDGE
        rule(bottom - footerHeight(notes, qrSide))
        val qr = if (code == null) null else CardRect(left, bottom - qrSide, qrSide, qrSide)
        if (code != null && qr != null) ops += CardOp.Qr(qr, code, cell, Color.White.toArgb(), Color.Black.toArgb())
        val foot = footText(notes, qrSide)
        val x = if (qr == null) left else qr.right + 12 * s.U
        var y = bottom - foot.height
        // 16 dp, not the design's 20: at one px a cell the icon's pixels stay whole.
        ops += CardOp.Pixels(CardRect(x, y + (ORB - DataOrbIcon.SIZE) / 2, DataOrbIcon.SIZE, DataOrbIcon.SIZE), DataOrbIcon.SIZE, DataOrbIcon.SIZE, DataOrbIcon.ball)
        text(s.FOOTER, x + DataOrbIcon.SIZE + 6 * s.U, y + (ORB - CardText.Label.lineHeight) / 2, CardText.Label, pal.text)
        y += ORB + 9
        for (t in foot.notes) { text(t, x, y, CardText.Cap, pal.muted); y += CardText.Cap.lineHeight }
        if (foot.notes.isNotEmpty()) y += 9
        for (t in foot.legal) { text(t, x, y, CardText.Legal, pal.muted); y += CardText.Legal.lineHeight }
        return qr
    }

    companion object {
        const val GRADE = 40 * CardSpec.U
        const val ORB = 20 * CardSpec.U
        const val FOOT_PAD = 8 * CardSpec.U
        const val OF_100 = "of 100"
        private const val NOTE_LINES = 3
    }
}
