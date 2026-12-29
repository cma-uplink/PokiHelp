package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.improveClash

/*
 * Applying what an engine found to the team as it is now, and taking back only that. An engine works on a copy of the team; the team may
 * have changed before the user taps Apply or Undo.
 */

/** The team changed on a slot an engine wants to change: nothing is applied. */
internal const val TEAM_CHANGED = "The team changed meanwhile. Run it again."

/** Undo comes too late: somebody edited one of the slots since. */
internal const val SLOTS_CHANGED_SINCE = "The team changed since. Undo in the bar takes back one change at a time."

/** What an engine changed: each slot as it [was] and as it is [now], by its place on the team. */
internal class SlotsChange(val was: Map<Int, TeamSlot>, val now: Map<Int, TeamSlot>)

/** What differs between the team an engine worked on ([from]) and the one it proposes ([to]); empty when nothing does. */
internal fun slotsChange(from: List<TeamSlot>, to: List<TeamSlot>): SlotsChange {
    val at = to.indices.filter { from.getOrElse(it) { TeamSlot() } != to[it] }
    return SlotsChange(at.associateWith { from.getOrElse(it) { TeamSlot() } }, at.associateWith { to[it] })
}

/**
 * [current] with [change] made, every other slot as it is now; null when a slot it changes is no longer the one it was worked out for,
 * or the changed team would break a team rule it does not break now.
 */
internal fun applySlots(data: GameData, current: List<TeamSlot>, change: SlotsChange): List<TeamSlot>? = put(data, current, change.was, change.now)

/** [current] with [change] taken back; null when one of its slots changed since, or the old sets now break a team rule. */
internal fun undoSlots(data: GameData, current: List<TeamSlot>, change: SlotsChange): List<TeamSlot>? = put(data, current, change.now, change.was)

private fun put(data: GameData, current: List<TeamSlot>, old: Map<Int, TeamSlot>, new: Map<Int, TeamSlot>): List<TeamSlot>? {
    val full = (current + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)
    if (new.isEmpty() || old.any { (i, s) -> full[i] != s }) return null
    val next = full.mapIndexed { i, s -> new[i] ?: s }
    return next.takeIf { improveClash(data, it, full) == null }
}
