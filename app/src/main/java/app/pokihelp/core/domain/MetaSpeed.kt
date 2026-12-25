package app.pokihelp.core.domain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.parseSpread

/**
 * One meta Pokémon's Speed: species id and name (Megas as their own form), its level-50 Speed, its usage share 0..1 and its
 * usage [rank]. [rankOnly]: the source has ranks but no shares (live data), so [usage] is 0 and the rank is what to show.
 */
data class MetaSpeedEntry(
    val id: String, val name: String, val speed: Int, val usage: Double, val spriteId: String = id, val type: String = "normal", val rank: Int = 0,
    val rankOnly: Boolean = false,
)

/**
 * How a Speed compares with the meta. [share] = [outspeeds] / [total], 0..1. Each list is by usage rank (most used first).
 * [outspeeds]: Pokémon slower than you; [ties]: same Speed; [outspedBy]: Pokémon faster than you.
 */
data class MetaSpeedShare(
    val share: Double,
    val outspeeds: List<MetaSpeedEntry>,
    val ties: List<MetaSpeedEntry>,
    val outspedBy: List<MetaSpeedEntry>,
) {
    /** How many Pokémon were compared (at most the `top` asked for). */
    val total: Int get() = outspeeds.size + ties.size + outspedBy.size
}

/** How many of the most used Pokémon a Speed is compared with; live screens load this many species' sets. */
const val META_SPEED_TOP = 50

/** "Outspeeds 71% of the top 50": a Speed against the most used Pokémon of the real usage data. */
object MetaSpeed {
    /**
     * Compares [speed] (a final Speed, after any modifiers the caller applies) with the [top] most used Pokémon of [usage]'s
     * doubles or singles format. Each meta Pokémon runs its most used spread's nature and Speed SP (Serious, 0 SP when it has
     * no readable spread), unmodified. Entries whose species is missing from [data] are skipped. Null when there is no usage
     * data for the format or nothing could be compared.
     */
    fun outspeedShare(speed: Int, doubles: Boolean, data: GameData, usage: UsageFile?, top: Int = META_SPEED_TOP): MetaSpeedShare? =
        outspeedShare(speed, data, if (doubles) usage?.doubles else usage?.singles, top)

    /**
     * [outspeedShare] against [format]'s top [top] by rank, each counted once: live data (rank-only) has no shares, and none are
     * needed, since the share is a count. Its entries carry their rank to show instead of a share.
     */
    fun outspeedShare(speed: Int, data: GameData, format: UsageFormat?, top: Int = META_SPEED_TOP): MetaSpeedShare? {
        format ?: return null
        val entries = format.pokemon.sortedWith(compareBy({ it.rank }, { it.id })).asSequence().mapNotNull { mon ->
            val species = data.speciesById[mon.id] ?: data.speciesById[mon.base ?: return@mapNotNull null] ?: return@mapNotNull null
            val (nature, sp) = mon.spreads.sortedByDescending { it.p }.firstNotNullOfOrNull { parseSpread(it.spread, data.rules) }
                ?: (Nature.SERIOUS to Stats.ZERO)
            val spe = statsAt50(species.baseStats, Stats.ZERO.copy(spe = sp.spe), nature, data.rules.maxSpPerStat).spe
            MetaSpeedEntry(species.id, displayName(species), spe, mon.usage, species.spriteId, species.types.first(), mon.rank, format.rankOnly)
        }.take(top).toList()
        if (entries.isEmpty()) return null
        val faster = entries.filter { speed > it.speed }
        return MetaSpeedShare(
            share = faster.size.toDouble() / entries.size,
            outspeeds = faster,
            ties = entries.filter { speed == it.speed },
            outspedBy = entries.filter { speed < it.speed },
        )
    }
}
