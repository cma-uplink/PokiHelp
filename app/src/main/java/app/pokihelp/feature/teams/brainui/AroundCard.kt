package app.pokihelp.feature.teams.brainui

import android.content.Context
import android.graphics.Bitmap
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.GridTone
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.matchupGrid
import app.pokihelp.core.domain.brain.threatSource
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.megaTypesByItem
import app.pokihelp.feature.teams.share.CardGrade
import app.pokihelp.feature.teams.share.CardMeasure
import app.pokihelp.feature.teams.share.CardOp
import app.pokihelp.feature.teams.share.CardPage
import app.pokihelp.feature.teams.share.CardPen
import app.pokihelp.feature.teams.share.CardRect
import app.pokihelp.feature.teams.share.CardSpec
import app.pokihelp.feature.teams.share.CardSprite
import app.pokihelp.feature.teams.share.CardText
import app.pokihelp.feature.teams.share.cardGrade
import app.pokihelp.feature.teams.share.renderCard

/** Wisp idea 16: a Best 6 result with an anchor shares as this picture ("Share", a secondary action; Save team stays gold). */
internal const val AROUND_SHARE = "Share"
internal const val AROUND_PARTNERS = 3
internal const val AROUND_THREATS = 3

/** One Pokémon on the picture; [line] is a partner's first reason, null when it has none. */
data class AroundMember(val name: String, val spriteId: String, val types: List<String>, val shiny: Boolean, val line: String?)

/**
 * "Build around <Name>" ([title]), the [anchor] with its set ([setLine], [moves]), three [partners] with a reason each, [also] the names of the
 * other two, the [threats] it loses to, and the grade.
 */
data class AroundCardContent(
    val title: String, val sub: String, val anchor: AroundMember, val itemId: String?, val itemMegaTypes: List<String>?, val setLine: String, val moves: String,
    val partners: List<AroundMember>, val also: List<String>, val threats: List<AroundMember>, val grade: CardGrade?,
) {
    /** In drawing order: a sprite op's index points here. */
    val members: List<AroundMember> get() = listOf(anchor) + partners + threats
}

/**
 * The picture for [team] built around [anchorName] (the engine keeps the anchor in slot 0). Each partner keeps the first of the reasons its
 * member card shows (why it suits the anchor first). [threats]: the species that beat the anchor ([aroundThreats]). A chosen [role]
 * ("Sweep late") ends the line under the title. Null when the anchor's species is unknown.
 */
internal fun aroundCardContent(team: BestTeam, data: GameData, anchorName: String, threats: List<String>, sub: String, role: AnchorRole = AnchorRole.AUTO): AroundCardContent? {
    fun member(sp: Species, shiny: Boolean, line: String?) = AroundMember(displayName(sp), sp.spriteId, sp.types, shiny, line)
    val slot = team.slots.getOrNull(0) ?: return null
    val species = slot.speciesId?.let(data.speciesById::get) ?: return null
    val partners = team.members.sortedBy { it.slotIndex }.filter { it.slotIndex != 0 }.mapNotNull { pick ->
        val s = team.slots.getOrNull(pick.slotIndex) ?: return@mapNotNull null
        s.speciesId?.let(data.speciesById::get)?.let { member(it, s.shiny, memberReasons(pick, max = 1).firstOrNull()?.text) }
    }
    return AroundCardContent(
        "Build around $anchorName", if (role == AnchorRole.AUTO) sub else "$sub · ${role.label}", member(species, slot.shiny, null),
        slot.item, slot.item?.let(megaTypesByItem(data.species)::get),
        listOfNotNull(slot.item?.let { data.itemsById[it]?.name }, slot.ability?.let { data.abilitiesById[it]?.name }, slot.nature.displayName).joinToString(" · "),
        slot.moves.filterNotNull().mapNotNull { data.movesById[it]?.name }.joinToString(", "),
        partners.take(AROUND_PARTNERS), partners.drop(AROUND_PARTNERS).map { it.name },
        threats.mapNotNull(data.speciesById::get).take(AROUND_THREATS).map { member(it, false, null) }, cardGrade(team.score),
    )
}

/**
 * The species that beat [anchor] in the engine's own duels, the clearest losses first and then in the order of the foes the team is scored
 * against: at most [AROUND_THREATS].
 */
internal fun aroundThreats(brain: TeamBrain, anchor: TeamSlot, checkCancel: () -> Unit = {}): List<String> {
    val foes = brain.context.threatSource().slots
    val tones = foes.chunked(6).flatMap { six ->
        checkCancel()
        val row = matchupGrid(brain.bringFour(listOf(anchor), six, checkCancel).board) ?: return@flatMap emptyList()
        row.cols.mapIndexedNotNull { c, i -> six[i].speciesId?.let { it to row.cells[0][c].tone } }
    }
    return listOf(GridTone.WEAK, GridTone.BAD).flatMap { t -> tones.filter { it.second == t }.map { it.first } }.distinct().take(AROUND_THREATS)
}

