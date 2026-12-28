package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.COVERT_CLOAK
import app.pokihelp.core.domain.damage.FIRST_TURN_MOVES
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.MOLD_BREAKERS
import app.pokihelp.core.domain.damage.NEEDS_FOE_ATTACK
import app.pokihelp.core.domain.damage.StatDrop
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.choiceLocked
import app.pokihelp.core.domain.damage.defenseStat
import app.pokihelp.core.domain.damage.effectivePriority
import app.pokihelp.core.domain.damage.fakeOutStop
import app.pokihelp.core.domain.damage.goodAsGoldBlocks
import app.pokihelp.core.domain.damage.ignoresRedirection
import app.pokihelp.core.domain.damage.intimidateBoosts
import app.pokihelp.core.domain.damage.isGrounded
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.core.domain.damage.priorityBlock
import app.pokihelp.core.domain.damage.redirectMiss
import app.pokihelp.core.domain.damage.resolveMove
import app.pokihelp.core.domain.damage.stageMultiplier
import app.pokihelp.core.domain.damage.statDropBoosts
import app.pokihelp.core.domain.pro.live.charges
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The job a move does in a [PairFight]; [NONE]: the model doesn't play it (Spore, Parting Shot, Swords Dance). */
private enum class Play { ATTACK, FAKE_OUT, PROTECT, REDIRECT, TAILWIND, TRICK_ROOM, REFLECT, LIGHT_SCREEN, VEIL, TAUNT, ENCORE, NONE }

/** No action. */
internal const val IDLE = -1
/** Stands for "attacks with something": the other side while a side looks for its best plain attacks. */
private const val SOME_ATTACK = -2

// The battle state is one array, so a look-ahead copies it in one go. Per Pokémon (places 0, 1 mine; 2, 3 theirs), then per side.
/** Expected HP share: the chance it still stands times the HP it then has. */
private const val HP = 0
/** The chance it still stands. */
private const val ALIVE = 4
/** Its HP share if every hit so far landed, and the chance of that ([SURE]): two 90% hits KO together 81% of the time. */
private const val LANDED = 8
private const val SURE = 12
/** The chance it isn't flinching this turn. */
private const val ACT = 16
/** Its item is used up. */
private const val GONE = 20
private const val BUSTED = 24
private const val PROTECTED = 28
private const val TAUNTED = 32
/** The move it is stuck with (Encore, a Choice item) plus one; 0 none. */
private const val STUCK = 36
/** What its physical and special hits are worth after its own and the foes' stat drops. */
private const val ATK = 40
private const val SPA = 44
private const val STAGE = 48
/** Its last action's code plus one; 0 none. */
private const val LAST = 52
private const val RECHARGE = 56
// This turn only.
private const val GUARD = 60
private const val MOVED = 64
private const val PULL = 68
private const val CHOICE = 72
private const val WIND = 76
private const val REFLECTED = 78
private const val LIT = 80
private const val ROOM = 82
private const val TURN = 83
private const val STATE = 84

// Offsets into the flattened damage rows.
private const val MOVES = MOVES_PER_SLOT
private const val PLACES = MOVES * 32
private const val MULTI = 1
private const val TOUCHED = 2
private const val SCREENED = 4

private const val EPS = 1e-9
/** An action that isn't damage happens when its user is at least this likely to get there. */
private const val LIKELY = 0.5
/** What a Pokémon still standing is worth beside its HP when a side weighs its actions: a KO beats the same damage spread out. */
private const val STANDING = 0.1
/** Below this the turn lines leave a result out. */
private const val SMALL = 0.02
private const val SITRUS = "sitrusberry"
private const val DISGUISE_CHIP = 1.0 / 8
private const val SITRUS_HEAL = 0.25
/** Contact moves of these abilities hit through Protect for a quarter of their damage. */
private val THROUGH_PROTECT = setOf("unseenfist", "piercingdrill")
private const val THROUGH_PROTECT_SHARE = 0.25
/** How often a foe reads a Protect and aims at the partner instead: nobody attacks into it every time. */
private const val PROTECT_READ = 0.5
/** What a side counts a Protect as costing, in Pokémon: a turn given away. */
private const val PROTECT_COST = 0.25
private const val FRIEND_GUARD_CUT = 0.25
/** Their power falls with the user's HP. */
private val HP_POWERED = setOf("eruption", "waterspout", "dragonenergy")

/**
 * One battle of [PairBattle]: everything that doesn't change over it, worked out once from the shared mechanics helpers, and the turn
 * rules over a flat state. Not thread-safe; one per play.
 */
internal class PairFight(private val table: PairTable, mine: List<Member>, foes: List<Member>, private val weather: Weather, private val terrain: Terrain) {
    private val m = arrayOf(mine.getOrNull(0), mine.getOrNull(1), foes.getOrNull(0), foes.getOrNull(1))

