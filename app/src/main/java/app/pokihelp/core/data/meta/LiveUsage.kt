package app.pokihelp.core.data.meta

import app.pokihelp.core.domain.natureNamed
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.teams.threatSide

/**
 * The usage data maths should read for one format, and its source: the live ladder's ranks with their most common sets
 * ([liveUsage]; [updated] is the day the site built them, "2026-12-22"), else the Smogon file's format ([updated] null).
 * [label] names the source: [BATTLE_DATA_NAME], or the usage file's own label ("Smogon", or "Sample" for the sample file).
 * [format] is null when there is no usage for the format at all. [url] is the source's link: their site when live, else the
 * usage file's. Read it through MetaRepository.bestUsage.
 */
data class BestUsage(
    val format: UsageFormat?, val label: String?, val updated: String? = null, val url: String? = null,
    // Live only: the Smogon file under its own label, for a Pokémon the ladder ranks but whose live set is not held yet (data
    // policy: live first, Smogon fallback, a typical build only when neither has one). Null for Smogon or sample usage.
    val fallback: BestUsage? = null,
) {
    val live: Boolean get() = updated != null
}

/** [BestUsage] for both formats, for a screen whose own state picks the format (the calc's field, the tracker's session). */
data class BestUsagePair(val doubles: BestUsage, val singles: BestUsage) {
    fun of(doubles: Boolean): BestUsage = if (doubles) this.doubles else singles
}

/** The Smogon file's format for [doubles] as a [BestUsage], under the file's own label: what bestUsage falls back to. */
fun UsageFile?.asBest(doubles: Boolean): BestUsage = BestUsage(this?.let { if (doubles) it.doubles else it.singles }, this?.label, url = this?.sourceUrl)

/** [asBest] for both formats. */
fun UsageFile?.asBestPair(): BestUsagePair = BestUsagePair(asBest(true), asBest(false))

/**
 * The weight a rank-only (live) entry stands for where maths needs a usage share: 1 / (rank + 1). It falls as the rank grows
 * and is never 0, so a group of live entries can never sum to 0. It is a prior, not a share: it is never shown.
 */
fun rankWeight(rank: Int): Double = 1.0 / (rank.coerceAtLeast(0) + 1)

/** [m]'s weight in maths: its usage share, or [rankWeight] when [format] is rank-only (live data has no shares). */
fun usageWeight(m: UsageMon, format: UsageFormat?): Double = if (format?.rankOnly == true) rankWeight(m.rank) else m.usage

/**
 * The threat list, built on [BestUsage], and where it comes from: [ids] most used first, their sets in [format]. [label] names the source
 * ([BATTLE_DATA_NAME] or the Smogon file's label; null for the sample order). [updated] is the day the site built live
 * ladder data ("2026-12-22"); null for Smogon or the samples.
 */
data class TopThreats(val ids: List<String>, val format: UsageFormat?, val label: String?, val updated: String? = null)

/** True when [mon] has live sets merged in (rankings alone carry none). */
fun hasSets(mon: UsageMon): Boolean = mon.moves.isNotEmpty() || mon.items.isNotEmpty() || mon.abilities.isNotEmpty()

/** The live ladder's top [n] ids by rank, only those [data] knows. */
fun liveThreatIds(format: UsageFormat, data: GameData, n: Int = TOP_THREATS): List<String> =
    format.pokemon.sortedWith(compareBy({ it.rank }, { it.id })).map { it.id }.filter { it in data.speciesById }.distinct().take(n)

/**
 * Live usage for maths, or null while any of the top [n] still lacks its sets: a consumer then reads the Smogon file whole, so
 * one list never mixes ladder and Smogon entries. Every species with sets gets its paired spread ([liveSetMon]); species with
 * a rank but no sets are left out, so no consumer reads a bare rank as a set. [smogon] is the Smogon file's format, read only
 * for the spread fallback. Ranks stay rank-only (UsageFormat.rankOnly, usage 0.0).
 */
fun liveUsage(live: LiveRankings?, smogon: UsageFormat?, data: GameData, n: Int = TOP_THREATS): BestUsage? {
    val l = live ?: return null
    val ids = liveThreatIds(l.format, data, n).ifEmpty { return null }
    val byId = l.format.pokemon.associateBy { it.id }
    if (ids.any { byId[it]?.let(::hasSets) != true }) return null
    val smogonById = smogon?.pokemon.orEmpty().associateBy { it.id }
    val format = l.format.copy(pokemon = l.format.pokemon.filter(::hasSets).map { m -> liveSetMon(m, smogonById[m.id], data) })
    return BestUsage(format, BATTLE_DATA_NAME, l.updated, BATTLE_DATA_SITE)
}

/**
 * [liveUsage] for the speed tiers (data policy: live first, Smogon only as the fallback): live as soon as the ladder's ranks are
 * shown, without waiting for every one of the top [n]'s sets (the team page's hint lines never fetch them). A top-[n] Pokémon whose
 * sets are not held yet keeps its live rank and takes the spread fallback of [liveSetMon] (its Smogon spread, else the typical one),
 * so the tier list is the ladder's own and the speed notes say some spreads are typical (liveSpreadGuessed). Every species with sets
 * is in, as in [liveUsage]; a rank-only one past the top [n] is not. Null without live ranks.
 */
