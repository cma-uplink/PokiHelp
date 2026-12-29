package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import kotlin.math.ceil

/**
 * One top foe against the whole team. [rank]: its place in the threats (1 = most used). [beatenBy]: the members that beat it;
 * [losesTo]: the members that lose to it. [trouble]: usage-weighted, 0 = fully answered.
 */
data class FoeMatchup(val foe: Member, val rank: Int, val beatenBy: List<Member>, val losesTo: List<Member>, val trouble: Double)

/** 1 while a threat beats at most a third of the team; then down in even steps to 0 when it beats all of them. */
internal fun pressureFactor(beaten: Int, n: Int): Double {
    val free = ceil(n / 3.0).toInt()
    if (beaten <= free || n <= free) return 1.0
    return (1.0 - (beaten - free).toDouble() / (n - free)).coerceIn(0.0, 1.0)
}

/** How far a team of [n] handles a foe, 0..1: its [answers] ([answerLevel]) times how few of the team the foe beats ([pressureFactor]). */
internal fun handledShare(answers: Double, beaten: Int, n: Int): Double = answerLevel(answers) * pressureFactor(beaten, n)

/**
 * Every top-N foe, worst first; ties by rank. It reads the cells and the weights of the Meta threats part
 * ([TeamScorer.threatTrouble]), so the first foe is the one that part takes the most points for. Empty for an empty team.
 */
fun worstMatchups(brain: DefaultTeamBrain, slots: List<TeamSlot>): List<FoeMatchup> {
    return TeamMatchups(brain, slots).all
}

/** [slots] against [brain]'s top foes: [worstMatchups] and the cells under it, which the Threats tab shows too, so the two always agree. */
class TeamMatchups(private val brain: DefaultTeamBrain, slots: List<TeamSlot>) {
    private val ms = brain.membersOf(slots)
    private val trickRoom = ms.any { Role.TRICK_ROOM in it.roles }
    private val cells = ms.map { it.cellsOn(ms, trickRoom, brain.doubles) }

    /** Worst first. */
    val all: List<FoeMatchup> = if (ms.isEmpty()) emptyList() else {
        val trouble = brain.scorer.threatTrouble(ms)
        brain.threats.mapIndexed { k, foe ->
            FoeMatchup(foe, k + 1, ms.filterIndexed { i, _ -> beats(cells[i][k]) }, ms.filterIndexed { i, _ -> loses(cells[i][k]) }, trouble[k])
        }.sortedWith(compareBy({ -it.trouble }, { it.rank }))
    }
    private val byForm = all.associateBy { it.foe.form.id }

    /** The matchup with the foe whose battle form is [formId], null when it is not one of the top foes. */
    fun of(formId: String): FoeMatchup? = byForm[formId]

    /** How the member with the set [slot] does against [m]; null for a set that is not on the team. */
    fun cell(slot: TeamSlot, m: FoeMatchup): Double? = ms.indexOfFirst { it.slot == slot }.takeIf { it >= 0 }?.let { cells[it][m.rank - 1] }

    /** The team sets Trick Room and the member with the set [slot] is slow, so its duels are read under it. */
    fun underTrickRoom(slot: TeamSlot): Boolean = trickRoom && ms.any { it.slot == slot && it.slow }

    /** "Beats 78% of its sets · Loses to Choice Scarf (22% of sets)" for the member with the set [slot], or null when all go one way. */
    fun setsLine(slot: TeamSlot, m: FoeMatchup): String? = setResults(slot, m).let { r -> if (r.isEmpty()) null else setsLine(brain.data, r.map { it.second }, r.map { it.first }) }

    /** How the member with the set [slot] does against each common set of [m]'s foe (1 beats, 0.5 speed tie, 0 loses); empty for a foe with one set. */
    fun setResults(slot: TeamSlot, m: FoeMatchup): List<Pair<FoeSet, Double>> {
        val me = ms.firstOrNull { it.slot == slot } ?: return emptyList()
        if (m.foe.foeSets.size < 2) return emptyList()
        val weather = me.speedWeather.takeIf { teamSetsSpeedWeather(me, ms) }
        return m.foe.foeSets.map { it.asSet }.zip(setValues(brain.data, me, m.foe, brain.doubles, trickRoom && me.slow, weather))
    }
}

