package app.pokihelp.feature.battle

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BringPlan
import app.pokihelp.core.domain.brain.DuelBoard
import app.pokihelp.core.domain.brain.GridCell
import app.pokihelp.core.domain.brain.GridSide
import app.pokihelp.core.domain.brain.GridTone
import app.pokihelp.core.domain.brain.MatchupGrid
import app.pokihelp.core.domain.brain.MetaMatchup
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.matchupGrid
import app.pokihelp.core.designsystem.rollRange
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.inWords

/*
 * The Battle plan's short lines (design 0.51, V1 to V3). Each says in a few words what the planner's own duels and reasons say; the
 * whole reasons stand in the sheet behind the row. Nothing here is worked out anew.
 */

/** A bring line longer than this gives the count instead of the names, so it stays on one line of a 360dp phone. */
private const val SHORT_LINE = 44

/** A square won: Strong or Good. */
internal val GridTone.won: Boolean get() = this == GridTone.STRONG || this == GridTone.GOOD
internal val GridTone.lost: Boolean get() = this == GridTone.WEAK || this == GridTone.BAD

private fun List<Reason>.of(prefix: String) = firstOrNull { it.key.startsWith(prefix) }?.text?.substringAfter(": ", "")?.ifBlank { null }

/**
 * Why [slot] comes along: its job from the plan, whom it beats in the matchup grid by name or by number, and a foe it OHKOs. [opponent]
 * names the foe of an index of the plan's opponents.
 */
fun bringShort(data: GameData, plan: BringPlan, slot: Int, mine: List<TeamSlot>, opponent: (Int) -> String?): String {
    val id = mine.getOrNull(slot)?.speciesId.orEmpty()
    val job = plan.reasons.of("bring:$id:job")?.substringBefore(" for ")
    val grid = matchupGrid(plan.board, plan.trickRoom)
    val r = grid?.rows?.indexOf(slot) ?: -1
    val best = "Best fourth for this matchup"
    if (grid == null || r < 0) return job ?: best
    val won = grid.cols.indices.filter { grid.cells[r][it].tone.won }
    val names = won.mapNotNull { opponent(grid.cols[it]) }
    val of = grid.cols.size
    if (won.isEmpty()) return job ?: plan.reasons.of("bring:$id")?.takeIf { it.startsWith("speed tie") }?.capital() ?: best
    val count = "${won.size} of their $of"
    if (job != null) return "$job, beats ${names.singleOrNull() ?: count}"
    val named = "Beats ${names.joinToString(", ")}"
    if (won.size <= 3 && named.length <= SHORT_LINE) return named
    val ko = won.firstOrNull { plan.board?.cells?.get(r)?.get(it)?.mine?.uses == 1 }?.let { opponent(grid.cols[it]) }
    return ko?.let { "Beats ${won.size}, OHKOs their $it" }?.takeIf { it.length <= SHORT_LINE } ?: "Beats $count"
}

/** "Fake Out and Trick Room on turn 1": the plan's lead reason without its details. */
fun leadShort(plan: BringPlan): String? = plan.reasons.of("lead")?.substringBefore("; ")?.let { t ->
    val jobs = t.removeSuffix(" on turn 1").split(" + ")
    (if (jobs.size > 1) inWords(jobs) + " on turn 1" else t).capital()
}

/** "Beat Kingambit and Sneasler": the first two foes the back pair beats. */
fun backShort(plan: BringPlan): String? = plan.reasons.of("back")?.let { t ->
    val under = if (t.startsWith("under Trick Room ")) " under Trick Room" else ""
    val names = t.substringAfter("beat their ").split(", ", " and ")
    "Beat ${inWords(names.take(2))}$under"
}

/** Why those in [home] stay there: a foe they all lose to, else that your picks beat what they beat. */
fun homeShort(plan: BringPlan, home: List<Int>, opponent: (Int) -> String?): String {
    val board = plan.board ?: return "Your picks answer more"
    val rows = home.map { board.mine.indexOf(it) }.filter { it >= 0 }
    fun at(r: Int, j: Int) = board.cells[r][j].let { if (plan.trickRoom) it.trMatchup else it.matchup }
    val foe = board.opp.indices.firstOrNull { j -> rows.isNotEmpty() && rows.all { at(it, j) == Matchup.LOSES } }?.let { opponent(board.opp[it]) }
    if (foe != null) return when (rows.size) { 1 -> "Loses to $foe"; 2 -> "Both lose to $foe"; else -> "All lose to $foe" }
    val picks = plan.bring.map { board.mine.indexOf(it) }.filter { it >= 0 }
    val covered = board.opp.indices.all { j -> rows.none { at(it, j) == Matchup.WINS } || picks.any { at(it, j) == Matchup.WINS } }
    return if (covered) "Your picks beat all ${if (rows.size == 1) "it beats" else "they beat"}" else "Your picks answer more"
}

/** "Their Tailwind and sun": what their likely leads do on turn 1, at most two things. */
fun foeLeadShort(plan: BringPlan): String =
    if (plan.foeLeadJobs.isEmpty()) "Their strongest pair" else "Their ${inWords(plan.foeLeadJobs.take(2))}"

