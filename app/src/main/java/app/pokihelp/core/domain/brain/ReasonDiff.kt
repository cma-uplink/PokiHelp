package app.pokihelp.core.domain.brain

/**
 * Why [after] differs from [before] (spec 5.5), per part: new reasons with positive points; negative reasons that are gone,
 * as GOOD "Fixes: …"; new negative reasons. Biggest |points| first, [limit] kept. Powers suggestion and swap reasons,
 * Best 6 member reasons and the version diff.
 */
fun diffReasons(before: TeamScore, after: TeamScore, limit: Int = 3): List<Reason> = Part.entries.flatMap { part ->
    val was = before.parts.firstOrNull { it.part == part }?.reasons.orEmpty()
    val now = after.parts.firstOrNull { it.part == part }?.reasons.orEmpty()
    val wasKeys = was.mapTo(HashSet()) { it.key }
    val nowKeys = now.mapTo(HashSet()) { it.key }
    now.filter { it.key !in wasKeys && it.points != 0.0 } +
        was.filter { it.points < 0 && it.key !in nowKeys }.map { Reason(it.key, "Fixes: ${it.text}", -it.points, Tone.GOOD) }
}.sortedByDescending { kotlin.math.abs(it.points) }.take(limit)
