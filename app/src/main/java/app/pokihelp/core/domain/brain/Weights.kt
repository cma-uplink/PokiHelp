package app.pokihelp.core.domain.brain

/**
 * Part maximums: Doubles, Singles (owner 2026-12-26 "terrible suggestions": the score is led by how the team does against the meta).
 * Meta threats, Top teams, Disruption, Turn-1 support and Intimidate read the top threats; together with the meta-weighted type
 * balance they are about two thirds of a Doubles score. Each column sums to 100; Mega Evolution is a penalty only; Redirection
 * counts inside Turn-1 support. Top teams needs real meta teams; with none its points go to the rest, as Meta threats' do with no threats.
 * Switch-ins (pivot spec 2, 2026-12-27) took a third of the type-balance weight (swept on ScoreCalibrationTest at Top 10, 20 and 50): a weak spot that a teammate switches into safely is no
 * hole. Without the switch-in model (a stub brain) its points go back to Type balance.
 * Pair play (pair judge 2026-12-28) took 4 points from Top teams, 2 from Turn-1 support and 2 from Spread moves, which the played leads
 * now measure. Swept on ScoreCalibrationTest, top teams' mean minus random usage teams' (Pair play at 0 to 12, half of it always from
 * Top teams; before it 10.7, 12.2 and 12.1):
 *
 *     Pair play     0      4      6      8     10     12
 *     Top 10    10.73  10.90  10.99  11.07  11.12  11.17
 *     Top 20    12.20  12.37  12.46  12.55  12.60  12.65
 *     Top 50    12.05  12.23  12.31  12.40  12.45  12.50
 *
 * Every weight separates them at least as well as before. 8, not more: past it each step gains less, Turn-1 support is left with a point
 * or none, fewer top teams reach A at Top 20 (44, then 40), and more of the score is what the searches can only estimate.
 */
private val PART_MAX: Map<Part, Pair<Double, Double>> = mapOf(
    Part.THREATS to (26.0 to 32.0), Part.META_TEAMS to (6.0 to 0.0), Part.PAIR_PLAY to (8.0 to 0.0), Part.SPEED_CONTROL to (8.0 to 6.0), Part.TYPE_BALANCE to (8.0 to 11.0),
    Part.SWITCH_INS to (4.0 to 5.0),
    Part.COVERAGE to (5.0 to 14.0), Part.POWER to (5.0 to 20.0), Part.DISRUPTION to (12.0 to 2.0), Part.FAKE_OUT to (2.0 to 0.0),
    Part.INTIMIDATE to (5.0 to 2.0), Part.REDIRECTION to (0.0 to 0.0), Part.PROTECT to (3.0 to 2.0), Part.SPREAD to (0.0 to 0.0),
    Part.FIELD to (4.0 to 4.0), Part.WIN_CONDITION to (4.0 to 2.0), Part.MEGA to (0.0 to 0.0),
)

/**
 * The mean lead value that earns all of Pair play: what the best of the 69 bundled top-4 teams reaches (0.80; their median is 0.71, random
 * usage teams' 0.64). An even lead is 0.5, so reading the value as a share would cost every real team points for nothing.
 */
internal const val PAIR_FULL = 0.8

/**
 * A part's maximum. With no scored threats, Meta threats, Top teams and Pair play are 0; with no meta teams, the last two; the parts left
 * scale up to fill 100.
 */
fun partMax(part: Part, doubles: Boolean, hasThreats: Boolean, hasTeams: Boolean = hasThreats, hasSwitches: Boolean = hasThreats): Double {
    fun base(p: Part) = PART_MAX.getValue(p).let { if (doubles) it.first else it.second }
    fun raw(p: Part) = when {
        hasSwitches -> base(p)
        p == Part.SWITCH_INS -> 0.0
        p == Part.TYPE_BALANCE -> base(p) + base(Part.SWITCH_INS)
        else -> base(p)
    }
    val off = buildSet {
        if (!hasThreats) add(Part.THREATS)
        if (!hasThreats || !hasTeams) { add(Part.META_TEAMS); add(Part.PAIR_PLAY) }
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

/**
 * The Top teams match value (0..1) an S team needs: the median of the bundled Reg M-D top-4 tournament teams against the twelve meta
 * teams (0.842 on 2026-12-27; random top-60 usage teams 0.735). With it S means "does at least as well as a real top team".
 */
const val S_META_PROOF = 0.84

/**
 * The one grade function (coordinator 2026-12-27: every surface shows the grade the Summary shows): null below six members, else the
 * band of [total] as it is shown, rounded to a whole number; an S needs [metaProof] (the Top teams part's points / max) of at least [S_META_PROOF], else it stops at A. Null
 * [metaProof]: the score has no Top teams part (Singles, no meta teams), so the bands alone decide. Screens never call this with a
 * total alone: they show [TeamScore.grade], or a grade the brain worked out for the team they show.
 */
fun gradeOf(total: Double, filled: Int, metaProof: Double?): Grade? {
    if (filled < 6) return null
    val g = Grade.entries.first { Math.round(total) >= it.min }
    return if (g == Grade.S && metaProof != null && metaProof < S_META_PROOF) Grade.A else g
}

/** [gradeOf] for a score's own parts: its Top teams part gives the meta-proof value. */
fun gradeOf(total: Double, filled: Int, parts: List<PartScore>): Grade? =
    gradeOf(total, filled, parts.firstOrNull { it.part == Part.META_TEAMS && it.max > 0 }?.let { it.points / it.max })
