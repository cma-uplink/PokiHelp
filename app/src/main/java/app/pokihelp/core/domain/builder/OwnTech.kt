package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.anchorSlot
import app.pokihelp.core.domain.brain.archetypeOf
import app.pokihelp.core.domain.brain.improveClash
import app.pokihelp.core.domain.brain.jobBreak
import app.pokihelp.core.domain.brain.pickFit
import app.pokihelp.core.domain.brain.pickPlan
import app.pokihelp.core.domain.brain.stapleMove
import app.pokihelp.core.domain.brain.swapCandidates
import app.pokihelp.core.domain.brain.teamPlan
import app.pokihelp.feature.teams.battleSpecies

/*
 * Techs for your own team (0.82.0): a fun tech the team has one half of already, with the partner it takes. Only told when the team's grade
 * goes up with it.
 */

/**
 * One tech for a team. [line]: Torkoal can do "Fast Eruption" with Alakazam; [tech]: what to do and what it wins; [to]: the team with it.
 * [add]: who comes in, null when only sets change; [leaves]: who goes for it, null on a free place. [before], [after]: the team's score;
 * on a team that is not complete, [before] is the score with the best other pick in that place.
 */
data class OwnTech(
    val line: String, val tech: FunTech, val to: List<TeamSlot>, val before: Double, val after: Double, val add: String?, val leaves: String?,
    val changed: List<String> = emptyList(), val full: Boolean = true,
)

/** What a tech has to add to the team's score before it is told. */
private const val OWN_TECH_MIN = 1.0
/** Teams scored in full per tech, from the best estimates. */
private const val OWN_FULL = 2
private const val OWN_FROM = 3

/** The tech that raises the grade of [slots] most, or null: fewer than [OWN_FROM] Pokémon, a plan of its own already, or none that helps. [main]: the Pokémon the team is built around. CPU work. */
fun ownTech(b: DefaultTeamBrain, slots: List<TeamSlot>, main: String? = null, cancel: () -> Unit = {}): OwnTech? {
    val data = b.data
    val team = (slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)
    val filled = team.indices.filter { team[it].speciesId != null }
    if (!b.doubles || b.threats.isEmpty() || filled.size < OWN_FROM || filled.any { i -> team[i].moves.all { it == null } } || teamPlan(b, team, techs = true, cancel) != null) return null
    val free = team.indices.firstOrNull { team[it].speciesId == null }
    val anchor = anchorSlot(data, team, main)
    val megas = team.indices.filter { battleSpecies(data, team[it])?.isMega == true }
    val style = archetypeOf(data, team)

    fun fits(next: List<TeamSlot>, came: Int?): Boolean {
        if (improveClash(data, next, team) != null || free == null && archetypeOf(data, next) != style) return false
        if (team.indices.any { team[it].speciesId != null && next[it] != team[it] && jobBreak(next.toMutableList().also { l -> l[it] = team[it] }, it, next[it], b::member) != null }) return false
        // No staple goes for a tech either.
        if (filled.any { i -> next[i].speciesId == team[i].speciesId && team[i].moves.indices.any { p -> team[i].moves[p].let { it != null && it !in next[i].moves } && b.member(team[i])?.let { stapleMove(b, b.membersOf(team), team[i], it, p) } == true } }) return false
        val m = came?.let { b.member(next[it]) } ?: return came == null
        val others = b.membersOf(next.filterIndexed { i, _ -> i != came })
        return !pickFit(data, others, m, pickPlan(others)).clashes
    }

    /** [t]'s sets put on the team, every way that is allowed: a set of its own in its place, the new one on a free place or for somebody else. */
    fun teams(t: FunTech): List<Triple<List<TeamSlot>, Int?, Int?>> {
        val at = t.slots.map { s -> team.indexOfFirst { it.speciesId == s.speciesId } }
        if (at.none { it >= 0 } || at.count { it < 0 } > 1) return emptyList()
        val base = team.toMutableList()
        // The one the team is for and the Mega give up nothing to help another.
        if (t.slots.indices.any { k -> k != t.star && (at[k] == anchor || at[k] in megas) && at[k] >= 0 && helps(team[at[k]], t.slots[k]) }) return emptyList()
        t.slots.forEachIndexed { k, s -> if (at[k] >= 0) base[at[k]] = own(team[at[k]], s) ?: return emptyList() }
        val new = at.indexOf(-1).takeIf { it >= 0 }?.let { t.slots[it] } ?: return listOf(Triple(base, null, null))
        val places = if (free != null) listOf(free) else team.indices.filter { it !in at && it != anchor && it !in megas && team[it].keep.isEmpty() && team[it].locks == SlotLocks.NONE }
        return places.map { i -> Triple(base.toMutableList().also { it[i] = new.copy(locks = SlotLocks.NONE, keep = emptySet()) }, i, if (free != null) null else i) }
    }

    /** An item held twice goes from the tech's Pokémon that can do without it; null when none can. */
    fun items(t: FunTech, next: List<TeamSlot>): List<TeamSlot>? {
        val out = next.toMutableList()
        for (s in t.slots) {
            val i = out.indexOfFirst { it.speciesId == s.speciesId }
            val held = out.withIndex().filter { it.index != i }.mapNotNullTo(HashSet()) { it.value.item }
            if (i < 0 || out[i].item != null && out[i].item !in held) continue
            if (s.locks.item) return null
            out[i] = out[i].copy(item = freeItem(b, out[i], held, choice = false) ?: return null)
        }
        return out
    }

    var before: Double? = null
    fun now(): Double = before ?: (
        // A free place: the best the app would put there without a tech, or any Pokémon at all would count as a gain.
        if (free == null) b.score(team).total
        else swapCandidates(b, team, free, cancel, HashMap()).map { s -> team.toMutableList().also { it[free] = s } }.sortedByDescending { b.estimate(it).total }.take(OWN_FULL)
            .maxOfOrNull { cancel(); b.score(it).total } ?: b.score(team).total
        ).also { before = it }

    return ownTechs(b, team, cancel).mapNotNull { t ->
        teams(t).mapNotNull { (next, came, left) -> items(t, next)?.takeIf { fits(it, came) }?.let { Triple(it, came, left) } }
            .sortedByDescending { cancel(); b.estimate(it.first).total }.take(OWN_FULL)
            .map { cancel(); it to b.score(it.first).total }.filter { it.second >= now() + OWN_TECH_MIN }.maxByOrNull { it.second }
            // The Game plan has to start with it too, or the line would promise what the plan leaves out.
            ?.takeIf { (x, _) -> teamPlan(b, x.first, techs = true, cancel)?.starters?.any { m -> t.slots.any { it.speciesId == m.slot.speciesId } } == true }
            ?.let { (x, v) -> told(b, t, team, x.first, x.second, x.third, now(), v, free == null) }
    }.maxByOrNull { it.after }
}

