package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.changesBetween
import app.pokihelp.core.domain.brain.fitMetaSeeds
import app.pokihelp.core.domain.brain.improveClash
import app.pokihelp.core.domain.brain.wholeFit

/**
 * "Only tune the sets": one best set per member, never two answers. Fit whole team does the work, and it already starts from Optimize vs
 * meta's sets and never ends below them ([fitMetaSeeds]), so the two tools are one here. [team] has no lock marks; [guard] puts the locked
 * parts back in every set that is tried. [only]: one place, or null for all.
 */
internal fun tunedTeam(b: DefaultTeamBrain, team: List<TeamSlot>, guard: LockGuard, only: Int?, open: Set<Int>, cancel: () -> Unit, onMember: (Int, Int) -> Unit): List<TeamSlot> {
    val places = open.filterTo(HashSet()) { only == null || it == only }
    if (places.isEmpty()) return team
    wholeFit(b, team, onMember = onMember, checkCancel = cancel, only = places, hold = guard::hold)?.let { return it.slots }
    // A Pokémon on its own: there is no team to fit it to, so the set that does best against the top foes.
    val i = places.first()
    val now = b.score(team).total
    return fitMetaSeeds(b, team, i, checkCancel = cancel).map { s -> team.toMutableList().also { it[i] = guard.hold(i, s) } }
        .filter { guard.allows(it) && improveClash(b.data, it, team) == null }.map { it to b.score(it).total }.filter { it.second > now + TUNE_MIN }.maxByOrNull { it.second }?.first ?: team
}

/** A set on its own is only replaced by one that scores this much more. */
private const val TUNE_MIN = 0.5

/** The rows from [start] to [end], one per place: a new set and its new item are one answer. */
internal fun wholeRows(data: GameData, start: List<TeamSlot>, end: List<TeamSlot>): List<Change> = changesBetween(data, start, end).groupBy { it.slot }.map { (i, rows) ->
    rows.singleOrNull() ?: rows.first().copy(kind = ChangeKind.SET, from = rows.joinToString(" · ") { it.from }, to = rows.joinToString(" · ") { it.to }, apply = { s ->
        val b = end[i]
        s.copy(item = b.item, moves = b.moves, ability = b.ability, nature = b.nature, sp = b.sp)
    })
}
