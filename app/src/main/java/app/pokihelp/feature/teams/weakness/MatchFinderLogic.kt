package app.pokihelp.feature.teams.weakness

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.TopThreats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.topSet
import app.pokihelp.core.data.ownedKey
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.damage.SURE_KO
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.meta.liveHeaderText
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.abilityTypeModifier
import app.pokihelp.feature.teams.countersAgainst
import app.pokihelp.feature.teams.defaultBuild
import app.pokihelp.feature.teams.threatOf
import app.pokihelp.feature.teams.usageMon
import app.pokihelp.feature.teams.usageSourceLabel
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.round
import kotlinx.serialization.Serializable

/** The finder's modes; [arg] is the route's `mode` value; [phrase] fills the sentence "Show Pokémon that [phrase] …". */
enum class FinderMode(val arg: String, val phrase: String) {
    RESIST("resist", "resist"),
    IMMUNE("immune", "are immune to"),
    /** Its own types hit every chosen type for ×2. */
    HIT("hit", "hit hard"),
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
    /** Its own type that hits the picked Pokémon for ×4, when that is why it is here. */
    val hitsBack: String? = null,
    /** The move that knocks the picked Pokémon out in one hit before it falls itself, by the damage calc. */
    val knocksOut: String? = null,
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

/** The same for an answer to one Pokémon, whose own types are [stab]: "Earthquake OHKOs it", "Immune to both its types", "Resists Fighting", "Psychic hits it for ×4". */
fun answerWhy(row: FinderRow, stab: List<String>): String {
    row.knocksOut?.let { return "$it OHKOs it" }
    row.hitsBack?.let { return "$it hits it for ×4" }
    val softer = row.multipliers.filter { it.second < 1.0 }
    val own = softer.filter { it.first in stab }
    val immune = own.filter { it.second == 0.0 }.map { it.first }
    val by = row.ability?.let { " ($it)" }.orEmpty()
    return when {
        immune.size == 2 -> "Immune to both its types$by"
        immune.isNotEmpty() -> "Immune to ${immune.single()}$by"
        own.isNotEmpty() -> "Resists ${own.joinToString(" and ") { it.first }}$by"
        else -> "Resists ${softer.joinToString(", ") { it.first }}$by"
    }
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

/** What the damage calc and the usage add to the answers to one Pokémon: its [mainType] and the [moves] that knock it out, by species id. */
data class FoeFacts(val mainType: String? = null, val moves: Map<String, String> = emptyMap())

/**
 * Who answers [foe]: every Pokémon that resists all it hits with ([types]), every one that resists its main attack ([FoeFacts.mainType]) and
 * is not weak to its other own type, every one whose own type hits it for ×4 and that takes no more than ×1 from the foe's own types, and
 * every one that knocks it out in one hit first ([FoeFacts.moves]).
 */
fun answersTo(
    data: GameData, roster: List<Species>, foe: Species, types: List<String>, countAbilities: Boolean, owned: Set<String>, ownedFirst: Boolean, ranks: Map<String, Int>,
    facts: FoeFacts = FoeFacts(),
): List<FinderRow> {
    val found = LinkedHashMap<String, FinderRow>()
    fun add(rows: List<FinderRow>) = rows.forEach { if (it.species.id != foe.id) found.getOrPut(it.species.id) { it } }
    add(findByMatchup(data, roster, types, FinderMode.RESIST, countAbilities, owned, ownedFirst, ranks))
    // Taking the type away under "Hits with" takes its answers away too.
    facts.mainType?.takeIf { it in types }?.let { main ->
        val other = foe.types.filter { it != main }
        add(findByMatchup(data, roster, listOf(main), FinderMode.RESIST, countAbilities, owned, ownedFirst, ranks).filter { r -> other.none { multiplier(data.typeChart, it, r.species.types) > 1.0 } })
    }
    fun plain(sp: Species, hitsBack: String?) = FinderRow(sp, foe.types.map { it to multiplier(data.typeChart, it, sp.types) }, null, ownedKey(sp) in owned, rank = ranks[sp.id], hitsBack = hitsBack)
    add(roster.mapNotNull { sp ->
        if (sp.id in found || foe.types.any { multiplier(data.typeChart, it, sp.types) > 1.0 }) return@mapNotNull null
        sp.types.firstOrNull { multiplier(data.typeChart, it, foe.types) >= 4.0 }?.let { plain(sp, it) }
    })
    add(roster.filter { it.id in facts.moves }.map { plain(it, null) })
    return found.values.map { it.copy(knocksOut = facts.moves[it.species.id]) }.sortedWith(finderOrder(FinderMode.RESIST, ownedFirst))
}

/** [id]'s most used real set, from the usage itself, else from its Smogon fallback; null when neither has one. */
private fun realSet(data: GameData, best: BestUsage, id: String): TeamSlot? =
    listOfNotNull(best, best.fallback).firstNotNullOfOrNull { b -> usageMon(b.format, id)?.let { topSet(it, data) }?.takeIf { s -> s.moves.any { it != null } } }

/** The type of [foe]'s most used damaging move of its own types; null when its moves are not known. */
fun mainAttackType(data: GameData, foe: Species, best: BestUsage): String? =
    listOfNotNull(best, best.fallback).firstNotNullOfOrNull { b ->
        usageMon(b.format, foe.id)?.moves.orEmpty().sortedByDescending { it.p }.mapNotNull { data.movesById[it.id] }.firstOrNull { it.category != "Status" && it.type in foe.types }?.type
    }

/** The set of [foe] the answers are worked out against. */
fun foeSet(data: GameData, foe: Species, best: BestUsage): TeamSlot = realSet(data, best, foe.id) ?: defaultBuild(data, foe)

/**
 * The ranked Pokémon that surely knock [foe] out in one hit with their most used set and win the duel ([countersAgainst]): the move's name
 * by species id. A Mega counts under its own id. [checkCancel] runs once per Pokémon.
 */
fun knockOuts(data: GameData, foe: TeamSlot, best: BestUsage, doubles: Boolean, checkCancel: () -> Unit = {}): Map<String, String> {
    val threat = threatOf(data, foe) ?: return emptyMap()
    val slots = best.format?.pokemon.orEmpty().mapNotNull { m -> checkCancel(); realSet(data, best, m.id) }.distinct()
    return countersAgainst(data, slots, threat, doubles, checkCancel).mapNotNull { r ->
        val hit = r.dealt ?: return@mapNotNull null
        val sure = r.matchup == Matchup.WINS && hit.catch == null && hit.ko?.let { it.hits == 1 && it.chance >= SURE_KO } == true
        if (sure) r.species.id to hit.move.name else null
    }.toMap()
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

/** Where a picked Pokémon's attack types came from. */
enum class PickBasis { LOADING, TYPES_ONLY, WITH_MOVES }

/** The Pokémon the player asked about; [source] is the usage line behind its moves, set only for [PickBasis.WITH_MOVES]. */
@Serializable
data class FinderPick(val speciesId: String, val basis: PickBasis, val source: String? = null)

/**
 * The start card's one credit line: the pick's own usage line once its moves are in (it covers the chips too), else the
 * suggestion chips' line, which stays while a pick is loading or has types only; null with neither.
 */
fun finderCreditLine(pick: FinderPick?, suggestions: FinderSuggestions): String? = pick?.source ?: suggestions.source.ifEmpty { null }
