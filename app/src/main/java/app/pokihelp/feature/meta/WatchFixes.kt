package app.pokihelp.feature.meta

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.domain.brain.Bans
import app.pokihelp.core.domain.brain.CHANGE_MIN
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.FixSearch
import app.pokihelp.core.domain.brain.ImproveRules
import app.pokihelp.core.domain.brain.MEGA_TRADE_MIN
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamMatchups
import app.pokihelp.core.domain.brain.anchorSlot
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.crowdedJobs
import app.pokihelp.core.domain.brain.fitsPlan
import app.pokihelp.core.domain.brain.guardLossNote
import app.pokihelp.core.domain.brain.improveClash
import app.pokihelp.core.domain.brain.keptJobNote
import app.pokihelp.core.domain.brain.limitedJobs
import app.pokihelp.core.domain.brain.matchupFacts
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.page.anchorFromName
import app.pokihelp.feature.teams.weakness.Applied
import app.pokihelp.feature.teams.weakness.applyFix

/**
 * One row of the Fix sheet (M6b): the Pokémon it is about ([speciesId], [name]), what goes ([before], null for an empty place) and what
 * comes ([after]), the team score it gains ([gain], null when no brain scored it) and what the team gives up ([cost], null for nothing).
 * [button] is "Add" for a move, "Swap in" for a Pokémon, "Give" for an item. [apply] gives null when it no longer fits the team.
 */
class FixOption(
    val speciesId: String, val name: String, val before: String?, val after: String, val gain: Double?, val cost: String?, val button: String, val spoken: String,
    val apply: (Team) -> Applied?,
)

/**
 * What a change to [team] must keep, by the rules of Improve team and of the team page's Fix ([ImproveRules], [FixSearch]): the Mega, the
 * plan, every job and the crowded-role limits; nothing the user marked "Don't suggest" comes in; the Pokémon a "Built around" team is
 * built around stays, and so does a slot with a locked move.
 */
internal class FixGuard(brain: TeamBrain, private val data: GameData, team: Team) {
    private val b = brain as? DefaultTeamBrain
    val slots = sixSlots(team)
    private val facts: (TeamSlot) -> Member? = b?.let { it::member } ?: { memberFacts(data, it) }
    private val rules = ImproveRules(data, slots, facts, b?.bans ?: Bans.NONE)
    private val before = slots.map { s -> s.takeIf { it.speciesId != null }?.let(facts) }
    private val crowded = crowdedJobs(before.filterNotNull().map(::limitedJobs))

    /** The slots nobody is swapped out of. */
    val stay: Set<Int> = slots.indices.filterTo(HashSet()) { slots[it].keep.isNotEmpty() } + listOfNotNull(anchorSlot(data, slots, anchorFromName(data, team.name, slots)), rules.megaAt)

    fun allowed(next: List<TeamSlot>, i: Int): Boolean {
        val swap = next[i].speciesId != slots[i].speciesId
        if (swap && i in stay) return false
        if (battleSpecies(data, slots[i])?.isMega == true && battleSpecies(data, next[i])?.isMega != true) return false // its Mega Stone is not a free item
        if (!rules.allowed(next) || !fitsPlan(data, next, i, slots)) return false
        val inc = facts(next[i]) ?: return false
        return !swap || crowdedJobs(before.filterIndexed { j, m -> j != i && m != null }.map { limitedJobs(it!!) } + limitedJobs(inc)) and crowded.inv() == 0
    }

    /** Whether [gain] points pay for the change: more than nothing, and a clear gain where it takes a setter's or a guard's place or loses a more used foe. */
    fun pays(next: List<TeamSlot>, i: Int, gain: Double): Boolean {
        if (gainText(gain).second != true) return false
        val rare = b != null && next[i].speciesId != slots[i].speciesId && next[i].speciesId?.let(b::useLine) == null
        if ((rare || keptJobNote(slots, i, next[i], facts) != null || guardLossNote(slots, i, next[i], facts) != null) && gain < MEGA_TRADE_MIN) return false
        return b == null || gain >= CHANGE_MIN || slots[i].speciesId == null || !matchupFacts(b, slots, next, i).outweighed
    }
}

private fun sixSlots(team: Team): List<TeamSlot> = (team.slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)

/**
 * The watchlist's fixes ([watchFixes]: Pokémon, Berries and swaps against the attacks that hurt) as options, most gained first. Only those
 * that raise the team score and keep the team's rules ([FixGuard]).
 */
fun fixOptions(brain: TeamBrain, data: GameData, team: Team, threat: ThreatSet, checkCancel: () -> Unit = {}): List<FixOption> {
    val guard = FixGuard(brain, data, team)
    val start = brain.score(guard.slots, checkCancel).total
    return watchFixes(brain, data, guard.slots, threat, checkCancel, guard.stay).flatMap { it.fixes }.distinctBy { it.spoken }.mapNotNull { f ->
        checkCancel()
        val next = applyFix(data, team.copy(slots = guard.slots), f.fix)?.team?.slots ?: return@mapNotNull null
        val i = next.indices.firstOrNull { next[it] != guard.slots[it] } ?: return@mapNotNull null
        if (!guard.allowed(next, i)) return@mapNotNull null
        val gain = brain.score(next, checkCancel).total - start
        if (!guard.pays(next, i, gain)) return@mapNotNull null
        // Only on the slot it was worked out for: an edit made since leaves the team alone.
        optionOf(brain, data, guard.slots, next, gain, f.spoken) { now -> if (now.slots.getOrNull(i) != guard.slots[i]) null else applyFix(data, now, f.fix) }
    }.sortedByDescending { it.gain }
}

