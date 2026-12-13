package app.pokihelp.feature.teams

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.calc.withSp
import app.pokihelp.feature.calc.calcRoster

/** Species a team can hold: the calc roster without Megas. A Mega comes from its base form holding the stone, as in the game. */
fun teamRoster(data: GameData): List<Species> = calcRoster(data).filter { !it.isMega }

fun abilityIds(species: Species): List<String> = with(species.abilities) { listOfNotNull(slot0, slot1, hidden).distinct() }

/** Moves the species learns that exist in the data, by name. */
fun learnableMoves(data: GameData, species: Species): List<Move> = species.learnset.mapNotNull(data.movesById::get).sortedBy { it.name }

/** A new Pokémon starts a fresh build; only the held item carries over. */
fun slotWithSpecies(slot: TeamSlot, species: Species): TeamSlot =
    TeamSlot(speciesId = species.id, ability = species.abilities.slot0, item = slot.item)

fun slotWithMove(slot: TeamSlot, index: Int, moveId: String?): TeamSlot =
    slot.copy(moves = List(MOVES_PER_SLOT) { i -> if (i == index) moveId else slot.moves.getOrNull(i) })

/** Level-50 stats, or null for an empty slot or a species missing from the data. */
fun slotStats(data: GameData, slot: TeamSlot): Stats? {
    val species = slot.speciesId?.let(data.speciesById::get) ?: return null
    return statsAt50(species.baseStats, legalSp(data, slot.sp), slot.nature, data.rules.maxSpPerStat)
}

/** [sp] clamped to the current rules; data updates can lower the limits under a saved team. */
fun legalSp(data: GameData, sp: Stats): Stats =
    Stat.entries.fold(Stats.ZERO) { acc, st -> withSp(acc, st, sp[st], data.rules.maxSpPerStat, data.rules.maxSpTotal) }

/** "Team 1", "Team 2"... the first unused. */
fun newTeamName(existing: List<String>): String = generateSequence(1) { it + 1 }.map { "Team $it" }.first { it !in existing }

/** "Rain copy", then "Rain copy 2"... */
fun copyName(name: String, existing: List<String>): String =
    generateSequence(1) { it + 1 }.map { if (it == 1) "$name copy" else "$name copy $it" }.first { it !in existing }

fun duplicateTeam(team: Team, newId: String, existing: List<String>): Team = team.copy(id = newId, name = copyName(team.name, existing))
