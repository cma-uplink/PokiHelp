package app.pokihelp.feature.ranked

import app.pokihelp.core.domain.brain.canFixLoss
import app.pokihelp.core.data.GameData
import java.time.LocalDate
import app.pokihelp.core.data.pro.versionKey
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.TeamVersion
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.teamHash
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Spec 6.10: ties are counted and shown but leave the rate alone. */
data class WinLoss(val wins: Int = 0, val losses: Int = 0, val ties: Int = 0) {
    val games: Int get() = wins + losses + ties
    /** wins / (wins + losses); null when there is no win or loss yet. */
    val rate: Double? get() = if (wins + losses == 0) null else wins.toDouble() / (wins + losses)

    operator fun plus(r: MatchResult) = when (r) {
        MatchResult.WIN -> copy(wins = wins + 1)
        MatchResult.LOSS -> copy(losses = losses + 1)
        MatchResult.TIE -> copy(ties = ties + 1)
    }
}

fun winLoss(matches: List<MatchRecord>): WinLoss = matches.fold(WinLoss()) { a, m -> a + m.result }

fun percent1(rate: Double): String = String.format(Locale.US, "%.1f%%", rate * 100)

/** "61.9% (26-16)"; no win or loss yet: "No rate (0-0)". */
fun rateText(w: WinLoss): String = "${w.rate?.let(::percent1) ?: "No rate"} (${w.wins}-${w.losses})"

/** "42 matches · 26-16 · 61.9%", plus " · 2 ties" when there are any. */
fun headerText(w: WinLoss): String = buildString {
    append(if (w.games == 1) "1 match" else String.format(Locale.US, "%,d matches", w.games))
    append(" · ${w.wins}-${w.losses}")
    w.rate?.let { append(" · ${percent1(it)}") }
    if (w.ties > 0) append(if (w.ties == 1) " · 1 tie" else " · ${w.ties} ties")
}

/** The empty state both match screens share. */
const val NO_MATCHES_TITLE = "No matches yet"
const val NO_MATCHES_BODY = "Add one, or track a battle"

/** [format] null keeps both formats (the "All" chip). */
fun inFormat(matches: List<MatchRecord>, format: BattleFormat?) = if (format == null) matches else matches.filter { it.format == format }

/** One row of a stats table: a key (a species id, a pair "a+b", a team id or hash), its ids, and its record. */
data class StatRow(val key: String, val ids: List<String>, val wl: WinLoss) {
    /** The rate rests on wins and losses only, so ties don't make a sample bigger. */
    val smallSample: Boolean get() = wl.wins + wl.losses < SMALL_SAMPLE
}

const val SMALL_SAMPLE = 10
const val WORST_MIN_GAMES = 5
const val WORST_SHOWN = 5

/** Each match counts once under each of its keys. Most games first, then key. */
fun groupStats(matches: List<MatchRecord>, keys: (MatchRecord) -> List<List<String>>): List<StatRow> {
    val acc = LinkedHashMap<String, Pair<List<String>, WinLoss>>()
    matches.forEach { m ->
        keys(m).distinctBy { it.joinToString("+") }.forEach { ids ->
            val k = ids.joinToString("+")
            val (_, wl) = acc[k] ?: (ids to WinLoss())
            acc[k] = ids to wl + m.result
        }
    }
    return acc.map { (k, v) -> StatRow(k, v.first, v.second) }.sortedWith(compareByDescending<StatRow> { it.wl.games }.thenBy { it.key })
}

private fun each(ids: List<String>) = ids.filter { it.isNotBlank() }.map { listOf(it) }
/** A lead pair is a set: Pelipper + Barraskewda is the same pair either way round. */
private fun pair(ids: List<String>) = ids.filter { it.isNotBlank() }.distinct().sorted().takeIf { it.isNotEmpty() }?.let { listOf(it) } ?: emptyList()

