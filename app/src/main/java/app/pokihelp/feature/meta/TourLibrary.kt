package app.pokihelp.feature.meta

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.ordinal
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.megaTeamForm

/** Wisp idea 12: the Teams tab lists every tournament team as one row; a tap offers these two. */
const val COPY_TO_MY_TEAMS = "Copy to my teams"
const val PLAN_AGAINST = "Plan against this team"
/** UI wave B34: short words that never cut ("With…" read "With…" at large text); the chip's ▾ says it opens a list. */
const val WITH_CHIP = "Has"
const val WITHOUT_CHIP = "Excludes"
const val NO_TEAMS_MATCH = "No teams match these filters."
const val CLEAR_FILTERS = "Clear filters"
/** The Teams tab's line in "About this data" (help behind the "?"). */
const val LIBRARY_HELP = "Tap a team to copy it to My teams or to plan your 4 against it. Has and Excludes filter by Pokémon; a Mega counts as its base Pokémon."

/** One team of the library and its place in [Tournament.teams] (placings can tie, so the planner finds it by place, not placing). */
data class LibraryTeam(val tournament: Tournament, val team: TourTeam, val index: Int)

/** Every team the app can show and copy whole ([usableTourTeam]): events as given (newest first), each event's teams by placing. */
fun libraryTeams(events: List<Tournament>, data: GameData): List<LibraryTeam> = events.flatMap { t ->
    t.teams.withIndex().filter { usableTourTeam(it.value, data) }.sortedBy { it.value.placing }.map { LibraryTeam(t, it.value, it.index) }
}

/** How many teams of [events] the library leaves out, for [hiddenTeamsNote]. */
fun hiddenLibraryTeams(events: List<Tournament>, library: List<LibraryTeam>): Int = events.sumOf { it.teams.size } - library.size

/** "1st · <Event>". */
fun libraryTitle(t: LibraryTeam): String = "${ordinal(t.team.placing)} · ${t.tournament.name}"

/** UI wave A8: a row under its event's header, "1st · 5–1" ("6–0–1" with ties); the header names the event and its date. */
fun libraryRowTitle(t: LibraryTeam): String = "${ordinal(t.team.placing)} · ${recordLine(t.team)}"

private fun recordLine(team: TourTeam): String = "${team.wins}–${team.losses}" + if (team.ties > 0) "–${team.ties}" else ""

/** One event of the library and its shown teams, in the list's order. */
data class LibraryGroup(val tournament: Tournament, val teams: List<LibraryTeam>)

/** [teams] (already filtered) grouped by event, events in the order they first appear; an event with no team left is not listed. */
fun libraryGroups(teams: List<LibraryTeam>): List<LibraryGroup> =
    teams.groupBy { it.tournament.id }.values.map { LibraryGroup(it.first().tournament, it) }

/** An event header's second line: "14 Dec · 101 players". */
fun eventLine(t: Tournament): String = "${shortDate(t.date)} · ${t.players} players"

/** "5–1 · 14 Dec" ("6–0–1" with ties). */
fun libraryLine(t: LibraryTeam): String {
    val team = t.team
    return "${recordLine(team)} · ${shortDate(t.tournament.date)}"
}

/** "2026-12-14" -> "14 Dec": the year is in the header's update line. Anything [dateText] can't read stays as it is. */
fun shortDate(date: String): String {
    val full = dateText(date)
    return if (full == date) date else full.substringBeforeLast(' ')
}

/** "1st place, 5 wins, 1 loss, Cup n, 14 Dec 2026: Sneasler, Incineroar" for TalkBack. */
fun librarySpoken(t: LibraryTeam, data: GameData): String =
    "${ordinal(t.team.placing)} place, ${recordSpoken(t.team)}, ${t.tournament.name}, ${dateText(t.tournament.date)}: " +
        teamSpecies(t.team, data).joinToString(", ") { it.first.name }

/** The species a filter compares: a Mega counts as the form its team holds (its base species; Floette-Eternal for Floette-Mega). */
fun filterKey(id: String, data: GameData): String = data.speciesById[id]?.takeIf { it.isMega }?.let { megaTeamForm(data, it) } ?: id

/** The Teams tab's filters: teams that have every [with] Pokémon and none of the [without] ones. Ids are [filterKey]s. */
data class TourFilter(val with: List<String> = emptyList(), val without: List<String> = emptyList()) {
    val isEmpty: Boolean get() = with.isEmpty() && without.isEmpty()

    /** Adds [id] to "with" (and takes it off "without"); an id already there stays once. */
    fun with(id: String, data: GameData): TourFilter = filterKey(id, data).let { k -> TourFilter((with - k) + k, without - k) }

    fun without(id: String, data: GameData): TourFilter = filterKey(id, data).let { k -> TourFilter(with - k, (without - k) + k) }

    fun removed(key: String): TourFilter = TourFilter(with - key, without - key)
}

private fun teamKeys(team: TourTeam, data: GameData): Set<String> = team.slots.mapNotNullTo(HashSet()) { s -> s.speciesId?.let { filterKey(it, data) } }

fun filterLibrary(teams: List<LibraryTeam>, filter: TourFilter, data: GameData): List<LibraryTeam> {
    if (filter.isEmpty) return teams
    return teams.filter { t -> teamKeys(t.team, data).let { k -> filter.with.all { it in k } && filter.without.none { it in k } } }
}

/** One chip of a set filter: "Has Sneasler" or "Excludes Garchomp" (with its mini sprite); a tap takes [id] off. */
data class LibraryChip(val id: String, val label: String, val with: Boolean)

fun filterChips(filter: TourFilter, data: GameData): List<LibraryChip> {
    fun name(id: String) = data.speciesById[id]?.let(::displayName) ?: id
    return filter.with.map { LibraryChip(it, "$WITH_CHIP ${name(it)}", true) } + filter.without.map { LibraryChip(it, "$WITHOUT_CHIP ${name(it)}", false) }
}

/** The picker's list: the library's Pokémon (as [filterKey]s), on the most teams first, then by name. */
fun libraryChoices(teams: List<LibraryTeam>, data: GameData): List<Species> {
    val counts = HashMap<String, Int>()
    teams.forEach { t -> teamKeys(t.team, data).forEach { counts.merge(it, 1, Int::plus) } }
    return counts.entries.mapNotNull { (id, n) -> data.speciesById[id]?.let { it to n } }
        .sortedWith(compareByDescending<Pair<Species, Int>> { it.second }.thenBy { displayName(it.first) }).map { it.first }
}

/** The planner's route key for a library team: "<tournament id>.<place in its teams>" (ids are URL-safe hex). */
fun foeKey(t: LibraryTeam): String = "${t.tournament.id}.${t.index}"

/** The library team [key] names, as the planner's foe ("2nd · <Event>"); null when the file no longer has it. */
fun tourFoe(file: TournamentFile?, key: String?): MetaTeam? {
    val id = key?.substringBeforeLast('.', "")?.takeIf { it.isNotEmpty() } ?: return null
    val index = key.substringAfterLast('.').toIntOrNull() ?: return null
    val t = file?.tournaments?.firstOrNull { it.id == id } ?: return null
    val team = t.teams.getOrNull(index) ?: return null
    return MetaTeam(libraryTitle(LibraryTeam(t, team, index)), team.slots)
}
