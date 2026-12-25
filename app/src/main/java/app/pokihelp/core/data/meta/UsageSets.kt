package app.pokihelp.core.data.meta

import app.pokihelp.core.domain.natureNamed
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.legalSp

/** "Adamant:2/32/0/0/0/32" -> (ADAMANT, Stats); null when malformed, a nature is unknown or SP break the data rules. */
fun parseSpread(s: String, rules: Rules): Pair<Nature, Stats>? {
    val (name, numbers) = s.split(':').takeIf { it.size == 2 } ?: return null
    val nature = natureNamed(name) ?: return null // a Hardy spread reads as Serious: Champions has no Hardy
    val sp = numbers.split('/').map { it.trim().toIntOrNull() ?: return null }.takeIf { it.size == 6 } ?: return null
    if (sp.any { it !in 0..rules.maxSpPerStat } || sp.sum() > rules.maxSpTotal) return null
    return nature to Stats(sp[0], sp[1], sp[2], sp[3], sp[4], sp[5])
}

/** At most this many damaging moves are wanted before a status move is swapped out. */
private const val MIN_DAMAGING = 2

/** A usage entry as a team slot: species = [UsageMon.base] ?: id; item = top item (the stone for Megas; skipped when
 *  missing from data or in notInChampionsItems); ability = top ability legal for the battle form; moves = top 4 by share,
 *  then while fewer than 2 are supported damaging moves the lowest-share status move is swapped for the next damaging one;
 *  nature + SP = top parseable spread (legalSp), else Serious and 0 SP. Null when the species is not in [data]. */
fun topSet(mon: UsageMon, data: GameData): TeamSlot? {
    val species = data.speciesById[mon.base ?: mon.id] ?: return null
    // The first usable item by share; "" (nothing) or an unknown or not-yet-in-Champions item gives no item.
    val item = mon.items.sortedByDescending { it.p }.firstOrNull { it.id == "" || (it.id in data.itemsById && it.id !in data.notInChampionsItems) }
        ?.id?.takeIf { it.isNotEmpty() }
    // The slot holds the team species, so its ability must be one that species has (a Mega entry lists the Mega's own).
    val legal = abilityIds(species)
    val ability = mon.abilities.sortedByDescending { it.p }.firstOrNull { it.id in legal }?.id ?: species.abilities.slot0
    val damaging = moveOptions(data, species).filter { it.supported }.mapTo(HashSet()) { it.move.id }
    val learnable = mon.moves.sortedByDescending { it.p }.map { it.id }.filter { it in data.movesById && it in species.learnset }.distinct()
    val moves = learnable.take(MOVES_PER_SLOT).toMutableList()
    val spare = learnable.drop(MOVES_PER_SLOT).filter { it in damaging }.toMutableList()
    while (moves.count { it in damaging } < MIN_DAMAGING && spare.isNotEmpty()) {
        val status = moves.indexOfLast { it !in damaging }.takeIf { it >= 0 } ?: break
        moves[status] = spare.removeAt(0)
    }
    val (nature, sp) = mon.spreads.sortedByDescending { it.p }.firstNotNullOfOrNull { parseSpread(it.spread, data.rules) } ?: (Nature.SERIOUS to Stats.ZERO)
    return TeamSlot(
        speciesId = species.id, ability = ability, item = item, nature = nature, sp = legalSp(data, sp),
        moves = List(MOVES_PER_SLOT) { moves.getOrNull(it) },
    )
}

data class ThreatSet(val mon: UsageMon, val slot: TeamSlot, val label: String) // label "Charizard-Mega-Y" display name via battleSpecies

/** The [n] most used entries that resolve in [data], by rank, Megas as their own rows. */
fun threatSets(format: UsageFormat, data: GameData, n: Int): List<ThreatSet> =
    format.pokemon.sortedWith(compareBy({ it.rank }, { it.id })).asSequence()
        .mapNotNull { m -> topSet(m, data)?.let { slot -> ThreatSet(m, slot, battleSpecies(data, slot)?.let(::displayName) ?: m.id) } }
        .take(n).toList()

/** A team-preview species and its Mega entries (base first), e.g. charizard -> [charizard, charizardmegax, charizardmegay]. */
fun previewGroup(format: UsageFormat, baseId: String): List<UsageMon> =
    format.pokemon.filter { it.id == baseId || it.base == baseId }.sortedWith(compareBy({ it.id != baseId }, { it.rank }, { it.id }))

enum class Mover { RISING, FALLING, NEW }
/** [delta] in share points (0.031 = +3.1); when [places] it is ladder places instead (4.0 = up 4), for live data, which has no shares. */
data class MoverRow(val mon: UsageMon, val kind: Mover, val delta: Double, val places: Boolean = false)

private const val MOVE_MIN = 0.005 - 1e-9 // shares are stored rounded: 0.005 must count
private const val NEW_MIN = 0.01 - 1e-9
private const val MOVERS_PER_KIND = 10

/** Rising: delta >= +0.005, top 10 by delta. Falling: delta <= -0.005, top 10 by -delta. New: prevUsage null and usage >= 0.01. */
fun movers(format: UsageFormat): List<MoverRow> {
    val changed = format.pokemon.mapNotNull { m -> m.prevUsage?.let { MoverRow(m, Mover.RISING, m.usage - it) } }
    val rising = changed.filter { it.delta >= MOVE_MIN }.sortedWith(compareBy({ -it.delta }, { it.mon.id })).take(MOVERS_PER_KIND)
    val falling = changed.filter { it.delta <= -MOVE_MIN }.sortedWith(compareBy({ it.delta }, { it.mon.id })).take(MOVERS_PER_KIND)
        .map { it.copy(kind = Mover.FALLING) }
    val new = format.pokemon.filter { it.prevUsage == null && it.usage >= NEW_MIN }.sortedWith(compareBy({ it.rank }, { it.id }))
        .map { MoverRow(it, Mover.NEW, it.usage) }
    return rising + falling + new
}
