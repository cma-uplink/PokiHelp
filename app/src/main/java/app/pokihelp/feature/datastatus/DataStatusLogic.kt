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
import app.pokihelp.core.data.sprites.SpriteProgress
import app.pokihelp.feature.settings.megabytes
import app.pokihelp.feature.settings.offlineStatus
import app.pokihelp.feature.settings.tenthsOfMegabytes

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

/** Under a live row's Try again while it is off: only when it may send again. */
fun liveRetryWait(r: LiveRetry): String? = when (r) {
    LiveRetry.Allowed -> null
    is LiveRetry.FetchedToday -> "Next check ${waitText(r.waitMs)}."
    is LiveRetry.BackingOff -> "Next try ${waitText(r.waitMs)}."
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

/**
 * One source on the page: its [title], its [state] and the [tail] after it ("3 h ago", "Nov 2026"). [facts] and [note] show once the row
 * is open: label and value, then a sentence.
 */
data class SourceStatus(val title: String, val state: SourceState, val tail: String? = null, val facts: List<Pair<String, String>> = emptyList(), val note: String? = null)

/** "22 Dec 2026" for an epoch ms (UTC, the day the site gives). */
private fun dayText(ms: Long): String = dateText(Instant.ofEpochMilli(ms).atOffset(ZoneOffset.UTC).toLocalDate().toString())

/** "28 Dec, 09:41", with the year when it is not this year's. */
fun dayAndTime(at: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val then = Instant.ofEpochMilli(at).atZone(zone)
    val year = if (then.year == Instant.ofEpochMilli(now).atZone(zone).year) "" else " yyyy"
    return then.format(DateTimeFormatter.ofPattern("d MMM$year, HH:mm", Locale.ENGLISH))
}

/** "40 KB", "1.2 MB": a file's size on the phone. */
fun sizeText(bytes: Long): String = if (bytes < 1_000_000) "${maxOf(1, (bytes + 512) / 1024)} KB" else tenthsOfMegabytes(bytes)

private fun facts(vararg f: Pair<String, String?>): List<Pair<String, String>> = f.mapNotNull { (k, v) -> v?.let { k to it } }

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
    if (info == null || fetched == null) return SourceStatus(
        title, SourceState.NONE, facts = facts("Used for" to RANKS_USE),
        note = if (selected) "Nothing fetched yet. The Smogon file is shown until it arrives." else notChosenNote(formatName),
    )
    val facts = facts("Used for" to RANKS_USE, "Built" to built?.let(::dayText), "Size" to info.rankingsBytes?.let(::sizeText), "Newest" to dayAndTime(fetched, now))
    if (built == null || now - built !in -HOUR_MS until LIVE_USABLE_MS) {
        val why = if (built != null) "Built over 7 days ago." else "The saved copy can't be read."
        return SourceStatus(title, SourceState.OLD, built?.let(::dayText), facts, "$why The Smogon file is shown instead.")
    }
    return SourceStatus(title, if (now - fetched in 0 until LIVE_FRESH_MS) SourceState.LIVE else SourceState.SAVED, ageText(fetched, now), facts)
}

private const val RANKS_USE = "Ranks, no usage percentages"

/** Why the other format's ladder is not loaded, and when it is. */
internal fun notChosenNote(formatName: String) =
    "Loads when you choose $formatName as the format, or now with Try again. Until then $formatName uses the Smogon file."

/** The live sets cache for one format: each species' sets are fetched when a screen opens it, kept a day. */
fun liveSetsStatus(formatName: String, info: LiveCacheInfo?, now: Long): SourceStatus {
    val title = "Live sets · $formatName"
    val n = info?.setsCached ?: 0
    val newest = info?.setsNewestAt
    val use = "Used for" to "Items, moves and spreads"
    if (n == 0 || newest == null) return SourceStatus(title, SourceState.NONE, facts = facts(use), note = LIVE_SETS_NOTE)
    return SourceStatus(
        title, if (now - newest in 0 until LIVE_FRESH_MS) SourceState.LIVE else SourceState.SAVED, ageText(newest, now),
        facts(use, "Holds" to "$n Pokémon", "Size" to info?.setsBytes?.let(::sizeText), "Newest" to dayAndTime(newest, now)),
    )
}

/** How live sets load (the existing limits, said once). */
const val LIVE_SETS_NOTE = "Loaded when you open a Pokémon or a team: kept a day, at most 4 at once."

/** Downloaded (and when) or built into the app, for one of our own files. */
private fun originText(downloadedAt: Long?, now: Long): String = downloadedAt?.let { dayAndTime(it, now) } ?: "Built into this version"

private fun originState(origin: MetaFileOrigin?): SourceState = if (origin?.downloaded == true) SourceState.SAVED else SourceState.BUILT_IN

