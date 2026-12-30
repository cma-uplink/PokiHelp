package app.pokihelp.ui

import app.pokihelp.core.audio.MusicZone

private val TOWN = Routes.SETTINGS_PAGES + setOf(Routes.HOME, Routes.DEX, Routes.SEARCH, Routes.GUIDE)
private val WORKSHOP = Routes.BUILD_PAGES + setOf(
    Routes.TEAMS, Routes.TEAM, Routes.CALC, Routes.META, Routes.MASS_CALC, Routes.KO_ODDS, Routes.OPTIMIZER, Routes.META_CHECK, Routes.TEAM_COMPARE, Routes.COUNTERS, Routes.SPEED,
    Routes.TOURNAMENT, Routes.COLLECTION, Routes.OWNED_BUILD,
)
private val BATTLE = setOf(Routes.PLANNER, Routes.TRACKER, Routes.MATCHES, Routes.MATCH_EDIT, Routes.MATCH_STATS, Routes.SEASONS, Routes.DRILLS, Routes.BOARD)

/** Whose music [route] has; null for a page that is opened from everywhere (a Pokémon, the rules): it keeps the music it was opened under. */
internal fun musicZoneOf(route: String?): MusicZone? = when (route) {
    in TOWN -> MusicZone.Town
    in WORKSHOP -> MusicZone.Workshop
    in BATTLE -> MusicZone.Battle
    else -> null
}
