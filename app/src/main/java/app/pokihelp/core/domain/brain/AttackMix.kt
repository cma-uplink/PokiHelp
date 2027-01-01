package app.pokihelp.core.domain.brain

import app.pokihelp.feature.teams.inWords

/**
 * Whether a team's attackers all lean one way (owner 2026-12-31: "multiple attackers, not all physical but special also, so Intimidate
 * doesn't wall them off"). Of 142 top-8 teams none had only physical attackers and three had no physical one; five had a single special
 * attacker beside four or more physical ones. So one-sided is a warning, and one lone special attacker is a smaller one.
 */
data class AttackMix(
    /** "All physical", "All special" or "Mostly physical". */
    val word: String,
    /** The whole warning, two sentences. */
    val text: String,
    /** The same for one narrow line, longest first. */
    val short: List<String>,
    /** Nobody hits from the other side at all. */
    val oneSided: Boolean,
    /** What to do about it first, then why: the Summary's next step. */
    val step: String = text,
)

/** A member attacks from this many attacks on (Fake Out left out): a supporter's one Moonblast is no special attacker. */
private const val ATTACKER_MOVES = 2

/** So many attackers of one kind, with nobody of the other, make a team one-sided; with one of the other they need [LEAN_MIN]. */
private const val ONE_SIDED_MIN = 3
private const val LEAN_MIN = 4

/** Abilities that turn an Attack drop into a raise or stop it. */
private val NOT_LOWERED = INTIMIDATE_PROOF + INTIMIDATE_PUNISHERS + "contrary"

/** The warning for [ms], or null when the attackers are mixed or too few to say. [intimidators]: top Pokémon with Intimidate, most used first. */
fun attackMix(ms: List<Member>, intimidators: List<String> = emptyList()): AttackMix? {
    val attackers = ms.mapNotNull { m ->
        val hits = m.coverage.filter { it.id != FAKE_OUT }
        if (hits.size < ATTACKER_MOVES) null else m to hits.count { it.category == "Physical" }.let { p -> p * 2 to hits.size }
    }
    // Half and half counts for both sides.
    val physical = attackers.filter { it.second.first > it.second.second }.map { it.first }
    val special = attackers.filter { it.second.first < it.second.second }.map { it.first }
    val n = attackers.size
    return when {
        physical.size == n && n >= ONE_SIDED_MIN -> {
            val lowered = physical.filter { it.ability !in NOT_LOWERED && it.slot.item != "clearamulet" }
            val by = if (intimidators.isEmpty()) "" else " (${inWords(intimidators.take(2))})"
            val why = if (lowered.size >= 2) "One Intimidate$by weakens ${if (lowered.size == n) "them all" else inWords(lowered.map { it.name })}" else "One Reflect halves what they do"
            AttackMix("All physical", "All $n of your attackers are physical. $why: add a special attacker.", listOf("${if (lowered.size >= 2) "Intimidate weakens ${lowered.size} of $n" else "Reflect weakens all $n"}: add a special attacker", "Add a special attacker"), true,
                "Add a special attacker. " + if (lowered.size >= 2) "Intimidate weakens ${if (lowered.size == n) "all $n of yours" else "${lowered.size} of your $n"}." else "One Reflect weakens all $n of yours.")
        }
        special.size == n && n >= ONE_SIDED_MIN ->
            AttackMix("All special", "All $n of your attackers are special. One Light Screen or a bulky Assault Vest holder stops them: add a physical attacker.", listOf("Light Screen weakens all $n: add a physical attacker", "Add a physical attacker"), true,
                "Add a physical attacker. One Light Screen weakens all $n of yours.")
        physical.size >= LEAN_MIN && n - physical.size == 1 -> {
            val only = (attackers.map { it.first } - physical.toSet()).single().name
            AttackMix("Mostly physical", "Only $only hits from the special side. Without it, Intimidate and Reflect weaken the rest: a second special attacker helps.", listOf("Only $only hits from the special side", "Only one special attacker"), false,
                "Add a second special attacker. Only $only hits from the special side.")
        }
        else -> null
    }
}

/** [attackMix] with the Pokémon of the user's Top N that bring Intimidate, before or after Mega Evolving. */
fun attackMix(b: DefaultTeamBrain, ms: List<Member>): AttackMix? = attackMix(ms, b.intimidators)