fun byTheirPreview(matches: List<MatchRecord>) = groupStats(matches) { each(it.oppPreview) }
fun byTheirBrought(matches: List<MatchRecord>) = groupStats(matches) { each(it.oppBrought) }
fun byMyLeads(matches: List<MatchRecord>) = groupStats(matches) { pair(it.myLeads) }
fun byTheirLeads(matches: List<MatchRecord>) = groupStats(matches) { pair(it.oppLeads) }
/** Key: the team id, "" for matches logged without a team. */
fun byTeam(matches: List<MatchRecord>) = groupStats(matches) { listOf(listOf(it.teamId.orEmpty())) }

/**
 * The version key of each exact team hash that is known: from the team as it is and its history ([teams]), and from matches that hold
 * both. Matches saved before the version key existed find their version through it, so they join the record of the same six.
 */
fun knownVersions(teams: List<List<TeamSlot>>, matches: List<MatchRecord>): Map<String, String> = buildMap {
    matches.forEach { if (it.teamHash.isNotBlank() && it.versionKey.isNotBlank()) put(it.teamHash, it.versionKey) }
    teams.forEach { put(teamHash(it), versionKey(it)) }
}

/** The version [m] counts for: its own key, else what [known] says of its hash, else the hash itself; "" when neither was saved. */
fun versionOf(m: MatchRecord, known: Map<String, String>): String = m.versionKey.ifBlank { known[m.teamHash] ?: m.teamHash }

/** Key: the team version ([versionOf]). Use on one team's matches. */
fun byVersion(matches: List<MatchRecord>, known: Map<String, String> = emptyMap()) = groupStats(matches) { listOf(listOf(versionOf(it, known))) }

private fun words(w: WinLoss) = "${w.wins}-${w.losses}" + if (w.ties > 0) " (${w.ties} tied)" else ""

/** "This version: 6-2. Before: 9-7"; [before] is left out when there is none. */
fun versionLine(now: WinLoss, before: WinLoss): String = "This version: ${words(now)}" + if (before.games == 0) "" else ". Before: ${words(before)}"

/** One team's [matches] split into the version [current] and everything else. */
fun versionSplit(matches: List<MatchRecord>, current: String, known: Map<String, String>): Pair<WinLoss, WinLoss> =
    matches.partition { versionOf(it, known) == current }.let { (now, before) -> winLoss(now) to winLoss(before) }

/**
 * [versionLine] of the team version [match] was played with, against that team's earlier versions in the same format; of the version
 * its fix made, once that one has played ([MatchRecord.fixedVersion]). Null without a team or its version.
 */
fun versionRecord(matches: List<MatchRecord>, match: MatchRecord, known: Map<String, String> = knownVersions(emptyList(), matches)): String? {
    if (match.teamId == null) return null
    val games = matches.filter { it.teamId == match.teamId && it.format == match.format }
    val key = match.fixedVersion.takeIf { f -> f.isNotBlank() && games.any { versionOf(it, known) == f } } ?: versionOf(match, known)
    if (key.isBlank()) return null
    val now = games.filter { versionOf(it, known) == key }.ifEmpty { return null }
    val since = now.minOf { it.at }
    return versionLine(winLoss(now), winLoss(games.filter { versionOf(it, known) != key && it.at < since }))
}

/** Whether a team of [slots] is another version than the one [match] was played with. A match that kept neither key nor hash can't tell. */
fun editedSince(match: MatchRecord, slots: List<TeamSlot>, known: Map<String, String>): Boolean {
    val key = versionOf(match, known)
    return key.isNotBlank() && key != versionKey(slots) && key != teamHash(slots)
}

/** "By team version" on the Stats page: [teamId]'s record with the version of now and with the ones before, in one [format]. */
class VersionStats(val teamId: String, val format: BattleFormat?, val now: WinLoss, val before: WinLoss, val old: List<Pair<String, StatRow>>)

/**
 * The versions of [teamId] in [matches], with [slots] as the team is now (null once it is deleted). It hashes up to 60 saved versions and
 * goes through the whole log, so call it off the main thread.
 */
