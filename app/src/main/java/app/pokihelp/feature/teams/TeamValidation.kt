package app.pokihelp.feature.teams

import app.pokihelp.core.domain.displayName
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Team
import app.pokihelp.feature.teams.page.SheetField

/** [field]: the part of the Pokémon to change, null for the Pokémon itself. [jump]: the slot to open; a clause warning has no [slot] of its own. */
data class TeamWarning(val slot: Int?, val text: String, val field: SheetField? = null, val jump: Int? = slot)

/** Whether [species] learns [moveId] in Champions. The one legality rule for moves: Vs the meta skips the same moves this flags. */
fun canLearn(species: Species, moveId: String): Boolean = moveId in species.learnset

/** Everything that would stop the team from being legal in the current regulation (Showdown "Flat Rules": Species Clause, Item Clause). */
fun validateTeam(team: Team, data: GameData, rosterIds: Set<String> = teamRoster(data).mapTo(HashSet()) { it.id }): List<TeamWarning> {
    val out = mutableListOf<TeamWarning>()
    team.slots.forEachIndexed { i, slot ->
        val n = i + 1
        val id = slot.speciesId
        if (id == null) { out += TeamWarning(i, "Slot $n is empty."); return@forEachIndexed }
        val species = data.speciesById[id]
        if (species == null) { out += TeamWarning(i, "Slot $n: this Pokémon is not in the game data."); return@forEachIndexed }
        val name = displayName(species)
        if (id !in rosterIds) out += TeamWarning(i, "$name is not legal in ${data.regulation}.")
        if (slot.ability == null) out += TeamWarning(i, "$name has no ability yet.", SheetField.ABILITY)
        if (slot.ability != null && slot.ability !in abilityIds(species)) {
            out += TeamWarning(i, "$name can't have ${data.abilitiesById[slot.ability]?.name ?: slot.ability}.", SheetField.ABILITY)
        }
        if (slot.ability in data.notInChampionsAbilities) {
            out += TeamWarning(i, "$name has ${data.abilitiesById[slot.ability]?.name}, which is not in Champions yet.", SheetField.ABILITY)
        }
        if (legalSp(data, slot.sp) != slot.sp) out += TeamWarning(i, "$name has more Stat Points than ${data.regulation} allows.", SheetField.STAT_POINTS)
        if (slot.item != null && slot.item !in data.itemsById) out += TeamWarning(i, "$name holds an item that is not in the game data.", SheetField.ITEM)
        if (slot.item in data.notInChampionsItems) out += TeamWarning(i, "$name holds ${data.itemsById[slot.item]?.name}, which is not in Champions yet.", SheetField.ITEM)
        unusableStoneNote(data, slot)?.let { out += TeamWarning(i, it, SheetField.ITEM) }
        val moves = slot.moves.filterNotNull()
        if (moves.isEmpty()) out += TeamWarning(i, "$name has no moves.", SheetField.MOVES)
        moves.forEach { m ->
            val move = data.movesById[m]
            when {
                move == null -> out += TeamWarning(i, "$name has a move that is not in the game data.", SheetField.MOVES)
                !canLearn(species, m) -> out += TeamWarning(i, "$name can't learn ${move.name}.", SheetField.MOVES)
            }
        }
        moves.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.forEach { m ->
            out += TeamWarning(i, "$name has ${data.movesById[m]?.name ?: m} twice.", SheetField.MOVES)
        }
    }
    val filled = team.slots.mapNotNull { s -> s.speciesId?.let(data.speciesById::get)?.let { s to it } }
    filled.groupBy { it.second.num }.values.filter { it.size > 1 }.forEach { same ->
        out += TeamWarning(null, "Species Clause: ${same.joinToString(" and ") { displayName(it.second) }} are the same Pokémon.", jump = team.slots.lastIndexOf(same.last().first))
    }
    filled.mapNotNull { it.first.item }.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.forEach { item ->
        out += TeamWarning(null, "Item Clause: more than one Pokémon holds ${data.itemsById[item]?.name ?: item}.", SheetField.ITEM, team.slots.indexOfLast { it.item == item && it.speciesId in data.speciesById })
    }
    return out
}
