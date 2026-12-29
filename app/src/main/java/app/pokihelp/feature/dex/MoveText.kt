package app.pokihelp.feature.dex

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.feature.calc.moveOptions

fun powerText(move: Move): String = if (move.power > 0) move.power.toString() else "—"
fun accuracyText(move: Move): String = move.accuracy?.toString() ?: "—"
fun priorityText(priority: Int): String = if (priority > 0) "+$priority" else priority.toString()

/** Showdown's target ids in plain English; unknown ids are shown as they are. */
fun targetLabel(target: String): String = when (target) {
    "normal" -> "One adjacent Pokémon"
    "adjacentFoe" -> "Adjacent foe"
    "adjacentAlly" -> "Adjacent ally"
    "adjacentAllyOrSelf" -> "User or adjacent ally"
    "any" -> "Any Pokémon"
    "allAdjacent" -> "All adjacent"
    "allAdjacentFoes" -> "All adjacent foes"
    "randomNormal" -> "Random foe"
    "self" -> "User"
    "allies" -> "User and allies"
    "allySide" -> "User's side"
    "allyTeam" -> "User's team"
    "foeSide" -> "Foes' side"
    "all" -> "Whole field"
    "scripted" -> "Varies"
    else -> target
}

/** [targetLabel] in a word or two, for the narrow column of the move page's facts. */
fun targetShort(target: String): String = when (target) {
    "normal", "adjacentFoe", "any" -> "One foe"
    "adjacentAlly" -> "Ally"
    "adjacentAllyOrSelf" -> "Self or ally"
    "allAdjacent" -> "All others"
    "allAdjacentFoes" -> "Both foes"
    "randomNormal" -> "Random foe"
    "self" -> "Self"
    "allies", "allySide" -> "Own side"
    "allyTeam" -> "Own team"
    "foeSide" -> "Foes’ side"
    "all" -> "Field"
    else -> targetLabel(target)
}

/** Handoff §4: a spread move does ×0.75 in Doubles when it hits more than one target. */
fun spreadNote(target: String): String? = when (target) {
    "allAdjacent" -> "Spread move: in Doubles it hits every Pokémon next to the user, its ally too, at 75% power."
    "allAdjacentFoes" -> "Spread move: in Doubles it hits both foes at 75% power."
    else -> null
}

/** [spreadNote] for [move]: a status move has no power to lose, and Expanding Force hits both foes only on Psychic Terrain. */
fun spreadNote(move: Move): String? =
    if (move.id in TERRAIN_SPREAD_MOVES) "Spread move on Psychic Terrain: there, in Doubles, it hits both foes at 75% power."
    else spreadNote(move.target)?.let { if (move.power == 0 && move.category == "Status") it.replace(", its ally too, at 75% power", ", its ally too").replace(" at 75% power", "") else it }

/** Reuses the calc's own move rules, so this sheet and the calc never disagree. */
fun calcSupportNote(data: GameData, species: Species, move: Move): String? {
    val option = moveOptions(data, species).firstOrNull { it.move.id == move.id } ?: return null
    return if (option.supported) null else "The Damage Calc doesn't support this move yet."
}