    /** One Pokémon's fixed facts; arrays run along its moves, then the four places. */
    private inner class Mon(val i: Int, val me: Member) {
        val partner = m[i xor 1]
        val moves: List<Move> = me.moves.take(MOVES)
        val foe0 = (i and 2) xor 2
        val mold = me.ability in MOLD_BREAKERS
        val grounded = isGrounded(me.defender, me.ability, me.slot.item)
        private val foesIntimidate = m[foe0]?.ability == INTIMIDATE || m[foe0 + 1]?.ability == INTIMIDATE
        private val dropped = foesIntimidate && intimidateBoosts(me.ability).values.any { it < 0 }
        /** White Herb takes Intimidate's drop back at once; a terrain Seed goes as the terrain comes up. */
        private val herbOnEntry = dropped && me.slot.item == "whiteherb"
        private val seed = TERRAIN_SEEDS[me.slot.item]?.takeIf { it == terrainKind(terrain) }
        val itemGoneAtStart = herbOnEntry || seed != null
        /** The Seed's +1 on Defense (Electric, Grassy) or Sp. Def (Psychic, Misty). */
        private val seedDef = seed != null && (seed == FieldKind.ELECTRIC || seed == FieldKind.GRASSY)
        fun guarded(stat: Stat): Double = if (seed != null && (stat == Stat.DEF) == seedDef) 1.0 / stageMultiplier(1) else 1.0
        val intimidated = foesIntimidate && !herbOnEntry
        private val hampered = me.drawback?.inDuels == true && !drawbackLifted(me, listOfNotNull(me, partner), true)

        val play = Array(moves.size) { playOf(moves[it]) }
        val attacks = BooleanArray(moves.size) { play[it] == Play.ATTACK }
        val prio = IntArray(moves.size) { effectivePriority(moves[it], me.ability, 100.0, terrain, grounded) }
        /** Priority once hurt (Gale Wings is gone). */
        val prioHurt = IntArray(moves.size) { effectivePriority(moves[it], me.ability, 50.0, terrain, grounded) }
        private val target = Array(moves.size) { t -> resolveMove(moves[t], me.attacker, (m[foe0] ?: m[foe0 + 1] ?: me).defender, field).target }
        val spread = BooleanArray(moves.size) { attacks[it] && (target[it] == "allAdjacentFoes" || target[it] == "allAdjacent") }
        val hitsPartner = BooleanArray(moves.size) { attacks[it] && target[it] == "allAdjacent" }
        val sucker = BooleanArray(moves.size) { moves[it].id in NEEDS_FOE_ATTACK }
        val firstTurn = BooleanArray(moves.size) { moves[it].id in FIRST_TURN_MOVES }
        val physical = BooleanArray(moves.size) { moves[it].category == "Physical" }
        /** Which of [ATK] and [SPA] scales it; -1 neither (Body Press, Foul Play). */
        val scale = IntArray(moves.size) { if (moves[it].id in TARGET_ATTACK) -1 else when (offenseStat(moves[it])) { Stat.ATK -> ATK; Stat.SPA -> SPA; else -> -1 } }
        val hpPowered = BooleanArray(moves.size) { moves[it].id in HP_POWERED }
        val recharges = BooleanArray(moves.size) { moves[it].id in RECHARGE_MOVES }
        val powerHerb = BooleanArray(moves.size) { moves[it].has("charge") && me.slot.item == "powerherb" && charges(moves[it], weather, null, me.ability) }
        val pierces = BooleanArray(moves.size) { me.ability in THROUGH_PROTECT && moves[it].has("contact") }
        /** Speed stages and Sp. Atk drops the move leaves on each place it hits. */
        val slows = Array(moves.size) { mv -> IntArray(4) { t -> m[t]?.let { speedDrop(moves[mv], it) } ?: 0 } }
        val weakens = Array(moves.size) { mv -> DoubleArray(4) { t -> m[t]?.let { snarl(moves[mv], it) } ?: 1.0 } }
        val sideEffect = BooleanArray(moves.size) { mv -> slows[mv].any { it != 0 } || weakens[mv].any { it != 1.0 } }

        private fun row(t: Int, spread: Boolean, screens: Boolean) = m[t]?.takeIf { t != i }?.let { table.row(me, it, weather, terrain, spread, screens, intimidated, hampered) }
        private val anySpread = spread.any { it }
        private val one = Array(4) { t -> if (t shr 1 != i shr 1) row(t, false, false) else null }
        private val many = Array(4) { t -> if (anySpread) row(t, true, false) else null }
        // Screens only ever stand on a side that has them.
        private val oneScreened = Array(4) { t -> if (t shr 1 != i shr 1 && screenSide(t)) row(t, false, true) else null }
        private val manyScreened = Array(4) { t -> if (anySpread && t shr 1 != i shr 1 && screenSide(t)) row(t, true, true) else null }
        fun rowInto(t: Int, multi: Boolean, screened: Boolean): PairRow? = when {
            multi -> if (screened) manyScreened[t] ?: many[t] else many[t]
            else -> if (screened) oneScreened[t] ?: one[t] else one[t]
        }

        /** [PairRow.drop] and [PairRow.oneHit]: the same into any foe the move touches. */
        val drop = DoubleArray(moves.size) { mv -> (foe0..foe0 + 1).firstNotNullOfOrNull { t -> one[t]?.takeIf { it.first[mv] > 0 }?.drop?.get(mv) } ?: 1.0 }
        val oneHit = BooleanArray(moves.size) { mv -> (foe0..foe0 + 1).firstNotNullOfOrNull { t -> one[t]?.takeIf { it.first[mv] > 0 }?.oneHit?.get(mv) } ?: true }

        /** The target's partner stops the move while it stands (Armor Tail beside it). */
        val partnerStops = Array(moves.size) { mv ->
            BooleanArray(4) { t ->
                t shr 1 != i shr 1 && m[t] != null && priorityBlock(moves[mv], prio[mv], me.ability, null, m[t xor 1]?.ability, emptyList(), false, Terrain.NONE) != null
            }
        }
        /** Taunt or Encore does nothing to the target, whoever stands beside it. */
        val statusStops = Array(moves.size) { mv ->
            BooleanArray(4) { t ->
                val foe = m[t]
                (play[mv] == Play.TAUNT || play[mv] == Play.ENCORE) && foe != null && (
                    goodAsGoldBlocks(moves[mv], foe.ability, me.ability) || tauntShield(foe, m[t xor 1], encore = play[mv] == Play.ENCORE) ||
                        priorityBlock(moves[mv], prio[mv], me.ability, foe.ability, null, foe.types, isGrounded(foe.defender, foe.ability, foe.slot.item), terrain) != null
                    )
            }
        }
        /** Fake Out from this Pokémon makes the target flinch, its partner aside. */
        val flinches = BooleanArray(4) { t ->
            m[t]?.let { fakeOutStop(me.ability, it.types, it.ability, it.slot.item, targetGrounded = isGrounded(it.defender, it.ability, it.slot.item), terrain = terrain) == null } == true
        }
        /** The foe in place r pulls this Pokémon's single-target moves with its Follow Me or Rage Powder. */
        val pulledBy = BooleanArray(4) { r ->
            r shr 1 != i shr 1 && m[r]?.moves?.firstOrNull { it.id in REDIRECT_MOVES }?.let { redirectMiss(it, me.types, me.ability, me.slot.item) == null } == true
        }
        private val free = BooleanArray(moves.size) { ignoresRedirection(moves[it], me.ability) }
        /** The place whose Lightning Rod or Storm Drain draws the move, or -1. */
        val drawnTo = IntArray(moves.size) { mv ->
            val type = AbilityEffects.typeAfterAbility(me.ability, resolveMove(moves[mv], me.attacker, me.defender, field))
            if (free[mv] || mold || moves[mv].category == "Status") -1
            else (0..3).firstOrNull { h -> h != i && (m[h]?.ability == "lightningrod" && type == "Electric" || m[h]?.ability == "stormdrain" && type == "Water") } ?: -1
        }
        fun pulls(r: Int, mv: Int) = pulledBy[r] && !free[mv]

        /** Moves by id, so ties always break the same way. */
        val order: IntArray = moves.indices.sortedBy { moves[it].id }.toIntArray()
        val locks = choiceLocked(me.slot.item) || me.ability == "gorillatactics"
        val hasStatus = moves.any { it.category == "Status" }
        val attacker = attacks.any { it }
        /** Its White Herb goes on this move's own stat drop, which starts Unburden. */
        val spendsHerb = BooleanArray(moves.size) { mv ->
            me.slot.item == "whiteherb" && me.ability == "unburden" && unburdenOf(me, me, DuelHit(moves[mv].id, 1, 1.0, 0), null) == Unburden.FROM_TURN_2
        }
        val maxHp = me.stats.hp.toDouble()
        val sash = me.slot.item == "focussash"
        val sturdy = me.ability == "sturdy"
        val disguise = me.ability == "disguise"
        val sitrus = me.slot.item == SITRUS && m[foe0]?.ability != "unnerve" && m[foe0 + 1]?.ability != "unnerve"
        val friendGuard = me.ability == "friendguard"

        private val speeds = IntArray(13 * 4) { -1 }
        /** Speed at [stage], under Tailwind ([wind]), with its item used up ([gone]: Unburden). */
        fun speed(stage: Int, wind: Boolean, gone: Boolean): Int {
            val at = (stage + 6) * 4 + (if (wind) 2 else 0) + (if (gone) 1 else 0)
            if (speeds[at] < 0) speeds[at] = effectiveSpeed(duelSpeed(me, hampered, weather, gone && me.ability == "unburden"), SpeedMods(stage, wind))
            return speeds[at]
        }

        private fun playOf(move: Move): Play = when {
            move.id == FAKE_OUT -> Play.FAKE_OUT
            move.category != "Status" -> when {
                move !in me.damaging || charges(move, weather, me.slot.item, me.ability) -> Play.NONE
                else -> Play.ATTACK
            }
            me.slot.item == "assaultvest" -> Play.NONE
            move.id in PROTECT_MOVES -> Play.PROTECT
            move.id in REDIRECT_MOVES -> Play.REDIRECT
            move.id == "tailwind" -> Play.TAILWIND
            move.id == "trickroom" -> Play.TRICK_ROOM
            move.id == "reflect" -> Play.REFLECT
            move.id == "lightscreen" -> Play.LIGHT_SCREEN
            move.id == "auroraveil" -> if (weather == Weather.SNOW) Play.VEIL else Play.NONE
            move.id == "taunt" -> Play.TAUNT
            move.id == "encore" -> Play.ENCORE
            else -> Play.NONE
        }

        /** Added effects never reach a Covert Cloak or Shield Dust, nor come from Sheer Force. */
        private fun added(foe: Member) = me.ability != "sheerforce" && foe.slot.item != COVERT_CLOAK && (foe.ability != "shielddust" || mold)

        private fun speedDrop(move: Move, foe: Member): Int {
            if (move.category == "Status" || move.id !in SPEED_DROP_MOVES || !added(foe)) return 0
            // The abilities that stop any drop are the ones Snarl's rule leaves empty.
            if (statDropBoosts(StatDrop.SNARL, foe.ability).isEmpty()) return 0
            return when (foe.ability) { "contrary" -> 1; "simple" -> -2; else -> -1 }
        }

        private fun snarl(move: Move, foe: Member): Double =
            if (move.id != "snarl" || !added(foe)) 1.0 else stageMultiplier(statDropBoosts(StatDrop.SNARL, foe.ability)[Stat.SPA] ?: 0)
    }

