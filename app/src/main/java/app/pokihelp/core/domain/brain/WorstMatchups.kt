package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot

/**
 * One top foe against the whole team. [rank]: its place in the threats (1 = most used). [beatenBy]: the members that beat it;
 * [losesTo]: the members that lose to it. [trouble]: usage-weighted, 0 = fully answered.
 */
data class FoeMatchup(val foe: Member, val rank: Int, val beatenBy: List<Member>, val losesTo: List<Member>, val trouble: Double)

/**
 * Every top-N foe, worst first; ties by rank. It reads the cells and the weights of the Meta threats part
 * ([TeamScorer.threatTrouble]), so the first foe is the one that part takes the most points for. Empty for an empty team.
 */
fun worstMatchups(brain: DefaultTeamBrain, slots: List<TeamSlot>): List<FoeMatchup> {
    val ms = brain.membersOf(slots)
    if (ms.isEmpty()) return emptyList()
    val trickRoom = ms.any { Role.TRICK_ROOM in it.roles }
    val cells = ms.map { it.cellsOn(ms, trickRoom, brain.doubles) }
    val trouble = brain.scorer.threatTrouble(ms)
    return brain.threats.mapIndexed { k, foe ->
        FoeMatchup(foe, k + 1, ms.filterIndexed { i, _ -> beats(cells[i][k]) }, ms.filterIndexed { i, _ -> loses(cells[i][k]) }, trouble[k])
    }.sortedWith(compareBy({ -it.trouble }, { it.rank }))
}
