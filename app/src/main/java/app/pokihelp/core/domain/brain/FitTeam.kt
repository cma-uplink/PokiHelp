package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.CORES
import app.pokihelp.core.domain.readTogether
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.CHOICE_ITEMS
import app.pokihelp.core.domain.damage.DEF_AS_ATTACK
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.feature.calc.withSp
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.legalSp

/**
 * What Fit team made for one slot: the whole set ([slot]: moves, ability, item, nature, Stat Points), the team score with the slot as
 * it was ([before]) and with the new set ([after]), and up to two short reasons in plain words ("covers Fairy", "brings Fake Out").
 * The reasons name what the new set adds over the set the user built; for a new slot (no moves yet) over the most-used set
 * ([vsMostUsed]), so "adds Protect" never shows when players run Protect on it anyway.
 */
data class FitResult(
    val slot: TeamSlot, val before: Double, val after: Double, val reasons: List<String>, val timedOut: Boolean = false,
    val vsMostUsed: Boolean = false,
)

/** The editor's line after Fit team: "Fit team: covers Fairy, brings Fake Out". */
fun fitLine(result: FitResult, was: TeamSlot): String = when {
    result.slot == was -> "Fit team: this set already fits your team"
    result.reasons.isEmpty() && result.vsMostUsed -> "Fit team: the most-used set, tuned for your team"
    result.reasons.isEmpty() -> "Fit team: set built for your team"
    else -> "Fit team: " + result.reasons.joinToString(", ")
}

/**
 * Fit whole team's answer: the team with every member fitted in turn ([slots]), how many sets changed of how many members, the team
 * score before and after, and up to two short reasons for the whole change ("adds speed control", "answers Incineroar").
 */
data class WholeFit(val slots: List<TeamSlot>, val changed: Int, val members: Int, val before: Double, val after: Double, val reasons: List<String>)

/** "Fitted 4 of 6: adds speed control, answers Incineroar", or that every set already fits. */
fun wholeFitLine(fit: WholeFit): String = when {
    fit.changed == 0 -> "Every set already fits your team."
    fit.reasons.isEmpty() -> "Fitted ${fit.changed} of ${fit.members}."
    else -> "Fitted ${fit.changed} of ${fit.members}: " + fit.reasons.joinToString(", ")
}

/**
 * Fit whole team (owner 2026-12-25): [fitTeam] for each member in slot order, each on the team as already fitted. Kept moves and Mega
 * Stones stay as Fit team keeps them; a member whose set already fits stays as it is. [onMember] hears (member number, members)
 * before each one. [stop]: true ends the run before the next member and keeps the sets found so far. Null when the brain is not the real one or the team has fewer than two members. CPU work: call it off the main
 * thread; [checkCancel] ends it.
 */
fun wholeFit(
    brain: TeamBrain, slots: List<TeamSlot>, budgetMs: Long = FIT_BUDGET_MS, onMember: (Int, Int) -> Unit = { _, _ -> }, checkCancel: () -> Unit = {},
    /** The Calc's top N foes for the one-judge check ([fitMetaSeeds]); null reads the brain's own. */
    threats: List<ThreatSet>? = null,
    stop: () -> Boolean = { false },
    /** Only these places are fitted; null: all. */
    only: Set<Int>? = null,
    /** Puts what the player locked on a place's set back ([ChangeGuard.hold]): every set tried has it. */
    hold: (Int, TeamSlot) -> TeamSlot = { _, s -> s },
): WholeFit? {
    val b = brain as? DefaultTeamBrain ?: return null
    val start = (slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)
    if (start.count { it.speciesId != null } < 2) return null
    val filled = start.indices.filter { start[it].speciesId != null && (only == null || it in only) }
    val team = start.toMutableList()
    var changed = 0
    var total = b.score(team).total
    filled.forEachIndexed { n, i ->
        checkCancel()
        if (stop()) return@forEachIndexed
        onMember(n + 1, filled.size)
        val r = fitTeam(b, team, i, budgetMs, checkCancel, threats) { hold(i, it) } ?: return@forEachIndexed
        if (r.slot == team[i]) return@forEachIndexed
        // A fit never takes a job off the team (2026-12-26): the only Trick Room, Fake Out or screens stay.
        if (jobBreak(team, i, r.slot, b::member) != null) return@forEachIndexed
        // Kept only when the team as a whole scores [WHOLE_FIT_MIN] higher, or the same with a Stat Points change that crosses a
        // benchmark (owner 2026-12-26: no "+1 Def" noise): a member's fit starts from a fresh set and may land below what it had.
        val next = b.score(team.toMutableList().also { it[i] = r.slot }).total
        val bench = r.slot.speciesId == team[i].speciesId && (r.slot.nature != team[i].nature || r.slot.sp != team[i].sp) &&
            benchmarks(b, r.slot.copy(nature = team[i].nature, sp = team[i].sp), r.slot, team.any { "trickroom" in it.moves }).isNotEmpty()
        // A set that makes no sense gives way to one that does, whatever the score says.
        val mends = setProblems(b.data, team[i]).isNotEmpty() && setProblems(b.data, r.slot).isEmpty()
        if (next > total + WHOLE_FIT_MIN || mends || bench && next >= total - 1e-9) { team[i] = r.slot; total = next; changed++ }
    }
    val before = b.score(start)
    val after = b.score(team)
    return WholeFit(team, changed, filled.size, before.total, after.total, if (changed == 0) emptyList() else fitReasons(b, before, after).take(2))
}

