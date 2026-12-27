package app.pokihelp.core.domain.brain

/**
 * Part maximums: Doubles, Singles (owner 2026-12-26 "terrible suggestions": the score is led by how the team does against the meta).
 * Meta threats, Top teams, Disruption, Turn-1 support and Intimidate read the top threats; together with the meta-weighted type
 * balance they are about two thirds of a Doubles score. Each column sums to 100; Mega Evolution is a penalty only; Redirection
 * counts inside Turn-1 support. Top teams needs real meta teams; with none its points go to the rest, as Meta threats' do with no threats.
 */
private val PART_MAX: Map<Part, Pair<Double, Double>> = mapOf(
    Part.THREATS to (26.0 to 32.0), Part.META_TEAMS to (10.0 to 0.0), Part.SPEED_CONTROL to (8.0 to 6.0), Part.TYPE_BALANCE to (12.0 to 16.0),
    Part.COVERAGE to (5.0 to 14.0), Part.POWER to (5.0 to 20.0), Part.DISRUPTION to (12.0 to 2.0), Part.FAKE_OUT to (4.0 to 0.0),
    Part.INTIMIDATE to (5.0 to 2.0), Part.REDIRECTION to (0.0 to 0.0), Part.PROTECT to (3.0 to 2.0), Part.SPREAD to (2.0 to 0.0),
    Part.FIELD to (4.0 to 4.0), Part.WIN_CONDITION to (4.0 to 2.0), Part.MEGA to (0.0 to 0.0),
)

/**
 * A part's maximum. With no scored threats, Meta threats and Top teams are 0; with no meta teams, Top teams is 0; the parts left
 * scale up to fill 100.
 */
fun partMax(part: Part, doubles: Boolean, hasThreats: Boolean, hasTeams: Boolean = hasThreats): Double {
    fun raw(p: Part) = PART_MAX.getValue(p).let { if (doubles) it.first else it.second }
    val off = buildSet {
        if (!hasThreats) { add(Part.THREATS); add(Part.META_TEAMS) }
        if (!hasTeams) add(Part.META_TEAMS)
    }
    if (part in off) return 0.0
    val gone = off.sumOf { raw(it) }
    return raw(part) * 100.0 / (100.0 - gone)
}

/** Threat answer level: 0 answers 0, under 2 answers 0.6, 2 or more 1.0 (5.4, also bring sets in 5.12). */
fun answerLevel(answers: Double): Double = when {
    answers <= 0.0 -> 0.0
    answers < 2.0 -> 0.6
    else -> 1.0
}

/** How many threats are scored: the top 20 by usage, as Fits my team's default foes and the live sets the app loads. */
const val SCORED_THREATS = 20

/** The weight of threat [k] of [n] (0 = most used): 1 for the top one down to 0.5 for the last, by rank only (no made-up shares). */
fun threatWeight(k: Int, n: Int): Double = if (n <= 1) 1.0 else 1.0 - 0.5 * k / (n - 1)

/** Grade for a full team; null below six members. */
fun gradeOf(total: Double, filled: Int): Grade? = if (filled < 6) null else Grade.entries.first { total >= it.min }
