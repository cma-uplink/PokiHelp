package app.pokihelp.core.domain.brain.opening

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.TERRAIN_SEEDS
import app.pokihelp.core.domain.brain.WEATHER_CHARGE_MOVES
import app.pokihelp.core.domain.brain.asWeather
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.MOLD_BREAKERS
import app.pokihelp.core.domain.damage.RESIST_BERRIES
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.TERRAIN_SETTERS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.WEATHER_SETTERS
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.calcMoveDamage
import app.pokihelp.core.domain.damage.finalSpeed
import app.pokihelp.core.domain.damage.intimidateBoosts
import app.pokihelp.core.domain.damage.isGrounded
import app.pokihelp.core.domain.pro.CHOICE_ITEMS
import app.pokihelp.core.domain.pro.prep.takesSandChip
import app.pokihelp.core.domain.pro.priorityOf
import kotlin.math.max
import kotlin.math.min

/*
 * The first turns of a Doubles battle, played by the rules of Showdown's Champions mod (sim/battle.ts, sim/battle-queue.ts,
 * data/moves.ts, data/abilities.ts, data/conditions.ts and data/mods/champions, at the commit the app's data comes from).
 *
 * Nothing is rolled: every hit does its mean damage, and a miss, a sleep or a KO is kept as a chance. A Pokémon that is 30% likely
 * to be down acts at 70% strength, so the same input always gives the same line.
 */

/** Where an action goes: a foe's place (0 or 1), both foes, or its own side. */
const val AT_BOTH = 2
const val AT_OWN = 3

/** One choice of an active Pokémon. */
data class Choice(val act: Act, val move: Move?, val target: Int) {
    companion object { val WAIT = Choice(Act.WAIT, null, AT_OWN) }
}

/** What an action did to one Pokémon. Damage and [hpAfter] in percent of its max HP; [ko]: the chance this hit takes it out; [blocked]: what stopped it. */
data class Effected(val mine: Boolean, val mon: Int, val minPercent: Double, val maxPercent: Double, val ko: Double, val hpAfter: Double, val blocked: String? = null)

/** The field after a step: turns left (0: not up). */
data class FieldNow(val weather: Weather, val weatherTurns: Int, val terrain: Terrain, val myTailwind: Int, val theirTailwind: Int, val trickRoom: Int)

/**
 * One step of a line, in the order it happened (turn 0: the leads walking in). [mon]: the acting Pokémon's index in its side's
 * four. [chance]: how likely it really acts. [because]: reason keys, such as "weather:SUN", "redirect", "flinch", "spread".
 */
data class Step(
    val turn: Int, val order: Int, val mine: Boolean, val mon: Int, val act: Act, val moveId: String?, val targets: List<Effected>,
    val chance: Double, val because: List<String>, val field: FieldNow,
)

/**
 * A played-out opening. [mine], [foes]: leads first, then the back two. [value]: how far ahead my side is at the end, -1..1.
 * [hp], [alive]: each Pokémon's HP share and its chance to still stand, mine (0..3) then theirs (4..7).
 */
class Line(val mine: List<Member>, val foes: List<Member>, val steps: List<Step>, val value: Double, val hp: List<Double>, val alive: List<Double>)

private const val ATK = 0
private const val SPA = 1
private const val DEF = 2
private const val SPD = 3
private const val SPE = 4
private val STATS = arrayOf(Stat.ATK, Stat.SPA, Stat.DEF, Stat.SPD, Stat.SPE)

/** Below this chance to stand, a Pokémon counts as down: the next one comes in. Effects that are on or off need more than this too. */
internal const val DOWN = 0.5
/** How many each side brings. */
internal const val FOUR = 4

/** One Pokémon as the opening needs it: its battle form, and the ability and Speed it walks in with before a Mega Evolution. */
internal class Fielded(data: GameData, val m: Member) {
    val entryAbility: String? = if (m.isMega) m.slot.ability ?: m.species.abilities.slot0 else m.ability
    val entrySpeed: Int = if (m.isMega) memberFacts(data, m.slot.copy(item = null))?.speed ?: m.speed else m.speed
    val battler: Battler = m.attacker.copy(ability = m.ability, weightKg = m.form.weightkg, speciesId = m.form.id, itemRemovable = !m.isMega)
    val moves: List<Move> = m.moves
    val choice: Boolean = m.slot.item in CHOICE_ITEMS
    val types: List<String> get() = m.types
    val hp: Int get() = m.stats.hp
}

