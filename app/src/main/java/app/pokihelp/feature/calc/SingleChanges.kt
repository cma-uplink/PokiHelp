package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.SPREAD_TARGETS

/** One change to the calc as it stands, for the Damage tab's Other ways (0.51). */
sealed interface SingleChange {
    /** The attack stepper one stage up; Foul Play's is the target's Attack. */
    data object Boost : SingleChange
    /** The spread move hits one target only, so it does full damage. */
    data object OneTarget : SingleChange
    /** Another attack of the set. */
    data class OtherMove(val id: String) : SingleChange
    data object HelpingHand : SingleChange
}

/** One row: the [change], its [label], and the damage and KO words of the calc with it. */
data class DamageWay(val change: SingleChange, val label: String, val minPercent: Double, val maxPercent: Double, val ko: KoResult?)

/** The rows the list shows at most. */
const val DAMAGE_WAYS_SHOWN = 5

/** [inputs] after [change]; the same inputs when the change is not possible. */
fun withSingleChange(data: GameData, inputs: CalcInputs, change: SingleChange): CalcInputs = when (change) {
    SingleChange.Boost -> inputs.copy(attacker = inputs.attacker.copy(boost = (inputs.attacker.boost + 1).coerceAtMost(6)))
    SingleChange.OneTarget -> withOneTarget(inputs, true)
    SingleChange.HelpingHand -> inputs.copy(field = inputs.field.copy(helpingHand = true))
    is SingleChange.OtherMove -> inputs.copy(attacker = withMove(data, inputs.attacker, change.id))
}

/**
 * The single changes that make the hit bigger, biggest first: one boost, one target, Helping Hand, and the set's other attacks (without
 * a set, the best other attack the Pokémon learns). Each row is a whole calc with only that change. [checkCancel] runs before every one.
 */
fun damageWays(data: GameData, inputs: CalcInputs, checkCancel: () -> Unit = {}): List<DamageWay> {
    val a = inputs.attacker
    val move = a.moveId?.let(data.movesById::get) ?: return emptyList()
    val now = damageOf(data, inputs)
    if (now.effectiveness == 0.0) return emptyList()
    val sitrus = inputs.defender.item == "sitrusberry"
    val doubles = inputs.field.doubles
    val set = a.setMoves.filter { it != a.moveId }
    val known = moveOptions(data, data.speciesById.getValue(a.speciesId)).filter { it.supported && it.move.id != a.moveId }.map { it.move }
    val others = if (set.isEmpty()) known else known.filter { it.id in set }
    fun row(change: SingleChange, label: String): DamageWay {
        checkCancel()
        val i = withSingleChange(data, inputs, change)
        val r = damageOf(data, i)
        return DamageWay(change, label, r.minPercent, r.maxPercent, koOf(r, sitrus))
    }
    val moves = others.map { row(SingleChange.OtherMove(it.id), "Use ${it.name}") }.sortedByDescending { it.maxPercent }.let { if (set.isEmpty()) it.take(1) else it }
    return buildList {
        if (a.boost < 6) add(row(SingleChange.Boost, "${boostLabel(move)} +1"))
        if (doubles && move.target in SPREAD_TARGETS && inputs.field.spreadHitsMultiple) add(row(SingleChange.OneTarget, "Only one target"))
        if (doubles && !inputs.field.helpingHand) add(row(SingleChange.HelpingHand, "Helping Hand"))
        addAll(moves)
    }.filter { it.maxPercent > now.maxPercent }.sortedByDescending { it.maxPercent }.take(DAMAGE_WAYS_SHOWN)
}

/**
 * Undo of one change: every part of the calc that [after] changed from [before] goes back on [now]; what was changed since, elsewhere,
 * stays. One tap can change a side's own set and the field, nothing else.
 */
fun undoChange(now: CalcInputs, before: CalcInputs, after: CalcInputs): CalcInputs = now.copy(
    attacker = undoSide(now.attacker, before.attacker, after.attacker), defender = undoSide(now.defender, before.defender, after.defender),
    field = if (before.field != after.field && now.attacker.speciesId == after.attacker.speciesId) before.field.copy(doubles = now.field.doubles) else now.field,
)

private fun undoSide(n: Side, b: Side, x: Side): Side {
    if (n.speciesId != x.speciesId) return n // another Pokémon since: there is nothing left to undo
    fun <T> back(f: (Side) -> T): T = if (f(b) != f(x)) f(b) else f(n)
    return n.copy(
        speciesId = back(Side::speciesId), item = back(Side::item), ability = back(Side::ability), abilityOn = back(Side::abilityOn),
        moveId = back(Side::moveId), setMoves = back(Side::setMoves), hits = back(Side::hits), boost = back(Side::boost), stages = back(Side::stages),
        nature = back(Side::nature), sp = back(Side::sp), intimidate = back(Side::intimidate),
    )
}

/** What each of the attacker's supported attacks does to the defender now, by move id ("46.5\u201355.4%"), for the move picker. */
fun moveDamages(data: GameData, inputs: CalcInputs, checkCancel: () -> Unit = {}): Map<String, Pair<Double, Double>> =
    moveOptions(data, data.speciesById.getValue(inputs.attacker.speciesId)).filter { it.supported }.associate { o ->
        checkCancel()
        val r = damageOf(data, inputs, withMove(data, inputs.attacker, o.move.id))
        o.move.id to (r.minPercent to r.maxPercent)
    }
