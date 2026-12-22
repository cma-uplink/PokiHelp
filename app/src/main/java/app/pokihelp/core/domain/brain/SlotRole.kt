package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.damage.DEF_AS_ATTACK
import app.pokihelp.core.domain.damage.TARGET_ATTACK

/** What a team member is for. Later steps pick its nature, SP and items by these. */
enum class SlotRole { TRICK_ROOM_SETTER, TAILWIND_SETTER, FAKE_OUT, REDIRECT, SUPPORT, SETUP, PHYSICAL, SPECIAL, MIXED }

/** A usage move this common counts as part of a short set (half of the sets run it). */
const val ROLE_USAGE_SHARE = 0.5

/**
 * The slot's jobs from its moves (a short set borrows common usage moves up to 4), [species] being the battle form.
 * Base Atk and SpA only break a tie or fill an empty set; they never make a support.
 */
fun roleOf(moves: List<Move>, species: Species, usage: SlotUsage?, doubles: Boolean): Set<SlotRole> {
    val considered = moves.distinctBy { it.id }.toMutableList()
    if (considered.size < 4 && usage != null) {
        for ((m, share) in usage.moves) {
            if (considered.size >= 4) break
            if (share >= ROLE_USAGE_SHARE && considered.none { it.id == m.id }) considered += m
        }
    }
    val kinds = considered.associateWith { MoveKinds.of(it) }
    fun has(k: MoveKind) = kinds.values.any { k in it }
    val roles = mutableSetOf<SlotRole>()
    if (has(MoveKind.TRICK_ROOM)) roles += SlotRole.TRICK_ROOM_SETTER
    if (has(MoveKind.TAILWIND)) roles += SlotRole.TAILWIND_SETTER
    if (has(MoveKind.FAKE_OUT)) roles += SlotRole.FAKE_OUT
    if (has(MoveKind.REDIRECT)) roles += SlotRole.REDIRECT
    if (has(MoveKind.SETUP)) roles += SlotRole.SETUP

    val attacks = considered.filter { it.category != "Status" && MoveKind.FAKE_OUT !in kinds.getValue(it) }
    if (has(MoveKind.HELPING_HAND) || (considered.size >= 3 && attacks.size <= 1)) roles += SlotRole.SUPPORT

    val counted = attacks.filter { it.id !in DEF_AS_ATTACK && it.id !in TARGET_ATTACK }
    val physical = counted.count { it.category == "Physical" }
    val special = counted.count { it.category == "Special" }
    val byBase = if (species.baseStats.spa > species.baseStats.atk) SlotRole.SPECIAL else SlotRole.PHYSICAL
    when {
        physical >= 2 && special >= 2 -> roles += SlotRole.MIXED
        physical > special -> roles += SlotRole.PHYSICAL
        special > physical -> roles += SlotRole.SPECIAL
        attacks.isEmpty() -> if (considered.isEmpty()) roles += byBase
        counted.isNotEmpty() -> roles += byBase // a tie
        // only Body Press / Foul Play: no attacker role
    }
    return roles
}