/** A hit's mean, weakest and strongest damage as shares of the target's max HP, and its chance to land. */
internal class Hit(val mean: Double, val min: Double, val max: Double, val accuracy: Double, val single: Boolean) {
    /** The chance to take [hp] (a share of max HP): rolls are spread evenly between the weakest and the strongest. */
    fun ko(hp: Double, holds: Boolean): Double = when {
        max <= 0.0 || holds && single && hp >= FULL -> 0.0
        min >= hp -> 1.0
        max < hp -> 0.0
        else -> (max - hp) / max(1e-9, max - min)
    }
    fun times(by: Double) = if (by == 1.0) this else Hit(mean * by, min * by, max * by, accuracy, single)
}

private const val FULL = 0.999
private val NO_HIT = Hit(0.0, 0.0, 0.0, 1.0, true)

/** The battle's moving parts; copied for every line that is tried. Units 0..3 are mine, 4..7 the foes'. */
internal class State {
    val hp = DoubleArray(8) { 1.0 }
    val alive = DoubleArray(8) { 1.0 }
    val stages = Array(8) { IntArray(5) }
    /** Chance to be asleep, and how often it tried to act since. */
    val sleep = DoubleArray(8)
    val sleepTries = IntArray(8)
    val paralysed = BooleanArray(8)
    val burned = BooleanArray(8)
    val itemGone = BooleanArray(8)
    val unburden = BooleanArray(8)
    val turnsOut = IntArray(8)
    val stalled = BooleanArray(8)
    val taunt = IntArray(8)
    /** The only move it may use (Choice items, Encore), or -1; [lockTurns] for Encore. */
    val lock = IntArray(8) { -1 }
    val lockTurns = IntArray(8)
    val lastMove = IntArray(8) { -1 }
    /** The two places of each side: unit index or -1. */
    val place = intArrayOf(0, 1, 4, 5)
    val benched = booleanArrayOf(false, false, true, true, false, false, true, true)
    val tailwind = IntArray(2)
    val veil = IntArray(2)
    var trickRoom = 0
    var weather = Weather.NONE
    var weatherTurns = 0
    var terrain = Terrain.NONE
    var terrainTurns = 0

    fun copy(): State = State().also { s ->
        hp.copyInto(s.hp); alive.copyInto(s.alive)
        for (i in 0..7) stages[i].copyInto(s.stages[i])
        sleep.copyInto(s.sleep); sleepTries.copyInto(s.sleepTries); paralysed.copyInto(s.paralysed); burned.copyInto(s.burned)
        itemGone.copyInto(s.itemGone); unburden.copyInto(s.unburden); turnsOut.copyInto(s.turnsOut); stalled.copyInto(s.stalled)
        taunt.copyInto(s.taunt); lock.copyInto(s.lock); lockTurns.copyInto(s.lockTurns); lastMove.copyInto(s.lastMove)
        place.copyInto(s.place); benched.copyInto(s.benched); tailwind.copyInto(s.tailwind); veil.copyInto(s.veil)
        s.trickRoom = trickRoom; s.weather = weather; s.weatherTurns = weatherTurns; s.terrain = terrain; s.terrainTurns = terrainTurns
    }

    fun up(u: Int) = u >= 0 && alive[u] > 0.05
    fun field() = FieldNow(weather, weatherTurns, terrain, tailwind[0], tailwind[1], trickRoom)
}

/**
 * The rules: one turn at a time for two sides of up to four. Damage comes from the app's calc ([calcMoveDamage]) and is kept per
 * situation, because the same hits come up in almost every line.
 */
internal class Arena(private val data: GameData, mine: List<Member>, foes: List<Member>) {
    val units: List<Fielded?> = (oneMega(mine) + oneMega(foes)).map { it?.let { m -> Fielded(data, m) } }

    /** Four places; only the first Mega Stone holder evolves, the others battle as they are. */
    private fun oneMega(side: List<Member>): List<Member?> {
        val mega = side.indexOfFirst { it.isMega }
        return List(FOUR) { i -> side.getOrNull(i)?.let { m -> if (m.isMega && i != mega) memberFacts(data, m.slot.copy(item = null)) else m } }
    }
    private val hits = HashMap<Long, Hit>()
    private val speeds = HashMap<Int, Int>()

    fun unit(u: Int): Fielded = units[u]!!
    fun side(u: Int) = if (u < FOUR) 0 else 1

    // Reading the state

    fun grounded(s: State, u: Int) = isGrounded(unit(u).battler, unit(u).m.ability, item(s, u))
    fun item(s: State, u: Int): String? = if (s.itemGone[u] && !unit(u).m.isMega) null else unit(u).battler.item
    fun foe(s: State, u: Int, k: Int): Int = s.place[if (side(u) == 0) 2 + k else k]
    fun allyOf(s: State, u: Int): Int { val k = if (side(u) == 0) 0 else 2; return if (s.place[k] == u) s.place[k + 1] else s.place[k] }
    private fun field(s: State, both: Boolean) = Field(doubles = true, weather = s.weather, terrain = s.terrain, spreadHitsMultiple = both)
    private fun bit(b: Boolean) = if (b) 1 else 0

