package app.pokihelp.feature.dex

import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.DexFilter
import app.pokihelp.core.domain.DexSort
import app.pokihelp.core.domain.dexList
import app.pokihelp.core.domain.normalizeForSearch

enum class DexTab(val label: String) { POKEMON("Pokémon"), MOVES("Moves"), ABILITIES("Abilities"), ITEMS("Items") }

/** Everything the user can set on the Dex tab; the lists are pure functions of this and the game data. */
data class DexFilters(
    val tab: DexTab = DexTab.POKEMON,
    val query: String = "",
    val sort: DexSort = DexSort.NUMBER,
    val types: Set<String> = emptySet(),
    val categories: Set<String> = emptySet(),
)

/** Legal species only: upcoming ones and battle-only formes are hidden (Megas stay, as in Calc). */
fun legalSpecies(data: GameData, f: DexFilters): List<Species> =
    dexList(data, DexFilter(f.query, f.types), f.sort).filter { it.status == "legal" && !it.isBattleOnly }

fun filterMoves(moves: List<Move>, f: DexFilters): List<Move> {
    val q = normalizeForSearch(f.query)
    return moves.filter {
        (q.isEmpty() || normalizeForSearch(it.name).contains(q)) &&
            (f.types.isEmpty() || it.type in f.types) && (f.categories.isEmpty() || it.category in f.categories)
    }.sortedBy { normalizeForSearch(it.name) }
}

fun filterAbilities(abilities: List<Ability>, query: String): List<Ability> {
    val q = normalizeForSearch(query)
    return abilities.filter { q.isEmpty() || normalizeForSearch(it.name).contains(q) }.sortedBy { normalizeForSearch(it.name) }
}

fun filterItems(items: List<Item>, query: String): List<Item> {
    val q = normalizeForSearch(query)
    return items.filter { q.isEmpty() || normalizeForSearch(it.name).contains(q) }.sortedBy { normalizeForSearch(it.name) }
}

fun legalLearners(data: GameData, moveId: String): List<Species> = moveLearners(data, moveId).filter { it.status == "legal" }

fun legalHolders(data: GameData, abilityId: String): List<Species> =
    abilityHolders(data, abilityId).map { it.first }.filter { it.status == "legal" }

/** First sentence-ish line for list rows; the sheet shows the full text. */
fun shortDesc(desc: String): String = desc.lineSequence().firstOrNull().orEmpty().trim()
