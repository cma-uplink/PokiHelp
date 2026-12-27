package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.SWAP_POOL_RANKS
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.useAll
import app.pokihelp.feature.teams.legalSp
import kotlin.math.abs
import kotlin.math.roundToInt

/** What a change does to its slot: a Pokémon into an empty slot, a partner swap, a new set (moves, ability, nature, SP), an item. */
enum class ChangeKind { ADD, SWAP, SET, ITEM }

/**
 * One change Improve team found. The row reads "[who]: [from] → [to]" ("Slot 4: Regigigas → Incineroar", "Arcanine: Life Orb →
 * Sitrus Berry"); [reason] is one line on what it does for the team score. [gain] is what it adds to the team score (an option that
 * trades evenly: what it costs, negative). [apply] makes the change on the slot as it is: a swap puts in the whole new build, a set
 * change keeps the item, an item change keeps the set, so a slot's set and item go in apart.
 */
data class Change(
    val slot: Int, val kind: ChangeKind, val who: String, val from: String, val to: String, val reason: String, val gain: Double = 0.0,
    val apply: (TeamSlot) -> TeamSlot,
)

/**
 * One score part the team loses most on after Improve team: [text] is its worst line ("No Intimidate"), [lost] the points it costs.
 * [movable] false: no change Improve team tried raised this part at all.
 */
data class HeldBack(val part: Part, val text: String, val lost: Double, val movable: Boolean)

/**
 * [before] and [after] are team scores (0..100) with no change and with all of [changes]; no changes when nothing scored higher.
 * [options]: changes on other slots that don't raise the score of the team with [changes] (or not by much) but fix one of its gaps,
 * each with what it fixes and what it costs, best first; the user may still take one. [heldBack]: the parts the team with [changes]
 * loses most on, most first. [timedOut]: the search stopped at its time limit, so another look may find more.
 */
data class Improvement(
    val before: Double, val after: Double, val changes: List<Change>, val timedOut: Boolean = false,
    val options: List<Change> = emptyList(), val heldBack: List<HeldBack> = emptyList(),
)

/** Improve team's whole search runs about this long at most (as Check gaps); "Keep looking" gets this much again. */
const val IMPROVE_BUDGET_MS = 8000L

/** Partner swaps tried per slot, from the best of the gap filler's list. */
private const val SWAP_TRIES = 4
/** Free items tried per slot, best first. */
private const val ITEM_TRIES = 3
/** Team-context builds the gap filler makes per group on a swap: fewer than its own 20, so a swap fits the budget on a phone. */
private const val SWAP_BUILDS = 6
/** Passes over the team at most; the search ends sooner when a pass (and the pair step after it) finds nothing. */
private const val MAX_ROUNDS = 6
/** The best single changes of a pass that are tried two at a time when no single one raises the score. */
private const val PAIR_TOP = 12
/** Check gaps' own fixes (one move, the ability, the nature, an item) get at most this long, out of the whole budget. */
private const val GAP_SEED_MS = 1500L
/** Options shown at most, one per slot. */
private const val MAX_OPTIONS = 4
/** An option may cost the team score at most this many points. */
internal const val OPTION_SLACK = 4.0
/** A part that loses less than this is not named as holding the team back. */
private const val HELD_BACK_MIN = 1.0
/** Parts named as holding the team back, at most. */
private const val HELD_BACK_MAX = 3
private const val EPS = 1e-9

/** Thrown by the clock inside a brain call; caught in [improveTeam], never seen outside. No stack trace: it is control flow. */
private class TimeUp : RuntimeException(null, null, false, false)

/** A change the search scored: slot [slot] as [next]. */
private data class Tried(val slot: Int, val next: TeamSlot)

