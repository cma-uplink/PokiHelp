package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES

/** A member brought to under this share of the top teams is "Rarely brought". */
const val RARELY_BROUGHT = 0.15

/** Two fours this close in match value are equally good: both count as brought, so rounding never calls a member rare. */
private const val SAME_FOUR = 1e-6

/** How many likely leads a foe team is met with. */
internal const val FOE_LEADS = 2

private const val EPS = 1e-9

/** Pokémon in one fixed order, so a pair or a team gives the same result whatever order its slots are in. */
internal val BY_BUILD: Comparator<Member> = compareBy<Member> { it.id }.thenBy { it.slot.toString() }

/**
 * The played 2v2s, shared by every brain of the session as [DuelCache] is: a pair against a pair does not depend on the Top N, the
 * owned list or the teammates left out. Best 6's finalists share most of their members, so most of their plays are already here.
 * LRU-capped; cleared when the game data changes. Doubles only. [everyRow]: see [PairTable].
 */
class PairCache(private val cap: Int = PAIR_CACHE, private val everyRow: Boolean = false) {
    private data class Key(val a: Int, val b: Int, val c: Int, val d: Int, val stop: PlanStop)
    private class Model(val data: GameData, everyRow: Boolean) {
        val table = PairTable(data, everyRow = everyRow)
        val battle = PairBattle(data, table)
    }

    private var model: Model? = null // guarded by this
    private val map = object : LinkedHashMap<Key, PairOutcome>(1024, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, PairOutcome>) = size > cap
    }
    /** Lookups answered from the cache and battles played, for tests and timing probes. */
    @Volatile internal var hits = 0L
    @Volatile internal var plays = 0L

    private fun modelFor(data: GameData): Model = synchronized(this) {
        model?.takeIf { it.data === data } ?: Model(data, everyRow).also { map.clear(); model = it }
    }

    /** The one 2v2 model for [data], for what is not a plain result (turn lines, whether a Taunt lands). */
    internal fun battle(data: GameData): PairBattle = modelFor(data).battle

    /** [PairBattle.play] for two pairs, each put in [BY_BUILD] order first. */
    fun play(data: GameData, mine: List<Member>, foes: List<Member>, stop: PlanStop = PlanStop.NONE): PairOutcome {
        val m = modelFor(data)
        val a = mine.sortedWith(BY_BUILD)
        val b = foes.sortedWith(BY_BUILD)
        fun id(side: List<Member>, k: Int) = side.getOrNull(k)?.let { m.table.idOf(it.slot) } ?: -1
        val key = Key(id(a, 0), id(a, 1), id(b, 0), id(b, 1), stop)
        synchronized(this) { map[key]?.let { hits++; return it } }
        val out = m.battle.play(a, b, stop)
        synchronized(this) { plays++; if (model === m) map[key] = out }
        return out
    }

    internal fun size(): Int = synchronized(this) { map.size }
}

/** Room for about 100 different teams against twelve top teams: a few MB at most. */
internal const val PAIR_CACHE = 40_000

/** The best four of a team against one top team: [set] holds places in the team; [near]: every four as good as it, itself included. */
internal class FourPick(val set: List<Int>, val value: Double, val near: List<List<Int>>)

/**
 * The best four of [ms] (or all of a smaller team) against [team] by the Top teams part's rule: each foe's [answerLevel], less
 * [LOSER_COST] for each member of the four that loses to half of theirs. [cells]: each member's duels, read by [MetaTeamRef.members].
 * Among equally good fours the one that keeps a Trick Room team's setter, then the one with the most answers, then [BY_BUILD] order,
 * so the pick never depends on the slots' order.
 */
