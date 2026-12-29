package app.pokihelp.core.crash

import java.io.File
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneOffset

/** The largest crash log kept, in UTF-8 bytes: room for a deep stack trace with its causes. */
const val CRASH_LOG_MAX_BYTES = 64 * 1024

/** How many crash logs stay on the phone; a new one removes the oldest. */
const val CRASH_LOGS_KEPT = 3

/** Where a crash happened: the app and phone facts a bug report needs, nothing personal. */
data class CrashFacts(val atMs: Long, val appVersion: String, val androidVersion: String, val sdk: Int, val device: String, val thread: String)

/**
 * The log text: a short header (time in UTC, app version, Android version, phone model, thread) and [stack], the stack trace
 * with its causes. Cut to [CRASH_LOG_MAX_BYTES] in UTF-8, never inside a character, and then says it was cut.
 */
fun crashLogText(facts: CrashFacts, stack: String): String {
    val header = buildString {
        appendLine("Crash log")
        appendLine("Time: ${Instant.ofEpochMilli(facts.atMs).atOffset(ZoneOffset.UTC).withNano(0)}")
        appendLine("App version: ${facts.appVersion}")
        appendLine("Android: ${facts.androidVersion} (API ${facts.sdk})")
        appendLine("Device: ${facts.device}")
        appendLine("Thread: ${facts.thread}")
        appendLine()
    }
    val full = header + stack.trimEnd() + "\n"
    if (full.toByteArray(Charsets.UTF_8).size <= CRASH_LOG_MAX_BYTES) return full
    val cutNote = "\n… cut at ${CRASH_LOG_MAX_BYTES / 1024} KB\n"
    return cutToBytes(full, CRASH_LOG_MAX_BYTES - cutNote.toByteArray(Charsets.UTF_8).size).trimEnd() + cutNote
}

/** The longest start of [s] that fits [maxBytes] in UTF-8, never splitting a character or a surrogate pair. */
internal fun cutToBytes(s: String, maxBytes: Int): String {
    var bytes = 0
    var i = 0
    while (i < s.length) {
        val cp = s.codePointAt(i)
        val n = when { cp < 0x80 -> 1; cp < 0x800 -> 2; cp < 0x10000 -> 3; else -> 4 }
        if (bytes + n > maxBytes) break
        bytes += n
        i += Character.charCount(cp)
    }
    return s.substring(0, i)
}

/** One saved crash log: [name] is its file name, [atMs] when it happened. */
data class CrashLog(val name: String, val atMs: Long, val text: String)

/**
 * The crash logs on the phone: one file per crash in [dir] (the app's no-backup storage, so a log never leaves the phone in a
 * cloud backup either), at most [CRASH_LOGS_KEPT], and a marker for the newest one the pop-up already showed. Nothing here
 * sends anything. Every call is a small file operation: run it off the main thread, except [write], which the crash handler
 * calls on the crashing thread. Never throws.
 */
class CrashLogStore(private val dir: File) {
    private val seenFile get() = File(dir, SEEN)

    /** Saves [text] as the log of a crash at [atMs] and removes the oldest past [CRASH_LOGS_KEPT]. */
    fun write(text: String, atMs: Long): Boolean = runCatching {
        dir.mkdirs()
        File(dir, "$PREFIX$atMs$SUFFIX").writeText(text, Charsets.UTF_8)
        logs().drop(CRASH_LOGS_KEPT).forEach { it.delete() }
        true
    }.getOrDefault(false)

    /** The newest log, or null when there is none. */
    fun latest(): CrashLog? = logs().firstOrNull()?.let(::read)

    /** The newest log while the pop-up has not shown it yet; null otherwise. */
    fun unseen(): CrashLog? {
        val newest = logs().firstOrNull() ?: return null
        val seen = runCatching { seenFile.takeIf { it.exists() }?.readText()?.trim() }.getOrNull()
        return if (newest.name == seen) null else read(newest)
    }

    /** The pop-up showed [log]: it does not show again for it. */
    fun markSeen(log: CrashLog) {
        runCatching { dir.mkdirs(); seenFile.writeText(log.name) }
    }

    /** Removes every log (Settings › About › Last crash › Clear). */
    fun clear() {
        runCatching { dir.listFiles()?.forEach { it.delete() } }
    }

    /** The log files, newest first. */
    private fun logs(): List<File> = runCatching {
        dir.listFiles { f -> f.isFile && atOf(f.name) != null }.orEmpty().sortedByDescending { atOf(it.name) }
    }.getOrDefault(emptyList())

    private fun read(f: File): CrashLog? = runCatching { CrashLog(f.name, atOf(f.name)!!, f.readText(Charsets.UTF_8)) }.getOrNull()

    private companion object {
        const val PREFIX = "crash-"
        const val SUFFIX = ".txt"
        const val SEEN = "seen.txt"
        fun atOf(name: String): Long? = name.takeIf { it.startsWith(PREFIX) && it.endsWith(SUFFIX) }?.removePrefix(PREFIX)?.removeSuffix(SUFFIX)?.toLongOrNull()
    }
}

/** The longest a prefilled issue link gets: GitHub refuses much longer ones, so a long log is trimmed to fit. */
internal const val CRASH_ISSUE_URL_MAX = 7_000

/** Ends a trimmed log in the issue body. */
const val CRASH_LOG_TRIMMED = "… trimmed to fit the link. The whole log is in Settings, About, Last crash: Copy, then paste it here."

/**
 * A new GitHub issue at [issuesUrl] for [log]: the title names the exception's class only, and the body holds a question
 * and the log, trimmed line by line from the end when the link would pass [maxLength]. The person reads it and sends it in
 * the browser; nothing goes out before that.
 */
fun crashIssueUrl(issuesUrl: String, log: String, maxLength: Int = CRASH_ISSUE_URL_MAX): String {
    val title = "[Crash] " + exceptionClass(log)
    return urlWithLog(log, maxLength) { shown ->
        "$issuesUrl?title=${enc(title)}&body=${enc("**What were you doing when the app closed?**\n\n\n---\n```\n$shown\n```")}"
    }
}

/** The link [url] makes of [log], trimmed line by line from the end when it would pass [maxLength]. */
fun urlWithLog(log: String, maxLength: Int = CRASH_ISSUE_URL_MAX, url: (shown: String) -> String): String {
    fun url(lines: List<String>, trimmed: Boolean) = url(lines.joinToString("\n") + if (trimmed) "\n$CRASH_LOG_TRIMMED" else "")
    val lines = log.trimEnd().lines()
    url(lines, trimmed = false).let { if (it.length <= maxLength) return it }
    // Halve, then step: a 64 KB log needs a few tries, not hundreds.
    var keep = lines.size
    while (keep > 0 && url(lines.take(keep), trimmed = true).length > maxLength) keep = if (keep > 64) keep / 2 else keep - 1
    return url(lines.take(keep), trimmed = true)
}

/** "IllegalStateException" from the log's first stack line, or "App closed" when the log has none. */
internal fun exceptionClass(log: String): String {
    val first = log.lines().dropWhile { it.isNotBlank() }.firstOrNull { it.isNotBlank() }?.substringBefore(':')?.trim()
    return first?.substringAfterLast('.')?.takeIf { it.isNotEmpty() && it.all { c -> c.isLetterOrDigit() || c == '$' || c == '_' } } ?: "App closed"
}

// URLEncoder writes spaces as "+", which GitHub would show literally in the body.
private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
