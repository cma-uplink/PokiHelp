package app.pokihelp.feature.home

import kotlin.math.roundToInt
import app.pokihelp.feature.drills.streakText
import app.pokihelp.feature.drills.streakOn
import app.pokihelp.feature.drills.scoreText
import app.pokihelp.feature.drills.scoreOn
import app.pokihelp.feature.drills.QuizState
import app.pokihelp.core.domain.drills.DRILL_COUNT
import app.pokihelp.core.data.meta.TopThreats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.mascot.MascotCue
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.data.meta.LiveMovers
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.data.meta.Tournament
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.feature.meta.UsageRow
import app.pokihelp.feature.pro.percentText
import app.pokihelp.feature.meta.buildMetaState
import app.pokihelp.feature.meta.liveMoverSections
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.meta.liveHeaderText
import app.pokihelp.feature.meta.shownTeams
import app.pokihelp.feature.meta.usageRows
import app.pokihelp.feature.pro.usageSourceText
import app.pokihelp.feature.ranked.GoalProgress
import app.pokihelp.feature.ranked.Season
import app.pokihelp.feature.ranked.WinLoss
import app.pokihelp.feature.ranked.currentSeason
import app.pokihelp.feature.ranked.goalProgress
import app.pokihelp.feature.ranked.seasonMatches
import app.pokihelp.feature.ranked.winLoss
import app.pokihelp.feature.teams.ThreatLevel
import app.pokihelp.feature.teams.page.AnalysisInput
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.feature.teams.page.foesLabel
import app.pokihelp.feature.teams.page.threatsPart
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.feature.teams.TypeCoverage
import app.pokihelp.feature.teams.brainui.GradeView
import app.pokihelp.feature.teams.brainui.gradeView
import app.pokihelp.feature.teams.teamDefenders
import app.pokihelp.feature.teams.teamDefense
import app.pokihelp.feature.tracker.TrackerSession
import app.pokihelp.feature.tracker.TrackerStage
import app.pokihelp.ui.Routes
import kotlin.coroutines.cancellation.CancellationException
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/** Teams Home pages through; with more than this, the last page leads to all of them. */
const val MAX_HOME_TEAMS = 5
const val MAX_ATTENTION = 2
const val MAX_HOME_MOVERS = 3

/** The usage file changed since Home last saw it. Unknown on either side is not new, so the first launch isn't "new data". */
fun hasNewMeta(current: String?, lastSeen: String?): Boolean = current != null && lastSeen != null && current != lastSeen

/** Whether Home has new meta data: null (undecided) while the meta files still load with no usage file yet; after loading, none is not new. */
fun homeNewData(loaded: Boolean, current: String?, lastSeen: String?): Boolean? =
    if (current == null && !loaded) null else hasNewMeta(current, lastSeen)

/** A greeting (or the new-data surprise) counts once the spot really showed it; one dropped for width waits for a visit that shows it. */
fun homeGreetedBy(cue: MascotCue, spotShown: Boolean): Boolean = spotShown && cue.moment != null

/** Set once Home has greeted: held for the app process, so rotating or coming back to Home doesn't greet again. */
@Volatile internal var homeGreeted = false

/** Edited last first; teams with no saved version keep the list's order after those. */
fun recentTeams(teams: List<Team>, editedAt: Map<String, Long>): List<Team> = teams.sortedByDescending { editedAt[it.id] ?: 0L }

/** Home's order of [recentTeams]: a team without a Pokémon waits behind the real ones. */
fun homeTeams(teams: List<Team>): List<Team> = teams.sortedBy { t -> t.slots.all { it.speciesId == null } }

/** Something on a team to look at, and the [route] of the screen that fixes it. */
@kotlinx.serialization.Serializable
data class Attention(val text: String, val route: String)

