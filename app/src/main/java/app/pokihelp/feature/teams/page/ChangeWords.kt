package app.pokihelp.feature.teams.page

import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.isNoCost
import app.pokihelp.feature.teams.brainui.EngineReason

/*
 * How a change to the team reads wherever one is offered: its line, its reasons and their short form.
 */

/** "Slot 4: Regigigas → Incineroar", "Arcanine: Life Orb → Sitrus Berry". */
internal fun changeLine(c: Change): String = if (c.from == SET_CHECK) "${c.who}: ${c.to}" else "${c.who}: ${c.from} → ${c.to}"

/** A change's reasons as marked lines: a duel won or a job kept (✓), a duel lost or a job given up (▲). "Loses: no top-20 matchup" is no cost, so it has no line. */
internal fun changeReasons(c: Change): List<EngineReason> =
    c.reason.lines().filter { it.isNotBlank() && !isNoCost(it) }.mapIndexed { i, it ->
        // A set check says first what is wrong with the set now.
        if (i == 0 && c.from == SET_CHECK) EngineReason(it, good = true, tone = StatusTone.WARN)
        else EngineReason(it, good = !(it.startsWith("Loses") || it.startsWith("Gives up") || it.startsWith("Costs")))
    }

/** A reason in the few words a closed row has: "Beats their Sylveon: 2HKO with Wave Crash", "Loses: their Whimsicott". */
internal fun shortReason(r: EngineReason): EngineReason = r.copy(text = if (r.good) r.text.substringBefore(", ").substringBefore("; ") else r.text.substringBefore(" ("))