    private val field = Field(true, weather, terrain)
    private val units = arrayOfNulls<Mon>(4).also { for (i in 0..3) it[i] = m[i]?.let { me -> Mon(i, me) } }
    /** A Seed's raised defence, per target place and defending stat. */
    private val seedCut = Array(4) { t -> doubleArrayOf(units[t]?.guarded(Stat.DEF) ?: 1.0, units[t]?.guarded(Stat.SPD) ?: 1.0) }

    // The rows flattened, so a turn reads one number per hit: user, move, target, then the four things that change it in a battle.
    private val shares = DoubleArray(4 * PLACES)
    private val accuracies = DoubleArray(4 * PLACES) { 1.0 }
    private val berries = DoubleArray(4 * PLACES) { 1.0 }
    private fun place(i: Int, mv: Int, t: Int) = (i * MOVES + mv) * 32 + t * 8

    init {
        for (u in units) if (u != null) for (t in 0..3) if (t != u.i && m[t] != null) for (flags in 0..3) {
            val multi = flags and 1 != 0
            val row = u.rowInto(t, multi, flags and 2 != 0) ?: continue
            for (mv in u.moves.indices) {
                val at = place(u.i, mv, t)
                // Telepathy takes nothing from its partner.
                if (t == u.i xor 1 && AbilityEffects.partnerImmuneTo(m[t]!!.ability, u.moves[mv].type)) continue
                val cut = seedCut[t][if (defenseStat(u.moves[mv]) == Stat.DEF) 0 else 1]
                val to = at + (if (multi) MULTI else 0) + if (flags and 2 != 0) SCREENED else 0
                shares[to] = row.first[mv] * cut
                shares[to + TOUCHED] = row.after[mv] * cut
                accuracies[at] = row.accuracy[mv]
                berries[at] = row.berry[mv]
            }
        }
    }

    private fun screenSide(t: Int): Boolean = listOf(t, t xor 1).any { s -> m[s]?.moves?.any { it.id in SCREEN_MOVES } == true }

