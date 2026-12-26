package app.pokihelp.feature.datastatus

import app.pokihelp.core.data.meta.LIVE_FRESH_MS
import app.pokihelp.core.data.meta.LIVE_USABLE_MS
import app.pokihelp.core.data.meta.LiveCacheInfo
import app.pokihelp.core.data.meta.MetaFileOrigin
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.TeamListFile
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.pro.monthText
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val MINUTE_MS = 60_000L
private const val HOUR_MS = 60 * MINUTE_MS
private const val DAY_MS = 24 * HOUR_MS

/**
 * How long ago [at] was, seen at [now]: "just now", "5 min ago", "3 h ago", "yesterday", "4 days ago", then the date ("12 Nov",
 * with the year when it is not this year's). A time ahead of the clock (the clock went back) reads "just now".
 */
fun ageText(at: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val mins = (now - at).coerceAtLeast(0) / MINUTE_MS
    val then = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return when {
        mins < 1 -> "just now"
        mins < 60 -> "$mins min ago"
        mins < 24 * 60 -> "${mins / 60} h ago"
        mins < 48 * 60 || then == today.minusDays(1) -> "yesterday"
        mins < 7 * 24 * 60 -> "${mins / (24 * 60)} days ago"
        then.year == today.year -> then.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))
        else -> then.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
    }
}

/** A wait in words, rounded up so it never says "0": "in 1 min", "in 25 min", "in 3 h", "in 1 day". */
fun waitText(ms: Long): String {
    val mins = ((ms.coerceAtLeast(0) + MINUTE_MS - 1) / MINUTE_MS).coerceAtLeast(1)
    return when {
        mins < 60 -> "in $mins min"
        mins < 24 * 60 -> "in ${(mins + 59) / 60} h"
        else -> "in ${(mins + 24 * 60 - 1) / (24 * 60)} ${if (mins <= 24 * 60) "day" else "days"}"
    }
}

/**
 * Whether Retry may ask for the live ladder now, under the load limits the app already keeps (BattleDataSource): one rankings
 * fetch a day per format, and after a failure no request until the back-off ends. [Allowed] is the only state that sends.
 */
sealed interface LiveRetry {
    data object Allowed : LiveRetry
    /** Fetched under a day ago: the next fetch may go out in [waitMs]. */
    data class FetchedToday(val waitMs: Long) : LiveRetry
    /** The last request failed: the next may go out in [waitMs]. */
    data class BackingOff(val waitMs: Long) : LiveRetry
}

/** [LiveRetry] for a ladder fetched at [fetchedAt] (null: never) with the back-off ending at [backoffUntil] (null: none), at [now]. */
fun liveRetry(fetchedAt: Long?, backoffUntil: Long?, now: Long): LiveRetry {
    val age = fetchedAt?.let { now - it }
    if (age != null && age in 0 until LIVE_FRESH_MS) return LiveRetry.FetchedToday(LIVE_FRESH_MS - age)
    if (backoffUntil != null && backoffUntil > now) return LiveRetry.BackingOff(backoffUntil - now)
    return LiveRetry.Allowed
}

/** The note under a live row's Retry: why it is off, or null when it may send. */
fun liveRetryNote(r: LiveRetry): String? = when (r) {
    LiveRetry.Allowed -> null
    is LiveRetry.FetchedToday -> "Fetched once today. Next check ${waitText(r.waitMs)}."
    is LiveRetry.BackingOff -> "The last try failed. Next try ${waitText(r.waitMs)}."
}

/** How a live Retry ended, in words: the same line on Data status and on the Meta tab's notice. [gateAfter]: [liveRetry] once it ended. */
fun liveRetryResult(ok: Boolean, fetchedNow: Boolean, gateAfter: LiveRetry): String = when {
    ok && fetchedNow -> "Fetched just now."
    ok -> "Nothing new to fetch."
    else -> liveRetryNote(gateAfter)?.let { "Couldn't reach the live data. ${it.substringAfter(". ")}" } ?: "Couldn't reach the live data."
}

