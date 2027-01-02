package app.pokihelp.core.domain.builder

import app.pokihelp.core.domain.brain.setCheck
import app.pokihelp.core.domain.brain.SetFlagKind
import app.pokihelp.core.data.Block
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.CHANGE_MIN
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.FIT_BUDGET_MS
import app.pokihelp.core.domain.brain.FIX_BUDGET_MS
import app.pokihelp.core.domain.brain.FixKind
import app.pokihelp.core.domain.brain.FixSearch
import app.pokihelp.core.domain.brain.GAP_BUDGET_MS
import app.pokihelp.core.domain.brain.Grade
import app.pokihelp.core.domain.brain.oddChange
import app.pokihelp.core.domain.brain.GapCheck
import app.pokihelp.core.domain.brain.IMPROVE_BUDGET_MS
import app.pokihelp.core.domain.brain.ImproveWatch
import app.pokihelp.core.domain.brain.MatchupFix
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.OPTION_MIN
import app.pokihelp.core.domain.brain.OPTION_SLACK
import app.pokihelp.core.domain.brain.Role
import app.pokihelp.core.domain.brain.TeamMatchups
import app.pokihelp.core.domain.brain.anchorTarget
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.battleName
import app.pokihelp.core.domain.brain.benchmarks
import app.pokihelp.core.domain.brain.changesBetween
import app.pokihelp.core.domain.brain.diffReasons
import app.pokihelp.core.domain.brain.fitTeam
import app.pokihelp.core.domain.brain.foeSpecies
import app.pokihelp.core.domain.brain.improveClash
import app.pokihelp.core.domain.brain.improveTeam
import app.pokihelp.core.domain.brain.jobBreak
import app.pokihelp.core.domain.brain.key
import app.pokihelp.core.domain.brain.matchupFacts
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.brain.points
import app.pokihelp.core.domain.brain.setProblems
import app.pokihelp.core.domain.brain.swapSource
import app.pokihelp.core.domain.brain.usualSlot
import app.pokihelp.core.domain.brain.wordList
import app.pokihelp.core.domain.displayName

/** What a search takes on most phones, for the bar alone. */
private const val USUAL_MS = 8000L
private const val USUAL_GAPS_MS = 2500L

/** How much more a foe picked by hand counts in the search of "Beat the meta" than its place in the usage gives it. */
private const val PICKED_WEIGHT = 5.0
/** The normal score may fall this much for foes picked by hand or a matchup's fix, and the answer then says so. */
private const val PICKED_SLACK = 1.0
/** Foes of one problem looked at, and fixes given for them. */
private const val PROBLEM_FOES = 4
private const val PROBLEM_FIXES = 3
/** The time one unbeaten foe may take of "Beat the meta", so a hard one leaves some for the rest. */
private const val CHASE_ONE_MS = 2500L
/** What a listed change must add to the grade (owner 2027-01-02: "+0.0" is no advice). One for a matchup of "Beat the meta" may add less. */
private const val ROW_MIN = 1.0
/** How much more the team's worst matchups count in the search of "Beat the meta", how many of them, and how many with one answer are gone after. */
private const val WORST_WEIGHT = 3.0
private const val WORST_FOES = 5
private const val CHASE_SECOND = 4
/** Members that beat a foe, for it to count as covered. */
private const val COVERED_BY = 2
/** Rows of "More you could do", and lines of "now beats" and "gives up", at most. */
private const val MORE_MAX = 6
private const val LINES_MAX = 4
private const val EPS = 1e-6
/** How [diffReasons] starts a line whose level changed. */
private const val NOW = "Now: "

private const val ALL_LOCKED = "Everything on this team is locked, so there is nothing to change. Unlock a Pokémon or a part of its set to go on."

/** The run's progress and its Cancel: parts of the work follow each other, and the share never goes back. */
private class Meter(private val cancel: () -> Unit, private val onProgress: (BuilderProgress) -> Unit) {
    private var share = 0f
    private var from = 0f
    private var to = 0f
    private var began = 0L
    private var budget = 1L
    private var said: String? = null
    var trying: String? = null
    /** How much of the whole the parts to come may take: less when another search follows them. */
    var most = 1f

    /** The next part: up to [end] of the whole, about [budgetMs] long. */
    fun part(end: Float, budgetMs: Long) { from = maxOf(share, to); to = end * most; began = System.nanoTime(); budget = budgetMs.coerceAtLeast(1); show(from) }
    fun show(at: Float) { if (at > share + 0.01f || trying != said) { share = maxOf(share, at); said = trying; onProgress(BuilderProgress(share, trying)) } }
    val tick: () -> Unit = {
        cancel()
        show(from + (to - from) * ((System.nanoTime() - began) / 1_000_000f / budget).coerceIn(0f, 1f))
    }
    fun done() { trying = null; share = 1f; onProgress(BuilderProgress(1f)) }
}

/** What a task found, on the team without lock marks. [note]: words of its own when it found nothing. */
private class Found(val changes: List<Change>, val more: List<Change> = emptyList(), val choice: BuilderChoice? = null, val note: String? = null, val timedOut: Boolean = false, val gains: List<String> = emptyList(),
    /** The brain that knows the foes this was about, when they are not the app's own top: the counts are read from it. */
    val on: DefaultTeamBrain? = null)



