package app.pokihelp.feature.dex

import app.pokihelp.feature.pro.percentText
import app.pokihelp.feature.teams.page.inItemCategory
import app.pokihelp.feature.teams.page.ItemCategory
import app.pokihelp.core.data.meta.rankWeight
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.Share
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

enum class DexTab(val label: String) { POKEMON("Pokémon"), MOVES("Moves"), ABILITIES("Abilities"), ITEMS("Items"), CODES("Codes") }

/**
 * B6: the Pokémon list's order: [label] on the Sort button ("Sort: No. ▾"), [title] in the Sort pop-up, [spoken] for TalkBack. A stat or
 * usage order also shows that value in the right column ([column]); No. and Name keep the column of the last one picked.
 */
enum class DexOrder(val label: String, val spoken: String, val column: DexColumn?, val title: String = spoken) {
    NUMBER("No.", "Dex number", null), NAME("Name", "Name", null), BST("BST", "Base stat total", DexColumn.BST),
    HP("HP", "HP", DexColumn.HP), ATK("Attack", "Attack", DexColumn.ATK), DEF("Defense", "Defense", DexColumn.DEF),
    SPA("Sp. Atk", "Special Attack", DexColumn.SPA, "Sp. Atk"), SPD("Sp. Def", "Special Defense", DexColumn.SPD, "Sp. Def"),
    SPEED("Speed", "Speed", DexColumn.SPE), RANK("Usage", "Usage rank", DexColumn.RANK);

    /** Stats, the total and usage start with the best first; number and name start low. */
    val startsHigh: Boolean get() = column != null
}

/** B6: what the right column of the Pokémon list shows: [head] over it, [spoken] before each row's number, [title] in the Sort pop-up. */
enum class DexColumn(val head: String, val spoken: String, val title: String = spoken) {
    BST("BST", "BST", "Base stat total"), HP("HP", "HP"), ATK("Atk", "Attack"), DEF("Def", "Defense"), SPA("SpA", "Special Attack", "Sp. Atk"), SPD("SpD", "Special Defense", "Sp. Def"),
    SPE("Spe", "Speed"), RANK("Rank", "Usage rank"),
}

/** A row's value in [column]: the stat, or "#4" for a usage rank ("—" when the usage list does not rank it). */
fun dexColumnValue(s: Species, column: DexColumn, ranks: Map<String, Int>): String = when (column) {
    DexColumn.BST -> s.baseStats.total.toString()
    DexColumn.HP -> s.baseStats.hp.toString()
    DexColumn.SPE -> s.baseStats.spe.toString()
    DexColumn.DEF -> s.baseStats.def.toString()
    DexColumn.SPD -> s.baseStats.spd.toString()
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
    val picked: String = "", // the Pokémon tab's stat, move and ability filters set in the pop-ups, written like typed ones; shown as chips only
    val sort: DexOrder = DexOrder.NUMBER,
    val column: DexColumn = DexColumn.BST, // B6: the right column; a stat or usage sort sets it too
    val showForms: Boolean = false, // B5: Megas and other forms as their own rows (off: a "+N forms" tag on the base row)
    val pokemonTypes: List<String> = emptyList(), // oldest first, at most 2; a Pokémon must have all of them
    val moveTypes: Set<String> = emptySet(), // a move matches any of them
    val categories: Set<String> = emptySet(),
    val kinds: Set<MoveKind> = emptySet(), // a move matches any of them
    val ownedOnly: Boolean = false, // My Pokémon only (spec 6.3)
    val favouritesOnly: Boolean = false, // starred on their page
    val reversed: Boolean = false, // the other way round than the sort starts ([DexOrder.startsHigh])
    val itemCategory: ItemCategory? = ItemCategory.POPULAR, // the Items tab's chip; null: every item
    val savedQueries: Map<DexTab, String> = emptyMap(), // other tabs' queries (filters included), back when the tab is
) {
    /** Whether the biggest value (or the most used, or Z) stands first. */
    val highFirst: Boolean get() = sort.startsHigh != reversed

    /** True when something the current tab shows is narrowing the list. */
    val active: Boolean get() = query.isNotBlank() || when (tab) {
        DexTab.POKEMON -> picked.isNotBlank() || pokemonTypes.isNotEmpty() || ownedOnly || favouritesOnly
        DexTab.MOVES -> moveTypes.isNotEmpty() || categories.isNotEmpty() || kinds.isNotEmpty()
        else -> false
    }
}

const val MAX_POKEMON_TYPES = 2

/** Selecting a third type drops the oldest one (My Pokémon's bulk add). */
fun List<String>.toggleType(t: String): List<String> = if (t in this) this - t else (this + t).takeLast(MAX_POKEMON_TYPES)

