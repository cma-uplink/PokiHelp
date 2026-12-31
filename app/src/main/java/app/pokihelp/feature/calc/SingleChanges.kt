package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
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

/** One row: the [change], its [label], and the damage and KO of the calc with it; [uses]: its move hits more than once. */
data class DamageWay(val change: SingleChange, val label: String, val minPercent: Double, val maxPercent: Double, val ko: KoResult?, val uses: Boolean = false)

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
        return DamageWay(change, label, r.minPercent, r.maxPercent, koOf(r, sitrus), r.hits.size > 1)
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
 * Undo of one change: a part of the calc that [after] changed from [before] goes back on [now] only while it still is what the change
 * made it, so anything edited since stays. SP and stages count per stat, the field per condition. One tap can change a side's own set
 * and the field, nothing else.
 */
fun undoChange(data: GameData, now: CalcInputs, before: CalcInputs, after: CalcInputs): CalcInputs {
    val same = now.attacker.speciesId == after.attacker.speciesId && now.defender.speciesId == after.defender.speciesId
    return now.copy(
        attacker = undoSide(data, now.attacker, before.attacker, after.attacker, true), defender = undoSide(data, now.defender, before.defender, after.defender, false),
        field = if (same) undoField(now.field, before.field, after.field) else now.field, // another Pokémon may have brought its own weather
    )
}

/** [now] with every condition that still is as [after] made it back at [before]'s; the format is the app's and stays. */
fun undoField(now: Field, before: Field, after: Field): Field {
    fun <T> back(f: (Field) -> T): T = if (f(now) == f(after)) f(before) else f(now)
    return Field(
        doubles = now.doubles, weather = back(Field::weather), terrain = back(Field::terrain), reflect = back(Field::reflect), lightScreen = back(Field::lightScreen),
        auroraVeil = back(Field::auroraVeil), helpingHand = back(Field::helpingHand), friendGuard = back(Field::friendGuard), crit = back(Field::crit),
        spreadHitsMultiple = back(Field::spreadHitsMultiple), fieldAbilities = back(Field::fieldAbilities),
    )
}

private fun undoSide(data: GameData, n: Side, b: Side, x: Side, attacker: Boolean): Side {
    if (b == x || n.speciesId != x.speciesId) return n // nothing changed here, or another Pokémon since: there is nothing left to undo
    fun <T> back(f: (Side) -> T): T = if (f(n) == f(x)) f(b) else f(n)
    val next = n.copy(
        speciesId = back(Side::speciesId), item = back(Side::item), ability = back(Side::ability), abilityOn = back(Side::abilityOn),
        moveId = back(Side::moveId), moveOn = back(Side::moveOn), setMoves = back(Side::setMoves), hits = back(Side::hits), nature = back(Side::nature), sp = undoSp(data, n.sp, b.sp, x.sp),
        intimidate = back(Side::intimidate), stages = emptyMap(),
        // Kept as it is only for a move whose stepper is not one of its own stats (Foul Play); every other stage is set below.
        boost = if (attacker && boostStat(data, n) != null) b.boost else back(Side::boost),
    )
    return Stat.entries.filter { it != Stat.HP }.fold(next) { s, stat -> withStage(data, s, stat, back { stageOf(data, it, stat, attacker) }, attacker) }
}

/** Each stat's points back to [b] where they still are [x]'s, within the rules: what goes down first, then what goes up as far as the total leaves room. */
private fun undoSp(data: GameData, n: Stats, b: Stats, x: Stats): Stats {
    val r = data.rules
    val stats = Stat.entries.filter { b[it] != x[it] && n[it] == x[it] }.sortedBy { b[it] - n[it] }
    return stats.fold(n) { sp, stat -> withSp(sp, stat, b[stat], r.maxSpPerStat, r.maxSpTotal) }
}

/** What each of the attacker's supported attacks does to the defender now, by move id ("46.5\u201355.4%"), for the move picker. */
fun moveDamages(data: GameData, inputs: CalcInputs, checkCancel: () -> Unit = {}): Map<String, Pair<Double, Double>> =
    moveOptions(data, data.speciesById.getValue(inputs.attacker.speciesId)).filter { it.usable }.associate { o ->
        checkCancel()
        val r = damageOf(data, inputs, withMove(data, inputs.attacker, o.move.id))
        o.move.id to (r.minPercent to r.maxPercent)
    }
