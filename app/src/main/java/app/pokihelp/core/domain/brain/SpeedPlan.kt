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
 * mixed: none, so it keeps the old rules (every source counts); [dualModes] tells when it really plays both.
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

/** A team plays both modes with this many attackers for each: fast ones for Tailwind, slow ones for Trick Room. */
internal const val MODE_ATTACKERS = 2

/** An attacker that makes the most of Tailwind, or that moves first under Trick Room. */
private val Member.fastAttacker: Boolean get() = !support && planSpeed >= TAILWIND_FAST
private val Member.slowAttacker: Boolean get() = !support && slow

/** How many pieces of a team with both modes [ms] lack: a setter for each, [MODE_ATTACKERS] fast and as many slow attackers. */
internal fun dualGaps(ms: List<Member>): Int =
    dualSetterGaps(ms) + dualAttackerGaps(ms)

internal fun dualSetterGaps(ms: List<Member>): Int =
    (if (ms.any { Role.TAILWIND in it.roles }) 0 else 1) + if (ms.any { Role.TRICK_ROOM in it.roles }) 0 else 1

internal fun dualAttackerGaps(ms: List<Member>): Int =
    (MODE_ATTACKERS - ms.count { it.fastAttacker }).coerceAtLeast(0) + (MODE_ATTACKERS - ms.count { it.slowAttacker }).coerceAtLeast(0)

/**
 * [ms] play Tailwind and Trick Room, one or the other per game: a setter for each, two fast attackers and two slow ones (a setter that
 * attacks counts). Two setters alone are not enough: a mode with nobody to use it is a wasted slot.
 */
fun isDual(ms: List<Member>): Boolean = dualSetterGaps(ms) == 0 && dualAttackerGaps(ms) == 0

/** One mode's [setter] and the [four] to bring for it, the setter first. [misfits]: the ones in it that move last in this mode. */
class ModeFour(val setter: Member, val four: List<Member>, val misfits: List<Member>)

/** The fours of a team with both modes ([isDual]). */
class DualModes(val tailwind: ModeFour, val trickRoom: ModeFour)

/** The two fours of [ms], or null when it is no team with both modes. The slots' order changes nothing. */
fun dualModes(ms: List<Member>): DualModes? {
    if (!isDual(ms)) return null
    return DualModes(modeFour(ms, trickRoom = false), modeFour(ms, trickRoom = true))
}

/**
 * The four for one mode: its setter (a Prankster first), then its attackers, then helpers whose job needs no Speed (Fake Out, redirection,
 * Intimidate), then the rest, and only then one that moves last in this mode. Equals go by the duels they win in it.
 */
private fun modeFour(ms: List<Member>, trickRoom: Boolean): ModeFour {
    val role = if (trickRoom) Role.TRICK_ROOM else Role.TAILWIND
    val order = ms.sortedWith(BY_BUILD)
    val setter = order.filter { role in it.roles }.sortedBy { if (it.ability == "prankster") 0 else 1 }.first()
    fun misfit(m: Member): Boolean = Role.FAKE_OUT !in m.roles && Role.REDIRECTION !in m.roles &&
        if (trickRoom) m.planSpeed >= TRICK_ROOM_TOO_FAST else m.slowAttacker
    fun place(m: Member): Int = when {
        if (trickRoom) m.slowAttacker else m.fastAttacker -> 0
        misfit(m) -> 3
        Role.FAKE_OUT in m.roles || Role.REDIRECTION in m.roles || Role.INTIMIDATE in m.roles -> 1
        else -> 2
    }
    val rest = order.filter { it !== setter }.sortedWith(compareBy({ place(it) }, { m -> -m.cellsIn(trickRoom).count(::beats) })).take(PICK_DOUBLES - 1)
    return ModeFour(setter, listOf(setter) + rest, rest.filter(::misfit))
}
