package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.TeamBrain
import java.util.WeakHashMap

/**
 * What Choose Pokémon's "Fits my team" scores depend on: the other five slots as they are built (species, moves, item, ability,
 * nature, Stat Points), the one that leaves ([leaving], null for a free place), which slot is picked, the format, and
 * the usage shares and teammates that weigh in. The brain (owned list, speed and threat data) is the cache's owner, so a new
 * brain starts a new cache. Any change to a teammate's set gives a new key, so the cache misses on its own.
 */
internal data class PickerScoreKey(
    val others: List<TeamSlot>, val index: Int, val doubles: Boolean, val shares: Map<String, Double>, val teammates: Map<String, List<String>>,
    val leaving: TeamSlot? = null,
)

private fun bare(s: TeamSlot) = s.copy(shiny = false, keep = emptySet(), locks = SlotLocks.NONE)

/** The key for slot [index] of [slots]: only what scoring reads (no shiny, no locks). */
internal fun pickerScoreKey(slots: List<TeamSlot>, index: Int, doubles: Boolean, shares: Map<String, Double>, teammates: Map<String, List<String>>): PickerScoreKey =
    PickerScoreKey(
        slots.mapIndexed { i, s -> if (i == index) TeamSlot() else bare(s) }, index, doubles, shares, teammates, slots.getOrNull(index)?.takeIf { it.speciesId != null }?.let(::bare),
    )

/** The last [capacity] finished score lists, least recently used out first. Thread-safe. */
internal class PickerScoreCache(private val capacity: Int = PICKER_CACHE_SIZE) {
    private val map = object : LinkedHashMap<PickerScoreKey, Map<String, PickNumber>>(capacity, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<PickerScoreKey, Map<String, PickNumber>>?): Boolean = size > capacity
    }

    @Synchronized fun get(key: PickerScoreKey): Map<String, PickNumber>? = map[key]

    @Synchronized fun put(key: PickerScoreKey, scores: Map<String, PickNumber>) { map[key] = scores }

    @get:Synchronized val size: Int get() = map.size
}

/** About eight teams' worth: reopening the picker for any of them shows its scored list at once. */
internal const val PICKER_CACHE_SIZE = 8

/**
 * The picker's finished scores, held beside the brain they came from (BrainHub shares one brain per data, format and owned list
 * across screens), so closing and reopening the picker, or leaving the team page and coming back, keeps them. A brain that is
 * replaced takes its cache with it.
 */
internal object PickerScores {
    private val byBrain = WeakHashMap<TeamBrain, PickerScoreCache>()

    @Synchronized fun cacheFor(brain: TeamBrain): PickerScoreCache = byBrain.getOrPut(brain) { PickerScoreCache() }
}
