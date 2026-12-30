package app.pokihelp.core.domain

import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species

/** A half-typed typo ("incinr") needs five letters: at four, "char" would pull in Chandelure. */
private const val HALF_TYPED_MIN = 5

/** Typo budget: none under four letters (so "chr" never pulls in noise), one edit for four to six, two from seven. */
internal fun maxEdits(queryLength: Int): Int = when {
    queryLength < 4 -> 0
    queryLength < 7 -> 1
    else -> 2
}

/**
 * Damerau-Levenshtein distance (optimal string alignment: an adjacent swap costs 1) between [a] and [b], or null when it is
 * over [max]. The length gap is checked first, and a row whose cells are all over [max] stops the work early.
 */
internal fun editDistance(a: String, b: String, max: Int): Int? {
    val m = a.length
    val n = b.length
    if (kotlin.math.abs(m - n) > max) return null
    var prev2 = IntArray(n + 1)
    var prev = IntArray(n + 1) { it }
    var cur = IntArray(n + 1)
    for (i in 1..m) {
        cur[0] = i
        var rowMin = i
        for (j in 1..n) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            var v = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) v = minOf(v, prev2[j - 2] + 1)
            cur[j] = v
            if (v < rowMin) rowMin = v
        }
        if (rowMin > max) return null
        val t = prev2; prev2 = prev; prev = cur; cur = t
    }
    return prev[n].takeIf { it <= max }
}

/** Match ranks, best first. Exact to nickname are real matches; a typo match is [RANK_TYPO] plus its edits. */
const val RANK_EXACT = 0
const val RANK_PREFIX = 1
const val RANK_WORD = 2
const val RANK_CONTAINS = 3
const val RANK_NICKNAME = 4
const val RANK_TYPO = 5

/** A game-data name prepared once for search: [text] is the whole name squashed ([normalizeForSearch]), [words] its parts. */
class SearchKey(val text: String, val words: List<String>)

// shortcut: grows with every distinct name searched (about 3,000 per data version), never with queries; fine for a session.
private val KEY_CACHE = java.util.concurrent.ConcurrentHashMap<String, SearchKey>()

/** The [SearchKey] for [name], made once and then reused, so a keystroke never redoes it. */
fun searchKey(name: String): SearchKey = KEY_CACHE.getOrPut(name) {
    val words = searchWords(name)
    SearchKey(words.joinToString(""), words)
}

/**
 * A typed search, prepared once per keystroke. [text] is the query squashed, [words] its parts with the region words the
 * screens show ("alolan", "hisuian") turned into the ones the data uses ("alola", "hisui"), so "alolan ninetales" finds
 * Ninetales-Alola. [rank] scores one name against it.
 */
class SearchQuery private constructor(val words: List<String>) {
    val text: String = words.joinToString("")
    val isEmpty: Boolean get() = text.isEmpty()
    private val edits = maxEdits(text.length)
    private val nicknameTargets: List<String> = SearchNicknames.targets(text)

    /**
     * How well [key] matches: [RANK_EXACT], [RANK_PREFIX], [RANK_WORD] (every typed word starts a word of the name, in any
     * order), [RANK_CONTAINS], [RANK_NICKNAME] (a community short name, see [SearchNicknames]), else [RANK_TYPO] plus the
     * fewest edits to the whole name or one of its words; null for no match. An empty query matches everything at 0.
     */
    fun rank(key: SearchKey): Int? {
        val n = key.text
        return when {
            text.isEmpty() || n == text -> RANK_EXACT
            n.startsWith(text) -> RANK_PREFIX
            wordStarts(key.words) -> RANK_WORD
            n.contains(text) -> RANK_CONTAINS
            nicknameTargets.any { it == n || it == key.words.firstOrNull() } -> RANK_NICKNAME
            else -> typoEdits(key)?.let { RANK_TYPO + it }
        }
    }

    fun rank(name: String): Int? = rank(searchKey(name))

    private fun wordStarts(nameWords: List<String>): Boolean {
        if (nameWords.size < 2 && words.size < 2) return false // one word each: the prefix check already covered it
        if (words.size > nameWords.size) return false
        val used = BooleanArray(nameWords.size)
        for (w in words.sortedByDescending { it.length }) {
            val at = nameWords.indices.firstOrNull { !used[it] && nameWords[it].startsWith(w) } ?: return false
            used[at] = true
        }
        return true
    }

