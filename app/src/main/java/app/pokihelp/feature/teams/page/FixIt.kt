package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.brain.ALLY_ABILITIES
import app.pokihelp.core.domain.brain.ALLY_MOVES
import app.pokihelp.core.domain.brain.DISRUPT_MOVES
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.FAKE_OUT
import app.pokihelp.core.domain.brain.FIELD_SETTER_ABILITIES
import app.pokihelp.core.domain.brain.FIELD_SETTER_MOVES
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.core.domain.brain.GapFiller
import app.pokihelp.core.domain.brain.HEAL_MOVES
import app.pokihelp.core.domain.brain.INTIMIDATE
import app.pokihelp.core.domain.brain.MORE_SPEED_DROPS
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.PROTECT_MOVES
import app.pokihelp.core.domain.brain.REDIRECT_ABILITIES
import app.pokihelp.core.domain.brain.REDIRECT_MOVES
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.SCREEN_MOVES
import app.pokihelp.core.domain.brain.SPEED_CONTROL
import app.pokihelp.core.domain.brain.SWITCH_MOVES
import app.pokihelp.core.domain.brain.Suggestion
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.ThreatLevel
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.abilityTypeModifier
import app.pokihelp.feature.teams.broughtField
import app.pokihelp.feature.teams.threatOf
import app.pokihelp.feature.teams.weakness.applyFix

/** One thing on the team page a player may want fixed (spec 3). [button] says what the list finds. */
sealed interface Problem {
    val button: String
    /** A job that isn't done: Missing, Not yet or Partly. */
    data class Job(val kind: JobKind) : Problem { override val button get() = fixWords(kind) }
    /** A type the team is open to (Defense). */
    data class OpenType(val type: String) : Problem { override val button get() = "Ways to cover $type" }
    /** A type nothing hits super effectively (Offense). */
    data class Gap(val type: String) : Problem { override val button get() = "Ways to hit $type hard" }
    /** A foe with no answer, or one. [foe] is its key in the Threats part. */
    data class Threat(val foe: String, val name: String, val answers: Int) : Problem {
        override val button get() = if (answers == 0) "Answers to $name" else "More answers to $name"
    }
}

/** One offered change. [group]: 0 a change to one of yours, 1 a Pokémon you own, 2 one you don't. [gain]: the grade's points. */
data class FixOption(val fix: Fix, val team: Team, val title: String, val solves: List<Change>, val costs: List<Change>, val group: Int, val gain: Double) {
    val notOwned: Boolean get() = group == 2
}

/**
 * The changes that solve [problem] for [slots], best first: up to [perGroup] changes to the team, then Pokémon the player owns, then
 * ones they don't. Each is applied and the tabs' own parts worked out again ([settledAnalysis]): it is offered only when the problem is
 * really solved and nothing got worse (the grade doesn't drop and no foe loses its last answer). CPU work: call it off the main thread.
 */
fun fixOptions(problem: Problem, input: AnalysisInput, slots: List<TeamSlot>, perGroup: Int = 2, checkCancel: () -> Unit = {}): List<FixOption> {
    val brain = input.brain as? DefaultTeamBrain ?: return emptyList()
    val data = input.data
    val cache = AnalysisCache()
    val team = Team("", "", slots)
    val before = settledAnalysis(input.copy(slots = slots), cache, checkCancel)
    val target = Candidates(brain, input, slots, problem, cache)
    return target.all(checkCancel).mapNotNull { (fix, group) ->
        checkCancel()
        val applied = applyFix(data, team, fix) ?: return@mapNotNull null
        val after = settledAnalysis(input.copy(slots = applied.team.slots), cache, checkCancel)
        if (!solves(problem, before, after) || worse(before, after)) return@mapNotNull null
        val changes = compareAnalyses(before, after)
        val (good, bad) = changes.partition { it.good }
        val key = problemKey(problem)
        FixOption(
            fix, applied.team, fixTitleOf(fix, slots, data), good.sortedBy { it.key != key }.take(2), bad.take(2), group,
            (after.summary?.score?.total ?: 0.0) - (before.summary?.score?.total ?: 0.0),
        )
    }.distinctBy { it.title }.groupBy { it.group }.toSortedMap().values.flatMap { opts -> opts.sortedByDescending { it.gain }.take(perGroup) }
}

private fun fixTitleOf(fix: Fix, slots: List<TeamSlot>, data: GameData) = app.pokihelp.feature.teams.brainui.fixTitle(fix, slots, data)