/**
 * One fix for a matchup from the Improve and Check gaps rules, with what it costs. [change] applies with [applyChanges]; [fixes] is the
 * duel it wins ("Fixes Sylveon: 2HKO with Flash Cannon, its Hyper Voice needs 3 hits"); [costs] what the team gives up, one line each
 * ("You lose Protect"), null for nothing. [before] and [after] are full team scores.
 */
data class MatchupFix(val change: Change, val fixes: String, val costs: String?, val before: Double, val after: Double) {
    /** "Heatran: Flash Cannon over Protect"; a swap reads "Heatran → Landorus". */
    val line: String get() = if (change.kind == ChangeKind.SWAP) "${change.from} → ${change.to}" else "${change.who}: ${change.to} over ${change.from}"
}

/** What a change is, to leave it out of the next search. */
val Change.key: String get() = "$slot $kind $from $to"

/** The top foes nobody beats now that somebody does once [change] is made, besides [m]'s own: "Fixes Sylveon too". */
fun fixesToo(brain: DefaultTeamBrain, slots: List<TeamSlot>, change: Change, m: FoeMatchup): List<String> {
    val open = worstMatchups(brain, slots).filter { it.beatenBy.isEmpty() && it.rank != m.rank }.mapTo(HashSet()) { it.rank }
    return if (open.isEmpty()) emptyList() else worstMatchups(brain, applyChanges(slots, listOf(change))).filter { it.rank in open && it.beatenBy.isNotEmpty() }.sortedBy { it.rank }.map { it.foe.name }
}

/** A fix may look this long; the sheet then offers to keep looking, and the search carries on where it stopped. */
const val FIX_BUDGET_MS = 8000L

/**
 * One fix for [m]: the change of a member's own move, item, ability or nature that lets it beat the foe, else a swap that does; the best
 * team score first, and never one that lowers it. Null when nothing helps. It keeps Improve team's rules ([ImproveRules]: the Mega, the
 * plan and every job stay; a set makes sense) and the job limits of a proposed team ([crowdedJobs]). Kept move places stay, a slot with
 * one is never swapped out, [locked] members never change and the [anchor]'s Pokémon stays on the team. Runs when the user asks;
 * [onTimeOut] is called when null means that the time ran out.
 */
fun fixFor(
    brain: DefaultTeamBrain, slots: List<TeamSlot>, m: FoeMatchup, checkCancel: () -> Unit = {},
    locked: Set<Int> = emptySet(), anchor: String? = null, onTimeOut: () -> Unit = {},
): MatchupFix? = FixSearch(brain, slots, anchor).fix(m, checkCancel, locked, FIX_BUDGET_MS, onTimeOut = onTimeOut)

/**
 * [fixFor] with its caches kept, so a search that ran out of time carries on where it stopped. [judge]: the brain whose score and top
 * foes a change answers to, when [brain] only knows the foes of one battle ([LossSearch]); its score may then fall by [slack]. The slots
 * in [stay] are never swapped out. [FixSearch.fix] leaves out the changes in its `skip` ([Change.key]), for the next best one.
 */
