package app.pokihelp.feature.firstrun

import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.art.IconMeaning

/**
 * Whether the first-run tour shows now: only once first run is over, and then once. [tourSeen] null means it was never shown or
 * skipped: a new install gets it, an upgrade over an older install does not (that user knows the app). False is "Show tour
 * again" from Settings, which shows it to anyone; true is seen or skipped, never again.
 */
fun shouldShowTour(firstRunDone: Boolean, tourSeen: Boolean?, upgrade: Boolean): Boolean = firstRunDone && when (tourSeen) {
    true -> false
    false -> true
    null -> !upgrade
}

/**
 * One tour card: what the tool is called, what it does in two short lines, where to find it, and the [spot] it points at when
 * that is on screen (wave 3 item 15).
 */
data class TourCard(val title: String, val body: String, val where: String, val icon: IconMeaning, val spot: TourSpot)

/** The three cards, in order: Best 6, Check gaps, Calc. */
val TOUR_CARDS = listOf(
    TourCard(
        "Best 6", "Builds the strongest team from the Pokémon you have, or from all Pokémon, and says why.",
        "On Home and in Teams", IconMeaning.BestSix, TourSpot.BestSix,
    ),
    TourCard(
        "Check gaps", "Finds the top threats your team has no answer to, and swaps that fix them.",
        "Open a team, tap Check gaps", IconMeaning.Teams, TourSpot.Teams,
    ),
    TourCard(
        "Calc", "Shows how much one hit does, with real stats, items, abilities and the field.",
        "The Calc tab", IconMeaning.Calc, TourSpot.Calc,
    ),
)

/** "1 of 3", the step line on each card. */
fun tourStepText(index: Int, total: Int = TOUR_CARDS.size): String = "${index + 1} of $total"

/** The main button: "Next" until the last card, then "Done". */
fun tourNextLabel(index: Int, total: Int = TOUR_CARDS.size): String = if (index >= total - 1) "Done" else "Next"

/** Settings › Show tour again. */
const val SHOW_TOUR_AGAIN = "Show tour again"
const val SHOW_TOUR_AGAIN_SUBTITLE = "Three quick cards: Best 6, Check gaps and Calc"

/**
 * Where a tour card goes (wave 3 item 15), all in px of the overlay. [cardX]/[cardY]: the card's top-left. [pointerX]: the centre
 * of the small pointer on the card's edge, or null with no target. [below]: the card sits under the target (the pointer on its
 * top edge, pointing up); else above it (on its bottom edge, pointing down).
 */
data class TourPlacement(val cardX: Int, val cardY: Int, val pointerX: Int?, val below: Boolean)

/**
 * Places a [cardW] x [cardH] card for a target at [hole] (left, top, right, bottom; null: none on screen) in a [width] x [height]
 * overlay whose safe area runs from [safeTop] to [safeBottom]. No target: centred in the safe area. A target in the upper half
 * gets the card below it when it fits, else above; one in the lower half (the nav bar) gets it above when it fits, else below.
 * The card is centred on the target, kept [margin] from the sides; [gap] is the room left between the target and the card for
 * the pointer. The pointer stays [margin] inside the card's ends.
 */
fun tourPlacement(
    hole: IntArray?, width: Int, height: Int, safeTop: Int, safeBottom: Int, cardW: Int, cardH: Int, gap: Int, margin: Int,
): TourPlacement {
    val centredX = ((width - cardW) / 2).coerceAtLeast(0)
    if (hole == null) return TourPlacement(centredX, (safeTop + (safeBottom - safeTop - cardH) / 2).coerceAtLeast(safeTop), null, below = false)
    val (left, top, right, bottom) = hole.toList()
    val roomBelow = safeBottom - (bottom + gap)
    val roomAbove = (top - gap) - safeTop
    val upper = (top + bottom) / 2 < (safeTop + safeBottom) / 2
    val below = when {
        upper && roomBelow >= cardH -> true
        !upper && roomAbove >= cardH -> false
        else -> roomBelow >= cardH || (roomAbove < cardH && roomBelow > roomAbove)
    }
    val y = if (below) (bottom + gap).coerceAtMost(height - cardH) else (top - gap - cardH).coerceAtLeast(0)
    val centre = (left + right) / 2
    val x = if (cardW + 2 * margin >= width) centredX else (centre - cardW / 2).coerceIn(margin, width - margin - cardW)
    val pointer = centre.coerceIn(x + margin, (x + cardW - margin).coerceAtLeast(x + margin))
    return TourPlacement(x, y, pointer, below)
}
