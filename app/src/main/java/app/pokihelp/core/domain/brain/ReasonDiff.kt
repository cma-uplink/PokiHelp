package app.pokihelp.core.domain.brain

/**
 * Why [after] differs from [before] (spec 5.5), per part, always read as before → after: new reasons with points; a
 * negative reason whose level changed ("weak:Ice:2.0" → "weak:Ice:1.0") as one line "Ice: 3 weak · 1 resist → 3 weak · 2 resist";
 * a negative reason that is gone as "No Fake Out → fixed"; new negative reasons as they are. Biggest |points| first,
 * [limit] kept. Powers suggestion and swap reasons, Best 6 member reasons and the version diff.
 */
fun diffReasons(before: TeamScore, after: TeamScore, limit: Int = 3): List<Reason> = Part.entries.flatMap { part ->
    val was = before.parts.firstOrNull { it.part == part }?.reasons.orEmpty()
    val now = after.parts.firstOrNull { it.part == part }?.reasons.orEmpty()
    val wasKeys = was.mapTo(HashSet()) { it.key }
    val nowKeys = now.mapTo(HashSet()) { it.key }
    val added = now.filter { it.key !in wasKeys && it.points != 0.0 }.toMutableList()
    val gone = was.filter { it.points < 0 && it.key !in nowKeys }
    gone.map { old ->
        val new = family(old.key)?.let { f -> added.firstOrNull { family(it.key) == f } }
        if (new == null) Reason(old.key, "${old.text.dotted()} → fixed", -old.points, Tone.GOOD)
        else {
            added -= new
            val delta = new.points - old.points
            Reason(new.key, beforeAfter(old.text, new.text), delta, if (delta > 0) Tone.GOOD else new.tone)
        }
    } + added.map { if (it.key.startsWith("weak:")) it.copy(text = it.text.dotted()) else it } // type lines read alike everywhere
}.sortedByDescending { kotlin.math.abs(it.points) }.take(limit)

/** "weak:Ice" for "weak:Ice:2.0": only keys that end in a level (a number, "n/m", "ok") pair up, never two members' facts. */
private fun family(key: String): String? {
    val cut = key.lastIndexOf(':')
    if (cut <= 0) return null
    val level = key.substring(cut + 1)
    return if (level == "ok" || level.matches(Regex("[0-9./]+"))) key.substring(0, cut) else null
}

/** "Ice: 3 weak, 1 resist" + "Ice: 3 weak, 2 resist" → "Ice: 3 weak · 1 resist → 3 weak · 2 resist"; other pairs keep both texts. */
internal fun beforeAfter(old: String, new: String): String {
    val head = old.substringBefore(": ", "")
    return if (head.isNotEmpty() && new.startsWith("$head: ")) "$head: ${old.removePrefix("$head: ").dotted()} → ${new.removePrefix("$head: ").dotted()}"
    else "${old.dotted()} → ${new.dotted()}"
}

/** Count lists read lighter with middle dots: "3 weak, 1 resist" → "3 weak · 1 resist" (names in brackets keep their commas). */
private fun String.dotted(): String {
    val open = indexOf(" (")
    val dotted = if (open < 0) replace(", ", " · ") else substring(0, open).replace(", ", " · ") + substring(open)
    return dotted.replace(COUNT_WORD, "$1\u00A0$2") // "1 resist" never splits across lines
}

private val COUNT_WORD = Regex("(\\d) (weak|resist|immune)")
