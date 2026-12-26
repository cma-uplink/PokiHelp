package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.components.chipsThatFit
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

/** A move's share mark reads "85% of its sets" (A10): the share is of this Pokémon's sets, never of all teams. */
internal const val SHARE_OF_SETS = "% of its sets"

/** The move in the place being chosen for, pinned first in its own block (CHOSEN) with a × that clears the place; null when empty. */
internal fun chosenMove(ctx: MovePickContext): Move? = ctx.current.getOrNull(ctx.place)

/** The CHOSEN block's eyebrow. */
internal const val CHOSEN = "Chosen"

/** The count left of the sort chips: "52 moves", "1 move". */
internal fun moveCountText(count: Int): String = if (count == 1) "1 move" else "$count moves"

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
    m.usage?.let { "${Math.round(it * 100)}$SHARE_OF_SETS" },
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

/** The Coverage block shows only when another place holds an attack. */
internal fun showsCoverage(ctx: MovePickContext): Boolean = ctx.current.withIndex().any { (i, m) -> i != ctx.place && m != null && m.category != "Status" }

/** The Coverage block's line when the other moves hit every type. */
internal const val COVERS_ALL = "Hits all 18 types"

/** The Coverage label's count: "5/18". */
internal fun coverageCount(covered: Set<String>): String = "${covered.size}/${ALL_TYPES.size}"

/** The count, spoken: "5 of 18 types". */
internal fun coverageCountSpoken(covered: Set<String>): String = "${covered.size} of ${ALL_TYPES.size} types"

/** The Coverage block's two lines, spoken: "Hits hard: Fire, Rock. Missing: …", or "Hits all 18 types." */
internal fun coverageSpoken(covered: Set<String>): String {
    val missing = ALL_TYPES.filter { it !in covered }
    if (missing.isEmpty()) return "$COVERS_ALL."
    return "Hits hard: ${ALL_TYPES.filter { it in covered }.joinToString(", ").ifEmpty { "nothing yet" }}. Missing: ${missing.joinToString(", ")}."
}

/** How a line of type icons fits: the index of the side used and how many show (the rest are counted "+N"). */
internal data class IconLineFit(val side: Int, val shown: Int)

/**
 * [count] icons on one line of [available] with [gap] between them: the largest of [sides] (largest first) at which all fit;
 * else at the last side (the floor), as many as fit with room for a "+N" of [more] width. All sizes in the same unit.
 */
internal fun iconLineFit(count: Int, sides: List<Int>, gap: Int, available: Int, more: Int): IconLineFit {
    if (count == 0) return IconLineFit(0, 0)
    sides.forEachIndexed { i, side -> if (count * side + (count - 1) * gap <= available) return IconLineFit(i, count) }
    val floor = sides.lastIndex
    return IconLineFit(floor, chipsThatFit(List(count) { sides[floor] }, gap, available, more))
}

/** The MORE row's on/off chips. [label] is the chip's words (short, the row is one line); [spoken] what TalkBack says. */
internal enum class MoveMark(val label: String, val spoken: String = label) {
    STAB("STAB", "Same type (STAB)"), PRIORITY("Priority"), BOOSTED("Ability boost"), POPULAR("Popular"),
}

/** The TARGET section (our own wording), mapped from the move's target in the data ([moveTarget]). */
internal enum class MoveTarget(val label: String) { ONE_FOE("One foe"), BOTH_FOES("Both foes"), SELF_OR_ALLY("Self or ally"), FIELD("Field") }

private val SPREAD_TARGETS = setOf("allAdjacentFoes", "allAdjacent")

/**
 * Which TARGET group a move's data target falls in. A spread move hits both foes in Doubles; in Singles there is one foe to hit.
 * Side conditions and whole-field moves (screens, Tailwind, hazards, weather, Trick Room) are Field.
 */
internal fun moveTarget(target: String, doubles: Boolean = true): MoveTarget = when (target) {
    in SPREAD_TARGETS -> if (doubles) MoveTarget.BOTH_FOES else MoveTarget.ONE_FOE
    "self", "adjacentAlly", "adjacentAllyOrSelf", "allies", "allyTeam" -> MoveTarget.SELF_OR_ALLY
    "all", "allySide", "foeSide" -> MoveTarget.FIELD
    else -> MoveTarget.ONE_FOE // normal, any, adjacentFoe, randomNormal, scripted (Counter and the like hit the attacker)
}