/**
 * Improve team (Wisp ideas spec 5; owner 2026-12-26 "stuck at 76"): a search of up to [budgetMs] that tries, per slot, a partner swap
 * (the gap filler on that slot, from the swap pool), a new set ([TeamBrain.buildFor]), a free item ([TeamBrain.itemsFor]) and Check
 * gaps' own fixes (one move, the ability, the nature, an item), and keeps each one that raises the team score. Swaps go first,
 * weakest member first, so a short budget goes where it pays. When a whole pass finds nothing, the best single changes of that pass
 * are tried two at a time (two swaps that only pay together, a swap plus an item), and the search goes on from there.
 *
 * Slots in [locked] and the [anchor]'s slot (a "Built around" team; base or Mega form id) are never touched; kept move places stay,
 * and a slot with any kept move is never swapped out. Species Clause, Item Clause and one Mega at most hold after every step, and a
 * swapped-in partner never clashes with the team's speed plan or weather ([pickFit]). Then each change that adds nothing to the end
 * score is dropped, and each one left gets the line that says what it adds. Last, [Improvement.options] and [Improvement.heldBack]
 * say what else could be done and what holds the score back, so a filled team never gets an empty answer.
 *
 * [checkCancel] runs between units of work; its exception (a cancelled coroutine) ends the run. CPU work: call it off the main thread.
 */