/**
 * The one change that beats the foe with the form id [foe] outright, by the rules of the team page's Fix ([FixSearch]); null when there is
 * none, it gains nothing, or the time ran out.
 */
fun bestFix(brain: TeamBrain, data: GameData, team: Team, foe: String, checkCancel: () -> Unit = {}): FixOption? {
    val b = brain as? DefaultTeamBrain ?: return null
    val full = sixSlots(team)
    val m = TeamMatchups(b, full).of(foe) ?: return null
    val fix = FixSearch(b, full, anchorFromName(data, team.name, full)).fix(m, checkCancel) ?: return null
    if (gainText(fix.after - fix.before).second != true) return null
    val next = applyChanges(full, listOf(fix.change))
    val spoken = if (fix.change.kind == ChangeKind.SWAP) "Swap ${fix.change.to} in for ${fix.change.from}" else "Give ${fix.change.who} ${fix.change.to} for ${fix.change.from}"
    return optionOf(b, data, full, next, fix.after - fix.before, spoken, changeButton(fix.change), fix.costs?.lineSequence()?.first()) { now ->
        if (now.slots.getOrNull(fix.change.slot) != full[fix.change.slot]) null
        else Applied(now.copy(slots = now.slots.mapIndexed { i, s -> if (i == fix.change.slot) next[i] else s }), if (fix.change.kind == ChangeKind.SWAP) "Swapped ${fix.change.from} for ${fix.change.to}" else "${fix.change.who} now has ${fix.change.to}")
    }
}

/** What Undo needs: the slot a fix changed on team [teamId], as it [was] and as it is [now]. */
data class FixUndo(val teamId: String, val slot: Int, val was: TeamSlot, val now: TeamSlot)

/** What changed from [before] to [after], for Undo; null when nothing did. */
internal fun undoOf(before: Team, after: Team): FixUndo? =
    after.slots.indices.firstOrNull { before.slots.getOrNull(it) != after.slots[it] }?.let { FixUndo(before.id, it, before.slots.getOrNull(it) ?: TeamSlot(), after.slots[it]) }

/** [team] with the one slot of [undo] put back and every other edit kept; null when that slot changed since, or the old set now breaks a team rule. */
internal fun undoFix(data: GameData, team: Team, undo: FixUndo): Team? {
    if (team.slots.getOrNull(undo.slot) != undo.now) return null
    val slots = team.slots.mapIndexed { i, s -> if (i == undo.slot) undo.was else s }
    return if (improveClash(data, slots, team.slots) != null) null else team.copy(slots = slots)
}

private fun changeButton(c: Change): String = when (c.kind) { ChangeKind.SWAP -> "Swap in"; ChangeKind.ITEM -> "Give"; else -> "Add" }

/** [options] with [best] in its place, most gained first; the same change is not listed twice. */
fun withBest(options: List<FixOption>, best: FixOption?): List<FixOption> =
    if (best == null || options.any { it.speciesId == best.speciesId && it.after == best.after && it.before == best.before }) options else (options + best).sortedByDescending { it.gain }

/** The option that turns [before] into [after]: what changed on its one slot, in words. Null when nothing did. */
internal fun optionOf(
    brain: TeamBrain?, data: GameData, before: List<TeamSlot>, after: List<TeamSlot>, gain: Double?, spoken: String, button: String? = null, cost: String? = null,
    apply: (Team) -> Applied?,
): FixOption? {
    val i = after.indices.firstOrNull { before.getOrNull(it) != after[it] } ?: return null
    val old = before.getOrNull(i) ?: TeamSlot()
    val new = after[i]
    val id = new.speciesId ?: return null
    fun item(s: TeamSlot) = s.item?.let { data.itemsById[it]?.name ?: it }
    fun ability(s: TeamSlot) = s.ability?.let { data.abilitiesById[it]?.name ?: it }
    fun moves(ids: List<String?>, but: List<String?>) = ids.filterNotNull().filter { it !in but }.joinToString(", ") { data.movesById[it]?.name ?: it }.ifEmpty { null }
    val swap = old.speciesId != new.speciesId
    val (from, to) = when {
        swap -> old.speciesId?.let { displayName(data, it) } to displayName(data, id)
        old.moves != new.moves -> moves(old.moves, new.moves) to (moves(new.moves, old.moves) ?: return null)
        old.item != new.item -> item(old) to (item(new) ?: return null)
        old.ability != new.ability -> ability(old) to (ability(new) ?: return null)
        else -> old.nature.displayName to new.nature.displayName
    }
    // What the change gives up: the caller's words, else the first matchup the brain says it loses, else the thing itself.
    val lost = cost ?: (brain as? DefaultTeamBrain)?.takeIf { old.speciesId != null }?.let { matchupFacts(it, before, after, i).costLines.firstOrNull() } ?: from?.takeIf { !swap }?.let { "You lose $it" }
    return FixOption(id, displayName(data, id), from, to, gain, lost, button ?: if (swap) (if (from == null) "Add" else "Swap in") else if (old.item != new.item) "Give" else "Add", spoken, apply)
}

/** "+0.9" or "−1.2": points of the team score, and whether it rose (null: no change at one decimal). */
internal fun gainText(gain: Double): Pair<String, Boolean?> {
    val n = String.format(java.util.Locale.ROOT, "%.1f", kotlin.math.abs(gain))
    return if (n == "0.0") "0.0" to null else if (gain > 0) "+$n" to true else "−$n" to false
}
