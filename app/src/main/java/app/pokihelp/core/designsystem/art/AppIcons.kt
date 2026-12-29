package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * What an icon stands for (spec F5). Each meaning has exactly one icon in [AppIcons] and no icon has two meanings, so a
 * screen title, an All tools row, a Home tile, a sheet and a search result for the same place all show the same picture.
 */
enum class IconMeaning {
    /** The Home tab. */
    Home,
    /** The Dex tab. */
    Dex,
    /** The Calc tab, which is also the damage calc tool. */
    Calc,
    /** The Teams tab. */
    Teams,
    /** The Meta tab. */
    Meta,
    /** Settings (the gear). */
    Settings,
    /** The regulation: its rules and schedule. */
    Regulation,
    /** Mark: the user's own Pokémon is shiny. */
    Shiny,
    /** All tools, the hub that lists every tool. */
    AllTools,
    /** Stat tiers: who outspeeds whom. */
    StatTiers,
    /** The type chart. */
    TypeChart,
    /** Counters: who beats a Pokémon. */
    Counters,
    /** Best 6: the strongest six for you. */
    BestSix,
    /** My Pokémon: the Pokémon you own. */
    Collection,
    /** Find by matchup: Pokémon that resist or hit types. */
    Matchup,
    /** Battle tracker. */
    Tracker,
    /** Spread optimizer. */
    Optimizer,
    /** Vs the meta: one Pokémon against the top threats. */
    VsMeta,
    /** KO odds over two turns. */
    KoOdds,
    /** Team sheet to print. */
    TeamSheet,
    /** Match log. */
    MatchLog,
    /** Match stats: wins and losses from the log. */
    MatchStats,
    /** Season goals. */
    Seasons,
    /** Train: the drills. */
    Train,
    /** Rules guide: how battles work. */
    Rules,
    /** Board: two against two, turn order and damage. */
    Board,
    /** Settings group: appearance. */
    Appearance,
    /** Settings group: the game data. */
    GameData,
    /** Bitto itself: about and app updates. */
    App,
    /** Settings group: notifications and backup. */
    Backup,
    /** Settings group: suggestions; also an idea in the feedback sheet. */
    Suggestions,
    /** Settings group: credits and licenses. */
    Credits,
    /** Action: add or make something new. */
    Add,
    /** Action: check for new data now. */
    Update,
    /** Action: bring back a saved copy (a backup or an older version). */
    Restore,
}

/**
 * The icon registry (spec F5): the only source of icons for screen titles, All tools, Home, sheets and search. A meaning
 * with a drawn grid has a light and a dark colouring; the three actions stay one-colour glyphs.
 */
object AppIcons {
    fun get(m: IconMeaning, dark: Boolean): ImageVector = when (m) {
        IconMeaning.Add -> PixelIcons.plus
        IconMeaning.Update -> PixelIcons.refresh
        IconMeaning.Restore -> PixelIcons.restore
        else -> WardekoIcons.vector(requireNotNull(gridFor(m)), if (dark) IconColouring.Dark else IconColouring.Light)
    }
}