fun improveTeam(
    brain: TeamBrain, slots: List<TeamSlot>, locked: Set<Int>, anchor: String?, budgetMs: Long = IMPROVE_BUDGET_MS, checkCancel: () -> Unit,
): Improvement {
    val data = brain.context.data
    val start = (slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)
    val frozen = locked + listOfNotNull(anchorSlot(data, start, anchor))
    val before = brain.score(start).total
    val deadline = System.nanoTime() + budgetMs.coerceAtLeast(0) * 1_000_000
    val tick: () -> Unit = { checkCancel(); if (System.nanoTime() > deadline) throw TimeUp() }
    val team = start.toMutableList()
    var best = before
    var timedOut = false
    // Every change scored in the running pass: when the pass kept none, all of them were scored against the team as it is.
    val tried = ArrayList<Pair<Tried, Double>>()
    // Every change ever scored, for the options and the held-back parts (scored again against the end team).
    val seen = LinkedHashSet<Tried>()

    /** The option for slot [i] that scores highest, kept when it beats the team now; false when none does. */
    fun tryBest(i: Int, options: List<TeamSlot>): Boolean {
        var top: Pair<TeamSlot, Double>? = null
        for (s in options.distinct()) {
            if (s == team[i]) continue
            val next = team.toMutableList().also { it[i] = s }
            if (improveClash(data, next, start) != null) continue
            tick()
            val v = brain.score(next).total
            Tried(i, s).also { tried += it to v; seen += it }
            if (v > best + EPS && (top == null || v > top.second)) top = s to v
        }
        val (s, v) = top ?: return false
        team[i] = s
        best = v
        return true
    }

    // Check gaps' own fixes for the team as it came in: single moves, abilities, natures and items the set builder may not offer.
    val gapFixes: List<Change> by lazy {
        val left = (deadline - System.nanoTime()) / 1_000_000
        if (left <= 0) emptyList()
        else GapCheck.fresh(brain, start, anchor).own(minOf(GAP_SEED_MS, left / 3), checkCancel).gaps
            .flatMap { g -> g.fixes.filter { it.kind != FixKind.SWAP }.map { it.change } }
    }

    /** Swaps (weakest member first), then each member's set, items and gap fixes; true when any change was kept. */
    fun pass(): Boolean {
        var moved = false
        val order = team.indices.filter { it !in frozen && team[it].keep.isEmpty() }
            .sortedBy { i -> if (team[i].speciesId == null) Double.NEGATIVE_INFINITY else contribution(brain, team, i, best) }
        for (i in order) {
            tick()
            moved = tryBest(i, partners(brain, team, i, tick)) || moved
        }
        for (i in team.indices) {
            if (i in frozen || team[i].speciesId == null) continue
            tick()
            val options = arrayListOf(rebuilt(data, team[i], brain.buildFor(team, i, team[i].keep)))
            tick()
            val held = team.withIndex().filter { it.index != i }.mapNotNullTo(HashSet()) { it.value.item }
            brain.itemsFor(team, i, ITEM_TRIES).suggested.map { it.itemId }.filter { it !in held }.forEach { options += team[i].copy(item = it) }
            // A fix was found on the set as it came in: after a new set its move may already be in another place.
            if (team[i].speciesId == start[i].speciesId) gapFixes.filter { it.slot == i }.map { it.apply(team[i]) }
                .filterTo(options) { s -> s.moves.filterNotNull().let { it.size == it.distinct().size } }
            moved = tryBest(i, options) || moved
        }
        return moved
    }

    /** The best two of this pass's changes (on two slots) together, kept when they beat the team now; false when no pair does. */
    fun pairs(): Boolean {
        val top = tried.sortedByDescending { it.second }.map { it.first }.distinct().take(PAIR_TOP)
        var bestPair: Pair<List<TeamSlot>, Double>? = null
        for (a in top.indices) for (b in a + 1 until top.size) {
            val x = top[a]
            val y = top[b]
            if (x.slot == y.slot) continue
            val next = team.toMutableList().also { it[x.slot] = x.next; it[y.slot] = y.next }
            if (improveClash(data, next, start) != null) continue
            tick()
            val v = brain.score(next).total
            // The plan check builds member facts: only for a pair that would be kept.
            if (v > best + EPS && (bestPair == null || v > bestPair.second) && fitsPlan(data, next, x.slot, team) && fitsPlan(data, next, y.slot, team)) bestPair = next to v
        }
        val (next, v) = bestPair ?: return false
        next.forEachIndexed { i, s -> team[i] = s }
        best = v
        return true
    }

    try {
        var round = 0
        do {
            tried.clear()
            val moved = pass() || pairs()
            round++
        } while (moved && round < MAX_ROUNDS)
    } catch (_: TimeUp) {
        timedOut = true
    }

    // Drop what adds nothing to the end score, one at a time, so every row left pulls its weight.
    var kept = changesBetween(data, start, team)
    var top = best
    while (true) {
        checkCancel()
        val drop = kept.firstOrNull { c ->
            val without = applyChanges(start, kept.filterNot { it === c })
            improveClash(data, without, start) == null && brain.score(without).total >= top - EPS
        } ?: break
        kept = kept.filterNot { it === drop }
        top = brain.score(applyChanges(start, kept)).total
    }
    if (top <= before) kept = emptyList()

    val end = applyChanges(start, kept)
    val final = brain.score(end)
    val explained = kept.map { c ->
        checkCancel()
        val without = brain.score(applyChanges(start, kept.filterNot { it === c }))
        val line = diffReasons(without, final, 3).firstOrNull { it.points > 0 }?.text ?: "Raises the team score"
        c.copy(reason = line, gain = final.total - without.total)
    }
    // Everything tried, on a slot no kept change touches, scored again against the end team.
    val touched = kept.mapTo(HashSet()) { it.slot }
    val scored = seen.mapNotNull { t ->
        checkCancel()
        if (t.slot in touched || t.next == end[t.slot]) return@mapNotNull null
        val next = end.toMutableList().also { it[t.slot] = t.next }
        if (improveClash(data, next, start) != null || !fitsPlan(data, next, t.slot, end)) return@mapNotNull null
        t to brain.score(next)
    }
    return Improvement(
        before, if (explained.isEmpty()) before else final.total, explained, timedOut,
        optionsFor(data, end, final, scored), heldBackOf(final, scored.map { it.second }),
    )
}

/**
 * The options: per slot the best change that fixes something on the end team ([diffReasons] has a gain) and costs at most
 * [OPTION_SLACK]; a new Pokémon when there is one (owner 2026-12-26: "new mons and why"), else a set or item change. [MAX_OPTIONS]
 * at most, the cheapest first.
 */
