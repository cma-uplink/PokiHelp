package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.statsAt50

/** Abilities that keep a Pokémon off the ground; an Iron Ball cancels them (the calc's own list). */
internal val FLOAT_ABILITIES = setOf("levitate", "eelevate")

/**
 * Whether an Iron Ball may take [item]'s place on [m] (owner 2026-12-25): it is too fast for Trick Room (base Speed
 * [TRICK_ROOM_TOO_FAST] and up) and its set doesn't rely on the item: no Mega, no Mega Stone, no [IRON_BALL_KEEPS] item. The Best 6
 * search and the picks share it; each adds its own rules (a saved build's item, the team's speed mode).
 */
fun ironBallFits(m: Member, item: String?, megaStones: Set<String>): Boolean =
    !m.isMega && item !in megaStones && item !in IRON_BALL_KEEPS && m.form.baseStats.spe >= TRICK_ROOM_TOO_FAST

/**
 * The picks' extra rules for an Iron Ball on [m] (owner 2026-12-25), on top of [ironBallFits]: the team plays Trick Room (a dual
 * team only when [m] sets Trick Room itself: otherwise it is the fast option for when Trick Room ends), and an Assault Vest stays on
 * a set that leans on its bulk (anything but a frail one).
 */
fun ironBallPickFits(m: Member, plan: SpeedPlan, megaStones: Set<String>): Boolean {
    val item = m.slot.item
    if (!ironBallFits(m, item, megaStones) || item == "assaultvest" && !m.frail) return false
    return plan == SpeedPlan.TRICK_ROOM || plan == SpeedPlan.DUAL && Role.TRICK_ROOM in m.roles
}

/**
 * The Speed an Iron Ball holder must come down to for the ball to help under Trick Room (owner 2026-12-25): the faster of the team's
 * Trick Room core (its fastest naturally slow member in [others]) and the middle of the meta's slow threats (base Speed at or under
 * [SLOW_BASE_SPEED]). With neither, the Speed of a base-[SLOW_BASE_SPEED] Pokémon with no Speed SP and a neutral nature.
 */
fun ironBallSpeedLine(others: List<Member>, threats: List<Member>): Int {
    val core = others.filter { it.slow && !it.ironBall }.maxOfOrNull { it.speed } ?: 0
    val slow = threats.filter { it.form.baseStats.spe <= SLOW_BASE_SPEED }.map { it.speed }.sorted()
    val meta = slow.getOrNull((slow.size - 1) / 2) ?: 0
    return maxOf(core, meta).takeIf { it > 0 } ?: statsAt50(Stats(1, 1, 1, 1, 1, SLOW_BASE_SPEED)).spe
}

/**
 * How far a pick drops when its Iron Ball grounds it beside a partner whose Earthquake hits both sides (team score points). The grade
 * never counts a partner's spread move, and that Earthquake would hit it every turn: more than the ball can win back in fit (the
 * too-fast drop it removes plus the plan fit it earns), so the pick keeps its own item and its immunity.
 */
const val GROUNDED_QUAKE_RANK = -10.0

/**
 * [GROUNDED_QUAKE_RANK] when [pick]'s Iron Ball grounds it (a Flying type or Levitate user) and a partner in [others] has a Ground
 * move that hits its ally too (Earthquake, Bulldoze); 0 otherwise. Foes' Ground moves count in the grade: [Member.takes].
 */
fun groundedQuakeRank(others: List<Member>, pick: Member): Double {
    if (!pick.ironBall || !pick.airborne) return 0.0
    val quake = others.any { o -> o.damaging.any { it.type == "Ground" && it.target == ALLY_HIT_TARGET } }
    return if (quake) GROUNDED_QUAKE_RANK else 0.0
}

private const val ALLY_HIT_TARGET = "allAdjacent"

/** The first line of an Iron Ball pick (owner 2026-12-25). */
const val IRON_BALL_LINE = "Iron Ball halves its Speed for Trick Room"