/** About a second on a phone: the JVM run takes a fraction of it (FitTeamTest measures it). */
const val FIT_BUDGET_MS = 900L
/** Fit whole team keeps a member's new set only when the team score rises this much (or it crosses a benchmark). */
const val WHOLE_FIT_MIN = 0.5
/** A move Fit team swaps in that players rarely run (under [COMMON_MOVE_SHARE]) must add this much to the team score. */
private const val RARE_MOVE_MIN = 1.0
/** A move on at least this share of the species' sets is "commonly used" (live move shares, else Smogon). */
private const val COMMON_MOVE_SHARE = 0.15
/** Any changed move, item or ability must add at least this much, or it goes back to the user's own. */
private const val FIELD_MIN = 0.3
/** Moves in the pool, best first by the team-aware move value, plus the role moves the team lacks and what players run. */
private const val FIT_POOL = 16
/** Per move place, this many by the cheap cut and this many by move value are scored in full (a full score works out 12 duels). */
private const val FIT_SHORTLIST = 2
/** Passes over moves, ability, nature and item at most; the climb ends sooner when a pass changes nothing. */
private const val FIT_ROUNDS = 2
/** A change is kept only when the aim rises by more than this: a tie keeps the set players run. */
private const val FIT_MIN_GAIN = 0.05
/**
 * A move's team-aware value (BuildAdvisor's 0-100, usage and ability boosts included) adds this many points per 100 next to the team
 * score. Small next to a real team gain (a missing job is worth 3 to 5), it breaks ties toward same-type moves, boosted ones (Mega
 * Launcher's pulses) and what players run; the team score itself may never drop for it.
 */
private const val MOVE_VALUE_WEIGHT = 1.0

/** Thrown by the clock; caught in [FitSearch], never seen outside. No stack trace: it is control flow. */
private class FitTimeUp : RuntimeException(null, null, false, false)

/**
 * Fit team (owner 2026-12-25): the set for slot [index] that most raises the TEAM score, inside the rules of a sensible set
 * ([FitRules]). It starts from what players run (usage), the team-aware proposal and the fixed one, keeps the best clean start,
 * then climbs: a move, the ability, the nature and Stat Points, the item, each kept only when the team score rises. Kept move places
 * stay; a Mega Stone the slot holds stays (Fit team never adds or drops one); Item Clause holds. Null for an empty slot, a slot with
 * no teammates, or a brain that is not the real one. CPU work, at most about [budgetMs]: call it off the main thread.
 */
fun fitTeam(
    brain: TeamBrain, slots: List<TeamSlot>, index: Int, budgetMs: Long = FIT_BUDGET_MS, checkCancel: () -> Unit = {},
    /** The Calc's top N foes for the one-judge check ([fitMetaSeeds]); null reads the brain's own. */
    threats: List<ThreatSet>? = null,
    /** Puts what the player locked on this set back: every set tried has it, so the best one is the best with it. */
    hold: (TeamSlot) -> TeamSlot = { it },
): FitResult? {
    val b = brain as? DefaultTeamBrain ?: return null
    val team = (slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)
    val now = team.getOrNull(index) ?: return null
    val species = now.speciesId?.let(b.data.speciesById::get) ?: return null
    if (team.withIndex().none { it.index != index && it.value.speciesId != null }) return null
    val rules = b.fitRules(team, index) ?: return null
    // One judge (polish47 P1): Optimize vs meta's sets for this member, worked out before the clock starts (cached, warmed per member).
    val seeds = try {
        fitMetaSeeds(b, team, index, threats, checkCancel)
    } catch (e: Exception) {
        if (e is java.util.concurrent.CancellationException) throw e
        emptyList()
    }
    val held = if (FINAL_GAMBIT in now.moves) { x -> gambitHeld(b, now, hold(x)) } else hold
    return FitSearch(b, team, index, species, rules, budgetMs, checkCancel, seeds, held).run()
}

/** [x] with what [now]'s Final Gambit runs on put back: the move itself, and its nature, points and item when [x] has less HP or Speed. */
private fun gambitHeld(b: DefaultTeamBrain, now: TeamSlot, x: TeamSlot): TeamSlot {
    if (x.speciesId != now.speciesId) return x
    val y = if (FINAL_GAMBIT in x.moves) x else x.copy(moves = now.moves)
    val was = b.member(now) ?: return y
    val m = b.member(y) ?: return y
    return if (m.stats.hp >= was.stats.hp && m.speed >= was.speed) y else y.copy(nature = now.nature, sp = now.sp, item = now.item)
}

