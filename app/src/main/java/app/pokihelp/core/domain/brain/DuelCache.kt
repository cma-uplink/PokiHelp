package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.Weather

/**
 * Duel cells (plain and under Trick Room) per (member build, foe build, format, drawback, team weather), shared by every brain of the
 * session ([BrainHub] hands one to each brain it makes). A new Top N or a new owned list makes a new brain, but the duels of a build
 * against a foe don't change: the top 20 are a prefix of the top 50, so moving from Top 20 to Top 50 only adds the 30 new foes' duels,
 * and Best 6's search brain (top 20) and the full brain share them. A foe with several sets keeps one entry with every set's result,
 * under all its sets' builds: it is weighted when read, so new shares never meet an old mean, and its top set as a real set is another key. LRU-capped; cleared when the game data changes.
 */
class DuelCache(private val cap: Int = DUEL_CACHE) {
    private data class Key(val a: TeamSlot, val b: TeamSlot, val sets: SetsKey?, val doubles: Boolean, val hamper: Boolean, val weather: Weather?, val raise: Stages?)

    private var data: GameData? = null // guarded by this
    private val map = object : LinkedHashMap<Key, DoubleArray>(4096, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, DoubleArray>) = size > cap
    }
    /** Lookups answered from the cache and duels worked out, for tests and timing probes. */
    @Volatile internal var hits = 0L
    @Volatile internal var misses = 0L

    /** [a]'s duel with [b]: [DuelResult.value] then [DuelResult.trValue], weighted over [b]'s sets when it has several. */
    fun cells(data: GameData, a: Member, b: Member, doubles: Boolean, hamper: Boolean = false, weather: Weather? = null): DoubleArray {
        val key = Key(a.slot, b.slot, b.setsKey, doubles, hamper, weather, a.raise)
        synchronized(this) {
            if (this.data !== data) { map.clear(); this.data = data }
            map[key]?.let { hits++; return weighted(it, b) }
        }
        val v = foeCells(data, a, b, doubles, hamper, weather)
        synchronized(this) { misses++; if (this.data === data) map[key] = v }
        return weighted(v, b)
    }

    internal fun size(): Int = synchronized(this) { map.size }
}

/** A foe's sets as part of a cache key, its hash worked out once. */
internal class SetsKey(private val slots: List<TeamSlot>) {
    private val hash = slots.hashCode()
    override fun hashCode(): Int = hash
    override fun equals(other: Any?): Boolean = this === other || other is SetsKey && hash == other.hash && slots == other.slots
}

/** One "Finish it for me" works out about 80,000, and the same again must find them: about 150 bytes each, so some 15 MB when full. The hits behind them
 * ([HitCache]) are kept too, so one that was dropped is cheap to work out again. */
internal const val DUEL_CACHE = 90_000
