package app.pokihelp.core.domain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species

private val REGION_ADJECTIVE = mapOf("Alola" to "Alolan", "Galar" to "Galarian", "Hisui" to "Hisuian", "Paldea" to "Paldean")

/**
 * What the screens call a species: "Garchomp-Mega-Z" -> "Mega Garchomp Z", "Persian-Alola" -> "Alolan Persian",
 * "Tauros-Paldea-Combat" -> "Paldean Tauros (Combat)", "Indeedee" -> "Indeedee-M" ([GENDER_SPLIT_BASES]). Other names stay as Showdown writes them. Display only: ids, search and
 * exported Showdown text keep [Species.name].
 */
fun displayName(species: Species): String {
    if (species.isMega) return "Mega " + species.name.split('-').filter { it != "Mega" }.joinToString(" ")
    val forme = species.forme ?: return if (species.id in GENDER_SPLIT_BASES) "${species.name}-M" else species.name
    val parts = forme.split('-')
    val adjective = REGION_ADJECTIVE[parts.first()] ?: return species.name
    val base = species.name.removeSuffix("-$forme").takeIf { it != species.name } ?: return species.name
    val variant = parts.drop(1).joinToString(" ")
    return if (variant.isEmpty()) "$adjective $base" else "$adjective $base ($variant)"
}

/**
 * Base forms whose female form is its own species with other stats or abilities ("Indeedee-F"): the base is the male one, so it
 * shows as "Indeedee-M" (owner 2026-12-25). Ids, search and Showdown text keep "Indeedee". A test checks this list against the data.
 */
val GENDER_SPLIT_BASES: Set<String> = setOf("meowstic", "indeedee", "basculegion", "oinkologne")

/** [displayName] of the species with [speciesId]; the id itself when the data lacks it. */
fun displayName(data: GameData, speciesId: String): String = data.speciesById[speciesId]?.let(::displayName) ?: speciesId