/** The badge on each source: a word with an icon, never colour alone. */
enum class SourceState(val word: String) {
    /** Fetched within its refresh time (the live ladder today, a file downloaded). */
    LIVE("Live"),
    /** A copy kept on the phone, older than its refresh time but still shown. */
    SAVED("Saved"),
    /** The copy built into the app. */
    BUILT_IN("Built in"),
    /** Too old to show; another source is shown instead. */
    OLD("Too old"),
    /** Nothing yet. */
    NONE("Not loaded"),
}

/** One source on the page: its [title], [state], and up to three plain [lines]. */
data class SourceStatus(val title: String, val state: SourceState, val lines: List<String>)

/** "22 Dec 2026" for an epoch ms (UTC, the day the site gives). */
private fun dayText(ms: Long): String = dateText(Instant.ofEpochMilli(ms).atOffset(ZoneOffset.UTC).toLocalDate().toString())

/**
 * The live ladder for one format: Live when fetched under a day ago, Saved when older but built under 7 days ago (still shown),
 * Too old past that, Not loaded when nothing is cached. Ranks only: the line never offers a share. [selected]: the app's format.
 * The app fetches only the selected format's ladder (on each start and when the format changes), so the other one says when
 * it loads.
 */
fun liveRankingsStatus(formatName: String, info: LiveCacheInfo?, now: Long, selected: Boolean = true): SourceStatus {
    val title = "Live rankings · $formatName"
    val fetched = info?.rankingsFetchedAt
    val built = info?.rankingsBuiltAt
    if (info == null || fetched == null) return SourceStatus(title, SourceState.NONE, if (selected) listOf("Nothing fetched yet. The Smogon file is shown until it arrives.") else notChosenLines(formatName))
    val fetchedLine = "Fetched ${ageText(fetched, now)}"
    if (built == null || now - built !in -HOUR_MS until LIVE_USABLE_MS) {
        return SourceStatus(title, SourceState.OLD, listOfNotNull(built?.let { "Built ${dayText(it)}, over 7 days ago" } ?: "The saved copy can't be read", fetchedLine, "The Smogon file is shown instead."))
    }
    val state = if (now - fetched in 0 until LIVE_FRESH_MS) SourceState.LIVE else SourceState.SAVED
    return SourceStatus(title, state, listOf("Built ${dayText(built)} · $fetchedLine", "Ranks only, no usage percentages"))
}

/** Why the other format's ladder is not loaded, and when it is. */
internal fun notChosenLines(formatName: String) =
    listOf("Loads when you choose $formatName as the format, or now with Try again.", "Until then $formatName uses the Smogon file.")

/** The live sets cache for one format: each species' sets are fetched when a screen opens it, kept a day. */
fun liveSetsStatus(formatName: String, info: LiveCacheInfo?, now: Long): SourceStatus {
    val title = "Live sets · $formatName"
    val n = info?.setsCached ?: 0
    val newest = info?.setsNewestAt
    if (n == 0 || newest == null) return SourceStatus(title, SourceState.NONE, listOf("No sets saved yet.", LIVE_SETS_NOTE))
    val state = if (now - newest in 0 until LIVE_FRESH_MS) SourceState.LIVE else SourceState.SAVED
    return SourceStatus(title, state, listOf("Sets for $n Pokémon · newest ${ageText(newest, now)}", LIVE_SETS_NOTE))
}

/** How live sets load (the existing limits, said once). */
const val LIVE_SETS_NOTE = "Loaded when you open a Pokémon or a team: kept a day, at most 4 at once."

/** Downloaded (with its age) or built into the app, for one of our own files. */
private fun originLine(origin: MetaFileOrigin?, now: Long): String = when {
    origin?.downloaded == true -> "Downloaded" + (origin.savedAt?.let { " ${ageText(it, now)}" } ?: "")
    else -> "Built into this version of the app"
}

private fun originState(origin: MetaFileOrigin?): SourceState = if (origin?.downloaded == true) SourceState.LIVE else SourceState.BUILT_IN