    /** Turn-order Speed, read again before every action: since Gen 8 a change counts at once (sim/battle.ts, runAction). */
    fun speed(s: State, u: Int): Int {
        var key = u
        key = key * 13 + s.stages[u][SPE] + 6
        key = key * 2 + bit(s.tailwind[side(u)] > 0)
        key = key * 2 + bit(s.paralysed[u])
        key = key * 2 + bit(s.unburden[u])
        key = key * 2 + bit(s.itemGone[u])
        key = key * 5 + s.weather.ordinal
        key = key * 5 + s.terrain.ordinal
        return speeds.getOrPut(key) {
            finalSpeed(
                unit(u).battler.copy(
                    item = item(s, u), boosts = mapOf(Stat.SPE to s.stages[u][SPE]),
                    status = if (s.paralysed[u]) Status.PARALYSIS else Status.NONE, abilityOn = s.unburden[u],
                ),
                s.tailwind[side(u)] > 0, field(s, true),
            )
        }
    }

    fun priority(s: State, u: Int, c: Choice): Int =
        c.move?.let { priorityOf(it, unit(u).m.ability, s.hp[u] * 100, if (grounded(s, u)) s.terrain else Terrain.NONE) } ?: 0

    /** One use of move number [k] of [a] into [d] as things stand. */
    fun hit(s: State, a: Int, d: Int, k: Int, both: Boolean): Hit {
        val me = unit(a)
        val foe = unit(d)
        val move = me.moves[k]
        val special = move.category == "Special"
        // HP in steps of 5%: only moves that read the user's HP change with it.
        val left = if (move.id in HP_MOVES) (s.hp[a] * 20).toInt().coerceIn(1, 20) else 20
        val full = s.hp[d] >= FULL
        var key = (a * 8 + d).toLong()
        key = key * 4 + k
        key = key * 13 + s.stages[a][if (special) SPA else ATK] + 6
        key = key * 13 + s.stages[d][if (special) SPD else DEF] + 6
        key = key * 21 + left
        key = key * 2 + bit(full)
        key = key * 2 + bit(s.itemGone[a])
        key = key * 2 + bit(s.itemGone[d])
        key = key * 2 + bit(s.burned[a])
        key = key * 2 + bit(both)
        key = key * 5 + s.weather.ordinal
        key = key * 5 + s.terrain.ordinal
        return hits.getOrPut(key) {
            val from = me.battler.copy(
                item = item(s, a), hpPercent = left * 5, status = if (s.burned[a]) Status.BURN else Status.NONE,
                boosts = mapOf(Stat.ATK to s.stages[a][ATK], Stat.SPA to s.stages[a][SPA], Stat.DEF to s.stages[a][DEF]),
            )
            val to = foe.battler.copy(
                item = item(s, d), hpPercent = if (full) 100 else 99, hitBefore = !full,
                boosts = mapOf(Stat.DEF to s.stages[d][DEF], Stat.SPD to s.stages[d][SPD], Stat.ATK to s.stages[d][ATK]),
            )
            val r = calcMoveDamage(from, to, move, field(s, both), data.typeChart)
            val top = foe.hp.toDouble()
            if (r.effectiveness <= 0.0) NO_HIT
            else Hit(r.hits.sumOf { it.rolls.average() } / top, r.min / top, r.max / top, (r.accuracy ?: 100) / 100.0, r.hits.size == 1)
        }
    }

    fun spreads(s: State, move: Move) = move.target in SPREAD_TARGETS || move.id == "expandingforce" && s.terrain == Terrain.PSYCHIC

    /** Whether [move] loses a turn charging here: such a move is no opening attack. */
    fun charges(s: State, move: Move): Boolean = WEATHER_CHARGE_MOVES[move.id]?.let { it.asWeather() != s.weather } ?: (move.id in SLOW_MOVES)

    // Entering

    /** The start: the leads walk in, fastest first, then Mega Evolutions happen before the first move (megaEvo 104, move 200 in the queue). */
    fun start(log: MutableList<Step>?): State {
        val s = State()
        for (u in 0..7) if (units[u] == null) { s.alive[u] = 0.0; s.hp[u] = 0.0; s.benched[u] = false }
        for (k in 0..3) if (units[s.place[k]] == null) s.place[k] = -1
        val leads = s.place.filter { it >= 0 }.sortedWith(compareBy({ -unit(it).entrySpeed }, { -it }))
        leads.forEach { enter(s, it, unit(it).entryAbility, Act.ENTER, 0, log) }
        leads.filter { unit(it).m.isMega }.forEach { enter(s, it, unit(it).m.ability, Act.MEGA, 1, log) }
        return s
    }

