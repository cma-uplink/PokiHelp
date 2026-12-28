package app.pokihelp.feature.teams.brainui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.brain.AnchorProfile
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.share.CardMeasure
import app.pokihelp.feature.teams.share.CardOp
import app.pokihelp.feature.teams.share.CardPage
import app.pokihelp.feature.teams.share.CardPen
import app.pokihelp.feature.teams.share.CardRect
import app.pokihelp.feature.teams.share.CardSprite
import app.pokihelp.feature.teams.share.CardText
import app.pokihelp.feature.teams.share.fitOneLine
import app.pokihelp.feature.teams.share.panelFill
import app.pokihelp.feature.teams.share.renderCard

/** Wisp idea 16: a Best 6 result with an anchor shares as this card ("Share", a secondary action; Save team stays gold). */
internal const val AROUND_SHARE = "Share"
internal const val AROUND_STRENGTHS = "What it brings"
internal const val AROUND_STRENGTHS_MAX = 3

/** One Pokémon on the card; [line] is a partner's first reason (null when it has none), never more than one line. */
data class AroundMember(val name: String, val spriteId: String, val type: String, val types: List<String>, val shiny: Boolean, val line: String?)

/** "Built around <Name>" ([title]), the anchor, its strengths (at most three), the five partners and the grade. */
data class AroundCardContent(
    val title: String, val sub: String, val anchor: AroundMember, val strengths: List<String>, val partners: List<AroundMember>,
    val grade: String, val gradeLine: String?,
) {
    /** In drawing order: a sprite op's index points here. */
    val members: List<AroundMember> get() = listOf(anchor) + partners
}

/**
 * The card for [team] built around [anchorName] (the engine keeps the anchor in slot 0). Each partner keeps the first of the
 * reasons its member card shows (why it suits the anchor first). The grade is "B" and "68 of 100". [profile]'s strengths join
 * when it is in hand; a chosen [role] ("Sweep late") ends the line under the title. Null when the anchor's species is unknown.
 */
internal fun aroundCardContent(team: BestTeam, data: GameData, anchorName: String, profile: AnchorProfile?, sub: String, role: AnchorRole = AnchorRole.AUTO): AroundCardContent? {
    val members = team.members.sortedBy { it.slotIndex }
    fun member(index: Int, line: String?): AroundMember? {
        val slot = team.slots.getOrNull(index) ?: return null
        val sp = slot.speciesId?.let(data.speciesById::get) ?: return null
        return AroundMember(displayName(sp), sp.spriteId, sp.types.first(), sp.types, slot.shiny, line)
    }
    val anchor = member(0, null) ?: return null
    val partners = members.filter { it.slotIndex != 0 }.mapNotNull { pick ->
        member(pick.slotIndex, memberReasons(pick, max = 1).firstOrNull()?.text)
    }
    val view = gradeView(team.score)
    val (score, grade) = gradeTitle(view)
    return AroundCardContent(
        builtAroundName(anchorName), if (role == AnchorRole.AUTO) sub else "$sub · ${role.label}", anchor, profile?.strengths.orEmpty().take(AROUND_STRENGTHS_MAX).map { it.text }, partners,
        view.square, if (grade != null) score else null,
    )
}

/** Card geometry beyond [app.pokihelp.feature.teams.share.CardSpec]. */
object AroundSpec {
    const val ANCHOR_SPRITE = 192 // gen5 at 2x: the anchor big
    const val SPRITE = 96 // gen5 at 1x for a partner
    const val GRADE_W = 168
}

/** The drawn card, with the anchor's panel, the grade tile and each partner's panel (for the tests). */
data class AroundLayout(
    override val width: Int, override val height: Int, override val ops: List<CardOp>, val anchor: CardRect, val grade: CardRect, val partners: List<CardRect>,
) : CardPage

/**
 * Header ("Built around <Name>", the format and date), the anchor's panel (its sprite big, name, types and strengths, the grade
 * tile at the end), then one panel a partner (sprite, name, its first reason), and the "Made with" footer. Every line is one
 * line: names shrink to the label face, then "…"; reasons and strengths end in "…".
 */