private class FitSearch(
    val b: DefaultTeamBrain, val team: List<TeamSlot>, val index: Int, val species: Species, val rules: FitRules,
    private val budgetMs: Long, val checkCancel: () -> Unit, seeds: List<TeamSlot> = emptyList(), val hold: (TeamSlot) -> TeamSlot = { it },
) {
    val data = b.data
    val now = team[index]
    val others = b.membersOf(team.filterIndexed { i, _ -> i != index })
    val needs = b.builds.needs(others)
    val held = team.filterIndexed { i, _ -> i != index }.mapNotNullTo(HashSet()) { it.item }
    val megaStone = now.item?.takeIf { it in b.megaStones }
    val form = battleSpecies(data, now)!!
    val usage = b.builds.usageOf(now)
    private var end = 0L
    /** The climb's own end: the rest of the budget is for the full scores of its best sets. */
    private var deadline = 0L

    /** Starts the budget: after the team's own score, which on a cold brain can take longer than all of it. */
    private fun startClock() {
        end = System.nanoTime() + budgetMs.coerceAtLeast(0) * 1_000_000
        deadline = end - (budgetMs.coerceAtLeast(0) * (1 - SEARCH_SHARE) * 1_000_000).toLong()
    }

    fun tick() { checkCancel(); if (System.nanoTime() > deadline) throw FitTimeUp() }
    fun on(x: TeamSlot) = team.toMutableList().also { it[index] = x }
    /** The team score with [x]: the quick estimate the climb runs on, and in full, which decides between its best sets. */
    fun quick(x: TeamSlot): Double = b.scorer.rank(b.membersOf(on(x)))
    private val fullCache = HashMap<TeamSlot, Double>()
    fun value(x: TeamSlot): Double = fullCache.getOrPut(x) { b.scorer.score(b.membersOf(on(x)), explain = false).total }
    fun movesOf(x: TeamSlot) = x.moves.mapNotNull { it?.let(data.movesById::get) }
    fun valueOf(x: TeamSlot, m: Move) = b.builds.valueOnSlot(x, m, needs)

    /**
     * Optimize vs meta's sets for this member ([fitMetaSeeds]) with the kept move places back in place and the slot's own Mega Stone:
     * starts for the climb, and the floor the answer never ends below (polish47 P1).
     */
    val metaSets: List<TeamSlot> by lazy {
        seeds.mapNotNull { s0 ->
            val s = sound(withKept(s0))
            when {
                s.speciesId != now.speciesId -> null
                megaStone != null -> s.copy(item = megaStone)
                s.item in b.megaStones || s.item != null && s.item in held -> null
                else -> s
            }
        }.distinct()
    }

    private val ownMoves = now.moves.filterNotNullTo(HashSet())

    /** [x] with its moves, nature, Stat Points and item made to agree ([repairSet]); a Mega Stone and what is locked ([hold]) stay. */
    fun sound(x: TeamSlot): TeamSlot = hold(b.sensible(on(hold(x)), index, keepItem = megaStone != null, ownMoves = ownMoves))

    /** [now] with only its kept moves. */
    val keptOnly = now.copy(moves = now.moves.mapIndexed { i, m -> m.takeIf { i in now.keep } })

    /** The moves worth trying in a place: the [FIT_POOL] best by team-aware value, the role moves the team lacks, what players run. */
    val pool: List<Move> by lazy {
        val allowed = b.builds.learnable(species).filter(rules::moveAllowed)
        val ranked = allowed.map { it to valueOf(keptOnly, it) }.sortedByDescending { it.second }.map { it.first }
        val roles = allowed.filter { m ->
            val k = MoveKinds.of(m)
            MoveKind.PROTECT in k || MoveKind.FAKE_OUT in k && !needs.fakeOut || MoveKind.REDIRECT in k && !needs.redirection ||
                (MoveKind.SPEED_CONTROL in k || MoveKind.TRICK_ROOM in k || MoveKind.TAILWIND in k)
        }
        val played = usage?.moves?.map { it.first.id }.orEmpty().mapNotNull { id -> allowed.firstOrNull { it.id == id } }
        (ranked.take(FIT_POOL) + roles + played).distinctBy { it.id }
    }

    /** [x]'s moves with every kept place back in place and the rest in order around them. */
    fun withKept(x: TeamSlot): TeamSlot {
        if (now.keep.isEmpty()) return x
        val keptIds = now.keep.mapNotNullTo(HashSet()) { now.moves.getOrNull(it) }
        val rest = x.moves.filterNotNull().filter { it !in keptIds }.toMutableList()
        return x.copy(moves = List(MOVES_PER_SLOT) { p -> if (p in now.keep) now.moves[p] else rest.removeFirstOrNull() })
    }

    /** A proposal from [adv] (team-aware moves, ability, nature, SP) around the kept places; the item stays. */
    fun proposal(adv: BuildAdvisor): TeamSlot = withKept(adv.propose(keptOnly, others, adv.needs(others)).slot.copy(item = now.item))

    /** The most used set, as far as the rules allow: moves by share, the top legal ability, a spread that fits the plan, a free item. */
    fun popular(): TeamSlot? {
        val u = usage?.takeIf { it.moves.isNotEmpty() } ?: return null
        var x = keptOnly
        for ((m, share) in u.moves) {
            val free = x.moves.indexOf(null).takeIf { it >= 0 } ?: break
            if (m.id in x.moves || !rules.moveAllowed(m) || m.id !in ownMoves && misplacedMove(m.id, share, null, null)) continue
            val next = x.copy(moves = x.moves.toMutableList().also { it[free] = m.id })
            if ((rules.problems(next) - BREAK_FULL - BREAK_PROTECT - BREAK_ATTACKS - BREAK_STAB).isEmpty()) x = next
        }
        val ability = u.abilities.map { it.first.id }.firstOrNull { it in abilityIds(species) && rules.abilityAllowed(it) } ?: now.ability
        val ids = x.moves.filterNotNull()
        val spread = u.spreads.firstOrNull { (n, sp) -> rules.speedOk(n, sp, ids) && rules.natureFits(n, movesOf(x).filter(rules::isAttack)) }
        val item = megaStone ?: u.items.map { it.first.id }.firstOrNull { it !in held && it !in b.megaStones }
        return x.copy(ability = ability, item = item, nature = spread?.first ?: x.nature, sp = spread?.second ?: x.sp)
    }

    /** [x] made to follow the rules where it can: bad moves out, Protect in, empty places filled, nature and item fixed. */
    fun repair(start: TeamSlot): TeamSlot {
        var x = start.copy(moves = start.moves.mapIndexed { i, id -> if (i in now.keep) id else id?.takeIf { it in species.learnset && it in data.movesById } })
        x = x.copy(moves = x.moves.mapIndexed { i, id -> if (id != null && x.moves.indexOf(id) != i && i !in now.keep) null else id })
        // A mixed set keeps its larger kind of attack.
        val out = rules.mixedOut(movesOf(x).filter(rules::isAttack)).mapTo(HashSet()) { it.id }
        x = x.copy(moves = x.moves.mapIndexed { i, id -> if (id in out && i !in now.keep) null else id })
        // Drop the lowest-valued move whose removal clears a rule, until none does.
        while (true) {
            val problems = rules.problems(x)
            val drop = x.moves.indices.filter { it !in now.keep && x.moves[it] != null }
                .filter { p -> (rules.problems(x.copy(moves = x.moves.toMutableList().also { it[p] = null })) - BREAK_FULL).size < (problems - BREAK_FULL).size }
                .minByOrNull { p -> valueOf(x, data.movesById.getValue(x.moves[p]!!)) } ?: break
            x = x.copy(moves = x.moves.toMutableList().also { it[drop] = null })
        }
        if (BREAK_PROTECT in rules.problems(x)) {
            val protect = pool.firstOrNull { it.id in PROTECT_MOVES }
            if (protect != null) {
                val place = x.moves.indexOf(null).takeIf { it >= 0 } ?: x.moves.indices.filter { it !in now.keep }
                    .filterNot { p -> data.movesById[x.moves[p]]?.let { MoveKinds.isRoleMove(it, b.doubles) } == true }
                    .minByOrNull { p -> valueOf(x, data.movesById.getValue(x.moves[p]!!)) }
                if (place != null) x = x.copy(moves = x.moves.toMutableList().also { it[place] = protect.id })
            }
        }
        while (true) {
            val free = x.moves.indexOf(null).takeIf { it >= 0 } ?: break
            val problems = rules.problems(x) - BREAK_FULL
            val pick = pool.firstOrNull { m ->
                m.id !in x.moves && (rules.problems(x.copy(moves = x.moves.toMutableList().also { it[free] = m.id })) - BREAK_FULL - problems).isEmpty()
            } ?: break
            x = x.copy(moves = x.moves.toMutableList().also { it[free] = pick.id })
        }
        if (x.ability == null || x.ability !in abilityIds(species) || !rules.abilityAllowed(x.ability)) {
            x = x.copy(ability = abilityIds(species).firstOrNull(rules::abilityAllowed) ?: x.ability)
        }
        val ids = x.moves.filterNotNull()
        val attacks = movesOf(x).filter(rules::isAttack)
        if (!rules.speedOk(x.nature, x.sp, ids) || !rules.natureFits(x.nature, attacks) || x.nature == Nature.HARDY && x.sp == Stats.ZERO) {
            x = natureOptions(x).firstOrNull() ?: x
        }
        if (megaStone == null && (x.item == null || x.item in held || x.item in b.megaStones || BREAK_ITEM in rules.problems(x))) {
            x = x.copy(item = itemOptions(x).firstOrNull())
        }
        return sound(x)
    }

    /** Free items for [x], best first by the item advice: never one a teammate holds, never a Mega Stone, never one the set breaks. */
    fun itemOptions(x: TeamSlot): List<String> = b.itemsFor(on(x), index, 4).suggested.map { it.itemId }
        .filter { it !in held && it !in b.megaStones && BREAK_ITEM !in rules.problems(x.copy(item = it)) }.let { b.usualFirst(x, it, held) }

    /** Natures and Stat Points to try for [x]'s moves: the advice's own for exactly these moves, then the speed plan's ([planSets]). */
    fun natureOptions(x: TeamSlot): List<TeamSlot> {
        val advice = b.builds.completeBuild(x, movesOf(x), needs).slot
        val attacks = movesOf(x).filter(rules::isAttack)
        val ids = x.moves.filterNotNull()
        return (listOf(x.copy(nature = advice.nature, sp = advice.sp)) + planSets(b, rules, form, x)).distinct()
            .filter { rules.speedOk(it.nature, it.sp, ids) && rules.natureFits(it.nature, attacks) }
    }

    /** Each move's team-aware value, by ability and move (and whether the set sets Trick Room, which the value reads). */
    private val values = HashMap<Triple<String?, String, Boolean>, Double>()
    fun moveValue(x: TeamSlot, m: Move) = values.getOrPut(Triple(x.ability, m.id, "trickroom" in x.moves)) { valueOf(x, m) }

    /** The set's moves by their team-aware value ([MOVE_VALUE_WEIGHT] per 100): breaks team score ties toward STAB, boosts and usage. */
    fun quality(x: TeamSlot) = movesOf(x).sumOf { moveValue(x, it) } * MOVE_VALUE_WEIGHT / 100.0

    /** The team score with [x] before its duels are worked out (the threats part reads none of its answers): a cheap first cut. */
    fun cheap(x: TeamSlot) = memberFacts(data, x)?.let { b.scorer.rank(others + it) } ?: 0.0

    var cur: TeamSlot = now
    /** The most-used set made to follow the rules ([popular], [repair]): what a new slot's reasons are compared with. */
    var mostUsed: TeamSlot? = null
    /** Every set the climb estimated, with its aim: the best few are scored in full at the end. */
    val weighed = LinkedHashMap<TeamSlot, Double>()
    var curTeam: Double = 0.0
    var curAim: Double = 0.0

    /**
     * Keeps the best of [options] by estimated team score plus [quality] when that rises by more than [FIT_MIN_GAIN] and the estimate
     * itself never drops; a clean set may only become another clean set.
     */
    fun tryBest(options: List<TeamSlot>): Boolean {
        val allowed = rules.problems(cur)
        var top: TeamSlot? = null
        var topTeam = curTeam
        var topAim = curAim + FIT_MIN_GAIN
        val open = options.map(hold).distinct().filter { o -> o != cur && allowed.containsAll(rules.problems(o)) && noNewProblem(data, cur, o) }
        // The estimates don't depend on each other; the best is then picked in the options' own order.
        val values = open.readTogether(::tick, CORES) { quick(it) }
        for ((n, o) in open.withIndex()) {
            val v = values[n]
            if (v < curTeam - 1e-9) continue
            val aim = v + quality(o)
            weighed[o] = aim
            if (aim > topAim) { top = o; topTeam = v; topAim = aim }
        }
        top ?: return false
        cur = top
        curTeam = topTeam
        curAim = topAim
        return true
    }

    /**
     * [x] with each change from the user's set that does nothing in battle put back (owner 2026-12-26 "meaningful-change floor"): a
     * nature and Stat Points that cross no benchmark ([benchmarks]); a move players rarely run that adds under [RARE_MOVE_MIN] (Sunny Day
     * on a Mega Meganium), or any move, item or ability that adds under [FIELD_MIN]. A change back that breaks a rule stays changed.
     */
    /**
     * The places of [x] holding a move the user's set lacks, each paired with the user's move it replaced (coordinator 2026-12-27): a
     * dropped move pairs with an added one, the same place first, so a move Fit only moved to another place is never a change.
     */
    fun swapped(x: TeamSlot): List<Pair<Int, String>> {
        val dropped = now.moves.filterNotNull().filter { it !in x.moves }.toMutableList()
        val added = x.moves.indices.filter { x.moves[it] != null && x.moves[it] !in now.moves }
        val out = ArrayList<Pair<Int, String>>()
        for (p in added) now.moves.getOrNull(p)?.takeIf { it in dropped }?.let { out += p to it; dropped -= it }
        out += added.filter { p -> out.none { it.first == p } }.zip(dropped)
        return out
    }

    fun putBack(x: TeamSlot, p: Int, old: String) = x.copy(moves = x.moves.toMutableList().also { it[p] = old })

    fun trimNoise(start: TeamSlot): TeamSlot {
        var x = start
        fun ok(y: TeamSlot) = rules.problems(x).containsAll(rules.problems(y))
        if (now.sp.total > 0 && (x.nature != now.nature || x.sp != now.sp)) {
            // Nature and Stat Points are tried back one at a time too: a Modest that reaches a 2HKO does not carry 32 Speed with it.
            val tr = rules.trickRoomMember || team.any { "trickroom" in it.moves }
            val back = x.copy(nature = now.nature, sp = now.sp)
            fun crosses(from: TeamSlot, to: TeamSlot) = benchmarks(b, from, to, tr).isNotEmpty()
            val full = x
            x = listOf(back, full.copy(sp = now.sp), full.copy(nature = now.nature))
                .firstOrNull { ok(it) && (it == back || crosses(back, it)) && !crosses(it, full) } ?: full
        }
        for ((p, old) in swapped(x)) {
            val id = x.moves[p] ?: continue
            val back = putBack(x, p, old)
            if (!ok(back)) continue
            val loss = value(x) - value(back)
            val common = (usage?.moves?.firstOrNull { it.first.id == id }?.second ?: 0.0) >= COMMON_MOVE_SHARE
            if (loss < FIELD_MIN || !common && loss < RARE_MOVE_MIN) x = back
        }
        if (megaStone == null && x.item != now.item && now.item != null && now.item !in held) {
            val back = x.copy(item = now.item)
            if (ok(back) && value(x) - value(back) < FIELD_MIN) x = back
        }
        if (x.ability != now.ability && now.ability != null) {
            val back = x.copy(ability = now.ability)
            if (ok(back) && value(x) - value(back) < FIELD_MIN) x = back
        }
        return keepJobs(realMatchups(x))
    }

    /**
     * [x] with each change left from the user's set put back unless it wins a real duel against a top threat ([matchupFacts]) or, for
     * a nature and Stat Points, crosses a benchmark (owner 2026-12-26: "reasons only from real matchups"). A change a rule needs stays.
     */
    fun realMatchups(start: TeamSlot): TeamSlot {
        var x = start
        fun ok(y: TeamSlot) = rules.problems(x).containsAll(rules.problems(y))
        val tr = rules.trickRoomMember || team.any { "trickroom" in it.moves }
        // A change pays when it wins a real duel and loses none to a more used threat than it wins.
        fun pays(back: TeamSlot) = matchupFacts(b, on(back), on(x), index).let { it.hasFact && !it.outweighed }
        fun outweighed(back: TeamSlot) = matchupFacts(b, on(back), on(x), index).outweighed
        for ((p, old) in swapped(x)) {
            val back = putBack(x, p, old)
            if (ok(back) && !pays(back)) x = back
        }
        if (megaStone == null && x.item != now.item && now.item != null && now.item !in held) {
            val back = x.copy(item = now.item)
            if (ok(back) && !pays(back)) x = back
        }
        if (x.ability != now.ability && now.ability != null) {
            val back = x.copy(ability = now.ability)
            if (ok(back) && !pays(back)) x = back
        }
        if (now.sp.total > 0 && (x.nature != now.nature || x.sp != now.sp)) {
            fun drop(y: TeamSlot) = ok(y) && (outweighed(y) || !pays(y) && benchmarks(b, y, x, tr).isEmpty())
            // Only the Speed part first, when that alone carries it (coordinator 2026-12-27: Primarina's Defense went to Sp. Atk under
            // a "Minimum Speed" reason and Sneasler then OHKOd it): the user's spread stays, its Speed points go to HP, then defences.
            if (x.sp.spe < now.sp.spe && x.sp != now.sp) {
                val speedOnly = x.copy(sp = speedPointsToBulk(now.sp, x.sp.spe, b.data.rules.maxSpPerStat))
                if (speedOnly != x && drop(speedOnly)) x = speedOnly
            }
            val back = x.copy(nature = now.nature, sp = now.sp)
            if (back != x && drop(back)) x = back
        }
        return x
    }

    /**
     * [x] with the changes that work against the member's job put back (2026-12-26): a support Pokémon gets no attack investment, a
     * member of a Trick Room team gets no Speed, screens keep their Light Clay. A change a rule needs stays. Then the moves
     * (coordinator 2026-12-27), always: a key move ([keyMoveGroup]: Protect, Fake Out, Trick Room, Tailwind, screens, Follow Me, Wide
     * Guard, Parting Shot) leaves only for one that does the same job; a support member keeps its status moves; and no new attack uses a
     * stat the set does not raise (Sucker Punch on a 0-Attack Sassy Grimmsnarl).
     */
    fun keepJobs(start: TeamSlot): TeamSlot {
        var x = start
        fun ok(y: TeamSlot) = rules.problems(x).containsAll(rules.problems(y))
        val was = b.member(now) ?: return x
        val attacker = Job.ATTACKER in jobsOf(was)
        val trickRoom = team.any { "trickroom" in it.moves } && team.none { "tailwind" in it.moves }
        if (now.sp.total > 0 && (x.nature != now.nature || x.sp != now.sp)) {
            val moreAttack = x.sp.atk > now.sp.atk || x.sp.spa > now.sp.spa || (x.nature.plus == Stat.ATK || x.nature.plus == Stat.SPA) && x.nature.plus != now.nature.plus
            val moreSpeed = x.sp.spe > now.sp.spe || x.nature.plus == Stat.SPE && now.nature.plus != Stat.SPE
            val back = x.copy(nature = now.nature, sp = now.sp)
            // When the speed rule wants a slower nature, a support takes a bulky one (Relaxed, Sassy) with its own points, no Speed.
            val bulky = listOf(Nature.SASSY, Nature.RELAXED).map { x.copy(nature = it, sp = now.sp.copy(spe = 0)) }
            if (!attacker && moreAttack || trickRoom && moreSpeed) (listOf(back) + bulky).firstOrNull(::ok)?.let { x = it }
        }
        val singsPlan = perishPlan(b.membersOf(team)) != null
        for ((p, old) in swapped(x)) {
            val new = x.moves[p]?.let(b.data.movesById::get) ?: continue
            val group = keyMoveGroup(old)
            val support = !attacker && b.data.movesById[old]?.category == "Status" && new.category != "Status"
            val song = (old == PERISH_SONG || old in TRAP_MOVES) && singsPlan
            if (group != null && new.id !in group || song || support || unraised(new, x)) x = putBack(x, p, old)
            // A staple goes only when the set the rest of the change makes can't hold it.
            else if (now.moves.indexOf(old).let { it >= 0 && stapleMove(b, b.membersOf(team), now, was, it) }) putBack(x, p, old).takeIf(::ok)?.let { x = it }
        }
        // Attacks (coordinator 2026-12-27, round 4): never a less accurate move of the same type (the coverage is the same; Gunk Shot
        // for Dire Claw), nor a lock move where the set has, or on a set without a Choice item could learn, another attack of its type
        // (Outrage next to Dragon Claw). No second attack of a type the set already has for its only one of another type, no Mega
        // Launcher pulse for an unboosted move, and on a Choice set no less accurate move, unless the change wins [BIG_GAIN_DUELS]
        // named duels and loses none.
        fun big(back: TeamSlot) = matchupFacts(b, on(back), on(x), index).let { f -> f.gainLines.size >= BIG_GAIN_DUELS && f.costLines.isEmpty() }
        val choice = x.item in CHOICE_ITEMS
        for ((p, old) in swapped(x)) {
            val new = x.moves[p]?.let(b.data.movesById::get)?.takeIf(rules::isAttack) ?: continue
            val was = b.data.movesById[old] ?: continue
            val back = putBack(x, p, old)
            val rest = x.moves.filterIndexed { k, id -> k != p && id != null }.mapNotNull { b.data.movesById[it] }.filter(rules::isAttack)
            if (new.id in LOCK_MOVES) {
                val learns = !choice && species.learnset.any { id -> id != new.id && id !in LOCK_MOVES && b.data.movesById[id]?.let { it.type == new.type && rules.isAttack(it) } == true }
                if (rest.any { it.type == new.type } || learns || !matchupFacts(b, on(back), on(x), index).hasFact) { x = back; continue }
            }
            if (!rules.isAttack(was)) continue
            val missier = hitChance(new, x.ability) < hitChance(was, x.ability)
            if (missier && new.type == was.type) { x = back; continue }
            val redundant = new.type != was.type && rest.any { it.type == new.type } && rest.none { it.type == was.type }
            val pulseDrop = x.ability == "megalauncher" && was.has("pulse") && !new.has("pulse")
            if ((redundant || pulseDrop || missier && choice) && !big(back)) x = back
        }
        if (now.item == "lightclay" && x.item != now.item && x.moves.any { it in SCREEN_MOVES }) {
            val back = x.copy(item = now.item)
            if (ok(back)) x = back
        }
        return asPlayed(x)
    }

    /**
     * [start] as a player would run it (0.78.0): a move hardly anyone runs gives way to the user's own, a staple the user had comes back in the
     * place of one that is none, and the user's item returns when the new one is odd or the set needs the old one.
     */
    fun asPlayed(start: TeamSlot): TeamSlot {
        if (now.moves.all { it == null }) return start
        var x = start
        fun ok(y: TeamSlot) = rules.problems(x).containsAll(rules.problems(y))
        val before = b.membersOf(team)
        val me = b.member(now) ?: return x
        fun staple(id: String?) = id != null && now.moves.indexOf(id).let { it >= 0 && stapleMove(b, before, now, me, it) }
        for ((p, old) in swapped(x)) {
            if (!oddMove(b, on(x), index, x.moves[p]!!)) continue
            x = (listOf(old) + usage?.moves.orEmpty().map { it.first.id }.filter { it !in x.moves && it in species.learnset && !oddMove(b, team, index, it) }).map { putBack(x, p, it) }.firstOrNull(::ok) ?: putBack(x, p, old)
        }
        for (id in now.moves.filterNotNull().filter { it !in x.moves && staple(it) }) {
            val free = x.moves.indices.filter { it !in now.keep && !staple(x.moves[it]) }.sortedBy { p -> x.moves[p]?.let(data.movesById::get)?.let { moveValue(x, it) } ?: 0.0 }
            x = (free.firstOrNull { ok(putBack(x, it, id)) } ?: continue).let { putBack(x, it, id) }
        }
        if (x.item != now.item && now.item != null && now.item !in held && megaStone == null && (oddItem(b, on(x), index, now.item) || itemSupportsSet(now) && itemSupportsSet(x.copy(item = now.item)))) {
            x = x.copy(item = now.item).takeIf(::ok) ?: x
        }
        return x
    }

    /** The sets to score in full for move place [p]: the best few by the cheap cut and the best few by move value. */
    fun shortlist(p: Int): List<TeamSlot> {
        val allowed = rules.problems(cur)
        val options = pool.filter { it.id !in cur.moves }.map { m -> cur.copy(moves = cur.moves.toMutableList().also { it[p] = m.id }) }
            .filter { allowed.containsAll(rules.problems(it)) }
        tick()
        val byCheap = options.map { it to cheap(it) + quality(it) }.sortedByDescending { it.second }.take(FIT_SHORTLIST).map { it.first }
        val byValue = options.sortedByDescending(::quality).take(FIT_SHORTLIST)
        return (byCheap + byValue).distinct()
    }

    fun run(): FitResult {
        val before = b.score(team).total
        startClock()
        var timedOut = false
        try {
            mostUsed = popular()?.let(::repair)
            val starts = listOfNotNull(mostUsed) + listOfNotNull(proposal(b.builds), proposal(b.fixedBuilds)).map(::repair) +
                listOfNotNull(now.takeIf { rules.problems(it).isEmpty() }) + metaSets
            // The cleanest start wins, then the highest aim; a tie keeps the earlier (what players run first). The first of the cleanest
            // is scored whatever the clock says, so a slow phone never leaves an empty slot empty.
            val scored = ArrayList<Triple<TeamSlot, Int, Pair<Double, Double>>>()
            for (x in starts.distinct().sortedBy { rules.problems(it).size }) {
                checkCancel()
                if (scored.isNotEmpty() && System.nanoTime() > deadline) break
                val v = quick(x)
                scored += Triple(x, rules.problems(x).size, v to v + quality(x))
            }
            scored.forEach { (x, _, v) -> weighed[x] = v.second }
            val first = scored.minWith(compareBy<Triple<TeamSlot, Int, Pair<Double, Double>>>({ it.second }, { -it.third.second }))
            cur = first.first
            curTeam = first.third.first
            curAim = first.third.second
            for (round in 0 until FIT_ROUNDS) {
                var moved = false
                for (p in 0 until MOVES_PER_SLOT) {
                    if (p in now.keep) continue
                    moved = tryBest(shortlist(p)) || moved
                }
                if (!form.isMega) moved = tryBest(abilityIds(species).filter(rules::abilityAllowed).map { cur.copy(ability = it) }) || moved
                moved = tryBest(natureOptions(cur)) || moved
                if (megaStone == null) moved = tryBest(itemOptions(cur).map { cur.copy(item = it) }) || moved
                if (!moved) break
            }
        } catch (_: FitTimeUp) {
            timedOut = true
        }
        // The climb's best sets in full, as long as the clock allows: the battles may order them differently.
        val allowed = rules.problems(cur)
        var top = value(cur) + quality(cur)
        for ((x, _) in weighed.entries.filter { it.key != cur && allowed.containsAll(rules.problems(it.key)) }.sortedByDescending { it.value }.take(FINALISTS - 1)) {
            checkCancel()
            if (System.nanoTime() > end) break
            val v = value(x) + quality(x)
            if (v > top + FIT_MIN_GAIN) { top = v; cur = x }
        }
        if (cur != now && rules.problems(now).isEmpty() && rules.problems(cur).isNotEmpty()) cur = now
        if (now.moves.any { it != null } && cur != now) cur = trimNoise(cur)
        // One judge (polish47 P1): never end on a set that scores the team lower than Optimize vs meta's for the same member and Top N.
        val curValue = value(cur)
        // The Optimize sets pass Fit's own move rules first ([keepJobs]: key moves, no less accurate attack of the same type…).
        val floor = if (now.moves.any { it != null }) metaSets.map(::keepJobs).distinct() else metaSets
        floor.map { it to value(it) }.maxByOrNull { it.second }?.let { (s, v) -> if (v > curValue + 1e-9) cur = s }
        cur = hold(asPlayed(sound(cur)))
        val after = b.score(on(cur))
        // A slot the user built is compared with itself; a new one (no moves yet) with the most-used set, so only what differs is named.
        val base = if (now.moves.all { it == null }) mostUsed else null
        val was = base ?: now
        val reasons = fitReasons(b, b.score(on(was)), after) + listOfNotNull(
            "slow for Trick Room".takeIf { rules.trickRoomMember && cur.nature.minus == Stat.SPE && was.nature.minus != Stat.SPE },
        )
        return FitResult(cur, before, after.total, reasons.distinct().take(2), timedOut, vsMostUsed = base != null)
    }
}

