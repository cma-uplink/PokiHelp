package app.pokihelp.feature.dex

/** The cards of the Usage tab, in the order they are drawn (Q70: nothing dropped; Items, Abilities, Moves first). */
internal enum class UsageCard { ITEMS, ABILITIES, MOVES, TREND, SPREADS, TEAMMATES }

internal fun usageCardOrder(): List<UsageCard> = UsageCard.entries

/** How many lines a card shows before the rest is cut; null shows all (Q71: the Moves list is in full). */
internal fun usageCap(card: UsageCard): Int? = when (card) {
    UsageCard.ITEMS -> 6 // then an "Other items" row
    UsageCard.SPREADS -> 5 // then "Other spreads"
    UsageCard.TEAMMATES -> 8
    UsageCard.ABILITIES, UsageCard.MOVES, UsageCard.TREND -> null
}

/** Live data that ranks Pokémon without usage shares (Q72). Replaces the Meta wording on the Pokémon page only. */
internal const val LIVE_SHARES_NOTE = "Ladder rank only, no usage %. Shares below are each set's share."

/** The live list is shown but does not include this Pokémon (D21, Q73). */
internal const val NOT_IN_LIVE_LIST = "Not in the live top list."
