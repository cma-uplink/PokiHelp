package app.pokihelp.core.domain

import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species

/** Typo budget: short queries stay exact so "char" never pulls in Chandelure. */
internal fun maxEdits(queryLength: Int): Int = when {
    queryLength < 5 -> 0
    queryLength < 8 -> 1
    else -> 2
}

/**
 * Edit distance (adjacent swaps cost 1) between [q] and the closest prefix of [name], or null when it is over [max].
 * Prefix distance lets "charizrd" match "charizardmegax".
 */
internal fun prefixDistance(q: String, name: String, max: Int): Int? {
    val m = q.length
    val n = name.length
    if (m - max > n) return null
    var prev2 = IntArray(n + 1)
    var prev = IntArray(n + 1) { it }
    var cur = IntArray(n + 1)
    for (i in 1..m) {
        cur[0] = i
        var rowMin = cur[0]
        for (j in 1..n) {
            val cost = if (q[i - 1] == name[j - 1]) 0 else 1
            var v = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            if (i > 1 && j > 1 && q[i - 1] == name[j - 2] && q[i - 2] == name[j - 1]) v = minOf(v, prev2[j - 2] + 1)
            cur[j] = v
            if (v < rowMin) rowMin = v
        }
        if (rowMin > max) return null
        val t = prev2; prev2 = prev; prev = cur; cur = t
    }
    return prev.min().takeIf { it <= max }
}

/**
 * How well normalized [name] matches normalized query [q]: 0 exact, 1 prefix, 2 substring, 3 + edits for a typo match,
 * null for no match. An empty query matches everything at 0.
 */
fun matchRank(name: String, q: String): Int? = when {
    q.isEmpty() || name == q -> 0
    name.startsWith(q) -> 1
    name.contains(q) -> 2
    else -> prefixDistance(q, name, maxEdits(q.length))?.let { 3 + it }
}

/** True for exact, prefix and substring matches; false for typo matches. */
fun isDirect(rank: Int): Boolean = rank <= 2

/** The best match for a filter value: lowest rank, then the shorter name (so "thunder" is Thunder, not Thunderbolt). */
private fun <T> bestMatch(items: List<T>, value: String, name: (T) -> String): T? {
    val q = normalizeForSearch(value)
    if (q.isEmpty()) return null
    return items.mapNotNull { item -> matchRank(normalizeForSearch(name(item)), q)?.let { Triple(it, name(item).length, item) } }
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

/** One filter found in the query. [raw] is its exact text, so removing its chip removes just that. */
sealed interface QueryFilter {
    val raw: String
    data class Type(override val raw: String, val type: String) : QueryFilter
    data class StatCompare(override val raw: String, val stat: SearchStat, val op: String, val value: Int) : QueryFilter
    data class Learns(override val raw: String, val move: Move) : QueryFilter
    data class HasAbility(override val raw: String, val ability: Ability) : QueryFilter
    /** A value nothing matched: shown as a warning chip and ignored. */
    data class Unknown(override val raw: String, val what: String, val value: String) : QueryFilter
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

/** [text] is the name part (raw, not normalized); [filters] are in the order typed. */
data class ParsedQuery(val text: String, val filters: List<QueryFilter>) {
    val hasFilters: Boolean get() = filters.any { it !is QueryFilter.Unknown }
    fun matches(s: Species): Boolean = filters.all { it.matches(s) }
}

// Stat comparison (spaces around the sign allowed), key:"quoted value", key:value, or a plain word.
private val TOKEN = Regex(
    """(?i)(?<![\w])(${STAT_WORDS.keys.sortedByDescending { it.length }.joinToString("|")})\s*(>=|<=|>|<|=)\s*(\d+)(?![\w])""" +
        """|\b(type|move|ability):("[^"]*"?|\S*)|\S+""",
)

fun parseQuery(raw: String, data: GameData): ParsedQuery {
    val words = mutableListOf<String>()
    val filters = mutableListOf<QueryFilter>()
    for (m in TOKEN.findAll(raw)) {
        val g = m.groupValues
        when {
            g[1].isNotEmpty() -> filters += QueryFilter.StatCompare(m.value, STAT_WORDS.getValue(g[1].lowercase()), g[2], g[3].toInt())
            g[4].isNotEmpty() -> {
                val value = g[5].trim('"').trim()
                if (value.isEmpty()) continue // still typing "move:"
                filters += when (g[4].lowercase()) {
                    "type" -> bestMatch(ALL_TYPES, value) { it }?.let { QueryFilter.Type(m.value, it) }
                    "move" -> bestMatch(data.moves, value) { it.name }?.let { QueryFilter.Learns(m.value, it) }
                    else -> bestMatch(data.abilities, value) { it.name }?.let { QueryFilter.HasAbility(m.value, it) }
                } ?: QueryFilter.Unknown(m.value, g[4].lowercase(), value)
            }
            else -> words += m.value
        }
    }
    return ParsedQuery(words.joinToString(" "), filters)
}

/** The query without one filter's text, spaces tidied. */
fun removeToken(query: String, raw: String): String {
    val i = query.indexOf(raw)
    if (i < 0) return query
    return (query.substring(0, i) + " " + query.substring(i + raw.length)).trim().replace(Regex("\\s+"), " ")
}

/** Appends a filter token the sheet built. */
fun addToken(query: String, token: String): String = (query.trim() + " " + token).trim()

/** Species matching [parsed]: filters first, then the name text; each paired with its match rank. */
fun matchSpecies(species: List<Species>, parsed: ParsedQuery): List<Pair<Species, Int>> {
    val q = normalizeForSearch(parsed.text)
    return species.filter(parsed::matches).mapNotNull { s -> matchRank(normalizeForSearch(s.name), q)?.let { s to it } }
}
