package app.pokihelp.feature.teams.weakness

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.ownedKey
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.abilityTypeModifier
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.round

/** The finder's modes; [arg] is the route's `mode` value; [phrase] fills the sentence "Show Pokémon that [phrase] …". */
enum class FinderMode(val arg: String, val phrase: String, val detail: String) {
    RESIST("resist", "resist", "Take ½ damage or less (immune counts)"),
    IMMUNE("immune", "are immune to", "Take no damage"),
    WEAK("weak", "are weak to", "Take ×2 damage or more");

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

/** Most types the sentence takes: a Pokémon must match every one, and past four almost nothing does. */
const val FINDER_MAX_TYPES = 4

/** Route types to known ones: canonical case ("ground" -> "Ground"), each once, in the given order; unknown ones dropped. */
fun knownTypes(types: List<String>): List<String> =
    types.mapNotNull { t -> ALL_TYPES.firstOrNull { it.equals(t.trim(), ignoreCase = true) } }.distinct()

/** The types blank: "Ground", "Fire, Water" (the sentence puts "all of:" before two or more); nothing picked: "pick types". */
fun typesPhrase(types: List<String>): String = if (types.isEmpty()) "pick types" else types.joinToString(", ")

/**
 * One match: the multiplier from each selected type, the ability's name when the match needs it, and the types whose
 * multiplier that ability changed.
 */
data class FinderRow(
    val species: Species, val multipliers: List<Pair<String, Double>>, val ability: String?, val owned: Boolean,
    val changed: Set<String> = emptySet(),
)

/** One result group: every row whose deciding multiplier is [multiplier]. */
data class FinderGroup(val multiplier: Double, val rows: List<FinderRow>)

/** An odd ability product (Dry Skin's ×2.5, Heatproof's ×⅛) as the nearest standard step: ×0, ¼, ½, 1, 2 or 4. */
fun snapMultiplier(m: Double): Double = if (m <= 0.0) 0.0 else 2.0.pow(round(log2(m)).coerceIn(-2.0, 2.0))

/** The multiplier that decides how well a row matches: its weakest resist, or its mildest weakness (snapped to a standard step). */
fun matchStrength(row: FinderRow, mode: FinderMode): Double =
    snapMultiplier(if (mode == FinderMode.WEAK) row.multipliers.minOf { it.second } else row.multipliers.maxOf { it.second })

/** Rows grouped by [matchStrength], best match first (immune, ¼, ½; or ×4, ×2); rows keep their order inside a group. */
fun groupFinderRows(rows: List<FinderRow>, mode: FinderMode): List<FinderGroup> =
    rows.groupBy { matchStrength(it, mode) }.entries
        .sortedBy { (m, _) -> if (mode == FinderMode.WEAK) -m else m }
        .map { (m, rs) -> FinderGroup(m, rs) }

/** A group's heading word. */
fun groupTitle(m: Double): String = when {
    m == 0.0 -> "Immune"
    m < 0.5 -> "Double resist"
    m < 1.0 -> "Resist"
    m <= 2.0 -> "Weak"
    else -> "Very weak"
}

private fun phrase(type: String, raw: Double): String = snapMultiplier(raw).let { m ->
    when {
        m == 0.0 -> "immune to $type"
        m < 1.0 -> "resists $type ${timesText(m)}"
        m > 1.0 -> "weak to $type ${timesText(m)}"
        else -> "neutral to $type"
    }
}

/** Why a row matches: "Levitate: immune to Ground", then the typing's part ("Water/Electric: resists Steel ×½"). */
fun finderReason(row: FinderRow): String {
    val (byAbility, byTyping) = row.multipliers.partition { it.first in row.changed }
    return listOfNotNull(
        row.ability?.takeIf { byAbility.isNotEmpty() }?.let { a -> "$a: " + byAbility.joinToString(", ") { (t, m) -> phrase(t, m) } },
        byTyping.takeIf { it.isNotEmpty() }?.let { ms -> row.species.types.joinToString("/") + ": " + ms.joinToString(", ") { (t, m) -> phrase(t, m) } },
    ).joinToString(" · ")
}

/**
 * Species that take the mode's multiplier from every one of [types]. With [countAbilities], one of the species' own
 * abilities may make the match (a Pokémon has one ability in battle, so the same ability must do it for every type);
 * an ability that changes nothing is preferred, so an ability shows only when it is needed. No types: no rows.
 * Order: owned first when [ownedFirst], then highest base stat total, then dex number.
 */
fun findByMatchup(
    data: GameData, roster: List<Species>, types: List<String>, mode: FinderMode, countAbilities: Boolean,
    owned: Set<String>, ownedFirst: Boolean,
): List<FinderRow> {
    if (types.isEmpty()) return emptyList()
    val rows = roster.mapNotNull { sp ->
        val byType = types.map { multiplier(data.typeChart, it, sp.types) }
        val options = if (countAbilities) abilityIds(sp).map { a -> a to types.mapIndexed { i, t -> byType[i] * (abilityTypeModifier(a, t, byType[i]) ?: 1.0) } } else emptyList()
        val (abilityId, ms) = options.filter { (_, ms) -> ms.all(mode::matches) }.minByOrNull { (_, ms) -> if (ms == byType) 0 else 1 }
            ?: (null to byType).takeIf { !countAbilities && byType.all(mode::matches) } ?: return@mapNotNull null
        val needed = abilityId?.takeIf { ms != byType }?.let { data.abilitiesById[it]?.name ?: it }
        val changed = if (needed == null) emptySet() else types.filterIndexed { i, _ -> ms[i] != byType[i] }.toSet()
        FinderRow(sp, types.zip(ms), needed, ownedKey(sp) in owned, changed)
    }
    return rows.sortedWith(compareBy({ ownedFirst && !it.owned }, { -it.species.baseStats.total }, { it.species.num }, { it.species.name }))
}