/** The main attack stat for [x]'s attacks: the one most of them use, else the side, else the higher base stat. */
internal fun mainStat(b: DefaultTeamBrain, rules: FitRules, form: Species, x: TeamSlot): Stat {
    val attacks = x.moves.mapNotNull { it?.let(b.data.movesById::get) }.filter(rules::isAttack)
    val phys = attacks.count(::usesAttack)
    val spec = attacks.count { it.category == "Special" }
    return when {
        phys != spec -> if (phys > spec) Stat.ATK else Stat.SPA
        rules.side == AttackSide.PHYSICAL -> Stat.ATK
        rules.side == AttackSide.SPECIAL -> Stat.SPA
        else -> if (form.baseStats.atk >= form.baseStats.spa) Stat.ATK else Stat.SPA
    }
}

/**
 * [x] with the speed plan's nature and Stat Points: under Trick Room Brave, Quiet, or Relaxed / Sassy for a support, with 0 Speed
 * (HP, the main attack, then the defences); otherwise full Speed and the main attack with +Speed, and the same spread with the plain
 * nature (Adamant / Modest). Moves, ability and item stay. Not filtered by the rules: callers check [FitRules.speedOk].
 */
internal fun planSets(b: DefaultTeamBrain, rules: FitRules, form: Species, x: TeamSlot): List<TeamSlot> {
    val per = b.data.rules.maxSpPerStat
    val total = b.data.rules.maxSpTotal
    val main = mainStat(b, rules, form, x)
    val attacks = x.moves.mapNotNull { it?.let(b.data.movesById::get) }.filter(rules::isAttack)
    val out = ArrayList<TeamSlot>()
    if (rules.plan == SpeedPlan.TRICK_ROOM || rules.plan == SpeedPlan.DUAL) {
        val bulky = attacks.size <= 1
        val n = when {
            bulky -> if (form.baseStats.def <= form.baseStats.spd) Nature.RELAXED else Nature.SASSY
            main == Stat.ATK -> Nature.BRAVE
            else -> Nature.QUIET
        }
        var sp = Stats.ZERO
        for (st in if (bulky) listOf(Stat.HP, Stat.DEF, Stat.SPD) else listOf(Stat.HP, main, Stat.DEF, Stat.SPD)) sp = withSp(sp, st, per, per, total)
        out += x.copy(nature = n, sp = legalSp(b.data, sp))
    }
    if (rules.plan != SpeedPlan.TRICK_ROOM) {
        var sp = withSp(Stats.ZERO, Stat.SPE, per, per, total)
        sp = withSp(sp, main, per, per, total)
        sp = withSp(sp, Stat.HP, per, per, total)
        out += x.copy(nature = if (main == Stat.ATK) Nature.JOLLY else Nature.TIMID, sp = legalSp(b.data, sp))
        out += x.copy(nature = if (main == Stat.ATK) Nature.ADAMANT else Nature.MODEST, sp = legalSp(b.data, sp))
    }
    return out
}