/** The monthly Smogon usage file: its month for [doubles], and where the copy came from. */
fun smogonStatus(file: UsageFile?, origin: MetaFileOrigin?, doubles: Boolean, now: Long): SourceStatus {
    val title = "Smogon usage file"
    if (file == null) return SourceStatus(title, SourceState.NONE)
    val f = if (doubles) file.doubles else file.singles
    val sample = file.label == SAMPLE_LABEL
    val holds = when {
        sample -> "Sample numbers, not real usage"
        f == null -> "No ${if (doubles) "Doubles" else "Singles"} numbers"
        else -> "${file.label} · ${f.regulation} · ${monthText(f.month)}"
    }
    return SourceStatus(
        title, originState(origin), if (sample) "sample" else f?.let { monthText(it.month) },
        facts("Used for" to "Usage percentages", "Holds" to holds, "Size" to origin?.bytes?.let(::sizeText), "Newest" to originText(origin?.savedAt?.takeIf { origin.downloaded }, now)),
    )
}

/** Tournament teams: how many events, up to which day, and where the copy came from; the team lists' range when present. */
fun tournamentStatus(file: TournamentFile?, lists: TeamListFile?, origin: MetaFileOrigin?, now: Long): SourceStatus {
    val title = "Tournament teams"
    if (file == null) return SourceStatus(title, SourceState.NONE)
    fun events(n: Int) = if (n == 1) "1 event" else "$n events"
    val sample = file.label == SAMPLE_LABEL
    val newest = file.tournaments.maxOfOrNull { it.date }
    return SourceStatus(
        title, originState(origin), if (sample) "sample" else newest?.let { "up to ${dateText(it)}" },
        facts(
            "Used for" to "Meta teams and checks", "Holds" to if (sample) "Sample teams, not real results" else "${file.label} · ${events(file.tournaments.size)}",
            "Team lists" to lists?.takeIf { it.events > 0 }?.let { "${events(it.events)}, ${dateText(it.from)} to ${dateText(it.to)}" },
            "Size" to origin?.bytes?.let(::sizeText), "Newest" to originText(origin?.savedAt?.takeIf { origin.downloaded }, now),
        ),
    )
}

/** The game data (Pokémon, moves, items, rules): its version and regulation, where it came from, and the last check. */
fun gameDataStatus(dataVersion: Long?, regulation: String?, downloadSavedAt: Long?, lastCheckAt: Long?, now: Long, bytes: Long? = null): SourceStatus {
    val title = "Game data"
    if (dataVersion == null) return SourceStatus(title, SourceState.NONE)
    return SourceStatus(
        title, if (downloadSavedAt != null) SourceState.SAVED else SourceState.BUILT_IN, regulation,
        facts(
            "Used for" to "Pokémon, moves, items, rules", "Version" to "$dataVersion", "Size" to bytes?.let(::sizeText),
            "Newest" to originText(downloadSavedAt, now), "Checked" to lastCheckAt?.let { ageText(it, now) },
        ),
    )
}

/**
 * The pictures as two sources: the pixel sprites every screen draws, and the large ones a tap on Download adds. While something
 * loads the [SourceStatus.tail] is its progress line.
 */
fun pictureStatus(p: SpriteProgress): List<SourceStatus> {
    val small = SourceStatus("Pixel sprites", SourceState.SAVED, facts = facts("Used for" to "Lists, teams and pages"))
    val large = SourceStatus("Large pictures", SourceState.SAVED, facts = facts("Used for" to "The picture viewer"))
    val running = offlineStatus(p).text.takeIf { p.running }
    return when {
        p.total == 0 -> listOf(small.copy(state = SourceState.NONE, tail = "Checking…"))
        p.saved < p.total -> listOf(small.copy(state = SourceState.NONE, tail = running ?: offlineStatus(p).text))
        p.extraBytes > 0 -> listOf(small.copy(tail = megabytes(p.bytes)), large.copy(state = SourceState.NONE, tail = running ?: megabytes(p.extraBytes)))
        // One size for both: the phone counts them together once all are saved.
        else -> listOf(small, large.copy(tail = "${megabytes(p.bytes)} with the sprites"))
    }
}

/** Wave 3 item 8: the row's one line, "Checked 1 h ago" or "Not checked yet"; [AUTO_CHECK_NOTE] goes in the page's help. */
fun filesCheckedShort(gameCheck: Long?, metaCheck: Long?, now: Long): String =
    listOfNotNull(gameCheck, metaCheck).maxOrNull()?.let { "Checked ${ageText(it, now)}" } ?: "Not checked yet"

const val AUTO_CHECK_NOTE = "The app checks by itself every 6 hours."

/** Settings › Data › Data status: "Live, updated 26 Dec 2026", from the ladder the app shows, else the Smogon file's month. */
fun dataStatusLine(info: LiveCacheInfo?, usage: UsageFile?, doubles: Boolean, now: Long): String {
    val live = liveRankingsStatus("", info, now)
    val built = info?.rankingsBuiltAt
    if (built != null && (live.state == SourceState.LIVE || live.state == SourceState.SAVED)) return "${live.state.word}, updated ${dayText(built)}"
    val month = (if (doubles) usage?.doubles else usage?.singles)?.let { monthText(it.month) }
    return if (month == null) SourceState.NONE.word else "Smogon file, $month"
}