private fun optionsFor(data: GameData, end: List<TeamSlot>, final: TeamScore, scored: List<Pair<Tried, TeamScore>>): List<Change> =
    scored.mapNotNull { (t, s) ->
        val gain = s.total - final.total
        if (gain < -OPTION_SLACK) return@mapNotNull null
        val diff = diffReasons(final, s, 6)
        val fixes = diff.filter { it.points > 0 }
        if (fixes.isEmpty()) return@mapNotNull null
        val change = changesBetween(data, end, end.toMutableList().also { it[t.slot] = t.next }).singleOrNull() ?: wholeSlot(data, end, t)
        change.copy(reason = optionReason(fixes, diff.filter { it.points < 0 }), gain = gain)
    }.groupBy { it.slot }.values.map { list -> list.maxWith(compareBy({ it.kind == ChangeKind.SWAP }, { it.gain })) }
        .sortedWith(compareBy({ -it.gain }, { it.slot })).take(MAX_OPTIONS)

/** A set and an item change on one slot as one row (an option is one tick): "Grimmsnarl: Light Clay · Reflect → …". */
private fun wholeSlot(data: GameData, end: List<TeamSlot>, t: Tried): Change {
    val parts = changesBetween(data, end, end.toMutableList().also { it[t.slot] = t.next })
    return parts.first().copy(from = parts.joinToString(" · ") { it.from }, to = parts.joinToString(" · ") { it.to }, apply = { t.next })
}

/** "Adds Intimidate · Adds Fake Out · Costs: Steel: 3 weak": what it fixes (two at most), then what it costs most. */
internal fun optionReason(fixes: List<Reason>, costs: List<Reason>): String =
    (fixes.take(2).map { it.text } + listOfNotNull(costs.firstOrNull()?.let { "Costs: ${it.text}" })).joinToString(" · ")

/**
 * The parts [final] loses at least [HELD_BACK_MIN] on, most first, [HELD_BACK_MAX] at most, each with its worst line. A part is
 * [HeldBack.movable] when one of the [tried] teams scored it higher.
 */
private fun heldBackOf(final: TeamScore, tried: List<TeamScore>): List<HeldBack> =
    final.parts.filter { it.max - it.points >= HELD_BACK_MIN }.sortedByDescending { it.max - it.points }.take(HELD_BACK_MAX).map { p ->
        // Its worst line; a part with none (Power, a neutral field) by its first line ("Average base stats 520"), else its name.
        val text = p.reasons.minByOrNull { it.points }?.takeIf { it.points < 0 }?.text ?: p.reasons.firstOrNull()?.text?.substringBefore(": ") ?: p.part.label
        val movable = tried.any { s -> (s.parts.firstOrNull { it.part == p.part }?.points ?: 0.0) > p.points + EPS }
        HeldBack(p.part, text, p.max - p.points, movable)
    }

/**
 * One line on what holds the team back: "Held back by: No Intimidate (−5), Steel: 3 weak, 2 resist (−2.1)." When [noGain] (nothing
 * raised the score) a second sentence says why the search stopped: no change it tried moves those parts, or each fix costs as much
 * elsewhere. Null when no part loses [HELD_BACK_MIN] points or more.
 */
fun heldBackLine(held: List<HeldBack>, noGain: Boolean): String? {
    if (held.isEmpty()) return null
    val parts = held.joinToString(", ") { "${it.text} (−${points(it.lost)})" }
    val why = when {
        !noGain -> ""
        held.none { it.movable } -> if (held.size == 1) " No change tried fixes it." else " No change tried fixes these."
        held.all { it.movable } -> if (held.size == 1) " Each fix costs as much elsewhere." else " No single change fixes these without costing as much elsewhere."
        else -> " No change tried fixes ${held.first { !it.movable }.text}; the other fixes cost as much elsewhere."
    }
    return "Held back by: $parts.$why"
}

/** "5", "2.1": whole points without a decimal. */
internal fun points(x: Double): String = if (abs(x - x.roundToInt()) < 0.05) "${x.roundToInt()}" else "%.1f".format(x)

/** True when slot [i] of [next] is the same species as in [base], or a partner that doesn't clash with the rest of [next] ([pickFit]). */
private fun fitsPlan(data: GameData, next: List<TeamSlot>, i: Int, base: List<TeamSlot>): Boolean {
    if (next[i].speciesId == base[i].speciesId) return true
    val pick = memberFacts(data, next[i]) ?: return true
    val others = next.filterIndexed { j, s -> j != i && s.speciesId != null }.mapNotNull { memberFacts(data, it) }
    return !pickFit(data, others, pick).clashes
}