fun liveSpeedUsage(live: LiveRankings?, smogon: UsageFormat?, data: GameData, n: Int): BestUsage? {
    val l = live ?: return null
    val top = liveThreatIds(l.format, data, n).ifEmpty { return null }.toHashSet()
    val smogonById = smogon?.pokemon.orEmpty().associateBy { it.id }
    val format = l.format.copy(pokemon = l.format.pokemon.filter { hasSets(it) || it.id in top }.map { m -> liveSetMon(m, smogonById[m.id], data) })
    return BestUsage(format, BATTLE_DATA_NAME, l.updated, BATTLE_DATA_SITE)
}

/**
 * [mon]'s live set for maths, with one spread in [UsageMon.spreads] for [topSet] to read. The API lists natures and
 * SP spreads apart and never says which go together, so this pairs the most common SP spread with the most common nature: a
 * guess, used only here and never stored or shown as observed. The share it carries is the smaller of the two, an upper bound.
 *
 * When the species has no SP rows or no natures (or the SP break the data's rules), the spread falls back to [smogon]'s spreads,
 * the species' Smogon set, when it has any; else to the app's default threat spread ([threatSide]: a + nature and 32 SP on the
 * better attacking stat, 32 Speed, 2 HP).
 */
fun liveSetMon(mon: UsageMon, smogon: UsageMon?, data: GameData): UsageMon {
    val spreads = pairedSpread(mon, data)?.let(::listOf)
        ?: smogon?.spreads?.takeIf { s -> s.any { parseSpread(it.spread, data.rules) != null } }
        ?: data.speciesById[mon.base ?: mon.id]?.let { species -> threatSide(data, species).let { listOf(SpreadShare("${it.nature.name}:${spText(it.sp)}", 0.0)) } }
        ?: emptyList()
    return mon.copy(spreads = spreads)
}

/**
 * [best]'s format for set readers (threat lists): a ranked Pokémon whose live set is not held yet takes its Smogon entry from
 * [BestUsage.fallback], keeping its live rank (data policy: Smogon is the fallback); one with no set in either is left out.
 */
fun setsWithFallback(best: BestUsage): UsageFormat? {
    val f = best.format ?: return null
    val smogon = best.fallback?.format?.pokemon.orEmpty().associateBy { it.id }
    return f.copy(pokemon = f.pokemon.mapNotNull { m -> if (hasSets(m)) m else smogon[m.id]?.takeIf(::hasSets)?.copy(rank = m.rank) })
}

/** Where a live Pokémon's spread for maths comes from, in [liveSetMon]'s order: the ladder's own rows, its Smogon set, or a typical build. */
enum class SpreadFrom { LADDER, SMOGON, TYPICAL }

/** [SpreadFrom] for [mon] (a live entry), with [smogon] its Smogon entry, if any: the same choice [liveSetMon] makes. */
fun liveSpreadFrom(mon: UsageMon, smogon: UsageMon?, data: GameData): SpreadFrom = when {
    pairedSpread(mon, data) != null -> SpreadFrom.LADDER
    smogon?.spreads?.any { parseSpread(it.spread, data.rules) != null } == true -> SpreadFrom.SMOGON
    else -> SpreadFrom.TYPICAL
}

/** For live [best]: where each of [ids]' spreads came from ([liveSpreadFrom], the Smogon entry read from [BestUsage.fallback]); empty when not live. */
fun spreadSources(data: GameData, best: BestUsage?, ids: Collection<String>): Set<SpreadFrom> {
    if (best?.live != true) return emptySet()
    val live = best.format?.pokemon.orEmpty().associateBy { it.id }
    val smogon = best.fallback?.format?.pokemon.orEmpty().associateBy { it.id }
    return ids.mapNotNullTo(HashSet()) { id -> live[id]?.let { liveSpreadFrom(it, smogon[id], data) } }
}

/** [mon]'s most common nature and most common SP spread, paired (a guess, see [liveSetMon]); null when either is missing or the SP break the rules. */
private fun pairedSpread(mon: UsageMon, data: GameData): SpreadShare? {
    val nature = liveNatures(mon).firstOrNull()
    val sp = mon.statPoints.maxByOrNull { it.p }
    val paired = if (nature != null && sp != null) SpreadShare("${nature.first.name}:${sp.sp.joinToString("/")}", minOf(nature.second, sp.p)) else null
    return paired?.takeIf { parseSpread(it.spread, data.rules) != null }
}

/**
 * [mon]'s live nature shares, most used first. A ladder row for a nature Champions lacks (Hardy...) counts as Serious, the one
 * neutral nature it has, and adds to Serious's share; unknown ids are skipped.
 */
fun liveNatures(mon: UsageMon): List<Pair<Nature, Double>> =
    mon.natures.mapNotNull { n -> natureNamed(n.id)?.let { it to n.p } }.groupBy({ it.first }, { it.second })
        .map { (n, p) -> n to p.sum() }.sortedByDescending { it.second }

/** True when [mon]'s live set takes its nature and SP from the ladder's own rows; false when [liveSetMon] fell back to a Smogon or default spread. */
fun liveSpreadPaired(mon: UsageMon, data: GameData): Boolean = pairedSpread(mon, data) != null

private fun spText(s: Stats) = listOf(s.hp, s.atk, s.def, s.spa, s.spd, s.spe).joinToString("/")