/** [s] is not the set [was] has: it would change for somebody else. */
private fun helps(was: TeamSlot, s: TeamSlot) = was.moves.toSet() != s.moves.toSet() || was.item != s.item || was.sp != s.sp || was.nature != s.nature

/** [was] with what the tech's [s] needs, or null when the player holds on to something it would change. */
private fun own(was: TeamSlot, s: TeamSlot): TeamSlot? {
    val l = was.locks
    if (was.keep.any { it in was.moves.indices && was.moves[it] !in s.moves } || l.item && was.item != s.item || l.ability && was.ability != s.ability ||
        l.nature && was.nature != s.nature || l.points && was.sp != s.sp) return null
    return s.copy(locks = was.locks, keep = was.keep.mapNotNullTo(HashSet()) { k -> s.moves.indexOf(was.moves.getOrNull(k)).takeIf { it >= 0 } })
}

private fun told(b: DefaultTeamBrain, t: FunTech, team: List<TeamSlot>, next: List<TeamSlot>, came: Int?, left: Int?, before: Double, after: Double, full: Boolean): OwnTech {
    fun name(s: TeamSlot) = b.member(s)?.name ?: s.speciesId.orEmpty()
    val parts = t.slots.map { s -> next.first { it.speciesId == s.speciesId } }
    val mine = parts.filter { p -> came == null || p != next[came] }.map(::name)
    val add = came?.let { name(next[it]) }
    val line = if (add != null) "${mine.joinToString(" and ")} can do \"${t.name}\" with $add" else "${mine.joinToString(" and ")} can do \"${t.name}\""
    val changed = parts.filter { p -> came == null || p != next[came] }.filter { p -> team.none { it == p } }.map(::name)
    return OwnTech(line, t, next, before, after, add, left?.let { name(team[it]) }, changed, full)
}