    /** What an ability does as its Pokémon comes in or Mega Evolves. Weather and terrain set later replace what was there. */
    private fun enter(s: State, u: Int, ability: String?, act: Act, turn: Int, log: MutableList<Step>?) {
        val why = ArrayList<String>(2)
        WEATHER_SETTERS[ability]?.let { if (it != s.weather) { setWeather(s, u, it); why += "weather:$it" } }
        TERRAIN_SETTERS[ability]?.let {
            if (it != s.terrain) {
                s.terrain = it
                s.terrainTurns = if (item(s, u) == "terrainextender") 8 else 5
                why += "terrain:$it"
                for (v in s.place) if (v >= 0) seed(s, v)
            }
        }
        if (ability == "intimidate") for (k in 0..1) foe(s, u, k).let { if (s.up(it)) { intimidated(s, it); why += "intimidate:${it % FOUR}" } }
        if (ability == "hospitality") allyOf(s, u).let { if (s.up(it)) { s.hp[it] = min(1.0, s.hp[it] + 0.25); why += "heal:${it % FOUR}" } }
        seed(s, u)
        if (log != null && (why.isNotEmpty() || act == Act.MEGA || turn > 0)) log += Step(turn, 0, side(u) == 0, u % FOUR, act, null, emptyList(), 1.0, why, s.field())
    }

    private fun setWeather(s: State, u: Int, w: Weather) { s.weather = w; s.weatherTurns = if (ROCKS[item(s, u)] == w) 8 else 5 }

    /** A terrain seed is eaten on its terrain: +1 to a defense, and Unburden doubles Speed from then on. */
    private fun seed(s: State, u: Int) {
        val kind = TERRAIN_SEEDS[item(s, u)]?.name ?: return
        if (kind != s.terrain.name) return
        raise(s, u, if (kind == "ELECTRIC" || kind == "GRASSY") DEF else SPD, 1)
        lose(s, u)
    }

    private fun lose(s: State, u: Int) {
        if (s.itemGone[u] || unit(u).m.isMega) return
        s.itemGone[u] = true
        if (unit(u).m.ability == "unburden") s.unburden[u] = true
    }

    private fun intimidated(s: State, u: Int) {
        intimidateBoosts(unit(u).m.ability).forEach { (stat, by) -> raise(s, u, STATS.indexOf(stat), by) }
        herb(s, u)
    }

    private fun raise(s: State, u: Int, stat: Int, by: Int) { s.stages[u][stat] = (s.stages[u][stat] + by).coerceIn(-6, 6) }

    /** Changes stats; [byFoe]: Clear Body and the like hold, Defiant and Competitive answer a drop. */
    private fun change(s: State, u: Int, by: IntArray, byFoe: Boolean) {
        val ability = unit(u).m.ability
        val drops = by.any { it < 0 }
        if (byFoe && drops && ability in DROP_PROOF) return
        val sign = if (ability == "contrary") -1 else 1
        for (k in 0..4) if (by[k] != 0) raise(s, u, k, by[k] * sign)
        if (byFoe && drops) { if (ability == "defiant") raise(s, u, ATK, 2) else if (ability == "competitive") raise(s, u, SPA, 2) }
        herb(s, u)
    }

    /** White Herb undoes lowered stats once. */
    private fun herb(s: State, u: Int) {
        if (s.stages[u].none { it < 0 } || item(s, u) != "whiteherb") return
        for (k in 0..4) s.stages[u][k] = max(0, s.stages[u][k])
        lose(s, u)
    }

    // One turn

    /** Plays [mine] and [foes] (a choice per place) on [s] in place. [log] takes the steps. */
    fun turn(s: State, mine: Array<Choice>, foes: Array<Choice>, turn: Int, log: MutableList<Step>?) {
        val choice = arrayOfNulls<Choice>(8)
        for (k in 0..1) {
            if (s.place[k] >= 0) choice[s.place[k]] = mine[k]
            if (s.place[k + 2] >= 0) choice[s.place[k + 2]] = foes[k]
        }
        val t = Turn(s, choice, turn, log)
        while (true) {
            val u = t.next()
            if (u < 0) break
            t.act(u)
        }
        end(s, turn, log)
    }

