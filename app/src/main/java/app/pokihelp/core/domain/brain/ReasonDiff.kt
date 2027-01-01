package app.pokihelp.core.domain.brain

/**
 * Why [after] differs from [before] (spec 5.5), per part, in short plain words (UI wave B31/A8): new reasons with points; a
 * negative reason that is gone as what was fixed ([fixedLine]: "Adds Fake Out", "Fixes: Poison weakness", "Answers Garchomp");
 * a negative reason whose level changed ("weak:Ice:2.0" → "weak:Ice:1.0") as one line ([levelLine]: "Ice: 2 resist now (was 1)");
 * new negative reasons as they are. Biggest |points| first, [limit] kept. Powers suggestion and swap reasons, Best 6 member
 * reasons and the version diff.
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
        if (new == null) Reason(old.key, fixedLine(old.key, old.text), -old.points, Tone.GOOD)
        else {
            added -= new
            val delta = new.points - old.points
            Reason(new.key, levelLine(new.key, old.text, new.text, delta > 0), delta, if (delta > 0) Tone.GOOD else new.tone)
        }
    } + added.map { if (it.key.startsWith("weak:")) it.copy(text = it.text.dotted()) else it } // type lines read alike everywhere
}.sortedByDescending { kotlin.math.abs(it.points) }.take(limit)

/** "weak:Ice" for "weak:Ice:2.0": only keys that end in a level (a number, "n/m", "ok") pair up, never two members' facts. */
private fun family(key: String): String? {
    if (key in NO_CONTROL) return "speed:none"
    val cut = key.lastIndexOf(':')
    if (cut <= 0) return null
    val level = key.substring(cut + 1)
    return if (level == "ok" || level.matches(Regex("[0-9./]+"))) key.substring(0, cut) else null
}

/** No Tailwind, Trick Room or the like, each time: what stands in for it changed, so none of these is "Adds speed control". */
private val NO_CONTROL = setOf("speed:none", "speed:fast", "speed:first")

/** Start of a "this gap is gone" line that has no shorter verb ("Fixes: only one spread move"). */
const val FIXES = "Fixes: "

/**
 * A gone negative reason as what the change fixed, in a few words: "No Fake Out" → "Adds Fake Out"; "No answer to Garchomp" or
 * "One answer to Garchomp: Salamence" → "Answers Garchomp"; "Poison: 1 weak" → "Fixes: Poison weakness"; "Only one spread move:
 * Electroweb (Regieleki)" → "Fixes: only one spread move"; "Only one way to control speed" → "Fixes: only one speed control".
 */
internal fun fixedLine(key: String, text: String): String {
    if (key.startsWith("threat:")) answeredName(text)?.let { return "New answer to $it" }
    if (key.startsWith("weak:")) return "$FIXES${text.substringBefore(':')} weakness"
    // Meta parts (2026-12-26) say what they now handle; disruption stays general, since only the move's own effect may be claimed.
    if (key.startsWith("disrupt:")) return "Adds a way to stop set-up"
    if (key.startsWith("win:")) return "Adds a win condition"
    if (key.startsWith("teams:") || key.startsWith("pair:")) return "Does better against " + teamWords(key.substringAfter(':').substringBeforeLast(':'))
    if (key.startsWith("planb:")) return "Your plan holds up better against Taunt"
    if (key.startsWith("rare:")) return "${FIXES}a rarely brought member"
    if (key.startsWith("protect:")) return "Adds another Pokémon with Protect"
    val head = text.substringBefore(": ")
    FIXED_WORDS[head]?.let { return it }
    if (head.startsWith("No super effective move")) return "Adds a s${head.removePrefix("No s")}"
    if (head.startsWith("No ")) return "Adds ${head.removePrefix("No ").substringBefore(", but ").substringBefore(", only its ").removeSuffix(" yet")}" // "No speed control, but 3 fast members"
    return FIXES + plainWords(head)
}

