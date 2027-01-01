package app.pokihelp.feature.teams.weakness

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.ownedKey
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.abilityTypeModifier
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.round

/** The finder's modes; [arg] is the route's `mode` value; [phrase] fills the sentence "Show Pokémon that [phrase] …". */
enum class FinderMode(val arg: String, val phrase: String) {
    RESIST("resist", "resist"),
    IMMUNE("immune", "are immune to"),
    /** Its own types hit every chosen type for ×2. */
    HIT("hit", "are strong against"),
    WEAK("weak", "are weak to");

    fun matches(m: Double): Boolean = when (this) {
        RESIST -> m <= 0.5
        IMMUNE -> m == 0.0
        HIT, WEAK -> m >= 2.0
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

/** The types blank: "Ground", "Fire, Water" ; nothing picked: "Any type". */
fun typesPhrase(types: List<String>): String = if (types.isEmpty()) "Any type" else types.joinToString(", ")

/**
 * One match: the multiplier from each selected type (in [FinderMode.HIT] what it does to that type), the ability's name when the match needs it, and the types whose
 * multiplier that ability changed.
 */
data class FinderRow(
    val species: Species, val multipliers: List<Pair<String, Double>>, val ability: String?, val owned: Boolean,
    val changed: Set<String> = emptySet(),
    /** Its place in the usage at hand; null when it is not in it. */
    val rank: Int? = null,
)

/** An odd ability product (Dry Skin's ×2.5, Heatproof's ×⅛) as the nearest standard step: ×0, ¼, ½, 1, 2 or 4. */
fun snapMultiplier(m: Double): Double = if (m <= 0.0) 0.0 else 2.0.pow(round(log2(m)).coerceIn(-2.0, 2.0))

/** The multiplier that decides how well a row matches: its weakest resist, or its mildest weakness (snapped to a standard step). */
fun matchStrength(row: FinderRow, mode: FinderMode): Double =
    snapMultiplier(if (mode == FinderMode.WEAK || mode == FinderMode.HIT) row.multipliers.minOf { it.second } else row.multipliers.maxOf { it.second })

/** Owned first when asked, then the most used, then the best match, then the highest base stat total. */
private fun finderOrder(mode: FinderMode, ownedFirst: Boolean) = compareBy<FinderRow>(
    { ownedFirst && !it.owned }, { it.rank ?: Int.MAX_VALUE }, { if (mode == FinderMode.WEAK || mode == FinderMode.HIT) -matchStrength(it, mode) else matchStrength(it, mode) },
    { -it.species.baseStats.total }, { it.species.num }, { it.species.name },
)

private fun phrase(type: String, raw: Double): String = snapMultiplier(raw).let { m ->
    when {
        m == 0.0 -> "immune to $type"
        m < 1.0 -> "resists $type ${timesText(m)}"
        m > 1.0 -> "weak to $type ${timesText(m)}"
        else -> "neutral to $type"
    }
}

/** Why a row matches, in full for TalkBack: "Levitate: immune to Ground", then the typing's part ("Water/Electric: resists Steel ×½"). */
fun finderReason(row: FinderRow): String {
    val (byAbility, byTyping) = row.multipliers.partition { it.first in row.changed }
    return listOfNotNull(
        row.ability?.takeIf { byAbility.isNotEmpty() }?.let { a -> "$a: " + byAbility.joinToString(", ") { (t, m) -> phrase(t, m) } },
        byTyping.takeIf { it.isNotEmpty() }?.let { ms -> row.species.types.joinToString("/") + ": " + ms.joinToString(", ") { (t, m) -> phrase(t, m) } },
    ).joinToString(" · ")
}

/** Why a row matches, short enough for its line: "Immune to Ground, ×½ Fairy", "Levitate, ×½ Fairy", "Ground hits it for ×2". */
fun finderWhy(row: FinderRow, mode: FinderMode): String {
    if (mode == FinderMode.HIT) return row.multipliers.joinToString(", ") { (t, m) -> "${timesText(snapMultiplier(m))} on $t" }
    val parts = row.multipliers.mapIndexed { i, (type, raw) ->
        val m = snapMultiplier(raw)
        when {
            type in row.changed && row.ability != null -> row.ability + if (m == 0.0) "" else " (${timesText(m)} $type)"
            m == 0.0 -> if (i == 0) "Immune to $type" else "immune to $type"
            i > 0 -> "${timesText(m)} $type"
            m < 1.0 -> "Resists $type ${timesText(m)}"
            else -> "Weak to $type ${timesText(m)}"
        }
    }
    return parts.distinct().joinToString(", ")
}

/**
 * Species that take the mode's multiplier from every one of [types]. With [countAbilities], one of the species' own
 * abilities may make the match (a Pokémon has one ability in battle, so the same ability must do it for every type);
 * an ability that changes nothing is preferred, so an ability shows only when it is needed. No types: no rows.
 * Order: owned first when [ownedFirst], then the most used ([ranks], by species id), the best match and the base stat total.
 */
fun findByMatchup(
    data: GameData, roster: List<Species>, types: List<String>, mode: FinderMode, countAbilities: Boolean,
    owned: Set<String>, ownedFirst: Boolean, ranks: Map<String, Int> = emptyMap(),
): List<FinderRow> {
    if (types.isEmpty()) return emptyList()
    if (mode == FinderMode.HIT) return roster.mapNotNull { sp ->
        val ms = types.map { t -> t to sp.types.maxOf { own -> multiplier(data.typeChart, own, listOf(t)) } }
        if (ms.all { mode.matches(it.second) }) FinderRow(sp, ms, null, ownedKey(sp) in owned, rank = ranks[sp.id]) else null
    }.sortedWith(finderOrder(mode, ownedFirst))
    val rows = roster.mapNotNull { sp ->
        val byType = types.map { multiplier(data.typeChart, it, sp.types) }
        val options = if (countAbilities) abilityIds(sp).map { a -> a to types.mapIndexed { i, t -> byType[i] * (abilityTypeModifier(a, t, byType[i]) ?: 1.0) } } else emptyList()
        val (abilityId, ms) = options.filter { (_, ms) -> ms.all(mode::matches) }.minByOrNull { (_, ms) -> if (ms == byType) 0 else 1 }
            ?: (null to byType).takeIf { !countAbilities && byType.all(mode::matches) } ?: return@mapNotNull null
        val needed = abilityId?.takeIf { ms != byType }?.let { data.abilitiesById[it]?.name ?: it }
        val changed = if (needed == null) emptySet() else types.filterIndexed { i, _ -> ms[i] != byType[i] }.toSet()
        FinderRow(sp, types.zip(ms), needed, ownedKey(sp) in owned, changed, ranks[sp.id])
    }
    return rows.sortedWith(finderOrder(mode, ownedFirst))
}

/** Every owned species once: the saved teams' members ([teamMembers], as [ownedKey]s) and My Pokémon ([collection]). */
fun ownedIds(teamMembers: Collection<String>, collection: Set<String>): Set<String> = LinkedHashSet<String>(collection).apply { addAll(teamMembers) }

/** The species on [teams] as [ownedKey]s (a Mega counts as its base); empty slots and ids [data] does not know are skipped. */
fun teamMemberKeys(data: GameData, teams: List<Team>): Set<String> =
    teams.flatMap { t -> t.slots.mapNotNull { it.speciesId } }.mapNotNullTo(LinkedHashSet()) { id -> data.speciesById[id]?.let(::ownedKey) }
