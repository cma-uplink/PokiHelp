package app.pokihelp.core.data

import app.pokihelp.core.domain.Stat
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import java.io.InputStream

val GameJson = Json { ignoreUnknownKeys = true }

fun parseGameData(text: String): GameData = withAccents(GameJson.decodeFromString(GameData.serializer(), text))

/** Straight from the stream, so the 600 KB file is never held as one String as well. Closes [input]. */
@OptIn(ExperimentalSerializationApi::class)
fun parseGameData(input: InputStream): GameData = input.use { withAccents(GameJson.decodeFromStream(GameData.serializer(), it)) }

// Only entries whose text changes are copied ([withPokemonAccent] returns the same String when there is nothing to change).
private fun withAccents(d: GameData): GameData = d.copy(
    moves = d.moves.map { m -> withPokemonAccent(m.desc).let { if (it === m.desc) m else m.copy(desc = it) } },
    abilities = d.abilities.map { a -> withPokemonAccent(a.desc).let { if (it === a.desc) a else a.copy(desc = it) } },
    items = d.items.map { i -> withPokemonAccent(i.desc).let { if (it === i.desc) i else i.copy(desc = it) } },
)

private val POKEMON_WORD = Regex("\\bPokemon\\b")

/** Showdown's descriptions write "Pokemon"; the app says "Pokémon". Text only: ids and names stay as the data has them. */
internal fun withPokemonAccent(text: String): String = if ("Pokemon" in text) POKEMON_WORD.replace(text, "Pokémon") else text

@Serializable
data class GameData(
    val schemaVersion: Int,
    val dataVersion: Long,
    val generatedAt: String,
    val showdownCommit: String,
    val regulation: String,
    val rules: Rules,
    val species: List<Species>,
    val moves: List<Move>,
    val abilities: List<Ability>,
    val items: List<Item>,
    val typeChart: Map<String, Map<String, Double>>,
) {
    @Transient val speciesById: Map<String, Species> = species.associateBy { it.id }
    @Transient val movesById: Map<String, Move> = moves.associateBy { it.id }
    @Transient val abilitiesById: Map<String, Ability> = abilities.associateBy { it.id }
    @Transient val itemsById: Map<String, Item> = items.associateBy { it.id }
    /** Every item that Mega Evolves somebody. */
    @Transient val megaStones: Set<String> = species.mapNotNullTo(HashSet()) { it.megaItem }
    /** Gen 9 abilities Champions does not have yet: the calc can still try them, marked. */
    @Transient val notInChampionsAbilities: Set<String> = abilities.filterNot { it.champions }.mapTo(HashSet()) { it.id }
    /** Mega Stones kept only so upcoming Megas resolve: no Pokémon in Champions can use them yet. */
    @Transient val notInChampionsItems: Set<String> =
        species.filter { it.isUpcoming }.mapNotNullTo(HashSet()) { it.megaItem } - species.filterNot { it.isUpcoming }.mapNotNullTo(HashSet()) { it.megaItem }
}

@Serializable
data class Rules(val level: Int, val maxSpPerStat: Int, val maxSpTotal: Int)

@Serializable
data class Stats(val hp: Int, val atk: Int, val def: Int, val spa: Int, val spd: Int, val spe: Int) {
    val total: Int get() = hp + atk + def + spa + spd + spe
    operator fun get(stat: Stat): Int = when (stat) {
        Stat.HP -> hp; Stat.ATK -> atk; Stat.DEF -> def
        Stat.SPA -> spa; Stat.SPD -> spd; Stat.SPE -> spe
    }
    companion object { val ZERO = Stats(0, 0, 0, 0, 0, 0) }
}

@Serializable
data class Abilities(
    @SerialName("0") val slot0: String,
    @SerialName("1") val slot1: String? = null,
    @SerialName("H") val hidden: String? = null,
)

@Serializable
data class Species(
    val id: String,
    val num: Int,
    val name: String,
    val types: List<String>,
    val baseStats: Stats,
    val abilities: Abilities,
    val baseSpecies: String,
    val forme: String? = null,
    val megaItem: String? = null,
    val status: String,
    val learnset: List<String>,
    val spriteId: String,
    val battleOnly: String? = null,
    val weightkg: Double = 0.0, // schema 2; 0 only in hand-made test data
) {
    val isMega: Boolean get() = forme?.contains("Mega") == true
    val isUpcoming: Boolean get() = status == "upcoming"
    /** Forms that exist only mid-battle (Aegislash-Blade, Mimikyu-Busted...); Megas are excluded because they're chosen via a Mega Stone. */
    val isBattleOnly: Boolean get() = battleOnly != null && !isMega
    /** The Pokémon a team holds for a form it only takes in battle (Aegislash for Aegislash-Blade); its own id for every other one. */
    val outOfBattleId: String get() = if (isBattleOnly) baseSpecies else id
}

@Serializable
data class Move(
    val id: String,
    val name: String,
    val type: String,
    val category: String,
    val power: Int,
    val accuracy: Int? = null,
    val pp: Int,
    val priority: Int,
    val target: String,
    val desc: String,
    // Schema 2, for the damage calc. Defaults keep hand-made data and older files readable.
    val flags: List<String> = emptyList(), // contact, punch, bite, sound, pulse, slicing, bullet, charge, noparentalbond; kinds only: wind, powder, dance, heal
    val recoil: Boolean = false,           // recoil or crash damage (Reckless)
    val secondary: Boolean = false,        // has effects Sheer Force removes
    val willCrit: Boolean = false,
) {
    fun has(flag: String): Boolean = flag in flags
}

/** [champions] false: a Gen 9 ability Champions does not have (yet). Pickers list it last, greyed but still choosable. */
@Serializable data class Ability(val id: String, val name: String, val desc: String, val champions: Boolean = true)
@Serializable data class Item(val id: String, val name: String, val desc: String, val fling: Int? = null)