    // --- State ---------------------------------------------------------------------------------------------------------------------

    fun start(): DoubleArray = DoubleArray(STATE).also { s ->
        for (i in 0..3) units[i]?.let {
            s[HP + i] = 1.0; s[ALIVE + i] = 1.0; s[LANDED + i] = 1.0; s[SURE + i] = 1.0
            if (it.itemGoneAtStart) s[GONE + i] = 1.0
        }
        for (i in 0..3) { s[ATK + i] = 1.0; s[SPA + i] = 1.0 }
        s[TURN] = 1.0
    }

    fun faint(s: DoubleArray, i: Int) { s[HP + i] = 0.0; s[ALIVE + i] = 0.0 }
    fun taunt(s: DoubleArray, i: Int) { s[TAUNTED + i] = 1.0 }
    fun hpOf(s: DoubleArray, i: Int): Double = s[HP + i]
    fun hp(s: DoubleArray, side: Int): Double = s[HP + side * 2] + s[HP + side * 2 + 1]
    fun trickRoom(s: DoubleArray): Boolean = s[ROOM] > 0

    /** The battle's value to my side: HP left, and who moves first from here on. */
    fun value(s: DoubleArray): Double = (0.5 + 0.25 * (hp(s, 0) - hp(s, 1)) + SPEED_CONTROL_VALUE * control(s)).coerceIn(0.0, 1.0)

    /** 1 when both of mine move before both of theirs next turn, -1 when both move after, by the Pokémon still standing. */
    private fun control(s: DoubleArray): Double {
        var sum = 0.0
        var all = 0.0
        for (i in 0..1) for (j in 2..3) {
            val w = s[ALIVE + i] * s[ALIVE + j]
            if (w <= EPS) continue
            val d = speed(s, i) - speed(s, j)
            all += w
            if (d != 0) sum += if ((d > 0) != (s[ROOM] > 0)) w else -w
        }
        return if (all <= EPS) 0.0 else sum / all
    }

    private fun speed(s: DoubleArray, i: Int): Int = units[i]!!.speed(s[STAGE + i].toInt(), s[WIND + (i shr 1)] > 0, s[GONE + i] > 0)

    /** What [side] weighs its actions by: the value, plus a little for each Pokémon standing. */
    private fun score(s: DoubleArray, side: Int): Double {
        val v = hp(s, 0) - hp(s, 1) + 4 * SPEED_CONTROL_VALUE * control(s) + STANDING * (s[ALIVE] + s[ALIVE + 1] - s[ALIVE + 2] - s[ALIVE + 3])
        return if (side == 0) v else -v
    }

    // --- Actions: a move index and a target place in one number -----------------------------------------------------------------------

    private fun codeOf(mv: Int, target: Int) = mv * 8 + target + 1
    private fun moveOf(code: Int) = code shr 3
    private fun targetOf(code: Int) = (code and 7) - 1

    fun code(i: Int, act: PairAct): Int {
        val u = units[i]!!
        val mv = u.moves.indexOfFirst { it.id == act.moveId }
        require(mv >= 0) { "${u.me.name} has no ${act.moveId}" }
        return codeOf(mv, if (act.target == null || u.spread[mv]) -1 else u.foe0 + act.target)
    }

    // --- One turn --------------------------------------------------------------------------------------------------------------------

    private val group = IntArray(4)
    private val groupActs = IntArray(4)
    private val groupWeight = DoubleArray(4)
    private val dry = DoubleArray(STATE)

    /** Plays one turn of [acts] (a code per place) on [s]; [log] gets the turn's line. */
    fun turn(s: DoubleArray, acts: IntArray, log: MutableList<String>? = null) {
        for (i in 0..3) {
            s[ACT + i] = 1.0; s[GUARD + i] = 0.0; s[PULL + i] = 0.0
            val rests = s[RECHARGE + i] > 0
            s[RECHARGE + i] = 0.0
            s[CHOICE + i] = (if (rests) IDLE else acts[i]).toDouble()
            s[MOVED + i] = if (s[CHOICE + i] == IDLE.toDouble()) 1.0 else 0.0
        }
        val words = if (log != null) ArrayList<String>() else null
        while (true) {
            // Speed is read again before every action: a Tailwind counts on the turn it goes up.
            var best = Long.MIN_VALUE
            var n = 0
            for (i in 0..3) {
                val code = s[CHOICE + i].toInt()
                if (code < 0 || s[MOVED + i] > 0 || s[ALIVE + i] <= EPS) continue
                val key = orderKey(s, i, moveOf(code))
                if (key > best) { best = key; n = 0 }
                if (key == best) group[n++] = i
            }
            if (n == 0) break
            if (n == 1 || group[0] shr 1 == group[n - 1] shr 1) {
                val i = group[0]
                act(s, i, s[CHOICE + i].toInt(), s[ALIVE + i] * s[ACT + i], 0, words)
                act(s, i, s[CHOICE + i].toInt(), s[ALIVE + i] * s[ACT + i], 1, words)
                s[MOVED + i] = 1.0
            } else tie(s, n, words)
        }
        for (i in 0..3) s[PROTECTED + i] = if (s[GUARD + i] > 0) 1.0 else 0.0
        if (log != null) log += "Turn ${s[TURN].toInt()}: ${words!!.joinToString("; ").ifEmpty { "nothing happens" }}. Left: ${left(s, 0)} against ${left(s, 1)}."
        s[TURN] += 1.0
    }

    private fun orderKey(s: DoubleArray, i: Int, mv: Int): Long {
        val u = units[i]!!
        val prio = if (s[HP + i] >= s[ALIVE + i] - EPS) u.prio[mv] else u.prioHurt[mv]
        val sp = speed(s, i)
        return prio * 100_000L + if (s[ROOM] > 0) -sp else sp
    }