/** True for a [fixedLine]: it only says a gap is gone, which a gap's own title already says. */
fun isFixedLine(text: String): Boolean = text.startsWith(FIXES) || text.startsWith("Adds ") || text.startsWith("New answer to ")

/**
 * A negative reason whose level changed, as one short line. A type line names only the counts that moved, the first with "now":
 * "Ground: 2 weak, 1 resist" → "Ground: 3 weak, 1 resist" reads "Ground: 3 weak now (was 2)". A threat that got more answers reads
 * "Answers Garchomp"; anything else reads "Now: " and the new words ("Now: only 3 of 4 can Protect").
 */
internal fun levelLine(key: String, old: String, new: String, better: Boolean): String {
    if (key.startsWith("weak:")) {
        val was = counts(old)
        val now = counts(new)
        val moved = COUNT_KINDS.filter { (was[it] ?: 0) != (now[it] ?: 0) }
        if (moved.isNotEmpty()) {
            return "${new.substringBefore(": ")}: " + moved.mapIndexed { i, k -> "${now[k] ?: 0}\u00A0$k${if (i == 0) " now" else ""} (was ${was[k] ?: 0})" }.joinToString(" · ")
        }
    }
    if (key == "speed:fast") return "Now 3 fast members, still no speed control"
    if (key == "speed:first") return "Now attacks with priority, still no speed control"
    if (key == "speed:none") return "Now nothing that moves first and no speed control"
    if (key.startsWith("threat:") && better) answeredName(old)?.let { return "New answer to $it" }
    if ((key.startsWith("disrupt:") || key.startsWith("pair:")) && better) return fixedLine(key, old)
    // "only" would make a gain read as a loss.
    if (better && key.startsWith("speed:partial")) return "Better speed control"
    if (better && key.startsWith("protect:")) return "Now " + new.removePrefix("Only ")
    return "Now: " + plainWords(new.substringBefore(": "))
}

/** The score's words in their short form, lower-cased after a prefix unless they start with a name ("Only …" → "only …"). */
private fun plainWords(head: String): String {
    val plain = PLAIN_WORDS[head] ?: head
    return if (LOWER_STARTS.any { plain.startsWith(it) }) plain.replaceFirstChar { it.lowercase() } else plain
}

/** The threat a threat line is about: "No answer to X", "One answer to X: Y", "Few good answers to X: …". */
internal fun answeredName(text: String): String? = THREAT_LINE.matchEntire(text)?.groupValues?.get(1)

/** "3 weak, 1 resist (Levitate)" → weak 3, resist 1. */
private fun counts(text: String): Map<String, Int> = COUNT_ANY.findAll(text).associate { it.groupValues[2] to it.groupValues[1].toInt() }

private val THREAT_LINE = Regex("^(?:No answer to|One answer to|Few good answers to) (.+?)(?:: .*)?$")
private val COUNT_ANY = Regex("(\\d+)[ \u00A0](weak|resist|immune)")
private val COUNT_KINDS = listOf("weak", "resist", "immune")

/** What is gone, as what the change brings. */
private val FIXED_WORDS = mapOf("Only one way to control speed" to "Adds a second way to control Speed", "One speed setter, backed up by attacks that move first" to "Adds a second speed setter", "Only light speed control" to "Adds better speed control", "Only one spread move" to "Adds a second spread move")

/** A tournament team as a player says it: "3rd · Friday Fight Night 87" → "the 3rd-place team of Friday Fight Night 87". */
internal fun teamWords(name: String): String = PLACED.replace(name, "the $1-place team of $2")
private val PLACED = Regex("""^(\d+(?:st|nd|rd|th)) · (.+)$""")

/** Score words with a plainer short form. */
private val PLAIN_WORDS = mapOf("Only one way to control speed" to "Only one speed control")

/** First words that read lower-case after "Fixes: " or "Now: " (names, moves and Trick Room keep their capital). */
private val LOWER_STARTS = listOf("Only ", "Every ", "Nothing ", "Few ", "One ", "Sets ", "If ")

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