internal fun aroundCardLayout(card: AroundCardContent, dark: Boolean, measure: CardMeasure): AroundLayout {
    val pen = CardPen(dark, measure)
    val s = pen.s
    val a = AroundSpec
    val header = pen.header(card.title, card.sub)
    var y = header.bottom + s.SHADOW + s.GAP
    val inset = s.BORDER + s.PAD
    val nameLh = CardText.Name.lineHeight
    val lh = CardText.Label.lineHeight
    val fullW = s.WIDTH - 2 * s.MARGIN
    val iw = fullW - 2 * inset

    // The anchor: sprite, then name, types and strengths, then the grade tile.
    val strengthLines = if (card.strengths.isEmpty()) 0 else 1 + card.strengths.size
    val midH = nameLh + 4 + lh + (if (strengthLines > 0) 8 + strengthLines * lh else 0)
    val topH = maxOf(a.ANCHOR_SPRITE, midH)
    val anchorBox = CardRect(s.MARGIN, y, fullW, 2 * inset + topH)
    pen.panel(anchorBox, panelFill(card.anchor.type, dark))
    val ix = anchorBox.x + inset
    val iy = anchorBox.y + inset
    pen.sprite(CardRect(ix, iy + (topH - a.ANCHOR_SPRITE) / 2, a.ANCHOR_SPRITE, a.ANCHOR_SPRITE), 0, card.anchor.type)
    val gradeBox = CardRect(ix + iw - a.GRADE_W, iy + (topH - a.ANCHOR_SPRITE) / 2, a.GRADE_W, a.ANCHOR_SPRITE)
    pen.tile(gradeBox, pen.cardFill)
    val gradeInner = a.GRADE_W - 2 * s.FRAME - 2 * s.PAD
    val gradeH = lh + CardText.Title.lineHeight + (if (card.gradeLine != null) lh else 0)
    var gy = gradeBox.y + (gradeBox.h - gradeH) / 2
    fun centred(t: String, style: CardText, color: Color) {
        val (shown, used) = fitOneLine(t, gradeInner.toFloat(), measure, style)
        pen.text(shown, gradeBox.x + (gradeBox.w - pen.cw(shown, used)) / 2, gy, used, color)
    }
    centred("Grade", CardText.Label, pen.pal.muted); gy += lh
    centred(card.grade, CardText.Title, pen.pal.text); gy += CardText.Title.lineHeight
    card.gradeLine?.let { centred(it, CardText.Label, pen.pal.text) }
    val tx = ix + a.ANCHOR_SPRITE + s.PAD
    val room = gradeBox.x - s.PAD - tx
    var ty = iy + (topH - midH) / 2
    pen.oneLine(card.anchor.name, tx, ty, room, pen.pal.text); ty += nameLh + 4
    pen.oneLine(card.anchor.types.joinToString(" · "), tx, ty, room, pen.pal.muted, big = CardText.Label); ty += lh
    if (card.strengths.isNotEmpty()) {
        ty += 8
        pen.oneLine(AROUND_STRENGTHS, tx, ty, room, pen.pal.muted, big = CardText.Label); ty += lh
        for (t in card.strengths) { pen.oneLine(t, tx, ty, room, pen.pal.text, big = CardText.Label); ty += lh }
    }
    y = anchorBox.bottom + s.SHADOW + s.GAP

    // The partners, one full-width panel each so a reason has room.
    val partners = mutableListOf<CardRect>()
    card.partners.forEachIndexed { i, p ->
        val box = CardRect(s.MARGIN, y, fullW, 2 * inset + a.SPRITE)
        pen.panel(box, panelFill(p.type, dark))
        val px = box.x + inset
        val py = box.y + inset
        pen.sprite(CardRect(px, py, a.SPRITE, a.SPRITE), i + 1, p.type)
        val nx = px + a.SPRITE + s.PAD
        val nRoom = box.right - inset - nx
        val textH = nameLh + (if (p.line != null) lh else 0)
        val ny = py + (a.SPRITE - textH) / 2
        pen.oneLine(p.name, nx, ny, nRoom, pen.pal.text)
        p.line?.let { pen.oneLine(it, nx, ny + nameLh, nRoom, pen.pal.text, big = CardText.Label) }
        partners += box
        y = box.bottom + s.SHADOW + s.GAP
    }
    val page = pen.finish(y)
    return AroundLayout(page.width, page.height, page.ops, anchorBox, gradeBox, partners)
}

/** The card as a bitmap in the light or [dark] theme; see [renderCard]. */
internal suspend fun renderAroundCard(context: Context, card: AroundCardContent, dark: Boolean): Bitmap =
    renderCard(context, card.members.map { CardSprite(it.spriteId, it.shiny) }) { measure -> aroundCardLayout(card, dark, measure) }