private fun String.capital() = replaceFirstChar { it.uppercaseChar() }

/** The tapped square's heading: "Garchomp beats Mega Charizard Y". */
fun squareTitle(mine: String, theirs: String, tone: GridTone): String = when {
    tone.won -> "$mine beats $theirs"
    tone.lost -> "$mine loses to $theirs"
    else -> "$mine and $theirs are even"
}

private fun hit(data: GameData, side: GridSide): String =
    "${data.movesById[side.moveId]?.name ?: side.moveId} ${rollRange(side.minPercent, side.maxPercent)}"

/** Both best hits: "Rock Slide 101–121%, its Solar Beam 49–58%". */
fun squareHits(data: GameData, cell: GridCell): String {
    val a = cell.mine?.let { hit(data, it) } ?: "No damaging move"
    val b = cell.theirs?.let { "its ${hit(data, it)}" } ?: "it has no damaging move"
    return "$a, $b"
}

/** Who moves first and why: "Garchomp first · 253 vs 152"; "· priority" where the Speeds alone would say otherwise. */
fun squareOrder(mine: String, theirs: String, cell: GridCell, trickRoom: Boolean): String {
    val (a, b) = cell.mySpeed to cell.theirSpeed
    val speeds = if (a > 0 && b > 0) " · $a vs $b" else ""
    val bySpeed = when { a == b -> Order.TIE; (a > b) != trickRoom -> Order.FIRST; else -> Order.LAST }
    return when (cell.order) {
        Order.TIE -> "Speed tie$speeds"
        else -> "${if (cell.order == Order.FIRST) mine else theirs} first" + if (speeds.isEmpty() || bySpeed == cell.order) speeds else " · priority"
    }
}

/** The squares whose mark changes between [a] and [b], as row to column: they blink once when Trick Room is switched. */
fun changedSquares(a: MatchupGrid, b: MatchupGrid): Set<Pair<Int, Int>> =
    if (a.rows != b.rows || a.cols != b.cols) emptySet()
    else a.cells.indices.flatMap { r -> a.cells[r].indices.filter { c -> a.cells[r][c].tone != b.cells[r][c].tone }.map { r to it } }.toSet()

/** A foe on the top teams that few of your six beat: on how many [teams], and [only] the one that does (null: none). */
data class SureAnswer(val foe: TeamSlot, val name: String, val teams: Int, val only: Int?)

/**
 * The foes of [matchups] that at most one of your six beats on every team they are on, no answer first, then the one on the most teams.
 * Read from the plans' own duels ([DuelBoard]), all six of yours counted, not only the four of one plan; a plan
 * under Trick Room is read under it.
 */
fun sureAnswers(data: GameData, matchups: List<MetaMatchup>): List<SureAnswer> {
    class Seen(val foe: TeamSlot, var teams: Int = 0, val winners: MutableSet<Int> = mutableSetOf(), var most: Int = 0)
    val seen = LinkedHashMap<String, Seen>()
    matchups.forEach { m ->
        val board = m.plan.board ?: return@forEach
        board.opp.forEachIndexed { j, o ->
            val slot = m.team.slots.getOrNull(o)?.takeIf { it.speciesId != null } ?: return@forEachIndexed
            val winners = board.mine.filterIndexed { r, _ -> board.cells[r][j].let { if (m.plan.trickRoom) it.trMatchup else it.matchup } == Matchup.WINS }
            val s = seen.getOrPut(nameOf(data, slot)) { Seen(slot) }
            s.teams++
            s.winners += winners
            s.most = maxOf(s.most, winners.size)
        }
    }
    return seen.entries.filter { it.value.most <= 1 && it.value.winners.size <= 1 }
        .map { (name, s) -> SureAnswer(s.foe, name, s.teams, s.winners.singleOrNull()) }
        .sortedWith(compareBy<SureAnswer> { it.only != null }.thenByDescending { it.teams }.thenBy { it.name })
}

/** "Only one sure answer to Sneasler", "No sure answer to Sneasler". */
fun sureAnswerLine(a: SureAnswer): String = (if (a.only == null) "No sure answer to " else "Only one sure answer to ") + a.name

/** "1st · Winter Cup 12" as its event and its place; a name without a place stays whole. */
fun eventAndPlace(name: String): Pair<String, String?> {
    val place = name.substringBefore(" · ", "")
    return if (place.firstOrNull()?.isDigit() == true) name.substringAfter(" · ") to place else name to null
}

/** "Good 11 · Even 6 · Bad 3". */
fun metaCounts(list: List<MetaMatchup>): String =
    app.pokihelp.core.domain.brain.MatchVerdict.entries.joinToString(" · ") { v -> "${v.label} ${list.count { it.verdict == v }}" }

/** [slot] without what [data] no longer has; empty when its species is gone (a data update while their team is entered). */
fun knownSlot(data: GameData, slot: TeamSlot): TeamSlot = if (slot.speciesId !in data.speciesById) TeamSlot() else slot.copy(
    ability = slot.ability?.takeIf { it in data.abilitiesById }, item = slot.item?.takeIf { it in data.itemsById }, moves = slot.moves.map { m -> m?.takeIf { it in data.movesById } },
)