/** What a team's card adds once it is worked out. [grade] null: the team brain is unavailable. [fine]: the one line shown when [attention] is empty. */
/** [source]: where the threats it checked come from ("Top 6 · Smogon, Nov 2026"); null when there were none to check. */
/** [sourceUrl]: set when the threats are live ladder data, so [source] carries their credit and links to their site. */
/** [top]: how many threats were checked; [liveDate]: "22 Dec 2026" when they are live ladder data; [usageLabel]: the usage source's name (null: the sample order). */
@kotlinx.serialization.Serializable
data class TeamGlance(
    val grade: GradeView?, val attention: List<Attention>, val fine: String = FINE, val source: String? = null, val sourceUrl: String? = null,
    val top: Int = 0, val liveDate: String? = null, val usageLabel: String? = null,
    /** The slots weak to the first type of the weak-spot line, marked on the card; empty when that line is not shown. */
    val weakSlots: Set<Int> = emptySet(),
)

/** Where a glance's threats come from, so the card puts the right source line under the team (the live credit is only for live data). */
enum class GlanceSourceKind { LIVE, SMOGON, SAMPLE }

/** Null when there were no threats to check, so nothing to name. */
fun glanceSourceKind(g: TeamGlance): GlanceSourceKind? = when {
    g.source == null -> null
    g.liveDate != null -> GlanceSourceKind.LIVE
    g.usageLabel == null -> GlanceSourceKind.SAMPLE
    else -> GlanceSourceKind.SMOGON
}

const val FINE = "No shared weakness, beats all top threats"
const val FINE_UNCHECKED = "No shared weakness" // no list of top threats to check against

/** Types the merged weak-spot line names before it ends in "+N more". */
internal const val MAX_OPEN_TYPES = 3

/**
 * Every weak spot in one line, worst first: one type "Weak to Rock: 2 of 6" ([filled] Pokémon on the team), several with one
 * count "Weak to Ground, Rock: 2 each", else "Weak to Rock: 3, Ice: 2"; past [MAX_OPEN_TYPES] types, "+N more". Null when there is none.
 */
fun weakToLine(weak: List<TypeCoverage>, filled: Int): String? {
    if (weak.isEmpty()) return null
    val shown = weak.take(MAX_OPEN_TYPES)
    val more = (weak.size - shown.size).takeIf { it > 0 }?.let { " +$it more" }.orEmpty()
    val names = when {
        shown.size == 1 -> "${shown[0].type}: ${shown[0].weak} of $filled"
        shown.map { it.weak }.distinct().size == 1 -> shown.joinToString { it.type } + ": ${shown[0].weak} each"
        else -> shown.joinToString { "${it.type}: ${it.weak}" }
    }
    return "Weak to $names$more"
}

/** The team's weak spots, the ones half the team or more is weak to first; [defense] comes worst first. */
private fun weakSpots(defense: List<TypeCoverage>): List<TypeCoverage> = defense.filter { it.weakSpot }.partition { it.weak * 2 >= TEAM_SIZE }.let { (big, small) -> big + small }

/** The slots of [slots] whose Pokémon is weak to [type], counted as the team's defense is (types and ability). */
internal fun slotsWeakTo(data: GameData, slots: List<TeamSlot>, type: String): Set<Int> =
    slots.indices.filterTo(LinkedHashSet()) { i -> teamDefense(data.typeChart, teamDefenders(data, listOf(slots[i]))).any { it.type == type && it.weak > 0 } }

/**
 * At most [MAX_ATTENTION] lines, worst first: the team's weak spots merged into one "Weak to …" line (first when half the team
 * or more is weak to one of them), the most used Pokémon nobody beats, empty slots, then further unanswered threats.
 * [defense] and [unanswered] come worst first.
 */
