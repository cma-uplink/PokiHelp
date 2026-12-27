package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.Weather

/**
 * Duel cells (plain and under Trick Room) per (member build, foe build, format, drawback, team weather), shared by every brain of the
 * session ([BrainHub] hands one to each brain it makes). A new Top N or a new owned list makes a new brain, but the duels of a build
 * against a foe don't change: the top 20 are a prefix of the top 50, so moving from Top 20 to Top 50 only adds the 30 new foes' duels,
 * and Best 6's search brain (top 20) and the full brain share them. LRU-capped; cleared when the game data changes.
 */
class DuelCache(private val cap: Int = DUEL_CACHE) {
    private data class Key(val a: TeamSlot, val b: TeamSlot, val doubles: Boolean, val hamper: Boolean, val weather: Weather?)

    private var data: GameData? = null // guarded by this
    private val map = object : LinkedHashMap<Key, DoubleArray>(4096, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, DoubleArray>) = size > cap
    }
    /** Lookups answered from the cache and duels worked out, for tests and timing probes. */
    @Volatile internal var hits = 0L
    @Volatile internal var misses = 0L

    /** [a]'s duel with [b]: [DuelResult.value] then [DuelResult.trValue]. */
    fun cells(data: GameData, a: Member, b: Member, doubles: Boolean, hamper: Boolean = false, weather: Weather? = null): DoubleArray {
        val key = Key(a.slot, b.slot, doubles, hamper, weather)
        synchronized(this) {
            if (this.data !== data) { map.clear(); this.data = data }
            map[key]?.let { hits++; return it }
        }
        val d = duel(data, a, b, doubles, hamperA = hamper, teamWeather = weather)
        val v = doubleArrayOf(d.value, d.trValue)
        synchronized(this) { misses++; if (this.data === data) map[key] = v }
        return v
    }

    internal fun size(): Int = synchronized(this) { map.size }
}

/** About 400 builds (a Best 6 pool with its variants) against 50 foes, plus weather and drawback cells: a few MB at most. */
internal const val DUEL_CACHE = 60_000
