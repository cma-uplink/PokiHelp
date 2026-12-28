package app.pokihelp.feature.teams.page

import app.pokihelp.core.domain.brain.Bans
import app.pokihelp.core.data.meta.liveNatures
import app.pokihelp.core.domain.brain.SetContext
import app.pokihelp.core.domain.brain.repairSet
import app.pokihelp.core.domain.isNeutral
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
import kotlin.math.roundToInt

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
    val natures = if (live) liveNatures(mon)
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
 * (Item Clause). A neutral nature (Serious, or an old Hardy) with no Stat Points counts as no nature chosen. Live numbers fill only what the ladder lists: the most
 * common nature, never a guessed Stat Point spread.
 */
fun filledFromMostUsed(slot: TeamSlot, used: MostUsed, otherItems: Set<String>): TeamSlot {
    val spare = used.moves.map { it.first.id }.filter { it !in slot.moves }.toMutableList()
    val spread = if (slot.sp != Stats.ZERO) null else used.spreads.firstOrNull { slot.nature.isNeutral || it.first == slot.nature }
    val liveNature = used.natures.firstOrNull()?.first?.takeIf { used.live && slot.nature.isNeutral && slot.sp == Stats.ZERO }
    return slot.copy(
        ability = slot.ability ?: used.abilities.firstOrNull()?.first?.id,
        item = slot.item ?: used.items.firstOrNull { it.first.id !in otherItems }?.first?.id,
        nature = spread?.first ?: liveNature ?: slot.nature, sp = spread?.second ?: slot.sp,
        moves = slot.moves.map { it ?: spare.removeFirstOrNull() },
    )
}

/** These choices without the blocked moves and items: Autofill never brings one in (the chips still show what players run). */
internal fun MostUsed.without(bans: Bans): MostUsed =
    if (bans.none) this else copy(moves = moves.filter { it.first.id !in bans.moves }, items = items.filter { it.first.id !in bans.items })

/** What the Autofill button would make of [slot]: null when nothing is left to fill, and then the button does not show. */
fun autofillFor(slot: TeamSlot, used: MostUsed, otherItems: Set<String>): TeamSlot? =
    filledFromMostUsed(slot, used, otherItems).takeIf { it != slot }

/**
 * What "Reset to most used" makes of a full [slot]: its moves, item, ability and nature replaced with the most used set, filled the
 * way Autofill fills an empty slot (Item Clause too: never an item in [otherItems]). Stat Points stay. A part with no most used
 * pick keeps what it has, and moves the usage lists too few of are kept after the most used ones. Null when the set already is
 * the most used set, and then the button does not show.
 */
fun resetToMostUsed(slot: TeamSlot, used: MostUsed, otherItems: Set<String>): TeamSlot? {
    val blank = TeamSlot(speciesId = slot.speciesId, moves = slot.moves.map { null })
    val top = filledFromMostUsed(blank, used, otherItems)
    // Kept move places (the Keep lock) never change, as in Fit team; the rest fill from most used, then the slot's own moves.
    val kept = slot.keep.filter { it in slot.moves.indices && slot.moves[it] != null }.toSet()
    val keptMoves = kept.mapNotNull { slot.moves[it] }.toSet()
    val fill = (top.moves.filterNotNull() + slot.moves.filterNotNull()).distinct().filter { it !in keptMoves }
        .take(slot.moves.size - kept.size).iterator()
    val placed = slot.moves.indices.map { i -> if (i in kept) slot.moves[i] else if (fill.hasNext()) fill.next() else null }
    // The same four moves in another order are the same set: the slot keeps its order.
    val moves = if (placed.filterNotNull().toSet() == slot.moves.filterNotNull().toSet()) slot.moves else placed
    val reset = slot.copy(
        ability = top.ability ?: slot.ability,
        item = top.item ?: slot.item,
        nature = if (top.nature != blank.nature) top.nature else slot.nature,
        moves = moves,
    )
    return reset.takeIf { it != slot }
}

/**
 * [filled], what Autofill or Reset makes of [slot], with its parts made to agree ([repairSet]): each part is the most used on its own,
 * and together they can fight (Choice Scarf with Protect). A part the user chose never changes, so Autofill's result is repaired only
 * for a set with no moves, item, nature or Stat Points of its own yet; [all] (Reset, which keeps the Stat Points) swaps only an item that
 * fights the moves. Null when that is [slot].
 */
fun soundMostUsed(data: GameData, slot: TeamSlot, filled: TeamSlot?, used: MostUsed, otherItems: Set<String>, all: Boolean): TeamSlot? {
    if (filled == null) return null
    val blank = slot.moves.all { it == null } && slot.item == null && slot.nature.isNeutral && slot.sp == Stats.ZERO
    if (!all && !blank) return filled
    val sound = repairSet(data, filled, SetContext(taken = otherItems, usual = used.items.map { it.first.id }))
    return (if (all) filled.copy(item = sound.item) else sound).takeIf { it != slot }
}

/** One "Most used" chip: the name, its share (0..1), whether the slot has it now, and what a tap does. */
internal class MostUsedOption(val name: String, val share: Double, val on: Boolean, val onPick: () -> Unit)

/** A share as the chips show it: 0.349 is 35. */
internal fun sharePercent(share: Double): Int = (share * 100).roundToInt()

/** The chips worth a place: a share that rounds to 0% is noise ("Light Clay 0%"), but the slot's own pick always stays. */
internal fun shownOptions(options: List<MostUsedOption>): List<MostUsedOption> = options.filter { it.on || sharePercent(it.share) > 0 }
