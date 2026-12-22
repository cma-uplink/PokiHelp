package app.pokihelp.feature.meta

import app.pokihelp.feature.teams.noteWithLink
import app.pokihelp.feature.pro.trendText
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.LiveMovers
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.data.meta.movers
import app.pokihelp.core.data.meta.ordinal
import app.pokihelp.core.data.meta.LiveSourceLines
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.core.data.meta.liveSourceLines
import app.pokihelp.core.data.meta.usableMetaTeam
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.usageRegulationNote
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.pro.percentText
import app.pokihelp.feature.pro.trendSpoken
import app.pokihelp.feature.teams.FOLDER_NAME_MAX_CHARS
import app.pokihelp.feature.teams.NOTE_MAX_CHARS
import app.pokihelp.feature.teams.TEAM_NAME_MAX_CHARS

/**
 * One usage entry that resolves in the game data. [mover]: its Movers row when it has one (rising, falling or new).
 * [rankOnly]: the source gives ranks but no shares (live ladder data), so the row shows "#3" and never a made-up 0%.
 */
data class UsageRow(val mon: UsageMon, val species: Species, val name: String, val mover: MoverRow?, val rankOnly: Boolean = false) {
    val id: String get() = species.id
    /** What TalkBack hears for the whole row: "Rank 1, Sneasler, 41.4 percent, up 5.8 points"; rank-only rows stop after the name. */
    val spoken: String get() = listOfNotNull(
        "Rank ${mon.rank}", name, if (rankOnly) null else percentText(mon.usage).removeSuffix("%").replace("<", "under ") + " percent",
        mover?.let { trendSpoken(it.kind, it.delta, it.places) },
    ).joinToString(", ")
}

/** A row's number: its share ("12.3%"), or its rank ("#3") when the source has no shares. */
fun usageValueText(m: UsageMon, rankOnly: Boolean): String = if (rankOnly) "#${m.rank}" else percentText(m.usage)

/** [m]'s trend word with the Movers thresholds but not the Movers top-10 cap, so a small riser still says "Up 0.7". */
fun trendOf(format: UsageFormat, m: UsageMon): MoverRow? = movers(format.copy(pokemon = listOf(m))).firstOrNull()

/** Usage rows by rank; entries whose id is not in [data] are skipped (spec 10). */
fun usageRows(format: UsageFormat, data: GameData): List<UsageRow> =
    format.pokemon.sortedWith(compareBy({ it.rank }, { it.id })).mapNotNull { m ->
        val sp = data.speciesById[m.id] ?: return@mapNotNull null
        UsageRow(m, sp, displayName(sp), trendOf(format, m), format.rankOnly)
    }

/** The trend from the first month a Pokémon was used; a later missing month (under the cutoff) counts as 0. Null under two months. */
fun trendPoints(trend: List<Double?>): List<Double>? = trend.dropWhile { it == null }.map { it ?: 0.0 }.takeIf { it.size >= 2 }

/** Rows whose name or id contains [query] (case and spaces ignored); a blank query keeps them all. */
fun filterRows(rows: List<UsageRow>, query: String): List<UsageRow> {
    val q = query.lowercase().filter { it.isLetterOrDigit() }
    if (q.isEmpty()) return rows
    return rows.filter { r -> q in r.name.lowercase().filter { it.isLetterOrDigit() } || q in r.id }
}

/** The three Movers cards, each with only the entries that resolve in the data. */
data class MoverSections(val rising: List<UsageRow>, val falling: List<UsageRow>, val new: List<UsageRow>) {
    val isEmpty: Boolean get() = rising.isEmpty() && falling.isEmpty() && new.isEmpty()
}

/** The Movers cards hold the capped [movers] lists (top 10 per kind); rows carry the uncapped trend word. */
fun moverSections(rows: List<UsageRow>, format: UsageFormat): MoverSections {
    val capped = movers(format).mapTo(HashSet()) { it.mon.id }
    fun of(kind: Mover) = rows.filter { it.mover?.kind == kind && it.id in capped }.sortedWith(
        when (kind) {
            Mover.RISING -> compareBy({ -it.mover!!.delta }, { it.id })
            Mover.FALLING -> compareBy({ it.mover!!.delta }, { it.id })
            Mover.NEW -> compareBy({ it.mon.rank }, { it.id })
        },
    )
    return MoverSections(of(Mover.RISING), of(Mover.FALLING), of(Mover.NEW))
}

