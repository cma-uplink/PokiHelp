package app.pokihelp.feature.dex

import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.ownedKey
import app.pokihelp.core.domain.DexFilter
import app.pokihelp.core.domain.DexSort
import app.pokihelp.core.domain.dexList
import app.pokihelp.core.domain.isDirect
import app.pokihelp.core.domain.SearchQuery
import app.pokihelp.core.domain.matchSpecies
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.ParsedQuery
import app.pokihelp.core.domain.inDex
import app.pokihelp.core.domain.searchKey
import app.pokihelp.core.domain.parseQuery
import app.pokihelp.core.domain.QueryFilter
import app.pokihelp.core.domain.SearchStat
import app.pokihelp.core.domain.addToken
import app.pokihelp.core.domain.label
import app.pokihelp.core.domain.removeToken
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.pro.usageSourceText

enum class DexTab(val label: String) { POKEMON("Pokémon"), MOVES("Moves"), ABILITIES("Abilities"), ITEMS("Items") }

/**
 * B6: the Pokémon list's order: [label] on the Sort button ("Sort: No. ▾"), [spoken] for TalkBack. A stat or usage order also
 * shows that value in the right column ([column]); No. and Name keep the column the user picked.
 */
enum class DexOrder(val label: String, val spoken: String, val column: DexColumn?) {
    NUMBER("No.", "Dex number", null), NAME("Name", "Name", null), BST("BST", "Base stat total", DexColumn.BST),
    SPEED("Speed", "Speed", DexColumn.SPE), ATK("Attack", "Attack", DexColumn.ATK), SPA("Sp. Atk", "Special Attack", DexColumn.SPA),
    RANK("Usage", "Usage rank", DexColumn.RANK),
}

/** B6: what the right column of the Pokémon list shows: [head] over it, [spoken] before each row's number. */
enum class DexColumn(val head: String, val spoken: String) {
    BST("BST", "BST"), SPE("Spe", "Speed"), ATK("Atk", "Attack"), SPA("SpA", "Special Attack"), RANK("Rank", "Usage rank"),
}

/** A row's value in [column]: the stat, or "#4" for a usage rank ("—" when the usage list does not rank it). */
fun dexColumnValue(s: Species, column: DexColumn, ranks: Map<String, Int>): String = when (column) {
    DexColumn.BST -> s.baseStats.total.toString()
    DexColumn.SPE -> s.baseStats.spe.toString()
    DexColumn.ATK -> s.baseStats.atk.toString()
    DexColumn.SPA -> s.baseStats.spa.toString()
    DexColumn.RANK -> ranks[s.id]?.let { "#$it" } ?: "\u2014"
}

/**
 * B6: the usage ranks the Dex shows, by species id, and where they come from, as the Usage tab's footer names it: the live
 * ladder (rank only) when the app shows it, else the Smogon file. Null with no usage list for the format.
 */
data class DexRankSource(val ranks: Map<String, Int>, val label: String, val source: String, val url: String)

fun dexRankSource(shown: ShownUsage?, file: UsageFile?): DexRankSource? {
    val f = shown?.format ?: return null
    val ranks = f.pokemon.associate { it.id to it.rank }
    return if (shown.live) DexRankSource(ranks, BATTLE_DATA_NAME, sourceLabel(live = true, updated = dateText(shown.updated.orEmpty())), BATTLE_DATA_SITE)
    else file?.let { DexRankSource(ranks, it.label, usageSourceText(it.label, f), it.sourceUrl) }
}

/** What TalkBack reads for a row's value: "Speed 102", "Usage rank 4", "Usage rank none". */
fun dexColumnSpoken(column: DexColumn, value: String): String =
    "${column.spoken} " + if (column == DexColumn.RANK) value.removePrefix("#").takeIf { it != "\u2014" } ?: "none" else value

/** Everything the user can set on the Dex tab; the lists are pure functions of this and the game data. */
data class DexFilters(
    val tab: DexTab = DexTab.POKEMON,
    val query: String = "",
    val sort: DexOrder = DexOrder.NUMBER,
    val column: DexColumn = DexColumn.BST, // B6: the right column; a stat or usage sort sets it too
    val showForms: Boolean = false, // B5: Megas and other forms as their own rows (off: a "+N forms" tag on the base row)
    val pokemonTypes: List<String> = emptyList(), // oldest first, at most 2; a Pokémon must have all of them
    val moveTypes: Set<String> = emptySet(), // a move matches any of them
    val categories: Set<String> = emptySet(),
    val kinds: Set<MoveKind> = emptySet(), // a move matches any of them
    val ownedOnly: Boolean = false, // My Pokémon only (spec 6.3)
    val favouritesOnly: Boolean = false, // starred on their page
    val savedQueries: Map<DexTab, String> = emptyMap(), // other tabs' queries (filters included), back when the tab is
) {
    /** True when something the current tab shows is narrowing the list. */
    val active: Boolean get() = query.isNotBlank() || when (tab) {
        DexTab.POKEMON -> pokemonTypes.isNotEmpty() || ownedOnly || favouritesOnly
        DexTab.MOVES -> moveTypes.isNotEmpty() || categories.isNotEmpty() || kinds.isNotEmpty()
        else -> false
    }
}

