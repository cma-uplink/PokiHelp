package app.pokihelp.core.domain.brain

import app.pokihelp.feature.teams.Matchup

/**
 * The Meta check's verdict for one bring plan, read from its [BringPlan.board] (wave 2, item 2: your team against the top 20
 * tournament teams). The same rule as the brain's own Meta check: the mean answer level of their Pokémon by the brought set,
 * less 0.3 times the share of the set that loses to 3 or more of theirs. Good at 0.70, Even at 0.45, else Bad.
 */
data class BoardVerdict(
    val verdict: MatchVerdict,
    val value: Double,
    /** Their Pokémon (indices into the opponent list the plan was made from) nothing in the bring beats. */
    val unanswered: List<Int>,
    /** Their Pokémon with only one sure answer in the bring. */
    val thin: List<Int>,
    /** Your brought members (team slot indices) that lose to 3 or more of theirs. */
    val losers: List<Int>,
)

const val VERDICT_GOOD = 0.70
const val VERDICT_EVEN = 0.45

/** Even at 0.5 when the plan has no board (the stub brain, an empty side). */
fun boardVerdict(plan: BringPlan): BoardVerdict {
    val b = plan.board
    val rows = plan.bring.mapNotNull { s -> b?.mine?.indexOf(s)?.takeIf { it >= 0 } }
    if (b == null || b.opp.isEmpty() || rows.isEmpty()) return BoardVerdict(MatchVerdict.EVEN, 0.5, emptyList(), emptyList(), emptyList())
    val level = b.opp.indices.map { j -> answerLevel(rows.sumOf { b.cells[it][j].value }) }
    val losers = rows.filter { r -> b.opp.indices.count { b.cells[r][it].matchup == Matchup.LOSES } >= 3 }
    val value = level.average() - 0.3 * losers.size / rows.size
    val verdict = when { value >= VERDICT_GOOD -> MatchVerdict.GOOD; value >= VERDICT_EVEN -> MatchVerdict.EVEN; else -> MatchVerdict.BAD }
    return BoardVerdict(
        verdict, value,
        unanswered = b.opp.indices.filter { level[it] == 0.0 }.map { b.opp[it] },
        thin = b.opp.indices.filter { level[it] > 0.0 && level[it] < 1.0 }.map { b.opp[it] },
        losers = losers.map { b.mine[it] },
    )
}
