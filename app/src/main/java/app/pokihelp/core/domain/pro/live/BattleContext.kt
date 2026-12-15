package app.pokihelp.core.domain.pro.live

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.core.domain.damage.koByUse
import app.pokihelp.core.domain.pro.BattleView
import app.pokihelp.core.domain.pro.FIRST_TURN_MOVES
import app.pokihelp.core.domain.pro.MyMon
import app.pokihelp.core.domain.pro.SetGuess
import app.pokihelp.core.domain.pro.TheirMon
import app.pokihelp.core.domain.pro.abilityAs
import app.pokihelp.core.domain.pro.fieldFor
import app.pokihelp.core.domain.pro.formOf
import app.pokihelp.core.domain.pro.myAbility
import app.pokihelp.core.domain.pro.myForm
import app.pokihelp.core.domain.pro.mySide
import app.pokihelp.core.domain.pro.mySpeed
import app.pokihelp.core.domain.pro.priorityOf
import app.pokihelp.core.domain.pro.theirSide
import app.pokihelp.core.domain.pro.theirSpeed
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.defaultMoveId
import kotlin.math.ceil

/** Damage numbers use this many of a foe's heaviest sets, renormalised (spec 6.2, 6.4). */
const val TOP_SETS = 8
/** Listed moves at least this likely count as their attacks (spec 6.2). */
const val THEIR_MOVE_MIN_P = 0.3
/** min/max damage spans sets at least this likely. */
const val RANGE_MIN_P = 0.02

/** One of my active Pokémon as built. */
class Me(val pos: Int, val mon: MyMon, val form: Species, val side: Side, val speed: Int, val ability: String?) {
    val hp: Int get() = mon.hp
    val hpPercent: Double get() = if (mon.maxHp > 0) mon.hp * 100.0 / mon.maxHp else 100.0
    val sitrus: Boolean get() = mon.slot.item == "sitrusberry" && !mon.itemGone
}

/**
 * One of a foe's top sets as it battles this turn: a Mega set as its Mega (it evolves before it moves, and Gen 7+ uses the new
 * Speed that turn). [p]: renormalised over the top sets; [beliefP]: its weight in the belief.
 */
class FoeSet(val set: SetGuess, val p: Double, val beliefP: Double, val form: Species, val side: Side, val maxHp: Int, val hp: Int, val sitrus: Boolean, val speed: Int) {
    val ability: String? get() = abilityAs(set, form)
}

class Foe(val pos: Int, val mon: TheirMon, val sets: List<FoeSet>, val moves: List<Move>)

/** What [BattleEngine.matchups] and the turn advisor share for one [BattleView]: sides, top sets, their moves and a damage cache. */
class BattleContext(val data: GameData, val view: BattleView) {
    val field = view.field
    val me: List<Me?> = view.mine.mapIndexed { i, m -> m?.let { meOf(i, it) } }
    val foes: List<Foe?> = view.theirs.mapIndexed { j, t -> t?.let { foeOf(j, it) } }
    private val cache = HashMap<DamageKey, MoveDamage>()

    private data class DamageKey(val attacker: Side, val move: String, val defender: Side, val mineDefends: Boolean, val spread: Boolean)

    private fun meOf(i: Int, m: MyMon): Me? {
        val form = myForm(data, m) ?: return null
        val side = mySide(data, m) ?: return null
        return Me(i, m, form, side, mySpeed(data, m, field), myAbility(m, form))
    }

    private fun foeOf(j: Int, t: TheirMon): Foe? {
        val top = t.belief.sets.sortedByDescending { it.p }.take(TOP_SETS)
        val sum = top.sumOf { it.p }.takeIf { it > 0 } ?: return null
        val sets = top.mapNotNull { w ->
            val form = formOf(data, w.value, mega = true) ?: return@mapNotNull null
            val maxHp = statsAt50(form.baseStats, w.value.sp, w.value.nature, data.rules.maxSpPerStat).hp
            FoeSet(
                w.value, w.p / sum, w.p, form, theirSide(data, w.value, form, t.hpPercent, t.state.itemGone), maxHp,
                ceil(t.hpPercent * maxHp / 100.0).toInt().coerceIn(1, maxHp), w.value.item == "sitrusberry" && !t.state.itemGone,
                theirSpeed(data, w.value, t.state, field, mega = true),
            )
        }
        if (sets.isEmpty()) return null
        // Fake Out and First Impression work only on its first turn out.
        val known = t.belief.moves.filter { (it.revealed || it.p >= THEIR_MOVE_MIN_P) && (t.firstTurnOut || it.moveId !in FIRST_TURN_MOVES) }
            .mapNotNull { data.movesById[it.moveId] }
        // Nothing known (no usage, nothing revealed): assume its strongest STAB move, so it still threatens something.
        val moves = known.filter { calcSupports(it) }.ifEmpty { listOfNotNull(defaultMoveId(data, sets.first().form)?.let(data.movesById::get)) }
        return Foe(j, t, sets, moves)
    }

