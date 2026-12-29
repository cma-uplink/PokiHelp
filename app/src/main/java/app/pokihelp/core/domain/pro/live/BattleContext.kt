package app.pokihelp.core.domain.pro.live

import app.pokihelp.core.domain.damage.isGrounded
import app.pokihelp.core.domain.damage.priorityBlock
import app.pokihelp.core.domain.pro.abilityShares
import app.pokihelp.feature.calc.defenderBattler
import app.pokihelp.core.domain.damage.PRIORITY_BLOCKERS
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.core.domain.damage.koByUse
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.pro.BattleView
import app.pokihelp.core.domain.pro.MANY_HITS
import app.pokihelp.core.domain.pro.FIRST_TURN_MOVES
import app.pokihelp.core.domain.pro.MyMon
import app.pokihelp.core.domain.pro.SetGuess
import app.pokihelp.core.domain.pro.TheirMon
import app.pokihelp.core.domain.pro.Weighted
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

/** One set's Speed and ability, for who moves first: [p] is its weight in the whole belief. */
class SpeedSet(val p: Double, val speed: Int, val ability: String?)

/**
 * One foe: [sets] are its [TOP_SETS] heaviest, for damage; [share] is how much of the belief they cover. [allSpeeds] holds every
 * set, as who moves first is only a Speed comparison.
 */
class Foe(val pos: Int, val mon: TheirMon, val sets: List<FoeSet>, val moves: List<Move>, val share: Double = 1.0, speeds: () -> List<SpeedSet> = { emptyList() }) {
    val allSpeeds: List<SpeedSet> by lazy(speeds)
}

/** What [BattleEngine.matchups] and the turn advisor share for one [BattleView]: sides, top sets, their moves and a damage cache. [crit]: every hit is a critical one. */
class BattleContext(val data: GameData, val view: BattleView, private val crit: Boolean = false) {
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

    /** Set [w] of [t] as it battles; [sum] renormalises its weight. */
    private fun foeSet(t: TheirMon, w: Weighted<SetGuess>, sum: Double): FoeSet? {
        val form = formOf(data, w.value, mega = true) ?: return null
        val maxHp = statsAt50(form.baseStats, w.value.sp, w.value.nature, data.rules.maxSpPerStat).hp
        return FoeSet(
            w.value, w.p / sum, w.p, form, theirSide(data, w.value, form, t.hpPercent, t.state.itemGone, t.state.intimidated), maxHp,
            ceil(t.hpPercent * maxHp / 100.0).toInt().coerceIn(1, maxHp), w.value.item == "sitrusberry" && !t.state.itemGone,
            theirSpeed(data, w.value, t.state, field, mega = true),
        )
    }

    /**
     * The sets of [foe] outside its top [TOP_SETS] that are likeliest to survive [move] (mine) or fail to KO with it (theirs): per
     * form, item and ability the one with the most bulk (or the least offence) for the move's category, plus the three most overall.
     * A shortcut: abilities and items are judged only through these picks, not every set; enough to tell "sure" from "likely".
     */
    fun survivors(foe: Foe, move: Move, theyDefend: Boolean): List<FoeSet> {
        val rest = foe.mon.belief.sets.sortedByDescending { it.p }.drop(TOP_SETS)
        if (rest.isEmpty()) return emptyList()
        val special = move.category == "Special"
        val scored = rest.mapNotNull { w ->
            val form = formOf(data, w.value, mega = true) ?: return@mapNotNull null
            val st = statsAt50(form.baseStats, w.value.sp, w.value.nature, data.rules.maxSpPerStat)
            val score = if (theyDefend) st.hp.toDouble() * (if (special) st.spd else st.def) else -(if (special) st.spa else st.atk).toDouble()
            Triple(w, score, Triple(w.value.formId, w.value.item, w.value.ability))
        }.sortedByDescending { it.second }
        val picks = (scored.take(3) + scored.distinctBy { it.third }).distinctBy { it.first.value }
        return picks.mapNotNull { foeSet(foe.mon, it.first, 1.0) }
    }

    private fun foeOf(j: Int, t: TheirMon): Foe? {
        val top = t.belief.sets.sortedByDescending { it.p }.take(TOP_SETS)
        val sum = top.sumOf { it.p }.takeIf { it > 0 } ?: return null
        val sets = top.mapNotNull { foeSet(t, it, sum) }
        if (sets.isEmpty()) return null
        // Fake Out and First Impression work only on its first turn out.
        val known = t.belief.moves.filter { (it.revealed || it.p >= THEIR_MOVE_MIN_P) && (t.firstTurnOut || it.moveId !in FIRST_TURN_MOVES) }
            .mapNotNull { data.movesById[it.moveId] }
        // Nothing known (no usage, nothing revealed): assume its strongest STAB move, so it still threatens something.
        val moves = known.filter { calcSupports(it) }.ifEmpty { listOfNotNull(defaultMoveId(data, sets.first().form)?.let(data.movesById::get)) }
        val total = t.belief.sets.sumOf { it.p }
        val speeds = {
            t.belief.sets.mapNotNull { w ->
                val form = formOf(data, w.value, mega = true) ?: return@mapNotNull null
                SpeedSet(w.p / total, theirSpeed(data, w.value, t.state, field, mega = true), abilityAs(w.value, form))
            }
        }
        return Foe(j, t, sets, moves, (sets.sumOf { it.beliefP } / total).coerceAtMost(1.0), speeds)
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
            val guarded = defender.copy(allyAbility = guardOf(attacker, defender, mineDefends))
            damageOf(data, CalcInputs(attacker.copy(moveId = move.id), guarded, fieldFor(field, mineDefends, crit, spreadMultiple = spread)))
        }