/** The parts a fix can change, worked out the way the tabs do. */
fun settledAnalysis(input: AnalysisInput, cache: AnalysisCache = AnalysisCache(), checkCancel: () -> Unit = {}): TeamAnalysis =
    listOf(TeamTab.SUMMARY, TeamTab.DEFENSE, TeamTab.OFFENSE, TeamTab.THREATS).fold(TeamAnalysis(input)) { a, t -> a.with(t, analysisPart(t, input, cache, checkCancel)) }

private fun rank(s: JobStatus) = when (s) { JobStatus.DONE -> 3; JobStatus.PARTLY -> 2; JobStatus.NOT_YET -> 1; JobStatus.MISSING -> 0 }

/** Whether [after] solves [problem], as the tab that shows it would say. */
fun solves(problem: Problem, before: TeamAnalysis, after: TeamAnalysis): Boolean = when (problem) {
    is Problem.Job -> {
        fun status(a: TeamAnalysis) = a.summary?.jobs?.firstOrNull { it.kind == problem.kind }?.status
        val was = status(before); val now = status(after)
        was != null && now != null && rank(now) > rank(was)
    }
    is Problem.OpenType -> after.defense?.types?.firstOrNull { it.type == problem.type }?.open == false
    is Problem.Gap -> after.offense?.types?.firstOrNull { it.type == problem.type }?.gap == false
    is Problem.Threat -> (after.threats?.rows?.firstOrNull { it.foe == problem.foe }?.answers ?: 0) > problem.answers
}

/** A worse team: the grade drops, or a foe that had an answer has none. */
fun worse(before: TeamAnalysis, after: TeamAnalysis): Boolean {
    val was = before.summary?.score?.total; val now = after.summary?.score?.total
    if (was != null && now != null && now < was - 1e-9) return true
    val answers = after.threats?.rows.orEmpty().associate { it.foe to it.answers }
    return before.threats?.rows.orEmpty().any { it.answers > 0 && answers[it.foe] == 0 }
}

/** Where fixes come from: the brain's own move, ability and Pokémon choices, each kept only when it could bear on [problem]. */
private class Candidates(val brain: DefaultTeamBrain, val input: AnalysisInput, val slots: List<TeamSlot>, val problem: Problem, val cache: AnalysisCache) {
    val data = input.data
    val members = slots.indices.mapNotNull { i -> brain.member(slots[i])?.let { i to it } }

    fun all(checkCancel: () -> Unit): List<Pair<Fix, Int>> =
        (moves() + abilities()).map { it to 0 } + pokemon(checkCancel).map { it to if (it.suggestion.candidate.owned) 1 else 2 }

    /** Could [move] on [m] bear on the problem? */
    fun moveHelps(move: Move, m: Member): Boolean {
        val attack = move.category != "Status" && move.power > 0
        return when (problem) {
            is Problem.Job -> when (problem.kind) {
                JobKind.SPEED -> move.id in SPEED_CONTROL || move.id in MORE_SPEED_DROPS
                JobKind.FAKE_OUT -> move.id == FAKE_OUT
                JobKind.PIVOT -> move.id in SWITCH_MOVES
                JobKind.REDIRECTION -> move.id in REDIRECT_MOVES
                JobKind.INTIMIDATE -> false
                JobKind.PROTECT -> move.id in PROTECT_MOVES
                JobKind.SPREAD -> attack && move.target in SPREAD_TARGETS
                JobKind.PRIORITY -> attack && move.priority > 0 && move.id != FAKE_OUT
                JobKind.FIELD -> move.id in FIELD_SETTER_MOVES
                JobKind.SUPPORT -> move.id in HEAL_MOVES || move.id in SCREEN_MOVES || move.id in DISRUPT_MOVES || input.doubles && move.id in ALLY_MOVES
                JobKind.BALANCE -> attack && (move.category == "Physical") != m.physical
            }
            is Problem.OpenType -> false
            is Problem.Gap -> attack && multiplier(data.typeChart, move.type, listOf(problem.type)) > 1.0
            is Problem.Threat -> attack && foe?.let { f -> multiplier(data.typeChart, move.type, f.species.types) > 1.0 } == true
        }
    }

    fun abilityHelps(id: String): Boolean = when (problem) {
        is Problem.Job -> when (problem.kind) {
            JobKind.INTIMIDATE -> id == INTIMIDATE
            JobKind.REDIRECTION -> id in REDIRECT_ABILITIES
            JobKind.FIELD -> id in FIELD_SETTER_ABILITIES
            JobKind.SUPPORT -> input.doubles && id in ALLY_ABILITIES
            else -> false
        }
        is Problem.OpenType -> (abilityTypeModifier(id, problem.type) ?: 1.0) < 1.0
        else -> false
    }