const val MAX_POKEMON_TYPES = 2

/** Selecting a third type drops the oldest one (My Pokémon's bulk add). */
fun List<String>.toggleType(t: String): List<String> = if (t in this) this - t else (this + t).takeLast(MAX_POKEMON_TYPES)

/** Only the current tab's list is filled; the others stay empty. [hiddenForms]: per base id, how many of its forms the list folds into it (B5). */
data class DexRows(
    val species: List<Species> = emptyList(),
    val moves: List<Move> = emptyList(),
    val abilities: List<Ability> = emptyList(),
    val items: List<Item> = emptyList(),
    val hiddenForms: Map<String, Int> = emptyMap(),
) {
    val isEmpty: Boolean get() = species.isEmpty() && moves.isEmpty() && abilities.isEmpty() && items.isEmpty()
}

/**
 * [parsed] is [f]'s query, parsed once per keystroke by the caller; [owned] are My Pokémon ids for [DexFilters.ownedOnly], [favourites]
 * the starred ids for [DexFilters.favouritesOnly]; [ranks] the usage ranks by species id for the Usage order and column.
 */
fun dexRows(
    data: GameData, f: DexFilters, parsed: ParsedQuery = parseQuery(f.query, data), owned: Set<String> = emptySet(), favourites: Set<String> = emptySet(),
    ranks: Map<String, Int> = emptyMap(),
): DexRows = when (f.tab) {
    DexTab.POKEMON -> legalSpecies(data, f, parsed, owned, favourites, ranks).let { all ->
        // B5: a typed name shows every form it matches ("charizard" lists the Megas), so a form is always one search away.
        if (f.showForms || parsed.text.isNotBlank()) DexRows(species = all)
        else foldForms(all, data).let { (shown, hidden) -> DexRows(species = shown, hiddenForms = hidden) }
    }
    DexTab.MOVES -> DexRows(moves = filterMoves(data.moves, f))
    DexTab.ABILITIES -> DexRows(abilities = filterAbilities(data.abilities, f.query))
    DexTab.ITEMS -> DexRows(items = filterItems(data.items, f.query))
}

/**
 * Legal species only: upcoming ones and battle-only formes are hidden (Megas stay, as in Calc). The query may hold filters.
 * [DexFilters.ownedOnly] keeps species whose [ownedKey] is in [owned], so an owned Pokémon's Megas show too; [DexFilters.favouritesOnly]
 * does the same with [favourites].
 */
fun legalSpecies(
    data: GameData, f: DexFilters, parsed: ParsedQuery = parseQuery(f.query, data), owned: Set<String> = emptySet(), favourites: Set<String> = emptySet(),
    ranks: Map<String, Int> = emptyMap(),
): List<Species> {
    val listed = dexList(data, DexFilter(types = f.pokemonTypes.toSet()), if (f.sort == DexOrder.NAME) DexSort.NAME else DexSort.NUMBER).filter {
        it.inDex && (!f.ownedOnly || ownedKey(it) in owned) && (!f.favouritesOnly || it.id in favourites || ownedKey(it) in favourites)
    }
    // Stable sorts over the number order: a tie keeps dex order. Unranked Pokémon follow the ranked ones.
    val sorted = when (f.sort) {
        DexOrder.NUMBER, DexOrder.NAME -> listed
        DexOrder.BST -> listed.sortedByDescending { it.baseStats.total }
        DexOrder.SPEED -> listed.sortedByDescending { it.baseStats.spe }
        DexOrder.ATK -> listed.sortedByDescending { it.baseStats.atk }
        DexOrder.SPA -> listed.sortedByDescending { it.baseStats.spa }
        DexOrder.RANK -> listed.sortedBy { ranks[it.id] ?: Int.MAX_VALUE }
    }
    // Direct matches keep the chosen sort; typo matches follow, closest first (sortedBy is stable).
    return matchSpecies(sorted, parsed).sortedBy { (_, r) -> if (isDirect(r)) 0 else r }.map { it.first }
}

/** A form (a Mega, a regional or other forme) whose base Pokémon is in the data: the base's id, else null. */
internal fun formBaseId(s: Species, data: GameData): String? =
    s.baseSpecies.takeIf { s.forme != null && it != s.id && it in data.speciesById }

/**
 * B5: [list] without the forms whose base Pokémon is also in it, and per base id how many were folded in ("+2 forms"). A form
 * whose base the filters left out (a type only the form has) stays as its own row.
 */
internal fun foldForms(list: List<Species>, data: GameData): Pair<List<Species>, Map<String, Int>> {
    val ids = list.mapTo(HashSet()) { it.id }
    val hidden = HashMap<String, Int>()
    val shown = list.filter { s ->
        val base = formBaseId(s, data)?.takeIf { it in ids } ?: return@filter true
        hidden[base] = (hidden[base] ?: 0) + 1
        false
    }
    return shown to hidden
}