/** [slots] with each of [changes] made on its slot, in order. */
fun applyChanges(slots: List<TeamSlot>, changes: List<Change>): List<TeamSlot> =
    slots.mapIndexed { i, s -> changes.filter { it.slot == i }.fold(s) { acc, c -> c.apply(acc) } }

/**
 * Why [slots] break a team rule, or null when they don't: the same species twice (Species Clause), the same item twice (Item
 * Clause), or two Pokémon set to Mega Evolve. Picking only some of the changes can break one: a swap that freed a species, an item
 * moved from one Pokémon to another. With [base] (the team before), only a rule broken more often than in [base] counts, so a
 * team imported with two of one item can still be improved.
 */
fun improveClash(data: GameData, slots: List<TeamSlot>, base: List<TeamSlot>? = null): String? {
    val now = clashCounts(data, slots)
    val was = base?.let { clashCounts(data, it) } ?: IntArray(3)
    val rule = now.indices.firstOrNull { now[it] > was[it] } ?: return null
    return when (rule) {
        0 -> "Two Pokémon would be the same species"
        1 -> {
            val items = slots.mapNotNull { it.item }
            val twice = items.groupingBy { it }.eachCount().entries.filter { it.value > 1 }.map { it.key }
            val id = twice.firstOrNull { t -> base == null || base.count { it.item == t } < items.count { it == t } } ?: twice.first()
            "Two Pokémon would hold ${data.itemsById[id]?.name ?: id}"
        }
        else -> "Only one Pokémon can Mega Evolve"
    }
}

/** How often [slots] break each rule: repeated species, repeated items, Megas past the first. */
private fun clashCounts(data: GameData, slots: List<TeamSlot>): IntArray {
    val nums = slots.mapNotNull { s -> s.speciesId?.let { data.speciesById[it]?.num } }
    val items = slots.mapNotNull { it.item }
    val megas = slots.count { battleSpecies(data, it)?.isMega == true }
    return intArrayOf(nums.size - nums.distinct().size, items.size - items.distinct().size, (megas - 1).coerceAtLeast(0))
}

/** The slot holding [anchor]'s team species (a Mega form maps to its base), or null. */
internal fun anchorSlot(data: GameData, slots: List<TeamSlot>, anchor: String?): Int? {
    val id = anchor?.let { anchorTarget(data, it)?.speciesId } ?: return null
    return slots.indexOfFirst { it.speciesId == id }.takeIf { it >= 0 }
}

/** [slot] with [advice]'s set: its move changes around the kept places, its ability, nature and SP. The item stays. */
private fun rebuilt(data: GameData, slot: TeamSlot, advice: BuildAdvice): TeamSlot {
    val species = slot.speciesId?.let(data.speciesById::get) ?: return slot
    val learnable = advice.changes.filter { it.moveId in species.learnset && it.moveId in data.movesById }
    return slot.copy(
        moves = useAll(slot.moves, learnable, slot.keep),
        ability = advice.ability?.takeIf { it in abilityIds(species) } ?: slot.ability,
        nature = advice.nature,
        sp = legalSp(data, advice.sp),
    )
}

/** How much the team score drops without member [i]: the smallest drop is the weakest member. */
internal fun contribution(brain: TeamBrain, team: List<TeamSlot>, i: Int, now: Double): Double =
    now - brain.score(team.toMutableList().also { it[i] = TeamSlot() }).total

