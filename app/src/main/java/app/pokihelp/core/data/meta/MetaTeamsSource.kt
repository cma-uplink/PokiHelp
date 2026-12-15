package app.pokihelp.core.data.meta

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import app.pokihelp.core.data.sample.MetaSample
import app.pokihelp.core.data.sample.MetaTeam

/** Where the brain's meta teams come from. [teams]: how many tournament teams (0 for the sample teams). */
data class MetaSourceInfo(val label: String, val isSample: Boolean, val line: String, val teams: Int = 0)

val SampleMetaSource = MetaSourceInfo(SAMPLE_LABEL, isSample = true, line = "Sample teams, not real usage")

private const val MAX_META_TEAMS = 12
private const val BIG_EVENTS = 3
private const val TOP_PLACINGS = 4

/** Up to 12 teams: placings 1-4 of the three tournaments with most players, then more teams by placing, then players.
 *  Name "1st · <tournament name>". Falls back to the sample teams (label "Sample") when the file is "Sample" or empty. */
fun brainMetaTeams(file: TournamentFile?, sample: MetaSample?): Pair<List<MetaTeam>, MetaSourceInfo> {
    val fallback = sample?.teams.orEmpty() to SampleMetaSource
    if (file == null || file.label == SAMPLE_LABEL) return fallback
    // Most players first; ties by newest date (yyyy-MM-dd sorts as text), then id.
    val order = file.tournaments.sortedWith(compareByDescending<Tournament> { it.players }.thenByDescending { it.date }.thenBy { it.id })
        .withIndex().associate { it.value.id to it.index }
    val picked = file.tournaments.flatMap { t -> t.teams.map { t to it } }
        .sortedWith(compareBy({ (t, team) -> order.getValue(t.id) >= BIG_EVENTS || team.placing > TOP_PLACINGS }, { it.second.placing }, { order.getValue(it.first.id) }))
        .take(MAX_META_TEAMS)
    if (picked.isEmpty()) return fallback
    val teams = picked.map { (t, team) -> MetaTeam("${ordinal(team.placing)} · ${t.name}", team.slots) }
    return teams to MetaSourceInfo("Tournament", isSample = false, line = "${teams.size} tournament teams from ${file.source}", teams = teams.size)
}

/** 1st, 2nd, 3rd, 4th ... 11th, 12th, 13th, 21st. */
fun ordinal(n: Int): String = "$n" + when {
    n % 100 in 11..13 -> "th"
    n % 10 == 1 -> "st"
    n % 10 == 2 -> "nd"
    n % 10 == 3 -> "rd"
    else -> "th"
}

fun metaThreatsLine(info: MetaSourceInfo): String =   // "Meta threats use sample teams" | "Meta threats use 12 tournament teams"
    if (info.isSample) "Meta threats use sample teams" else "Meta threats use ${info.teams} tournament teams"

fun theirBuildsLine(info: MetaSourceInfo): String =   // "Their builds: tournament sets when known, otherwise a typical build."
    "Their builds: ${if (info.isSample) "sample" else "tournament"} sets when known, otherwise a typical build."

fun metaCheckIntro(info: MetaSourceInfo): String =    // "How your team does against 12 top tournament teams from Limitless."
    if (info.isSample) "How your team does against sample teams. These are examples, not real usage."
    else "How your team does against ${info.teams} top tournament teams from Limitless."

val LocalMetaSource: ProvidableCompositionLocal<MetaSourceInfo> = staticCompositionLocalOf { SampleMetaSource }
