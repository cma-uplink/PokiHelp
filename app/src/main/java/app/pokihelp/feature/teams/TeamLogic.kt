package app.pokihelp.feature.teams

import app.pokihelp.core.data.meta.safeLink
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.calc.isCalcItem
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.attackerRoster
import app.pokihelp.feature.calc.defaultMoveId
import app.pokihelp.feature.calc.moveOptions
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

/** The Keep locks after move place [place] gets [moveId]: clearing it drops its lock; a hand-picked move keeps it. */
fun keepAfterMove(keep: Set<Int>, place: Int, moveId: String?): Set<Int> = if (moveId == null) keep - place else keep

/**
 * The slot with its chosen move at place [from] moved to where the chosen move at place [to] is (drag to reorder, or TalkBack's
 * Move up / Move down); the moves between shift by one. The chosen moves come first and the empty places after them, so an empty
 * place in the middle closes up. A place's Keep lock travels with its move. An empty [from], or a [to] past the chosen moves,
 * changes nothing / goes to the last chosen move's place.
 */
fun slotWithMovesReordered(slot: TeamSlot, from: Int, to: Int): TeamSlot {
    val chosen = slot.moves.withIndex().filter { it.value != null } // (old place, move id), in place order
    val at = chosen.indexOfFirst { it.index == from }
    if (at < 0) return slot
    val target = chosen.indexOfFirst { it.index == to }.takeIf { it >= 0 } ?: (chosen.size - 1)
    val order = chosen.toMutableList().apply { add(target, removeAt(at)) }
    val moves = List(MOVES_PER_SLOT) { i -> order.getOrNull(i)?.value }
    val keep = order.withIndex().filter { (_, m) -> m.index in slot.keep }.map { it.index }.toSet()
    return slot.copy(moves = moves, keep = keep)
}

/** Level-50 stats of [species] (default: the slot's own) with the slot's build, or null for an empty slot or a species missing from the data. */
fun slotStats(data: GameData, slot: TeamSlot, species: Species? = slot.speciesId?.let(data.speciesById::get)): Stats? {
    species ?: return null
    return statsAt50(species.baseStats, legalSp(data, slot.sp), slot.nature, data.rules.maxSpPerStat)
}

/**
 * The form [slot] battles as: its species' Mega when it holds that Mega's stone (the Mega's stats apply from the turn it evolves,
 * as in Showdown), else its species. Null for an empty slot or a species missing from the data.
 */
fun battleSpecies(data: GameData, slot: TeamSlot): Species? {
    val species = slot.speciesId?.let(data.speciesById::get) ?: return null
    return data.species.firstOrNull { it.isMega && it.megaItem == slot.item && megaTeamForm(data, it) == species.id } ?: species
}

/** The Mega Stones that are [species]' own: one for each Mega whose team form it is (Charizard has two, Garchomp two). */
fun ownStones(data: GameData, species: Species): Set<String> =
    data.species.filter { it.isMega && it.megaItem != null && megaTeamForm(data, it) == species.id }.mapTo(HashSet()) { it.megaItem!! }

/** Why [slot]'s Mega Stone does nothing (it belongs to another Pokémon), or null when it is fine or not a stone. */
fun unusableStoneNote(data: GameData, slot: TeamSlot): String? {
    val species = slot.speciesId?.let(data.speciesById::get) ?: return null
    val stone = slot.item ?: return null
    val mega = data.species.firstOrNull { it.isMega && it.megaItem == stone } ?: return null
    if (battleSpecies(data, slot)?.isMega == true) return null
    val owner = data.speciesById[megaTeamForm(data, mega)] ?: return null
    return "${displayName(species)} can't use ${data.itemsById[stone]?.name ?: stone}: it is ${displayName(owner)}'s Mega Stone."
}

const val MEGA_INFO = "Only one can Mega Evolve per battle"

/** [MEGA_INFO] when two or more of [slots] battle as a Mega: legal and free, so an info line and never a problem. */
fun megaInfo(data: GameData, slots: List<TeamSlot>): String? =
    MEGA_INFO.takeIf { slots.count { battleSpecies(data, it)?.isMega == true } >= 2 }

/**
 * The form a team holds for [mega]: the form its battleOnly names (Floette-Eternal, Meowstic-F, Tatsugiri-Droopy), else its
 * base species. baseSpecies alone is wrong for those: "floette" is not in the data, and "meowstic" is the male form.
 */
fun megaTeamForm(data: GameData, mega: Species): String =
    mega.battleOnly?.let { n -> data.species.firstOrNull { it.name == n && !it.isMega } }?.id ?: mega.baseSpecies

/** [sp] clamped to the current rules; data updates can lower the limits under a saved team. */
fun legalSp(data: GameData, sp: Stats): Stats =
    Stat.entries.fold(Stats.ZERO) { acc, st -> withSp(acc, st, sp[st], data.rules.maxSpPerStat, data.rules.maxSpTotal) }

/** "Team 1", "Team 2"... the first unused. */
fun newTeamName(existing: List<String>): String = generateSequence(1) { it + 1 }.map { "Team $it" }.first { it !in existing }

/** "Rain copy", then "Rain copy 2"... */
fun copyName(name: String, existing: List<String>): String =
    generateSequence(1) { it + 1 }.map { if (it == 1) "$name copy" else "$name copy $it" }.first { it !in existing }

fun duplicateTeam(team: Team, newId: String, existing: List<String>): Team = team.copy(id = newId, name = copyName(team.name, existing))

private val STANDINGS = Regex("https://play\\.limitlesstcg\\.com/tournament/\\w+/standings")

/** A team note as shown: the [text] to edit and the tournament [link] it carries, which is a button instead of a long address. */
data class TeamNote(val text: String, val link: String?)

/** Takes the standings link out of [note]: its own last line ([noteWithLink]), or inside the sentence in teams copied before that. */
fun splitNote(note: String): TeamNote {
    val link = STANDINGS.find(note)?.value?.let(::safeLink) ?: return TeamNote(note, null)
    if (note == link) return TeamNote("", link)
    if (note.endsWith("\n$link")) return TeamNote(note.dropLast(link.length + 1), link)
    return TeamNote(note.replaceFirst(": $link.", ".").replaceFirst(link, ""), link)
}

/** The stored note: [text], cut to fit, with [link] kept whole on a last line of its own. */
fun noteWithLink(text: String, link: String?): String =
    if (link == null) text.take(NOTE_MAX_CHARS) else text.take(NOTE_MAX_CHARS - link.length - 1) + "\n" + link