    /**
     * Foes at the same Speed: half the time each goes first. Each one's action counts in full when it survives the other's, and half as
     * much for the share of it the other's would have stopped.
     */
    private fun tie(s: DoubleArray, n: Int, words: MutableList<String>?) {
        for (k in 0 until n) {
            val i = group[k]
            groupActs[k] = s[CHOICE + i].toInt()
            // A Taunt from before this group already stopped a status move.
            groupWeight[k] = if (stoppedByTaunt(s, i, moveOf(groupActs[k]))) 0.0 else s[ALIVE + i] * s[ACT + i]
        }
        System.arraycopy(s, 0, dry, 0, STATE)
        for (part in 0..1) for (k in 0 until n) act(dry, group[k], groupActs[k], groupWeight[k], part, null)
        for (k in 0 until n) if (groupWeight[k] > EPS) {
            val kept = (dry[ALIVE + group[k]] * dry[ACT + group[k]] / groupWeight[k]).coerceIn(0.0, 1.0)
            groupWeight[k] *= 0.5 + 0.5 * kept
        }
        // Hits on foes first, then on partners, so neither side's order matters.
        for (part in 0..1) for (k in 0 until n) act(s, group[k], groupActs[k], groupWeight[k], part, words, tied = true)
        for (k in 0 until n) s[MOVED + group[k]] = 1.0
    }

    private fun stoppedByTaunt(s: DoubleArray, i: Int, mv: Int) = s[TAUNTED + i] > 0 && units[i]!!.moves[mv].category == "Status"

    /** [i]'s action [code] with chance [w] of getting there; [part] 0: everything but the hit on its own partner, 1: that hit. */
    private fun act(s: DoubleArray, i: Int, code: Int, w: Double, part: Int, words: MutableList<String>?, tied: Boolean = false) {
        val u = units[i]!!
        val mv = moveOf(code)
        if (part == 1) {
            // Earthquake on its own partner.
            if (u.hitsPartner[mv] && w > EPS && !(u.firstTurn[mv] && s[TURN] != 1.0) && s[ALIVE + (i xor 1)] > EPS) hit(s, i, mv, i xor 1, w, s[ALIVE + u.foe0] > LIKELY || s[ALIVE + u.foe0 + 1] > LIKELY, words)
            return
        }
        val name = if (words == null) "" else "${who(i)} uses ${u.moves[mv].name}"
        if (w <= EPS) { if (words != null) words += if (s[ALIVE + i] <= EPS) "${who(i)} faints before it moves" else "${who(i)} flinches"; return }
        if (!tied && stoppedByTaunt(s, i, mv)) { words?.add("${who(i)} can't use ${u.moves[mv].name} (Taunt)"); return }
        s[LAST + i] = code + 1.0
        if (u.locks && s[STUCK + i] == 0.0) s[STUCK + i] = mv + 1.0
        val side = i shr 1
        val t = targetOf(code)
        when (u.play[mv]) {
            Play.PROTECT -> if (s[PROTECTED + i] > 0) words?.add("$name, which fails twice in a row") else { s[GUARD + i] = w / s[ALIVE + i]; words?.add(name) }
            Play.REDIRECT -> { s[PULL + i] = w; words?.add(name) }
            Play.TAILWIND -> { if (w >= LIKELY) s[WIND + side] = 1.0; words?.add(name) }
            Play.TRICK_ROOM -> { if (w >= LIKELY) s[ROOM] = 1.0 - s[ROOM]; words?.add(if (s[ROOM] > 0) name else "$name, which ends it") }
            Play.REFLECT -> { if (w >= LIKELY) s[REFLECTED + side] = 1.0; words?.add(name) }
            Play.LIGHT_SCREEN -> { if (w >= LIKELY) s[LIT + side] = 1.0; words?.add(name) }
            Play.VEIL -> { if (w >= LIKELY) { s[REFLECTED + side] = 1.0; s[LIT + side] = 1.0 }; words?.add(name) }
            Play.TAUNT, Play.ENCORE -> disrupt(s, u, mv, aim(s, i, mv, t), w, name, words)
            Play.FAKE_OUT -> {
                if (s[TURN] != 1.0 || t < 0) { words?.add("$name, which fails"); return }
                val at = aim(s, i, mv, t)
                words?.add(name)
                val stop = max(s[GUARD + at], if (u.partnerStops[mv][at]) s[ALIVE + (at xor 1)] else 0.0)
                hit(s, i, mv, at, w, false, words)
                if (u.flinches[at] && s[MOVED + at] == 0.0) s[ACT + at] *= 1.0 - w * (1.0 - stop)
                val read = readTo(s, i, at)
                if (read >= 0) {
                    val held = if (u.partnerStops[mv][read]) s[ALIVE + at] else 0.0
                    hit(s, i, mv, read, w * PROTECT_READ, false, words)
                    if (u.flinches[read] && s[MOVED + read] == 0.0) s[ACT + read] *= 1.0 - w * PROTECT_READ * (1.0 - held)
                }
            }
            Play.ATTACK -> {
                if (u.firstTurn[mv] && s[TURN] != 1.0) { words?.add("$name, which fails"); return }
                words?.add(name)
                if (u.powerHerb[mv]) s[GONE + i] = 1.0
                if (u.recharges[mv]) s[RECHARGE + i] = 1.0
                if (u.spread[mv]) {
                    val a = s[ALIVE + u.foe0] > EPS
                    val b = s[ALIVE + u.foe0 + 1] > EPS
                    val multi = a && b || u.hitsPartner[mv] && s[ALIVE + (i xor 1)] > EPS
                    if (a) hit(s, i, mv, u.foe0, w, multi, words)
                    if (b) hit(s, i, mv, u.foe0 + 1, w, multi, words)
                } else if (t >= 0) {
                    val at = aim(s, i, mv, t)
                    val standing = s[ALIVE + at]
                    if (standing > EPS) hit(s, i, mv, at, w, false, words)
                    val read = readTo(s, i, at)
                    if (read >= 0) hit(s, i, mv, read, w * PROTECT_READ, false, words)
                    // A target that already fainted: the move goes to its partner.
                    val rest = 1.0 - standing
                    if (at shr 1 != side && rest > EPS && s[ALIVE + (at xor 1)] > EPS) hit(s, i, mv, at xor 1, w * rest, false, words)
                }
                if (u.scale[mv] >= 0 && u.drop[mv] != 1.0) s[u.scale[mv] + i] *= 1.0 - w + w * u.drop[mv]
                if (u.spendsHerb[mv] && w >= LIKELY) s[GONE + i] = 1.0
            }
            Play.NONE -> words?.add("$name (not modelled)")
        }
    }

