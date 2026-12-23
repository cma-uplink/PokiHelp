package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.brain.AbilityEffects
import app.pokihelp.core.domain.brain.MoveKind
import app.pokihelp.core.domain.brain.MoveKinds
import app.pokihelp.core.domain.brain.POPULAR_SHARE
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.domain.damage.DEF_AS_ATTACK
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.multiplier
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.feature.teams.filterByName

/** "No move matches these filters" with a filter on, else "No move matches". */
internal fun noMatchText(what: String, filtered: Boolean): String = if (filtered) "No $what matches these filters" else "No $what matches"

/**
 * What the move picker needs to judge a move for one place. [form] is the battle form and [abilityId] its battle ability;
 * [atk] and [spa] are the set's level-50 stats (base stats with none). [teammates]: each other filled slot's name and moves.
 */
internal data class MovePickContext(
    val form: Species, val abilityId: String?, val atk: Int, val spa: Int, val current: List<Move?>, val place: Int,
    val teammates: List<Pair<String, List<String?>>>, val usage: SlotUsage?, val chart: TypeChart,
)

/** What one row says about its move. [boost] is the ability's label; [adds] the types the move newly hits for more than ×1. */
internal data class MoveMarks(
    val usage: Double?, val stab: Boolean, val boost: String?, val weakerStat: Boolean, val inPlace: Int?,
    val teammates: List<String>, val adds: List<String>,
)

private val NO_STAT_SPLIT = DEF_AS_ATTACK + TARGET_ATTACK

internal fun moveMarks(move: Move, ctx: MovePickContext): MoveMarks {
    val damaging = move.category != "Status"
    val weaker = move.id !in NO_STAT_SPLIT && (move.category == "Physical" && ctx.atk < ctx.spa || move.category == "Special" && ctx.spa < ctx.atk)
    val covered = coveredTypes(ctx)
    return MoveMarks(
        usage = ctx.usage?.moves?.firstOrNull { it.first.id == move.id }?.second,
        stab = isStab(move, ctx),
        boost = AbilityEffects.boostLabel(ctx.abilityId, move),
        weakerStat = damaging && weaker,
        inPlace = ctx.current.withIndex().firstOrNull { (i, m) -> i != ctx.place && m?.id == move.id }?.index,
        teammates = ctx.teammates.filter { (_, moves) -> move.id in moves }.map { it.first },
        adds = superEffective(move, ctx.abilityId, ctx.chart).filter { it !in covered },
    )
}

private fun isStab(move: Move, ctx: MovePickContext) =
    move.category != "Status" && AbilityEffects.typeAfterAbility(ctx.abilityId, move) in ctx.form.types

/** The row's words, in this order: its place, share, STAB, boost, what it adds, teammates, a weaker attack stat. */
internal fun markWords(m: MoveMarks): List<String> = listOfNotNull(
    m.inPlace?.let { "In move ${it + 1}" },
    m.usage?.let { "${Math.round(it * 100)}%" },
    "STAB".takeIf { m.stab },
    m.boost,
    "Adds ${m.adds.joinToString(", ")}".takeIf { m.adds.isNotEmpty() },
    "On ${m.teammates.joinToString(", ")}".takeIf { m.teammates.isNotEmpty() },
    "Weaker attack stat".takeIf { m.weakerStat },
)

/** The types (in chart order) the move, after the ability changes its type, hits for more than ×1; none for a status move. */
internal fun superEffective(move: Move, abilityId: String?, chart: TypeChart): List<String> {
    if (move.category == "Status") return emptyList()
    val type = AbilityEffects.typeAfterAbility(abilityId, move)
    return ALL_TYPES.filter { multiplier(chart, type, listOf(it)) > 1.0 }
}

/** What the other places already hit super-effectively. */
internal fun coveredTypes(ctx: MovePickContext): Set<String> =
    ctx.current.withIndex().filter { (i, m) -> i != ctx.place && m != null }.flatMapTo(HashSet()) { (_, m) -> superEffective(m!!, ctx.abilityId, ctx.chart) }

internal enum class MoveMark(val label: String) { STAB("STAB"), BOOSTED("Ability boost"), POPULAR("Popular"), SPREAD("Spread"), PRIORITY("Priority") }

/** The "Kind" chips: a move's own flags. */
internal val MOVE_FLAGS = listOf("contact", "pulse", "punch", "sound", "bite")

internal data class MoveFilters(
    val categories: Set<String> = emptySet(), val types: Set<String> = emptySet(), val marks: Set<MoveMark> = emptySet(), val flags: Set<String> = emptySet(),
) {
    val count: Int get() = categories.size + types.size + marks.size + flags.size
}