/** What the Pokémon list is narrowed by: the name and filters typed in the search, then the ones set in the pop-ups. */
fun dexParsed(f: DexFilters, data: GameData): ParsedQuery {
    val typed = parseQuery(f.query, data)
    return if (f.picked.isBlank()) typed else typed.copy(filters = typed.filters + parseQuery(f.picked, data).filters)
}

/** Only the current tab's list is filled; the others stay empty. [hiddenForms]: per base id, how many of its forms the list folds into it (B5). */
data class DexRows(
    val species: List<Species> = emptyList(),
    val moves: List<Move> = emptyList(),
    val abilities: List<Ability> = emptyList(),
    val items: List<Item> = emptyList(),
    val hiddenForms: Map<String, Int> = emptyMap(),
    val holders: Map<String, Int> = emptyMap(), // the Abilities tab: how many Champions Pokémon can have each
) {
    val isEmpty: Boolean get() = species.isEmpty() && moves.isEmpty() && abilities.isEmpty() && items.isEmpty()
}

/**
 * [parsed] is [f]'s query, parsed once per keystroke by the caller; [owned] are My Pokémon ids for [DexFilters.ownedOnly], [favourites]
 * the starred ids for [DexFilters.favouritesOnly]; [ranks] the usage ranks by species id for the Usage order and column.
 */
fun dexRows(
    data: GameData, f: DexFilters, parsed: ParsedQuery = dexParsed(f, data), owned: Set<String> = emptySet(), favourites: Set<String> = emptySet(),
    ranks: Map<String, Int> = emptyMap(), itemUsage: ItemUsage = ItemUsage(),
): DexRows = when (f.tab) {
    DexTab.POKEMON -> legalSpecies(data, f, parsed, owned, favourites, ranks).let { all ->
        // B5: a typed name shows every form it matches ("charizard" lists the Megas), so a form is always one search away.
        if (f.showForms || parsed.text.isNotBlank()) DexRows(species = all)
        else foldForms(all, data).let { (shown, hidden) -> DexRows(species = shown, hiddenForms = hidden) }
    }
    DexTab.MOVES -> DexRows(moves = filterMoves(data.moves, f))
    DexTab.ABILITIES -> DexRows(abilities = filterAbilities(data.abilities, f.query), holders = holderCounts(data))
    DexTab.ITEMS -> DexRows(items = dexItems(data, f, itemUsage))
    DexTab.CODES -> DexRows() // its page of its own: CodesTab
}

/**
 * Legal species only: upcoming ones are hidden. Megas and battle forms stay, folded into their base while "Show forms" is off. The query may hold filters.
 * [DexFilters.ownedOnly] keeps species whose [ownedKey] is in [owned], so an owned Pokémon's Megas show too; [DexFilters.favouritesOnly]
 * does the same with [favourites].
 */