    /**
     * Doubles: the Armor Tail, Queenly Majesty or Dazzling of [defender]'s partner, which stops priority moves into it; never the
     * [attacker]'s own (a move into a partner). Mine are known; a foe's counts when its belief holds it at least half the time.
     */
    private fun guardOf(attacker: Side, defender: Side, mineDefends: Boolean): String? {
        if (!field.doubles) return null
        val ability = if (mineDefends) me.filterNotNull().singleOrNull { it.side != defender && it.side != attacker }?.ability
        else foes.filterNotNull().singleOrNull { f -> f.sets.none { it.side.speciesId == defender.speciesId } }
            ?.let { f -> f.mon.belief.abilityShares().filter { it.value in PRIORITY_BLOCKERS }.maxByOrNull { it.p }?.takeIf { it.p >= 0.5 }?.value }
        return ability?.takeIf { it in PRIORITY_BLOCKERS }
    }

    /**
     * Why my [move] fails on set [f] before it lands, for its priority ([priorityBlock]): Armor Tail and the like on the target or its
     * partner, Psychic Terrain on a grounded target, or a Prankster status move on a Dark type. Null when nothing stops it.
     */
    fun myPriorityBlock(m: Me, move: Move, f: FoeSet): String? {
        val b = defenderBattler(data, f.side)
        return priorityBlock(move, myPriority(m, move), m.ability, f.ability, guardOf(m.side, f.side, false), f.form.types, isGrounded(b, b.ability, b.item), field.terrain)
    }

    fun myPriority(m: Me, move: Move?): Int = move?.let { priorityOf(it, m.ability, m.hpPercent, field.terrain) } ?: 0
    fun theirPriority(foe: Foe, f: FoeSet, move: Move?): Int = theirPriority(foe, f.ability, move)
    fun theirPriority(foe: Foe, ability: String?, move: Move?): Int = move?.let { priorityOf(it, ability, foe.mon.hpPercent, field.terrain) } ?: 0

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

/**
 * Uses of [d] that KO from [startHp], later ones as they land (no Multiscale, a resist berry eaten, Sitrus healed once), misses
 * not counted: the first use with any chance and the first that is sure, each capped at [MANY_HITS].
 */
fun hitsToKo(d: MoveDamage, startHp: Int, sitrus: Boolean): Pair<Int, Int> {
    if (d.effectiveness == 0.0) return MANY_HITS to MANY_HITS
    val ko = koByUse(
        d.hits.map { it.rolls }, d.later.map { it.rolls }, d.defenderHp, startHp.coerceIn(1, d.defenderHp), MANY_HITS,
        sitrus && startHp > d.defenderHp / 2, d.counts.filterKeys { it > 0 }, d.knockAt, d.sturdy, d.sash,
    )
    fun first(atLeast: Double) = (ko.indexOfFirst { it >= atLeast }.takeIf { it >= 0 } ?: (MANY_HITS - 1)) + 1
    return first(1e-9) to first(1 - 1e-9)
}

/** True when [move] spends this turn charging: two-turn moves, unless the weather, the user's Mega Sol or a Power Herb skips it. */
fun charges(move: Move, weather: Weather, item: String?, ability: String?): Boolean = move.has("charge") && item != "powerherb" &&
    // shortcut: Cloud Nine and Air Lock still let the weather skip the charge here; add them if they ever matter.
    !((weather == Weather.SUN || ability == "megasol") && move.id in SUN_SKIPS || weather == Weather.RAIN && move.id == "electroshot")

private val SUN_SKIPS = setOf("solarbeam", "solarblade")

/** The move's chance to hit, 0..1. */
fun accuracyOf(d: MoveDamage): Double = ((d.accuracy ?: 100).coerceIn(0, 100)) / 100.0

/** Mean damage of one use that lands, in HP (hit counts weighted). */
fun meanDamage(d: MoveDamage): Double {
    if (d.effectiveness == 0.0) return 0.0
    val total = d.counts.values.sum().takeIf { it > 0 } ?: return 0.0
    val perHit = d.hits.map { it.rolls.average() }
    return d.counts.entries.sumOf { (k, p) -> p / total * perHit.take(k).sum() }
}
