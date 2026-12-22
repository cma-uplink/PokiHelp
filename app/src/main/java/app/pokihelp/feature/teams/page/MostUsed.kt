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

/**
 * What players run on one Pokémon, most used first, each with its share (0..1). Only what this Pokémon can legally have.
 * [live]: from the live ladder, whose natures are its own shares and which lists no paired spreads (pairing them is a guess).
 */
data class MostUsed(
    val moves: List<Pair<Move, Double>>, val items: List<Pair<Item, Double>>, val abilities: List<Pair<Ability, Double>>,
    val natures: List<Pair<Nature, Double>>, // Smogon: summed from the top spreads only, so a lower bound; live: the ladder's own shares
    val spreads: List<Pair<Nature, Stats>>,
    val live: Boolean = false,
)

/**
 * [mon]'s choices. [live]: [mon] is a live ladder entry; its natures come from the ladder's own nature rows (none when it has
 * none), and its spreads are left out, since the one it carries is a paired guess or a Smogon fallback.
 */
fun mostUsed(mon: UsageMon, data: GameData, species: Species, live: Boolean = false): MostUsed {
    val legal = abilityIds(species)
    val spreads = if (live) emptyList() else mon.spreads.sortedByDescending { it.p }.mapNotNull { s -> parseSpread(s.spread, data.rules)?.let { it to s.p } }
    val natures = if (live) mon.natures.mapNotNull { n -> Nature.entries.firstOrNull { it.name.equals(n.id, ignoreCase = true) }?.let { it to n.p } }.sortedByDescending { it.second }
        else spreads.groupBy({ it.first.first }, { it.second }).mapValues { it.value.sum() }.toList().sortedByDescending { it.second }
    return MostUsed(
        moves = mon.moves.filter { it.id in species.learnset }.sortedByDescending { it.p }.mapNotNull { s -> data.movesById[s.id]?.let { it to s.p } },
        items = usageItems(mon, data),
        abilities = mon.abilities.filter { it.id in legal }.sortedByDescending { it.p }.mapNotNull { s -> data.abilitiesById[s.id]?.let { it to s.p } },
        natures = natures,
        spreads = spreads.map { it.first },
        live = live,
    )
}

/**
 * [slot] with its empty parts filled, most used first; a chosen part never changes. [otherItems]: what the rest of the team holds
 * (Item Clause). Hardy with no Stat Points counts as no nature chosen. Live numbers fill only what the ladder lists: the most
 * common nature, never a guessed Stat Point spread.
 */
fun filledFromMostUsed(slot: TeamSlot, used: MostUsed, otherItems: Set<String>): TeamSlot {
    val spare = used.moves.map { it.first.id }.filter { it !in slot.moves }.toMutableList()
    val spread = if (slot.sp != Stats.ZERO) null else used.spreads.firstOrNull { slot.nature == Nature.HARDY || it.first == slot.nature }
    val liveNature = used.natures.firstOrNull()?.first?.takeIf { used.live && slot.nature == Nature.HARDY && slot.sp == Stats.ZERO }
    return slot.copy(
        ability = slot.ability ?: used.abilities.firstOrNull()?.first?.id,
        item = slot.item ?: used.items.firstOrNull { it.first.id !in otherItems }?.first?.id,
        nature = spread?.first ?: liveNature ?: slot.nature, sp = spread?.second ?: slot.sp,
        moves = slot.moves.map { it ?: spare.removeFirstOrNull() },
    )
}