/** What the new set adds, as short phrases, biggest first: "covers Fairy", "brings Fake Out", "answers Kingambit". */
internal fun fitReasons(b: DefaultTeamBrain, before: TeamScore, after: TeamScore): List<String> =
    diffReasons(before, after, 8).filter { it.points > 0 }.mapNotNull { fitPhrase(b, it) }.distinct()

/** One gained reason in a few plain words, or null when it has no short form. */
internal fun fitPhrase(b: DefaultTeamBrain, r: Reason): String? {
    val parts = r.key.split(':')
    return when (parts[0]) {
        "gap", "resisted" -> parts.getOrNull(1)?.takeIf { it != "all" && it != "none" }?.let { "covers $it" }
        "fakeout" -> "brings Fake Out"
        "intimidate" -> "brings Intimidate"
        "redirect" -> "brings redirection"
        "speed" -> "adds speed control"
        "protect" -> "adds Protect"
        "spread" -> "adds a spread move"
        "threat" -> parts.getOrNull(1)?.let { id -> b.threats.firstOrNull { it.id == id }?.let { "answers ${it.name}" } }
        "weak" -> parts.getOrNull(1)?.let { "fewer $it weak spots" }
        "field" -> "fits the weather"
        "power" -> "spends its Stat Points"
        "teams" -> "better into the top teams"
        "disrupt" -> "adds disruption"
        "support" -> "covers the speed setter"
        "win" -> "adds a win condition"
        else -> null
    }
}


