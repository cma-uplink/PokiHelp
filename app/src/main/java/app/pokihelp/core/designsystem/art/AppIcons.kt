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
    /** Replay review. */
    Replay,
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
    /** Settings group: appearance. */
    Appearance,
    /** Settings group: the game data. */
    GameData,
    /** Bitto itself: about and app updates. */
    App,
    /** Settings group: notifications and backup. */
    Backup,
    /** Settings group: credits and licenses. */
    Credits,
    /** Action: add or make something new. */
    Add,
    /** Action: check for new data now. */
    Update,
    /** Action: bring back a saved copy (a backup or an older version). */
    Restore,
}

/** The icon registry (spec F5): the only source of icons for screen titles, All tools, Home, sheets and search. */
object AppIcons {
    val all: Map<IconMeaning, ImageVector> by lazy { IconMeaning.entries.associateWith(::draw) }

    operator fun get(m: IconMeaning): ImageVector = all.getValue(m)

    private fun draw(m: IconMeaning): ImageVector = when (m) {
        IconMeaning.Home -> VoxelIcons.home
        IconMeaning.Dex -> VoxelIcons.dex
        IconMeaning.Calc -> VoxelIcons.calc
        IconMeaning.Teams -> VoxelIcons.teams
        IconMeaning.Meta -> VoxelIcons.meta
        IconMeaning.Settings -> VoxelIcons.settings
        IconMeaning.Regulation -> VoxelIcons.regulation
        IconMeaning.AllTools -> VoxelIcons.tools
        IconMeaning.StatTiers -> VoxelIcons.tiers
        IconMeaning.TypeChart -> VoxelIcons.types
        IconMeaning.Counters -> VoxelIcons.shield
        IconMeaning.BestSix -> VoxelIcons.bestSix
        IconMeaning.Collection -> VoxelIcons.collection
        IconMeaning.Matchup -> VoxelIcons.matchup
        IconMeaning.Tracker -> VoxelIcons.tracker
        IconMeaning.Replay -> VoxelIcons.replay
        IconMeaning.Optimizer -> VoxelIcons.optimizer
        IconMeaning.VsMeta -> VoxelIcons.vsMeta
        IconMeaning.KoOdds -> VoxelIcons.koOdds
        IconMeaning.TeamSheet -> VoxelIcons.teamSheet
        IconMeaning.MatchLog -> VoxelIcons.matchLog
        IconMeaning.MatchStats -> VoxelIcons.matchStats
        IconMeaning.Seasons -> VoxelIcons.seasons
        IconMeaning.Train -> VoxelIcons.train
        IconMeaning.Appearance -> VoxelIcons.theme
        IconMeaning.GameData -> VoxelIcons.data
        IconMeaning.App -> VoxelIcons.app
        IconMeaning.Backup -> VoxelIcons.backup
        IconMeaning.Credits -> VoxelIcons.credits
        IconMeaning.Add -> PixelIcons.plus
        IconMeaning.Update -> PixelIcons.refresh
        IconMeaning.Restore -> PixelIcons.restore
    }
}