    /** Where a single-target move aimed at [t] lands: a Follow Me or Rage Powder that pulls it, then Lightning Rod or Storm Drain. */
    private fun aim(s: DoubleArray, i: Int, mv: Int, t: Int): Int {
        if (t < 0) return t
        val u = units[i]!!
        for (r in u.foe0..u.foe0 + 1) if (s[PULL + r] >= LIKELY && s[ALIVE + r] >= LIKELY && u.pulls(r, mv)) return r
        val rod = u.drawnTo[mv]
        return if (rod >= 0 && s[ALIVE + rod] >= LIKELY) rod else t
    }

    /** The partner of a Protecting target [at], which [i]'s side sometimes aims at instead ([PROTECT_READ]); -1 when there is none. */
    private fun readTo(s: DoubleArray, i: Int, at: Int): Int {
        val other = at xor 1
        return if (at shr 1 != i shr 1 && s[GUARD + at] >= LIKELY && s[GUARD + other] < LIKELY && s[ALIVE + other] > EPS) other else -1
    }

    private fun disrupt(s: DoubleArray, u: Mon, mv: Int, t: Int, w: Double, name: String, words: MutableList<String>?) {
        val encore = u.play[mv] == Play.ENCORE
        val works = t >= 0 && s[ALIVE + t] >= LIKELY && w >= LIKELY && s[GUARD + t] < LIKELY && !u.statusStops[mv][t] &&
            !(u.partnerStops[mv][t] && s[ALIVE + (t xor 1)] >= LIKELY) && (!encore || s[LAST + t] > 0 && s[STUCK + t] == 0.0)
        val on = if (words != null && t >= 0) " on ${who(t)}" else ""
        if (!works) { words?.add("$name$on, which fails"); return }
        if (m[t]!!.slot.item == MENTAL_HERB && s[GONE + t] == 0.0) {
            s[GONE + t] = 1.0
            words?.add("$name$on, cured by its Mental Herb")
            return
        }
        words?.add("$name$on")
        if (!encore) { s[TAUNTED + t] = 1.0; return }
        val last = s[LAST + t].toInt() - 1
        s[STUCK + t] = moveOf(last) + 1.0
        if (s[MOVED + t] == 0.0) s[CHOICE + t] = last.toDouble()
    }

    /** What [i]'s [mv] would take off [t] now as a share of full HP, if it lands; Protect and misses not counted. */
    private fun damage(s: DoubleArray, i: Int, mv: Int, t: Int, multi: Boolean): Double {
        val u = units[i]!!
        var at = place(i, mv, t) + if (multi) MULTI else 0
        if (s[HP + t] < s[ALIVE + t] - EPS) at += TOUCHED
        if ((if (u.physical[mv]) s[REFLECTED + (t shr 1)] else s[LIT + (t shr 1)]) > 0) at += SCREENED
        var d = shares[at]
        if (d == 0.0) return 0.0
        if (u.scale[mv] >= 0) d *= s[u.scale[mv] + i]
        if (berries[place(i, mv, t)] != 1.0 && s[GONE + t] > 0) d *= berries[place(i, mv, t)]
        if (u.hpPowered[mv]) d *= s[HP + i] / s[ALIVE + i]
        if (units[t xor 1]?.friendGuard == true && !u.mold && t xor 1 != i) d *= 1.0 - FRIEND_GUARD_CUT * s[ALIVE + (t xor 1)]
        return d
    }

    private fun accuracy(i: Int, mv: Int, t: Int): Double = accuracies[place(i, mv, t)]

    private fun hit(s: DoubleArray, i: Int, mv: Int, t: Int, w: Double, multi: Boolean, words: MutableList<String>?) {
        val u = units[i]!!
        val foe = units[t] ?: return
        val alive = s[ALIVE + t]
        if (alive <= EPS) return
        // Sucker Punch needs a target that is about to attack.
        if (u.sucker[mv]) {
            val c = s[CHOICE + t].toInt()
            val attacks = c == SOME_ATTACK || c >= 0 && s[MOVED + t] == 0.0 && foe.moves[moveOf(c)].category != "Status"
            if (!attacks) { words?.add("it fails on ${who(t)}"); return }
        }
        var d = damage(s, i, mv, t, multi)
        var p = w * accuracy(i, mv, t)
        if (s[GUARD + t] > 0) if (u.pierces[mv]) d *= THROUGH_PROTECT_SHARE else p *= 1.0 - s[GUARD + t]
        if (u.partnerStops[mv][t]) p *= 1.0 - s[ALIVE + (t xor 1)]
        if (d <= 0.0 || p <= EPS) {
            words?.add(if (s[GUARD + t] > 0 && d > 0.0) "${who(t)} is behind Protect" else "nothing to ${who(t)}")
            return
        }
        val before = s[HP + t]
        val cond = before / alive
        if (foe.disguise && s[BUSTED + t] == 0.0 && !u.mold) { d = DISGUISE_CHIP; s[BUSTED + t] = 1.0 }
        if (d >= cond && cond >= 1.0 - EPS && u.oneHit[mv]) {
            val sash = foe.sash && s[GONE + t] == 0.0
            if (sash || foe.sturdy && !u.mold) { d = cond - 1.0 / foe.maxHp; if (sash) s[GONE + t] = 1.0 }
        }
        val ko = if (d >= cond - EPS) p else if (d >= s[LANDED + t] - EPS) p * s[SURE + t] else 0.0
        val stands = alive * (1.0 - ko)
        if (stands <= 1e-6) { s[HP + t] = 0.0; s[ALIVE + t] = 0.0 } else {
            s[ALIVE + t] = stands
            s[HP + t] = min(stands, max(0.0, before - alive * p * min(d, cond)))
            if (ko > 0) { s[LANDED + t] = s[HP + t] / stands; s[SURE + t] = 1.0 } else { s[LANDED + t] -= d; s[SURE + t] *= p }
            if (berries[place(i, mv, t)] != 1.0 && p >= LIKELY) s[GONE + t] = 1.0
            if (foe.sitrus && s[GONE + t] == 0.0 && s[HP + t] <= stands / 2) {
                s[GONE + t] = 1.0
                s[HP + t] += SITRUS_HEAL * stands
                s[LANDED + t] += SITRUS_HEAL
            }
            if (u.sideEffect[mv] && p >= LIKELY) {
                s[STAGE + t] = (s[STAGE + t] + u.slows[mv][t]).coerceIn(-6.0, 6.0)
                s[SPA + t] *= u.weakens[mv][t]
            }
        }
        if (words != null) loss(before - s[HP + t], alive - s[ALIVE + t], s[ALIVE + t])?.let { words += "${who(t)} $it" }
    }

