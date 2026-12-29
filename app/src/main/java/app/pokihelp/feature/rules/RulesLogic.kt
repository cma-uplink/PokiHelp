package app.pokihelp.feature.rules

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.feature.teams.battleSpecies
import kotlinx.serialization.Serializable

/** The bundled rules file in assets. */
const val RULES_ASSET = "rules.json"

/** How many Pokémon a rule's "Used by" row shows at most. */
const val USED_BY_MAX = 6

/** assets/rules.json: [checked] is the day the rules were last checked against their sources ("2026-12-25"). */
@Serializable
data class RuleFile(val schema: Int, val checked: String, val rules: List<Rule>)

/**
 * One rule card, written in our own words. [body] may hold `{maxSpTotal}`, `{maxSpPerStat}` and `{level}`, filled from data.rules
 * ([fillRuleText]), so SP numbers are never written into the file. [numbers] lists the figures in [body] where Pokémon Champions may
 * differ from the main games; each rule with a number cites [sources] (https links). [moves], [abilities] and [items] are ids whose use
 * puts a Pokémon in "Used by"; [megas] puts the Mega entries there instead. [brief] is the guide's own two or three lines ([body], all of
 * it, opens under them); without one the body is short enough to stand alone. [category] is the chip it is found under ([RuleCategory]).
 */
@Serializable
data class Rule(
    val id: String,
    val title: String,
    val body: String,
    val numbers: List<String> = emptyList(),
    val moves: List<String> = emptyList(),
    val abilities: List<String> = emptyList(),
    val items: List<String> = emptyList(),
    val megas: Boolean = false,
    val sources: List<String> = emptyList(),
    val category: String = "",
    val brief: String? = null,
) {
    /** True when "Used by" can list anyone for this rule. */
    val hasUsers: Boolean get() = moves.isNotEmpty() || abilities.isNotEmpty() || items.isNotEmpty() || megas
}

fun parseRules(text: String): RuleFile = GameJson.decodeFromString(RuleFile.serializer(), text)

/** [text] with the SP and level placeholders filled from [rules] (the game data's own numbers). */
fun fillRuleText(text: String, rules: Rules): String = text
    .replace("{maxSpTotal}", rules.maxSpTotal.toString())
    .replace("{maxSpPerStat}", rules.maxSpPerStat.toString())
    .replace("{level}", rules.level.toString())

/** This rule with its title and body filled ([fillRuleText]). */
fun Rule.filled(rules: Rules): Rule = copy(title = fillRuleText(title, rules), body = fillRuleText(body, rules), brief = brief?.let { fillRuleText(it, rules) })

/** A Pokémon in a rule's "Used by": [species] is the one that battles (a Mega for a Mega entry), [pageId] the Pokémon page to open. */
data class RuleUser(val pageId: String, val species: Species)

/** True when [set]'s usual moves, ability or item (or its Mega form) are what [rule] is about. */
private fun uses(rule: Rule, set: ThreatSet, battle: Species?): Boolean {
    val slot = set.slot
    return slot.moves.any { it != null && it in rule.moves } || slot.ability in rule.abilities || slot.item in rule.items ||
        (rule.megas && battle?.isMega == true)
}

/** Up to [max] of [sets] (most used first) whose usual set uses [rule], in that order, each battling species once. */
fun ruleUsers(rule: Rule, sets: List<ThreatSet>, data: GameData, max: Int = USED_BY_MAX): List<RuleUser> {
    if (!rule.hasUsers) return emptyList()
    return sets.asSequence()
        .mapNotNull { s -> val battle = battleSpecies(data, s.slot); if (battle != null && uses(rule, s, battle)) RuleUser(s.slot.speciesId ?: battle.id, battle) else null }
        .distinctBy { it.species.id }.take(max).toList()
}

/** "Used by" for [rule] from [usage] (null: no usage, so the row hides): its most used Pokémon whose usual set uses it. */
fun usedBy(rule: Rule, data: GameData, usage: UsageFormat?, max: Int = USED_BY_MAX): List<RuleUser> =
    usage?.let { ruleUsers(rule, threatSets(it, data, it.pokemon.size), data, max) }.orEmpty()

/** [usedBy] for every rule at once, so the usual sets are worked out once; keyed by rule id. */
fun usersByRule(rules: List<Rule>, data: GameData, usage: UsageFormat?, max: Int = USED_BY_MAX): Map<String, List<RuleUser>> {
    val sets = usage?.let { threatSets(it, data, it.pokemon.size) } ?: return emptyMap()
    return rules.associate { it.id to ruleUsers(it, sets, data, max) }
}

/** The text a search reads for [rule]: its title, body and, with [data], the names of its moves, abilities and items. */
private fun searchText(rule: Rule, data: GameData?): String = buildString {
    append(rule.title).append(' ').append(rule.brief.orEmpty()).append(' ').append(rule.body)
    if (data != null) {
        rule.moves.forEach { data.movesById[it]?.let { m -> append(' ').append(m.name) } }
        rule.abilities.forEach { data.abilitiesById[it]?.let { a -> append(' ').append(a.name) } }
        rule.items.forEach { data.itemsById[it]?.let { i -> append(' ').append(i.name) } }
    }
}

/** The rules whose title or body (or, with [data], move, ability and item names) hold every word of [query], in file order; all of them for a blank query. */
fun searchRules(rules: List<Rule>, query: String, data: GameData? = null): List<Rule> {
    val words = query.split(' ').map(::normalizeForSearch).filter { it.isNotEmpty() }
    if (words.isEmpty()) return rules
    return rules.filter { r -> normalizeForSearch(searchText(r, data)).let { t -> words.all { it in t } } }
}

/** A source link's site for its one-line label: "serebii.net" from "https://www.serebii.net/...". The link itself when it has no host. */
fun sourceName(url: String): String =
    runCatching { java.net.URI(url).host }.getOrNull()?.removePrefix("www.") ?: url

/** The guide's chips, in their order. */
enum class RuleCategory(val label: String) { CLAUSES("Clauses"), SPEED("Speed"), DAMAGE("Damage"), WEATHER("Weather"), ITEMS("Items"), STATUS("Status") }

/** The rules under [category]; all of them for null. */
fun rulesIn(rules: List<Rule>, category: RuleCategory?): List<Rule> = if (category == null) rules else rules.filter { it.category == category.label }

/** What a source link holds, in two words: what the site's page is about, else the site's name. */
fun sourceLabel(url: String): String = when {
    "/attackdex" in url -> "Move data"
    "/abilitydex" in url -> "Ability data"
    "/items." in url -> "Item data"
    "/statusconditions." in url -> "Status data"
    url.endsWith("/scripts.ts") -> "Damage formula"
    "regulations" in url -> "Regulation rules"
    "pokemon-showdown" in url -> "Battle code"
    else -> sourceName(url)
}
