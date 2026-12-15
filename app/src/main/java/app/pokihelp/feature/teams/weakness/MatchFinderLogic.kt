package app.pokihelp.feature.teams.weakness

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.ownedKey
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.abilityTypeModifier

/** The finder's modes; [arg] is the route's `mode` value. [word] goes in "Immune with Levitate". */
enum class FinderMode(val arg: String, val label: String, val word: String) {
    RESIST("resist", "Resists", "Resists"), IMMUNE("immune", "Immune", "Immune"), WEAK("weak", "Weak to", "Weak");

    fun matches(m: Double): Boolean = when (this) {
        RESIST -> m <= 0.5
        IMMUNE -> m == 0.0
        WEAK -> m >= 2.0
    }

    companion object {
        /** Unknown or missing: Resists. */
        fun parse(s: String?): FinderMode = entries.firstOrNull { it.arg.equals(s?.trim(), ignoreCase = true) } ?: RESIST
    }
}

enum class FinderSort(val label: String) { OWNED("Owned first"), NUMBER("No."), BST("BST") }

/** Route types to known ones: canonical case ("ground" -> "Ground"), each once, in the given order; unknown ones dropped. */
fun knownTypes(types: List<String>): List<String> =
    types.mapNotNull { t -> ALL_TYPES.firstOrNull { it.equals(t.trim(), ignoreCase = true) } }.distinct()

/** One match: the multiplier from each selected type, and the ability's name when the match needs it. */
data class FinderRow(val species: Species, val multipliers: List<Pair<String, Double>>, val ability: String?, val owned: Boolean)

/** "Ground ×0, Ice ×½", then " · Immune with Levitate" when an ability made the match. */
fun finderLine(row: FinderRow, mode: FinderMode): String =
    row.multipliers.joinToString(", ") { (t, m) -> "$t ${timesText(m)}" } + (row.ability?.let { " · ${mode.word} with $it" } ?: "")

/**
 * Species that take the mode's multiplier from every one of [types]. With [countAbilities], one of the species' own
 * abilities may make the match (a Pokémon has one ability in battle, so the same ability must do it for every type);
 * an ability that changes nothing is preferred, so "with X" shows only when X is needed. No types: no rows.
 */
fun findByMatchup(
    data: GameData, roster: List<Species>, types: List<String>, mode: FinderMode, countAbilities: Boolean,
    owned: Set<String>, sort: FinderSort,
): List<FinderRow> {
    if (types.isEmpty()) return emptyList()
    val rows = roster.mapNotNull { sp ->
        val byType = types.map { multiplier(data.typeChart, it, sp.types) }
        val options = if (countAbilities) abilityIds(sp).map { a -> a to types.mapIndexed { i, t -> byType[i] * (abilityTypeModifier(a, t) ?: 1.0) } } else emptyList()
        val (abilityId, ms) = options.filter { (_, ms) -> ms.all(mode::matches) }.minByOrNull { (_, ms) -> if (ms == byType) 0 else 1 }
            ?: (null to byType).takeIf { !countAbilities && byType.all(mode::matches) } ?: return@mapNotNull null
        val needed = abilityId?.takeIf { ms != byType }?.let { data.abilitiesById[it]?.name ?: it }
        FinderRow(sp, types.zip(ms), needed, ownedKey(sp) in owned)
    }
    return when (sort) {
        FinderSort.OWNED -> rows.sortedWith(compareBy({ !it.owned }, { it.species.num }, { it.species.name }))
        FinderSort.NUMBER -> rows.sortedWith(compareBy({ it.species.num }, { it.species.name }))
        FinderSort.BST -> rows.sortedWith(compareBy({ -it.species.baseStats.total }, { it.species.num }, { it.species.name }))
    }
}