    // --- Choosing --------------------------------------------------------------------------------------------------------------------

    private val options = Array(4) { IntArray(16) }
    private val counts = IntArray(4)
    private val trial = DoubleArray(STATE)
    private val tryActs = IntArray(4)
    private val followActs = IntArray(4)
    private var bestScore = 0.0
    /** The battle goes on after the last turn, so a Protect there would only hide damage: it isn't offered. */
    private var lastTurn = false

    /** Three turns with both sides choosing; [log] gets a line per turn. */
    fun playOut(s: DoubleArray, log: MutableList<String>?) {
        val plain = IntArray(4)
        val first = IntArray(4)
        val acts = IntArray(4)
        repeat(PAIR_TURNS) { n ->
            if (s[ALIVE] + s[ALIVE + 1] <= EPS || s[ALIVE + 2] + s[ALIVE + 3] <= EPS) return
            val after = PAIR_TURNS - 1 - n
            lastTurn = after == 0
            for (side in 0..1) plainAttacks(s, side, plain)
            // A Follow Me used last turn is expected again.
            for (i in 0..3) if (s[LAST + i] > 0 && s[TAUNTED + i] == 0.0 && s[ALIVE + i] > EPS && s[ALIVE + (i xor 1)] > EPS) {
                val last = s[LAST + i].toInt() - 1
                if (units[i]!!.play[moveOf(last)] == Play.REDIRECT) plain[i] = last
            }
            var disrupts = false
            for (side in 0..1) disrupts = choose(s, side, plain, after, first) || disrupts
            first.copyInto(acts)
            // Taunt and Encore are read against what the other side means to do: plain attacks alone never show their worth.
            if (disrupts) for (side in 0..1) if (hasDisrupt(side)) {
                choose(s, side, first, after, tryResult)
                if ((0..1).any { k -> isDisrupt(side * 2 + k, tryResult[side * 2 + k]) }) for (k in 0..1) acts[side * 2 + k] = tryResult[side * 2 + k]
            }
            turn(s, acts, log)
        }
    }

    private val tryResult = IntArray(4)

    private fun isDisrupt(i: Int, code: Int) = code >= 0 && units[i]!!.play[moveOf(code)].let { it == Play.TAUNT || it == Play.ENCORE }
    private fun isProtect(i: Int, code: Int) = code >= 0 && units[i]!!.play[moveOf(code)] == Play.PROTECT
    private fun hasDisrupt(side: Int) = (0..1).any { k -> val i = side * 2 + k; (0 until counts[i]).any { isDisrupt(i, options[i][it]) } }

    /** [side]'s best joint attacks this turn if the foes only stood there, into [out]. */
    private fun plainAttacks(s: DoubleArray, side: Int, out: IntArray) {
        val a = side * 2
        list(s, a, true)
        list(s, a + 1, true)
        for (t in 0..1) { val f = (a xor 2) + t; tryActs[f] = if (units[f]?.attacker == true) SOME_ATTACK else IDLE }
        joint(s, side, 0, out)
    }

    /** [side]'s best joint action against [foeActs], into [out]; true when it could Taunt or Encore. */
    private fun choose(s: DoubleArray, side: Int, foeActs: IntArray, after: Int, out: IntArray): Boolean {
        val a = side * 2
        list(s, a, false)
        list(s, a + 1, false)
        for (t in 0..1) tryActs[(a xor 2) + t] = foeActs[(a xor 2) + t]
        joint(s, side, after, out)
        return hasDisrupt(side)
    }

    private fun joint(s: DoubleArray, side: Int, after: Int, out: IntArray) {
        val a = side * 2
        bestScore = Double.NEGATIVE_INFINITY
        for (x in 0 until counts[a]) for (y in 0 until counts[a + 1]) {
            tryActs[a] = options[a][x]
            tryActs[a + 1] = options[a + 1][y]
            val protects = (if (isProtect(a, tryActs[a])) 1 else 0) + if (isProtect(a + 1, tryActs[a + 1])) 1 else 0
            // Both protecting is a turn handed over.
            if (protects == 2) continue
            System.arraycopy(s, 0, trial, 0, STATE)
            turn(trial, tryActs)
            repeat(after) {
                for (i in 0..3) followActs[i] = follow(trial, i)
                turn(trial, followActs)
            }
            val v = score(trial, side) - PROTECT_COST * protects
            // Options run by move id, then target, so an equal later one never replaces an earlier one.
            if (v > bestScore + EPS) { bestScore = v; out[a] = tryActs[a]; out[a + 1] = tryActs[a + 1] }
        }
    }

