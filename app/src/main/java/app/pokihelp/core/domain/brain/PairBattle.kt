package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.TERRAIN_SETTERS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.WEATHER_SETTERS
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.fieldSetterOrder
import app.pokihelp.core.domain.damage.fieldWarTie
import app.pokihelp.core.domain.damage.goodAsGoldBlocks
import app.pokihelp.core.domain.damage.isGrounded
import app.pokihelp.core.domain.damage.priorityBlock
import app.pokihelp.core.domain.damage.effectivePriority
import app.pokihelp.core.domain.damage.weatherCancelled

/** What stops my speed plan on turn 1: nothing, my setter is Taunted before it moves, or it faints before it moves. */
enum class PlanStop { NONE, SETTER_TAUNTED, SETTER_KO }

/**
 * How a pair does against another over [PAIR_TURNS] turns. [value]: 0 to 1, 0.5 even. [myHp] / [foeHp]: the expected HP left on each
 * side, as a share of two full Pokémon. [turns]: one line per turn, only when asked for.
 */
data class PairOutcome(val value: Double, val myHp: Double, val foeHp: Double, val turns: List<String>)

/** [PairAct.target]: the user's own partner. */
internal const val PARTNER = 2

/** One scripted action for [PairBattle.script]: [moveId] at the foe in place [target] (0 or 1) or at its [PARTNER], null for a move with no target. */
internal data class PairAct(val moveId: String, val target: Int? = null)

/** Where a scripted battle ends: the expected HP share of each Pokémon, by place. */
internal data class PairEnd(val myHp: List<Double>, val foeHp: List<Double>, val trickRoom: Boolean, val turns: List<String>)

internal const val PAIR_TURNS = 3
/** What moving first against everything after the last turn adds to the value; moving last takes it off. */
internal const val SPEED_CONTROL_VALUE = 0.05

// Protect's three judgment numbers, for a sweep to set. None is measured yet.
/** How often a foe reads a Protect and aims at the partner instead: nobody attacks into it every time. */
internal const val PROTECT_READ = 0.5
/** What a side counts a Protect as costing, in Pokémon: a turn given away. */
internal const val PROTECT_COST = 0.25
/** The last turn a Protect is offered: the battle goes on after [PAIR_TURNS], so one there would only hide damage. */
internal const val PROTECT_LAST_TURN = PAIR_TURNS - 1

/**
 * A deterministic 2v2 (pair judge 2026-12-28): the first two of each side play three turns, no switches. Each turn a side takes the
 * joint action that leaves it best off against the other side's best plain attacks, looking ahead with plain attacks to the last
 * turn. Damage is the calc's mean roll read from [table]; a miss chance leaves the target alive with that probability, so everything
 * is an expected value and a pair against itself is exactly 0.5.
 */
class PairBattle(private val data: GameData, private val table: PairTable) {

    private data class Matchup(val a: List<TeamSlot>, val b: List<TeamSlot>, val weather: Weather, val terrain: Terrain)

