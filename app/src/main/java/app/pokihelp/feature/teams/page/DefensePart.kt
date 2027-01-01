package app.pokihelp.feature.teams.page

import app.pokihelp.core.domain.displayName
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.brain.battleAbility
import app.pokihelp.core.domain.damage.RESIST_BERRIES
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.teams.TypeCoverage
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.abilityTypeModifier
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.sortedForGrid
import app.pokihelp.feature.teams.weakness.timesText

/** What a hit of one type does to one member, as [form] (its Mega when it holds the stone). [note]: the ability or item behind it, or still open. */
data class Exposure(val slot: Int, val form: Species, val multiplier: Double, val note: String?)

/** One attacking type against the team: [hits] hold every member, the weakest first. */
data class DefenseTile(val type: String, val hits: List<Exposure>) {
    val counts = TypeCoverage(type, hits.count { it.multiplier > 1.0 }, hits.count { it.multiplier > 0.0 && it.multiplier < 1.0 }, hits.count { it.multiplier == 0.0 })
    /** Members that resist or are immune. */
    val resists: Int get() = counts.resist + counts.immune
    val neutral: Int get() = hits.size - counts.weak - resists
    val open: Boolean get() = counts.weakSpot
    /** Somebody is weak to it and nobody resists: no safe switch. */
    val bare: Boolean get() = counts.weak > 0 && resists == 0
}

/** The 18 types: the open ones first, worst first, then the rest in type order. [noAbility]: members counted by types alone until their ability is chosen. */
data class DefensePart(val types: List<DefenseTile>, val noAbility: List<String> = emptyList()) {
    val open: List<DefenseTile> get() = types.filter { it.open }
    /** The types nobody can switch into, the most weak first; empty while the team is too small to say. */
    val bare: List<DefenseTile> get() = if (filled < BARE_FROM) emptyList() else types.filter { it.bare }.sortedByDescending { it.counts.weak }
    val filled: Int get() = types.firstOrNull()?.hits?.size ?: 0
}

/** From this many Pokémon a type nobody takes is worth a line; before that nearly every type is one. */
internal const val BARE_FROM = 4

fun defensePart(input: AnalysisInput): DefensePart {
    val data = input.data
    val members = input.slots.mapIndexedNotNull { i, s -> battleSpecies(data, s)?.let { Triple(i, s, it) } }
    val tiles = ALL_TYPES.map { t -> DefenseTile(t, members.map { (i, s, form) -> exposure(data, i, s, form, t) }.sortedByDescending { it.multiplier }) }
    val danger = sortedForGrid(tiles.map { it.counts }).map { it.type }
    return DefensePart(
        tiles.sortedWith(compareBy({ !it.open }, { if (it.open) danger.indexOf(it.type) else 0 })), // a stable sort: the rest keeps type order
        members.filter { (_, s, form) -> battleAbility(s, form) == null }.map { it.third.name },
    )
}

private val FLOATS = setOf("levitate", "eelevate")
private val SOFTENS = setOf("filter", "solidrock", "prismarmor")

/** Types, ability and item as the calc counts them. A resist berry works once, so its holder stays weak and the note says so. */
private fun exposure(data: GameData, index: Int, slot: TeamSlot, form: Species, type: String): Exposure {
    val item = slot.item.takeUnless { form.isMega }
    val grounded = type == "Ground" && item == "ironball"
    val byType = multiplier(data.typeChart, type, form.types).let { if (grounded && it == 0.0) multiplier(data.typeChart, type, form.types - "Flying") else it }
    fun mod(ability: String?) = if (grounded && ability in FLOATS) null else abilityTypeModifier(ability, type, byType)
    if (byType == 0.0) return Exposure(index, form, 0.0, null)
    val ability = battleAbility(slot, form)
    fun name(id: String) = data.abilitiesById[id]?.name ?: id.replaceFirstChar { it.uppercase() }
    val byAbility = mod(ability)
    val takes = byType * (byAbility ?: 1.0)
    val balloon = type == "Ground" && item == "airballoon"
    val note = when {
        byAbility != null -> name(ability!!)
        balloon -> "Air Balloon, until it is hit"
        ability == null -> abilityIds(form).mapNotNull { id -> mod(id)?.let { "${timesText(byType * it)} with ${name(id)}" } }.takeIf { it.isNotEmpty() }?.joinToString(", ", postfix = ", not chosen yet")
        ability in SOFTENS && byType > 1.0 -> "${name(ability)}: a quarter less damage"
        else -> null
    }
    val berry = item?.takeIf { RESIST_BERRIES[it] == type && (byType > 1.0 || type == "Normal") && takes > 0.0 }
        ?.let { "${data.itemsById[it]?.name ?: it} halves the first hit" }
    return Exposure(index, form, if (balloon) 0.0 else takes, listOfNotNull(note, berry).joinToString(". ").ifEmpty { null })
}

/** "3 weak, 1 neutral, 2 resist", for the opened tile and TalkBack; zeroes left out. */
fun defenseCounts(tile: DefenseTile): String = listOfNotNull(
    tile.counts.weak.takeIf { it > 0 }?.let { "$it weak" }, tile.neutral.takeIf { it > 0 }?.let { "$it neutral" },
    tile.counts.resist.takeIf { it > 0 }?.let { if (it == 1) "1 resists" else "$it resist" }, tile.counts.immune.takeIf { it > 0 }?.let { "$it immune" },
).joinToString(", ")

/** Who can take the type's hits, best first: "Covered by Corviknight (immune) and Garchomp." */
fun coveredBy(tile: DefenseTile): String {
    val who = tile.hits.filter { it.multiplier < 1.0 }.sortedBy { it.multiplier }.map { displayName(it.form) + if (it.multiplier == 0.0) " (immune)" else "" }
    return if (who.isEmpty()) "Nobody on your team resists it." else "Covered by ${nameList(who)}."
}

/** "A", "A and B", "A, B and C"; past [max] the rest are counted: "A, B, C and 2 more". */
fun nameList(names: List<String>, max: Int = Int.MAX_VALUE): String {
    val shown = if (names.size > max) names.take(max) + "${names.size - max} more" else names
    return if (shown.size < 2) shown.joinToString() else shown.dropLast(1).joinToString(", ") + " and " + shown.last()
}