    private inner class Turn(val s: State, val choice: Array<Choice?>, val turn: Int, val log: MutableList<Step>?) {
        val moved = BooleanArray(8)
        /** Chance to be behind Protect, and to flinch. */
        val guard = DoubleArray(8)
        val flinch = DoubleArray(8)
        /** Who draws the foes' moves on each side, and whether with powder. */
        val magnet = intArrayOf(-1, -1)
        val powder = BooleanArray(2)
        val helped = BooleanArray(8)
        val wide = BooleanArray(2)
        val quick = BooleanArray(2)
        var urged = -1
        var order = 0

        /** The next to act: highest priority, then Speed as it is now (lowest in Trick Room). A tie goes to the foe: plan for the worse flip. -1: nobody. */
        fun next(): Int {
            val now = urged
            urged = -1
            if (now >= 0 && !moved[now] && s.up(now)) return now
            var best = -1; var bp = 0; var bs = 0
            for (u in s.place) {
                if (u < 0 || moved[u] || !s.up(u)) continue
                val c = choice[u] ?: continue // came in this turn: it acts from the next one
                val p = priority(s, u, c)
                val v = if (s.trickRoom > 0) -speed(s, u) else speed(s, u)
                if (best < 0 || p > bp || p == bp && (v > bs || v == bs && side(u) == 1 && side(best) == 0)) { best = u; bp = p; bs = v }
            }
            return best
        }

        fun act(u: Int) {
            moved[u] = true
            order++
            val c = choice[u]!!
            val me = unit(u)
            // Sleep in Champions: the first try always fails, the second wakes it one time in three, the third always.
            if (s.sleep[u] > 0) {
                s.sleepTries[u]++
                if (s.sleepTries[u] == 2) s.sleep[u] *= 2.0 / 3 else if (s.sleepTries[u] > 2) s.sleep[u] = 0.0
            }
            val why = ArrayList<String>(2)
            var w = s.alive[u] * (1 - s.sleep[u]) * (1 - flinch[u]) * if (s.paralysed[u]) 7.0 / 8 else 1.0
            if (flinch[u] > 0.3) why += "flinch"
            if (s.sleep[u] > 0.3) why += "asleep"
            val move = c.move
            if (move == null || move.category == "Status" && s.taunt[u] > 0) {
                if (move != null) why += "taunted"
                return record(u, c, emptyList(), if (move == null) w else 0.0, why)
            }
            s.lastMove[u] = me.moves.indexOfFirst { it.id == move.id }
            if (me.choice && !s.itemGone[u]) s.lock[u] = s.lastMove[u]
            if (c.act != Act.PROTECT) s.stalled[u] = false
            val out = ArrayList<Effected>(2)
            val prio = priority(s, u, c)
            val mySide = side(u)
            val goes = w > DOWN
            when (c.act) {
                Act.PROTECT -> { guard[u] = w; s.stalled[u] = true }
                Act.WIDE_GUARD -> if (goes) wide[mySide] = true
                Act.QUICK_GUARD -> if (goes) quick[mySide] = true
                Act.REDIRECT -> if (goes) { magnet[mySide] = u; powder[mySide] = move.id == "ragepowder" }
                Act.TAILWIND -> if (goes) s.tailwind[mySide] = 4
                Act.TRICK_ROOM -> if (goes) s.trickRoom = if (s.trickRoom > 0) 0 else 5
                Act.WEATHER -> if (goes) FIELD_WEATHER[move.id]?.let { setWeather(s, u, it) }
                Act.VEIL -> if (goes && s.weather == Weather.SNOW) s.veil[mySide] = if (item(s, u) == "lightclay") 8 else 5
                Act.HELPING_HAND -> allyOf(s, u).let { if (goes && it >= 0 && !moved[it]) helped[it] = true }
                Act.AFTER_YOU -> allyOf(s, u).let { if (goes && it >= 0 && !moved[it]) urged = it }
                Act.SETUP -> if (goes) SETUP[move.id]?.let { change(s, u, it, byFoe = false) }
                Act.SLEEP, Act.STATUS, Act.TAUNT, Act.ENCORE, Act.PARTING -> aim(u, c.target, move, why).let { if (it >= 0) out += afflict(u, it, c.act, move, w, prio) }
                else -> w = strike(u, c, move, w, prio, why, out)
            }
            record(u, c, out, w, why)
            if (move.id in PIVOTS && goes && out.any { it.blocked == null }) bench(s, u, turn, log)
        }

        private fun record(u: Int, c: Choice, out: List<Effected>, w: Double, why: List<String>) {
            log?.add(Step(turn, order, side(u) == 0, u % FOUR, c.act, c.move?.id, out, w, why, s.field()))
        }

        /** Who a single-target move really hits: a redirector, a Lightning Rod, the chosen foe, or the other one when that is down. */
        private fun aim(u: Int, target: Int, move: Move, why: MutableList<String>): Int {
            val me = unit(u)
            val chosen = if (target < 2) foe(s, u, target) else -1
            val m = magnet[1 - side(u)]
            if (m >= 0 && s.up(m) && me.m.ability !in TRACKERS && !(powder[1 - side(u)] && powderProof(u))) {
                if (chosen != m) why += "redirect"
                return m
            }
            if (move.category != "Status" && me.m.ability !in MOLD_BREAKERS) for (v in intArrayOf(foe(s, u, 0), foe(s, u, 1), allyOf(s, u))) {
                if (s.up(v) && TYPE_MAGNETS[unit(v).m.ability] == move.type) { if (chosen != v) why += "redirect:${unit(v).m.ability}"; return v }
            }
            if (s.up(chosen)) return chosen
            for (k in 0..1) if (s.up(foe(s, u, k))) return foe(s, u, k)
            return -1
        }

        private fun powderProof(u: Int) = "Grass" in unit(u).types || unit(u).m.ability == "overcoat"

        /** What makes [d] shrug the move off, or null. */
        private fun wall(u: Int, d: Int, move: Move, prio: Int): String? {
            if (side(u) == side(d)) return null
            val target = unit(d).m.ability
            if (prio > 0) {
                if (s.terrain == Terrain.PSYCHIC && grounded(s, d)) return "psychicterrain"
                if (quick[side(d)]) return "quickguard"
                if (unit(u).m.ability !in MOLD_BREAKERS) {
                    if (target in PRIORITY_WALLS) return target
                    allyOf(s, d).let { if (s.up(it) && unit(it).m.ability in PRIORITY_WALLS) return unit(it).m.ability }
                }
            }
            if (wide[side(d)] && spreads(s, move)) return "wideguard"
            if (move.category == "Status") {
                if (unit(u).m.ability == "prankster" && "Dark" in unit(d).types) return "darktype"
                if (target == "goodasgold" || target == "magicbounce") return target
            }
            return if (move.id in POWDER && powderProof(d)) "powder" else null
        }

        private fun afflict(u: Int, d: Int, act: Act, move: Move, w: Double, prio: Int): Effected {
            fun done(blocked: String?) = Effected(side(d) == 0, d % FOUR, 0.0, 0.0, 0.0, s.hp[d] * 100, blocked)
            wall(u, d, move, prio)?.let { return done(it) }
            if (guard[d] > DOWN) return done("protect")
            val p = w * (move.accuracy ?: 100) / 100.0 * (1 - guard[d])
            val foe = unit(d)
            fun shrugs(item: String): Boolean = (item(s, d) == item).also { if (it) lose(s, d) }
            when (act) {
                Act.SLEEP -> {
                    val fog = grounded(s, d) && (s.terrain == Terrain.ELECTRIC || s.terrain == Terrain.MISTY)
                    val ally = allyOf(s, d)
                    if (foe.m.ability in NO_SLEEP || fog || s.burned[d] || s.paralysed[d] || s.up(ally) && unit(ally).m.ability == "sweetveil") return done("nosleep")
                    if (shrugs("lumberry")) return done("lumberry")
                    if (p > s.sleep[d]) { s.sleep[d] = p; s.sleepTries[d] = 0 }
                }
                Act.STATUS -> when (move.id) {
                    "thunderwave", "glare", "stunspore" -> {
                        if ("Electric" in foe.types || move.id == "thunderwave" && "Ground" in foe.types) return done("immune")
                        if (p > DOWN && !shrugs("lumberry")) s.paralysed[d] = true
                    }
                    "willowisp" -> { if ("Fire" in foe.types) return done("immune"); if (p > DOWN && !shrugs("lumberry")) s.burned[d] = true }
                    else -> TARGET_STAGES[move.id]?.let { if (p > DOWN) change(s, d, it, byFoe = true) }
                }
                Act.TAUNT -> {
                    if (foe.m.ability == "oblivious" || foe.m.ability == "aromaveil") return done(foe.m.ability)
                    if (shrugs("mentalherb")) return done("mentalherb")
                    if (p > DOWN) s.taunt[d] = if (moved[d]) 4 else 3
                }
                Act.ENCORE -> {
                    if (s.lastMove[d] < 0) return done("fails")
                    if (shrugs("mentalherb")) return done("mentalherb")
                    if (p > DOWN) { s.lock[d] = s.lastMove[d]; s.lockTurns[d] = 3 }
                }
                else -> if (p > DOWN) change(s, d, TARGET_STAGES.getValue("partingshot"), byFoe = true)
            }
            return done(null)
        }

        /** An attack. Returns the chance it was really carried out. */
        private fun strike(u: Int, c: Choice, move: Move, weight: Double, prio: Int, why: MutableList<String>, out: MutableList<Effected>): Double {
            val me = unit(u)
            if (move.id == "fakeout" && s.turnsOut[u] > 0) { why += "toolate"; return 0.0 }
            val k = me.moves.indexOfFirst { it.id == move.id }
            val spread = spreads(s, move)
            var n = 0
            val targets = IntArray(3)
            if (spread) {
                for (p in 0..1) foe(s, u, p).let { if (s.up(it)) targets[n++] = it }
                if (move.target == "allAdjacent") allyOf(s, u).let { if (s.up(it)) targets[n++] = it }
            } else aim(u, c.target, move, why).let { if (it >= 0) targets[n++] = it }
            if (n == 0) return 0.0
            if (move.id == "suckerpunch" && (moved[targets[0]] || choice[targets[0]]?.move?.category == "Status")) { why += "fails"; return 0.0 }
            val both = n > 1
            if (both) why += "spread"
            if (helped[u]) why += "helpinghand"
            if (lifted(move, s.weather)) why += "weather:${s.weather}"
            var dealt = 0.0
            var landed = 0.0
            for (i in 0 until n) {
                val d = targets[i]
                fun nothing(blocked: String?) { out += Effected(side(d) == 0, d % FOUR, 0.0, 0.0, 0.0, s.hp[d] * 100, blocked) }
                val stop = wall(u, d, move, prio)
                if (stop != null) { nothing(stop); continue }
                val h = hit(s, u, d, k, both)
                if (h.mean <= 0.0) { nothing("immune"); if (TYPE_MAGNETS[unit(d).m.ability] == move.type) raise(s, d, SPA, 1); continue }
                val open = if (move.id in PIERCE_PROTECT) 1.0 else 1 - guard[d]
                if (open < DOWN) nothing("protect")
                if (open <= 0.0) continue
                var scale = if (helped[u]) 1.5 else 1.0
                val ally = allyOf(s, d)
                if (s.veil[side(d)] > 0 && side(d) != side(u) && me.m.ability != "infiltrator") scale *= 2.0 / 3
                if (ally >= 0 && ally != u && s.up(ally) && unit(ally).m.ability == "friendguard") scale *= 0.75
                val now = h.times(scale)
                val p = weight * h.accuracy * open
                val before = s.hp[d]
                val sash = item(s, d) == "focussash"
                val holds = sash || unit(d).m.ability == "sturdy" && me.m.ability !in MOLD_BREAKERS
                val ko = now.ko(before, holds)
                // [hp] is what it has left when it still stands; the chance that it does not is kept apart.
                val stands = 1 - p * ko
                val left = max(if (holds && before >= FULL) 1.0 / unit(d).hp else 0.02, before - now.mean)
                s.alive[d] *= stands
                s.hp[d] = if (stands <= 1e-6) 0.0 else ((1 - p) * before + p * (1 - ko) * left) / stands
                if (sash && before >= FULL && now.max >= before) lose(s, d)
                if (RESIST_BERRIES[item(s, d)] == move.type) lose(s, d)
                dealt += min(before, now.mean) * unit(d).hp * p
                landed = max(landed, p)
                val foeHit = side(d) != side(u)
                if (p > DOWN && foeHit && unit(d).m.ability != "shielddust") {
                    TARGET_STAGES[move.id]?.let { change(s, d, it, byFoe = true) }
                    if (move.id == "zapcannon" && "Electric" !in unit(d).types || move.id == "nuzzle" && "Electric" !in unit(d).types) s.paralysed[d] = true
                    if (move.id == "knockoff") lose(s, d)
                }
                if (move.id == "fakeout" && !moved[d] && unit(d).m.ability != "innerfocus" && unit(d).m.ability != "shielddust") flinch[d] = max(flinch[d], p)
                if (open >= DOWN) out += Effected(side(d) == 0, d % FOUR, now.min * 100, now.max * 100, ko * h.accuracy, s.hp[d] * 100)
            }
            if (landed > 0) pay(u, move, dealt, landed)
            return weight
        }

        /** What an attack costs its user: stat drops, recoil, Life Orb, or fainting. */
        private fun pay(u: Int, move: Move, dealt: Double, p: Double) {
            val me = unit(u)
            SELF_STAGES[move.id]?.let { if (p > DOWN) change(s, u, it, byFoe = false) }
            if (move.id in SELF_KO) { s.alive[u] = 0.0; s.hp[u] = 0.0; return }
            val safe = me.m.ability == "magicguard"
            var lost = 0.0
            if (move.recoil && !safe && me.m.ability != "rockhead") lost += (RECOIL[move.id] ?: (1.0 / 3)) * dealt / me.hp
            if (move.id == "steelbeam" && !safe) lost += 0.5
            if (item(s, u) == "lifeorb" && !safe && !(me.m.ability == "sheerforce" && move.secondary)) lost += 0.1 * p
            if (move.id in DRAIN) lost -= 0.5 * dealt / me.hp
            s.hp[u] = min(1.0, s.hp[u] - lost)
            if (s.hp[u] <= 0.0) { s.hp[u] = 0.0; s.alive[u] = 0.0 }
        }
    }

