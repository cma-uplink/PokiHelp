package app.pokihelp.feature.ranked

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
const val NO_MATCHES_BODY = "Log a match after you play, or use the battle tracker."

/** "Overall · Doubles · Rain Balance": what the stats header counts. */
fun statsContext(format: BattleFormat, allFormats: Boolean, teamName: String?): String =
    "Overall · ${if (allFormats) "All formats" else formatWord(format)} · ${teamName ?: "All teams"}"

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
/** Key: the team hash at the time ("" when unknown). Use on one team's matches. */
fun byVersion(matches: List<MatchRecord>) = groupStats(matches) { listOf(listOf(it.teamHash)) }

/**
 * "This version: 6-2. Before: 9-7": the record of the team version [match] was played with, against that team's earlier versions in the
 * same format. Null without a team or its version. Before is left out when there is none.
 */
fun versionRecord(matches: List<MatchRecord>, match: MatchRecord): String? {
    if (match.teamId == null || match.teamHash.isBlank()) return null
    val games = matches.filter { it.teamId == match.teamId && it.format == match.format }
    val now = games.filter { it.teamHash == match.teamHash }.ifEmpty { return null }
    val since = now.minOf { it.at }
    fun words(l: List<MatchRecord>) = winLoss(l).let { w -> "${w.wins}-${w.losses}" + if (w.ties > 0) " (${w.ties} tied)" else "" }
    val before = games.filter { it.teamHash != match.teamHash && it.at < since }
    return "This version: ${words(now)}." + if (before.isEmpty()) "" else " Before: ${words(before)}."
}

/** Opponent preview species with 5+ games, by win rate up (all-tie rows count as 50%), then games down, then id; top 5. */
fun worstMatchups(preview: List<StatRow>): List<StatRow> = preview.filter { it.wl.games >= WORST_MIN_GAMES }
    .sortedWith(compareBy<StatRow> { it.wl.rate ?: 0.5 }.thenByDescending { it.wl.games }.thenBy { it.key })
    .take(WORST_SHOWN)

/** The newest name a team had in its matches (deleted teams keep theirs), else its [saved] name. */
fun teamNameOf(matches: List<MatchRecord>, teamId: String, saved: String? = null): String =
    if (teamId.isEmpty()) "No team"
    else matches.firstOrNull { it.teamId == teamId }?.teamName?.ifBlank { null } ?: saved?.ifBlank { null } ?: "Untitled team"

/** The team chips: every team in [rows], plus the selected [team] when it has no matches here, so one chip is always on. */
fun teamChipKeys(rows: List<StatRow>, team: String?): List<String> = rows.map { it.key }.let { if (team != null && team !in it) it + team else it }

/**
 * The brain's history names a team version by hash: "Current" for the team's slots now; else a history version with the
 * same hash (a named one first, then the newest), its name or "Version from 12 Dec, 14:32"; else "Earlier version".
 */
fun versionLabel(hash: String, currentHash: String?, history: List<TeamVersion>, timeText: (Long) -> String): String {
    if (hash.isBlank()) return "Unknown version"
    if (hash == currentHash) return "Current"
    val same = history.filter { teamHash(it.team.slots) == hash }
    val v = same.filter { it.label != null }.maxByOrNull { it.at } ?: same.maxByOrNull { it.at } ?: return "Earlier version"
    return v.label ?: "Version from ${timeText(v.at)}"
}

/** "12 Dec, 14:32" (or "12 Dec, 2:32 PM"). */
fun versionTime(at: Long, zone: ZoneId, is24h: Boolean): String =
    DateTimeFormatter.ofPattern(if (is24h) "d MMM, HH:mm" else "d MMM, h:mm a", Locale.ENGLISH).format(Instant.ofEpochMilli(at).atZone(zone))
