package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot

/**
 * What the player does not allow a search to change, for the engines that try many teams (Improve team, Check gaps, Fit): they ask it for
 * every candidate, so the time goes to teams that may be shown. Without one an engine works as it always did.
 */
interface ChangeGuard {
    /** The places whose Pokémon stays; its set may still change where [allows] lets it. */
    val stay: Set<Int>
    /** The most Pokémon that may be swapped out. */
    val maxSwaps: Int
    /** The only species that may come in; null: any. */
    val only: Set<String>?
    /** Whether the team [next] keeps everything that has to stay. */
    fun allows(next: List<TeamSlot>): Boolean
    /** [next] for place [i] with what is locked there put back, when it still is the same Pokémon. */
    fun hold(i: Int, next: TeamSlot): TeamSlot
}