    /** Fills [options] for place [i]: every action worth trying ([plain]: attacks only), or [IDLE]. */
    private fun list(s: DoubleArray, i: Int, plain: Boolean) {
        counts[i] = 0
        val u = units[i]
        if (u != null && s[ALIVE + i] > EPS && s[RECHARGE + i] == 0.0) for (mv in u.order) {
            if (!allowed(s, i, u, mv)) continue
            when (u.play[mv]) {
                Play.ATTACK -> if (u.spread[mv]) add(i, codeOf(mv, -1)) else for (t in u.foe0..u.foe0 + 1) if (s[ALIVE + t] > EPS && !beaten(s, i, u, mv, t)) add(i, codeOf(mv, t))
                Play.NONE -> Unit
                else -> if (!plain) when (u.play[mv]) {
                    Play.FAKE_OUT -> for (t in u.foe0..u.foe0 + 1) if (s[ALIVE + t] > EPS && damage(s, i, mv, t, false) > 0) add(i, codeOf(mv, t))
                    Play.TAUNT, Play.ENCORE -> for (t in u.foe0..u.foe0 + 1) {
                        val ready = if (u.play[mv] == Play.TAUNT) s[TAUNTED + t] == 0.0 && units[t]?.hasStatus == true else s[LAST + t] > 0 && s[STUCK + t] == 0.0
                        if (s[ALIVE + t] > EPS && ready && !u.statusStops[mv][t]) add(i, codeOf(mv, t))
                    }
                    Play.TAILWIND -> if (s[WIND + (i shr 1)] == 0.0) add(i, codeOf(mv, -1))
                    Play.REFLECT -> if (s[REFLECTED + (i shr 1)] == 0.0) add(i, codeOf(mv, -1))
                    Play.LIGHT_SCREEN, Play.VEIL -> if (s[LIT + (i shr 1)] == 0.0) add(i, codeOf(mv, -1))
                    Play.REDIRECT -> if (s[ALIVE + (i xor 1)] > EPS) add(i, codeOf(mv, -1))
                    Play.PROTECT -> if (s[PROTECTED + i] == 0.0 && !lastTurn) add(i, codeOf(mv, -1))
                    else -> add(i, codeOf(mv, -1))
                }
            }
        }
        // Nothing to do, or only a Protect: standing there is a choice too.
        if (counts[i] == 0 || counts[i] == 1 && isProtect(i, options[i][0])) add(i, IDLE)
    }

    private fun add(i: Int, code: Int) { options[i][counts[i]++] = code }

    /** [mv] can be picked at all: not Taunted, not stuck with another move, a first-turn move only on turn 1. */
    private fun allowed(s: DoubleArray, i: Int, u: Mon, mv: Int): Boolean {
        if (s[STUCK + i] > 0 && s[STUCK + i].toInt() - 1 != mv) return false
        if (stoppedByTaunt(s, i, mv)) return false
        if (u.firstTurn[mv] && s[TURN] != 1.0) return false
        if (u.powerHerb[mv] && s[GONE + i] > 0) return false
        return !(u.play[mv] == Play.PROTECT && u.locks)
    }

    /** Another single-target attack does everything [mv] does to [t] at least as well, so trying both is a waste. */
    private fun beaten(s: DoubleArray, i: Int, u: Mon, mv: Int, t: Int): Boolean {
        val d = damage(s, i, mv, t, false)
        if (d <= 0) return true
        if (u.sideEffect[mv]) return false
        for (o in u.moves.indices) {
            if (o == mv || u.play[o] != Play.ATTACK || u.spread[o] || u.sucker[o] || u.recharges[o] || !allowed(s, i, u, o)) continue
            val e = damage(s, i, o, t, false)
            if (e < d || accuracy(i, o, t) < accuracy(i, mv, t) || u.prio[o] < u.prio[mv] || u.drop[o] < u.drop[mv]) continue
            if (e > d || accuracy(i, o, t) > accuracy(i, mv, t) || u.prio[o] > u.prio[mv] || u.drop[o] > u.drop[mv] || u.moves[o].id < u.moves[mv].id) return true
        }
        return false
    }

    /** A quick plain attack for the look-ahead: the most expected damage, a KO worth half a Pokémon more. */
    private fun follow(s: DoubleArray, i: Int): Int {
        val u = units[i] ?: return IDLE
        if (s[ALIVE + i] <= EPS) return IDLE
        var best = 0.0
        var code = IDLE
        for (mv in u.order) {
            if (u.play[mv] != Play.ATTACK || !allowed(s, i, u, mv)) continue
            if (u.spread[mv]) {
                val multi = s[ALIVE + u.foe0] > EPS && s[ALIVE + u.foe0 + 1] > EPS || u.hitsPartner[mv] && s[ALIVE + (i xor 1)] > EPS
                var g = gain(s, i, mv, u.foe0, multi) + gain(s, i, mv, u.foe0 + 1, multi)
                if (u.hitsPartner[mv]) g -= gain(s, i, mv, i xor 1, multi)
                if (g > best + EPS) { best = g; code = codeOf(mv, -1) }
            } else for (t in u.foe0..u.foe0 + 1) {
                val g = gain(s, i, mv, t, false)
                if (g > best + EPS) { best = g; code = codeOf(mv, t) }
            }
        }
        return code
    }

    private fun gain(s: DoubleArray, i: Int, mv: Int, t: Int, multi: Boolean): Double {
        val alive = s[ALIVE + t]
        if (alive <= EPS) return 0.0
        val cond = s[HP + t] / alive
        val d = damage(s, i, mv, t, multi)
        return accuracy(i, mv, t) * alive * (min(d, cond) + if (d >= cond - EPS) LIKELY else 0.0)
    }

    // --- Words ----------------------------------------------------------------------------------------------------------------------

    private fun who(i: Int) = "${if (i < 2) "your" else "their"} ${m[i]!!.name}"
    private fun pct(x: Double) = "${(x * 100).roundToInt()}%"
    /** "is KO'd", "is KO'd 45% of the time", "takes 30%"; null for a share too small to say. */
    private fun loss(d: Double, ko: Double, stands: Double): String? = when {
        ko > SMALL && stands <= SMALL -> "is KO'd"
        ko > SMALL -> "is KO'd ${pct(ko)} of the time"
        d > SMALL -> "takes ${pct(d)}"
        else -> null
    }
    private fun left(s: DoubleArray, side: Int) = (0..1).mapNotNull { k -> m[side * 2 + k]?.let { "${it.name} ${pct(s[HP + side * 2 + k])}" } }.joinToString(" and ")

    private fun terrainKind(t: Terrain): FieldKind? = when (t) {
        Terrain.ELECTRIC -> FieldKind.ELECTRIC
        Terrain.GRASSY -> FieldKind.GRASSY
        Terrain.PSYCHIC -> FieldKind.PSYCHIC
        Terrain.MISTY -> FieldKind.MISTY
        Terrain.NONE -> null
    }
}
