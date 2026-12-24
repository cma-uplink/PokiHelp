package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import java.lang.ref.WeakReference

/**
 * The calc roster and its attackers, worked out once per loaded [GameData]: [attackerRoster] finds a default move for every legal
 * species, which is too slow to redo each time a Pokémon page, the Calc or the Speed tool opens.
 */
class Rosters private constructor(data: GameData) {
    val calc: List<Species> = calcRoster(data)
    val attackers: List<Species> = attackerRoster(data, calc)
    val attackerIds: Set<String> = attackers.mapTo(HashSet()) { it.id }

    companion object {
        // By identity, not equals: GameData is a large data class, and a new load is new data even when it compares equal.
        // Two entries, so a screen still holding the old data during an update doesn't push the new one out (and back) each time.
        // The data is held weakly (a Rosters keeps no reference to it): an old load is not kept alive by this cache.
        private val recent = ArrayList<Pair<WeakReference<GameData>, Rosters>>(2)

        fun of(data: GameData): Rosters = synchronized(recent) {
            recent.removeAll { it.first.get() == null }
            recent.firstOrNull { it.first.get() === data }?.let { return it.second }
            Rosters(data).also {
                recent.add(0, WeakReference(data) to it)
                while (recent.size > 2) recent.removeAt(recent.lastIndex)
            }
        }

        /** How many loads are cached, for tests. */
        internal fun cachedCount(): Int = synchronized(recent) { recent.count { it.first.get() != null } }
    }
}