    /** The member's two most useful learnable moves that bear on it, each into the place the brain would give up. */
    fun moves(): List<Fix> = members.flatMap { (i, m) ->
        val others = members.filter { it.first != i }.map { it.second }
        val needs = brain.builds.needs(others)
        brain.builds.learnable(m.species).filter { it.id !in m.moveIds && moveHelps(it, m) }
            .sortedByDescending { if (it.category == "Status") 0.0 else brain.builds.damageUtility(it, emptyList(), m.form, m.ability, needs, false).value }
            .take(2).mapNotNull { mv ->
                val at = brain.builds.replaceIndices(m.slot, listOf(mv.id), emptySet(), needs)[mv.id] ?: return@mapNotNull null
                Fix.AddMove(i, mv.id, at, Reason("fix:move:${mv.id}", mv.name, 0.0, Tone.GOOD))
            }
    }

    fun abilities(): List<Fix> = members.filter { !it.second.isMega }.flatMap { (i, m) ->
        abilityIds(m.species).filter { it != m.slot.ability && it in data.abilitiesById && abilityHelps(it) }
            .map { Fix.SetAbility(i, it, Reason("fix:ability:$it", it, 0.0, Tone.GOOD)) }
    }

    val foe: Foe? by lazy { (problem as? Problem.Threat)?.let { p -> cache.foes(input).firstOrNull { it.key == p.foe } } }

    private val kept = HashMap<app.pokihelp.core.data.TeamSlot, Boolean>()

    /** Could [m] in the team bear on the problem? Cheap checks; the full analysis decides afterwards. */
    fun keeps(m: Member, others: List<TeamSlot>): Boolean = when (problem) {
        is Problem.Job -> teamJobs(data, others + m.slot, input.doubles).firstOrNull { it.kind == problem.kind }?.status == JobStatus.DONE
        is Problem.OpenType -> m.takesFrom(problem.type) < 1.0
        is Problem.Gap -> m.offense.getOrNull(ALL_TYPES.indexOf(problem.type))?.let { it > 1.0 } == true
        is Problem.Threat -> kept.getOrPut(m.slot) {
            val f = foe ?: return@getOrPut false
            val mine = threatOf(data, m.slot) ?: return@getOrPut false
            judge(data, mine, f.threat, broughtField(data, mine.side, f.threat.side, input.doubles)).bout.matchup == Matchup.WINS
        }
    }

    /** Into the first empty slot, else as a swap for the member whose loss costs least: two owned and two not owned. */
    fun pokemon(checkCancel: () -> Unit): List<Fix.AddPokemon> {
        val filler = GapFiller(brain)
        val empty = slots.indexOfFirst { it.speciesId == null }
        val targets = if (empty >= 0) listOf(empty) else slots.indices.filter { slots[it].speciesId != null }
        val found = targets.flatMap { t ->
            val others = slots.filterIndexed { i, s -> i != t && s.speciesId != null }
            val (owned, notOwned) = filler.rank(slots, t, { keeps(it, others) }, 2, pass2 = if (empty >= 0) 4 else 1, checkCancel = checkCancel)
            (owned + notOwned).map { t to it }
        }
        fun best(list: List<Pair<Int, Suggestion>>) = list.sortedByDescending { it.second.gain }.distinctBy { it.second.candidate.speciesId }.take(3)
        val (owned, notOwned) = found.partition { it.second.candidate.owned }
        return (best(owned) + best(notOwned)).map { (t, s) ->
            Fix.AddPokemon(s, t.takeIf { slots[t].speciesId != null }, s.reasons.firstOrNull() ?: Reason("fix:add", "Add", s.gain, Tone.GOOD))
        }
    }
}

/** The key of [problem]'s own change line, so the line about it comes first. */
private fun problemKey(problem: Problem) = when (problem) {
    is Problem.Job -> "job:${problem.kind}"
    is Problem.OpenType -> "type:${problem.type}"
    is Problem.Gap -> "gap:${problem.type}"
    is Problem.Threat -> "threat:${problem.foe}"
}

/** The problem a headline row's button fixes: the first open type, the first gap, the first foe with no answer (else one). */
fun headlineProblem(a: TeamAnalysis, tab: TeamTab): Problem? = when (tab) {
    TeamTab.DEFENSE -> a.defense?.open?.firstOrNull()?.let { Problem.OpenType(it.type) }
    TeamTab.OFFENSE -> a.offense?.takeIf { it.attacks }?.gaps?.firstOrNull()?.let { Problem.Gap(it.type) }
    TeamTab.THREATS -> a.threats?.rows?.firstOrNull { it.level != ThreatLevel.HANDLED }?.let { threatProblem(it) }
    else -> null
}

fun threatProblem(r: ThreatRow) = Problem.Threat(r.foe, r.species.name, r.answers)
