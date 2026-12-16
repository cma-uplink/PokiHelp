package app.pokihelp.feature.teams

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team

data class TeamWarning(val slot: Int?, val text: String)

/** Everything that would stop the team from being legal in the current regulation (Showdown "Flat Rules": Species Clause, Item Clause). */
fun validateTeam(team: Team, data: GameData, rosterIds: Set<String> = teamRoster(data).mapTo(HashSet()) { it.id }): List<TeamWarning> {
    val out = mutableListOf<TeamWarning>()
    team.slots.forEachIndexed { i, slot ->
        val n = i + 1
        val id = slot.speciesId
        if (id == null) { out += TeamWarning(i, "Slot $n is empty."); return@forEachIndexed }
        val species = data.speciesById[id]
        if (species == null) { out += TeamWarning(i, "Slot $n: this Pokémon is not in the game data."); return@forEachIndexed }
        val name = species.name
        if (id !in rosterIds) out += TeamWarning(i, "$name is not legal in ${data.regulation}.")
        if (slot.ability == null) out += TeamWarning(i, "$name has no ability yet.")
        if (slot.ability != null && slot.ability !in abilityIds(species)) {
            out += TeamWarning(i, "$name can't have ${data.abilitiesById[slot.ability]?.name ?: slot.ability}.")
        }
        if (slot.ability in data.notInChampionsAbilities) {
            out += TeamWarning(i, "$name has ${data.abilitiesById[slot.ability]?.name}, which is not in Champions yet.")
        }
        if (legalSp(data, slot.sp) != slot.sp) out += TeamWarning(i, "$name has more Stat Points than ${data.regulation} allows.")
        if (slot.item != null && slot.item !in data.itemsById) out += TeamWarning(i, "$name holds an item that is not in the game data.")
        if (slot.item in data.notInChampionsItems) out += TeamWarning(i, "$name holds ${data.itemsById[slot.item]?.name}, which is not in Champions yet.")
        val moves = slot.moves.filterNotNull()
        if (moves.isEmpty()) out += TeamWarning(i, "$name has no moves.")
        moves.forEach { m ->
            val move = data.movesById[m]
            when {
                move == null -> out += TeamWarning(i, "$name has a move that is not in the game data.")
                m !in species.learnset -> out += TeamWarning(i, "$name can't learn ${move.name}.")
            }
        }
        moves.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.forEach { m ->
            out += TeamWarning(i, "$name has ${data.movesById[m]?.name ?: m} twice.")
        }
    }
    val filled = team.slots.mapNotNull { s -> s.speciesId?.let(data.speciesById::get)?.let { s to it } }
    filled.groupBy { it.second.num }.values.filter { it.size > 1 }.forEach { same ->
        out += TeamWarning(null, "Species Clause: ${same.joinToString(" and ") { it.second.name }} are the same Pokémon.")
    }
    filled.mapNotNull { it.first.item }.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.forEach { item ->
        out += TeamWarning(null, "Item Clause: more than one Pokémon holds ${data.itemsById[item]?.name ?: item}.")
    }
    return out
}
