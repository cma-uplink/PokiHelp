package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.PickFit
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.brain.pickFit

/**
 * [slot]'s fit with [others] (the team's other filled slots), read from their member facts ([pickFit]: the speed plan, Iron Ball and
 * weather; owner 2026-12-25). [PickFit.NONE] when the pick's species is missing from the data.
 */
internal fun slotFit(data: GameData, others: List<TeamSlot>, slot: TeamSlot): PickFit {
    val pick = memberFacts(data, slot) ?: return PickFit.NONE
    return pickFit(data, others.mapNotNull { memberFacts(data, it) }, pick)
}

/** Fit notes a Best 6 member card shows: a clash, or the plan that explains it (an Iron Ball, the fast option for when Trick Room ends). */
private val CARD_NOTE_KEYS = setOf("fit:ironball", "fit:grounded", "fit:backup")

/** The fit note a Best 6 member card shows, read against the other five: only one that explains or warns ([CARD_NOTE_KEYS], clashes). */
internal fun memberFitNote(data: GameData, slots: List<TeamSlot>, index: Int): Reason? {
    val slot = slots.getOrNull(index)?.takeIf { it.speciesId != null } ?: return null
    val fit = slotFit(data, slots.filterIndexed { i, s -> i != index && s.speciesId != null }, slot)
    return fit.notes.firstOrNull { it.key in CARD_NOTE_KEYS || fit.clashes && it.tone != app.pokihelp.core.domain.brain.Tone.GOOD }
}
