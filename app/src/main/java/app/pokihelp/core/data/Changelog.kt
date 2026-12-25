package app.pokihelp.core.data

/** The bundled copy of CHANGELOG.md: app/build.gradle.kts copies it into the generated assets at build time. */
const val CHANGELOG_ASSET = "changelog.md"

/** One "## x.y.z" section of the changelog: its version and its bullet lines, in file order. */
data class Release(val version: String, val lines: List<String>)

private val versionHeader = Regex("""^##\s+(\d+(?:\.\d+)+)\b.*""")
private val bullet = Regex("""^[-*]\s*(.*)$""")

/**
 * The releases of a changelog, newest first as the file lists them. A "## " heading whose first word is a version starts a
 * release; "- " or "* " lines are its notes, and an indented line goes on the end of the note above it. Anything else (the
 * title, intro text, a heading that isn't a version and the notes under it) is left out.
 */
fun parseChangelog(text: String): List<Release> {
    val releases = mutableListOf<Release>()
    var version: String? = null
    val lines = mutableListOf<String>()
    var open = false // the last line was a note, so an indented line continues it
    fun close() {
        version?.let { v -> releases += Release(v, lines.filter { it.isNotBlank() }) }
        lines.clear()
    }
    for (raw in text.lines()) {
        val line = raw.trimEnd('\r', ' ', '\t')
        when {
            line.startsWith("#") -> {
                close()
                version = versionHeader.matchEntire(line)?.groupValues?.get(1)
                open = false
            }
            version == null -> Unit
            bullet.matches(line) -> { lines += bullet.matchEntire(line)!!.groupValues[1].trim(); open = true }
            open && line.isNotBlank() && raw.first().isWhitespace() -> lines[lines.lastIndex] = (lines.last() + " " + line.trim()).trim()
            else -> open = false
        }
    }
    close()
    return releases
}

/** This version's notes (the newest when it has none) and every release after it. */
fun notesFor(releases: List<Release>, current: String): Pair<Release?, List<Release>> {
    val i = releases.indexOfFirst { it.version == current }.takeIf { it >= 0 } ?: 0
    return releases.getOrNull(i) to releases.drop(i + 1)
}

private fun versionParts(v: String): List<Int>? = v.split(".").map { it.toIntOrNull() ?: return null }

/** Whether [a] is a later version than [b], number by number; false when either isn't a version. */
fun isNewerVersion(a: String, b: String): Boolean {
    val x = versionParts(a) ?: return false
    val y = versionParts(b) ?: return false
    for (i in 0 until maxOf(x.size, y.size)) {
        val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }
        if (d != 0) return d > 0
    }
    return false
}

/** The version name of a versionCode built as major × 10000 + minor × 100 + patch (see app/build.gradle.kts). */
fun versionNameOf(code: Int): String = "${code / 10000}.${code / 100 % 100}.${code % 100}"

/**
 * What to store as the last version whose notes were seen, at app start, or null to leave it. A first install counts this
 * version as seen (no dot). An update from a version before the bell existed stores that earlier version, so the dot shows
 * until the sheet is opened, also after a restart.
 */
fun whatsNewSeenAtStart(seen: String?, current: String, previousCode: Int?): String? {
    if (seen != null) return null
    val previous = previousCode?.let(::versionNameOf) ?: return current
    return if (isNewerVersion(current, previous)) previous else current
}

/** The bell's dot: this version is newer than the last one seen. Null (not read yet) never shows it. */
fun whatsNewDot(current: String, seen: String?): Boolean = seen != null && isNewerVersion(current, seen)