/** The marks worth offering for [moves]: Ability boost only when the ability boosts one of them, Popular only with usage. */
internal fun availableMarks(moves: List<Move>, ctx: MovePickContext): List<MoveMark> = MoveMark.entries.filter {
    when (it) {
        MoveMark.STAB, MoveMark.SPREAD, MoveMark.PRIORITY -> true
        MoveMark.BOOSTED -> moves.any { m -> AbilityEffects.powerMultiplier(ctx.abilityId, m, ctx.form) > 1.0 }
        MoveMark.POPULAR -> !ctx.usage?.moves.isNullOrEmpty()
    }
}

private fun holds(mark: MoveMark, m: Move, ctx: MovePickContext): Boolean = when (mark) {
    MoveMark.STAB -> isStab(m, ctx)
    MoveMark.BOOSTED -> AbilityEffects.powerMultiplier(ctx.abilityId, m, ctx.form) > 1.0
    MoveMark.POPULAR -> (ctx.usage?.moves?.firstOrNull { it.first.id == m.id }?.second ?: 0.0) >= POPULAR_SHARE
    MoveMark.SPREAD -> m.target == "allAdjacentFoes" || m.target == "allAdjacent"
    MoveMark.PRIORITY -> MoveKind.PRIORITY in MoveKinds.of(m)
}

/** Categories, types and flags each match any of their picks; the groups and every mark must all hold. */
internal fun filterMoves(moves: List<Move>, f: MoveFilters, ctx: MovePickContext): List<Move> = moves.filter { m ->
    (f.categories.isEmpty() || m.category in f.categories) &&
        (f.types.isEmpty() || m.type in f.types) &&
        (f.flags.isEmpty() || f.flags.any { m.has(it) }) &&
        f.marks.all { holds(it, m, ctx) }
}

/** Names first (ranked as the other pickers), then the moves whose effect text holds the query; blank: all of them. */
internal fun searchMoves(moves: List<Move>, query: String): List<Move> {
    val byName = filterByName(moves, query) { it.name }
    val q = normalizeForSearch(query)
    if (q.isEmpty()) return byName
    val seen = byName.mapTo(HashSet()) { it.id }
    return byName + moves.filter { it.id !in seen && q in normalizeForSearch(it.desc) }
}

internal enum class MoveSort(val label: String) { USAGE("Usage"), POWER("Power"), ACCURACY("Accuracy"), NAME("Name") }

internal fun defaultMoveSort(usage: SlotUsage?): MoveSort = if (usage?.moves.isNullOrEmpty()) MoveSort.NAME else MoveSort.USAGE

internal fun sortMoves(moves: List<Move>, sort: MoveSort, usage: SlotUsage?): List<Move> = when (sort) {
    MoveSort.USAGE -> {
        val share = usage?.moves.orEmpty().associate { it.first.id to it.second }
        moves.sortedWith(compareBy<Move> { if (it.id in share) 0 else 1 }.thenByDescending { share[it.id] ?: 0.0 }.thenBy { it.name })
    }
    MoveSort.POWER -> moves.sortedWith(compareBy<Move> { if (it.category == "Status") 1 else 0 }.thenByDescending { it.power }.thenBy { it.name })
    MoveSort.ACCURACY -> moves.sortedWith(compareByDescending<Move> { it.accuracy ?: 101 }.thenByDescending { it.power }.thenBy { it.name })
    MoveSort.NAME -> moves.sortedBy { it.name }
}

/** What a move is, for the open row: its kinds, its reach (Doubles only for the partner) and its flags, joined " · ". */
internal fun moveWhat(move: Move, doubles: Boolean): String {
    val kinds = MoveKinds.of(move).sortedBy { it.ordinal }.map { KIND_WORDS.getValue(it) }
    val reach = when (move.target) {
        "allAdjacentFoes" -> "Hits both foes".takeIf { doubles }
        "allAdjacent" -> "Hits both foes and your partner".takeIf { doubles }
        else -> null
    }
    val flags = MOVE_FLAGS.filter { move.has(it) }.map { it.replaceFirstChar(Char::uppercase) }
    return (kinds + listOfNotNull(reach) + flags).joinToString(" · ")
}

private val KIND_WORDS = mapOf(
    MoveKind.PROTECT to "Protect", MoveKind.SPEED_CONTROL to "Speed control", MoveKind.TRICK_ROOM to "Trick Room", MoveKind.TAILWIND to "Tailwind",
    MoveKind.REDIRECT to "Redirect", MoveKind.FAKE_OUT to "Fake Out", MoveKind.HELPING_HAND to "Helping Hand", MoveKind.STAT_DROP to "Lowers stats",
    MoveKind.STATUS to "Status", MoveKind.TERRAIN to "Terrain", MoveKind.WEATHER to "Weather", MoveKind.PIVOT to "Pivot",
    MoveKind.PRIORITY to "Priority", MoveKind.SETUP to "Setup", MoveKind.RECOVERY to "Recovery", MoveKind.IMPRISON to "Imprison",
)
