package app.pokihelp.core.domain.brain

/** Spec 5.4 part maximums: Doubles, Singles. Each column sums to 100; Mega Evolution is a penalty only. */
private val PART_MAX: Map<Part, Pair<Double, Double>> = mapOf(
    Part.TYPE_BALANCE to (18.0 to 22.0), Part.COVERAGE to (14.0 to 18.0), Part.THREATS to (16.0 to 20.0),
    Part.SPEED_CONTROL to (12.0 to 8.0), Part.FAKE_OUT to (5.0 to 0.0), Part.INTIMIDATE to (5.0 to 3.0),
    Part.REDIRECTION to (3.0 to 0.0), Part.PROTECT to (5.0 to 2.0), Part.SPREAD to (5.0 to 0.0), Part.FIELD to (7.0 to 7.0),
    Part.POWER to (10.0 to 20.0), Part.MEGA to (0.0 to 0.0),
)

/** A part's maximum; with no scored threats, Meta threats is 0 and the rest scale up to fill 100 (spec 5.4). */
fun partMax(part: Part, doubles: Boolean, hasThreats: Boolean): Double {
    fun raw(p: Part) = PART_MAX.getValue(p).let { if (doubles) it.first else it.second }
    if (hasThreats) return raw(part)
    if (part == Part.THREATS) return 0.0
    return raw(part) * 100.0 / (100.0 - raw(Part.THREATS))
}

/** Points lost per Mega Stone holder beyond the first. */
const val MEGA_PENALTY = 4.0

/** Threat answer level: 0 answers 0, under 2 answers 0.6, 2 or more 1.0 (5.4, also bring sets in 5.12). */
fun answerLevel(answers: Double): Double = when {
    answers <= 0.0 -> 0.0
    answers < 2.0 -> 0.6
    else -> 1.0
}

/** How many sample threats are scored (spec 4.3). */
const val SCORED_THREATS = 12

/** Grade for a full team; null below six members. */
fun gradeOf(total: Double, filled: Int): Grade? = if (filled < 6) null else Grade.entries.first { total >= it.min }
