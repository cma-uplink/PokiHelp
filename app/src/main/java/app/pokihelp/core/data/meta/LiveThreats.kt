package app.pokihelp.core.data.meta

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.teams.threatSide

/**
 * The threat list and where it comes from: [ids] most used first, their sets in [format]. [label] names the source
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
 * The live threat list, or null while any of the top [n] still lacks its sets: one list never mixes ladder and Smogon foes,
 * so the caller shows the Smogon list until all of them arrive. [smogon] is the Smogon file's format, read only for spreads
 * ([liveThreatMon]).
 */
fun liveThreats(live: LiveRankings?, smogon: UsageFormat?, data: GameData, n: Int = TOP_THREATS): TopThreats? {
    val l = live ?: return null
    val ids = liveThreatIds(l.format, data, n).ifEmpty { return null }
    val byId = l.format.pokemon.associateBy { it.id }
    if (ids.any { byId[it]?.let(::hasSets) != true }) return null
    val wanted = ids.toSet()
    val format = l.format.copy(pokemon = l.format.pokemon.map { m -> if (m.id in wanted) liveThreatMon(m, smogon?.pokemon?.firstOrNull { it.id == m.id }, data) else m })
    return TopThreats(ids, format, BATTLE_DATA_NAME, l.updated)
}

/**
 * [mon]'s live set for the threat maths, with one spread in [UsageMon.spreads] for [topSet] to read. The API lists natures and
 * SP spreads apart and never says which go together, so this pairs the most common SP spread with the most common nature: a
 * guess, used only here and never stored or shown as observed. The share it carries is the smaller of the two, an upper bound.
 *
 * When the species has no SP rows or no natures (or the SP break the data's rules), the spread falls back to [smogon]'s spreads,
 * the species' Smogon set, when it has any; else to the app's default threat spread ([threatSide]: a + nature and 32 SP on the
 * better attacking stat, 32 Speed, 2 HP).
 */
fun liveThreatMon(mon: UsageMon, smogon: UsageMon?, data: GameData): UsageMon {
    val nature = mon.natures.maxByOrNull { it.p }?.let { n -> Nature.entries.firstOrNull { it.name.equals(n.id, ignoreCase = true) }?.let { it to n.p } }
    val sp = mon.statPoints.maxByOrNull { it.p }
    val paired = if (nature != null && sp != null) SpreadShare("${nature.first.name}:${sp.sp.joinToString("/")}", minOf(nature.second, sp.p)) else null
    val spreads = paired?.takeIf { parseSpread(it.spread, data.rules) != null }?.let(::listOf)
        ?: smogon?.spreads?.takeIf { s -> s.any { parseSpread(it.spread, data.rules) != null } }
        ?: data.speciesById[mon.base ?: mon.id]?.let { species -> threatSide(data, species).let { listOf(SpreadShare("${it.nature.name}:${spText(it.sp)}", 0.0)) } }
        ?: emptyList()
    return mon.copy(spreads = spreads)
}

private fun spText(s: Stats) = listOf(s.hp, s.atk, s.def, s.spa, s.spd, s.spe).joinToString("/")
