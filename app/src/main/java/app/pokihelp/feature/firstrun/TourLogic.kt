package app.pokihelp.feature.firstrun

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

/** One tour card: what the tool is called, what it does in two short lines, and where to find it. */
data class TourCard(val title: String, val body: String, val where: String, val icon: IconMeaning)

/** The three cards, in order: Best 6, Check gaps, Calc. */
val TOUR_CARDS = listOf(
    TourCard(
        "Best 6", "Builds the strongest team from the Pokémon you have, or from all Pokémon, and says why.",
        "On Home and in Teams", IconMeaning.BestSix,
    ),
    TourCard(
        "Check gaps", "Finds the top threats your team has no answer to, and swaps that fix them.",
        "Open a team, tap Check gaps", IconMeaning.Teams,
    ),
    TourCard(
        "Calc", "Shows how much one hit does, with real stats, items, abilities and the field.",
        "The Calc tab", IconMeaning.Calc,
    ),
)

/** "1 of 3", the step line on each card. */
fun tourStepText(index: Int, total: Int = TOUR_CARDS.size): String = "${index + 1} of $total"

/** The main button: "Next" until the last card, then "Done". */
fun tourNextLabel(index: Int, total: Int = TOUR_CARDS.size): String = if (index >= total - 1) "Done" else "Next"

/** Settings › Show tour again. */
const val SHOW_TOUR_AGAIN = "Show tour again"
const val SHOW_TOUR_AGAIN_SUBTITLE = "Three quick cards: Best 6, Check gaps and Calc"