class FixSearch(
    private val brain: DefaultTeamBrain, slots: List<TeamSlot>, private val anchor: String? = null,
    private val judge: DefaultTeamBrain = brain, private val slack: Double = 0.0, private val stay: Set<Int> = emptySet(),
    /** The player's locks and change limit: no fix breaks them. */
    private val guard: ChangeGuard? = null,
) {
    private val data = brain.data
    private val team = (slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)
    private val search by lazy { GapSearch(brain, team, anchor, guard) }

    fun fix(m: FoeMatchup, checkCancel: () -> Unit = {}, locked: Set<Int> = emptySet(), budgetMs: Long = FIX_BUDGET_MS, skip: Set<String> = emptySet(), onTimeOut: () -> Unit = {}): MatchupFix? {
        val k = brain.threats.indexOfFirst { it.slot == m.foe.slot }.takeIf { it >= 0 } ?: return null
        val foe = brain.threats[k]
        val before = brain.membersOf(team)
        if (before.isEmpty()) return null
        val rules = ImproveRules(data, team, brain::member, brain.bans)
        val crowded = crowdedJobs(before.map(::limitedJobs))

        /** How the changed member [i] beats the foe, or null when it doesn't, or did before, or for no reason that can be named. */
        fun win(i: Int, next: TeamSlot): String? {
            val after = team.toMutableList().also { it[i] = next }
            val ms = brain.membersOf(after)
            val tr = ms.any { Role.TRICK_ROOM in it.roles }
            val inc = brain.member(next) ?: return null
            if (!beats(inc.cellsOn(ms, tr, brain.doubles)[k])) return null
            val was = brain.member(team[i])
            if (was != null && beats(was.cellsOn(before, before.any { Role.TRICK_ROOM in it.roles }, brain.doubles)[k])) return null
            // Three hits each and the faster one wins is a race, not an answer: a partner's hit turns it. Three with no KO back holds.
            val d = duel(data, inc, foe, brain.doubles)
            if ((d.mine?.uses ?: return null) > ANSWER_HITS && d.theirs?.uses != null) return null
            return beatsLine(brain, inc, foe, tr)?.removePrefix("Beats their ")
        }
        fun ok(i: Int, next: TeamSlot): Boolean {
            val after = team.toMutableList().also { it[i] = next }
            if (guard?.allows(after) == false || !rules.allowed(after) || !fitsPlan(data, after, i, team)) return false
            val inc = brain.member(next) ?: return false
            if (next.speciesId != team[i].speciesId && crowdedJobs(before.filter { it.slot != team[i] }.map(::limitedJobs) + limitedJobs(inc)) and crowded.inv() != 0) return false
            return win(i, next) != null
        }
        for (f in search.fixesFor(k, locked, budgetMs, checkCancel, ::ok) ?: run { onTimeOut(); return null }) {
            val c = f.change
            if (c.key in skip) continue
            val next = applyChanges(team, listOf(c))
            val out = team[c.slot]
            // The Mega, the only speed setter's job and the only priority blocker go only for a clear gain, as in Improve team.
            val swap = next[c.slot].speciesId != out.speciesId
            if (swap && c.slot in stay) continue
            val start = judge.score(team).total
            val gain = if (judge === brain) f.gain else judge.score(next).total - start
            if (judge !== brain && gain < -slack) continue
            val dear = swap && (c.slot == rules.megaAt || keptJobNote(team, c.slot, next[c.slot], brain::member) != null || next[c.slot].speciesId?.let(brain::useLine) == null) ||
                guardLossNote(team, c.slot, next[c.slot], brain::member) != null
            if (dear && gain < MEGA_TRADE_MIN) continue
            val facts = matchupFacts(judge, team, next, c.slot)
            // Losing a more used foe to beat this one is a trade, not a fix, unless the team clearly gains.
            if (facts.outweighed && gain < CHANGE_MIN) continue
            if (groundedBallPlan(judge, team, next, c.slot) == NO_PLAN) continue
            val lost = when {
                swap || f.kind == FixKind.MOVE && out.moves.any { it != null && it !in next[c.slot].moves } || f.kind == FixKind.ITEM && out.item != null || f.kind == FixKind.ABILITY -> "You lose ${c.from}"
                else -> null
            }
            val costs = listOfNotNull(lost) + facts.costLines.take(MAX_FIX_COSTS)
            return MatchupFix(c, "Fixes ${win(c.slot, next[c.slot])}", costs.joinToString("\n").ifEmpty { null }, start, start + gain)
        }
        return null
    }
}

/** Matchups a fix gives up, named at most. */
private const val MAX_FIX_COSTS = 2