    private fun typoEdits(key: SearchKey): Int? {
        if (edits == 0) return null
        var best = editDistance(text, key.text, edits)
        if (key.words.size > 1) for (w in key.words) {
            val limit = best?.let { it - 1 } ?: edits
            if (limit < 0) break
            editDistance(text, w, limit)?.let { best = it }
        }
        if (best != null) return best
        // Half typed: "incinr" is one edit from "incine", the start of Incineroar. One rank below a whole-word typo.
        var half = halfTyped(key.text)
        if (half == null && key.words.size > 1) half = key.words.firstNotNullOfOrNull { halfTyped(it) }
        return half?.plus(1)
    }

    /** Edits between the query and the best start of [target] within the budget, when [target] is longer than the query. */
    private fun halfTyped(target: String): Int? {
        if (text.length < HALF_TYPED_MIN || target.length <= text.length) return null
        var best: Int? = null
        for (len in maxOf(1, text.length - edits)..minOf(target.length - 1, text.length + edits)) {
            val limit = best?.let { it - 1 } ?: edits
            if (limit < 0) break
            editDistance(text, target.substring(0, len), limit)?.let { best = it }
        }
        return best
    }

    companion object {
        private val REGION_WORDS = mapOf("alolan" to "alola", "galarian" to "galar", "hisuian" to "hisui", "paldean" to "paldea")

        fun of(raw: String): SearchQuery = SearchQuery(searchWords(raw).map { REGION_WORDS[it] ?: it })
    }
}

/** [query] (raw, as typed) against [name] (raw game-data name); see [SearchQuery.rank]. For one-off checks: a loop builds one [SearchQuery]. */
fun matchRank(name: String, query: String): Int? = SearchQuery.of(query).rank(name)

/** [normalizeForSearch] for game-data names (species, moves, abilities, items, types), cached so a keystroke never redoes them. */
fun normalizedName(name: String): String = searchKey(name).text

/** Pokémon the Dex lists: every legal one, with its Megas and the forms it takes in battle (Aegislash-Blade, Mimikyu-Busted). */
val Species.inDex: Boolean get() = status == "legal"

/** True for exact, prefix, word, substring and nickname matches; false for typo matches. */
fun isDirect(rank: Int): Boolean = rank < RANK_TYPO

/** The best match for a filter value: lowest rank, then the shorter name (so "thunder" is Thunder, not Thunderbolt). */
private fun <T> bestMatch(items: List<T>, value: String, name: (T) -> String): T? {
    val q = SearchQuery.of(value)
    if (q.isEmpty) return null
    return items.mapNotNull { item -> q.rank(name(item))?.let { Triple(it, name(item).length, item) } }
        .minWithOrNull(compareBy({ it.first }, { it.second }))?.third
}

enum class SearchStat(val label: String) {
    HP("HP"), ATK("Atk"), DEF("Def"), SPA("SpA"), SPD("SpD"), SPE("Speed"), BST("BST");

    fun of(s: Species): Int = with(s.baseStats) {
        when (this@SearchStat) { HP -> hp; ATK -> atk; DEF -> def; SPA -> spa; SPD -> spd; SPE -> spe; BST -> total }
    }

    /** The short token the filter sheet writes. */
    val token: String get() = name.lowercase()
}

private val STAT_WORDS = mapOf(
    "hp" to SearchStat.HP, "atk" to SearchStat.ATK, "attack" to SearchStat.ATK, "def" to SearchStat.DEF, "defense" to SearchStat.DEF,
    "defence" to SearchStat.DEF, "spa" to SearchStat.SPA, "spatk" to SearchStat.SPA, "spd" to SearchStat.SPD, "spdef" to SearchStat.SPD,
    "spe" to SearchStat.SPE, "speed" to SearchStat.SPE, "bst" to SearchStat.BST, "total" to SearchStat.BST,
)

/** One filter found in the query. [raw] is its exact text and [range] where it sits, so removing its chip removes just that one. */
sealed interface QueryFilter {
    val raw: String
    val range: IntRange
    data class Type(override val raw: String, val type: String, override val range: IntRange = IntRange.EMPTY) : QueryFilter
    data class StatCompare(
        override val raw: String, val stat: SearchStat, val op: String, val value: Int, override val range: IntRange = IntRange.EMPTY,
    ) : QueryFilter
    data class Learns(override val raw: String, val move: Move, override val range: IntRange = IntRange.EMPTY) : QueryFilter
    data class HasAbility(override val raw: String, val ability: Ability, override val range: IntRange = IntRange.EMPTY) : QueryFilter
    /** A value nothing matched: shown as a warning chip and ignored. */
    data class Unknown(override val raw: String, val what: String, val value: String, override val range: IntRange = IntRange.EMPTY) : QueryFilter
}

