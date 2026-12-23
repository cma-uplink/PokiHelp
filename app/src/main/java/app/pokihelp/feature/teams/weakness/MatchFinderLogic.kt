package app.pokihelp.feature.teams.weakness

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.TopThreats
import app.pokihelp.core.data.ownedKey
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.meta.liveHeaderText
import app.pokihelp.feature.teams.abilityTypeModifier
import app.pokihelp.feature.teams.usageSourceLabel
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

/** Most-used damaging moves whose types join the attack types. */
const val FINDER_TOP_MOVES = 4

/** How many of today's top threats the start screen suggests. */
const val FINDER_SUGGESTIONS = 6

/**
 * The types that hit back at [species]: its own types (STAB) first, then the types of up to [FINDER_TOP_MOVES] of its
 * most-used damaging moves ([liveTopMoves], most used first; status moves are skipped and do not count toward the four).
 * Each type once. The sentence takes at most [FINDER_MAX_TYPES], so STAB wins the room; the result is in the 18-type order the
 * sentence uses. With no live moves it is the STAB types alone.
 */
fun attackTypesFor(species: Species, liveTopMoves: List<Move>): List<String> {
    val byPriority = (species.types + liveTopMoves.filter { it.category != "Status" }.take(FINDER_TOP_MOVES).map { it.type }).distinct()
    val kept = knownTypes(byPriority).take(FINDER_MAX_TYPES)
    return ALL_TYPES.filter { it in kept }
}

/** Every owned species once: the saved teams' members ([teamMembers], as [ownedKey]s) and My Pokémon ([collection]). */
fun ownedIds(teamMembers: Collection<String>, collection: Set<String>): Set<String> = LinkedHashSet<String>(collection).apply { addAll(teamMembers) }

/** The species on [teams] as [ownedKey]s (a Mega counts as its base); empty slots and ids [data] does not know are skipped. */
fun teamMemberKeys(data: GameData, teams: List<Team>): Set<String> =
    teams.flatMap { t -> t.slots.mapNotNull { it.speciesId } }.mapNotNullTo(LinkedHashSet()) { id -> data.speciesById[id]?.let(::ownedKey) }

/** The start screen's suggestion chips: [ids] in rank order, [source] the one line naming where they come from ("" with none). */
data class FinderSuggestions(val ids: List<String>, val source: String, val live: Boolean)

/**
 * The top [count] threats from [top] (MetaRepository.topThreats: the live ladder, else the Smogon list whole). The source is the
 * live credit with its date, else "Smogon · Reg … · month", else "Sample" for the bundled sample list.
 */
fun finderSuggestions(top: TopThreats, count: Int = FINDER_SUGGESTIONS): FinderSuggestions {
    val ids = top.ids.take(count)
    val source = when {
        ids.isEmpty() -> ""
        top.updated != null -> liveHeaderText(top.updated)
        top.label != null && top.format != null -> usageSourceLabel(false, null, top.label, top.format)
        else -> SAMPLE_LABEL
    }
    return FinderSuggestions(ids, source, live = top.updated != null)
}

/** The advanced view (the sentence with its blanks) opens when types come with the route or the Dex entry asks for it ("1"). */
fun initialAdvanced(types: List<String>, advancedArg: String?): Boolean = knownTypes(types).isNotEmpty() || advancedArg == "1"

/** Rows split for the results: those the player owns first when [ownedFirst] (the "From your teams" section), then the rest. */
fun splitOwned(rows: List<FinderRow>, ownedFirst: Boolean): Pair<List<FinderRow>, List<FinderRow>> =
    if (ownedFirst) rows.partition { it.owned } else emptyList<FinderRow>() to rows

/** Where a picked Pokémon's attack types came from. */
enum class PickBasis { LOADING, TYPES_ONLY, WITH_MOVES }

/** The Pokémon the player asked about; [source] is the usage line behind its moves, set only for [PickBasis.WITH_MOVES]. */
data class FinderPick(val speciesId: String, val basis: PickBasis, val source: String? = null)

/**
 * The start card's one credit line: the pick's own usage line once its moves are in (it covers the chips too), else the
 * suggestion chips' line, which stays while a pick is loading or has types only; null with neither.
 */
fun finderCreditLine(pick: FinderPick?, suggestions: FinderSuggestions): String? = pick?.source ?: suggestions.source.ifEmpty { null }