fun legalSpecies(
    data: GameData, f: DexFilters, parsed: ParsedQuery = dexParsed(f, data), owned: Set<String> = emptySet(), favourites: Set<String> = emptySet(),
    ranks: Map<String, Int> = emptyMap(),
): List<Species> {
    val listed = dexList(data, DexFilter(types = f.pokemonTypes.toSet()), if (f.sort == DexOrder.NAME) DexSort.NAME else DexSort.NUMBER).filter {
        it.inDex && (!f.ownedOnly || ownedKey(it) in owned) && (!f.favouritesOnly || it.id in favourites || ownedKey(it) in favourites)
    }
    // Stable sorts over the number order: a tie keeps dex order. Unranked Pokémon follow the ranked ones, whichever way round.
    fun byStat(stat: (Species) -> Int) = if (f.highFirst) listed.sortedByDescending(stat) else listed.sortedBy(stat)
    val sorted = when (f.sort) {
        DexOrder.NUMBER -> if (f.highFirst) listed.sortedByDescending { it.num } else listed
        DexOrder.NAME -> if (f.highFirst) listed.asReversed() else listed
        DexOrder.BST -> byStat { it.baseStats.total }
        DexOrder.HP -> byStat { it.baseStats.hp }
        DexOrder.ATK -> byStat { it.baseStats.atk }
        DexOrder.DEF -> byStat { it.baseStats.def }
        DexOrder.SPA -> byStat { it.baseStats.spa }
        DexOrder.SPD -> byStat { it.baseStats.spd }
        DexOrder.SPEED -> byStat { it.baseStats.spe }
        DexOrder.RANK -> listed.sortedBy { ranks[it.id]?.let { r -> if (f.highFirst) r else -r } ?: Int.MAX_VALUE }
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

/** The tag of a Pro row, which has less room: "+1". */
fun formsTagShort(n: Int): String = "+$n"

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

/**
 * How much each item is held across the format: [order] the ids, most held first; [share] their share of all sets, 0..1, which only the
 * Smogon file knows (live data gives the order alone).
 */
data class ItemUsage(val order: List<String> = emptyList(), val share: Map<String, Double> = emptyMap()) {
    /** Each id's place in [order], from 0. */
    val place: Map<String, Int> = order.withIndex().associate { it.value to it.index }
}

/** What the Dex needs of the usage shown: [items], and the [moves] and [abilities], most used first. Worked out once for each usage. */
data class DexUsage(val items: ItemUsage = ItemUsage(), val moves: List<String> = emptyList(), val abilities: List<String> = emptyList())

fun dexUsageOf(f: UsageFormat?): DexUsage = DexUsage(itemUsageOf(f), popularIds(f, abilities = false), popularIds(f, abilities = true))

fun itemUsageOf(f: UsageFormat?): ItemUsage = when {
    f == null -> ItemUsage()
    !f.rankOnly -> ItemUsage(f.itemUsage.map { it.id }, f.itemUsage.associate { it.id to it.pct })
    else -> ItemUsage(liveOrder(f) { it.items })
}

/** Ids in live data, most used first: it has no format-wide counts, so each Pokémon's own shares are weighed by its rank. */
internal fun liveOrder(f: UsageFormat, sets: (UsageMon) -> List<Share>): List<String> =
    f.pokemon.flatMap { m -> sets(m).map { it.id to it.p * rankWeight(m.rank) } }
        .groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }.entries.sortedWith(compareBy({ -it.value }, { it.key })).map { it.key }

/** How many of the most held items the Items tab counts as popular. */
internal const val POPULAR_ITEMS = 30

/** The Items tab's chip in force: "Popular" is every item without usage to say so, or while a name is typed, which finds any item. */
internal fun itemCategoryNow(f: DexFilters, usage: ItemUsage): ItemCategory? =
    f.itemCategory.takeUnless { it == ItemCategory.POPULAR && (usage.order.isEmpty() || f.query.isNotBlank()) }

/** The Items tab: the chosen category, the most held first, then A to Z; a typed name ranks by the name. */
fun dexItems(data: GameData, f: DexFilters, usage: ItemUsage = ItemUsage()): List<Item> {
    val stones = data.species.mapNotNullTo(HashSet()) { it.megaItem }
    val category = itemCategoryNow(f, usage)
    val found = filterItems(data.items.filter { inItemCategory(it, category, stones, usage.order.take(POPULAR_ITEMS).toHashSet()) }, f.query)
    if (f.query.isNotBlank()) return found
    return found.sortedBy { usage.place[it.id] ?: Int.MAX_VALUE }
}

/** An item's right column: its share of all sets ("18.2%", Smogon) or its place ("#4", live); "–" for one nobody holds. */
fun itemUsageText(id: String, usage: ItemUsage): String =
    if (usage.share.isNotEmpty()) usage.share[id]?.let(::usageShareText) ?: "–" else usage.place[id]?.let(::placeText) ?: "–"

/** "#4", for a [place] counted from 0: what live data says instead of a share. */
internal fun placeText(place: Int): String = "#${place + 1}"

/** "18.2%", for a share 0..1 of a whole format. */
internal fun usageShareText(p: Double): String = percentText(p)

/** How many Champions Pokémon can have each ability; the same count as the ability page's list. */
fun holderCounts(data: GameData): Map<String, Int> =
    data.abilities.associate { it.id to 0 } + data.species.filter { it.status == "legal" && !it.isBattleOnly }
        .flatMap { s -> listOfNotNull(s.abilities.slot0, s.abilities.slot1, s.abilities.hidden).distinct() }.groupingBy { it }.eachCount()

/** A Pokémon with how much of its sets run something, 0..1; null when the usage shown does not say. */
data class ShareRow(val species: Species, val share: Double?)

/**
 * [list] with each Pokémon's share of sets that have [id] among its [sets] (moves, abilities or items) in [f], the highest first; the
 * ones [f] says nothing about follow in their own order.
 */
fun byShare(list: List<Species>, id: String, f: UsageFormat?, sets: (UsageMon) -> List<Share>): List<ShareRow> {
    val mons = f?.pokemon.orEmpty().associateBy { it.id }
    return list.map { s -> ShareRow(s, mons[s.id]?.let(sets)?.firstOrNull { it.id == id }?.p?.takeIf { it > 0 }) }.sortedByDescending { it.share ?: -1.0 }
}

fun legalLearners(data: GameData, moveId: String): List<Species> =
    moveLearners(data, moveId).filter { it.status == "legal" }.sortedBy { it.num }

/** Champions Pokémon that can have the ability, with the slot it sits in (slots are not shown: every ability is an equal choice). */
fun legalHolders(data: GameData, abilityId: String): List<Pair<Species, AbilitySlot>> =
    abilityHolders(data, abilityId).filter { it.first.status == "legal" }.sortedBy { it.first.num }

/** First sentence-ish line for list rows; the sheet shows the full text. */
fun shortDesc(desc: String): String = desc.lineSequence().firstOrNull().orEmpty().trim()

/**
 * With the pop-up's [token] added to the picked filters. A stat bound replaces that stat's earlier bound in the same direction (so a range
 * "at least 80, at most 120" stays possible) and an ability replaces the earlier ability, typed ones included; moves add up.
 */
fun DexFilters.addFilter(token: String, data: GameData): DexFilters {
    val new = parseQuery(token, data).filters.firstOrNull() ?: return copy(picked = addToken(picked, token))
    val left = withoutFilters(data) { f ->
        f.raw == new.raw || when {
            new is QueryFilter.StatCompare && f is QueryFilter.StatCompare -> f.stat == new.stat && f.op.first() == new.op.first()
            new is QueryFilter.HasAbility && f is QueryFilter.HasAbility -> true
            else -> false
        }
    }
    return left.copy(picked = addToken(left.picked, token))
}

/** The same for a list whose search holds its filters itself (the Pokémon picker): [query] with [token] added. */
fun addFilter(query: String, token: String, data: GameData): String = DexFilters(query = query).addFilter(token, data).let { addToken(it.query, it.picked) }

/** Without [filter], whether it was typed or picked. */
fun DexFilters.removeFilter(filter: QueryFilter, data: GameData): DexFilters = withoutFilters(data) { it.raw == filter.raw }

/** Without the typed and picked filters that [which] names; what was typed as a name stays. */
fun DexFilters.withoutFilters(data: GameData, which: (QueryFilter) -> Boolean = { true }): DexFilters {
    // Last first, so each cut leaves the earlier filters' places unchanged.
    fun cut(text: String) = parseQuery(text, data).filters.filter(which).sortedByDescending { it.range.first }.fold(text) { q, f -> removeToken(q, f) }
    return copy(query = cut(query), picked = cut(picked))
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

/** A filter on its own chip in the one line under the controls: "Speed 100+" where the filter's label is "Speed ≥ 100". */
fun shortFilterLabel(f: QueryFilter): String = when {
    f is QueryFilter.StatCompare && f.op == ">=" -> "${f.stat.label} ${f.value}+"
    f is QueryFilter.Type -> f.type
    else -> f.label
}

/** What a filter sheet's row says is set: "Speed at least 100", "Protect, Tailwind"; null for nothing. */
fun filterValueText(group: FilterGroup, filters: List<QueryFilter>): String? = filters.filter(group::has).joinToString {
    when (it) {
        is QueryFilter.StatCompare -> "${it.stat.label} " + when (it.op) { ">=" -> "at least"; "<=" -> "at most"; ">" -> "over"; "<" -> "under"; else -> "exactly" } + " ${it.value}"
        is QueryFilter.Learns -> it.move.name
        is QueryFilter.HasAbility -> it.ability.name
        else -> it.label
    }
}.ifEmpty { null }

/** What the empty Items list says when a name was typed inside a category: the category is a filter too. Null without one. */
internal fun itemCategoryOnText(c: ItemCategory?): String? = c?.let { "The ${it.label} filter is on" }

/** "Two filters are on": what the empty list says; null with none. */
fun filtersOnText(n: Int): String? = when {
    n <= 0 -> null
    n == 1 -> "One filter is on"
    else -> (listOf("Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine").getOrNull(n - 2) ?: "$n") + " filters are on"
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

/** The first stat whose bounds can't both hold ("speed at least 100" and "at most 80"), or null. */
fun emptyStatRange(filters: List<QueryFilter>): SearchStat? =
    filters.filterIsInstance<QueryFilter.StatCompare>().groupBy { it.stat }.entries.firstOrNull { (_, fs) ->
        val low = fs.maxOf { when (it.op) { ">" -> it.value + 1; ">=", "=" -> it.value; else -> Int.MIN_VALUE } }
        val high = fs.minOf { when (it.op) { "<" -> it.value - 1; "<=", "=" -> it.value; else -> Int.MAX_VALUE } }
        low > high
    }?.key
