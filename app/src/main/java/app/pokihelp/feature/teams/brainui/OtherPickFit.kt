package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.SLOW_BASE_SPEED
import app.pokihelp.core.domain.brain.SpeedPlan
import app.pokihelp.core.domain.brain.TAILWIND_FAST
import app.pokihelp.core.domain.brain.TRICK_ROOM_TOO_FAST
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.feature.teams.battleSpecies

/**
 * The speed plan of the Pokémon a pick would join (owner 2026-12-25: a fast Intimidate user does not fit a Trick Room team).
 * Unlike the grade's [app.pokihelp.core.domain.brain.speedPlan], a Trick Room setter alone is enough: the team is built to use it.
 * Both setters, or neither: [SpeedPlan.NONE].
 */
internal fun pickPlan(others: List<TeamSlot>): SpeedPlan {
    val trickRoom = others.any { "trickroom" in it.moves }
    val tailwind = others.any { "tailwind" in it.moves }
    return when {
        trickRoom && !tailwind -> SpeedPlan.TRICK_ROOM
        tailwind && !trickRoom -> SpeedPlan.TAILWIND
        else -> SpeedPlan.NONE
    }
}

/** A pick's fit with [pickPlan]: its [note] (one line, or null) and how far it moves in the list ([rank], team score points). */
data class SpeedNote(val note: Reason?, val rank: Int)

/** How far a pick that clashes with the plan drops in the list, and how far one that fits it rises (team score points). */
internal const val PLAN_CLASH_RANK = -3
internal const val PLAN_FIT_RANK = 1

/**
 * [slot]'s fit with [plan], by its battle form's base Speed: under Trick Room slow fits ([SLOW_BASE_SPEED] and below) and fast
 * ([TRICK_ROOM_TOO_FAST] and up) is a backup for when it ends; under Tailwind fast ([TAILWIND_FAST] and up) fits and a Trick Room
 * setter clashes. The displayed team score never changes; only the order does.
 */
internal fun speedNote(data: GameData, plan: SpeedPlan, slot: TeamSlot): SpeedNote {
    val spe = battleSpecies(data, slot)?.baseStats?.spe ?: return SpeedNote(null, 0)
    return when (plan) {
        SpeedPlan.TRICK_ROOM -> when {
            spe <= SLOW_BASE_SPEED -> SpeedNote(Reason("plan:slow", "Slow: moves first under Trick Room", 0.0, Tone.GOOD), PLAN_FIT_RANK)
            spe >= TRICK_ROOM_TOO_FAST -> SpeedNote(Reason("plan:fast", "Fast: for when Trick Room ends", 0.0, Tone.INFO), PLAN_CLASH_RANK)
            else -> SpeedNote(null, 0)
        }
        SpeedPlan.TAILWIND -> when {
            "trickroom" in slot.moves -> SpeedNote(Reason("plan:clash", "Trick Room clashes with Tailwind", 0.0, Tone.WARN), PLAN_CLASH_RANK)
            spe >= TAILWIND_FAST -> SpeedNote(Reason("plan:fast", "Fast: makes the most of Tailwind", 0.0, Tone.GOOD), PLAN_FIT_RANK)
            else -> SpeedNote(null, 0)
        }
        SpeedPlan.NONE -> SpeedNote(null, 0)
    }
}