/** Named duel wins (and no loss) that let Fit make a redundant, unboosted or less accurate attack change: Gunk Shot for Dire Claw needs them. */
private const val BIG_GAIN_DUELS = 3

/** Moves that lock the user in for 2-3 turns and confuse it after (a real cost in doubles: it can't pick its target). */
val LOCK_MOVES = setOf("outrage", "petaldance", "thrash", "ragingfury")

/** [sp] with Speed at [spe] and the freed points in HP, then the defence the spread already favours (Defense on a tie), each up to [per]. */
internal fun speedPointsToBulk(sp: Stats, spe: Int, per: Int): Stats {
    var left = sp.spe - spe
    var hp = sp.hp
    var def = sp.def
    var spd = sp.spd
    val add = minOf(left, per - hp).coerceAtLeast(0); hp += add; left -= add
    val defFirst = def >= spd
    while (left > 0 && (def < per || spd < per)) {
        if (defFirst && def < per || spd >= per) def++ else spd++
        left--
    }
    return sp.copy(hp = hp, def = def, spd = spd, spe = spe)
}

/**
 * True when [move] is an attack that scales with a stat [x] neither raises by nature nor puts Stat Points in (coordinator 2026-12-27):
 * a physical move on a 0-Attack set without a +Attack nature, a special one on a 0-Sp. Atk set. Foul Play, Body Press and Fake Out
 * don't count; nor does a set with no Stat Points yet.
 */
fun unraised(move: Move, x: TeamSlot): Boolean = x.sp.total > 0 && when (move.category) {
    "Physical" -> move.id !in TARGET_ATTACK && move.id !in DEF_AS_ATTACK && move.id != FAKE_OUT && x.sp.atk == 0 && x.nature.plus != Stat.ATK
    "Special" -> x.sp.spa == 0 && x.nature.plus != Stat.SPA
    else -> false
}