/** The TARGET chips worth offering: Both foes only in Doubles. */
internal fun moveTargets(doubles: Boolean): List<MoveTarget> = MoveTarget.entries.filter { doubles || it != MoveTarget.BOTH_FOES }

/** The target as the meta line says it ("One foe", "Both foes + ally", "Your side"), in our own words. */
internal fun targetWord(target: String, doubles: Boolean = true): String = when (target) {
    "allAdjacentFoes" -> if (doubles) "Both foes" else "One foe"
    "allAdjacent" -> if (doubles) "Both foes + ally" else "One foe"
    "self" -> "Self"
    "adjacentAlly" -> "Ally"
    "adjacentAllyOrSelf" -> "Self or ally"
    "allies" -> "Self and ally"
    "allyTeam" -> "Your team"
    "allySide" -> "Your side"
    "foeSide" -> "Foe's side"
    "all" -> "Field"
    "randomNormal" -> "Random foe"
    else -> "One foe"
}

/** The tag chips at the end of the MORE row (one at a time): a move's own flags in the data, plus Spread (its target). Ball and Bomb is the data's "bullet". */
internal enum class MoveTag(val label: String, private val flag: String?) {
    CONTACT("Contact", "contact"), SOUND("Sound", "sound"), SPREAD("Spread", null), PUNCH("Punch", "punch"), BITE("Bite", "bite"),
    BALL_BOMB("Ball and Bomb", "bullet"), PULSE("Pulse", "pulse"), SLICING("Slicing", "slicing"), WIND("Wind", "wind");

    fun holds(m: Move, doubles: Boolean = true): Boolean = if (flag == null) doubles && m.target in SPREAD_TARGETS else m.has(flag)
}

/** The tags any of [moves] carries, so the row never offers one that empties the list on its own. */
internal fun availableTags(moves: List<Move>, doubles: Boolean = true): List<MoveTag> = MoveTag.entries.filter { t -> moves.any { t.holds(it, doubles) } }

/** The drop-down chip's words: the tag, or "Any tag". */
internal fun tagChipLabel(tag: MoveTag?): String = tag?.label ?: ANY_TAG
internal const val ANY_TAG = "Any tag"

/** The move types in [moves], in chart order: the TYPE chips. */
internal fun typesIn(moves: List<Move>): List<String> = moves.mapTo(HashSet()) { it.type }.let { have -> ALL_TYPES.filter { it in have } }

/**
 * The filter panel's state. CATEGORY, TARGET and the tag are one choice each (null: All / Any); TYPE and MORE are several.
 * [count] is what the Filters button shows: one per section choice, one per type and one per MORE chip.
 */
internal data class MoveFilters(
    val category: String? = null, val target: MoveTarget? = null, val types: Set<String> = emptySet(), val marks: Set<MoveMark> = emptySet(),
    val tag: MoveTag? = null,
) {
    val count: Int get() = (if (category != null) 1 else 0) + (if (target != null) 1 else 0) + types.size + marks.size + (if (tag != null) 1 else 0)
}

/** The Filters button's words: "Filters", or with the count once some are on ("Filters · 2"). */
internal fun moveFiltersLabel(count: Int): String = if (count == 0) "Filters" else "Filters · $count"

/** The CATEGORY choices after All. */
internal val MOVE_CATEGORIES = listOf("Physical", "Special", "Status")

/** The marks worth offering for [moves]: Ability boost only when the ability boosts one of them, Popular only with usage. */
internal fun availableMarks(moves: List<Move>, ctx: MovePickContext): List<MoveMark> = MoveMark.entries.filter {
    when (it) {
        MoveMark.STAB, MoveMark.PRIORITY -> true
        MoveMark.BOOSTED -> moves.any { m -> AbilityEffects.powerMultiplier(ctx.abilityId, m, ctx.form) > 1.0 }
        MoveMark.POPULAR -> !ctx.usage?.moves.isNullOrEmpty()
    }
}

private fun holds(mark: MoveMark, m: Move, ctx: MovePickContext): Boolean = when (mark) {
    MoveMark.STAB -> isStab(m, ctx)
    MoveMark.BOOSTED -> AbilityEffects.powerMultiplier(ctx.abilityId, m, ctx.form) > 1.0
    MoveMark.POPULAR -> (ctx.usage?.moves?.firstOrNull { it.first.id == m.id }?.second ?: 0.0) >= POPULAR_SHARE
    MoveMark.PRIORITY -> MoveKind.PRIORITY in MoveKinds.of(m)
}