internal fun bestFour(ms: List<Member>, cells: List<DoubleArray>, team: MetaTeamRef): FourPick {
    val order = ms.indices.sortedWith(compareBy(BY_BUILD) { ms[it] })
    val sets = combinations(order, minOf(PICK_DOUBLES, ms.size))
    val heavy = (team.members.size + 1) / 2
    val losses = IntArray(ms.size) { i -> team.members.count { j -> cells[i].size > j && cells[i][j] == 0.0 } }
    val values = DoubleArray(sets.size) { n ->
        val set = sets[n]
        var v = 0.0
        for (j in team.members) { var a = 0.0; for (i in set) a += cells[i].getOrElse(j) { 0.0 }; v += answerLevel(a) }
        (v / team.members.size - LOSER_COST * set.count { losses[it] >= heavy } / set.size).coerceAtLeast(0.0)
    }
    val top = values.max()
    val near = sets.indices.filter { values[it] >= top - SAME_FOUR }
    val trickRoom = speedPlan(ms) == SpeedPlan.TRICK_ROOM
    fun keepsPlan(set: List<Int>) = !trickRoom || set.any { Role.TRICK_ROOM in ms[it].roles }
    fun answers(set: List<Int>) = set.sumOf { i -> team.members.sumOf { cells[i].getOrElse(it) { 0.0 } } }
    val best = near.sortedWith(compareBy({ !keepsPlan(sets[it]) }, { -answers(sets[it]) }, { it })).first()
    return FourPick(sets[best].sorted(), top, near.map { sets[it].sorted() })
}

/** Top teams: each member of the best four that loses to half of a team's members costs this share of that match. */
private const val LOSER_COST = 0.3

/**
 * What a lead is worth by its jobs and duels, before any battle is played: the one definition for the Battle plan and for a foe's likely
 * leads. [duels]: the pair's mean duel value against [opp]. Two Fake Out users share one turn-1 Fake Out, so the second is a wasted
 * slot; Fake Out counts only for the foes it makes flinch ([fakeOutWorth]).
 */
internal fun leadValue(lead: List<Member>, opp: List<Member>, duels: Double): Double {
    var v = duels * 4
    if (lead.count { Role.FAKE_OUT in it.roles } >= 2) v -= 3
    v += 2 * fakeOutWorth(lead, opp)
    if (lead.any { Role.TAILWIND in it.roles || Role.TRICK_ROOM in it.roles }) v += 2
    if (lead.any { Role.INTIMIDATE in it.roles }) v += 1
    if (lead.any { it.spreadMoves.isNotEmpty() }) v += 1
    if (lead.size == LEAD_DOUBLES) v -= 1.5 * ALL_TYPES.indices.count { t -> lead.all { it.takes[t] > 1.0 } }
    return v
}

/** One top team met by the best four: who comes, who leads, and how the lead does against that team's likely leads. */
internal class PairMatch(val team: MetaTeamRef, val four: List<Member>, val lead: List<Member>, val outcome: PairOutcome)

/**
 * How a team's pairs play together (pair judge 2026-12-28): against each top team ([teams], places in [proof]'s foes) its best four
 * ([bestFour], the Top teams part's own) sends the lead that does best in [PairBattle] against that team's likely leads.
 *
 * Foe leads come from [leadValue] alone, so nothing here depends on itself. No limit is a time: the same team gives the same number on
 * every phone. Plays come from [cache]; a lead is dropped only once it can't become the best. Doubles only; with no [teams] everything
 * is even.
 */