    /** Worked-out battles not in use, the latest used last: the same four meet again for every [PlanStop] and after an edit elsewhere. */
    private val idle = object : LinkedHashMap<Matchup, PairFight>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Matchup, PairFight>) = size > KEPT
    }

    /** Runs [block] on the battle of these four, which no other thread has meanwhile. */
    private inline fun <T> fight(a: List<Member>, b: List<Member>, weather: Weather, terrain: Terrain, block: (PairFight) -> T): T {
        val key = Matchup(a.map { it.slot }, b.map { it.slot }, weather, terrain)
        val fight = synchronized(idle) { idle.remove(key) } ?: PairFight(table, a, b, weather, terrain)
        val out = block(fight)
        synchronized(idle) { idle[key] = fight }
        return out
    }

    fun play(mine: List<Member>, foes: List<Member>, stop: PlanStop = PlanStop.NONE, explain: Boolean = false): PairOutcome {
        val a = mine.take(2)
        val b = foes.take(2)
        // Setters at the same Speed flip a coin for the field: the mean of each result.
        val fields = fields(a, b)
        var value = 0.0
        var my = 0.0
        var their = 0.0
        var turns = emptyList<String>()
        fields.forEachIndexed { n, (weather, terrain) -> fight(a, b, weather, terrain) { fight ->
            val state = fight.start()
            if (stop != PlanStop.NONE) planSetter(a)?.let { setter ->
                val at = a.indexOf(setter)
                if (stop == PlanStop.SETTER_KO) fight.faint(state, at) else if (tauntLands(setter, a, b)) fight.taunt(state, at)
            }
            val lines = if (explain && n == 0) ArrayList<String>() else null
            fight.playOut(state, lines)
            value += fight.value(state)
            my += fight.hp(state, 0) / 2
            their += fight.hp(state, 1) / 2
            if (lines != null) turns = lines
        } }
        return PairOutcome((value / fields.size).coerceIn(0.0, 1.0), my / fields.size, their / fields.size, turns)
    }

    /**
     * Whether a Taunt from [foes] works on [setter] beside its partner in [mine]: from a foe that runs Taunt when one does (Prankster's
     * fails on a Dark type and beside Armor Tail), else from an ordinary one.
     */
    internal fun tauntLands(setter: Member, mine: List<Member>, foes: List<Member>): Boolean {
        val partner = mine.firstOrNull { it !== setter }
        if (tauntShield(setter, partner) || setter.slot.item == MENTAL_HERB) return false
        val move = data.movesById["taunt"] ?: return true
        val users = foes.filter { "taunt" in it.moveIds }
        val terrain = fields(mine, foes).first().second
        return users.isEmpty() && !goodAsGoldBlocks(move, setter.ability) || users.any { u ->
            !goodAsGoldBlocks(move, setter.ability, u.ability) && priorityBlock(
                move, effectivePriority(move, u.ability, 100.0, terrain), u.ability, setter.ability, partner?.ability, setter.types,
                isGrounded(setter.defender, setter.ability, setter.slot.item), terrain,
            ) == null
        }
    }

    /**
     * The weather and terrain once all four are out: the last ability to go off stays ([fieldSetterOrder]), none while Cloud Nine or Air
     * Lock is in. Several when the last setters tie on Speed.
     */
    internal fun fields(mine: List<Member>, foes: List<Member>): List<Pair<Weather, Terrain>> {
        val all = mine.take(2) + foes.take(2)
        val weathers = if (weatherCancelled(all.map { it.ability })) listOf(Weather.NONE) else lastSet(all, WEATHER_SETTERS) ?: listOf(Weather.NONE)
        val terrains = lastSet(all, TERRAIN_SETTERS) ?: listOf(Terrain.NONE)
        return weathers.flatMap { w -> terrains.map { w to it } }
    }

    private fun <T : Enum<T>> lastSet(all: List<Member>, setters: Map<String, T>): List<T>? {
        val order = fieldSetterOrder(all.filter { it.ability in setters }, { it.speed }, { it.isMega })
        val last = order.lastOrNull() ?: return null
        return order.filter { it === last || fieldWarTie(it, last, { m -> m.speed }, { m -> m.isMega }) }.map { setters.getValue(it.ability!!) }.distinct().sorted()
    }

    /** Plays [turns] exactly as given (my actions, their actions); null for a Pokémon that does nothing. The mechanics tests use it. */
    internal fun script(mine: List<Member>, foes: List<Member>, turns: List<Pair<List<PairAct?>, List<PairAct?>>>): PairEnd {
        val (weather, terrain) = fields(mine, foes).first()
        val fight = PairFight(table, mine.take(2), foes.take(2), weather, terrain)
        val s = fight.start()
        val lines = ArrayList<String>()
        for ((my, their) in turns) {
            val acts = IntArray(4) { i -> (if (i < 2) my.getOrNull(i) else their.getOrNull(i - 2))?.let { fight.code(i, it) } ?: IDLE }
            fight.turn(s, acts, lines)
        }
        return PairEnd(mine.take(2).indices.map { fight.hpOf(s, it) }, foes.take(2).indices.map { fight.hpOf(s, it + 2) }, fight.trickRoom(s), lines)
    }

    private companion object {
        const val KEPT = 512
    }
}

/** The Pokémon a stopped plan is about: the first of [pair] with Trick Room, else with Tailwind. */
internal fun planSetter(pair: List<Member>): Member? = pair.firstOrNull { Role.TRICK_ROOM in it.roles } ?: pair.firstOrNull { Role.TAILWIND in it.roles }

internal const val MENTAL_HERB = "mentalherb"

/** Abilities that keep Taunt and Encore off their holder (Oblivious: Taunt only; Magic Bounce sends them back). */
private const val AROMA_VEIL = "aromaveil"
internal const val MAGIC_BOUNCE = "magicbounce"

/** An ability stops Taunt (or Encore, [encore]) on [target]: its own, or its partner's Aroma Veil. */
internal fun tauntShield(target: Member, partner: Member?, encore: Boolean = false): Boolean =
    target.ability == AROMA_VEIL || partner?.ability == AROMA_VEIL || target.ability == MAGIC_BOUNCE || !encore && target.ability == "oblivious"
