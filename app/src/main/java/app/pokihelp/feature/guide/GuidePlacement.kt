package app.pokihelp.feature.guide

import kotlin.math.max
import kotlin.math.min

/** Where the card stands from its target. */
enum class CardSide { BELOW, ABOVE, RIGHT, LEFT, CENTRED }

/**
 * Where a card goes, in px of the overlay. [cardX]/[cardY]: its top-left. [pointer]: the middle of the small pointer along the card's edge (an x
 * under or over the target, a y beside it), null without a target. [hole]: the lit part (left, top, right, bottom): the target, cut short only when it is
 * too tall for the card to stand clear of it.
 */
data class CardPlace(val cardX: Int, val cardY: Int, val side: CardSide, val pointer: Int?, val hole: List<Int>?)

/**
 * The window and the card's rules, all in px: the safe area runs from [safeTop] to [safeBottom], the card keeps [margin] from the sides and [gap] from its
 * target, the pointer stays [inset] inside the card's ends. [aside]: how much of a wide target must stay lit for the card to stand over its right end,
 * null where it never does.
 */
data class CardRoom(val width: Int, val height: Int, val safeTop: Int, val safeBottom: Int, val gap: Int, val margin: Int, val inset: Int, val aside: Int? = null)

/**
 * In a [low] window (a phone on its side) a card fits neither over nor under most targets, so it stands beside them: the widest it may be there, null
 * when neither side has [least] px.
 */
fun besideWidth(hole: List<Int>?, room: CardRoom, low: Boolean, least: Int, most: Int): Int? {
    if (!low || hole == null) return null
    val side = max(hole[0], room.width - hole[2]) - room.gap - room.margin
    return min(side, most).takeIf { side >= least }
}

/**
 * Places a [cardW] x [cardH] card for a target at [hole]. No target: centred in the safe area. [beside]: right or left of it, on the side with more room.
 * Else under it when it fits there, or over it. A target too tall for both keeps its start lit, or its end when that shows nearly all of it or the start would show little. In a low
 * window ([CardRoom.aside]), where that would hide much of it, the card stands over its right end and the names on the left stay lit.
 */
fun placeCard(hole: List<Int>?, room: CardRoom, cardW: Int, cardH: Int, beside: Boolean = false): CardPlace = with(room) {
    val centredX = ((width - cardW) / 2).coerceAtLeast(0)
    val lastY = max(safeTop, safeBottom - margin - cardH)
    if (hole == null) return CardPlace(centredX, (safeTop + (safeBottom - safeTop - cardH) / 2).coerceAtLeast(safeTop), CardSide.CENTRED, null, null)
    val (left, top, right, bottom) = hole
    if (beside) {
        val y = ((top + bottom) / 2 - cardH / 2).coerceIn(safeTop, lastY)
        val toRight = width - right >= left
        val pointer = ((max(top, safeTop) + min(bottom, safeBottom)) / 2).coerceIn(y + inset, max(y + inset, y + cardH - inset))
        return CardPlace(if (toRight) right + gap else left - gap - cardW, y, if (toRight) CardSide.RIGHT else CardSide.LEFT, pointer, hole)
    }
    val centre = (left + right) / 2
    val x = if (cardW + 2 * margin >= width) centredX else (centre - cardW / 2).coerceIn(margin, width - margin - cardW)
    val pointer = centre.coerceIn(x + inset, max(x + inset, x + cardW - inset))
    fun at(y: Int, below: Boolean, lit: List<Int>) = CardPlace(x, y, if (below) CardSide.BELOW else CardSide.ABOVE, pointer, lit)
    if (bottom + gap + cardH <= safeBottom) return at(bottom + gap, true, hole)
    if (top - gap - cardH >= safeTop) return at(top - gap - cardH, false, hole)
    val above = safeTop + cardH + gap // the first line that stays free under a card at the top
    val under = lastY - gap // the last line that stays free over a card at the bottom
    fun keeps(percent: Int, px: Int) = px * 100 >= (bottom - top) * percent
    val start = under - top >= bottom - above || (!keeps(92, bottom - above) && keeps(40, under - top))
    val besideX = width - margin - cardW
    val kept = if (start) under - top else bottom - above
    if (aside != null && !keeps(85, kept) && besideX - gap - left >= aside) {
        val y = ((top + bottom) / 2 - cardH / 2).coerceIn(safeTop, lastY)
        val beak = ((max(top, safeTop) + min(bottom, safeBottom)) / 2).coerceIn(y + inset, max(y + inset, y + cardH - inset))
        return CardPlace(besideX, y, CardSide.RIGHT, beak, listOf(left, top, min(right, besideX - gap), bottom))
    }
    return if (start) at(lastY, true, listOf(left, top, right, max(top, min(bottom, under)))) else at(safeTop, false, listOf(left, min(bottom, max(top, above)), right, bottom))
}
