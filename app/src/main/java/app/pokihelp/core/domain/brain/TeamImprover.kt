package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.SWAP_POOL_RANKS
import app.pokihelp.core.domain.damage.CHOICE_ITEMS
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
    /** Where a swapped-in Pokémon comes from (owner 2026-12-26): "Often paired with Farigiraf (live teammates #2)", "Not owned"; null for others. */
    val source: String? = null,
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
    /** The team's plan and how it wins, one line: "Trick Room · Trick Room window: Farigiraf sets it for Heatran and Clawitzer". */
    val plan: String? = null,
    /** With nothing to suggest: what the team does well and the risk left, honestly ("Beats 14 of the top 20; risk: their Sylveon …"). */
    val verdict: String? = null,
    /** Set check fixes (coach item 3), unticked: each member's set flags with a one-tap fix, as changes. */
    val setFixes: List<Change> = emptyList(),
)

/** What Improve team tries right now: a Pokémon ([swap]) or a new set or item for the one that is there, in place [slot] (from 0). */
data class ImproveTry(val name: String, val slot: Int, val swap: Boolean)

/** A running [improveTeam], seen and stopped from another thread. It changes nothing about the search itself. */
class ImproveWatch {
    /** Set to end the search now, as its time limit does: what was found so far is the answer. */
    @Volatile var stop = false
    @Volatile var trying: ImproveTry? = null
        internal set
    /** How many changes were tried. */
    @Volatile var tried = 0
        internal set
}

/** A safety stop for Improve team's whole search, which ends by itself: a slow phone takes longer and gets the same answer (0.81.0). "Keep looking" gets this much again. */
const val IMPROVE_BUDGET_MS = 30_000L

/** Partner swaps tried per slot, from the best of the gap filler's list. */
private const val SWAP_TRIES = 4
/** Free items tried per slot, best first. */
private const val ITEM_TRIES = 3
/** Team-context builds the gap filler makes per group on a swap: fewer than its own 20, so a swap fits the budget on a phone. */
private const val SWAP_BUILDS = 6
/** Changes per step scored in full, from the best estimates. */
private const val FULL_TRIES = 3
/** Passes over the team at most; the search ends sooner when a pass (and the pair step after it) finds nothing. */
private const val MAX_ROUNDS = 6
/** The best single changes of a pass that are tried two at a time when no single one raises the score. */
private const val PAIR_TOP = 12
/** Check gaps' own fixes (one move, the ability, the nature, an item) get at most this long, out of the whole budget. */
private const val GAP_SEED_MS = 8000L
/** Options shown at most, one per slot. */
private const val MAX_OPTIONS = 4
/**
 * An option that answers a thin top-10 threat may cost the team score at most this many points (coordinator 2026-12-27: "Whimsicott →
 * Milotic −2.7" on a Tailwind team read as a joke).
 */
internal const val OPTION_SLACK = 1.0
/** A step of the search is kept only when it raises the score by more than this: smaller moves are noise. */
internal const val STEP_MIN = 0.5

/** Improve runs TeamSearch's target ([improveTargetViaSearch]) only with at least this much of its budget left. */
internal const val SEARCH_MIN_MS = 800L
/**
 * A change shown must add at least this much to the end score and win a real duel ([matchupFacts]), or give the team an answer to a
 * top-[TOP_FIX] threat it had fewer than 2 answers to (owner 2026-12-26: fewer, correct options beat many wrong ones).
 */
internal const val CHANGE_MIN = 2.0
/**
 * An option (a change the search did not keep) shows only when it gives the team a real answer to a named top-[TOP_FIX] threat
 * ([MatchupFacts.fixesTop]) or adds at least this much and wins a duel (coordinator 2026-12-27: "Clawitzer → Salamence +0.0" is noise).
 */
internal const val OPTION_MIN = 1.0
/** Trading the Mega for another Mega must add this much: the team was built around its Mega. */
internal const val MEGA_TRADE_MIN = 4.0
/** Members swapped out at most per run (owner 2026-12-26: improve this team, don't build another); "Keep looking" may swap more. */
internal const val MAX_MEMBER_SWAPS = 2
/** Partners from real pairing data (teammate ranks, tournament teams) tried per slot, ahead of the score search's own. */
private const val PAIRED_TRIES = 4
/** A part that loses less than this is not named as holding the team back. */
private const val HELD_BACK_MIN = 1.0
/** Parts named as holding the team back, at most. */
private const val HELD_BACK_MAX = 3
private const val EPS = 1e-9

/** Thrown by the clock inside a brain call; caught in [improveTeam], never seen outside. No stack trace: it is control flow. */
private class TimeUp : RuntimeException(null, null, false, false)