/** Live movers as the Movers cards' sections, in [liveMovers]' order (biggest moves first); every row is a rank-only ladder row. */
fun liveMoverSections(movers: LiveMovers, data: GameData): MoverSections {
    val rows = movers.rows.mapNotNull { r -> data.speciesById[r.mon.id]?.let { UsageRow(r.mon, it, displayName(it), r, rankOnly = true) } }
    fun of(kind: Mover) = rows.filter { it.mover?.kind == kind }
    return MoverSections(of(Mover.RISING), of(Mover.FALLING), of(Mover.NEW))
}

/** "Compared with the ladder on 15 Dec 2026." for live movers; [since] is the snapshot's day. */
fun liveCompareText(since: String): String = "Compared with the ladder on ${dateText(since)}."

/** "Usage from Reg M-C. Pokémon new in Reg M-D have no numbers yet." when the usage regulation is not the app's. */
fun regulationNote(format: UsageFormat, appRegulation: String): String? = usageRegulationNote(format.regulation, appRegulation)

/** Movers compare with last month; when last month was another regulation, say so. */
fun compareNote(format: UsageFormat): String? =
    if (format.month in format.regChanges) "Last month was a different regulation, so these changes compare across regulations." else null

/** "Compared with Oct 2026" for the Movers cards; null when there is only one month. */
fun compareMonth(format: UsageFormat): String? = format.months.dropLast(1).lastOrNull()?.let { "Compared with ${monthText(it)}" }

/** The header's short source: "Smogon · M-C · Nov 2026"; the rating and the battles are in the details. */
fun shortSourceText(label: String, f: UsageFormat): String = "$label · ${f.regulation.removePrefix("Reg ")} · ${monthText(f.month)}"

/** [shortSourceText], then without the regulation for a narrow line (the details still say it). */
fun usageSourceShorts(label: String, f: UsageFormat): List<String> = listOf(shortSourceText(label, f), "$label · ${monthText(f.month)}")

/** Live ladder data's header, always in full (their API rules ask for this credit, so it has no short form); [updated] "2026-12-22". */
fun liveHeaderText(updated: String): String = sourceLabel(live = true, updated = dateText(updated))

/** [liveHeaderText] as the credit and the "Doubles · updated 22 Dec 2026" line (no regulation, Q16). */
fun liveHeaderLines(updated: String, doubles: Boolean): LiveSourceLines =
    liveSourceLines(liveHeaderText(updated), if (doubles) "Doubles" else "Singles")!!

/** What a usage row shows; every row of a list uses the same one, so the columns line up and the rows are one height. */
enum class UsageRowStyle {
    /** Name over the share bar; percent over the trend word at the right. */
    FULL,
    /** Small or large-font screens: the bar is a thin line, and the trend is its arrow and signed points, so names keep their room. */
    COMPACT,
    /** Very large fonts: the percent and trend go under the name, which takes the whole line. */
    STACKED,
}

/**
 * The style for rows [contentDp] wide. 84 = the sprite, gaps and trend glyph; the rest scales with the font (Inter 600 and
 * JetBrains Mono 14sp): two rank digits 17, then "Down 0.6" 67 and the longest name on one line 125 for FULL, or "+5.8" 34 and
 * the longest unbreakable piece ("Basculegion-F") 102 for COMPACT (UsageRowFitTest measures them).
 */
fun usageRowStyle(contentDp: Float, fontScale: Float): UsageRowStyle = when {
    contentDp >= 84 + 209 * fontScale -> UsageRowStyle.FULL
    contentDp >= 84 + 153 * fontScale -> UsageRowStyle.COMPACT
    else -> UsageRowStyle.STACKED
}

/** A FULL row has room for a sparkline too (48dp and its gap). */
fun usageRowSpark(contentDp: Float, fontScale: Float): Boolean = contentDp >= 84 + 209 * fontScale + 56

/** "2026-12-14" -> "14 Dec 2026"; also takes an ISO time ("2026-12-15T09:45:36Z"). Anything else as it is. */
fun dateText(date: String): String {
    val d = date.take(10).split('-')
    if (d.size != 3) return date
    val month = monthText("${d[0]}-${d[1]}").takeIf { it != "${d[0]}-${d[1]}" } ?: return date
    val day = d[2].toIntOrNull() ?: return date
    return "$day $month"
}

