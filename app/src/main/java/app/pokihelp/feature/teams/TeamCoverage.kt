package app.pokihelp.feature.teams

import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.brain.battleAbility
import app.pokihelp.core.domain.multiplier

/**
 * How many team members each attacking type hits for more than, less than, or zero damage.
 * [immuneBy]: names of the abilities that make a member immune when its types alone would not.
 */
data class TypeCoverage(val type: String, val weak: Int, val resist: Int, val immune: Int, val immuneBy: List<String> = emptyList()) {
    /** Two or more members weak and fewer answers than that: the team's shared weak spot. */
    val weakSpot: Boolean get() = weak >= 2 && weak > resist + immune
    /** Nobody is weak to, resists or is immune to this type: shown only as a chip in the Neutral row. */
    val neutral: Boolean get() = weak + resist + immune == 0
}

/** One team member as the weakness chart sees it: its battle form's types and ability. */
data class Defender(val types: List<String>, val ability: Ability?)

/**
 * The filled slots as [Defender]s. A member holding its Mega Stone is the Mega, with the Mega's types and ability; otherwise
 * its chosen ability, or none when that choice is still open (see [battleAbility]).
 */
fun teamDefenders(data: GameData, slots: List<TeamSlot>): List<Defender> = slots.mapNotNull { slot ->
    val form = battleSpecies(data, slot) ?: return@mapNotNull null
    // Missing from the data: a title-cased id ("Voltabsorb") rather than the raw id.
    Defender(form.types, battleAbility(slot, form)?.let { id -> data.abilitiesById[id] ?: Ability(id, id.replaceFirstChar { it.uppercase() }, "") })
}

/**
 * The factor [abilityId] puts on [attackType] hits (Showdown), or null when it changes nothing. Filter and Solid Rock only
 * soften super-effective hits, so they stay weak; items (Air Balloon pops after one hit) are not counted. Wonder Guard (only
 * super-effective hits land) needs the hit's [typeMultiplier]; callers that don't pass it don't count Wonder Guard.
 */
fun abilityTypeModifier(abilityId: String?, attackType: String, typeMultiplier: Double? = null): Double? =
    if (abilityId == "wonderguard") typeMultiplier?.let { if (it > 1.0) null else 0.0 } else when (abilityId to attackType) {
        "levitate" to "Ground", "eelevate" to "Ground", "eartheater" to "Ground",
        "voltabsorb" to "Electric", "lightningrod" to "Electric", "motordrive" to "Electric",
        "waterabsorb" to "Water", "stormdrain" to "Water", "dryskin" to "Water",
        "flashfire" to "Fire", "wellbakedbody" to "Fire", "sapsipper" to "Grass" -> 0.0
        "thickfat" to "Fire", "thickfat" to "Ice", "heatproof" to "Fire", "waterbubble" to "Fire", "purifyingsalt" to "Ghost" -> 0.5
        "fluffy" to "Fire" -> 2.0
        "dryskin" to "Fire" -> 1.25
        else -> null
    }

/** Team defense by attacking type in [sortedForGrid] order, counting types and abilities (Levitate), not items (Air Balloon). */
fun teamDefense(chart: TypeChart, members: List<Defender>): List<TypeCoverage> =
    sortedForGrid(ALL_TYPES.map { attacking ->
        val byType = members.map { multiplier(chart, attacking, it.types) }
        val mod = members.mapIndexed { i, d -> abilityTypeModifier(d.ability?.id, attacking, byType[i]) ?: 1.0 }
        val m = byType.zip(mod) { t, a -> t * a }
        val immuneBy = members.indices.filter { byType[it] > 0.0 && mod[it] == 0.0 }.mapNotNull { members[it].ability?.name }.distinct()
        TypeCoverage(attacking, m.count { it > 1.0 }, m.count { it > 0.0 && it < 1.0 }, m.count { it == 0.0 }, immuneBy)
    })

private val TypeCoverage.net get() = weak - resist - immune

/** Weak spots first, then most dangerous (weak minus answers), then type order. */
fun sortedForGrid(list: List<TypeCoverage>): List<TypeCoverage> =
    list.sortedWith(compareByDescending<TypeCoverage> { it.weakSpot }.thenByDescending { it.net }.thenBy { ALL_TYPES.indexOf(it.type) })

/** "2 weak", "1 resist", "1 immune" (zeroes left out), or "Neutral". */
fun countWords(cov: TypeCoverage): List<String> = listOfNotNull(
    cov.weak.takeIf { it > 0 }?.let { "$it weak" },
    cov.resist.takeIf { it > 0 }?.let { "$it resist" },
    cov.immune.takeIf { it > 0 }?.let { "$it immune" },
).ifEmpty { listOf("Neutral") }

/** One line at the top of the weaknesses card: the biggest risk, "No weak spots.", or a prompt when the team is empty. */
fun defenseSummary(list: List<TypeCoverage>): String {
    if (list.all { it.neutral }) return "Add Pokémon to see the summary."
    val top = sortedForGrid(list).first()
    if (top.net <= 0) return "No weak spots."
    val w = countWords(top)
    return "Biggest risk: ${top.type}, " + (if (w.size == 1) w[0] else w.dropLast(1).joinToString(", ") + " and " + w.last()) + "."
}

/** The weaknesses card's sections, each in the order of the list they came from. */
data class DefenseGroups(val weakTo: List<TypeCoverage>, val even: List<TypeCoverage>, val resisted: List<TypeCoverage>, val neutral: List<TypeCoverage>)

/** Weak to: weak > answers. Even: weak == answers > 0. Resisted: answers > weak. Neutral: no counts at all. */
fun defenseGroups(list: List<TypeCoverage>) = DefenseGroups(
    weakTo = list.filter { it.net > 0 },
    even = list.filter { it.net == 0 && !it.neutral },
    resisted = list.filter { it.net < 0 },
    neutral = list.filter { it.neutral },
)

/** "Ground: 1 immune (Levitate)": the counts, and the abilities behind any immunity. */
fun coverageSentence(cov: TypeCoverage): String =
    "${cov.type}: ${countWords(cov).joinToString(", ")}" + if (cov.immuneBy.isEmpty()) "" else " (${cov.immuneBy.joinToString(", ")})"

/** "Immune by ability: Electric (Volt Absorb), Ground (Levitate)" in type order, or null when no ability gives an immunity. */
fun abilityImmunityNote(list: List<TypeCoverage>): String? =
    list.filter { it.immuneBy.isNotEmpty() }.sortedBy { ALL_TYPES.indexOf(it.type) }.takeIf { it.isNotEmpty() }
        ?.joinToString(", ", prefix = "Immune by ability: ") { "${it.type} (${it.immuneBy.joinToString(", ")})" }
