package app.pokihelp.core.domain.brain

/**
 * How a team means to move first ("Fits my team" 2.0, spec 2026-12-24). It decides which speed-control sources count: under
 * Trick Room, Tailwind, Icy Wind, paralysis and Choice Scarf make the foe slower or the team faster, so the foe moves first.
 * The grade ([speedPlan]) uses the first three. Picks ([pickPlan], owner 2026-12-25) also tell [FAST] (fast with no Tailwind:
 * naturally fast, Icy Wind, Choice Scarf) and [DUAL] (a Trick Room setter plus a fast mode for when Trick Room ends).
 */
enum class SpeedPlan { TRICK_ROOM, TAILWIND, NONE, FAST, DUAL }

/**
 * [ms]' plan: [SpeedPlan.TRICK_ROOM] with a Trick Room setter and at least 2 slow members ([SLOW_BASE_SPEED]),
 * [SpeedPlan.TAILWIND] with a Tailwind setter and no Trick Room setter, else [SpeedPlan.NONE]. A team with both setters is
 * mixed: none, so it keeps the old rules (every source counts).
 */
fun speedPlan(ms: List<Member>): SpeedPlan {
    val trickRoom = ms.any { Role.TRICK_ROOM in it.roles }
    val tailwind = ms.any { Role.TAILWIND in it.roles }
    return when {
        trickRoom && tailwind -> SpeedPlan.NONE
        trickRoom && ms.count { it.slow } >= 2 -> SpeedPlan.TRICK_ROOM
        tailwind -> SpeedPlan.TAILWIND
        else -> SpeedPlan.NONE
    }
}

/** Whether [source] helps this plan: under Trick Room only Trick Room (a second setter is backup); in a fast mode all but Trick Room. */
fun SpeedPlan.counts(source: SpeedSource): Boolean = when (this) {
    SpeedPlan.TRICK_ROOM -> source.trickRoom
    SpeedPlan.TAILWIND, SpeedPlan.FAST -> !source.trickRoom
    SpeedPlan.NONE, SpeedPlan.DUAL -> true
}

/** Fast and slow plans. */
val SpeedPlan.fastMode: Boolean get() = this == SpeedPlan.TAILWIND || this == SpeedPlan.FAST

/** Base Speed at or above this is too fast for a Trick Room team: it moves last under Trick Room (Indeedee-M 95, Arcanine 95). */
const val TRICK_ROOM_TOO_FAST = 90

/** Base Speed at or above this makes the most of Tailwind. */
const val TAILWIND_FAST = 80