fun QueryFilter.matches(s: Species): Boolean = when (this) {
    is QueryFilter.Type -> type in s.types
    is QueryFilter.StatCompare -> stat.of(s).let { v ->
        when (op) { ">" -> v > value; ">=" -> v >= value; "<" -> v < value; "<=" -> v <= value; else -> v == value }
    }
    is QueryFilter.Learns -> move.id in s.learnset
    is QueryFilter.HasAbility -> ability.id.let { it == s.abilities.slot0 || it == s.abilities.slot1 || it == s.abilities.hidden }
    is QueryFilter.Unknown -> true
}

/** Chip wording: plain words, signs written out where it reads better. */
val QueryFilter.label: String get() = when (this) {
    is QueryFilter.Type -> "$type type"
    is QueryFilter.StatCompare -> "${stat.label} ${op.replace(">=", "≥").replace("<=", "≤")} $value"
    is QueryFilter.Learns -> "Learns ${move.name}"
    is QueryFilter.HasAbility -> "Has ${ability.name}"
    is QueryFilter.Unknown -> "Unknown $what: $value"
}

/**
 * [text] is the name part (raw, not normalized); [filters] are in the order typed. [pending] is true when a filter is still
 * being typed ("spe >" with no number, a bare "type:"); that part is left out until it is complete.
 */
data class ParsedQuery(val text: String, val filters: List<QueryFilter>, val pending: Boolean = false) {
    val hasFilters: Boolean get() = filters.any { it !is QueryFilter.Unknown }
    fun matches(s: Species): Boolean = filters.all { it.matches(s) }
}

private val STAT_ALT = STAT_WORDS.keys.sortedByDescending { it.length }.joinToString("|")

// Stat comparison (spaces around the sign allowed), a stat and sign still missing its number, key:"quoted value",
// key:value, or a plain word. An unclosed quote takes one word, like no quote, so it never swallows the rest.
private val TOKEN = Regex(
    """(?i)(?<![\w])($STAT_ALT)\s*(>=|<=|>|<|=)\s*(\d+)(?![\w])""" +
        """|(?<![\w])($STAT_ALT)\s*(>=|<=|>|<|=)(?!\s*\d)""" +
        """|\b(type|move|ability):("[^"]*"|"?\S*)|\S+""",
)

fun parseQuery(raw: String, data: GameData): ParsedQuery {
    val words = mutableListOf<String>()
    val filters = mutableListOf<QueryFilter>()
    var pending = false
    for (m in TOKEN.findAll(raw)) {
        val g = m.groupValues
        val r = m.range
        when {
            g[1].isNotEmpty() -> filters += QueryFilter.StatCompare(m.value, STAT_WORDS.getValue(g[1].lowercase()), g[2], g[3].toInt(), r)
            g[4].isNotEmpty() -> pending = true // "spe >" with the number still to come
            g[6].isNotEmpty() -> {
                val value = g[7].trim('"').trim()
                if (value.isEmpty()) { pending = true; continue } // still typing "move:"
                filters += when (g[6].lowercase()) {
                    "type" -> bestMatch(ALL_TYPES, value) { it }?.let { QueryFilter.Type(m.value, it, r) }
                    "move" -> bestMatch(data.moves, value) { it.name }?.let { QueryFilter.Learns(m.value, it, r) }
                    else -> bestMatch(data.abilities, value) { it.name }?.let { QueryFilter.HasAbility(m.value, it, r) }
                } ?: QueryFilter.Unknown(m.value, g[6].lowercase(), value, r)
            }
            else -> words += m.value
        }
    }
    return ParsedQuery(words.joinToString(" "), filters, pending)
}

/**
 * The query without [filter]'s text, spaces tidied. Cuts at the filter's own place, so "spe>100 spe>10" loses the right one;
 * if the query changed since it was parsed, falls back to the first copy of its text.
 */
fun removeToken(query: String, filter: QueryFilter): String {
    val r = filter.range
    val at = if (!r.isEmpty() && r.last < query.length && query.substring(r) == filter.raw) r.first else query.indexOf(filter.raw)
    if (at < 0) return query
    return (query.substring(0, at) + " " + query.substring(at + filter.raw.length)).trim().replace(Regex("\\s+"), " ")
}

/** Appends a filter token the sheet built. */
fun addToken(query: String, token: String): String = (query.trim() + " " + token).trim()

/** Species matching [parsed]: filters first, then the name text; each paired with its match rank. */
fun matchSpecies(species: List<Species>, parsed: ParsedQuery): List<Pair<Species, Int>> {
    val q = SearchQuery.of(parsed.text)
    return species.filter(parsed::matches).mapNotNull { s -> q.rank(s.name)?.let { s to it } }
}
