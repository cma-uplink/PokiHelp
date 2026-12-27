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

/**
 * The search's threats: Best 6, Build around a Pokémon and Improve team weigh their candidates against the top 20 first, then score
 * only the leaders against the user's whole Top N ([BrainContext.topN]). Also the default Top N (TEAM_FOE_COUNT_DEFAULT).
 */
const val SCORED_THREATS = 20

/** A threat's weight halves every this many usage ranks ([threatWeight]). */
const val THREAT_WEIGHT_HALF_LIFE = 12.0

/**
 * The weight of the threat at usage place [k] (0 = most used): w(k) = 0.5^(k / 12), by rank only (live ranks carry no shares). #1
 * weighs 1, #13 0.5, #25 0.25, #50 0.06; the same for every Top N, so a longer list only adds rarer threats with small weights. Ranks
 * 41-50 together weigh about a tenth of ranks 1-10, close to how usage itself falls away down the ladder. Every part that reads the
 * threats divides by the weights' sum, so the 0-100 scale holds at Top 10 and at Top 50.
 */
fun threatWeight(k: Int): Double = Math.pow(0.5, k / THREAT_WEIGHT_HALF_LIFE)

/** Grade for a full team; null below six members. */
fun gradeOf(total: Double, filled: Int): Grade? = if (filled < 6) null else Grade.entries.first { total >= it.min }
