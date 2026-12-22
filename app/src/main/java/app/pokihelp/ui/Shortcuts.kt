package app.pokihelp.ui

import android.content.Intent

/** Launcher icon shortcuts (res/xml/shortcuts.xml). [action] is the intent action each one sends to MainActivity. */
enum class Shortcut(val action: String, val route: String) {
    SEARCH("app.pokihelp.action.SEARCH", Routes.SEARCH),
    CALC("app.pokihelp.action.CALC", Routes.CALC),
    TEAMS("app.pokihelp.action.TEAMS", Routes.TEAMS);

    companion object {
        /** Null for the plain launcher start and anything else that is not one of ours. */
        fun from(action: String?): Shortcut? = entries.firstOrNull { it.action == action }

        /** Reopening from Recents replays the original shortcut intent; that must not jump tabs again. */
        fun fromLaunch(action: String?, flags: Int): Shortcut? =
            if (flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) null else from(action)
    }
}