    private fun lifted(move: Move, w: Weather) = when (w) {
        Weather.NONE -> false
        Weather.SUN -> move.type == "Fire" || move.id == "solarbeam" || move.id == "solarblade"
        Weather.RAIN -> move.type == "Water" || move.id == "thunder" || move.id == "hurricane" || move.id == "electroshot"
        else -> w == Weather.SNOW && move.id == "blizzard"
    } || w != Weather.NONE && move.id == "weatherball"

    /** [u] goes out and the next of its four comes in. */
    private fun bench(s: State, u: Int, turn: Int, log: MutableList<Step>?) {
        val from = side(u) * FOUR
        val next = (from until from + FOUR).firstOrNull { it != u && s.benched[it] && s.up(it) } ?: return
        val k = s.place.indexOf(u)
        if (k < 0) return
        s.place[k] = next
        s.benched[next] = false
        if (s.alive[u] >= DOWN) {
            s.benched[u] = true
            s.stages[u].fill(0); s.lock[u] = -1; s.taunt[u] = 0; s.turnsOut[u] = 0; s.lastMove[u] = -1; s.unburden[u] = false
            if (unit(u).m.ability == "regenerator") s.hp[u] = min(1.0, s.hp[u] + 1.0 / 3)
        }
        enter(s, next, unit(next).entryAbility, Act.ENTER, turn, log)
        // A Mega from the back evolves on its first turn; its ability is there before that turn's moves.
        if (unit(next).m.isMega) enter(s, next, unit(next).m.ability, Act.MEGA, turn, log)
    }