fun versionStats(teamId: String, format: BattleFormat?, matches: List<MatchRecord>, slots: List<TeamSlot>?, history: List<TeamVersion>, timeText: (Long) -> String): VersionStats {
    val known = knownVersions(history.map { it.team.slots } + listOfNotNull(slots), matches)
    val games = inFormat(matches, format).filter { it.teamId == teamId }
    // A deleted team has no version of now: the one it last played with stands for it.
    val current = slots?.let(::versionKey) ?: games.maxByOrNull { it.at }?.let { versionOf(it, known) }.orEmpty()
    val (now, before) = versionSplit(games, current, known)
    val names = history.map { versionKey(it.team.slots) to it }.groupBy({ it.first }, { it.second })
    return VersionStats(teamId, format, now, before, byVersion(games, known).filter { it.key != current }.map { versionLabel(it.key, current, names[it.key].orEmpty(), timeText) to it })
}

/** What the log's rows say beyond the match itself: the rating's change, and which losses get "Fix what beat you". */
class LogExtras(val changes: Map<String, Int> = emptyMap(), val fixable: Set<String> = emptySet())

/** [LogExtras] of the whole log; [teams]: the ids of the saved teams. Off the main thread: it goes through up to 3,000 matches. */
fun logExtras(data: GameData, matches: List<MatchRecord>, teams: Set<String>): LogExtras =
    LogExtras(ratingChanges(matches), matches.filter { it.teamId in teams && canFixLoss(data, it) }.mapTo(HashSet()) { it.id })

/** Opponent preview species with 5+ games, by win rate up (all-tie rows count as 50%), then games down, then id; top 5. */
fun worstMatchups(preview: List<StatRow>): List<StatRow> = preview.filter { it.wl.games >= WORST_MIN_GAMES }
    .sortedWith(compareBy<StatRow> { it.wl.rate ?: 0.5 }.thenByDescending { it.wl.games }.thenBy { it.key })
    .take(WORST_SHOWN)

/** The newest name a team had in its matches (deleted teams keep theirs), else its [saved] name. */
fun teamNameOf(matches: List<MatchRecord>, teamId: String, saved: String? = null): String =
    if (teamId.isEmpty()) "No team"
    else matches.firstOrNull { it.teamId == teamId }?.teamName?.ifBlank { null } ?: saved?.ifBlank { null } ?: "Untitled team"

/**
 * How the rating moved with each match: its rating less the one of the match before it in the same format that has one. A match without
 * a rating, and the first with one, have no change.
 */
fun ratingChanges(matches: List<MatchRecord>): Map<String, Int> = buildMap {
    val last = HashMap<BattleFormat, Int>()
    matches.sortedBy { it.at }.forEach { m ->
        val now = m.rating ?: return@forEach
        last.put(m.format, now)?.let { put(m.id, now - it) }
    }
}

/** "Today", "27 Dec", or "27 Dec 2025": the heading over a day's matches. */
fun dayHeading(day: LocalDate, today: LocalDate): String = if (day == today) "Today" else dateText(day, today)

/** Newest day first, each with its matches as they came. */
fun byDay(matches: List<MatchRecord>, zone: ZoneId): List<Pair<LocalDate, List<MatchRecord>>> =
    matches.groupBy { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }.toList()

/** The team chips: every team in [rows], plus the selected [team] when it has no matches here, so one chip is always on. */
fun teamChipKeys(rows: List<StatRow>, team: String?): List<String> = rows.map { it.key }.let { if (team != null && team !in it) it + team else it }

/**
 * The team's history names a version by its key: "This version" for the team's slots now; else one of [same], the history's versions with
 * that key (a named one first, then the newest), its name or "Version from 12 Dec, 14:32"; else "Earlier version".
 */
fun versionLabel(key: String, currentKey: String?, same: List<TeamVersion>, timeText: (Long) -> String): String {
    if (key.isBlank()) return "Unknown version"
    if (key == currentKey) return "This version"
    val v = same.filter { it.label != null }.maxByOrNull { it.at } ?: same.maxByOrNull { it.at } ?: return "Earlier version"
    return v.label ?: "Version from ${timeText(v.at)}"
}

/** "12 Dec, 14:32" (or "12 Dec, 2:32 PM"). */
fun versionTime(at: Long, zone: ZoneId, is24h: Boolean): String =
    DateTimeFormatter.ofPattern(if (is24h) "d MMM, HH:mm" else "d MMM, h:mm a", Locale.ENGLISH).format(Instant.ofEpochMilli(at).atZone(zone))