/** "7-1" or "7-1-1" with ties. */
fun recordText(t: TourTeam): String = "${t.wins}-${t.losses}" + if (t.ties > 0) "-${t.ties}" else ""

/** "7 wins, 1 loss" for TalkBack. */
fun recordSpoken(t: TourTeam): String = listOfNotNull(
    "${t.wins} ${if (t.wins == 1) "win" else "wins"}", "${t.losses} ${if (t.losses == 1) "loss" else "losses"}",
    if (t.ties > 0) "${t.ties} ${if (t.ties == 1) "tie" else "ties"}" else null,
).joinToString(", ")

/** "13 Dec 2026 · 101 players · Best of 3". */
fun tournamentLine(t: Tournament): String = "${dateText(t.date)} · ${t.players} players · Best of ${t.bestOf}"

/** A tournament team the app can show and copy whole: at least one Pokémon and PT0's [usableMetaTeam] (spec 10). */
fun usableTourTeam(team: TourTeam, data: GameData): Boolean =
    team.slots.any { it.speciesId != null } && usableMetaTeam(MetaTeam("", team.slots), data)

/** The teams of [t] that [usableTourTeam] accepts, by placing; the card says how many were left out. */
fun shownTeams(t: Tournament, data: GameData): List<TourTeam> = t.teams.filter { usableTourTeam(it, data) }.sortedBy { it.placing }

/** One row of team cards on the tournament page, with its list key; each team keeps its place in the shown list. */
class TeamRow(val key: String, val teams: List<IndexedValue<TourTeam>>)

/** Keyed by position, not placing: placings can tie (two teams out in the same round), and a repeated key crashes the list. */
fun teamRows(teams: List<TourTeam>, perRow: Int): List<TeamRow> =
    teams.withIndex().chunked(perRow).map { row -> TeamRow("t-${row.first().index}", row) }

/** "1 team isn't shown: it uses Pokémon, items or moves this app's data doesn't have yet." */
fun hiddenTeamsNote(hidden: Int): String? = when (hidden) {
    0 -> null
    1 -> "1 team isn't shown: it uses Pokémon, items or moves this app's data doesn't have yet."
    else -> "$hidden teams aren't shown: they use Pokémon, items or moves this app's data doesn't have yet."
}

const val TOURNAMENT_FOLDER = "Tournament teams"
const val SP_NOTE = "Stat Points: a common spread, not the player's."

/**
 * Spec 8.3: name "<tournament> · 1st" (the tournament name is cut, never the placing), folder "Tournament teams", a note
 * with the source and the Stat Points warning. Null when the team is not [usableTourTeam]: a team is never copied in part.
 */
fun copiedTeam(t: Tournament, team: TourTeam, data: GameData, id: String): Team? {
    if (!usableTourTeam(team, data)) return null
    val sp = if (team.spGuessed) " Stat Points are a common spread, not the player's." else ""
    val suffix = " · ${ordinal(team.placing)}"
    val slots = team.slots.map { it.copy(moves = List(MOVES_PER_SLOT) { i -> it.moves.getOrNull(i) }) }
    return Team(
        id = id,
        name = t.name.take(TEAM_NAME_MAX_CHARS - suffix.length).trimEnd() + suffix,
        slots = slots + List(TEAM_SIZE - slots.size) { TeamSlot() },
        note = noteWithLink("From Limitless.$sp", t.url.ifEmpty { null }),
        folder = TOURNAMENT_FOLDER.take(FOLDER_NAME_MAX_CHARS),
    )
}

/** A tournament team's species that resolve in the data, in slot order: (species, held item). */
fun teamSpecies(team: TourTeam, data: GameData): List<Pair<Species, String?>> =
    team.slots.mapNotNull { s -> s.speciesId?.let(data.speciesById::get)?.let { it to s.item?.takeIf { i -> i in data.itemsById } } }

/** "Copy 1st place team from <tournament> to My teams". */
fun copySpoken(t: Tournament, team: TourTeam): String = "Copy ${ordinal(team.placing)} place team from ${t.name} to My teams"

/** "1st place, 7 wins, 1 loss: Floette, Incineroar, ..." for TalkBack. */
fun teamSpoken(team: TourTeam, data: GameData): String =
    "${ordinal(team.placing)} place, ${recordSpoken(team)}: " + teamSpecies(team, data).joinToString(", ") { it.first.name }