/** What a change to the team [start] must keep, in Improve team and in a matchup's one fix ([fixFor]). [facts]: member facts, no duels needed. */
internal class ImproveRules(
    private val data: GameData, private val start: List<TeamSlot>, private val facts: (TeamSlot) -> Member?, private val bans: Bans = Bans.NONE, private val maxSwaps: Int = MAX_MEMBER_SWAPS,
    /** Knows what players run ([oddChange]); null: no opinion. */
    private val brain: DefaultTeamBrain? = null,
) {
    private val startPlan = archetypeOf(data, start)
    val megaAt: Int? = start.indices.firstOrNull { battleSpecies(data, start[it])?.isMega == true }

    /**
     * The team rules, no set that makes no sense ([noNewProblem]), plus Improve's own (owner 2026-12-26 hard rules): the Mega stays a Mega (another Mega only, for
     * [MEGA_TRADE_MIN]), the plan stays, every job stays on the team ([jobBreak]: no only setter, Fake Out or screens taken away,
     * attacker for attacker, no fast Pokémon into Trick Room), at most [maxSwaps] new members. Nothing the user blocked comes in ([bans]).
     */
    fun allowed(next: List<TeamSlot>, capSwaps: Boolean = true): Boolean {
        if (improveClash(data, next, start) != null || next.indices.any { bans.adds(start[it], next[it]) }) return false
        if (next.indices.any { !noNewProblem(data, start[it], next[it]) }) return false
        if (megaAt != null && battleSpecies(data, next[megaAt])?.isMega != true) return false
        if (capSwaps && next.indices.count { next[it].speciesId != start[it].speciesId && start[it].speciesId != null } > maxSwaps) return false
        // The plan stays the plan (2026-12-26): a balance team is not made a Tailwind team either.
        if (archetypeOf(data, next) != startPlan) return false
        if (brain != null && next.indices.any { oddChange(brain, start, next, it) != null }) return false
        for (j in next.indices) {
            if (next[j] == start[j] || start[j].speciesId == null || next[j].speciesId == null) continue
            if (jobBreak(next.toMutableList().also { it[j] = start[j] }, j, next[j], facts) != null) return false
        }
        return true
    }
}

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
 * [checkCancel] runs between units of work; its exception (a cancelled coroutine) ends the run. [watch] shows what is tried and can stop
 * the search with what it has. [guard]: the player's locks and change limit; no candidate, change or option breaks it, and its limit
 * takes the place of [MAX_MEMBER_SWAPS]. CPU work: call it off the main thread.
 */
