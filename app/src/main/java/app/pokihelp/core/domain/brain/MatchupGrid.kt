package app.pokihelp.core.domain.brain

import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.speed.Order
import kotlin.math.ceil

/**
 * Every duel the planner ran: [mine] are your team's slot indices, [opp] indices into the opponent list it was given, and
 * [cells] one [DuelResult] per pair, `cells[row][col]`.
 */
data class DuelBoard(val mine: List<Int>, val opp: List<Int>, val cells: List<List<DuelResult>>)

/** One square of Battle plan's matchup grid, best to worst. [arrows]: how many up (Strong, Good) or down (Bad, Weak) arrows it shows. */
enum class GridTone(val label: String, val arrows: Int) { STRONG("Strong", 2), GOOD("Good", 1), EVEN("Even", 0), BAD("Bad", 1), WEAK("Weak", 2) }

/** One side's best move in a square: its damage range as a percent of the target's HP. */
data class GridSide(val moveId: String, val minPercent: Double, val maxPercent: Double)

/**
 * [mine]: your row Pokémon's best move into their column one; [theirs]: theirs into yours; null when it has no damaging move. The two Speeds
 * are the ones the duel was read with; 0 when not given.
 */
data class GridCell(val tone: GridTone, val order: Order, val mine: GridSide?, val theirs: GridSide?, val mySpeed: Int = 0, val theirSpeed: Int = 0)

/** [rows]: your team's slot indices; [cols]: indices into the opponent list the plan was made from; `cells[row][col]`. */
data class MatchupGrid(val rows: List<Int>, val cols: List<Int>, val cells: List<List<GridCell>>)

/** Uses to KO from full HP at the top roll; null when the move does nothing or needs more than [MAX_HITS]. */
fun hitsAtMax(maxPercent: Double): Int? {
    if (maxPercent <= 0.0) return null
    // A hair of slack so 33.33…% counts as three hits, not four.
    return ceil(100.0 / maxPercent - 1e-9).toInt().takeIf { it <= MAX_HITS }
}

/**
 * The tone of one square from the top rolls both ways and who moves first. Whoever needs fewer hits wins the race; equal hits
 * go to whoever moves first, and a Speed tie (or neither side KOing) is Even. A won race is Strong when you OHKO, or 2HKO while
 * they need 3 or more (or cannot KO); otherwise Good. A lost race mirrors it: Weak or Bad.
 */
fun gridTone(mineMax: Double, theirsMax: Double, order: Order): GridTone {
    val a = hitsAtMax(mineMax)
    val b = hitsAtMax(theirsMax)
    val race = when {
        a == null && b == null -> 0
        a == null -> -1
        b == null -> 1
        a < b -> 1
        a > b -> -1
        else -> when (order) { Order.FIRST -> 1; Order.LAST -> -1; Order.TIE -> 0 }
    }
    return when {
        race > 0 -> if (a == 1 || (a == 2 && (b == null || b >= 3))) GridTone.STRONG else GridTone.GOOD
        race < 0 -> if (b == 1 || (b == 2 && (a == null || a >= 3))) GridTone.WEAK else GridTone.BAD
        else -> GridTone.EVEN
    }
}

/** The square grid of [board]; [trickRoom] reverses Speed order (priority still goes first). Null when either side is empty. */
fun matchupGrid(board: DuelBoard?, trickRoom: Boolean = false): MatchupGrid? {
    if (board == null || board.mine.isEmpty() || board.opp.isEmpty()) return null
    val cells = board.cells.map { row ->
        row.map { d ->
            val order = if (trickRoom) d.trOrder else d.order
            val mine = d.mine?.let { GridSide(it.moveId, it.minPercent, it.maxPercent) }
            val theirs = d.theirs?.let { GridSide(it.moveId, it.minPercent, it.maxPercent) }
            GridCell(gridTone(mine?.maxPercent ?: 0.0, theirs?.maxPercent ?: 0.0, order), order, mine, theirs, d.mySpeed, d.theirSpeed)
        }
    }
    return MatchupGrid(board.mine, board.opp, cells)
}

fun orderLine(order: Order): String = when (order) { Order.FIRST -> "You move first"; Order.LAST -> "They move first"; Order.TIE -> "Speed tie" }

/** What a square says aloud: "Garchomp vs Rillaboom: Strong, you move first". */
fun gridSpoken(mine: String, theirs: String, tone: GridTone, order: Order): String =
    "$mine vs $theirs: ${tone.label}, ${orderLine(order).replaceFirstChar { it.lowercase() }}"
