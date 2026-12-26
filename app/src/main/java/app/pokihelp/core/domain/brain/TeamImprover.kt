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

/** What a change does to its slot: a Pokémon into an empty slot, a partner swap, a new set (moves, ability, nature, SP), an item. */
enum class ChangeKind { ADD, SWAP, SET, ITEM }

/**
 * One change Improve team found. The row reads "[who]: [from] → [to]" ("Slot 4: Regigigas → Incineroar", "Arcanine: Life Orb →
 * Sitrus Berry"); [reason] is one line on what it does for the team score. [apply] makes the change on the slot as it is: a swap
 * puts in the whole new build, a set change keeps the item, an item change keeps the set, so a slot's set and item go in apart.
 */
data class Change(
    val slot: Int, val kind: ChangeKind, val who: String, val from: String, val to: String, val reason: String,
    val apply: (TeamSlot) -> TeamSlot,
)

/** [before] and [after] are team scores (0..100) with no change and with all of [changes]; no changes when nothing scored higher. */
data class Improvement(val before: Double, val after: Double, val changes: List<Change>, val timedOut: Boolean = false)

/** Partner swaps tried per slot, from the best of the gap filler's list. */
private const val SWAP_TRIES = 3
/** Free items tried per slot, best first. */
private const val ITEM_TRIES = 3
/** Team-context builds the gap filler makes per group on a swap: fewer than its own 20, so a swap fits the budget on a phone. */
private const val SWAP_BUILDS = 6
/** Passes over the team at most; the search ends sooner when a pass finds nothing. */
private const val MAX_ROUNDS = 4
private const val EPS = 1e-9

/** Thrown by the clock inside a brain call; caught in [improveTeam], never seen outside. No stack trace: it is control flow. */
private class TimeUp : RuntimeException(null, null, false, false)

/**
 * Improve team (Wisp ideas spec 5): a hill-climb of up to [budgetMs] that tries, per slot, a new set ([TeamBrain.buildFor]), a free
 * item ([TeamBrain.itemsFor]) and a partner swap (the gap filler on that slot), and keeps each one that raises the team score.
 * Slots in [locked] and the [anchor]'s slot (a "Built around" team; base or Mega form id) are never touched; kept move places stay,
 * and a slot with any kept move is never swapped out. Species Clause, Item Clause and one Mega at most hold after every step (a
 * Mega Stone is only kept when the score with it was measured). Weakest members are tried first, so a short budget goes where it
 * pays. Then each change that adds nothing to the end score is dropped, and each one left gets the line that says what it adds.
 *
 * [checkCancel] runs between units of work; its exception (a cancelled coroutine) ends the run. CPU work: call it off the main thread.
 */
fun improveTeam(
    brain: TeamBrain, slots: List<TeamSlot>, locked: Set<Int>, anchor: String?, budgetMs: Long = 3000, checkCancel: () -> Unit,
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

    /** The option for slot [i] that scores highest, kept when it beats the team now; false when none does. */
    fun tryBest(i: Int, options: List<TeamSlot>): Boolean {
        var top: Pair<TeamSlot, Double>? = null
        for (s in options.distinct()) {
            if (s == team[i]) continue
            val next = team.toMutableList().also { it[i] = s }
            if (improveClash(data, next, start) != null) continue
            tick()
            val v = brain.score(next).total
            if (v > best + EPS && (top == null || v > top.second)) top = s to v
        }
        val (s, v) = top ?: return false
        team[i] = s
        best = v
        return true
    }

    try {
        var round = 0
        do {
            var moved = false
            // Sets and items first, cheap, for every member; then swaps, weakest member first.
            for (i in team.indices) {
                if (i in frozen || team[i].speciesId == null) continue
                tick()
                moved = tryBest(i, listOf(rebuilt(data, team[i], brain.buildFor(team, i, team[i].keep)))) || moved
                tick()
                val held = team.withIndex().filter { it.index != i }.mapNotNullTo(HashSet()) { it.value.item }
                val items = brain.itemsFor(team, i, ITEM_TRIES).suggested.map { it.itemId }.filter { it !in held }
                moved = tryBest(i, items.map { team[i].copy(item = it) }) || moved
            }
            val order = team.indices.filter { it !in frozen && team[it].keep.isEmpty() }
                .sortedBy { i -> if (team[i].speciesId == null) Double.NEGATIVE_INFINITY else contribution(brain, team, i, best) }
            for (i in order) {
                tick()
                moved = tryBest(i, partners(brain, team, i, tick)) || moved
            }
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
    if (kept.isEmpty() || top <= before) return Improvement(before, before, emptyList(), timedOut)

    val final = brain.score(applyChanges(start, kept))
    val explained = kept.map { c ->
        checkCancel()
        val without = brain.score(applyChanges(start, kept.filterNot { it === c }))
        val line = diffReasons(without, final, 3).firstOrNull { it.points > 0 }?.text ?: "Raises the team score"
        c.copy(reason = line)
    }
    return Improvement(before, final.total, explained, timedOut)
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
 * [SWAP_POOL_RANKS] are partners ([DefaultTeamBrain.swapPool]): a swap brings in what people actually use.
 */
internal fun partners(brain: TeamBrain, team: List<TeamSlot>, i: Int, tick: () -> Unit, keep: (Member) -> Boolean = { true }): List<TeamSlot> {
    val pool = (brain as? DefaultTeamBrain)?.swapPool
    val (owned, notOwned) = if (brain is DefaultTeamBrain) GapFiller(brain).rank(team, i, { m -> (pool == null || m.species.id in pool) && keep(m) }, SWAP_TRIES, SWAP_BUILDS, tick)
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