/**
 * Partners for slot [i] (empty or a swap), best first: owned ones, or all Pokémon when no collection is marked. Each comes with its
 * team-context build and best free item. The real brain's gap filler is asked directly, with fewer builds per run; another brain
 * goes through [TeamBrain.fillGaps] on the team with that slot emptied. A partner that clashes with the rest ([PickFit.clashes]: too fast
 * for Trick Room, Cloud Nine on a rain team, a second weather) is never tried. With [keep] the real brain's gap filler ranks only the
 * partners it keeps (Check gaps: not weak to the gap's type); another brain ignores it. With real usage ranks, only Pokémon in the top
 * [SWAP_POOL_RANKS] are partners ([DefaultTeamBrain.swapPool]): a swap brings in what people actually use, and no other Pokémon is
 * built or duelled for it.
 */
internal fun partners(brain: TeamBrain, team: List<TeamSlot>, i: Int, tick: () -> Unit, keep: (Member) -> Boolean = { true }): List<TeamSlot> {
    val (owned, notOwned) = if (brain is DefaultTeamBrain) GapFiller(brain).rank(team, i, keep, SWAP_TRIES, SWAP_BUILDS, tick, swapPoolOnly = true)
    else brain.fillGaps(team.toMutableList().also { it[i] = TeamSlot() }, null, SWAP_TRIES, tick).let { it.owned to it.notOwned }
    val pick = if (brain.context.owned.isEmpty()) notOwned else owned
    val held = team.withIndex().filter { it.index != i }.mapNotNullTo(HashSet()) { it.value.item }
    val data = brain.context.data
    val others = team.filterIndexed { j, s -> j != i && s.speciesId != null }.mapNotNull { memberFacts(data, it) }
    val plan = pickPlan(others)
    return pick.map { s -> s.candidate.slot.let { c -> if (c.item in held) c.copy(item = null) else c } }
        .filter { c -> memberFacts(data, c)?.let { !pickFit(data, others, it, plan).clashes } ?: true }
}

/** Slot by slot, what changed from [start] to [end]: one row for a new Pokémon, else a set row and an item row. Reasons come later. */
private fun changesBetween(data: GameData, start: List<TeamSlot>, end: List<TeamSlot>): List<Change> = start.indices.flatMap { i ->
    val a = start[i]
    val b = end[i]
    when {
        a == b -> emptyList()
        a.speciesId != b.speciesId -> listOf(
            Change(i, if (a.speciesId == null) ChangeKind.ADD else ChangeKind.SWAP, "Slot ${i + 1}", a.speciesId?.let { displayName(data, it) } ?: "Empty", displayName(data, b.speciesId!!), "") { b },
        )
        else -> {
            val who = displayName(data, b.speciesId!!)
            listOfNotNull(
                if (a.copy(item = b.item) != b) setChange(data, i, who, a, b) else null,
                if (a.item != b.item) Change(i, ChangeKind.ITEM, who, itemName(data, a.item), itemName(data, b.item), "") { it.copy(item = b.item) } else null,
            )
        }
    }
}

private fun itemName(data: GameData, id: String?) = id?.let { data.itemsById[it]?.name ?: it } ?: "No item"

/** "Serious · Bite → Adamant · Extreme Speed": only the parts of the set that changed, old on the left, new on the right. */
private fun setChange(data: GameData, i: Int, who: String, a: TeamSlot, b: TeamSlot): Change {
    val old = ArrayList<String>()
    val new = ArrayList<String>()
    if (a.nature != b.nature) { old += a.nature.displayName; new += b.nature.displayName }
    if (a.ability != b.ability) { old += a.ability?.let { data.abilitiesById[it]?.name ?: it } ?: "No ability"; new += b.ability?.let { data.abilitiesById[it]?.name ?: it } ?: "No ability" }
    b.moves.indices.filter { a.moves.getOrNull(it) != b.moves[it] }.forEach { p ->
        old += a.moves.getOrNull(p)?.let { data.movesById[it]?.name ?: it } ?: "Empty"
        new += b.moves[p]?.let { data.movesById[it]?.name ?: it } ?: "Empty"
    }
    if (a.sp != b.sp) { old += "Stat Points"; new += "new Stat Points" }
    return Change(i, ChangeKind.SET, who, old.joinToString(" · "), new.joinToString(" · "), "") { it.copy(moves = b.moves, ability = b.ability, nature = b.nature, sp = b.sp) }
}