/** Every section must hold: the category, the target group, any one of the types, every MORE chip and the tag. */
internal fun filterMoves(moves: List<Move>, f: MoveFilters, ctx: MovePickContext, doubles: Boolean = true): List<Move> = moves.filter { m ->
    (f.category == null || m.category == f.category) &&
        (f.target == null || moveTarget(m.target, doubles) == f.target) &&
        (f.types.isEmpty() || m.type in f.types) &&
        f.marks.all { holds(it, m, ctx) } &&
        (f.tag == null || f.tag.holds(m, doubles))
}

/** Names first (ranked as the other pickers), then the moves whose effect text holds the query; blank: all of them. */
internal fun searchMoves(moves: List<Move>, query: String): List<Move> {
    val byName = filterByName(moves, query) { it.name }
    val q = normalizeForSearch(query)
    if (q.isEmpty()) return byName
    val seen = byName.mapTo(HashSet()) { it.id }
    return byName + moves.filter { it.id !in seen && q in normalizeForSearch(it.desc) }
}

/** The sort chips. Most used shows only with usage numbers (live first, Smogon as the fallback: the slot's [SlotUsage]). */
internal enum class MoveSort(val label: String) { USAGE("Most used"), POWER("Power"), NAME("Name") }

/** The sort chips to show: Most used only when [usage] has move shares. */
internal fun moveSorts(usage: SlotUsage?): List<MoveSort> = MoveSort.entries.filter { it != MoveSort.USAGE || !usage?.moves.isNullOrEmpty() }

internal fun defaultMoveSort(usage: SlotUsage?): MoveSort = if (usage?.moves.isNullOrEmpty()) MoveSort.NAME else MoveSort.USAGE

/** Most used: share of its sets, highest first, then the rest by name. Power: attacks by power, highest first, status moves last. Name: A to Z. */
internal fun sortMoves(moves: List<Move>, sort: MoveSort, usage: SlotUsage?): List<Move> = when (sort) {
    MoveSort.USAGE -> {
        val share = usage?.moves.orEmpty().associate { it.first.id to it.second }
        moves.sortedWith(compareBy<Move> { if (it.id in share) 0 else 1 }.thenByDescending { share[it.id] ?: 0.0 }.thenBy { it.name })
    }
    MoveSort.POWER -> moves.sortedWith(compareBy<Move> { if (it.category == "Status") 1 else 0 }.thenByDescending { it.power }.thenBy { it.name })
    MoveSort.NAME -> moves.sortedBy { it.name }
}

/**
 * A row's second line: "Special · 80 BP · 100% · 16 PP · One foe". Priority, when not 0, follows the category ("Priority +3");
 * no BP for a move without power; a damaging move that never misses says so, a status move without accuracy says nothing.
 */
internal fun moveMeta(m: Move, doubles: Boolean = true): String = listOfNotNull(
    m.category,
    m.priority.takeIf { it != 0 }?.let { "Priority ${signed(it)}" },
    m.power.takeIf { it > 0 }?.let { "$it BP" },
    m.accuracy?.let { "$it%" } ?: NEVER_MISSES.takeIf { m.category != "Status" },
    "${m.pp} PP",
    targetWord(m.target, doubles),
).joinToString(" · ")

/** [moveMeta] as TalkBack says it: "Special, power 80, accuracy 100%, 16 PP, one foe". */
internal fun moveMetaSpoken(m: Move, doubles: Boolean = true): String = listOfNotNull(
    m.category,
    m.priority.takeIf { it != 0 }?.let { "priority ${signed(it)}" },
    m.power.takeIf { it > 0 }?.let { "power $it" },
    m.accuracy?.let { "accuracy $it%" } ?: NEVER_MISSES.lowercase().takeIf { m.category != "Status" },
    "${m.pp} PP",
    targetWord(m.target, doubles).lowercase(),
).joinToString(", ")

private const val NEVER_MISSES = "Never misses"
private fun signed(n: Int) = if (n > 0) "+$n" else "−${-n}"

/** One row as one TalkBack sentence: name, type and category; the meta line; the effect; then the row's marks ([markWords]). */
internal fun moveRowSpoken(m: Move, marks: MoveMarks, doubles: Boolean = true): String = buildList {
    add("${m.name}, ${m.type}, ${moveMetaSpoken(m, doubles)}")
    m.desc.trim().trimEnd('.').takeIf { it.isNotEmpty() }?.let(::add)
    addAll(markWords(marks))
}.joinToString(". ", postfix = ".")