/** The base row's tag for its folded forms: "+1 form", "+3 forms". */
fun formsTag(n: Int): String = if (n == 1) "+1 form" else "+$n forms"

/** Normalizes each name once; direct matches by name, then typo matches closest first. */
private fun <T> byName(list: List<T>, query: String, name: (T) -> String): List<T> {
    val q = SearchQuery.of(query)
    return list.mapNotNull { item ->
        val key = searchKey(name(item))
        q.rank(key)?.let { r -> Triple(if (isDirect(r)) 0 else r, key.text, item) }
    }.sortedWith(compareBy({ it.first }, { it.second })).map { it.third }
}

fun filterMoves(moves: List<Move>, f: DexFilters): List<Move> =
    byName(filterKinds(moves.filter { (f.moveTypes.isEmpty() || it.type in f.moveTypes) && (f.categories.isEmpty() || it.category in f.categories) }, f.kinds), f.query) { it.name }

/** With no search, abilities Champions lacks sort after the rest; a search ranks by name only. */
fun filterAbilities(abilities: List<Ability>, query: String): List<Ability> =
    byName(abilities, query) { it.name }.let { if (normalizeForSearch(query).isEmpty()) it.sortedBy { a -> !a.champions } else it }

fun filterItems(items: List<Item>, query: String): List<Item> = byName(items, query) { it.name }

fun legalLearners(data: GameData, moveId: String): List<Species> =
    moveLearners(data, moveId).filter { it.status == "legal" }.sortedBy { it.num }

/** Champions Pokémon that can have the ability, with the slot it sits in (slots are not shown: every ability is an equal choice). */
fun legalHolders(data: GameData, abilityId: String): List<Pair<Species, AbilitySlot>> =
    abilityHolders(data, abilityId).filter { it.first.status == "legal" }.sortedBy { it.first.num }

/** First sentence-ish line for list rows; the sheet shows the full text. */
fun shortDesc(desc: String): String = desc.lineSequence().firstOrNull().orEmpty().trim()

/**
 * [query] with the picker's [token] added. A stat bound replaces that stat's earlier bound in the same direction (so a range
 * "at least 80, at most 120" stays possible) and an ability replaces the earlier ability; moves add up.
 */
fun addFilter(query: String, token: String, data: GameData): String {
    val new = parseQuery(token, data).filters.firstOrNull() ?: return addToken(query, token)
    val replaced = parseQuery(query, data).filters.filter { f ->
        when {
            new is QueryFilter.StatCompare && f is QueryFilter.StatCompare -> f.stat == new.stat && f.op.first() == new.op.first()
            new is QueryFilter.HasAbility && f is QueryFilter.HasAbility -> true
            else -> false
        }
    }
    // Last first, so each cut leaves the earlier filters' places unchanged.
    return addToken(replaced.sortedByDescending { it.range.first }.fold(query) { q, f -> removeToken(q, f) }, token)
}

/** The filter kinds a chip adds through its own sheet; each chip can also take its kind back to nothing set. */
enum class FilterGroup(val label: String, val many: String) {
    STAT("Stat", "Stats"), MOVE("Move", "Moves"), ABILITY("Ability", "Abilities");

    fun has(f: QueryFilter): Boolean = when (this) {
        STAT -> f is QueryFilter.StatCompare
        MOVE -> f is QueryFilter.Learns
        ABILITY -> f is QueryFilter.HasAbility
    }
}

/** The chip's words: its name when nothing is set, what is set when one is ("Ability: Pressure", "Speed ≥ 100"), else the count. */
fun filterChipLabel(group: FilterGroup, filters: List<QueryFilter>): String {
    val on = filters.filter(group::has)
    val one = on.singleOrNull()
    return when (one) {
        null -> if (on.isEmpty()) group.label else "${group.many}: ${on.size}"
        is QueryFilter.Learns -> "${group.label}: ${one.move.name}"
        is QueryFilter.HasAbility -> "${group.label}: ${one.ability.name}"
        else -> one.label
    }
}

/** [query] without any filter of [group], so its chip goes back to nothing set. */
fun clearFilterGroup(query: String, group: FilterGroup, data: GameData): String =
    // Last first, so each cut leaves the earlier filters' places unchanged.
    parseQuery(query, data).filters.filter(group::has).sortedByDescending { it.range.first }.fold(query) { q, f -> removeToken(q, f) }

/** The first stat whose bounds can't both hold ("speed at least 100" and "at most 80"), or null. */
fun emptyStatRange(filters: List<QueryFilter>): SearchStat? =
    filters.filterIsInstance<QueryFilter.StatCompare>().groupBy { it.stat }.entries.firstOrNull { (_, fs) ->
        val low = fs.maxOf { when (it.op) { ">" -> it.value + 1; ">=", "=" -> it.value; else -> Int.MIN_VALUE } }
        val high = fs.minOf { when (it.op) { "<" -> it.value - 1; "<=", "=" -> it.value; else -> Int.MAX_VALUE } }
        low > high
    }?.key