    /** My known moves in the data, in slot order; Fake Out and First Impression only on its first turn out. */
    fun myMoves(m: Me): List<Move> = m.mon.slot.moves.filterNotNull().distinct().filter { m.mon.firstTurnOut || it !in FIRST_TURN_MOVES }
        .mapNotNull(data.movesById::get)

    /** Whether [move] used by a Pokémon on one side hits two or more Pokémon (spread x0.75). */
    fun spreadHitsMany(move: Move, mineUses: Boolean): Boolean {
        if (!field.doubles || move.target !in SPREAD_TARGETS) return false
        val (own, other) = if (mineUses) me.count { it != null } to foes.count { it != null } else foes.count { it != null } to me.count { it != null }
        return other + (if (move.target == "allAdjacent") own - 1 else 0) >= 2
    }

    /** My [move] into one of their sets. */
    fun mine(m: Me, move: Move, f: FoeSet): MoveDamage = damage(m.side, move, f.side, mineDefends = false, spread = spreadHitsMany(move, true))

    /** Their [move] (set [f]) into my [target] (an active or a bench Pokémon's side). */
    fun theirs(f: FoeSet, move: Move, target: Side): MoveDamage = damage(f.side, move, target, mineDefends = true, spread = spreadHitsMany(move, false))

    /** My [move] into my own partner (allAdjacent moves). */
    fun intoPartner(m: Me, move: Move, partner: Me): MoveDamage = damage(m.side, move, partner.side, mineDefends = true, spread = spreadHitsMany(move, true))

    private fun damage(attacker: Side, move: Move, defender: Side, mineDefends: Boolean, spread: Boolean): MoveDamage =
        cache.getOrPut(DamageKey(attacker, move.id, defender, mineDefends, spread)) {
            damageOf(data, CalcInputs(attacker.copy(moveId = move.id), defender, fieldFor(field, mineDefends, spreadMultiple = spread)))
        }

    fun myPriority(m: Me, move: Move?): Int = move?.let { priorityOf(it, m.ability, m.hpPercent, field.terrain) } ?: 0
    fun theirPriority(foe: Foe, f: FoeSet, move: Move?): Int = move?.let { priorityOf(it, f.ability, foe.mon.hpPercent, field.terrain) } ?: 0

    /** 1 when set [f] acts before me, 0.5 on a Speed tie: priority first, then Speed (Trick Room reverses Speed). */
    fun theyFirst(myPriority: Int, theirPriority: Int, mySpeed: Int, theirSpeed: Int, trickRoom: Boolean = field.trickRoom): Double = when {
        theirPriority != myPriority -> if (theirPriority > myPriority) 1.0 else 0.0
        theirSpeed == mySpeed -> 0.5
        (theirSpeed > mySpeed) != trickRoom -> 1.0
        else -> 0.0
    }
}

/** Chance of a KO from one use (no misses) of [d] against [startHp]; Sitrus heals once when held and HP is above half. */
fun koOnce(d: MoveDamage, startHp: Int, sitrus: Boolean): Double {
    if (d.effectiveness == 0.0) return 0.0
    return koByUse(
        d.hits.map { it.rolls }, d.later.map { it.rolls }, d.defenderHp, startHp.coerceIn(1, d.defenderHp), 1,
        sitrus && startHp > d.defenderHp / 2, d.counts, d.knockAt, d.sturdy, d.sash,
    )[0]
}

/** The move's chance to hit, 0..1. */
fun accuracyOf(d: MoveDamage): Double = ((d.accuracy ?: 100).coerceIn(0, 100)) / 100.0

/** Mean damage of one use that lands, in HP (hit counts weighted). */
fun meanDamage(d: MoveDamage): Double {
    if (d.effectiveness == 0.0) return 0.0
    val total = d.counts.values.sum().takeIf { it > 0 } ?: return 0.0
    val perHit = d.hits.map { it.rolls.average() }
    return d.counts.entries.sumOf { (k, p) -> p / total * perHit.take(k).sum() }
}