fun attentionLines(teamId: String, filled: Int, defense: List<TypeCoverage>, unanswered: List<Species>): List<Attention> {
    val empty = TEAM_SIZE - filled
    val slots = Attention(if (empty == 1) "1 slot empty" else "$empty slots empty", Routes.team(teamId)).takeIf { empty > 0 }
    if (filled == 0) return listOfNotNull(slots)
    val weak = weakSpots(defense)
    // One line for every weak spot; it opens the team's Defense tab, a foe without an answer the Threats tab.
    val open = weakToLine(weak, filled)?.let { Attention(it, Routes.team(teamId, TeamTab.DEFENSE)) }
    val threats = unanswered.map { Attention("No answer to ${displayName(it)}", Routes.team(teamId, TeamTab.THREATS)) }
    val lead = if (weak.any { it.weak * 2 >= TEAM_SIZE }) listOfNotNull(open, threats.firstOrNull(), slots) else listOfNotNull(threats.firstOrNull(), slots, open)
    return (lead + threats.drop(1)).take(MAX_ATTENTION)
}

/** How many of the most used Pokémon Home checks a team against: a glance, lighter than the team page's full list. */
internal const val HOME_THREATS = 6

/**
 * The top [threatIds] (the first [HOME_THREATS] known ones) no member of [team] beats, judged as the Threats tab does. Home's line
 * and the team alerts both call it, so they never disagree. CPU work: not for the main thread.
 */
fun unansweredThreats(
    team: Team, data: GameData, doubles: Boolean, brain: TeamBrain, threatIds: List<String>, checkCancel: () -> Unit = {}, usage: UsageFormat? = null,
): List<Species> {
    val filled = team.slots.count { it.speciesId in data.speciesById }
    val threats = threatIds.filter { it in data.speciesById }.take(HOME_THREATS)
    // The Threats tab's own judge, foes and sets ([usage]'s most used), so Home never disagrees with the team page.
    return if (filled == 0 || threats.isEmpty()) emptyList()
        else threatsPart(AnalysisInput(data, emptySet(), team.slots, doubles, brain, Foes.Top(threats, null, usage))) { checkCancel() }.rows.filter { it.level == ThreatLevel.DANGER }.map { it.species }
}

/**
 * The team editor's own numbers for [team]: grade, shared weak spots, and the [threatIds] no member beats. [label] and [updated]
 * name the threats' source as the team page's top list does (null label: the sample order). CPU work: not for the main thread.
 */
