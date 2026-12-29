package app.pokihelp.core.data

/** The bundled copy of CHANGELOG.md: app/build.gradle.kts copies it into the generated assets at build time. */
const val CHANGELOG_ASSET = "changelog.md"

/** The notes under one "### New" heading of a release; [title] null for notes before any heading. */
data class NoteGroup(val title: String?, val lines: List<String>)

/** One "## x.y.z" section of the changelog: its version, its notes in groups, in file order, and its day (yyyy-MM-dd) when it has one. */
data class Release(val version: String, val groups: List<NoteGroup>, val date: String? = null) {
    /** Every note, without the groups. */
    val lines: List<String> get() = groups.flatMap { it.lines }
}

private val versionHeader = Regex("""^##\s+(\d+(?:\.\d+)+)\b(.*)""")
private val headerDay = Regex("""\b\d{4}-\d{2}-\d{2}\b""")
private val bullet = Regex("""^[-*]\s*(.*)$""")

/**
 * The releases of a changelog, newest first as the file lists them. A "## " heading whose first word is a version starts a
 * release, with its day when that is written after it or is a "### 2026-12-28" heading of its own (the release workflow wants
 * nothing but the version on the "## " line); "- " or "* " lines are its notes, "### New" starts a group of them, and an indented
 * line goes on the end of the note above it. Anything else (the title, intro text, a heading that isn't a version and the notes
 * under it) is left out.
 */
fun parseChangelog(text: String): List<Release> {
    val releases = mutableListOf<Release>()
    var version: String? = null
    var date: String? = null
    var title: String? = null
    val groups = mutableListOf<NoteGroup>()
    val lines = mutableListOf<String>()
    var open = false // the last line was a note, so an indented line continues it
    fun closeGroup() {
        lines.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.let { groups += NoteGroup(title, it) }
        lines.clear(); title = null; open = false
    }
    fun close() {
        closeGroup()
        version?.let { v -> releases += Release(v, groups.toList(), date) }
        groups.clear()
    }
    for (raw in text.lines()) {
        val line = raw.trimEnd('\r', ' ', '\t')
        when {
            line.startsWith("###") -> {
                closeGroup()
                val heading = line.trimStart('#').trim()
                if (headerDay.matches(heading)) date = heading else title = heading.ifEmpty { null }
            }
            line.startsWith("#") -> {
                close()
                val header = versionHeader.matchEntire(line)?.groupValues
                version = header?.get(1)
                date = header?.get(2)?.let { headerDay.find(it)?.value }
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

/** The [notes] a newer version came with (its text on GitHub), read as the changelog is; any heading in them starts a group. */
fun parseReleaseNotes(version: String, notes: String): Release =
    parseChangelog("## $version\n" + notes.lines().joinToString("\n") { if (it.startsWith("#")) "###" + it.trimStart('#') else it }).first()

/** [release]'s notes as changelog text, without the version line: [parseReleaseNotes] reads the same release from it. */
fun changelogText(release: Release): String = buildString {
    // Loose notes come first in a release, so they need no heading.
    release.date?.let { append("### ").append(it).append('\n') }
    for (g in release.groups) {
        g.title?.let { append("### ").append(it).append('\n') }
        g.lines.forEach { append("- ").append(it).append('\n') }
    }
}

/** This version's notes, null when the changelog has none, and every release before it. */
fun notesFor(releases: List<Release>, current: String): Pair<Release?, List<Release>> {
    val i = releases.indexOfFirst { it.version == current }
    return if (i >= 0) releases[i] to releases.drop(i + 1) else null to releases.filter { isNewerVersion(current, it.version) }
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
