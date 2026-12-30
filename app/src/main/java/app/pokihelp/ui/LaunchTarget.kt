package app.pokihelp.ui

import android.content.Intent

/**
 * Where a notification tap sends the app. MainActivity is exported, so any app can send these actions: a target only carries ids,
 * the UI checks that a team exists before opening it, and the update dialog still needs a real update to show anything.
 */
sealed interface LaunchTarget {
    /** [versionCode]: the release the notification announced; a skip of that same version does not stop its own notification's tap. */
    data class UpdateDialog(val versionCode: Int? = null) : LaunchTarget
    data class Team(val teamId: String, val threatId: String?) : LaunchTarget
    data object Meta : LaunchTarget
    data object Regulation : LaunchTarget
    /** A Pokémon page, from a Meta now widget row. */
    data class Pokemon(val speciesId: String) : LaunchTarget
    /** The data status page, from the widget's "N days old" line. */
    data object DataStatus : LaunchTarget

    /** The Dex's Codes tab. */
    data object Codes : LaunchTarget

    companion object {
        const val ACTION_UPDATE = "app.pokihelp.action.OPEN_UPDATE"
        const val ACTION_TEAM = "app.pokihelp.action.OPEN_TEAM"
        const val ACTION_META = "app.pokihelp.action.OPEN_META"
        const val ACTION_REGULATION = "app.pokihelp.action.OPEN_REGULATION"
        const val ACTION_POKEMON = "app.pokihelp.action.OPEN_POKEMON"
        const val ACTION_DATA_STATUS = "app.pokihelp.action.OPEN_DATA_STATUS"
        const val ACTION_CODES = "app.pokihelp.action.OPEN_CODES"
        const val EXTRA_SPECIES = "app.pokihelp.extra.SPECIES_ID"
        const val EXTRA_TEAM = "app.pokihelp.extra.TEAM_ID"
        const val EXTRA_THREAT = "app.pokihelp.extra.THREAT_ID"
        const val EXTRA_VERSION = "app.pokihelp.extra.VERSION_CODE"
        const val MAX_ID = 64
        private val ID = Regex("[A-Za-z0-9_-]{1,$MAX_ID}")
        private val SPECIES = Regex("[a-z0-9-]{1,$MAX_ID}")

        /**
         * Null for anything that is not one of ours, and for a reopen from Recents (it replays the original intent, and must not
         * open the page again). A team target with a blank, oversized or odd team id is null; a bad threat id is just dropped.
         */
        fun fromLaunch(action: String?, flags: Int, teamId: String?, threatId: String?, speciesId: String? = null, versionCode: Int? = null): LaunchTarget? {
            if (flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
            return when (action) {
                ACTION_UPDATE -> UpdateDialog(versionCode?.takeIf { it > 0 })
                ACTION_META -> Meta
                ACTION_REGULATION -> Regulation
                ACTION_DATA_STATUS -> DataStatus
                ACTION_CODES -> Codes
                ACTION_POKEMON -> speciesId?.takeIf { SPECIES.matches(it) }?.let { Pokemon(it) }
                ACTION_TEAM -> teamId?.takeIf { ID.matches(it) }?.let { Team(it, threatId?.takeIf { t -> ID.matches(t) }) }
                else -> null
            }
        }

        /** The intent action of [target]. */
        fun actionOf(target: LaunchTarget): String = when (target) {
            is UpdateDialog -> ACTION_UPDATE
            is Team -> ACTION_TEAM
            Meta -> ACTION_META
            Regulation -> ACTION_REGULATION
            is Pokemon -> ACTION_POKEMON
            DataStatus -> ACTION_DATA_STATUS
            Codes -> ACTION_CODES
        }
    }
}