class PairPlay(
    private val data: GameData, private val proof: MetaProof?, private val teams: List<MetaTeamRef>, private val cache: PairCache = PairCache(),
    private val duels: DuelCache = DuelCache(),
) {
    /** What [value], [bringRates] and the reasons of one team read. */
    internal class Reading(val value: Double, val matches: List<PairMatch>, val brought: Map<String, Int>)

    private val readings = object : LinkedHashMap<List<TeamSlot>, Reading>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<List<TeamSlot>, Reading>) = size > READINGS
    }
    private val leads = HashMap<List<TeamSlot>, List<List<Member>>>() // guarded by itself

    /** The top teams' members, in [teams] order. */
    private val foeTeams: List<List<Member>> = if (proof == null) emptyList() else teams.map { t -> t.members.map { proof.foes[it] } }

    internal val teamCount: Int get() = foeTeams.size

    /**
     * The [RIVALS] Pokémon on the most top teams, one build each. A foe's likely leads are weighed by its duels with these alone: every
     * foe against every other would be about 5,000 duels before the first score.
     */
    private val rivals: List<Member> by lazy {
        val all = foeTeams.flatten()
        val count = all.groupingBy { it.id }.eachCount()
        all.distinctBy { it.id }.sortedWith(compareBy({ -count.getValue(it.id) }, { it.id })).take(RIVALS)
    }

    /**
     * The [FOE_LEADS] pairs [foes] most likely lead: the best by [leadValue] against the top teams. We have no record of real leads, so
     * screens call them "likely leads".
     */
    fun likelyLeads(foes: List<Member>): List<List<Member>> {
        if (foes.isEmpty()) return emptyList()
        val side = foes.sortedWith(BY_BUILD)
        val key = side.map { it.slot }
        synchronized(leads) { leads[key] }?.let { return it }
        val duel = side.associateWith { m ->
            val hampered = m.drawback?.inDuels == true && !drawbackLifted(m, side, true)
            if (rivals.isEmpty()) 0.0 else rivals.sumOf { duels.cells(data, m, it, true, hamper = hampered)[0] } / rivals.size
        }
        // The jobs are weighed over every top team: whom its Fake Out makes flinch differs from team to team.
        fun worth(pair: List<Member>): Double {
            val duels = pair.sumOf(duel::getValue) / pair.size
            return if (foeTeams.isEmpty()) leadValue(pair, emptyList(), duels) else foeTeams.sumOf { leadValue(pair, it, duels) } / foeTeams.size
        }
        val best = combinations(side, minOf(LEAD_DOUBLES, side.size)).map { it to worth(it) }
            .sortedByDescending { Math.round(it.second / EPS) }.take(FOE_LEADS).map { it.first }
        synchronized(leads) { if (leads.size >= READINGS) leads.clear(); leads[key] = best }
        return best
    }

    /**
     * The pair of [four] that does best against [foes]' likely leads, and how it does on average over them. Equal pairs go by
     * [leadValue]. With no foes the pair with the best jobs, at an even outcome.
     */
    fun bestLead(four: List<Member>, foes: List<Member>): Pair<List<Member>, PairOutcome> {
        val theirs = likelyLeads(foes)
        val pairs = combinations(four.sortedWith(BY_BUILD), minOf(LEAD_DOUBLES, four.size)).map { it to leadValue(it, foes, 0.0) }
            .sortedByDescending { it.second }.map { it.first }
        if (theirs.isEmpty() || pairs.isEmpty()) return pairs.firstOrNull().orEmpty() to EVEN
        // Every pair meets the likeliest lead; then the most promising goes on first, and one that can't catch it any more stops.
        val first = pairs.map { cache.play(data, it, theirs[0]) }
        var best = -1
        var bestValue = Double.NEGATIVE_INFINITY
        var bestOutcome = EVEN
        for (n in pairs.indices.sortedByDescending { first[it].value }) {
            val outcomes = arrayListOf(first[n])
            var sum = first[n].value
            for (t in 1 until theirs.size) {
                if ((sum + theirs.size - t) / theirs.size < bestValue - EPS) break
                outcomes += cache.play(data, pairs[n], theirs[t]).also { sum += it.value }
            }
            if (outcomes.size < theirs.size) continue
            val v = sum / theirs.size
            if (v > bestValue + EPS || v > bestValue - EPS && n < best) { best = n; bestValue = v; bestOutcome = mean(outcomes) }
        }
        return pairs[best] to bestOutcome
    }

    /** 0..1: the mean value of [team]'s best lead over the top teams; 0 for an empty team, even with no top teams. */
    fun value(team: List<Member>, checkCancel: () -> Unit = {}): Double = read(team, checkCancel).value

    /** Species id to the share of the top teams it is brought to; empty with no top teams. */
    fun bringRates(team: List<Member>, checkCancel: () -> Unit = {}): Map<String, Double> =
        if (teamCount == 0) emptyMap() else brought(team, checkCancel).mapValues { it.value.toDouble() / teamCount }

    /** "Rarely brought: Pelipper, 1 of 12 top teams" for each member under [RARELY_BROUGHT], in [team]'s order. */
    fun rarelyBrought(team: List<Member>, checkCancel: () -> Unit = {}): List<Reason> {
        if (teamCount == 0) return emptyList()
        val brought = brought(team, checkCancel)
        return team.filter { brought.getValue(it.id).toDouble() / teamCount < RARELY_BROUGHT }
            .map { Reason("rare:${it.id}", "Rarely brought: ${it.name}, ${brought.getValue(it.id)} of $teamCount top teams", 0.0, Tone.WARN) }
    }

    /** Everything about [team] at once, kept by its set of builds. A cancel through [checkCancel] keeps nothing. */
    internal fun read(team: List<Member>, checkCancel: () -> Unit = {}): Reading {
        val ms = team.sortedWith(BY_BUILD)
        val key = ms.map { it.slot }
        synchronized(readings) { readings[key] }?.let { return it }
        val matches = if (ms.isEmpty()) emptyList() else fours(ms).mapIndexed { t, pick ->
            checkCancel()
            val four = pick.set.map { ms[it] }
            val (lead, outcome) = bestLead(four, foeTeams[t])
            PairMatch(teams[t], four, lead, outcome)
        }
        val value = when { ms.isEmpty() -> 0.0; matches.isEmpty() -> EVEN.value; else -> matches.sumOf { it.outcome.value } / matches.size }
        return Reading(value, matches, brought(ms, checkCancel)).also { synchronized(readings) { readings[key] = it } }
    }

    /** The best four against each top team, places in [ms]. No battle is played. */
    private fun fours(ms: List<Member>): List<FourPick> {
        val p = proof ?: return emptyList()
        val trickRoom = ms.any { Role.TRICK_ROOM in it.roles }
        val cells = ms.map { p.cellsOn(it, ms, trickRoom) }
        return teams.map { bestFour(ms, cells, it) }
    }

    /** Species id to how many top teams it is brought to. Fours within a rounding error of the best all count. */
    private fun brought(team: List<Member>, checkCancel: () -> Unit): Map<String, Int> {
        if (team.isEmpty()) return emptyMap()
        checkCancel()
        val picks = fours(team)
        return team.withIndex().associate { (i, m) -> m.id to picks.count { p -> p.near.any { i in it } } }
    }

    /** [lead]'s mean outcome against [foes]' likely leads when [stopFor] says what stops it in each. */
    internal fun outcome(lead: List<Member>, foes: List<Member>, stopFor: (List<Member>) -> PlanStop): PairOutcome =
        likelyLeads(foes).map { cache.play(data, lead, it, stopFor(it)) }.let { if (it.isEmpty()) EVEN else mean(it) }

    /** The top team's members behind [ref]. */
    internal fun membersOf(ref: MetaTeamRef): List<Member> = foeTeams[teams.indexOf(ref)]

    /** Whether a Taunt from [foes] works on [setter] beside its partner in [lead]. */
    internal fun tauntLands(setter: Member, lead: List<Member>, foes: List<Member>): Boolean = cache.battle(data).tauntLands(setter, lead, foes)

    private fun mean(xs: List<PairOutcome>) =
        if (xs.size == 1) xs[0] else PairOutcome(xs.sumOf { it.value } / xs.size, xs.sumOf { it.myHp } / xs.size, xs.sumOf { it.foeHp } / xs.size, emptyList())

    private companion object {
        const val READINGS = 512
        const val RIVALS = 6
        val EVEN = PairOutcome(0.5, 1.0, 1.0, emptyList())
    }
}
