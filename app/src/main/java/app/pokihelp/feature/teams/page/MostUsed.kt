package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.data.meta.parseSpread
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.usageItems

/** What players run on one Pokémon, most used first, each with its share (0..1). Only what this Pokémon can legally have. */
data class MostUsed(
    val moves: List<Pair<Move, Double>>, val items: List<Pair<Item, Double>>, val abilities: List<Pair<Ability, Double>>,
    val natures: List<Pair<Nature, Double>>, // the file lists only the top spreads, so a nature's share is a lower bound
    val spreads: List<Pair<Nature, Stats>>,
)

fun mostUsed(mon: UsageMon, data: GameData, species: Species): MostUsed {
    val legal = abilityIds(species)
    val spreads = mon.spreads.sortedByDescending { it.p }.mapNotNull { s -> parseSpread(s.spread, data.rules)?.let { it to s.p } }
    return MostUsed(
        moves = mon.moves.filter { it.id in species.learnset }.sortedByDescending { it.p }.mapNotNull { s -> data.movesById[s.id]?.let { it to s.p } },
        items = usageItems(mon, data),
        abilities = mon.abilities.filter { it.id in legal }.sortedByDescending { it.p }.mapNotNull { s -> data.abilitiesById[s.id]?.let { it to s.p } },
        natures = spreads.groupBy({ it.first.first }, { it.second }).mapValues { it.value.sum() }.toList().sortedByDescending { it.second },
        spreads = spreads.map { it.first },
    )
}

/**
 * [slot] with its empty parts filled, most used first; a chosen part never changes. [otherItems]: what the rest of the team holds
 * (Item Clause). Hardy with no Stat Points counts as no nature chosen.
 */
fun filledFromMostUsed(slot: TeamSlot, used: MostUsed, otherItems: Set<String>): TeamSlot {
    val spare = used.moves.map { it.first.id }.filter { it !in slot.moves }.toMutableList()
    val spread = if (slot.sp != Stats.ZERO) null else used.spreads.firstOrNull { slot.nature == Nature.HARDY || it.first == slot.nature }
    return slot.copy(
        ability = slot.ability ?: used.abilities.firstOrNull()?.first?.id,
        item = slot.item ?: used.items.firstOrNull { it.first.id !in otherItems }?.first?.id,
        nature = spread?.first ?: slot.nature, sp = spread?.second ?: slot.sp,
        moves = slot.moves.map { it ?: spare.removeFirstOrNull() },
    )
}
