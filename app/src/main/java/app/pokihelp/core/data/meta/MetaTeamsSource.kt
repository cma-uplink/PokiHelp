package app.pokihelp.core.data.meta

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.TEAM_FOE_COUNT_DEFAULT
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.sample.MetaSample
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.data.sample.metaThreats
import app.pokihelp.feature.meta.liveHeaderLines
import app.pokihelp.feature.pro.monthText
import java.time.LocalDate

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
    val picked = pickedTournamentTeams(file)
    if (file == null || picked.isEmpty()) return fallback
    val teams = picked.map { (t, team) -> MetaTeam("${ordinal(team.placing)} · ${t.name}", team.slots) }
    return teams to MetaSourceInfo("Tournament", isSample = false, line = "${teams.size} tournament teams from ${file.source}", teams = teams.size)
}

/** The picked (tournament, team) pairs of [brainMetaTeams]; empty when the file is missing, "Sample" or has no teams. One picker, so the teams and the threats' dates agree. */
private fun pickedTournamentTeams(file: TournamentFile?): List<Pair<Tournament, TourTeam>> {
    if (file == null || file.label == SAMPLE_LABEL) return emptyList()
    // Most players first; ties by newest date (yyyy-MM-dd sorts as text), then id.
    val order = file.tournaments.sortedWith(compareByDescending<Tournament> { it.players }.thenByDescending { it.date }.thenBy { it.id })
        .withIndex().associate { it.value.id to it.index }
    return file.tournaments.flatMap { t -> t.teams.map { t to it } }
        .sortedWith(compareBy({ (t, team) -> order.getValue(t.id) >= BIG_EVENTS || team.placing > TOP_PLACINGS }, { it.second.placing }, { order.getValue(it.first.id) }))
        .take(MAX_META_TEAMS)
}

/** How many species [BrainThreats.usageOrder] keeps: the usage-proven bonus reaches 0 at rank 50. */
const val USAGE_ORDER = 50

/** [format]'s team species by usage rank (a Mega's rank counts for its team species), those in [data], up to [USAGE_ORDER]. */
private fun usageOrder(format: UsageFormat, data: GameData): List<String> = usageTop(format, data, USAGE_ORDER)

/**
 * The brain's threat list and where it comes from. [short] goes inside reasons ("Limitless top 8"); [line] goes in footers,
 * with dates. [fromTeams]: [slots] are the distinct species of whole teams, not usage ranks. [liveUpdated]: the day Battle
 * Data built its ranks ("2026-12-22"), null for any other source.
 */
data class BrainThreats(
    val slots: List<TeamSlot>, val short: String, val line: String, val isSample: Boolean,
    val fromTeams: Boolean = false, val liveUpdated: String? = null,
    /** Team species ids most used first, up to [USAGE_ORDER] (real usage ranks, or the species of real tournament teams by count); empty for sample data. */
    val usageOrder: List<String> = emptyList(),
    /**
     * Team species ids in the top [SWAP_POOL_RANKS] usage ranks (live Battle Data ranks first, the Smogon file when there are none);
     * empty when there is no real usage. Check gaps and Improve team only propose swaps from these.
     */
    val usageTop: List<String> = emptyList(),
)

/** Check gaps' and Improve team's swaps only bring in Pokémon people actually use: the top this many usage ranks. */
const val SWAP_POOL_RANKS = 100

/**
 * [format]'s team species ids by usage rank (a Mega's rank counts for its team species), those in [data], up to [n]: the swap pool.
 * Every ranked species counts, with or without sets.
 */
fun usageTop(format: UsageFormat, data: GameData, n: Int = SWAP_POOL_RANKS): List<String> =
    format.pokemon.sortedWith(compareBy({ it.rank }, { it.id })).map { it.base ?: it.id }.filter { it in data.speciesById }.distinct().take(n)

/**
 * The top [n] threats for one format (the user's Top N, as the Threats tab), from one source: Battle Data when live (either format);
 * else the Smogon file (never from tournament or sample teams for Singles, which are Doubles); Doubles without a real usage file from
 * the Limitless teams, then the sample teams. [best] must be read for the same [n] (MetaRepository.bestUsage), so the brain and the
 * Threats tab agree on live or Smogon. Pure: no request.
 */