fun improveTeam(
    brain: TeamBrain, slots: List<TeamSlot>, locked: Set<Int>, anchor: String?, budgetMs: Long = IMPROVE_BUDGET_MS, watch: ImproveWatch? = null, guard: ChangeGuard? = null, checkCancel: () -> Unit,
): Improvement {
    val data = brain.context.data
    val start = (slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)
    val frozen = locked + listOfNotNull(anchorSlot(data, start, anchor))
    val before = brain.score(start).total
    val deadline = System.nanoTime() + budgetMs.coerceAtLeast(0) * 1_000_000
    val tick: () -> Unit = { checkCancel(); if (watch?.stop == true || System.nanoTime() > deadline) throw TimeUp() }
    val team = start.toMutableList()
    var best = before
    // The same team by the quick estimate: a change is tried on it first, and only the best few get the full score.
    var bestQuick = brain.estimate(start).total
    var timedOut = false
    val stones = data.species.mapNotNullTo(HashSet()) { it.megaItem }
    val facts: (TeamSlot) -> Member? = (brain as? DefaultTeamBrain)?.let { db -> { s: TeamSlot -> db.member(s) } } ?: { s: TeamSlot -> memberFacts(data, s) }
    val maxSwaps = guard?.maxSwaps ?: MAX_MEMBER_SWAPS
    val rules = ImproveRules(data, start, facts, (brain as? DefaultTeamBrain)?.bans ?: Bans.NONE, maxSwaps, brain as? DefaultTeamBrain)
    val megaAt = rules.megaAt
    fun allowed(next: List<TeamSlot>, capSwaps: Boolean = true) = guard?.allows(next) != false && rules.allowed(next, capSwaps)
    // Every change scored in the running pass: when the pass kept none, all of them were scored against the team as it is.
    val tried = ArrayList<Pair<Tried, Double>>()
    // Every change ever scored, for the options and the held-back parts (scored again against the end team).
    val seen = LinkedHashSet<Tried>()
    // Where each swapped-in partner came from, for its row.
    val sources = HashMap<TeamSlot, String>()

    /**
     * Takes the best of [options] (each a team and its estimate) by its full score, when that beats the team now by more than [STEP_MIN].
     * Only the [FULL_TRIES] best estimates that beat the team's own are scored in full.
     */
    fun keepBest(options: List<Pair<List<TeamSlot>, Double>>): Boolean {
        val (next, v) = options.filter { it.second > bestQuick + EPS }.sortedByDescending { it.second }.take(FULL_TRIES)
            .map { (t, _) -> tick(); t to brain.score(t).total }.filter { it.second > best + STEP_MIN }.maxByOrNull { it.second } ?: return false
        next.forEachIndexed { i, s -> team[i] = s }
        best = v
        bestQuick = brain.estimate(team).total
        return true
    }

    /** The option for slot [i] that scores highest, kept by [keepBest]; false when none is. */
    fun tryBest(i: Int, options: List<TeamSlot>): Boolean {
        val open = ArrayList<Pair<List<TeamSlot>, Double>>()
        for (s in options.map { guard?.hold(i, it) ?: it }.distinct()) {
            if (s == team[i]) continue
            val next = team.toMutableList().also { it[i] = s }
            if (!allowed(next, capSwaps = false)) continue
            tick()
            watch?.let { w -> w.trying = ImproveTry(s.speciesId?.let { displayName(data, it) }.orEmpty(), i, s.speciesId != team[i].speciesId); w.tried++ }
            val v = brain.estimate(next).total
            Tried(i, s).also { tried += it to v; seen += it }
            if (v > bestQuick && allowed(next)) open += next to v
        }
        return keepBest(open)
    }

    // Check gaps' own fixes for the team as it came in: single moves, abilities, natures and items the set builder may not offer.
    val gapFixes: List<Change> by lazy {
        val left = (deadline - System.nanoTime()) / 1_000_000
        if (left <= 0) emptyList()
        else GapCheck.fresh(brain, start, anchor).own(minOf(GAP_SEED_MS, left / 3), checkCancel = checkCancel).gaps
            .flatMap { g -> g.fixes.filter { it.kind != FixKind.SWAP }.map { it.change } }
    }

    /** Swaps (empty slots, then rarely brought members, then the weakest first), then each member's set, items and gap fixes; true when any change was kept. */
    fun pass(): Boolean {
        var moved = false
        val first = swapFirst(brain, team)
        val order = team.indices.filter { it !in frozen && team[it].keep.isEmpty() && (team[it].speciesId == null || guard == null || it !in guard.stay && maxSwaps > 0) }
            .sortedWith(compareBy({ team[it].speciesId != null }, { it !in first }, { i -> if (team[i].speciesId == null) 0.0 else contribution(brain, team, i) }))
        for (i in order) {
            tick()
            moved = tryBest(i, swapCandidates(brain, team, i, tick, sources)) || moved
        }
        val trickRoom = team.any { "trickroom" in it.moves }
        for (i in team.indices) {
            if (i in frozen || team[i].speciesId == null) continue
            tick()
            val options = arrayListOf(quiet(brain, team[i], rebuilt(data, team[i], brain.buildFor(team, i, team[i].keep)), trickRoom))
            tick()
            // A Mega Stone holder keeps its stone: no item change is tried on it.
            if (team[i].item !in stones) {
                val held = team.withIndex().filter { it.index != i }.mapNotNullTo(HashSet()) { it.value.item }
                brain.itemsFor(team, i, ITEM_TRIES).suggested.map { it.itemId }.filter { it !in held && it !in stones }.let { l -> (brain as? DefaultTeamBrain)?.usualFirst(team[i], l, held) ?: l }.forEach { options += team[i].copy(item = it) }
            }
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
        val open = ArrayList<Pair<List<TeamSlot>, Double>>()
        for (a in top.indices) for (b in a + 1 until top.size) {
            val x = top[a]
            val y = top[b]
            if (x.slot == y.slot) continue
            val next = team.toMutableList().also { it[x.slot] = x.next; it[y.slot] = y.next }
            if (!allowed(next)) continue
            tick()
            watch?.let { it.tried++ }
            val v = brain.estimate(next).total
            // The plan check builds member facts: only for a pair that could be kept.
            if (v > bestQuick && fitsPlan(data, next, x.slot, team) && fitsPlan(data, next, y.slot, team)) open += next to v
        }
        return keepBest(open)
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

    // TeamSearch's target as one more candidate (coordinator ruling 6): whole-member swaps with live sets from the team as it came
    // in, at most [MAX_MEMBER_SWAPS]. It is kept only under Improve's own rules ([allowed], [fitsPlan]) and only when it beats what
    // the local search found, so every floor and line below still applies to it.
    val searchLeft = if (watch?.stop == true) 0L else (deadline - System.nanoTime()) / 1_000_000
    if (brain is DefaultTeamBrain && searchLeft >= SEARCH_MIN_MS && maxSwaps > 0 && start.all { it.speciesId != null }) {
        val held = frozen + guard?.stay.orEmpty() + start.indices.filter { start[it].keep.isNotEmpty() }
        val target = runCatching { improveTargetViaSearch(brain, start, held, null, maxSwaps, budgetMs = searchLeft, checkCancel = { checkCancel(); if (watch?.stop == true) throw TimeUp() }, only = guard?.only) }
            .getOrElse { e -> if (e is kotlinx.coroutines.CancellationException) throw e; null }
            ?.let { t -> if (guard == null) t else t.mapIndexed(guard::hold) }
        if (target != null && target.size == TEAM_SIZE && allowed(target)) {
            val changed = target.indices.filter { target[it].speciesId != start[it].speciesId }
            val v = brain.score(target).total
            if (v > best + STEP_MIN && changed.all { fitsPlan(data, target, it, start) }) {
                changed.forEach { i -> if (target[i] !in sources) brain.useLine(target[i].speciesId!!)?.let { sources[target[i]] = it } }
                target.forEachIndexed { i, s -> team[i] = s }
                best = v
            }
        }
    }

    // A Pokémon that stays is a Pokémon that stays, not one that leaves here and joins there.
    inOldPlaces(start, team).let { l -> if (l != team.toList() && allowed(l, capSwaps = false)) l.forEachIndexed { i, s -> team[i] = s } }

    val b = brain as? DefaultTeamBrain
    val trickRoom = team.any { "trickroom" in it.moves }
    /** The benchmarks a set change crosses with its nature and Stat Points (none for other changes). */
    fun benchOf(c: Change, end: List<TeamSlot>): List<String> {
        if (b == null || c.kind != ChangeKind.SET) return emptyList()
        val now = end[c.slot]
        val was = start[c.slot]
        if (now.nature == was.nature && now.sp == was.sp) return emptyList()
        return benchmarks(b, now.copy(nature = was.nature, sp = was.sp), now, trickRoom)
    }

    /** The duel facts of [c] on [end] against [end] without it; null without the real brain (no duels to read). */
    fun factsOf(c: Change, without: List<TeamSlot>, end: List<TeamSlot>): MatchupFacts? = b?.let { matchupFacts(it, without, end, c.slot, benchOf(c, end)) }

    /** True when [next] brings in a Pokémon nobody plays ([DefaultTeamBrain.useLine] is null): it needs a strong duel case. */
    fun unused(next: TeamSlot, was: TeamSlot): Boolean = b != null && next.speciesId != was.speciesId && next.speciesId?.let(b::useLine) == null

    /**
     * True when [c] clears the floor: [CHANGE_MIN] and a duel it wins, or an answer to a thin top threat; a Mega trade, or a Pokémon
     * nobody plays, [MEGA_TRADE_MIN].
     */
    fun clears(c: Change, gain: Double, f: MatchupFacts?, end: List<TeamSlot>, base: List<TeamSlot>): Boolean {
        if (f == null) return gain >= CHANGE_MIN
        val keyMember = c.slot == megaAt || keptJobNote(base, c.slot, end[c.slot], facts) != null
        if (keyMember && end[c.slot].speciesId != base[c.slot].speciesId) return gain >= MEGA_TRADE_MIN && f.hasFact
        if (unused(end[c.slot], base[c.slot])) return gain >= MEGA_TRADE_MIN && f.hasFact
        if (b != null && groundedBallPlan(b, base, end, c.slot) == NO_PLAN) return false
        if (guardLossNote(base, c.slot, end[c.slot], facts) != null) return gain >= MEGA_TRADE_MIN && f.hasFact
        return f.fixesTop && gain > 0.0 || gain >= CHANGE_MIN && f.hasFact
    }

    // Drop what doesn't clear the floor, smallest first, so every row left wins a real matchup and pulls its weight.
    var kept = changesBetween(data, start, team)
    while (true) {
        checkCancel()
        val end = applyChanges(start, kept)
        val top = brain.score(end).total
        val drop = kept.mapNotNull { c ->
            val without = applyChanges(start, kept.filterNot { it === c })
            if (!allowed(without)) return@mapNotNull null
            val loss = top - brain.score(without).total
            if (!clears(c, loss, factsOf(c, without, end), end, start)) c to loss else null
        }.minByOrNull { it.second }?.first ?: break
        kept = kept.filterNot { it === drop }
    }
    /**
     * [c] with its Pokémon's next most used item that is legal beside [rest] (Item Clause, its own Mega Stone only, no Choice item or
     * Assault Vest over a status move), kept only when it still clears the floor; null when that item is taken or doesn't pay.
     */
    fun withNextItem(c: Change, rest: List<Change>): Change? {
        val withC = applyChanges(start, rest + c)
        val slot = withC[c.slot]
        val held = withC.filterIndexed { i, _ -> i != c.slot }.mapNotNullTo(HashSet()) { it.item }
        val status = memberFacts(data, slot)?.status.orEmpty().isNotEmpty()
        val item = b?.builds?.usageOf(slot)?.items.orEmpty().map { it.first.id }.firstOrNull { id ->
            val stone = data.species.filter { it.isMega && it.megaItem == id }
            id != slot.item && id !in held && itemMakesSense(data, slot, id) && !(status && (id in CHOICE_ITEMS || id == "assaultvest")) &&
                (stone.isEmpty() || stone.any { it.baseSpecies == slot.speciesId })
        } ?: return null
        val name = data.items.firstOrNull { it.id == item }?.name ?: item
        val alt = c.copy(to = "${c.to} with $name", apply = { s -> c.apply(s).copy(item = item) })
        val without = applyChanges(start, rest)
        val end = applyChanges(start, rest + alt)
        if (!allowed(end)) return null
        return alt.takeIf { clears(it, brain.score(end).total - brain.score(without).total, factsOf(it, without, end), end, start) }
    }

    // A swap to a Pokémon nobody plays that stays only because dropping it alone breaks a clause (another change's item under Item
    // Clause) is a filler, not a suggestion: it goes. The change it props up comes back with its next most used legal item when that
    // still pays, else it goes too (coach 2026-12-27: Garchomp to Pawmot only kept Floette-Eternal's item legal).
    while (true) {
        checkCancel()
        val end = applyChanges(start, kept)
        val filler = kept.firstOrNull { c -> unused(end[c.slot], start[c.slot]) && !allowed(applyChanges(start, kept.filterNot { it === c })) } ?: break
        val propped = kept.firstOrNull { d -> d !== filler && allowed(applyChanges(start, kept.filterNot { it === filler || it === d })) } ?: break
        val rest = kept.filterNot { it === filler || it === propped }
        kept = rest + listOfNotNull(withNextItem(propped, rest))
    }
    if (brain.score(applyChanges(start, kept)).total <= before) kept = emptyList()

    val end = applyChanges(start, kept)
    val final = brain.score(end)
    val explained = kept.map { c ->
        checkCancel()
        val withoutTeam = applyChanges(start, kept.filterNot { it === c })
        val without = brain.score(withoutTeam)
        val megaNote = if (c.slot == megaAt && end[c.slot].speciesId != start[c.slot].speciesId) megaLine(data, start[c.slot], end) else null
        val ballPlan = b?.let { groundedBallPlan(it, withoutTeam, end, c.slot) }?.takeUnless { it == NO_PLAN }
        val reason = factsOf(c, withoutTeam, end)?.reason(listOfNotNull(megaNote, keptJobNote(start, c.slot, end[c.slot], facts), guardLossNote(withoutTeam, c.slot, end[c.slot], facts), ballPlan)) ?: "Raises the team score"
        c.copy(reason = reason, gain = final.total - without.total, source = swapSource(b, sources, end[c.slot]).takeIf { c.kind == ChangeKind.SWAP || c.kind == ChangeKind.ADD })
    }
    // Everything tried, on a slot no kept change touches, scored again against the end team.
    val touched = kept.mapTo(HashSet()) { it.slot }
    val finalQuick = brain.estimate(end)
    fun with(t: Tried) = end.toMutableList().also { it[t.slot] = t.next }
    val quick = seen.mapNotNull { t ->
        checkCancel()
        if (t.slot in touched || t.next == end[t.slot]) return@mapNotNull null
        val next = with(t)
        if (!allowed(next, capSwaps = false) || !fitsPlan(data, next, t.slot, end)) return@mapNotNull null
        t to brain.estimate(next)
    }
    // The best of them in full, for the options shown: what they gain is read against the end team's full score.
    val scored = quick.filter { it.second.total >= finalQuick.total - 2 * OPTION_SLACK }.sortedByDescending { it.second.total }.take(FINALISTS)
        .map { (t, _) -> checkCancel(); t to brain.score(with(t)) }
    // Fix by a move (guided spec G4): a foe nothing on the end team hits super effectively, answered by one move on a member, beside the swaps.
    val moveOptions = b?.let { answerMoveOptions(it, end, final, frozen, checkCancel) }.orEmpty().filter { guard?.allows(applyChanges(end, listOf(it))) != false }
    val options = optionsFor(brain, end, final, scored, sources, megaAt).let { o -> o + moveOptions.filter { m -> o.none { it.slot == m.slot && it.kind == ChangeKind.SET } } }
    return Improvement(
        before, if (explained.isEmpty()) before else final.total, explained, timedOut,
        options, heldBackOf(brain, end, final, finalQuick, quick.map { it.second }), planLine(brain, end, final),
        if (explained.isEmpty() && options.isEmpty()) verdictLine(brain, end) else null,
    )
}

/**
 * "Nothing clears the bar. Beats 14 of the top 20 in duels; risk: their Sylveon beats 5 of your 6": what the team does well and
 * the threat that beats most of it, when Improve has nothing worth suggesting.
 */
internal fun verdictLine(brain: TeamBrain, end: List<TeamSlot>): String? {
    val b = brain as? DefaultTeamBrain ?: return null
    val ms = b.membersOf(end)
    if (ms.size < TEAM_SIZE || b.threats.isEmpty()) return null
    val tr = ms.any { Role.TRICK_ROOM in it.roles }
    val cells = ms.map { it.cellsOn(ms, tr, b.doubles) }
    val answers = b.scorer.answers(ms)
    val handled = b.threats.indices.count { answers[it] >= 2.0 }
    val worst = b.threats.indices.maxByOrNull { k -> cells.count { loses(it.getOrElse(k) { 0.0 }) } }
    val risk = worst?.let { k -> " Risk: their ${b.threats[k].name} beats ${cells.count { loses(it.getOrElse(k) { 0.0 }) }} of your ${ms.size}." } ?: ""
    return "No change is worth it: each one costs a job or wins no real matchup. Two or more answers to $handled of the top ${b.threats.size}.$risk"
}

/** The source line of a swapped-in Pokémon, found by its species: a later set change on the slot keeps where it came from. */
private fun sourceOf(sources: Map<TeamSlot, String>, slot: TeamSlot): String? =
    sources[slot] ?: sources.entries.firstOrNull { it.key.speciesId == slot.speciesId }?.value

/** A swap's source line: where it shows up in real play ([DefaultTeamBrain.useLine]) first, then its pairing line. */
internal fun swapSource(b: DefaultTeamBrain?, sources: Map<TeamSlot, String>, slot: TeamSlot): String? =
    listOfNotNull(slot.speciesId?.let { b?.useLine(it) }, sourceOf(sources, slot)).joinToString(" · ").ifEmpty { null }

/** "Gives up the Mega: Meganium adds the least to this team", or "Trades Mega Meganium for Mega Charizard Y". */
private fun megaLine(data: GameData, was: TeamSlot, end: List<TeamSlot>): String {
    val name = displayName(data, was.speciesId!!)
    val other = end.firstNotNullOfOrNull { s -> battleSpecies(data, s)?.takeIf { it.isMega } }
    return if (other != null) "Trades Mega $name for ${displayName(other)}" else "Gives up the Mega: $name adds the least to this team"
}

/** "Trick Room · Trick Room window: Farigiraf sets it for Heatran and Clawitzer": the plan and its win condition, or the gap. */
private fun planLine(brain: TeamBrain, end: List<TeamSlot>, score: TeamScore): String? {
    if (end.count { it.speciesId != null } < TEAM_SIZE) return null
    val win = score.parts.firstOrNull { it.part == Part.WIN_CONDITION }?.reasons?.firstOrNull()?.text
    // The same style words as the Game plan ([stylesOf]): a Tailwind team reads "Tailwind", not "Hyper offense".
    val style = styleLabel(stylesOf(brain.context.data, end)).ifEmpty { null }
    return listOfNotNull(style, win).joinToString(" · ")
}

/**
 * The options: per slot the best change on the end team that clears the same floor as a change (owner 2026-12-26): it adds
 * [CHANGE_MIN] and wins a real duel, or it answers a top-[TOP_FIX] threat the team had fewer than 2 answers to (then it may cost up to
 * [OPTION_SLACK]); a Mega trade [MEGA_TRADE_MIN]. [MAX_OPTIONS] at most, the best first. Each reason is its duel facts and its cost.
 */
private fun optionsFor(
    brain: TeamBrain, end: List<TeamSlot>, final: TeamScore, scored: List<Pair<Tried, TeamScore>>, sources: Map<TeamSlot, String>, megaAt: Int?,
): List<Change> {
    val data = brain.context.data
    val b = brain as? DefaultTeamBrain ?: return emptyList()
    return scored.mapNotNull { (t, s) ->
        val gain = s.total - final.total
        if (gain < -OPTION_SLACK) return@mapNotNull null
        val next = end.toMutableList().also { it[t.slot] = t.next }
        val trickRoom = next.any { "trickroom" in it.moves }
        val bench = if (t.next.speciesId == end[t.slot].speciesId && (t.next.nature != end[t.slot].nature || t.next.sp != end[t.slot].sp))
            benchmarks(b, t.next.copy(nature = end[t.slot].nature, sp = end[t.slot].sp), t.next, trickRoom) else emptyList()
        val f = matchupFacts(b, end, next, t.slot, bench)
        val mega = t.slot == megaAt && t.next.speciesId != end[t.slot].speciesId
        val kept = keptJobNote(end, t.slot, t.next, b::member) ?: guardLossNote(end, t.slot, t.next, b::member)
        val unused = t.next.speciesId != end[t.slot].speciesId && t.next.speciesId?.let(b::useLine) == null
        val ok = if (mega || kept != null || unused) gain >= MEGA_TRADE_MIN && f.hasFact else f.fixesTop || gain >= OPTION_MIN && f.hasFact
        if (!ok) return@mapNotNull null
        val ballPlan = groundedBallPlan(b, end, next, t.slot)
        if (ballPlan == NO_PLAN) return@mapNotNull null
        val change = changesBetween(data, end, next).singleOrNull() ?: wholeSlot(data, end, t)
        val megaNote = if (mega) megaLine(data, end[t.slot], next) else null
        change.copy(reason = f.reason(listOfNotNull(megaNote, kept, ballPlan)), gain = gain, source = swapSource(b, sources, t.next).takeIf { change.kind == ChangeKind.SWAP })
    }.groupBy { it.slot }.values.map { list -> list.maxWith(compareBy({ it.gain }, { it.kind == ChangeKind.SWAP })) }
        .sortedWith(compareBy({ -it.gain }, { it.slot })).take(MAX_OPTIONS)
}

/** A set and an item change on one slot as one row (an option is one tick): "Grimmsnarl: Light Clay · Reflect → …". */
private fun wholeSlot(data: GameData, end: List<TeamSlot>, t: Tried): Change {
    val parts = changesBetween(data, end, end.toMutableList().also { it[t.slot] = t.next })
    return parts.first().copy(from = parts.joinToString(" · ") { it.from }, to = parts.joinToString(" · ") { it.to }, apply = { t.next })
}

/** "Adds Intimidate · Adds Fake Out · Costs: Steel: 3 weak": what it fixes (two at most), then what it costs most. */
internal fun optionReason(fixes: List<Reason>, costs: List<Reason>): String =
    (fixes.take(2).map { it.text } + listOfNotNull(costs.firstOrNull()?.let { "Costs: ${it.text}" })).joinToString(" · ")

/**
 * The parts [final] loses at least [HELD_BACK_MIN] on, most first, [HELD_BACK_MAX] at most, each with its worst line in battle terms
 * ([battleWeakLine] for a weak spot). A part is [HeldBack.movable] when one of the [tried] teams' estimates has it higher than [quick],
 * the end team's own.
 */
private fun heldBackOf(brain: TeamBrain, end: List<TeamSlot>, final: TeamScore, quick: TeamScore, tried: List<TeamScore>): List<HeldBack> =
    final.parts.filter { it.max - it.points >= HELD_BACK_MIN }.sortedByDescending { it.max - it.points }.take(HELD_BACK_MAX).map { p ->
        // Its worst line; a part with none (Power, a neutral field) by its first line ("Average base stats 520"), else its name.
        val worst = p.reasons.minByOrNull { it.points }?.takeIf { it.points < 0 }
        val text = worst?.let { battleWeakLine(brain, end, it) ?: theirLine(it) ?: it.text } ?: p.reasons.firstOrNull()?.text?.substringBefore(": ") ?: p.part.label
        fun points(s: TeamScore) = s.parts.firstOrNull { it.part == p.part }?.points ?: 0.0
        val movable = tried.any { points(it) > points(quick) + EPS }
        HeldBack(p.part, text, p.max - p.points, movable)
    }

/**
 * A threat line as the foe's ("Their Incineroar beats 4 of your 6", "No answer to their Garchomp"): after Improve brings in an
 * Incineroar, "Few good answers to Incineroar" would read as the team's own. Null for any other line.
 */
private fun theirLine(r: Reason): String? {
    if (!r.key.startsWith("threat:")) return null
    Regex("""^Few good answers to (.+): it beats (\d+) of your (\d+)$""").find(r.text)?.let { m ->
        return "Their ${m.groupValues[1]} beats ${m.groupValues[2]} of your ${m.groupValues[3]}"
    }
    if (r.text.startsWith("No answer to ")) return "No answer to their ${r.text.removePrefix("No answer to ")}"
    if (r.text.startsWith("One answer to ")) return "One answer to their ${r.text.removePrefix("One answer to ")}"
    return null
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
    // With changes the parts are read on the team with all of them (owner 2026-12-26): said so, as unticking one changes it.
    return (if (noGain) "Held back by: " else "With these changes, still held back by: ") + "$parts.$why"
}

/** "5", "2.1": whole points without a decimal. */
internal fun points(x: Double): String = if (abs(x - x.roundToInt()) < 0.05) "${x.roundToInt()}" else "%.1f".format(x)

/** True when slot [i] of [next] is the same species as in [base], or a partner that doesn't clash with the rest of [next] ([pickFit]). */
internal fun fitsPlan(data: GameData, next: List<TeamSlot>, i: Int, base: List<TeamSlot>): Boolean {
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

/** How much the estimated team score ([TeamBrain.estimate]) drops without member [i]: the smallest drop is the weakest member. */
internal fun contribution(brain: TeamBrain, team: List<TeamSlot>, i: Int): Double =
    brain.estimate(team).total - brain.estimate(team.toMutableList().also { it[i] = TeamSlot() }).total

/**
 * The slots to swap first: members the best four hardly ever hold ([rareReason]), whatever they add to the score. Never the team's only
 * Trick Room or Tailwind setter: it stays home in the easy matches and still carries the plan.
 */
internal fun swapFirst(brain: TeamBrain, team: List<TeamSlot>): Set<Int> {
    val rare = brain.estimate(team).parts.flatMap { it.reasons }.filter { it.key.startsWith("rare:") }.mapTo(HashSet()) { it.key.removePrefix("rare:") }
    if (rare.isEmpty()) return emptySet()
    val members = team.map { s -> s.speciesId?.let { memberFacts(brain.context.data, s) } }
    fun sets(m: Member) = Role.TRICK_ROOM in m.roles || Role.TAILWIND in m.roles
    val setters = members.count { it != null && sets(it) }
    return members.indices.filterTo(HashSet()) { i -> members[i]?.let { it.id in rare && !(sets(it) && setters == 1) } == true }
}

/**
 * Partners for slot [i] (empty or a swap), best first: owned ones first, then the rest (Improve tags those "Not owned"). Each comes with its
 * team-context build and best free item. The real brain's gap filler is asked directly, with fewer builds per run; another brain
 * goes through [TeamBrain.fillGaps] on the team with that slot emptied. A partner that clashes with the rest ([PickFit.clashes]: too fast
 * for Trick Room, Cloud Nine on a rain team, a second weather) is never tried. With [keep] the real brain's gap filler ranks only the
 * partners it keeps (Check gaps: not weak to the gap's type); another brain ignores it. With real usage ranks, only Pokémon in the top
 * [SWAP_POOL_RANKS] are partners ([DefaultTeamBrain.swapPool]): a swap brings in what people actually use, and no other Pokémon is
 * built or duelled for it.
 */
internal fun partners(brain: TeamBrain, team: List<TeamSlot>, i: Int, tick: () -> Unit, keep: (Member) -> Boolean = { true }): List<TeamSlot> {
    val (owned, notOwned) = if (brain is DefaultTeamBrain) GapFiller(brain).rank(team, i, keep, SWAP_TRIES, SWAP_BUILDS, tick, swapPoolOnly = true, deep = false)
    else brain.fillGaps(team.toMutableList().also { it[i] = TeamSlot() }, null, SWAP_TRIES, tick).let { it.owned to it.notOwned }
    // Owned first, then the rest (owner 2026-12-26: a collection of only the team's six left Improve with no swap at all).
    val pick = owned + notOwned
    val held = team.withIndex().filter { it.index != i }.mapNotNullTo(HashSet()) { it.value.item }
    val data = brain.context.data
    val others = team.filterIndexed { j, s -> j != i && s.speciesId != null }.mapNotNull { memberFacts(data, it) }
    val plan = pickPlan(others)
    return pick.map { s -> s.candidate.slot.let { c -> if (c.item in held) c.copy(item = null) else c } }
        .map { if (brain is DefaultTeamBrain) withUsualItem(brain, team, i, it, held) else it }
        .filter { c -> memberFacts(data, c)?.let { !pickFit(data, others, it, plan).clashes } ?: true }
}

/** Slot by slot, what changed from [start] to [end]: one row for a new Pokémon, else a set row and an item row. Reasons come later. */
internal fun changesBetween(data: GameData, start: List<TeamSlot>, end: List<TeamSlot>): List<Change> = start.indices.flatMap { i ->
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
    if (a.sp != b.sp) { old += spShort(a.sp); new += spShort(b.sp) }
    return Change(i, ChangeKind.SET, who, old.joinToString(" · "), new.joinToString(" · "), "") { it.copy(moves = b.moves, ability = b.ability, nature = b.nature, sp = b.sp) }
}

/** [groundedBallPlan]'s answer for an Iron Ball on a Flying type or Levitate user that has no plan: the change is not offered. */
internal const val NO_PLAN = ""

/**
 * The stated plan for an Iron Ball on a Flying type or Levitate user (coordinator 2026-12-27: "Clawitzer → Iron Ball Salamence" read as
 * noise): the team sets Trick Room and the ball lets it move before more of the top threats there than it did, or the slot it replaces
 * did. "Iron Ball plan: Speed 72 under Trick Room moves before 14 of the top 20 (was 3); it is grounded, so Ground moves hit it".
 * [NO_PLAN] when either fails; null when [next] holds no such ball (nothing to state).
 */
internal fun groundedBallPlan(b: DefaultTeamBrain, before: List<TeamSlot>, next: List<TeamSlot>, slot: Int): String? {
    val inc = next[slot]
    if (inc.item != IRON_BALL) return null
    val m = b.member(inc) ?: return null
    if (!m.airborne) return null
    if (next.none { "trickroom" in it.moves }) return NO_PLAN
    fun under(speed: Int) = b.threats.count { it.speed > speed }
    val now = under(m.speed)
    val was = listOfNotNull(b.member(inc.copy(item = null)), before[slot].takeIf { it.speciesId != null }?.let(b::member)).maxOf { under(it.speed) }
    if (now <= was) return NO_PLAN
    return "Iron Ball plan: Speed ${m.speed} under Trick Room moves before $now of the top ${b.threats.size} (was $was); it is grounded, so Ground moves hit it"
}
