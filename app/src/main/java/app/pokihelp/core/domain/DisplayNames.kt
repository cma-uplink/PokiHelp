package app.pokihelp.core.domain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species

private val REGION_ADJECTIVE = mapOf("Alola" to "Alolan", "Galar" to "Galarian", "Hisui" to "Hisuian", "Paldea" to "Paldean")

/**
 * What the screens call a species: "Garchomp-Mega-Z" -> "Mega Garchomp Z", "Persian-Alola" -> "Alolan Persian",
 * "Tauros-Paldea-Combat" -> "Paldean Tauros (Combat)". Other names stay as Showdown writes them. Display only: ids, search and
 * exported Showdown text keep [Species.name].
 */
fun displayName(species: Species): String {
    if (species.isMega) return "Mega " + species.name.split('-').filter { it != "Mega" }.joinToString(" ")
    val forme = species.forme ?: return species.name
    val parts = forme.split('-')
    val adjective = REGION_ADJECTIVE[parts.first()] ?: return species.name
    val base = species.name.removeSuffix("-$forme").takeIf { it != species.name } ?: return species.name
    val variant = parts.drop(1).joinToString(" ")
    return if (variant.isEmpty()) "$adjective $base" else "$adjective $base ($variant)"
}

/** [displayName] of the species with [speciesId]; the id itself when the data lacks it. */
fun displayName(data: GameData, speciesId: String): String = data.speciesById[speciesId]?.let(::displayName) ?: speciesId