/**
 * BETTER, META, FIX and TUNE. Each uses the brain's own searches ([improveTeam], [GapCheck], [FixSearch], [wholeFit][app.pokihelp.core.domain.brain.wholeFit])
 * with the request's [LockGuard] inside them, so locks and the limit cost no search time and no answer breaks them. Every score is the full
 * team score. [choose]: the three-part choice for a place, FIX's own part. [topSets]: the n most used foes, for a chosen top that is longer
 * than the brain's own.
 */
fun builderImprove(
    brain: DefaultTeamBrain, r: BuilderRequest, cancel: () -> Unit = {}, onProgress: (BuilderProgress) -> Unit = {}, topSets: (Int) -> List<TeamSlot> = { emptyList() },
    choose: (BuilderRequest, Int?, () -> Unit) -> BuilderChoice,
): BuilderResult = ImproveRun(brain, r.copy(slots = sixPlaces(r.slots)), cancel, Meter(cancel, onProgress), topSets, choose).run()

private class ImproveRun(
    brain: DefaultTeamBrain, private val r: BuilderRequest, private val cancel: () -> Unit, private val meter: Meter, private val topSets: (Int) -> List<TeamSlot>,
    private val choose: (BuilderRequest, Int?, () -> Unit) -> BuilderChoice,
) {
    /** The brain with the species left out of this run on its "Don't suggest" list. It gives the same scores. */
    private val b: DefaultTeamBrain = if (r.exclude.isEmpty()) brain
    else DefaultTeamBrain(brain.context.copy(blocks = brain.context.blocks + r.exclude.map { Block(BlockKind.POKEMON, it) }), brain.duels, brain.pairCache)
    private val data = b.data
    private val guard = LockGuard.of(data, if (r.task == BuilderTask.TUNE) r.copy(limit = ChangeLimit.SETS) else r, b.ownedIds)
    /** The team as the engines see it: the marks off, so a lock changes neither a score nor a cache. Locked moves stay marked: the engines know them. */
    private val team = r.slots.map { it.copy(locks = SlotLocks.NONE) }
    private val filled = team.indices.filter { team[it].speciesId != null }
    /** The places where something may change. */
    private val open: Set<Int> = team.indices.filterTo(HashSet()) { !r.slots[it].allLocked && (r.onlySlot == null || r.task != BuilderTask.TUNE || it == r.onlySlot) }

    fun run(): BuilderResult {
        val check = builderCheck(b, r)
        val stop = check.conflicts.firstOrNull()?.text ?: check.style?.text
        val canChange = open.any { team[it].speciesId != null || r.task != BuilderTask.TUNE }
        val found = when {
            stop != null -> Found(emptyList(), note = stop)
            filled.isEmpty() -> Found(emptyList(), note = "Add a Pokémon first.")
            !canChange && r.task != BuilderTask.FIX -> Found(emptyList(), note = if (r.onlySlot != null && filled.any { !r.slots[it].allLocked }) "Everything on ${battleName(data, team[r.onlySlot])} is locked. Unlock a part of its set to tune it." else ALL_LOCKED)
            else -> when (r.task) {
                BuilderTask.META -> meta()
                BuilderTask.FIX -> if (canChange) fix() else Found(emptyList(), choice = guarded(choose(r, null, cancel)), note = ALL_LOCKED)
                BuilderTask.TUNE -> tune()
                else -> better(b)
            }
        }
        return result(found, blocked = stop != null || !canChange)
    }

    // ---- the four tasks

    /** Improve team, then what Check gaps still finds on the result, as one list. [on]: the brain that searches. */
    private fun better(on: DefaultTeamBrain): Found {
        var start = team
        var timedOut = false
        if (r.style != BuilderStyle.ANY && !hasStyle(data, team, r.style) { app.pokihelp.core.domain.brain.memberFacts(data, it) }) {
            meter.part(0.35f, USUAL_MS)
            start = reachStyle(on, team, r.style, guard, IMPROVE_BUDGET_MS, meter.tick) ?: return Found(emptyList(), note = "No ${r.style.label} version of this team was found that keeps what you locked and stays within your limit.", timedOut = timedOut)
        }
        meter.part(0.75f, USUAL_MS)
        val watch = ImproveWatch()
        val done = team.indices.filterTo(HashSet()) { it !in open }
        val found = improveTeam(on, start, done, null, IMPROVE_BUDGET_MS, watch, guard) { meter.trying = watch.trying?.let { "Trying ${it.name}" }; meter.tick() }
        meter.trying = null
        timedOut = timedOut || found.timedOut
        val styled = start !== team
        var changes = if (!styled) found.changes else applyChanges(start, found.changes).let { e -> if (hasStyle(data, e, r.style) { app.pokihelp.core.domain.brain.memberFacts(data, it) }) e else start }
            .let { e -> explained(on, team, e, changesBetween(data, team, e), found.changes) }
        val more = found.options.filterTo(ArrayList()) { played(on, applyChanges(team, changes), it) }
        meter.part(0.9f, USUAL_GAPS_MS)
        val end = applyChanges(team, changes)
        // Without a full team the empty places come first; the choices of the next steps fill them.
        val gaps = if (end.count { it.speciesId != null } < app.pokihelp.core.domain.brain.GAPS_MIN_MEMBERS) null else GapCheck.fresh(on, end, null, guard).swaps(GAP_BUDGET_MS, checkCancel = meter.tick)
        gaps?.gaps.orEmpty().forEach { g ->
            // One answer per member and gap, and only one that does something in battle: a point that crosses nothing is noise.
            g.fixes.sortedByDescending { it.gain }.distinctBy { it.change.slot }.forEach { f ->
                val now = applyChanges(team, changes)
                val next = applyChanges(end, listOf(f.change))
                val facts = matchupFacts(on, end, next, f.change.slot)
                if (!facts.hasFact && f.gain < OPTION_MIN || !played(on, end, f.change)) return@forEach
                // Improve team keeps every job; a swap that gives one up is offered here with that said.
                val job = if (f.kind == FixKind.SWAP) jobBreak(end, f.change.slot, next[f.change.slot], on::member) else null
                val why = f.why.replaceFirstChar { it.uppercase() }
                val row = f.change.copy(reason = facts.reason(listOfNotNull("${g.title}. $why".trim(), job?.let { "Gives up a job: $it" })), gain = f.gain)
                val later = applyChanges(now, listOf(row))
                // A set change that clears Improve's own floor belongs to the list; anything else is offered beside it.
                val taken = f.kind != FixKind.SWAP && facts.hasFact && !facts.outweighed && changes.none { it.slot == row.slot } && fits(now, later) && on.score(later).total - on.score(now).total >= CHANGE_MIN
                if (taken) changes = changes + row else more += row
            }
        }
        if (!styled && r.task != BuilderTask.META) changes = worthwhile(on, changes)
        else if (changes.size > found.changes.size && !styled) changes = regained(on, changes)
        val used = changes.mapTo(HashSet()) { it.key }
        val last = applyChanges(team, changes)
        val left = more.filter { it.key !in used && it.gain >= ROW_MIN && oddChange(on, last, applyChanges(last, listOf(it)), it.slot) == null }.distinctBy { it.key }.sortedByDescending { it.gain }.take(MORE_MAX)
        return Found(changes, left, timedOut = timedOut, note = found.verdict)
    }

    /**
     * [better] against the chosen top Pokémon and the ones picked by hand, which weigh more in the search but not in the score shown; then
     * [chase] goes after each one that nobody on the team beats yet.
     */
    private fun meta(): Found {
        val picked = r.foes.mapTo(LinkedHashSet()) { foeSpecies(data, it) }
        val on = brainFor(picked, r.top ?: b.context.topN)
        val first = TeamMatchups(on, team).all
        // The search leans on the matchups this team does worst in; the counts are read without that.
        val worst = first.filter { it.beatenBy.size < COVERED_BY || it.losesTo.size > it.beatenBy.size }.sortedWith(compareBy({ it.beatenBy.size - it.losesTo.size }, { it.rank })).take(WORST_FOES).map { it.foe.id }
        meter.most = 0.6f
        val found = better(if (worst.isEmpty()) on else DefaultTeamBrain(on.context.copy(learned = worst.associateWith { WORST_WEIGHT } + on.context.learned), on.duels, on.pairCache))
        meter.most = 1f
        val now = b.score(team).total
        val had = first.count { it.beatenBy.isNotEmpty() }
        val covered = covered(first)
        // What helps against the chosen foes may cost a little elsewhere, never more than the slack; and a better grade that beats fewer of
        // them is no answer here.
        var changes = found.changes.filterNot { onlyAttacks(team, it) }
        while (changes.isNotEmpty()) {
            val next = applyChanges(team, changes)
            val foes = TeamMatchups(on, next).all
            if (b.score(next).total >= now - PICKED_SLACK && foes.count { it.beatenBy.isNotEmpty() } >= had && covered(foes) >= covered) break
            changes = changes.minus(
                changes.filter { fits(team, applyChanges(team, changes - it)) }.maxWithOrNull(compareBy({ minOf(count(on, applyChanges(team, changes - it)), had) }, { minOf(covered(TeamMatchups(on, applyChanges(team, changes - it)).all), covered) }, { b.score(applyChanges(team, changes - it)).total })) ?: changes.last(),
            )
        }
        if (picked.isNotEmpty() && beats(on, applyChanges(team, changes), picked) < beats(on, team, picked) && b.score(applyChanges(team, changes)).total <= now) changes = emptyList()
        val (chased, late) = chase(on, changes, picked, now - PICKED_SLACK)
        // Each row left adds to the grade or covers a foe.
        var all = chased
        while (true) {
            val cover = covered(TeamMatchups(on, applyChanges(team, all)).all)
            val idle = regained(b, all).withIndex().filter { (n, c) -> c.gain < ROW_MIN && applyChanges(team, all - all[n]).let { fits(team, it) && covered(TeamMatchups(on, it).all) >= cover } }.minByOrNull { it.value.gain } ?: break
            all = all.filterIndexed { n, _ -> n != idle.index }
        }
        val end = applyChanges(team, all)
        return Found(regained(b, all), stillFor(found, all).filterNot { onlyAttacks(end, it) }, timedOut = found.timedOut || late, on = on)
    }

    /**
     * [changes] and, one by one, a change for each foe of [on] that nobody beats after them, then for the worst ones only one member beats:
     * [picked] ones first, then the most used. One is taken only when the team then covers more of them, beats no fewer, and its normal score
     * stays above [floor]. True: the time ran out.
     */
    private fun chase(on: DefaultTeamBrain, changes: List<Change>, picked: Set<String>, floor: Double): Pair<List<Change>, Boolean> {
        meter.part(0.97f, FIX_BUDGET_MS)
        val stop = System.nanoTime() + FIX_BUDGET_MS * 1_000_000
        val anchor = r.main ?: mainSlotOf(data, team, null)?.let { team[it].speciesId }
        val tried = HashSet<Int>()
        var got = changes
        var late = false
        var second = 0
        while (true) {
            val now = applyChanges(team, got)
            val all = TeamMatchups(on, now).all
            val m = all.filter { it.beatenBy.isEmpty() && it.rank !in tried }.minWithOrNull(compareBy({ it.foe.id !in picked }, { it.rank }))
                ?: all.filter { it.beatenBy.size < COVERED_BY && it.rank !in tried }.takeIf { second++ < CHASE_SECOND }?.minWithOrNull(compareBy({ it.foe.id !in picked }, { -it.losesTo.size }, { it.rank })) ?: break
            tried += m.rank
            val left = (stop - System.nanoTime()) / 1_000_000
            if (left <= 0) { late = true; break }
            meter.trying = "Looking for an answer to ${m.foe.name}"
            val done = team.indices.filterTo(HashSet()) { i -> i !in open || got.any { it.slot == i } }
            val f = FixSearch(on, now, anchor, judge = b, slack = PICKED_SLACK, guard = guard).fix(m, meter.tick, done, minOf(left, CHASE_ONE_MS)) { late = true } ?: continue
            val next = applyChanges(now, listOf(f.change))
            if (!fits(now, next) || !played(b, now, f.change) || onlyAttacks(now, f.change) || b.score(next).total < floor) continue
            val after = TeamMatchups(on, next).all
            if (after.count { it.beatenBy.isNotEmpty() } < all.count { it.beatenBy.isNotEmpty() } || covered(after) <= covered(all)) continue
            got = got + f.change.copy(reason = fixReason(f))
        }
        meter.trying = null
        return got to late
    }

    /** How well [foes] are covered: one for each that somebody beats, and one more when a second member does. */
    private fun covered(foes: List<app.pokihelp.core.domain.brain.FoeMatchup>): Int = foes.sumOf { minOf(it.beatenBy.size, COVERED_BY) }

    /** [rows] without the ones that add less than [ROW_MIN] to the score of [on], smallest first, as long as the rest holds without it. */
    private fun worthwhile(on: DefaultTeamBrain, rows: List<Change>): List<Change> {
        var kept = regained(on, rows)
        while (true) {
            val idle = kept.withIndex().filter { (n, c) -> c.gain < ROW_MIN && !mends(c) && fits(team, applyChanges(team, kept.filterIndexed { k, _ -> k != n })) }.minByOrNull { it.value.gain } ?: break
            kept = regained(on, kept.filterIndexed { n, _ -> n != idle.index })
        }
        return kept
    }

    /** [c] makes a set sensible that was not: it stays, whatever it adds. */
    private fun mends(c: Change) = setProblems(data, team[c.slot]).isNotEmpty() && setProblems(data, applyChanges(team, listOf(c))[c.slot]).isEmpty()

    /** What the fix does, then what it costs as "Loses: …" lines. */
    private fun fixReason(f: MatchupFix): String =
        listOfNotNull(f.fixes, f.costs?.let { c -> c.lines().joinToString("\n") { if (it.startsWith("Loses:")) it else "Loses: ${it.removePrefix("You lose ")}" } }).joinToString("\n")

    /** [c] leaves a set with nothing but attacks: no Protect, no support, no Fake Out. Fine when it was so, its item asks for it, or players run it so. */
    private fun onlyAttacks(from: List<TeamSlot>, c: Change): Boolean {
        fun bare(s: TeamSlot) = s.moves.size == MOVES_PER_SLOT && s.moves.all { id -> id != null && id != "fakeout" && data.movesById[id]?.category != "Status" }
        val was = from[c.slot]
        val now = applyChanges(from, listOf(c))[c.slot]
        if (!bare(now) || now.item == "assaultvest" || now.item?.startsWith("choice") == true) return false
        return !(was.speciesId == now.speciesId && bare(was)) && now.speciesId?.let(::usual)?.let(::bare) != true
    }

    /** The choice for the place that helps most, and what the team's own sets can do about the problem. */
    /** [c] brings no move that hardly anyone runs on that Pokémon: points for Scary Face on a Heatran are no advice for a player. */
    private fun played(on: DefaultTeamBrain, from: List<TeamSlot>, c: Change): Boolean {
        fun rare(slots: List<TeamSlot>) = setCheck(on, slots, c.slot).count { it.kind == SetFlagKind.RARE_MOVE }
        val next = applyChanges(from, listOf(c))
        val same = next[c.slot].speciesId == from[c.slot].speciesId
        return next[c.slot].moves == from[c.slot].moves || rare(next) <= if (same) rare(from) else 0
    }

    private fun fix(): Found {
        val sets = LockGuard.of(data, r.copy(limit = ChangeLimit.SETS), b.ownedIds)
        var changes = emptyList<Change>()
        val more = ArrayList<Change>()
        var late = false
        meter.part(0.5f, FIX_BUDGET_MS)
        val foes = problemFoes()
        if (foes.isNotEmpty()) {
            val end = System.nanoTime() + FIX_BUDGET_MS * 1_000_000
            val board = boardOf(foes)
            val anchor = r.main ?: mainSlotOf(data, team, null)?.let { team[it].speciesId }
            val worst = TeamMatchups(board, team).all.filter { it.trouble > 0.0 || it.beatenBy.isEmpty() }.sortedWith(compareBy({ it.beatenBy.size - it.losesTo.size }, { it.rank })).take(PROBLEM_FOES)
            for (m in worst) {
                val left = (end - System.nanoTime()) / 1_000_000
                if (left <= 0 || changes.size + more.size >= PROBLEM_FIXES) { late = late || left <= 0; break }
                val now = applyChanges(team, changes)
                // A fix made for one foe may beat the next one too.
                if (changes.isNotEmpty() && TeamMatchups(board, now).all.first { it.rank == m.rank }.beatenBy.isNotEmpty()) continue
                val f = FixSearch(board, now, anchor, judge = b, slack = PICKED_SLACK, guard = sets).fix(m, meter.tick, team.indices.filterTo(HashSet()) { it !in open }, left) { late = true } ?: continue
                val row = f.change.copy(reason = fixReason(f), gain = f.after - f.before)
                if (!played(b, now, row)) continue
                if (row.gain > EPS && changes.none { it.slot == row.slot }) changes = changes + row else more += row
            }
        }
        (r.problem as? BuilderProblem.Type)?.let { p ->
            val end = applyChanges(team, changes)
            if (end.count { it.speciesId != null } < app.pokihelp.core.domain.brain.GAPS_MIN_MEMBERS) return@let
            val gap = GapCheck.fresh(b, end, null, sets).own(GAP_BUDGET_MS, checkCancel = meter.tick).gaps.firstOrNull { it.key == "weak:${p.type}" }
            gap?.fixes.orEmpty().filter { played(b, end, it.change) }.forEach { f ->
                val row = f.change.copy(reason = matchupFacts(b, end, applyChanges(end, listOf(f.change)), f.change.slot).reason(listOf(f.why)), gain = f.gain)
                if (changes.none { it.slot == row.slot } && f == gap?.fixes?.first()) changes = changes + row else more += row
            }
        }
        meter.part(0.95f, FIX_BUDGET_MS)
        val choice = guarded(choose(r, null, meter.tick))
        return Found(regained(b, changes), more.distinctBy { it.key }, choice, timedOut = late || choice.timedOut, note = if (choice.best == null) choice.alreadyFine ?: choice.shortBecause else null)
    }

    private fun tune(): Found {
        meter.part(0.9f, FIT_BUDGET_MS * open.count { team[it].speciesId != null })
        val end = tunedTeam(b, team, guard, r.onlySlot, open, meter.tick) { n, _ ->
            meter.trying = filled.filter { it in open }.getOrNull(n - 1)?.let { "Tuning ${displayName(data, team[it].speciesId!!)}" }
        }
        meter.trying = null
        // Fitted one after the other, a set may no longer pay once the later ones are in: then it stays as it was, unless it made no sense.
        val kept = worthwhile(b, wholeRows(data, team, end))
        val rows = explained(b, team, applyChanges(team, kept), kept, emptyList())
        val one = r.onlySlot?.takeIf { team[it].speciesId != null }?.let { battleName(data, team[it]) }
        return Found(rows, note = if (one != null) "$one's set already fits the team." else "No new set adds a full point.")
    }

    // ---- foes

    /** The most used set of [id], as a foe plays it: what the player blocks for themselves does not bind it. */
    private fun usual(id: String): TeamSlot? {
        val open = b.unblocked
        return open.allThreats.firstOrNull { it.speciesId == id } ?: usualSlot(open, id, sixPlaces(emptyList()), 0)
    }

    /** The brain that knows the top [n] and weighs [picked] more, those outside the top [n] included. It searches; it never shows a score. */
    private fun brainFor(picked: Set<String>, n: Int): DefaultTeamBrain {
        val longer = if (n > b.allThreats.size) topSets(n).filter { it.speciesId in data.speciesById } else emptyList()
        val top = longer.takeIf { it.size > b.allThreats.size } ?: b.allThreats.take(n)
        val rest = picked.filter { id -> top.none { it.speciesId == id } }.mapNotNull(::usual)
        val learned = b.context.learned + picked.associateWith { PICKED_WEIGHT }
        return DefaultTeamBrain(b.context.copy(threats = b.threatSource.copy(slots = top + rest), topN = top.size + rest.size, learned = learned, learnedFoes = emptyList()), b.duels, b.pairCache)
    }

    private fun count(on: DefaultTeamBrain, slots: List<TeamSlot>): Int = TeamMatchups(on, slots).all.count { it.beatenBy.isNotEmpty() }

    private fun beats(on: DefaultTeamBrain, slots: List<TeamSlot>, picked: Set<String>): Int =
        TeamMatchups(on, slots).all.filter { it.foe.id in picked && it.beatenBy.isNotEmpty() }.distinctBy { it.foe.id }.size

    /** The brain that knows only [foes]. It never shows a score. */
    private fun boardOf(foes: List<TeamSlot>): DefaultTeamBrain = DefaultTeamBrain(
        b.context.copy(threats = b.threatSource.copy(slots = foes, isSample = false, fromTeams = true), topN = foes.size, learned = emptyMap(), learnedFoes = emptyList()), b.duels, b.pairCache,
    )

    /** The foes the problem is about: the one named, those of the lost match, or the top foes that carry the type or play the style. */
    private fun problemFoes(): List<TeamSlot> {
        fun set(f: BuilderProblem.Foe): TeamSlot? = f.set?.takeIf { it.speciesId != null } ?: anchorTarget(data, f.speciesId)?.let { t ->
            usual(t.speciesId)?.let { u -> if (t.megaStone != null) u.copy(item = t.megaStone) else u }
        }
        fun top(n: Int = PROBLEM_FOES, has: (Member) -> Boolean) = b.threats.filter(has).take(n).map { it.slot }
        return when (val p = r.problem) {
            null -> emptyList()
            is BuilderProblem.Foe -> listOfNotNull(set(p))
            is BuilderProblem.LostMatch -> p.foes.mapNotNull(::set).distinctBy { it.speciesId }
            is BuilderProblem.Type -> top { m -> m.damaging.any { it.type == p.type && it.type in m.types } }
            is BuilderProblem.Style -> top { m ->
                when (p.style) {
                    BuilderStyle.TRICK_ROOM -> Role.TRICK_ROOM in m.roles
                    BuilderStyle.TAILWIND -> Role.TAILWIND in m.roles
                    BuilderStyle.BOTH -> Role.TRICK_ROOM in m.roles || Role.TAILWIND in m.roles
                    BuilderStyle.HYPER_OFFENSE -> !m.support && m.planSpeed >= app.pokihelp.core.domain.brain.TAILWIND_FAST
                    BuilderStyle.WEATHER -> m.sets.keys.any { it.weather }
                    BuilderStyle.PERISH_SONG -> "perishsong" in m.moveIds
                    BuilderStyle.ANY, BuilderStyle.BALANCE -> false
                }
            }
        }
    }

    // ---- rows

    /** The rules of the game and the player's hold for [next], as [now] kept them; a team that plays the style asked for goes on playing it. */
    private fun fits(now: List<TeamSlot>, next: List<TeamSlot>) = guard.allows(next) && improveClash(data, next, now) == null && (r.style == BuilderStyle.ANY || !styled(now) || styled(next))

    private fun styled(slots: List<TeamSlot>) = hasStyle(data, slots, r.style) { memberFacts(data, it) }

    /**
     * [found]'s other rows for the team with [now] instead of its own changes: none on a place whose change went or is new (it was about
     * another set, or another Pokémon), and the gains of the rest worked out again.
     */
    private fun stillFor(found: Found, now: List<Change>): List<Change> {
        val was = found.changes.associateBy { it.key }
        val kept = now.associateBy { it.key }
        val moved = (was - kept.keys).values + (kept - was.keys).values
        if (moved.isEmpty() && r.task != BuilderTask.META) return found.more
        val places = moved.mapTo(HashSet()) { it.slot }
        val end = applyChanges(team, now)
        val total = b.score(end).total
        return found.more.filter { it.slot !in places }.map { c -> cancel(); c.copy(gain = b.score(applyChanges(end, listOf(c))).total - total) }.filter { it.gain >= ROW_MIN }.sortedByDescending { it.gain }
    }

    /** [rows] with what each adds to the team with all of them, in the full score of [on]. */
    private fun regained(on: DefaultTeamBrain, rows: List<Change>): List<Change> {
        val total = on.score(applyChanges(team, rows)).total
        return rows.map { c -> cancel(); c.copy(gain = total - on.score(applyChanges(team, rows.filterNot { it === c })).total) }
    }

    /** [rows] from [from] to [end] with their reasons, read from real duels, and gains; [known]: rows whose reason is already worked out. */
    private fun explained(on: DefaultTeamBrain, from: List<TeamSlot>, end: List<TeamSlot>, rows: List<Change>, known: List<Change>): List<Change> {
        val total = on.score(end).total
        val trickRoom = end.any { "trickroom" in it.moves }
        return rows.map { c ->
            cancel()
            val without = applyChanges(from, rows.filterNot { it === c })
            val was = without[c.slot]
            val now = end[c.slot]
            val bench = if (was.speciesId == now.speciesId && (was.nature != now.nature || was.sp != now.sp)) benchmarks(on, now.copy(nature = was.nature, sp = was.sp), now, trickRoom) else emptyList()
            val swap = c.kind == ChangeKind.SWAP || c.kind == ChangeKind.ADD
            val source = if (swap) known.firstOrNull { it.slot == c.slot && it.to == c.to }?.source ?: swapSource(on, emptyMap(), now) else null
            c.copy(reason = matchupFacts(on, without, end, c.slot, bench).reason(listOfNotNull(styleNote(from[c.slot], c.slot, end))), gain = total - on.score(without).total, source = source)
        }
    }

    /** "Sets Tailwind for the team": what a change does for the style that was asked for. */
    private fun styleNote(was: TeamSlot, slot: Int, end: List<TeamSlot>): String? {
        val now = end[slot]
        fun move(id: String) = id in now.moves && id !in was.moves
        fun gone(id: String) = id in was.moves && id !in now.moves
        val asked = r.style
        return when {
            asked == BuilderStyle.ANY -> null
            asked == BuilderStyle.WEATHER -> weatherNote(was, slot, end)
            asked == BuilderStyle.PERISH_SONG -> if (move("perishsong")) "Brings Perish Song" else null
            move("tailwind") && asked != BuilderStyle.TRICK_ROOM -> "Sets Tailwind for the team"
            move("trickroom") && asked != BuilderStyle.TAILWIND -> "Sets Trick Room for the team"
            gone("trickroom") && asked != BuilderStyle.TRICK_ROOM && asked != BuilderStyle.BOTH -> "Makes room: ${asked.aTeam} doesn't play Trick Room"
            gone("tailwind") && asked == BuilderStyle.TRICK_ROOM -> "Makes room: a Trick Room team doesn't play Tailwind"
            else -> null
        }
    }

    /** "Sets rain for the team" or "Gains from the team's rain". */
    private fun weatherNote(was: TeamSlot, slot: Int, end: List<TeamSlot>): String? {
        val before = memberFacts(data, was)
        val now = memberFacts(data, end[slot]) ?: return null
        val others = end.filterIndexed { i, _ -> i != slot }.mapNotNull { memberFacts(data, it) }
        val sets = now.sets.keys.firstOrNull { f -> f.weather && before?.sets?.containsKey(f) != true && others.any { f in it.uses } }
        if (sets != null) return "Sets ${sets.label} for the team"
        return now.uses.keys.firstOrNull { f -> f.weather && before?.uses?.containsKey(f) != true && others.any { f in it.sets } }?.let { "Gains from the team's ${it.label}" }
    }

    /** [c] without the picks that would break the guard; the next one takes the best pick's place. */
    private fun guarded(c: BuilderChoice): BuilderChoice {
        val ok = (listOfNotNull(c.best) + c.alsoGood).filter { guard.allows(sixPlaces(it.slots)) }
        return if (ok.size == c.alsoGood.size + (if (c.best == null) 0 else 1)) c else c.copy(best = ok.firstOrNull()?.copy(betterWhen = null, betterAt = emptyList(), worseAt = emptyList()), alsoGood = ok.drop(1))
    }

    // ---- the answer

    private fun result(f: Found, blocked: Boolean): BuilderResult {
        // On the team as the player has it, marks and all; a row that does nothing there is no row.
        var changes = f.changes.map(guard::safe).filter { it.apply(r.slots[it.slot]) != r.slots[it.slot] }
        val found = changes.size
        while (changes.isNotEmpty() && !fits(r.slots, applyChanges(r.slots, changes))) changes = changes.dropLast(1)
        if (changes.size < found) changes = regained(b, changes)
        val end = applyChanges(r.slots, changes)
        val before = b.score(team)
        val bare = end.map { it.copy(locks = SlotLocks.NONE) }
        val after = if (changes.isEmpty()) before else b.score(bare)
        // No row about a Pokémon that only joins with the changes above: to the player it is not there yet. One row per result.
        val more = f.more.map(guard::safe).filter { it.apply(end[it.slot]) != end[it.slot] && fits(end, applyChanges(end, listOf(it))) && (r.slots[it.slot].speciesId == null || end[it.slot].speciesId == r.slots[it.slot].speciesId) }
            .distinctBy { it.slot to it.apply(end[it.slot]) }
        val on = f.on ?: b
        val foes = TeamMatchups(on, team).all
        val foesNow = if (changes.isEmpty()) foes else TeamMatchups(on, bare).all
        val had = foes.filter { it.beatenBy.isNotEmpty() }.mapTo(HashSet()) { it.rank }
        val has = foesNow.filter { it.beatenBy.isNotEmpty() }.mapTo(HashSet()) { it.rank }
        fun names(ranks: Set<Int>) = ranks.sorted().map { k -> foesNow.first { it.rank == k }.foe.name }.distinct().let { l -> if (l.size > LINES_MAX) l.take(LINES_MAX - 1) + "${l.size - LINES_MAX + 1} more" else l }
        val diff = if (changes.isEmpty()) emptyList() else diffReasons(before, after, 2 * LINES_MAX + LINES_MAX)
        val gains = buildList {
            if (changes.isEmpty()) return@buildList
            if (has.size > had.size && r.task != BuilderTask.META) add("Beats ${has.size} of ${foeWords(foesNow.size)}, up from ${had.size}")
            (has - had).takeIf { it.isNotEmpty() }?.let { add("Now beats ${wordList(names(it))}") }
            if (r.task == BuilderTask.META) {
                val two = foes.count { it.beatenBy.size >= COVERED_BY }
                val twoNow = foesNow.count { it.beatenBy.size >= COVERED_BY }
                if (twoNow > two) add("Two or more of your team beat $twoNow of ${foeWords(foesNow.size)}, up from $two")
            }
            addAll(diff.filter { it.points > 0 && !it.text.startsWith("New answer to ") && !it.text.startsWith(NOW) }.map { it.text })
        }.distinct().take(LINES_MAX)
        val costs = buildList {
            if (changes.isEmpty()) return@buildList
            if (r.task == BuilderTask.META) {
                val picked = r.foes.mapTo(HashSet()) { foeSpecies(data, it) }
                foesNow.filter { it.foe.id in picked && it.beatenBy.isEmpty() }.map { it.foe.name }.distinct().takeIf { it.isNotEmpty() }?.let { add("Still nobody beats ${wordList(it)}") }
            }
            (had - has).takeIf { it.isNotEmpty() }?.let { add("No longer beats ${wordList(names(it))}") }
            if (after.total < before.total - 0.05) add("Costs ${points(before.total - after.total)} points against the usual top foes")
            addAll(diff.filter { it.points < 0 && !(it.key.startsWith("weak:") && it.text.startsWith(NOW)) }.map { d -> d.text.removePrefix(NOW).replaceFirstChar { it.uppercase() } })
        }.distinct().take(LINES_MAX)
        val lockCost = if (blocked) null else lockCost(bare)
        meter.done()
        return BuilderResult(
            r, before, after, changes, gains, costs, more, lockCost, f.choice, if (r.task == BuilderTask.META && changes.isNotEmpty()) has.size to foesNow.size else null,
            verdict = if (changes.isNotEmpty()) null else verdict(f, blocked, more.any { it.gain >= CHANGE_MIN }, has.size, foesNow, before.total >= Grade.A.min), timedOut = f.timedOut,
        )
    }

    /** "the top 20", or "the 23 you chose" with Pokémon picked on top of them. */
    private fun foeWords(n: Int) = if (r.task == BuilderTask.META && r.foes.isNotEmpty()) "the $n you chose" else "the top $n"

    /** "This team is ready: no change adds a full point. The team beats 16 of the top 20. Its biggest risk: their Sylveon beats 5 of your 6." */
    private fun verdict(f: Found, blocked: Boolean, trades: Boolean, beaten: Int, foes: List<app.pokihelp.core.domain.brain.FoeMatchup>, ready: Boolean): String {
        if (blocked && f.note != null) return f.note
        val head = when {
            r.task == BuilderTask.FIX -> f.note ?: "No change to a set alone solves this."
            r.task == BuilderTask.TUNE || r.style != BuilderStyle.ANY && f.note?.startsWith("No ${r.style.label}") == true -> f.note!!
            trades -> "Nothing scores clearly higher without giving something up; what you could trade is listed below."
            // Only these foes were asked about: another choice may still find a change.
            r.task == BuilderTask.META -> "Against ${foeWords(foes.size)}, no change adds a full point."
            ready && r.slots.all { it.speciesId != null } -> "This team is ready: no change adds a full point."
            else -> "No change adds a full point within these limits."
        }
        if (foes.isEmpty()) return head
        val risk = foes.maxByOrNull { it.losesTo.size }?.takeIf { it.losesTo.size >= 2 }?.let { " Its biggest risk: their ${it.foe.name} beats ${it.losesTo.size} of your ${filled.size}." }.orEmpty()
        return "$head The team beats $beaten of ${foeWords(foes.size)}.$risk"
    }

    /**
     * What the player's locks on sets cost the team [end], in one line; null when none costs [OPTION_MIN] points. Each locked set is fitted once
     * more without its locks, within one member's time ([FIT_BUDGET_MS]) for all of them. The main Pokémon and the setters stay what they are.
     */
    private fun lockCost(end: List<TeamSlot>): String? {
        val places = filled.filter { i -> r.slots[i].speciesId == end[i].speciesId && (r.slots[i].locks.copy(pokemon = false) != SlotLocks.NONE || r.slots[i].keep.any { r.slots[i].moves.getOrNull(it) != null }) && (r.onlySlot == null || i == r.onlySlot) }
        if (places.isEmpty()) return null
        val free = LockGuard(data, r.slots.map { it.copy(keep = emptySet(), locks = SlotLocks(pokemon = it.locks.pokemon)) }, mainSlotOf(data, r.slots, r.main), speedSetters(r.slots), ChangeLimit.SETS)
        val total = b.score(end).total
        val stop = System.nanoTime() + FIT_BUDGET_MS * 1_000_000
        val dearest = places.mapNotNull { i ->
            val left = (stop - System.nanoTime()) / 1_000_000
            if (left <= 0) return@mapNotNull null
            val open = end.toMutableList().also { it[i] = it[i].copy(keep = emptySet()) }
            val s = fitTeam(b, open, i, minOf(left, FIT_BUDGET_MS), cancel) { free.hold(i, it) }?.slot ?: return@mapNotNull null
            Triple(i, s, b.score(open.toMutableList().also { it[i] = s }).total - total)
        }.maxByOrNull { it.third }?.takeIf { it.third >= OPTION_MIN } ?: return null
        val (i, s, cost) = dearest
        val was = r.slots[i]
        val held = buildList {
            was.keep.sorted().mapNotNull { was.moves.getOrNull(it) }.filter { it !in s.moves }.forEach { add(data.movesById[it]?.name ?: it) }
            if (was.locks.item && was.item != s.item) add(data.itemsById[was.item]?.name ?: "no item")
            if (was.locks.ability && was.ability != s.ability) add(data.abilitiesById[was.ability]?.name ?: "its ability")
            if (was.locks.nature && was.nature != s.nature) add("its ${was.nature.displayName} nature")
            if (was.locks.points && was.sp != s.sp) add("its Stat Points")
        }
        return if (held.isEmpty()) null else "Keeping ${wordList(held)} on ${battleName(data, was)} costs about ${points(cost)} points."
    }
}
