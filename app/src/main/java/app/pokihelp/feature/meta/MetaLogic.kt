package app.pokihelp.feature.meta

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.data.meta.movers
import app.pokihelp.core.data.meta.ordinal
import app.pokihelp.core.data.meta.usableSlot
import app.pokihelp.feature.dex.displayName
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.pro.percentText
import app.pokihelp.feature.pro.trendSpoken
import app.pokihelp.feature.teams.FOLDER_NAME_MAX_CHARS
import app.pokihelp.feature.teams.NOTE_MAX_CHARS
import app.pokihelp.feature.teams.TEAM_NAME_MAX_CHARS

/** One usage entry that resolves in the game data. [mover]: its Movers row when it has one (rising, falling or new). */
data class UsageRow(val mon: UsageMon, val species: Species, val name: String, val mover: MoverRow?) {
    val id: String get() = species.id
    /** What TalkBack hears for the whole row: "Rank 1, Sneasler, 41.4 percent, up 5.8 points". */
    val spoken: String get() = listOfNotNull(
        "Rank ${mon.rank}", name, percentText(mon.usage).removeSuffix("%").replace("<", "under ") + " percent",
        mover?.let { trendSpoken(it.kind, it.delta) },
    ).joinToString(", ")
}

/** Usage rows by rank; entries whose id is not in [data] are skipped (spec 10). */
fun usageRows(format: UsageFormat, data: GameData): List<UsageRow> {
    val moved = movers(format).associateBy { it.mon.id }
    return format.pokemon.sortedWith(compareBy({ it.rank }, { it.id })).mapNotNull { m ->
        val sp = data.speciesById[m.id] ?: return@mapNotNull null
        UsageRow(m, sp, displayName(sp), moved[m.id])
    }
}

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

fun moverSections(rows: List<UsageRow>): MoverSections {
    fun of(kind: Mover) = rows.filter { it.mover?.kind == kind }.sortedWith(
        when (kind) {
            Mover.RISING -> compareBy({ -it.mover!!.delta }, { it.id })
            Mover.FALLING -> compareBy({ it.mover!!.delta }, { it.id })
            Mover.NEW -> compareBy({ it.mon.rank }, { it.id })
        },
    )
    return MoverSections(of(Mover.RISING), of(Mover.FALLING), of(Mover.NEW))
}

/** "Usage from Reg M-C. Pokémon new in Reg M-D have no numbers yet." when the usage regulation is not the app's. */
fun regulationNote(format: UsageFormat, appRegulation: String): String? =
    if (format.regulation.equals(appRegulation, ignoreCase = true)) null
    else "Usage from ${format.regulation}. Pokémon new in $appRegulation have no numbers yet."

/** Movers compare with last month; when last month was another regulation, say so. */
fun compareNote(format: UsageFormat): String? =
    if (format.month in format.regChanges) "Last month was a different regulation, so these changes compare across regulations." else null

/** "Compared with Oct 2026" for the Movers cards; null when there is only one month. */
fun compareMonth(format: UsageFormat): String? = format.months.dropLast(1).lastOrNull()?.let { "Compared with ${monthText(it)}" }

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

/** The slots of a tournament team the data can use (spec 10: unknown ids are skipped), padded to six. */
fun usableSlots(team: TourTeam, data: GameData): List<TeamSlot> {
    val kept = team.slots.filter { it.speciesId != null && usableSlot(it, data) }.take(TEAM_SIZE)
        .map { it.copy(moves = List(MOVES_PER_SLOT) { i -> it.moves.getOrNull(i) }) }
    return kept + List(TEAM_SIZE - kept.size) { TeamSlot() }
}

const val TOURNAMENT_FOLDER = "Tournament teams"
const val SP_NOTE = "Stat Points: a common spread, not the player's."

/** Spec 8.3: name "<tournament> · 1st", folder "Tournament teams", a note with the source and the Stat Points warning. */
fun copiedTeam(t: Tournament, team: TourTeam, data: GameData, id: String): Team {
    val source = t.url.ifEmpty { "Limitless" }
    val sp = if (team.spGuessed) " Stat Points are a common spread, not the player's." else ""
    return Team(
        id = id,
        name = "${t.name} · ${ordinal(team.placing)}".take(TEAM_NAME_MAX_CHARS),
        slots = usableSlots(team, data),
        note = "From Limitless: $source.$sp".take(NOTE_MAX_CHARS),
        folder = TOURNAMENT_FOLDER.take(FOLDER_NAME_MAX_CHARS),
    )
}

/** A tournament team's species that resolve in the data, in slot order: (species, held item). */
fun teamSpecies(team: TourTeam, data: GameData): List<Pair<Species, String?>> =
    team.slots.mapNotNull { s -> s.speciesId?.let(data.speciesById::get)?.let { it to s.item?.takeIf { i -> i in data.itemsById } } }

/** "1st place, 7 wins, 1 loss: Floette, Incineroar, ..." for TalkBack. */
fun teamSpoken(team: TourTeam, data: GameData): String =
    "${ordinal(team.placing)} place, ${recordSpoken(team)}: " + teamSpecies(team, data).joinToString(", ") { it.first.name }
