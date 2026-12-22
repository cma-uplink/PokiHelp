package app.pokihelp.core.data.meta

/** Pokémon Champions Battle Data's API rules ask public apps to credit them; this wording and link are the ones agreed. */
const val BATTLE_DATA_CREDIT = "Battle data provided by Pokémon Champions Battle Data"
const val BATTLE_DATA_SITE = "https://championsbattledata.com/"
const val BATTLE_DATA_NAME = "Pokémon Champions Battle Data"
/** What TalkBack hears for a link to [BATTLE_DATA_SITE]; it always sits beside the credit, which names them. */
const val BATTLE_DATA_LINK_LABEL = "Open their site"

/** The source line under usage: the credit for live ladder data, else Smogon; [updated] is a shown date ("22 Dec 2026"). */
fun sourceLabel(live: Boolean, updated: String): String =
    if (live) "$BATTLE_DATA_CREDIT · updated $updated" else "Smogon · updated $updated"