    /** End of turn: sand, Leftovers, Grassy Terrain, Sitrus, counters, and replacements for the ones that went down. */
    private fun end(s: State, turn: Int, log: MutableList<Step>?) {
        for (u in s.place) if (u >= 0) {
            s.turnsOut[u]++
            if (!s.up(u)) continue
            if (s.hp[u] <= 0.5 && item(s, u) == "sitrusberry") { s.hp[u] += 0.25; lose(s, u) }
            if (s.weather == Weather.SAND && takesSandChip(unit(u).battler)) s.hp[u] = max(0.01, s.hp[u] - 1.0 / 16)
            if (item(s, u) == "leftovers") s.hp[u] = min(1.0, s.hp[u] + 1.0 / 16)
            if (s.terrain == Terrain.GRASSY && grounded(s, u)) s.hp[u] = min(1.0, s.hp[u] + 1.0 / 16)
            if (s.taunt[u] > 0) s.taunt[u]--
            if (s.lockTurns[u] > 0 && --s.lockTurns[u] == 0) s.lock[u] = -1
        }
        for (k in 0..1) { if (s.tailwind[k] > 0) s.tailwind[k]--; if (s.veil[k] > 0) s.veil[k]-- }
        if (s.trickRoom > 0) s.trickRoom--
        if (s.weather != Weather.NONE && --s.weatherTurns <= 0) s.weather = Weather.NONE
        if (s.terrain != Terrain.NONE && --s.terrainTurns <= 0) s.terrain = Terrain.NONE
        for (k in 0..3) {
            val u = s.place[k]
            if (u < 0 || s.alive[u] >= DOWN) continue
            s.hp[u] = 0.0; s.alive[u] = 0.0
            bench(s, u, turn, log)
            if (s.place[k] == u) s.place[k] = -1
        }
    }

    private val mineCount = max(1, units.take(FOUR).count { it != null })
    private val foeCount = max(1, units.drop(FOUR).count { it != null })

    /** How far ahead my side is: standing Pokémon count, their HP the rest. -1..1. */
    fun value(s: State): Double {
        var a = 0.0; var b = 0.0
        for (u in 0..7) if (units[u] != null) { val v = s.alive[u] * (STAND + (1 - STAND) * s.hp[u]); if (u < FOUR) a += v else b += v }
        return a / mineCount - b / foeCount
    }

    private companion object {
        /** Share of a Pokémon's worth that is being there at all; the rest is its HP. */
        const val STAND = 0.45
    }
}