/** The drawn picture, with each partner's row and each threat's place (for the tests). */
data class AroundLayout(val partners: List<CardRect>, val threats: List<CardRect>, override val ops: List<CardOp>) : CardPage

/** The picture (V7d): the anchor with its types and set, the partners with one reason each, then who threatens it. */
internal fun aroundCardLayout(card: AroundCardContent, dark: Boolean, measure: CardMeasure): AroundLayout {
    val pen = CardPen(dark, measure)
    val u = CardSpec.U
    val cap = CardText.Cap.lineHeight
    var y = pen.header(card.title, card.sub, card.grade?.let { it.letter to it.tone }, card.grade?.score, gradeAtEnd = true) + 8 * u

    val x = pen.left + 72 * u
    val room = pen.right - x
    val moves = pen.wrapped(card.moves, room, CardText.Cap, 2)
    val h = 24 * u + 4 * u + cap + 4 * u + moves.size * cap
    pen.sprite(CardRect(pen.left, y + (h - 56 * u) / 2, 56 * u, 56 * u), 0, card.anchor.types.first(), card.anchor.shiny, card.itemId, card.itemMegaTypes)
    var tx = x
    for (t in card.anchor.types) tx = pen.typeTag(t, tx, y) + 6 * u
    pen.line(card.setLine, x, y + 28 * u, room, CardText.Cap, pen.pal.text)
    moves.forEachIndexed { i, t -> pen.text(t, x, y + 32 * u + cap + i * cap, CardText.Cap, pen.pal.muted) }
    y += h + 6 * u
    pen.rule(y)
    y += CardSpec.LINE + 6 * u

    var member = 1
    fun section(name: String, end: String?) {
        pen.text(name.uppercase(), pen.left, y + (24 * u - cap) / 2, CardText.Section, pen.pal.muted)
        val from = pen.left + pen.w(name.uppercase(), CardText.Section) + 16 * u
        if (end != null) pen.line(end, pen.right, y + (24 * u - cap) / 2, pen.right - from, CardText.Cap, pen.pal.muted, end = true)
        y += 28 * u
    }
    val partners = mutableListOf<CardRect>()
    if (card.partners.isNotEmpty()) section("Partners", card.also.takeIf { it.isNotEmpty() }?.joinToString(", ", "also "))
    for (p in card.partners) {
        val r = CardRect(pen.left, y, pen.right - pen.left, 41 * u)
        val sprite = CardRect(r.x, y + (r.h - 32 * u) / 2, 32 * u, 32 * u)
        pen.sprite(sprite, member++, p.types.first(), p.shiny)
        val nx = sprite.right + 8 * u
        val textH = 18 * u + if (p.line != null) cap else 0
        val ty = y + (r.h - textH) / 2
        pen.line(p.name, nx, ty, r.right - nx, CardText.Row, pen.pal.text)
        p.line?.let { pen.line(it, nx, ty + 18 * u, r.right - nx, CardText.Cap, pen.pal.muted) }
        pen.rule(y + r.h)
        partners += r
        y += 42 * u
    }
    y += 8 * u
    val threats = mutableListOf<CardRect>()
    if (card.threats.isNotEmpty()) section("Threatened by", null)
    val w = (pen.right - pen.left - (AROUND_THREATS - 1) * 6 * u) / AROUND_THREATS
    card.threats.forEachIndexed { i, p ->
        val r = CardRect(pen.left + i * (w + 6 * u), y, w, 28 * u)
        val sprite = CardRect(r.x, y + 2 * u, 24 * u, 24 * u)
        pen.sprite(sprite, member++, p.types.first())
        val lines = pen.wrapped(p.name, r.right - sprite.right - 6 * u, CardText.Cap, 2)
        lines.forEachIndexed { n, t -> pen.text(t, sprite.right + 6 * u, y + (r.h - lines.size * cap) / 2 + n * cap, CardText.Cap, pen.pal.text) }
        threats += r
    }
    pen.footer(emptyList())
    return AroundLayout(partners, threats, pen.ops.toList())
}

/** The picture as a bitmap in the light or [dark] theme; see [renderCard]. */
internal suspend fun renderAroundCard(context: Context, card: AroundCardContent, dark: Boolean): Bitmap =
    renderCard(context, card.members.map { CardSprite(it.spriteId, it.shiny) }, items = true) { measure -> aroundCardLayout(card, dark, measure) }
