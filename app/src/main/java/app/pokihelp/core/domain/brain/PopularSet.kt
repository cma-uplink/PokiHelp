package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature

/** The popular set shows the 6 most used moves: four make a set, two more show the real choices. */
const val POPULAR_MOVES = 6
/** A move on under 5% of sets reads as rare next to the popular set. */
const val RARE_SHARE = 0.05
/** A move on 30% of sets or more is part of the popular set: the slot lacking it is worth naming. */
const val POPULAR_SHARE = 0.30

/** One usage move, its share of sets and why players run it (the app's reading: at most 2 reasons). */
data class PopularMove(val move: Move, val share: Double, val why: List<Reason>)

/**
 * What players run on one Pokémon, from [usage] alone, next to the slot's own set. [moves]: the top [POPULAR_MOVES]. [rare]: the
 * slot's moves on under [RARE_SHARE] of sets, or not listed (null share). [missing]: usage moves on at least [POPULAR_SHARE] of
 * sets that the slot lacks, in usage order.
 */
data class PopularSet(
    val usage: SlotUsage,
    val moves: List<PopularMove>,
    val ability: Pair<Ability, Double>?,
    val item: Pair<Item, Double>?,
    val nature: Pair<Nature, Double>?,
    val spread: Pair<Nature, Stats>?,
    val rare: List<Pair<Move, Double?>>,
    val missing: List<Pair<Move, Double>>,
)

/**
 * [slot]'s popular set from [usage] ([form] is its battle form). The reasons read the ability players run (the Mega's own for a
 * Mega), so they explain the popular set, not the slot's choice.
 */
fun popularSet(
    slot: TeamSlot, form: Species, usage: SlotUsage, data: GameData, doubles: Boolean,
    threatTypes: List<List<String>>, mult: (String, List<String>) -> Double,
): PopularSet {
    val ability = if (form.isMega) form.abilities.slot0 else usage.abilities.firstOrNull()?.first?.id ?: battleAbility(slot, form)
    val shares = usage.moves.associate { it.first.id to it.second }
    val own = slot.moves.filterNotNull().distinct().mapNotNull(data.movesById::get)
    return PopularSet(
        usage = usage,
        moves = usage.moves.take(POPULAR_MOVES).map { (m, share) -> PopularMove(m, share, whyPlayersUse(m, form, ability, doubles, threatTypes, mult)) },
        ability = usage.abilities.firstOrNull(),
        item = usage.items.firstOrNull(),
        nature = usage.natures.firstOrNull(),
        spread = usage.spreads.firstOrNull(),
        rare = own.filter { (shares[it.id] ?: 0.0) < RARE_SHARE }.map { it to shares[it.id] },
        missing = usage.moves.filter { (m, share) -> share >= POPULAR_SHARE && own.none { it.id == m.id } },
    )
}

/** The first matching job of a move, in this order, and how it reads. */
private val JOB_TEXT = listOf(
    MoveKind.TRICK_ROOM to "Sets Trick Room",
    MoveKind.TAILWIND to "Sets Tailwind",
    MoveKind.FAKE_OUT to "Fake Out: makes a foe flinch on turn 1",
    MoveKind.REDIRECT to "Pulls attacks onto itself",
    MoveKind.HELPING_HAND to "Boosts its partner's attack",
    MoveKind.PROTECT to "Blocks a turn of attacks",
    MoveKind.IMPRISON to "Stops foes using moves it knows",
    MoveKind.SPEED_CONTROL to "Speed control",
    MoveKind.PRIORITY to "Priority: moves first",
)

/**
 * Why players run [move] on [form] with [abilityId]: at most 2 reasons, in this order: the ability's boost, the move's job, STAB
 * on the better attack stat, a Doubles move that hits only foes, then hitting 2 or more of [threatTypes] super-effectively.
 */
fun whyPlayersUse(
    move: Move, form: Species, abilityId: String?, doubles: Boolean,
    threatTypes: List<List<String>>, mult: (String, List<String>) -> Double,
): List<Reason> {
    val out = ArrayList<Reason>(2)
    fun add(kind: String, text: String) { if (out.size < 2) out += Reason("why:${move.id}:$kind", text, 0.0, Tone.INFO) }
    AbilityEffects.boostLabel(abilityId, move)?.let { add("ability", it) }
    val kinds = MoveKinds.of(move)
    JOB_TEXT.firstOrNull { it.first in kinds }?.let { add("job", it.second) }
    val type = AbilityEffects.typeAfterAbility(abilityId, move)
    val b = form.baseStats
    val better = when (move.category) { "Physical" -> b.atk >= b.spa; "Special" -> b.spa >= b.atk; else -> false }
    if (better && type in form.types) add("stab", "STAB on its better attack stat")
    if (doubles && move.target == "allAdjacentFoes" && move.category != "Status") add("spread", "Hits both foes, never its partner")
    if (move.category != "Status") {
        val n = threatTypes.count { mult(type, it) > 1.0 }
        if (n >= 2) add("threats", "Hits $n of the top ${threatTypes.size} threats super-effectively")
    }
    return out
}