/** The monthly Smogon usage file: its month for [doubles], and where the copy came from. */
fun smogonStatus(file: UsageFile?, origin: MetaFileOrigin?, doubles: Boolean, now: Long): SourceStatus {
    val title = "Smogon usage file"
    if (file == null) return SourceStatus(title, SourceState.NONE, listOf("Not loaded yet."))
    val f = if (doubles) file.doubles else file.singles
    val what = when {
        file.label == SAMPLE_LABEL -> "Sample numbers, not real usage"
        f == null -> "${file.label} · no ${if (doubles) "Doubles" else "Singles"} numbers"
        else -> "${file.label} · ${f.regulation} · ${monthText(f.month)}"
    }
    return SourceStatus(title, originState(origin), listOf(what, originLine(origin, now)))
}

/** Tournament teams: how many events, up to which day, and where the copy came from; the team lists' range when present. */
fun tournamentStatus(file: TournamentFile?, lists: TeamListFile?, origin: MetaFileOrigin?, now: Long): SourceStatus {
    val title = "Tournament teams"
    if (file == null) return SourceStatus(title, SourceState.NONE, listOf("Not loaded yet."))
    val events = file.tournaments.size
    val newest = file.tournaments.maxOfOrNull { it.date }
    val first = if (file.label == SAMPLE_LABEL) "Sample teams, not real results"
    else "${file.label} · $events ${if (events == 1) "event" else "events"}" + (newest?.let { " · up to ${dateText(it)}" } ?: "")
    val listLine = lists?.takeIf { it.events > 0 }?.let { "Team lists: ${it.events} ${if (it.events == 1) "event" else "events"}, ${dateText(it.from)} to ${dateText(it.to)}" }
    return SourceStatus(title, originState(origin), listOfNotNull(first, listLine, originLine(origin, now)))
}

/** The game data (Pokémon, moves, items, rules): its version and regulation, where it came from, and the last check. */
fun gameDataStatus(dataVersion: Long?, regulation: String?, downloadSavedAt: Long?, lastCheckAt: Long?, now: Long): SourceStatus {
    val title = "Game data"
    if (dataVersion == null) return SourceStatus(title, SourceState.NONE, listOf("Loading…"))
    return SourceStatus(
        title, if (downloadSavedAt != null) SourceState.LIVE else SourceState.BUILT_IN,
        listOfNotNull(
            "Version $dataVersion" + (regulation?.let { " · $it" } ?: ""),
            downloadSavedAt?.let { "Downloaded ${ageText(it, now)}" } ?: "Built into this version of the app",
            lastCheckAt?.let { "Last checked ${ageText(it, now)}" },
        ),
    )
}

/** When our own files (game data, usage, tournaments) were last checked: the newer of the two checks, in words. */
fun filesCheckedLine(gameCheck: Long?, metaCheck: Long?, now: Long): String = filesCheckedShort(gameCheck, metaCheck, now) + ". $AUTO_CHECK_NOTE"

/** Wave 3 item 8: the row's one line, "Checked 1 h ago" or "Not checked yet"; [AUTO_CHECK_NOTE] goes in the page's help. */
fun filesCheckedShort(gameCheck: Long?, metaCheck: Long?, now: Long): String =
    listOfNotNull(gameCheck, metaCheck).maxOrNull()?.let { "Checked ${ageText(it, now)}" } ?: "Not checked yet"

const val AUTO_CHECK_NOTE = "The app checks by itself every 6 hours."

/**
 * Wave 3 item 8: a source row's one status line, "Live · Fetched 6 min ago": the badge word, then the last part of the first
 * line (its age or month). The full lines open under it.
 */
fun sourceSummary(status: SourceStatus): String {
    val first = status.lines.firstOrNull()
    val tail = first?.takeIf { " · " in it }?.substringAfterLast(" · ")
    return if (tail == null) status.state.word else "${status.state.word} · $tail"
}

/** The badge's tone in the one status set: Live is good, Too old a problem, the rest neutral (a word, no glyph). */
fun sourceTone(state: SourceState): app.pokihelp.core.designsystem.components.StatusTone = when (state) {
    SourceState.LIVE -> app.pokihelp.core.designsystem.components.StatusTone.GOOD
    SourceState.OLD -> app.pokihelp.core.designsystem.components.StatusTone.BAD
    else -> app.pokihelp.core.designsystem.components.StatusTone.NEUTRAL
}