fun brainThreats(
    doubles: Boolean, best: BestUsage, file: TournamentFile?, sample: MetaSample?, data: GameData, liveRanks: UsageFormat? = null,
    n: Int = TEAM_FOE_COUNT_DEFAULT,
): BrainThreats {
    val format = best.format
    fun top(f: UsageFormat) = threatSets(f, data, n).map { it.slot }
    // Real usage ranks only (Battle Data or Smogon), whatever the threats come from; never the sample file.
    val order = format?.takeIf { best.live || best.label != SAMPLE_LABEL }?.let { usageOrder(it, data) }.orEmpty()
    // The swap pool: the live ladder's own ranks first ([liveRanks], every ranked species, sets or not), else the same real ranks.
    val pool = liveRanks?.let { usageTop(it, data) }?.takeIf { it.isNotEmpty() }
        ?: format?.takeIf { best.live || best.label != SAMPLE_LABEL }?.let { usageTop(it, data) }.orEmpty()
    if (best.live && format != null) {
        // The line reaches source rows ("Threats: …", "Graded against …"), so it carries the exact credit; the chip stays short.
        val lines = liveHeaderLines(best.updated!!, doubles)
        return BrainThreats(top(format), "Battle Data top $n", "${lines.credit} · ${lines.detail}", isSample = false, liveUpdated = best.updated, usageOrder = order, usageTop = pool)
    }
    // The Smogon file when it is real (data source policy: live first, Smogon the fallback), in both formats: the Threats tab reads it too.
    val smogon = format != null && best.label != SAMPLE_LABEL
    if (smogon || !doubles) {
        if (format == null) return BrainThreats(emptyList(), "No Singles usage", "No Singles usage data yet", isSample = false)
        if (best.label == SAMPLE_LABEL) return BrainThreats(top(format), "Sample", "Sample usage, not real", isSample = true, usageTop = pool)
        return BrainThreats(top(format), "${best.label ?: "Smogon"} top $n", "${best.label ?: "Smogon"} · ${format.regulation} · ${monthText(format.month)}", isSample = false, usageOrder = order, usageTop = pool)
    }
    val picked = pickedTournamentTeams(file).filter { (_, team) -> team.slots.all { it.speciesId == null || it.speciesId in data.speciesById } }
    if (picked.isNotEmpty()) {
        val teams = picked.map { (t, team) -> MetaTeam("${ordinal(team.placing)} · ${t.name}", team.slots) }
        return BrainThreats(metaThreats(teams).filter { it.speciesId in data.speciesById }, "Limitless top 8",
            "Limitless top 8, ${tournamentRange(picked.map { it.first.date }.distinct())}", isSample = false, fromTeams = true, usageOrder = order, usageTop = pool)
    }
    return BrainThreats(metaThreats(sample?.teams.orEmpty()).filter { it.speciesId in data.speciesById }, "Sample", "Sample teams, not real usage", isSample = true, fromTeams = true, usageTop = pool)
}

/** "2–21 Dec", "28 Nov–21 Dec", "21 Dec", "28 Dec 2026–3 Jan 2027" for yyyy-MM-dd dates (en dash, earliest to latest). */
fun tournamentRange(dates: List<String>): String {
    val days = dates.mapNotNull { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }.sorted()
    val a = days.firstOrNull() ?: return ""
    val b = days.last()
    fun month(d: LocalDate) = monthText("%d-%02d".format(d.year, d.monthValue)).substringBefore(' ')
    return when {
        a == b -> "${a.dayOfMonth} ${month(a)}"
        a.year != b.year -> "${a.dayOfMonth} ${month(a)} ${a.year}–${b.dayOfMonth} ${month(b)} ${b.year}"
        a.month != b.month -> "${a.dayOfMonth} ${month(a)}–${b.dayOfMonth} ${month(b)}"
        else -> "${a.dayOfMonth}–${b.dayOfMonth} ${month(b)}"
    }
}

/**
 * A downloaded team is usable when it has at most six slots and every filled slot uses ids in [data] (species, item, ability,
 * moves), at most four moves, and Stat Points within the rules. The brain drops the others instead of failing on them.
 */
fun usableMetaTeam(team: MetaTeam, data: GameData): Boolean = team.slots.size <= TEAM_SIZE && team.slots.all { usableSlot(it, data) }

fun usableSlot(slot: TeamSlot, data: GameData): Boolean {
    val id = slot.speciesId ?: return true // empty slot
    val r = data.rules
    return id in data.speciesById && (slot.item == null || slot.item in data.itemsById) && (slot.ability == null || slot.ability in data.abilitiesById) &&
        slot.moves.size <= MOVES_PER_SLOT && slot.moves.all { it == null || it in data.movesById } &&
        Stat.entries.all { slot.sp[it] in 0..r.maxSpPerStat } && slot.sp.total <= r.maxSpTotal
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

/** The team editor's Meta threats card: from real usage ranks once a real usage file has this format, else the sample teams. */
fun threatCardLine(realUsage: Boolean): String =
    if (realUsage) "The most used Pokémon on the Showdown ladder, run through the counter finder, counting abilities and items. Tap one to see who beats it."
    else "Top Pokémon from the sample teams, run through the counter finder, counting abilities and items. Tap one to see who beats it."

val LocalMetaSource: ProvidableCompositionLocal<MetaSourceInfo> = staticCompositionLocalOf { SampleMetaSource }
