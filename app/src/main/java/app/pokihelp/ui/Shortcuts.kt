package app.pokihelp.ui

/** Launcher icon shortcuts (res/xml/shortcuts.xml). [action] is the intent action each one sends to MainActivity. */
enum class Shortcut(val action: String, val route: String) {
    SEARCH("app.pokihelp.action.SEARCH", Routes.DEX),
    CALC("app.pokihelp.action.CALC", Routes.CALC),
    TEAMS("app.pokihelp.action.TEAMS", Routes.TEAMS);

    companion object {
        /** Null for the plain launcher start and anything else that is not one of ours. */
        fun from(action: String?): Shortcut? = entries.firstOrNull { it.action == action }
    }
}
