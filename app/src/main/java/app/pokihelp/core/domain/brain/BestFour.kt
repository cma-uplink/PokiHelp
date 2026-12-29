package app.pokihelp.core.domain.brain

/** A member brought to under this share of the top teams is "Rarely brought". */
const val RARELY_BROUGHT = 0.15

/** Two fours this close in match value are equally good: both count as brought, so rounding never calls a member rare. */
private const val SAME_FOUR = 1e-6

/** Top teams: each member of the best four that loses to half of a team's members costs this share of that match. */
private const val LOSER_COST = 0.3

/** Pokémon in one fixed order, so a pair or a team gives the same result whatever order its slots are in. */
internal val BY_BUILD: Comparator<Member> = compareBy<Member> { it.id }.thenBy { it.slot.toString() }

/**
 * Every set of [size] places of [ms] a player could bring, in [order]. A Trick Room plan ([speedPlan]) never leaves its setters home:
 * without one the plan is gone. A team that plays both modes ([isDual]) brings two slow attackers
 * only with a Trick Room setter. The one rule for the Battle plan and for the Top teams and Pair play parts.
 */
internal fun bringSets(ms: List<Member>, size: Int, order: List<Int> = ms.indices.toList()): List<List<Int>> {
    val all = combinations(order, minOf(size, ms.size))
    if (isDual(ms)) return all.filter { set -> set.any { Role.TRICK_ROOM in ms[it].roles } || set.count { !ms[it].support && ms[it].slow } < 2 }.ifEmpty { all }
    if (ms.none { Role.TRICK_ROOM in it.roles } || speedPlan(ms) != SpeedPlan.TRICK_ROOM) return all
    return all.filter { set -> set.any { Role.TRICK_ROOM in ms[it].roles } }
}

/**
 * The pairs of [four] that could lead: never two Fake Out users (both want the same first turn), and on a Trick Room team ([trickRoom])
 * always a setter. A rule that would leave no pair is dropped.
 */
internal fun leadPairs(four: List<Member>, trickRoom: Boolean): List<List<Member>> {
    val all = combinations(four, minOf(LEAD_DOUBLES, four.size))
    val one = all.filter { p -> p.count { Role.FAKE_OUT in it.roles } < 2 }.ifEmpty { all }
    return if (!trickRoom) one else one.filter { p -> p.any { Role.TRICK_ROOM in it.roles } }.ifEmpty { one }
}

/** The best four of a team against one top team: [set] holds places in the team, [value] 0..1. */
internal class FourPick(val set: List<Int>, val value: Double, private val brought: Int) {
    /** Whether member [i] is in this four or in one as good as it. */
    fun brings(i: Int): Boolean = brought shr i and 1 == 1
}

/**
 * The best four of [ms] (or all of a smaller team) against a top team: each foe's [answerLevel], less [LOSER_COST] for each member of
 * the four that loses to half of theirs. Among equally good fours the one with the most answers, then [BY_BUILD] order, so the pick
 * never depends on the slots' order. Made once per team and asked about each top team. [hold]: only the fours "Play it as" allows.
 */
internal class Fours(private val ms: List<Member>, hold: RoleHold? = null) {
    private val sets = bringSets(ms, PICK_DOUBLES, ms.indices.sortedWith(compareBy(BY_BUILD) { ms[it] }))
        .let { all -> if (hold == null) all else hold.sets(all) { set -> set.map { ms[it] } } }.map { it.toIntArray() }

    /** [cells]: each member's duels as results (1 won, 0.5 tie, 0 lost), read by [MetaTeamRef.members]. */
    fun best(cells: List<DoubleArray>, team: MetaTeamRef): FourPick {
        val foes = team.members
        val heavy = BooleanArray(ms.size) { losesToHalf(cells[it], team) }
        val values = DoubleArray(sets.size)
        val answers = DoubleArray(sets.size)
        var top = 0.0
        for (n in sets.indices) {
            val set = sets[n]
            var v = 0.0
            for (j in foes) {
                var a = 0.0
                for (i in set) a += cells[i][j]
                v += answerLevel(a)
                answers[n] += a
            }
            values[n] = (v / foes.size - LOSER_COST * set.count { heavy[it] } / set.size).coerceAtLeast(0.0)
            top = maxOf(top, values[n])
        }
        var best = -1
        var brought = 0
        for (n in sets.indices) {
            if (values[n] < top - SAME_FOUR) continue
            for (i in sets[n]) brought = brought or (1 shl i)
            if (best < 0 || answers[n] > answers[best]) best = n
        }
        return FourPick(sets[best].sorted(), top, brought)
    }

    companion object {
        /** A member that loses to half of a team's members or more is a liability in that match. */
        fun losesToHalf(cells: DoubleArray, team: MetaTeamRef): Boolean = team.members.count { loses(cells[it]) } >= (team.members.size + 1) / 2
    }
}

/** How many of [picks] each member of [ms] is brought to, in [ms] order. */
internal fun broughtTo(ms: List<Member>, picks: List<FourPick>): IntArray = IntArray(ms.size) { i -> picks.count { it.brings(i) } }

/** "Rarely brought: Pelipper, 1 of 12 top teams" for [m], brought to [n] of [teams]; null at [RARELY_BROUGHT] or more. */
internal fun rareReason(m: Member, n: Int, teams: Int, points: Double = 0.0): Reason? =
    if (n.toDouble() / teams >= RARELY_BROUGHT) null else Reason("rare:${m.id}", "Rarely brought: ${m.name}, $n of $teams top teams", points, Tone.WARN)
