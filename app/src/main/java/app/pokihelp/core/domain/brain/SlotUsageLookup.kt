package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.LiveRankings
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.feature.teams.slotUsageOf
import java.util.concurrent.ConcurrentHashMap

/** No usage for any species. An object, so contexts without usage still compare equal. */
object NoUsage : (String) -> SlotUsage? {
    override fun invoke(speciesId: String): SlotUsage? = null
}

/**
 * One snapshot of usage: the Smogon (or sample) file and the live rankings per format, already null when stale. A plain class,
 * so it compares by identity: a new snapshot (new live sets merged) makes a new brain, the same one keeps it.
 */
class UsageInputs(val file: UsageFile?, val liveDoubles: LiveRankings?, val liveSingles: LiveRankings?) {
    companion object {
        val NONE = UsageInputs(null, null, null)
    }
}

/**
 * Per-species usage for the brain from one [inputs] snapshot: the same [slotUsageOf] the sheet's chips use, built once per id
 * (null too). Equal by [inputs] and [data] identity and [doubles], so BrainHub reuses the brain while usage is unchanged.
 */
class SlotUsageLookup(val inputs: UsageInputs, val doubles: Boolean, val data: GameData) : (String) -> SlotUsage? {
    /** ConcurrentHashMap holds no nulls, so each result is boxed. */
    private class Box(val usage: SlotUsage?)
    private val cache = ConcurrentHashMap<String, Box>()

    override fun invoke(speciesId: String): SlotUsage? = cache.computeIfAbsent(speciesId) {
        Box(slotUsageOf(it, if (doubles) inputs.liveDoubles else inputs.liveSingles, inputs.file, doubles, data))
    }.usage

    private val files = ConcurrentHashMap<String, Box>()

    /**
     * [speciesId]'s row in the Smogon file whatever the live ladder has. Its spreads are whole ones that players run, and it keeps a Mega
     * and its base form apart; the live rows do neither. Only for judging a set, never shown.
     */
    fun fromFile(speciesId: String): SlotUsage? = files.computeIfAbsent(speciesId) { Box(slotUsageOf(it, null, inputs.file, doubles, data)) }.usage

    override fun equals(other: Any?): Boolean =
        other is SlotUsageLookup && other.inputs === inputs && other.doubles == doubles && other.data === data

    override fun hashCode(): Int = (System.identityHashCode(inputs) * 31 + doubles.hashCode()) * 31 + System.identityHashCode(data)
}