fun teamGlance(
    team: Team, data: GameData, doubles: Boolean, brain: TeamBrain, threatIds: List<String>, checkCancel: () -> Unit = {}, usage: UsageFormat? = null,
    label: String? = null, updated: String? = null,
): TeamGlance {
    val filled = team.slots.count { it.speciesId in data.speciesById }
    val threats = threatIds.filter { it in data.speciesById }.take(HOME_THREATS)
    val unanswered = unansweredThreats(team, data, doubles, brain, threatIds, checkCancel, usage)
    val score = try { brain.score(team.slots, checkCancel) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
    // Live threats carry their credit in full ("Top 6 · Battle data provided by ... · updated 22 Dec 2026"), with the link.
    val source = threats.takeIf { it.isNotEmpty() }?.let { if (updated != null) "Top ${it.size} · ${liveHeaderText(updated)}" else foesLabel(Foes.Top(it, label, usage, updated = null)) }
    val defense = teamDefense(data.typeChart, teamDefenders(data, team.slots))
    val lines = attentionLines(team.id, filled, defense, unanswered)
    val worst = weakSpots(defense).firstOrNull()?.type?.takeIf { lines.any { l -> l.text.startsWith("Weak to ") } }
    return TeamGlance(
        score?.let(::gradeView), lines, if (threats.isEmpty()) FINE_UNCHECKED else FINE, source,
        sourceUrl = BATTLE_DATA_SITE.takeIf { updated != null && source != null },
        top = threats.size, liveDate = updated?.let { dateText(it) }, usageLabel = label,
        weakSlots = worst?.let { slotsWeakTo(data, team.slots, it) }.orEmpty(),
    )
}

/** The daily quiz on Home: today's [score] once it was played, the days in a row, and how many questions are [answered] while some are left. */
data class QuizNow(val score: Int? = null, val streak: Int = 0, val answered: Int? = null)

/** [state] as of [day], the phone's own day, read as the Train page reads it. */
fun quizNow(state: QuizState, day: Long): QuizNow = QuizNow(state.record?.scoreOn(day), state.record?.streakOn(day) ?: 0, state.unfinished(day)?.picks?.size)

/** What the quiz is at, in the Train page's own words: "3 of 10 answered · 5 days in a row". */
fun quizCaption(q: QuizNow): String = listOfNotNull(
    if (q.answered != null) "${q.answered} of $DRILL_COUNT answered" else if (q.score == null) "$DRILL_COUNT questions" else "Again tomorrow",
    q.streak.takeIf { it > 0 }?.let(::streakText),
).joinToString(" · ")

/** What a tap leads to: the score once the quiz was played. */
fun quizAction(q: QuizNow): String = if (q.answered != null) "Continue" else q.score?.let { scoreText(it, DRILL_COUNT) } ?: "Start"

/** A Pokémon that is rising on the live ladder and that [team] has trouble with: [title] says how far it rose, [caption] who answers it. */
data class RiserNow(val team: HomeTeam, val species: Species, val title: String, val caption: String)

/**
 * The one line about [team]: the Pokémon of [top] (the list the Threats tab checks) that rose the most since the phone's own snapshot
 * and that nobody on the team answers, else the one that a single member answers; null when there is none. The answers are counted by
 * the Threats tab's own judge on the same sets, so the line never says something else than the tab it opens. CPU work: not for the main thread.
 */
fun riserNow(data: GameData, team: HomeTeam, doubles: Boolean, brain: TeamBrain, top: TopThreats, movers: LiveMovers, checkCancel: () -> Unit = {}): RiserNow? {
    val listed = top.ids.toSet()
    val rising = liveMoverSections(movers, data).rising.filter { it.id in listed && it.mover!!.places }.sortedByDescending { it.mover!!.delta }
    if (rising.isEmpty()) return null
    val foes = Foes.Top(rising.map { it.id }, top.label, top.format, updated = top.updated)
    val judged = threatsPart(AnalysisInput(data, emptySet(), team.slots, doubles, brain, foes)) { checkCancel() }.rows.associateBy { it.foe }
    val rows = rising.mapNotNull { r -> judged[r.id]?.let { r to it } }
    val (riser, threat) = rows.firstOrNull { it.second.level == ThreatLevel.DANGER } ?: rows.firstOrNull { it.second.level == ThreatLevel.SPEED } ?: rows.firstOrNull { it.second.level == ThreatLevel.WATCH } ?: return null
    val name = team.item.name.ifBlank { "Your team" }
    return RiserNow(
        team, riser.species, "${riser.name} is up ${riser.mover!!.delta.roundToInt()} places since ${dateText(movers.since).substringBeforeLast(' ')}", // a month ago at most, so the year says nothing
        if (threat.level == ThreatLevel.DANGER) "$name has no answer to it" else if (threat.level == ThreatLevel.SPEED) "$name beats it only if you move first" else "Only ${displayName(threat.best.species)} answers it on $name",
    )
}

enum class PickUpKind { BATTLE, CALC, POKEMON }

/** "Pick up where you left off". [wordings]: longest first, the card shows the first that fits two lines; [species]: the Pokémon's sprite. */
data class PickUp(val kind: PickUpKind, val wordings: List<String>, val route: String, val species: Species? = null)

/** Two wins for a side, or three games played. */
private fun setOver(s: TrackerSession): Boolean =
    s.gameNumber >= 3 || listOf(MatchResult.WIN, MatchResult.LOSS).any { r -> s.games.count { it.result == r } >= 2 }

/** The battle being tracked: its turn, or the next game of its set. Null when there is none to go on with. */
fun battlePickUp(battle: TrackerSession?): PickUp? {
    if (battle == null) return null
    if (battle.game.result != null) // a Best of 3 between games, or over and not closed yet
        return if (setOver(battle)) null else PickUp(PickUpKind.BATTLE, listOf("Continue set, game ${battle.gameNumber + 1}"), Routes.tracker())
    if (battle.stage == TrackerStage.SETUP) return null
    val where = if (battle.stage == TrackerStage.PREVIEW) "team preview" else "turn ${battle.game.turns.size}"
    return PickUp(PickUpKind.BATTLE, listOf("Continue battle, $where", "Battle, $where"), Routes.tracker())
}

/** The last calc, else the last Pokémon opened when there is no battle to go on with either; null when there is none of them. */
fun pickUp(calc: CalcInputs?, lastSpecies: String?, data: GameData, battle: Boolean = false): PickUp? {
    val attacker = calc?.let { data.speciesById[it.attacker.speciesId]?.let(::displayName) }
    val defender = calc?.let { data.speciesById[it.defender.speciesId]?.let(::displayName) }
    if (attacker != null && defender != null) {
        val move = calc.attacker.moveId?.let { data.movesById[it]?.name }
        return PickUp(PickUpKind.CALC, listOfNotNull(move?.let { "$attacker, $it vs $defender" }, "$attacker vs $defender"), Routes.CALC)
    }
    if (battle) return null
    return lastSpecies?.let(data.speciesById::get)?.let { PickUp(PickUpKind.POKEMON, listOf("Back to ${displayName(it)}", displayName(it)), Routes.pokemon(it.id), it) }
}

/**
 * The month's biggest [movers] and the newest tournament's winner; either may be missing, never both. The source is the movers', or the winner's without any.
 * [moversTitle] says what the movers are (they are not the most used); [dataRegulation]: the Smogon movers' regulation, so the page's
 * footer warns when it is not the app's (null for live data and the winner alone).
 * [top]: with live ladder data, its top ranks instead of movers (it has no history to move), under its own source.
 */
data class MetaNow(
    val movers: List<UsageRow>, val label: String, val source: String, val sourceUrl: String?, val winner: Pair<Tournament, TourTeam>?, val winnerLabel: String,
    val moversTitle: String? = null, val dataRegulation: String? = null, val top: List<UsageRow> = emptyList(),
    /** The tournament file's own source, named under the winner; set whenever there is a winner, never the ladder's. */
    val winnerSource: String? = null, val winnerUrl: String? = null,
) {
    /** The usage rows the card lists: the movers, or the live top ranks. */
    val rows: List<UsageRow> get() = movers.ifEmpty { top }
}

const val MOVERS_TITLE = "Biggest movers since last month"
const val LIVE_TOP_TITLE = "Top of the ladder"

/** "Biggest movers since 15 Dec 2026": live movers, compared with the phone's own snapshot from [since]. */
fun liveMoversTitle(since: String): String = "Biggest movers since ${dateText(since)}"

/** [MetaNow.moversTitle] short enough for the end of the Meta now header: "Movers since 15 Dec 2026". */
fun moversCaption(title: String): String = if (title.startsWith("Biggest movers")) "Movers" + title.removePrefix("Biggest movers") else title

/** One line of Home's credit footer, each source written once at the end of the page. */
sealed interface HomeCredit {
    /** Live ladder data: the credit, the format and the newest date ([updated], "22 Dec 2026") the page shows. */
    data class Live(val updated: String) : HomeCredit
    /** Smogon usage: its line, led by the regulation warning when [dataRegulation] is not the app's. */
    data class Usage(val label: String, val source: String, val url: String?, val dataRegulation: String? = null) : HomeCredit
    /** Sample threats or usage: the Sample tag. */
    data object Sample : HomeCredit
    /** The tournament file's source (Limitless), for the winner. */
    data class Tournaments(val label: String, val source: String, val url: String?) : HomeCredit
}

/** "22 Dec 2026" as a sortable number, null when it is not in that form. */
private fun shownDateKey(date: String): Int? {
    val (d, m, y) = date.split(' ').takeIf { it.size == 3 } ?: return null
    val month = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec").indexOf(m).takeIf { it >= 0 } ?: return null
    return (y.toIntOrNull() ?: return null) * 10_000 + month * 100 + (d.toIntOrNull() ?: return null)
}

/**
 * The footer's lines for what Home shows: the [glances] of the team cards on screen and [meta]'s ladder rows and winner. The live
 * credit once whenever the glances or the ladder are live, with the newest date; then Smogon (the ladder's line before a glance's),
 * the Sample tag, and the tournaments' source, each only when that data is on screen and each once.
 */
fun homeCredits(glances: Collection<TeamGlance>, meta: MetaNow?): List<HomeCredit> {
    val ladder = meta?.takeIf { it.rows.isNotEmpty() }
    val livePrefix = "$BATTLE_DATA_CREDIT · updated "
    val ladderLive = ladder?.source?.takeIf { it.startsWith(livePrefix) }?.removePrefix(livePrefix)
    val liveDates = listOfNotNull(ladderLive) + glances.filter { glanceSourceKind(it) == GlanceSourceKind.LIVE }.mapNotNull { it.liveDate }
    val live = liveDates.maxByOrNull { shownDateKey(it) ?: Int.MIN_VALUE }?.let { HomeCredit.Live(it) }
    val ladderSample = ladder != null && ladderLive == null && ladder.label == SAMPLE_LABEL
    val usage = ladder?.takeIf { ladderLive == null && !ladderSample }?.let { HomeCredit.Usage(it.label, it.source, it.sourceUrl, it.dataRegulation) }
        ?: glances.firstOrNull { glanceSourceKind(it) == GlanceSourceKind.SMOGON }?.let { HomeCredit.Usage(it.usageLabel!!, it.source!!, null) }
    val sample = HomeCredit.Sample.takeIf { ladderSample || glances.any { glanceSourceKind(it) == GlanceSourceKind.SAMPLE } }
    val tournaments = meta?.let { m -> m.winnerSource?.takeIf { m.winner != null }?.let { HomeCredit.Tournaments(m.winnerLabel, it, m.winnerUrl) } }
    return listOfNotNull(live, usage, sample, tournaments)
}

/**
 * Null when there is nothing to show. Tournament teams are Doubles only, so Singles shows the movers alone. [shown] is
 * MetaRepository.shownUsage: live ladder data replaces the Smogon movers, so one card never mixes the two sources.
 * [movers]: MetaRepository.liveMovers; with live data shown they are the card's rows (places moved), else its top ranks.
 */
fun metaNow(data: GameData, usage: UsageFile?, tournaments: TournamentFile?, doubles: Boolean, shown: ShownUsage? = null, movers: LiveMovers? = null): MetaNow? {
    // The newest tournament whose winning team this app's data can show and copy whole.
    val winner = tournaments?.takeIf { doubles }?.tournaments?.firstNotNullOfOrNull { t -> shownTeams(t, data).firstOrNull { it.placing == 1 }?.let { t to it } }
    val live = shown?.takeIf { it.live }
    val winnerSource = tournaments?.source.takeIf { winner != null }
    val winnerUrl = tournaments?.sourceUrl.takeIf { winner != null }
    val liveFormat = live?.format
    if (live != null && liveFormat != null) {
        val source = sourceLabel(live = true, updated = dateText(live.updated.orEmpty()))
        val m = movers?.let { liveMoverSections(it, data) }
        val liveMoved = m?.let { (it.rising + it.falling).sortedByDescending { r -> abs(r.mover!!.delta) } + it.new }.orEmpty().take(MAX_HOME_MOVERS)
        if (liveMoved.isNotEmpty()) return MetaNow(
            liveMoved, BATTLE_DATA_NAME, source, BATTLE_DATA_SITE, winner, tournaments?.label.orEmpty(), liveMoversTitle(movers!!.since),
            winnerSource = winnerSource, winnerUrl = winnerUrl,
        )
        val top = usageRows(liveFormat, data).take(MAX_HOME_MOVERS)
        if (top.isNotEmpty()) return MetaNow(
            emptyList(), BATTLE_DATA_NAME, source, BATTLE_DATA_SITE, winner,
            tournaments?.label.orEmpty(), LIVE_TOP_TITLE, top = top, winnerSource = winnerSource, winnerUrl = winnerUrl,
        )
        return winner?.let { MetaNow(emptyList(), tournaments.label, tournaments.source, tournaments.sourceUrl, it, tournaments.label, winnerSource = winnerSource, winnerUrl = winnerUrl) }
    }
    val s = buildMetaState(data, usage, null, doubles)
    val moved = (s.movers.rising + s.movers.falling).sortedByDescending { abs(it.mover!!.delta) }
    val movers = (moved + s.movers.new).take(MAX_HOME_MOVERS)
    if (movers.isEmpty() && winner == null) return null
    val format = s.format.takeIf { movers.isNotEmpty() } // with no movers the source is the tournament's
    return if (format != null) MetaNow(movers, usage!!.label, usageSourceText(usage.label, format), usage.sourceUrl, winner, tournaments?.label.orEmpty(), MOVERS_TITLE, format.regulation, winnerSource = winnerSource, winnerUrl = winnerUrl)
    else MetaNow(movers, tournaments!!.label, tournaments.source, tournaments.sourceUrl, winner, tournaments.label, winnerSource = winnerSource, winnerUrl = winnerUrl)
}

/** How old the data on the page is, for the offline line: the live data's date, else the usage month; null when neither is known. */
fun homeDataDate(credits: List<HomeCredit>): String? =
    credits.firstNotNullOfOrNull { (it as? HomeCredit.Live)?.updated } ?: credits.firstNotNullOfOrNull { c -> (c as? HomeCredit.Usage)?.let { USAGE_MONTH.find(it.source)?.value } }

private val USAGE_MONTH = Regex("""(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec) \d{4}""")

/** What a ladder row shows at its right: a rank, places moved, or (Smogon) the percent with its trend and no bar (Q53). */
sealed interface LadderValue {
    data class Rank(val rank: Int) : LadderValue
    data class Places(val mover: MoverRow) : LadderValue
    data class Usage(val percent: String, val mover: MoverRow?) : LadderValue
}

fun ladderValue(row: UsageRow): LadderValue {
    val places = row.mover?.takeIf { it.places }
    return when {
        row.rankOnly && places != null -> LadderValue.Places(places)
        row.rankOnly -> LadderValue.Rank(row.mon.rank)
        else -> LadderValue.Usage(percentText(row.mon.usage), row.mover)
    }
}

private val SEASON_GOAL_LABELS = listOf("Win rate", "Matches", "Rating", "Wins", "Rank")

/** A goal's text split into its label and value ("Wins" to "1 of 20"); no known label: the whole text, no value. The text itself stays for TalkBack. */
fun seasonGoalParts(text: String): Pair<String, String> {
    val label = SEASON_GOAL_LABELS.firstOrNull { text.startsWith("$it ") } ?: return text to ""
    return label to text.substring(label.length + 1)
}

/** [goal]: the one closest to done, null when every goal is done or there is none. */
data class SeasonNow(val name: String, val record: WinLoss, val goal: GoalProgress?)

/** The season running [today], once it has a match; else null. */
fun seasonNow(seasons: List<Season>, matches: List<MatchRecord>, today: LocalDate, zone: ZoneId): SeasonNow? {
    val season = currentSeason(seasons, today) ?: return null
    val played = seasonMatches(season, matches, zone).ifEmpty { return null }
    return SeasonNow(season.name, winLoss(played), season.goals.map { goalProgress(it, season, played) }.filter { !it.done }.maxByOrNull { it.fraction })
}
