package app.pokihelp.feature.meta

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.FixSearch
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamMatchups
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.matchupFacts
import app.pokihelp.core.domain.displayName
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

/** The watchlist's fixes ([watchFixes]: Pokémon, Berries and swaps against the attacks that hurt) as options, most gained first. */
fun fixOptions(brain: TeamBrain, data: GameData, team: Team, threat: ThreatSet, checkCancel: () -> Unit = {}): List<FixOption> {
    val start = brain.score(team.slots, checkCancel).total
    return watchFixes(brain, data, team.slots, threat, checkCancel).flatMap { it.fixes }.distinctBy { it.spoken }.mapNotNull { f ->
        checkCancel()
        val next = applyFix(data, team, f.fix)?.team ?: return@mapNotNull null
        optionOf(brain, data, team.slots, next.slots, brain.score(next.slots, checkCancel).total - start, f.spoken) { now -> applyFix(data, now, f.fix) }
    }.sortedByDescending { it.gain }
}

/** The one change that beats the foe with the form id [foe] outright, by the rules of the team page's Fix ([FixSearch]); null when there is none or the time ran out. */
fun bestFix(brain: TeamBrain, data: GameData, team: Team, foe: String, checkCancel: () -> Unit = {}): FixOption? {
    val b = brain as? DefaultTeamBrain ?: return null
    val m = TeamMatchups(b, team.slots).of(foe) ?: return null
    val fix = FixSearch(b, team.slots, anchorFromName(data, team.name, team.slots)).fix(m, checkCancel) ?: return null
    val full = team.slots + List((app.pokihelp.core.data.TEAM_SIZE - team.slots.size).coerceAtLeast(0)) { TeamSlot() }
    val next = applyChanges(full, listOf(fix.change))
    val spoken = if (fix.change.kind == ChangeKind.SWAP) "Swap ${fix.change.to} in for ${fix.change.from}" else "Give ${fix.change.who} ${fix.change.to} for ${fix.change.from}"
    return optionOf(b, data, full, next, fix.after - fix.before, spoken, changeButton(fix.change), fix.costs?.lineSequence()?.first()) { now ->
        // Only on the slot it was worked out for: an edit made since the search leaves the team alone.
        if (now.slots.getOrNull(fix.change.slot) != full[fix.change.slot]) null
        else Applied(now.copy(slots = now.slots.mapIndexed { i, s -> if (i == fix.change.slot) next[i] else s }), if (fix.change.kind == ChangeKind.SWAP) "Swapped ${fix.change.from} for ${fix.change.to}" else "${fix.change.who} now has ${fix.change.to}")
    }
}

private fun changeButton(c: Change): String = when (c.kind) { ChangeKind.SWAP -> "Swap in"; ChangeKind.ITEM -> "Give"; else -> "Add" }

/** [options] with [best] first; the same change is not listed twice. */
fun withBest(options: List<FixOption>, best: FixOption?): List<FixOption> =
    if (best == null) options else listOf(best) + options.filterNot { it.speciesId == best.speciesId && it.after == best.after && it.before == best.before }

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
