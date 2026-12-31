package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.StatusRules
import app.pokihelp.core.domain.damage.COVERT_CLOAK
import app.pokihelp.core.domain.damage.QUICK_GUARD
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.WIDE_GUARD
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.defenseStat
import app.pokihelp.core.domain.damage.fakeOutStop
import app.pokihelp.core.domain.damage.goodAsGoldBlocks
import app.pokihelp.core.domain.damage.intimidateBoosts
import app.pokihelp.core.domain.damage.isGrounded
import app.pokihelp.core.domain.damage.powderBlock
import app.pokihelp.core.domain.damage.priorityBlock
import app.pokihelp.core.domain.damage.redirectMiss
import app.pokihelp.core.domain.damage.stageMultiplier
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import app.pokihelp.feature.teams.abilityTypeModifier
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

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
/** The chance it is burned, paralyzed or asleep; it has one at most, so they add up to 1 or less. In [Status] order from [BURN]. */
private const val BURN = 20
private const val PARA = 24
private const val SLEEP = 28
/** Turns it has slept through. */
private const val NAPS = 32
/** Its item is used up. */
private const val GONE = 36
private const val BUSTED = 40
private const val PROTECTED = 44
private const val TAUNTED = 48
/** The move it is stuck with (Encore, a Choice item) plus one; 0 none. */
private const val STUCK = 52
/** Stat stages since the battle began, four places a stat in [STAGED] order; Intimidate and Seeds are counted apart ([PairFight.Mon.base]). */
private const val STAGE = 56
private const val SPE = 72
/** Its last action's code plus one; 0 none. */
private const val LAST = 76
private const val RECHARGE = 80
// This turn only.
private const val GUARD = 84
private const val MOVED = 88
private const val PULL = 92
private const val CHOICE = 96
/** The chance its partner's Helping Hand is on it. */
private const val HELPED = 100
private const val WIND = 104
private const val REFLECTED = 106
private const val LIT = 108
/** The chance Wide Guard or Quick Guard covers the side this turn. */
private const val WIDE = 110
private const val QUICK = 112
private const val ROOM = 114
private const val TURN = 115
/** Its Speed now, kept up by [PairFight.pace]. */
private const val PACE = 116
private const val STATE = 120

// Offsets into the flattened damage rows.
private const val MOVES = MOVES_PER_SLOT
private const val PLACES = MOVES * 32
private const val PAIRS = MOVES * 4
private const val MULTI = 1
private const val TOUCHED = 2
private const val SCREENED = 4

// One number per move for the yes-or-no facts every hit reads.
private const val IS_ATTACK = 1
private const val IS_STATUS = 1 shl 1
private const val SPREAD = 1 shl 2
private const val HITS_PARTNER = 1 shl 3
private const val SUCKER = 1 shl 4
private const val FIRST_TURN = 1 shl 5
private const val PHYSICAL = 1 shl 6
private const val HP_POWERED_BIT = 1 shl 7
private const val RECHARGES = 1 shl 8
private const val POWER_HERB = 1 shl 9
private const val PIERCES = 1 shl 10
private const val FOUL = 1 shl 11
private const val HITS_DEF = 1 shl 12
private const val CRITS = 1 shl 13
private const val STOPPED_WIDE = 1 shl 14
private const val STOPPED_QUICK = 1 shl 15
private const val TOUCHES = 1 shl 16
private const val SIDE_EFFECT = 1 shl 17
/** It drains or has recoil. */
private const val PAYS = 1 shl 18
/** It changes its user's stages, costs it HP, sets off a Life Orb, a Power Herb or a recharge. */
private const val OWN_EFFECT = 1 shl 19
/** A partner's Armor Tail and the like can stop it. */
private const val TAILED = 1 shl 20
/** Protect and its kin; a move that only helps an attacking partner. */
private const val IS_PROTECT = 1 shl 25
private const val NEEDS_PARTNER = 1 shl 26
/** Neither Lightning Rod nor Follow Me ever moves it. */
private const val STRAIGHT = 1 shl 21
/** Three bits from here: the stat it hits with, by [STAGED]. */
private const val SCALE_SHIFT = 22
/** A partner's Steely Spirit raises it. */
private const val STEELED = 1 shl 27
/** Knock Off, and a Dark attack for Justified. */
private const val KNOCKS = 1 shl 28
private const val IS_DARK = 1 shl 29

// One number per place for what a Pokémon does when it is hit.
private const val HAS_DISGUISE = 1
private const val HAS_SASH = 1 shl 1
private const val HAS_STURDY = 1 shl 2
private const val HAS_THORNS = 1 shl 3
/** Its partner has Friend Guard. */
private const val FRIEND_GUARDED = 1 shl 4
/** It holds a Weakness Policy; it has Justified; Knock Off can take its item ([ONE_USE_ITEMS]). */
private const val HAS_POLICY = 1 shl 5
private const val HAS_JUSTIFIED = 1 shl 6
private const val LOSES_ITEM = 1 shl 7
/** Any of the three, so a plain hit reads one number. */
private const val REACTS = HAS_POLICY or HAS_JUSTIFIED or LOSES_ITEM

// How [PairFight.blend] joins the two orders of a Speed tie.
private val STANDING_ONLY = intArrayOf(LANDED, SURE, ACT, BURN, PARA, SLEEP, GUARD)
private val FLAGS = intArrayOf(NAPS, GONE, BUSTED, PROTECTED, TAUNTED, STUCK, LAST, RECHARGE, MOVED, CHOICE)
private val MEANS = intArrayOf(HP, ALIVE, PULL, HELPED)

private const val EPS = 1e-9
// Kotlin's own min and max also order NaN and -0.0, which costs time in the innermost loop and never happens here.
private fun larger(a: Double, b: Double) = if (a > b) a else b
private fun smaller(a: Double, b: Double) = if (a < b) a else b
/** An action that isn't damage happens when its user is at least this likely to get there. */
private const val LIKELY = 0.5
/** What a Pokémon still standing is worth beside its HP when a side weighs its actions: a KO beats the same damage spread out. */
private const val STANDING = 0.1
/** Below this the turn lines leave a result out. */
private const val SMALL = 0.02
private const val SITRUS = "sitrusberry"
private const val DISGUISE_CHIP = 1.0 / 8
private const val SITRUS_HEAL = 0.25
private const val THROUGH_PROTECT_SHARE = 0.25
private const val FRIEND_GUARD_CUT = 0.25
/** The game's own numbers (Champions): a paralyzed Pokémon loses one turn in eight, a sleeping one wakes on its second try a third of the time. */
private const val PARALYSIS_STOPS = 1.0 / 8
private const val WAKES_SECOND = 1.0 / 3
private const val BURN_CUT = 0.5
private const val HELPING_HAND_BOOST = 0.5
private const val STEELY_SPIRIT_BOOST = 0.5
private const val STAGES = 13
private const val NOBODY = Long.MIN_VALUE
private val BEAT_UP_RAISE = IntArray(STAGED.size) { if (STAGED[it] == Stat.ATK) BEAT_UP_HITS else 0 }
private val JUSTIFIED_RAISE = IntArray(STAGED.size) { if (STAGED[it] == Stat.ATK) 1 else 0 }

/** What going from stage [from] to [from]+[by] multiplies a stat by, for both from -6 to 6. */
private val STAGE_RATIO = DoubleArray(STAGES * STAGES) { stageMultiplier((it / STAGES - 6 + it % STAGES - 6).coerceIn(-6, 6)) / stageMultiplier(it / STAGES - 6) }
private fun ratio(from: Int, by: Double) = if (by == 0.0) 1.0 else STAGE_RATIO[(from + 6) * STAGES + by.toInt() + 6]

/**
 * One battle of [PairBattle]: everything that doesn't change over it, worked out once from the shared mechanics helpers, and the turn
 * rules over a flat state. Not thread-safe: [PairBattle] lends it to one play at a time.
 */
internal class PairFight(private val table: PairTable, mine: List<Member>, foes: List<Member>, private val weather: Weather, private val terrain: Terrain) {
    private val m = arrayOf(mine.getOrNull(0), mine.getOrNull(1), foes.getOrNull(0), foes.getOrNull(1))
    private val ids = IntArray(4) { i -> m[i]?.let { table.idOf(it.slot) } ?: -1 }

    /** One Pokémon's fixed facts; arrays run along its moves, then the four places. */
    private inner class Mon(val i: Int, val me: Member) {
        private val id = ids[i]
        val solo = table.solo(id, me, weather, terrain)
        val moves = solo.moves
        val partner = m[i xor 1]
        val foe0 = (i and 2) xor 2
        val own = if (moves.any { it.id == COACHING }) Array(moves.size) { if (moves[it].id == COACHING) ownStages(moves[it], partner?.ability) else solo.own[it] } else solo.own
        val mold = solo.mold
        val grounded = solo.grounded
        val play = solo.play
        val attacks = solo.attacks
        val prio = solo.prio
        val prioHurt = solo.prioHurt
        val spread = solo.spread
        val hitsPartner = solo.hitsPartner
        val sucker = solo.sucker
        val firstTurn = solo.firstTurn
        val physical = solo.physical
        val scale = solo.scale
        val foul = solo.foul
        val hitsDef = solo.hitsDef
        val crits = solo.crits
        val unaware = solo.unaware
        val hpPowered = solo.hpPowered
        val recharges = solo.recharges
        val powerHerb = solo.powerHerb
        val pierces = solo.pierces
        val raisesFirst = solo.raisesFirst
        val proof = solo.proof
        val recoil = solo.recoil
        val drain = solo.drain
        val cost = solo.cost
        val orb = solo.orb
        val touches = solo.touches
        val thorns = solo.thorns
        val sandy = solo.sandy
        val mends = solo.mends
        val lum = solo.lum && m[foe0]?.ability != UNNERVE && m[foe0 + 1]?.ability != UNNERVE
        val selfKo = solo.selfKo
        val gambit = solo.gambit
        /** What its Beat Up takes off a Justified partner, as a share of its HP; 0 when it has neither. */
        val beatUp: Double = moves.firstOrNull { it.id == BEAT_UP }?.let { move -> partner?.takeIf { it.ability == JUSTIFIED }?.let { table.beatUp(me, it, move) } } ?: 0.0
        val steeled = partner?.ability == STEELY_SPIRIT
        val whiteHerb = solo.whiteHerb
        val guts = solo.guts
        val burden = solo.burden
        val wide = solo.wide
        val quick = solo.quick
        val free = solo.free
        val order = solo.order
        val locks = solo.locks
        val hasStatus = solo.hasStatus
        val attacker = solo.attacker
        val maxHp = solo.maxHp
        val sash = solo.sash
        val sturdy = solo.sturdy
        val disguise = solo.disguise
        val friendGuard = solo.friendGuard

        private val foesIntimidate = m[foe0]?.ability == INTIMIDATE || m[foe0 + 1]?.ability == INTIMIDATE
        private val dropped = foesIntimidate && intimidateBoosts(me.ability).values.any { it < 0 }
        /** White Herb takes Intimidate's drop back at once; a terrain Seed goes as the terrain comes up. */
        private val herbOnEntry = dropped && me.slot.item == "whiteherb"
        val itemGoneAtStart = herbOnEntry || solo.seeded
        private val entry = if (foesIntimidate && !herbOnEntry) intimidateBoosts(me.ability) else emptyMap()
        /** The stage each stat starts at, by [STAGED]: Intimidate and a Seed. The rows have it counted. */
        val base = IntArray(STAGED.size) { k -> (entry[STAGED[k]] ?: 0) + if (solo.seeded && STAGED[k] == (if (solo.seedDef) Stat.DEF else Stat.SPD)) 1 else 0 }
        val intimidated = foesIntimidate && !herbOnEntry
        private val hampered = me.drawback?.inDuels == true && !drawbackLifted(me, listOfNotNull(me, partner), true)

        /** Stages the move leaves on each place it hits, and on its user (or the partner Coaching helps); null for none. */
        val drops = Array(moves.size) { mv -> Array(4) { t -> m[t]?.takeIf { t != i && (play[mv] == Play.DROP || added(it)) }?.let { foeStages(moves[mv], it.ability, mold) } } }
        /** The status the move gives each place, as its offset in the state; 0 for none or an immune one. */
        val ails = Array(moves.size) { mv -> IntArray(4) { t -> m[t]?.takeIf { t != i }?.let { ailment(moves[mv], it, m[t xor 1]) } ?: 0 } }
        val sideEffect = BooleanArray(moves.size) { mv -> drops[mv].any { it != null } || ails[mv].any { it != 0 } }

        private fun row(t: Int, spread: Boolean, screens: Boolean) = m[t]?.takeIf { t != i }?.let { table.row(me, it, weather, terrain, spread, screens, intimidated, hampered, id, ids[t]) }
        private val anySpread = spread.any { it }
        /** Its partner gains from being hit or lowered: a Weakness Policy, Justified, Contrary, Defiant, Competitive. */
        private val giving = partner?.raisable == true
        private val one = Array(4) { t -> if (t shr 1 != i shr 1 || giving && t == i xor 1) row(t, false, false) else null }
        /** The moves worth aiming at its own partner: what [handUp] finds, one target at a time. */
        val gift = BooleanArray(moves.size) { mv ->
            giving && play[mv] != Play.BEAT_UP && !spread[mv] && reachesPartner(moves[mv]) && (play[mv] == Play.DROP || play[mv] == Play.ATTACK && one[i xor 1]!!.first[mv] in EPS..HAND_UP_MAX_COST) &&
                (drops[mv][i xor 1]?.let { d -> d.sum() > 0 } == true || play[mv] == Play.ATTACK && (partner!!.slot.item == WEAKNESS_POLICY && partner.ability != "contrary" && one[i xor 1]!!.weak[mv] || partner.ability == JUSTIFIED && solo.dark[mv]))
        }
        private val many = Array(4) { t -> if (anySpread) row(t, true, false) else null }
        // Screens only ever stand on a side that has them.
        private val oneScreened = Array(4) { t -> if (t shr 1 != i shr 1 && screenSide(t)) row(t, false, true) else null }
        private val manyScreened = Array(4) { t -> if (anySpread && t shr 1 != i shr 1 && screenSide(t)) row(t, true, true) else null }
        fun rowInto(t: Int, multi: Boolean, screened: Boolean): PairRow? = when {
            multi -> if (screened) manyScreened[t] ?: many[t] else many[t]
            else -> if (screened) oneScreened[t] ?: one[t] else one[t]
        }

        /** [PairRow.oneHit]: the same into any foe the move touches. */
        val oneHit = BooleanArray(moves.size) { mv -> (foe0..foe0 + 1).firstNotNullOfOrNull { t -> one[t]?.takeIf { it.first[mv] > 0 }?.oneHit?.get(mv) } ?: true }

        /** The target's partner stops the move while it stands (Armor Tail beside it). */
        val partnerStops = Array(moves.size) { mv ->
            BooleanArray(4) { t ->
                t shr 1 != i shr 1 && m[t] != null && priorityBlock(moves[mv], prio[mv], me.ability, null, m[t xor 1]?.ability, emptyList(), false, Terrain.NONE) != null
            }
        }
        /** The status move does nothing to the target, whoever stands beside it. */
        val statusStops = Array(moves.size) { mv ->
            BooleanArray(4) { t ->
                val foe = m[t]
                val move = moves[mv]
                if (foe == null || t shr 1 == i shr 1) true else when (play[mv]) {
                    Play.TAUNT, Play.ENCORE -> tauntShield(foe, m[t xor 1], encore = play[mv] == Play.ENCORE)
                    Play.STATUS -> ails[mv][t] == 0 || one[t]?.accuracy?.get(mv) == 0.0
                    Play.DROP -> drops[mv][t] == null
                    else -> false
                } || move.category == "Status" && (
                    goodAsGoldBlocks(move, foe.ability, me.ability) || powderBlock(move, foe.types, foe.ability, foe.slot.item, me.ability) != null ||
                        !mold && (foe.ability == MAGIC_BOUNCE || (abilityTypeModifier(foe.ability, move.type) == 0.0 || move.has("sound") && foe.ability == "soundproof")) ||
                        priorityBlock(move, prio[mv], me.ability, foe.ability, null, foe.types, isGrounded(foe.defender, foe.ability, foe.slot.item), terrain) != null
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
        /** The place whose Lightning Rod or Storm Drain draws the move, or -1. */
        val drawnTo = IntArray(moves.size) { mv ->
            val type = solo.type[mv]
            if (free[mv] || mold || moves[mv].category == "Status") -1
            else (0..3).firstOrNull { h -> h != i && (m[h]?.ability == "lightningrod" && type == "Electric" || m[h]?.ability == "stormdrain" && type == "Water") } ?: -1
        }
        fun pulls(r: Int, mv: Int) = pulledBy[r] && !free[mv]

        val sitrus = me.slot.item == SITRUS && m[foe0]?.ability != UNNERVE && m[foe0 + 1]?.ability != UNNERVE
        /** Its HP can go up while it only attacks. */
        val heals = sitrus || mends > 0 || drain.any { it > 0 }
        private val speeds = IntArray(STAGES * 8) { -1 }
        /** Speed at [stage], under Tailwind ([wind]), with its item used up ([gone]: Unburden), [paralyzed]. */
        fun speed(stage: Int, wind: Boolean, gone: Boolean, paralyzed: Boolean): Int {
            val at = (stage + 6) * 8 + (if (wind) 4 else 0) + (if (gone) 2 else 0) + (if (paralyzed) 1 else 0)
            if (speeds[at] < 0) speeds[at] = effectiveSpeed(duelSpeed(me, hampered, weather, gone && me.ability == "unburden"), SpeedMods(stage, wind, paralyzed = paralyzed && me.ability != "quickfeet"))
            return speeds[at]
        }

        /** Added effects never reach a Covert Cloak or Shield Dust, nor come from Sheer Force. */
        private fun added(foe: Member) = me.ability != "sheerforce" && foe.slot.item != COVERT_CLOAK && (foe.ability != "shielddust" || mold)

        /** The status [move] gives [foe] ([beside] is its partner), as an offset; 0 when it can't have it. */
        private fun ailment(move: Move, foe: Member, beside: Member?): Int {
            val status = STATUS_GIVEN[move.id] ?: return 0
            if (move.category != "Status" && !added(foe)) return 0
            val onGround = isGrounded(foe.defender, foe.ability, foe.slot.item)
            if (onGround && (terrain == Terrain.MISTY || terrain == Terrain.ELECTRIC && status == Status.SLEEP)) return 0
            if (!StatusRules.allowed(status, foe.types, if (mold) null else foe.ability) || status == Status.SLEEP && beside?.ability == "sweetveil") return 0
            return when (status) { Status.BURN -> BURN; Status.PARALYSIS -> PARA; else -> SLEEP }
        }
    }

    private val units = arrayOfNulls<Mon>(4).also { for (i in 0..3) it[i] = m[i]?.let { me -> Mon(i, me) } }
    /** A Seed's raised defence, per target place and defending stat. */
    private val seedCut = Array(4) { t -> doubleArrayOf(units[t]?.solo?.guarded(Stat.DEF) ?: 1.0, units[t]?.solo?.guarded(Stat.SPD) ?: 1.0) }

    // The rows flattened, so a turn reads one number per hit: user, move, target, then the four things that change it in a battle.
    private val shares = DoubleArray(4 * PLACES)
    private val accuracies = DoubleArray(4 * PAIRS) { 1.0 }
    private val berries = DoubleArray(4 * PAIRS) { 1.0 }
    private val weak = BooleanArray(4 * PAIRS)
    private fun pair(i: Int, mv: Int, t: Int) = (i * MOVES + mv) * 4 + t
    private fun place(i: Int, mv: Int, t: Int) = pair(i, mv, t) * 8

    init {
        for (u in units) if (u != null) for (t in 0..3) if (t != u.i && m[t] != null) for (flags in 0..3) {
            val multi = flags and 1 != 0
            val row = u.rowInto(t, multi, flags and 2 != 0) ?: continue
            for (mv in u.moves.indices) {
                if (multi && !u.spread[mv] && !table.everyRow) continue
                val at = place(u.i, mv, t)
                // Telepathy takes nothing from its partner; every other immunity (Levitate without Iron Ball...) is in the row.
                if (t == u.i xor 1 && m[t]!!.ability == "telepathy") continue
                val cut = seedCut[t][if (defenseStat(u.moves[mv]) == Stat.DEF) 0 else 1]
                val to = at + (if (multi) MULTI else 0) + if (flags and 2 != 0) SCREENED else 0
                // A partner's Unnerve keeps the foes from their Berries; the user's own is in the row.
                val nerved = t shr 1 != u.i shr 1 && m[u.i xor 1]?.ability == UNNERVE
                val fed = if (nerved) row.berry[mv] else 1.0
                shares[to] = row.first[mv] * cut * fed
                shares[to + TOUCHED] = row.after[mv] * cut * fed
                accuracies[pair(u.i, mv, t)] = row.accuracy[mv]
                berries[pair(u.i, mv, t)] = if (nerved) 1.0 else row.berry[mv]
                weak[pair(u.i, mv, t)] = row.weak[mv]
            }
        }
    }

    private val bits = IntArray(4 * MOVES) { at ->
        val u = units[at / MOVES]
        val mv = at % MOVES
        if (u == null || mv >= u.moves.size) 0 else
            bit(u.attacks[mv], IS_ATTACK) or bit(u.moves[mv].category == "Status", IS_STATUS) or bit(u.spread[mv], SPREAD) or bit(u.hitsPartner[mv], HITS_PARTNER) or
                bit(u.sucker[mv], SUCKER) or bit(u.firstTurn[mv], FIRST_TURN) or bit(u.physical[mv], PHYSICAL) or bit(u.hpPowered[mv], HP_POWERED_BIT) or
                bit(u.recharges[mv], RECHARGES) or bit(u.powerHerb[mv], POWER_HERB) or bit(u.pierces[mv], PIERCES) or bit(u.foul[mv], FOUL) or
                bit(u.hitsDef[mv], HITS_DEF) or bit(u.crits[mv], CRITS) or bit(u.wide[mv], STOPPED_WIDE) or bit(u.quick[mv], STOPPED_QUICK) or
                bit(u.touches[mv], TOUCHES) or bit(u.sideEffect[mv], SIDE_EFFECT) or bit(u.drain[mv] > 0 || u.recoil[mv] > 0, PAYS) or
                bit(u.own[mv] != null || u.cost[mv] > 0 || u.orb[mv] > 0 || u.powerHerb[mv] || u.recharges[mv], OWN_EFFECT) or
                bit(u.partnerStops[mv].any { it }, TAILED) or bit(u.drawnTo[mv] < 0 && (0..3).none { it shr 1 != u.i shr 1 && u.pulls(it, mv) }, STRAIGHT) or
                bit(u.play[mv] == Play.PROTECT, IS_PROTECT) or bit(u.play[mv] == Play.HELPING_HAND || u.play[mv] == Play.BEAT_UP || u.moves[mv].id == COACHING, NEEDS_PARTNER) or
                bit(u.steeled && u.solo.steel[mv], STEELED) or bit(u.moves[mv].id == KNOCK_OFF, KNOCKS) or bit(u.solo.dark[mv], IS_DARK) or (u.scale[mv] shl SCALE_SHIFT)
    }
    private val traits = IntArray(4) { t ->
        units[t]?.let {
            bit(it.disguise, HAS_DISGUISE) or bit(it.sash, HAS_SASH) or bit(it.sturdy, HAS_STURDY) or bit(it.thorns > 0, HAS_THORNS) or bit(units[t xor 1]?.friendGuard == true, FRIEND_GUARDED) or
                bit(it.me.slot.item == WEAKNESS_POLICY, HAS_POLICY) or bit(it.me.ability == JUSTIFIED, HAS_JUSTIFIED) or bit(it.me.slot.item in ONE_USE_ITEMS && it.me.ability != "stickyhold", LOSES_ITEM)
        } ?: 0
    }
    private val policyRaise = Array(4) { t -> if (traits[t] and HAS_POLICY == 0) IntArray(0) else policyStages(m[t]!!.ability) }
    private val guards = units.any { u -> u != null && u.play.any { it == Play.WIDE_GUARD || it == Play.QUICK_GUARD } }
    /** The attacks each place can use after turn 1, in [Mon.order]; none its user faints from, which nobody plays turn after turn. */
    private val steady = Array(4) { i -> units[i]?.let { u -> u.order.filter { u.attacks[it] && !u.firstTurn[it] && !u.selfKo[it] }.toIntArray() } ?: IntArray(0) }
    private fun bit(on: Boolean, bit: Int) = if (on) bit else 0
    private fun bitsOf(i: Int, mv: Int) = bits[i * MOVES + mv]

    private fun screenSide(t: Int): Boolean = listOf(t, t xor 1).any { s -> m[s]?.moves?.any { it.id in SCREEN_MOVES } == true }

    // --- State ---------------------------------------------------------------------------------------------------------------------

    fun start(): DoubleArray = DoubleArray(STATE).also { s ->
        for (i in 0..3) units[i]?.let {
            s[HP + i] = 1.0; s[ALIVE + i] = 1.0; s[LANDED + i] = 1.0; s[SURE + i] = 1.0
            if (it.itemGoneAtStart) s[GONE + i] = 1.0
        }
        s[TURN] = 1.0
        pace(s)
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
            val d = s[PACE + i] - s[PACE + j]
            all += w
            if (d != 0.0) sum += if ((d > 0) != (s[ROOM] > 0)) w else -w
        }
        return if (all <= EPS) 0.0 else sum / all
    }

    /** Reads every Speed again: after anything that changes one. */
    private fun pace(s: DoubleArray) {
        for (i in 0..3) units[i]?.let { s[PACE + i] = it.speed(s[SPE + i].toInt(), s[WIND + (i shr 1)] > 0, s[GONE + i] > 0, s[PARA + i] >= LIKELY).toDouble() }
    }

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
        return codeOf(mv, if (act.target == null || u.spread[mv]) -1 else if (act.target == PARTNER) i xor 1 else u.foe0 + act.target)
    }

    // --- One turn --------------------------------------------------------------------------------------------------------------------

    private val group = IntArray(4)
    private val keys = LongArray(4)
    /** Something that sets the order changed (Speed, Trick Room, an Encored move), so [keys] need another look. */
    private var stale = true
    /** Unburden and Gale Wings turn on HP and items, so with one here [keys] are read again before every action. */
    private val restless = units.any { it != null && (it.me.ability == "unburden" || it.me.ability == "galewings") }
    private val other = DoubleArray(STATE)

    /** Plays one turn of [acts] (a code per place) on [s]; [log] gets the turn's line. */
    fun turn(s: DoubleArray, acts: IntArray, log: MutableList<String>? = null) {
        for (i in 0..3) {
            s[ACT + i] = 1.0; s[GUARD + i] = 0.0; s[PULL + i] = 0.0
            val rests = s[RECHARGE + i] > 0
            s[RECHARGE + i] = 0.0
            s[CHOICE + i] = (if (rests) IDLE else acts[i]).toDouble()
            s[MOVED + i] = if (s[CHOICE + i] < 0) 1.0 else 0.0
        }
        for (side in 0..1) { s[WIDE + side] = 0.0; s[QUICK + side] = 0.0 }
        val words = if (log != null) ArrayList<String>() else null
        // Speed counts as it is now, before every action: a Tailwind works on the turn it goes up.
        sort(s)
        stale = false
        var at = 0
        while (at < 4 && keys[at] != NOBODY) {
            val key = keys[at]
            var n = 0
            while (at < 4 && keys[at] shr 2 == key shr 2) {
                val i = 3 - (keys[at++] and 3).toInt()
                if (s[ALIVE + i] > EPS) group[n++] = i
            }
            if (n == 0) continue
            if (n == 1 || group[0] shr 1 == group[n - 1] shr 1) { act(s, group[0], words); at = at - n + 1 } else tie(s, n, words)
            if (stale || restless) { pace(s); sort(s); stale = false; at = 0 }
        }
        for (i in 0..3) if (s[ALIVE + i] > EPS) {
            // A turn with nothing to do is slept through too.
            if (s[SLEEP + i] > 0 && s[CHOICE + i] == IDLE.toDouble()) wake(s, i)
            after(s, i, words)
        }
        // A Berry eaten at the end of the turn sets off Unburden too.
        if (restless) pace(s)
        for (i in 0..3) { s[PROTECTED + i] = if (s[GUARD + i] > 0 || guarded(s, i)) 1.0 else 0.0; s[HELPED + i] = 0.0 }
        if (log != null) log += "Turn ${s[TURN].toInt()}: ${words!!.joinToString("; ").ifEmpty { "nothing happens" }}. Left: ${left(s, 0)} against ${left(s, 1)}."
        s[TURN] += 1.0
    }

    /** Fills [keys] with who still has to move, first mover first: the order key, then the place. */
    private fun sort(s: DoubleArray) {
        for (i in 0..3) keys[i] = if (s[MOVED + i] > 0 || s[ALIVE + i] <= EPS) NOBODY else (orderKey(s, i, moveOf(s[CHOICE + i].toInt())) shl 2) or (3L - i)
        order(0, 1); order(2, 3); order(0, 2); order(1, 3); order(1, 2)
    }
    private fun order(x: Int, y: Int) {
        val a = keys[x]
        val b = keys[y]
        keys[x] = max(a, b)
        keys[y] = min(a, b)
    }

    /** Wide Guard and Quick Guard count towards a Protect the turn after failing. */
    private fun guarded(s: DoubleArray, i: Int): Boolean {
        if (!guards) return false
        val c = s[CHOICE + i].toInt()
        return c >= 0 && units[i]!!.play[moveOf(c)].let { it == Play.WIDE_GUARD || it == Play.QUICK_GUARD }
    }

    /** The end of the turn: sand, then Grassy Terrain and Leftovers, then a burn. */
    private fun after(s: DoubleArray, i: Int, words: MutableList<String>?) {
        val u = units[i]!!
        if (u.sandy) harm(s, i, SIXTEENTH, 1.0)
        if (u.mends > 0) heal(s, i, u.mends)
        if (s[BURN + i] > EPS && !u.proof) {
            val before = s[HP + i]
            val stood = s[ALIVE + i]
            harm(s, i, SIXTEENTH, s[BURN + i])
            if (words != null) loss(before - s[HP + i], stood - s[ALIVE + i], s[ALIVE + i])?.let { words += "${who(i)} $it from its burn" }
        }
    }

    private fun orderKey(s: DoubleArray, i: Int, mv: Int): Long {
        val u = units[i]!!
        val prio = if (s[HP + i] >= s[ALIVE + i] - EPS) u.prio[mv] else u.prioHurt[mv]
        val sp = s[PACE + i].toLong()
        return prio * 100_000L + if (s[ROOM] > 0) -sp else sp
    }

    /** Foes at the same Speed: half the time each goes first, so the turn goes on from the mean of both orders. */
    private fun tie(s: DoubleArray, n: Int, words: MutableList<String>?) {
        val mine = (0 until n).count { group[it] < 2 }
        val room = s[ROOM]
        System.arraycopy(s, 0, other, 0, STATE)
        words?.add("a Speed tie, told with yours first")
        for (k in 0 until n) act(s, group[k], words)
        for (k in mine until n) act(other, group[k], null)
        for (k in 0 until mine) act(other, group[k], null)
        blend(s, other, room)
        stale = true
    }

    /** [s] becomes the mean of [s] and [o], the same whichever comes first. [room]: Trick Room before the two. */
    private fun blend(s: DoubleArray, o: DoubleArray, room: Double) {
        for (i in 0..3) {
            val a = s[ALIVE + i]
            val b = o[ALIVE + i]
            // Chances that only mean something while it stands are weighed by how often it does.
            for (k in STANDING_ONLY) if (s[k + i] != o[k + i]) s[k + i] = if (a + b <= EPS) 0.0 else (s[k + i] * a + o[k + i] * b) / (a + b)
            for (k in STAGE until STAGE + STAGED.size * 4 step 4) if (s[k + i] != o[k + i]) s[k + i] = if (a > b) s[k + i] else if (b > a) o[k + i] else ((s[k + i] + o[k + i]) / 2).toInt().toDouble()
            for (k in FLAGS) s[k + i] = larger(s[k + i], o[k + i])
            for (k in MEANS) s[k + i] = (s[k + i] + o[k + i]) / 2
        }
        for (k in WIND until WIDE) s[k] = larger(s[k], o[k])
        for (k in WIDE until ROOM) s[k] = (s[k] + o[k]) / 2
        if (s[ROOM] != o[ROOM]) s[ROOM] = 1.0 - room
    }

    private fun stoppedByTaunt(s: DoubleArray, i: Int, mv: Int) = s[TAUNTED + i] > 0 && bitsOf(i, mv) and IS_STATUS != 0

    /** The chance [i] is awake for this turn's move, one more turn slept through. */
    private fun wake(s: DoubleArray, i: Int): Double {
        when (s[NAPS + i]) { 0.0 -> Unit; 1.0 -> s[SLEEP + i] *= 1.0 - WAKES_SECOND; else -> s[SLEEP + i] = 0.0 }
        s[NAPS + i] += 1.0
        return 1.0 - s[SLEEP + i]
    }

    /** [i] moves: first everything but the hit on its own partner, then that hit (Earthquake). */
    private fun act(s: DoubleArray, i: Int, words: MutableList<String>?) {
        val code = s[CHOICE + i].toInt()
        val u = units[i]!!
        val mv = moveOf(code)
        s[MOVED + i] = 1.0
        if (s[ALIVE + i] <= EPS) { words?.add("${who(i)} faints before it moves"); return }
        var w = s[ALIVE + i] * s[ACT + i] * (1.0 - PARALYSIS_STOPS * s[PARA + i])
        if (s[SLEEP + i] > 0) w *= wake(s, i)
        if (w <= EPS) { words?.add(if (s[SLEEP + i] > LIKELY) "${who(i)} is asleep" else "${who(i)} flinches"); return }
        if (stoppedByTaunt(s, i, mv)) { words?.add("${who(i)} can't use ${u.moves[mv].name} (Taunt)"); return }
        val awake = if (s[ALIVE + i] == 1.0) w else w / s[ALIVE + i]
        val name = if (words == null) "" else "${who(i)} uses ${u.moves[mv].name}"
        s[LAST + i] = code + 1.0
        if (u.locks && s[STUCK + i] == 0.0) s[STUCK + i] = mv + 1.0
        if (bitsOf(i, mv) and IS_ATTACK != 0) strike(s, i, u, mv, targetOf(code), w, awake, name, words) else use(s, i, u, mv, targetOf(code), w, awake, name, words)
        if (bitsOf(i, mv) and HITS_PARTNER != 0 && !(u.firstTurn[mv] && s[TURN] != 1.0) && s[ALIVE + (i xor 1)] > EPS) hit(s, i, mv, i xor 1, w, awake, s[ALIVE + u.foe0] > LIKELY || s[ALIVE + u.foe0 + 1] > LIKELY, words)
    }

    /** [i]'s move [mv] at place [t], with chance [w] of getting there ([awake]: the same while [i] stands). */
    private fun use(s: DoubleArray, i: Int, u: Mon, mv: Int, t: Int, w: Double, awake: Double, name: String, words: MutableList<String>?) {
        val side = i shr 1
        when (u.play[mv]) {
            Play.PROTECT -> if (s[PROTECTED + i] > 0) words?.add("$name, which fails twice in a row") else { s[GUARD + i] = awake; words?.add(name) }
            Play.REDIRECT -> { s[PULL + i] = w; words?.add(name) }
            Play.TAILWIND -> { if (w >= LIKELY) { s[WIND + side] = 1.0; stale = true }; words?.add(name) }
            Play.TRICK_ROOM -> { if (w >= LIKELY) { s[ROOM] = 1.0 - s[ROOM]; stale = true }; words?.add(if (s[ROOM] > 0) name else "$name, which ends it") }
            Play.REFLECT -> { if (w >= LIKELY) s[REFLECTED + side] = 1.0; words?.add(name) }
            Play.LIGHT_SCREEN -> { if (w >= LIKELY) s[LIT + side] = 1.0; words?.add(name) }
            Play.VEIL -> { if (w >= LIKELY) { s[REFLECTED + side] = 1.0; s[LIT + side] = 1.0 }; words?.add(name) }
            Play.TAUNT, Play.ENCORE -> disrupt(s, u, mv, aim(s, i, mv, t), w, name, words)
            Play.HELPING_HAND -> { s[HELPED + (i xor 1)] = w; words?.add(name) }
            Play.WIDE_GUARD -> { s[WIDE + side] = w; words?.add(name) }
            Play.QUICK_GUARD -> { s[QUICK + side] = w; words?.add(name) }
            Play.SETUP -> {
                words?.add(name)
                val on = if (u.moves[mv].id == COACHING) i xor 1 else i
                if (w >= LIKELY && s[ALIVE + on] > EPS) u.own[mv]?.let { change(s, on, it) }
                if (u.cost[mv] > 0) harm(s, i, u.cost[mv], awake)
            }
            Play.HEAL -> { heal(s, i, awake / 2); words?.add(name) }
            Play.BEAT_UP -> {
                words?.add(name)
                val on = i xor 1
                if (s[ALIVE + on] <= EPS) return
                val hp = s[HP + on]
                val stood = s[ALIVE + on]
                harm(s, on, u.beatUp, w)
                if (words != null) tellLoss(s, on, hp, stood, words)
                if (w >= LIKELY && s[ALIVE + on] > EPS) change(s, on, BEAT_UP_RAISE)
            }
            Play.STATUS, Play.DROP -> {
                val at = aim(s, i, mv, t)
                words?.add(if (at < 0) name else "$name on ${who(at)}")
                if (at < 0) return
                weaken(s, u, mv, at, w, words)
                val read = readTo(s, i, at)
                if (read >= 0) weaken(s, u, mv, read, w * PROTECT_READ, words)
                // Memento: its user faints when it works. A Protect saves both.
                if (u.selfKo[mv]) harm(s, i, 1.0, awake * (1.0 - shield(s, u, mv, at)))
            }
            Play.FAKE_OUT -> {
                if (s[TURN] != 1.0 || t < 0) { words?.add("$name, which fails"); return }
                val at = aim(s, i, mv, t)
                words?.add(name)
                val stop = shield(s, u, mv, at)
                hit(s, i, mv, at, w, awake, false, words)
                if (u.flinches[at] && s[MOVED + at] == 0.0) s[ACT + at] *= 1.0 - w * (1.0 - stop)
                val read = readTo(s, i, at)
                if (read >= 0) {
                    val held = shield(s, u, mv, read)
                    hit(s, i, mv, read, w * PROTECT_READ, awake * PROTECT_READ, false, words)
                    if (u.flinches[read] && s[MOVED + read] == 0.0) s[ACT + read] *= 1.0 - w * PROTECT_READ * (1.0 - held)
                }
            }
            Play.ATTACK, Play.NONE -> words?.add("$name (not modelled)")
        }
    }

    /** [i]'s attack [mv] at [t], and what it does to [i] itself. */
    private fun strike(s: DoubleArray, i: Int, u: Mon, mv: Int, t: Int, w: Double, awake: Double, name: String, words: MutableList<String>?) {
        val side = i shr 1
        val bits = bitsOf(i, mv)
        if (bits and FIRST_TURN != 0 && s[TURN] != 1.0) { words?.add("$name, which fails"); return }
        words?.add(name)
        val pays = bits and OWN_EFFECT != 0
        if (bits and POWER_HERB != 0) s[GONE + i] = 1.0
        if (bits and RECHARGES != 0) s[RECHARGE + i] = 1.0
        val own = if (pays) u.own[mv] else null
        if (own != null && u.raisesFirst[mv] && w >= LIKELY) change(s, i, own)
        val hp = s[HP + i]
        val stood = s[ALIVE + i]
        var landed = 0.0
        if (bits and SPREAD != 0) {
            val a = s[ALIVE + u.foe0] > EPS
            val b = s[ALIVE + u.foe0 + 1] > EPS
            val multi = a && b || bits and HITS_PARTNER != 0 && s[ALIVE + (i xor 1)] > EPS
            if (a) landed = hit(s, i, mv, u.foe0, w, awake, multi, words)
            if (b) landed = larger(landed, hit(s, i, mv, u.foe0 + 1, w, awake, multi, words))
        } else if (t >= 0) {
            val at = aim(s, i, mv, t)
            val standing = s[ALIVE + at]
            if (standing > EPS) landed = hit(s, i, mv, at, w, awake, false, words)
            val read = readTo(s, i, at)
            if (read >= 0) landed += hit(s, i, mv, read, w * PROTECT_READ, awake * PROTECT_READ, false, words)
            // A target that already fainted: the move goes to its partner.
            val rest = 1.0 - standing
            if (at shr 1 != side && rest > EPS && s[ALIVE + (at xor 1)] > EPS) landed += hit(s, i, mv, at xor 1, w * rest, awake * rest, false, words)
        }
        if (own != null && !u.raisesFirst[mv] && landed >= LIKELY) change(s, i, own)
        // Final Gambit that misses its mark leaves its user standing.
        if (pays && u.cost[mv] > 0) harm(s, i, u.cost[mv], if (u.gambit[mv]) smaller(1.0, landed / stood) else awake)
        if (pays && u.orb[mv] > 0 && landed > EPS) harm(s, i, u.orb[mv], smaller(1.0, landed / stood))
        if (words != null) tellOwn(s, i, hp, stood, words)
    }

    /** What the move cost or gave its own user. */
    private fun tellOwn(s: DoubleArray, i: Int, hp: Double, stood: Double, words: MutableList<String>) {
        if (s[HP + i] > hp + SMALL) words += "${who(i)} heals ${pct(s[HP + i] - hp)}"
        else loss(hp - s[HP + i], stood - s[ALIVE + i], s[ALIVE + i])?.let { words += "it costs ${who(i)} ${it.removePrefix("takes ").replace("is KO'd", "its last HP")}" }
    }

    /** The chance something other than a miss stops [u]'s [mv] at [t]: Protect, the side guards, a partner's Armor Tail. */
    private fun shield(s: DoubleArray, u: Mon, mv: Int, t: Int, bits: Int = bitsOf(u.i, mv)): Double {
        val side = t shr 1
        var g = s[GUARD + t]
        if (bits and STOPPED_WIDE != 0 && s[WIDE + side] > g) g = s[WIDE + side]
        if (bits and STOPPED_QUICK != 0 && s[QUICK + side] > g) g = s[QUICK + side]
        if (bits and TAILED != 0 && u.partnerStops[mv][t]) g = larger(g, s[ALIVE + (t xor 1)])
        return g
    }

    /** [change] in stages on [t]; a White Herb undoes the drops once. */
    private fun change(s: DoubleArray, t: Int, change: IntArray) {
        val herb = units[t]!!.whiteHerb && s[GONE + t] == 0.0 && change.any { it < 0 }
        if (herb) s[GONE + t] = 1.0
        stale = true
        for (k in change.indices) if (change[k] > 0 || change[k] < 0 && !herb) s[STAGE + k * 4 + t] = (s[STAGE + k * 4 + t] + change[k]).coerceIn(-6.0, 6.0)
    }

    /** A status or stat-drop move reaches [t]. */
    private fun weaken(s: DoubleArray, u: Mon, mv: Int, t: Int, w: Double, words: MutableList<String>?) {
        val p = if (u.statusStops[mv][t] && !(t == u.i xor 1 && u.gift[mv]) || s[ALIVE + t] <= EPS) 0.0 else w * accuracy(u.i, mv, t) * (1.0 - shield(s, u, mv, t))
        if (p <= EPS) { words?.add("it fails on ${who(t)}"); return }
        if (p >= LIKELY) u.drops[mv][t]?.let { change(s, t, it) }
        if (u.ails[mv][t] != 0) inflict(s, t, u.ails[mv][t], p, words)
    }

    /** [t] gets the status at offset [ail] with chance [p], unless it has one. */
    private fun inflict(s: DoubleArray, t: Int, ail: Int, p: Double, words: MutableList<String>?) {
        if (units[t]!!.lum && s[GONE + t] == 0.0) {
            if (p >= LIKELY) s[GONE + t] = 1.0
            return
        }
        if (ail == SLEEP && s[SLEEP + t] == 0.0) s[NAPS + t] = 0.0
        val q = smaller(1.0, p) * (1.0 - s[BURN + t] - s[PARA + t] - s[SLEEP + t])
        s[ail + t] += q
        stale = true
        if (words != null && q > SMALL) words += "${who(t)} ${when (ail) { BURN -> "is burned"; PARA -> "is paralyzed"; else -> "falls asleep" }}${if (q < 1 - SMALL) " ${pct(q)} of the time" else ""}"
    }

    private fun tellNothing(s: DoubleArray, t: Int, shield: Double, words: MutableList<String>) {
        words += if (shield > 0) "${who(t)} is ${if (s[GUARD + t] >= shield) "behind Protect" else "guarded"}" else "nothing to ${who(t)}"
    }

    private fun tellLoss(s: DoubleArray, t: Int, hp: Double, stood: Double, words: MutableList<String>) {
        loss(hp - s[HP + t], stood - s[ALIVE + t], s[ALIVE + t])?.let { words += "${who(t)} $it" }
    }

    private fun heal(s: DoubleArray, i: Int, share: Double) {
        s[HP + i] = smaller(s[ALIVE + i], s[HP + i] + share * s[ALIVE + i])
        s[LANDED + i] = smaller(1.0, s[LANDED + i] + share)
    }

    /** [t] loses [d] of its full HP with chance [p]; its Sitrus Berry answers. */
    private fun harm(s: DoubleArray, t: Int, d: Double, p: Double) {
        val alive = s[ALIVE + t]
        if (alive <= EPS) return
        val before = s[HP + t]
        val cond = if (alive == 1.0) before else before / alive
        val ko = if (d >= cond - EPS) p else if (d >= s[LANDED + t] - EPS) p * s[SURE + t] else 0.0
        val stands = alive * (1.0 - ko)
        if (stands <= 1e-6) { s[HP + t] = 0.0; s[ALIVE + t] = 0.0; return }
        s[ALIVE + t] = stands
        s[HP + t] = smaller(stands, larger(0.0, before - alive * p * smaller(d, cond)))
        if (ko > 0) { s[LANDED + t] = s[HP + t] / stands; s[SURE + t] = 1.0 } else { s[LANDED + t] -= d; s[SURE + t] *= p }
        if (units[t]!!.sitrus && s[GONE + t] == 0.0 && s[HP + t] <= stands / 2) {
            s[GONE + t] = 1.0
            s[HP + t] += SITRUS_HEAL * stands
            s[LANDED + t] += SITRUS_HEAL
        }
    }

    /** Where a single-target move aimed at [t] lands: a Follow Me or Rage Powder that pulls it, then Lightning Rod or Storm Drain. */
    private fun aim(s: DoubleArray, i: Int, mv: Int, t: Int): Int {
        if (t < 0 || t shr 1 == i shr 1 || bitsOf(i, mv) and STRAIGHT != 0) return t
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
        val works = t >= 0 && s[ALIVE + t] >= LIKELY && w >= LIKELY && !u.statusStops[mv][t] && shield(s, u, mv, t) < LIKELY && (!encore || s[LAST + t] > 0 && s[STUCK + t] == 0.0)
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
        if (s[MOVED + t] == 0.0) { s[CHOICE + t] = last.toDouble(); stale = true }
    }

    /** What [i]'s [mv] would take off [t] now as a share of full HP, if it lands; Protect and misses not counted. */
    private fun damage(s: DoubleArray, i: Int, mv: Int, t: Int, multi: Boolean, bits: Int = bitsOf(i, mv)): Double {
        var d = shares[place(i, mv, t) + rowOf(s, t, bits, multi)]
        if (d == 0.0) return 0.0
        val scale = bits ushr SCALE_SHIFT and 7
        val who = if (bits and FOUL != 0) t else i
        val raised = s[STAGE + scale * 4 + who]
        val guard = if (bits and HITS_DEF != 0) 2 else 3
        val braced = s[STAGE + guard * 4 + t]
        if (raised != 0.0 || braced != 0.0) d *= staged(i, t, bits, scale, who, raised, guard, braced)
        if (s[BURN + i] > 0 && bits and PHYSICAL != 0) d *= 1.0 + if (units[i]!!.guts) s[BURN + i] * BURN_CUT else if (units[i]!!.moves[mv].id == "facade") 0.0 else -s[BURN + i] * BURN_CUT
        if (s[HELPED + i] > 0) d *= 1.0 + HELPING_HAND_BOOST * s[HELPED + i]
        if (bits and STEELED != 0) d *= 1.0 + STEELY_SPIRIT_BOOST * s[ALIVE + (i xor 1)]
        if (s[GONE + t] > 0) d *= berries[pair(i, mv, t)]
        if (bits and HP_POWERED_BIT != 0) d *= s[HP + i] / s[ALIVE + i]
        if (traits[t] and FRIEND_GUARDED != 0 && !units[i]!!.mold && t xor 1 != i) d *= 1.0 - FRIEND_GUARD_CUT * s[ALIVE + (t xor 1)]
        return d
    }

    /** Which of a pair's eight rows counts for a move with [bits] on [t] now. */
    private fun rowOf(s: DoubleArray, t: Int, bits: Int, multi: Boolean): Int {
        var at = if (multi) MULTI else 0
        if (s[HP + t] < s[ALIVE + t] - EPS) at += TOUCHED
        if (s[(if (bits and PHYSICAL != 0) REFLECTED else LIT) + (t shr 1)] > 0) at += SCREENED
        return at
    }

    /** What the stages both sides built up do to [i]'s hit on [t]; a crit and Unaware skip some of them. */
    private fun staged(i: Int, t: Int, bits: Int, scale: Int, who: Int, raised: Double, guard: Int, braced: Double): Double {
        val u = units[i]!!
        val foe = units[t]!!
        val crit = bits and CRITS != 0
        var f = 1.0
        if (!foe.unaware || u.mold) f = ratio(units[who]!!.base[scale], raised).let { if (crit) larger(1.0, it) else it }
        if (!u.unaware) f /= ratio(foe.base[guard], braced).let { if (crit) smaller(1.0, it) else it }
        return f
    }

    private fun accuracy(i: Int, mv: Int, t: Int): Double = accuracies[pair(i, mv, t)]

    /**
     * [i]'s [mv] on [t] with chance [w] of coming ([awake]: the same while [i] stands, for what the hit costs or gives it back); returns
     * the chance it lands.
     */
    private fun hit(s: DoubleArray, i: Int, mv: Int, t: Int, w: Double, awake: Double, multi: Boolean, words: MutableList<String>?): Double {
        val u = units[i]!!
        val foe = units[t] ?: return 0.0
        val alive = s[ALIVE + t]
        if (alive <= EPS) return 0.0
        val bits = bitsOf(i, mv)
        // Sucker Punch needs a target that is about to attack.
        if (bits and SUCKER != 0) {
            val c = s[CHOICE + t].toInt()
            val attacks = c == SOME_ATTACK || c >= 0 && s[MOVED + t] == 0.0 && bitsOf(t, moveOf(c)) and IS_STATUS == 0
            if (!attacks) { words?.add("it fails on ${who(t)}"); return 0.0 }
        }
        var d = damage(s, i, mv, t, multi, bits)
        var lands = accuracy(i, mv, t)
        val shield = shield(s, u, mv, t, bits)
        if (shield > 0) if (bits and PIERCES != 0 && s[GUARD + t] > 0) d *= THROUGH_PROTECT_SHARE else lands *= 1.0 - shield
        val p = w * lands
        if (d <= 0.0 || p <= EPS) {
            if (words != null) tellNothing(s, t, if (d > 0.0) shield else 0.0, words)
            return 0.0
        }
        val before = s[HP + t]
        val cond = if (alive == 1.0) before else before / alive
        if (traits[t] and HAS_DISGUISE != 0 && s[BUSTED + t] == 0.0 && !u.mold) { d = DISGUISE_CHIP; s[BUSTED + t] = 1.0 }
        if (d >= cond && traits[t] and (HAS_SASH or HAS_STURDY) != 0 && cond >= 1.0 - EPS && u.oneHit[mv]) {
            val sash = foe.sash && s[GONE + t] == 0.0
            if (sash || foe.sturdy && !u.mold) { d = cond - 1.0 / foe.maxHp; if (sash) s[GONE + t] = 1.0 }
        }
        if (berries[pair(i, mv, t)] != 1.0 && p >= LIKELY) s[GONE + t] = 1.0
        harm(s, t, d, p)
        if (words != null) tellLoss(s, t, before, alive, words)
        if (bits and SIDE_EFFECT != 0 && s[ALIVE + t] > EPS) {
            if (p >= LIKELY) u.drops[mv][t]?.let { change(s, t, it) }
            if (u.ails[mv][t] != 0) inflict(s, t, u.ails[mv][t], p, words)
        }
        if (traits[t] and REACTS != 0 && p >= LIKELY) react(s, i, mv, t, bits)
        val back = awake * lands
        if (bits and TOUCHES != 0 && traits[t] and HAS_THORNS != 0) harm(s, i, foe.thorns, back)
        // Recoil and drain follow the HP taken, not the damage rolled.
        if (bits and PAYS != 0) {
            val taken = smaller(d, cond) * alive * foe.maxHp / u.maxHp
            if (u.drain[mv] > 0) heal(s, i, u.drain[mv] * taken * back)
            if (u.recoil[mv] > 0) harm(s, i, u.recoil[mv] * taken, back)
        }
        return p
    }

    /** What a hit that landed sets off on [t] while it stands: its Weakness Policy, Justified, then a Knock Off takes a one-use item. */
    private fun react(s: DoubleArray, i: Int, mv: Int, t: Int, bits: Int) {
        val traits = traits[t]
        if (s[ALIVE + t] > EPS) {
            if (traits and HAS_POLICY != 0 && s[GONE + t] == 0.0 && weak[pair(i, mv, t)]) { s[GONE + t] = 1.0; change(s, t, policyRaise[t]) }
            if (traits and HAS_JUSTIFIED != 0 && bits and IS_DARK != 0) change(s, t, JUSTIFIED_RAISE)
        }
        if (bits and KNOCKS != 0 && traits and LOSES_ITEM != 0 && s[GONE + t] == 0.0) { s[GONE + t] = 1.0; stale = true }
    }

    // --- Choosing --------------------------------------------------------------------------------------------------------------------

    /** Every action worth trying this turn per place, and the attacks alone. Both sides choose from the same state, so once a turn is enough. */
    private val all = Array(4) { IntArray(16) }
    private val allCounts = IntArray(4)
    private val attacksOnly = Array(4) { IntArray(16) }
    private val attackCounts = IntArray(4)
    private val trial = DoubleArray(STATE)
    private val tryActs = IntArray(4)
    /** Each side's own best plain attacks this turn, before a Follow Me is read into them. */
    private val plainOwn = IntArray(4)
    private val followActs = IntArray(4)
    private var bestScore = 0.0
    /** The turn being chosen for, from 1. */
    private var now = 1

    /** Three turns with both sides choosing; [log] gets a line per turn. */
    fun playOut(s: DoubleArray, log: MutableList<String>?) {
        val plain = IntArray(4)
        val first = IntArray(4)
        val acts = IntArray(4)
        repeat(PAIR_TURNS) { n ->
            if (over(s)) return
            val after = PAIR_TURNS - 1 - n
            now = n + 1
            for (i in 0..3) list(s, i)
            for (side in 0..1) plainAttacks(s, side, plain)
            plain.copyInto(plainOwn)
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

    /** A side has nothing left. */
    private fun over(s: DoubleArray) = s[ALIVE] + s[ALIVE + 1] <= EPS || s[ALIVE + 2] + s[ALIVE + 3] <= EPS

    private fun isDisrupt(i: Int, code: Int) = code >= 0 && units[i]!!.play[moveOf(code)].let { it == Play.TAUNT || it == Play.ENCORE }
    private fun isProtect(i: Int, code: Int) = code >= 0 && bitsOf(i, moveOf(code)) and IS_PROTECT != 0
    private fun hasDisrupt(side: Int) = (0..1).any { k -> val i = side * 2 + k; (0 until allCounts[i]).any { isDisrupt(i, all[i][it]) } }

    /** [side]'s best joint attacks this turn if the foes only stood there, into [out]. */
    private fun plainAttacks(s: DoubleArray, side: Int, out: IntArray) {
        val a = side * 2
        for (t in 0..1) { val f = (a xor 2) + t; tryActs[f] = if (units[f]?.attacker == true) SOME_ATTACK else IDLE }
        joint(s, side, 0, out, attacksOnly, attackCounts)
    }

    /** [side]'s best joint action against [foeActs], into [out]; true when it could Taunt or Encore. */
    private fun choose(s: DoubleArray, side: Int, foeActs: IntArray, after: Int, out: IntArray): Boolean {
        val a = side * 2
        for (t in 0..1) tryActs[(a xor 2) + t] = foeActs[(a xor 2) + t]
        joint(s, side, after, out, all, allCounts)
        return hasDisrupt(side)
    }

    private fun joint(s: DoubleArray, side: Int, after: Int, out: IntArray, options: Array<IntArray>, counts: IntArray) {
        val a = side * 2
        bestScore = Double.NEGATIVE_INFINITY
        // The plain attacks set a mark first: a look-ahead that can't reach it any more stops early, and the choice stays the same.
        var mark = Double.NEGATIVE_INFINITY
        if (after > 0) {
            tryActs[a] = plainOwn[a]
            tryActs[a + 1] = plainOwn[a + 1]
            mark = look(s, side, after, 0.0, mark)
        }
        for (x in 0 until counts[a]) for (y in 0 until counts[a + 1]) {
            tryActs[a] = options[a][x]
            tryActs[a + 1] = options[a + 1][y]
            val protects = (if (isProtect(a, tryActs[a])) 1 else 0) + if (isProtect(a + 1, tryActs[a + 1])) 1 else 0
            // Both protecting is a turn handed over, and Helping Hand or Coaching needs a partner that attacks.
            if (protects == 2 || !helps(a, tryActs[a], tryActs[a + 1]) || !helps(a + 1, tryActs[a + 1], tryActs[a])) continue
            val v = look(s, side, after, PROTECT_COST * protects, larger(mark, bestScore))
            // Options run by move id, then target, so an equal later one never replaces an earlier one.
            if (v > bestScore + EPS) { bestScore = v; out[a] = tryActs[a]; out[a + 1] = tryActs[a + 1] }
        }
    }

    /** [side]'s score for [tryActs] on [s] with [after] more turns of plain attacks, less [cost]; far below [mark] once it can't reach it. */
    private fun look(s: DoubleArray, side: Int, after: Int, cost: Double, mark: Double): Double {
        System.arraycopy(s, 0, trial, 0, STATE)
        turn(trial, tryActs)
        for (n in 0 until after) {
            if (over(trial)) break
            if (most(trial, side) - cost < mark - 2 * EPS) return Double.NEGATIVE_INFINITY
            for (i in 0..3) followActs[i] = follow(trial, i)
            turn(trial, followActs)
        }
        return score(trial, side) - cost
    }

    /** The most [score] can still reach for [side]: both foes gone, nothing more lost, everything healed that can be, and first to move. */
    private fun most(s: DoubleArray, side: Int): Double {
        var v = 4 * SPEED_CONTROL_VALUE
        for (i in side * 2..side * 2 + 1) if (s[ALIVE + i] > 0) v += STANDING * s[ALIVE + i] + if (units[i]!!.heals) s[ALIVE + i] else s[HP + i]
        return v
    }

    private fun helps(i: Int, code: Int, partner: Int): Boolean {
        if (code < 0 || bitsOf(i, moveOf(code)) and NEEDS_PARTNER == 0) return true
        return partner >= 0 && bitsOf(i xor 1, moveOf(partner)) and IS_ATTACK != 0
    }

    /** Fills [all] and [attacksOnly] for place [i], [IDLE] where there is nothing. */
    private fun list(s: DoubleArray, i: Int) {
        allCounts[i] = 0
        attackCounts[i] = 0
        val u = units[i]
        if (u != null && s[ALIVE + i] > EPS && s[RECHARGE + i] == 0.0) for (mv in u.order) {
            if (!allowed(s, i, u, mv)) continue
            if (u.gift[mv] && giftOpen(s, i, u, mv)) add(i, codeOf(mv, i xor 1))
            when (u.play[mv]) {
                Play.ATTACK -> if (u.spread[mv]) attack(i, codeOf(mv, -1)) else for (t in u.foe0..u.foe0 + 1) if (s[ALIVE + t] > EPS && !beaten(s, i, u, mv, t)) attack(i, codeOf(mv, t))
                Play.NONE -> Unit
                else -> when (u.play[mv]) {
                    Play.FAKE_OUT -> for (t in u.foe0..u.foe0 + 1) if (s[ALIVE + t] > EPS && damage(s, i, mv, t, false) > 0) add(i, codeOf(mv, t))
                    Play.TAUNT, Play.ENCORE -> for (t in u.foe0..u.foe0 + 1) {
                        val ready = if (u.play[mv] == Play.TAUNT) s[TAUNTED + t] == 0.0 && units[t]?.hasStatus == true else s[LAST + t] > 0 && s[STUCK + t] == 0.0
                        if (s[ALIVE + t] > EPS && ready && !u.statusStops[mv][t]) add(i, codeOf(mv, t))
                    }
                    Play.TAILWIND -> if (s[WIND + (i shr 1)] == 0.0) add(i, codeOf(mv, -1))
                    Play.REFLECT -> if (s[REFLECTED + (i shr 1)] == 0.0) add(i, codeOf(mv, -1))
                    Play.LIGHT_SCREEN, Play.VEIL -> if (s[LIT + (i shr 1)] == 0.0) add(i, codeOf(mv, -1))
                    Play.REDIRECT -> if (s[ALIVE + (i xor 1)] > EPS) add(i, codeOf(mv, -1))
                    Play.HELPING_HAND -> if (s[ALIVE + (i xor 1)] > EPS) add(i, codeOf(mv, -1))
                    Play.WIDE_GUARD -> if (threatens(s, u) { it.wide }) add(i, codeOf(mv, -1))
                    Play.QUICK_GUARD -> if (threatens(s, u) { it.quick }) add(i, codeOf(mv, -1))
                    // Beat Up is only ever aimed at a Justified partner that isn't at the most Attack already.
                    Play.BEAT_UP -> if (u.beatUp > 0 && s[ALIVE + (i xor 1)] > EPS && s[STAGE + (i xor 1)] < STAGES / 2) add(i, codeOf(mv, -1))
                    // A raise pays from the next turn, or this one when the partner gets it.
                    Play.SETUP -> if (if (u.moves[mv].id == COACHING) s[ALIVE + (i xor 1)] > EPS else now < PAIR_TURNS) add(i, codeOf(mv, -1))
                    Play.HEAL -> if (s[HP + i] < s[ALIVE + i] - EPS) add(i, codeOf(mv, -1))
                    Play.STATUS, Play.DROP -> for (t in u.foe0..u.foe0 + 1) {
                        val open = u.play[mv] == Play.DROP || s[BURN + t] + s[PARA + t] + s[SLEEP + t] < LIKELY
                        if (s[ALIVE + t] > EPS && open && !u.statusStops[mv][t]) add(i, codeOf(mv, t))
                    }
                    Play.PROTECT -> if (s[PROTECTED + i] == 0.0 && now <= PROTECT_LAST_TURN) add(i, codeOf(mv, -1))
                    else -> add(i, codeOf(mv, -1))
                }
            }
        }
        // Nothing to do, or only a Protect: standing there is a choice too.
        if (allCounts[i] == 0 || allCounts[i] == 1 && isProtect(i, all[i][0])) add(i, IDLE)
        if (attackCounts[i] == 0) attacksOnly[i][attackCounts[i]++] = IDLE
    }

    /** The partner still gains from [mv]: it stands, its Weakness Policy is there, or its stages have room. */
    private fun giftOpen(s: DoubleArray, i: Int, u: Mon, mv: Int): Boolean {
        val p = i xor 1
        if (s[ALIVE + p] <= EPS || now >= PAIR_TURNS) return false
        if (u.play[mv] == Play.ATTACK && u.drops[mv][p] == null && traits[p] and HAS_POLICY != 0) return s[GONE + p] == 0.0
        return s[STAGE + p] < STAGES / 2 && s[STAGE + 4 + p] < STAGES / 2
    }

    /** A foe of [u] that still stands has a move [which] picks. */
    private inline fun threatens(s: DoubleArray, u: Mon, which: (Mon) -> BooleanArray): Boolean =
        (u.foe0..u.foe0 + 1).any { t -> s[ALIVE + t] > EPS && which(units[t]!!).any { it } }

    private fun add(i: Int, code: Int) { all[i][allCounts[i]++] = code }
    private fun attack(i: Int, code: Int) { add(i, code); attacksOnly[i][attackCounts[i]++] = code }

    /** [mv] can be picked at all: not Taunted, not stuck with another move, a first-turn move only on turn 1. */
    private fun allowed(s: DoubleArray, i: Int, u: Mon, mv: Int): Boolean {
        if (s[STUCK + i] > 0 && s[STUCK + i].toInt() - 1 != mv) return false
        if (stoppedByTaunt(s, i, mv)) return false
        val bits = bitsOf(i, mv)
        if (bits and FIRST_TURN != 0 && s[TURN] != 1.0) return false
        if (bits and POWER_HERB != 0 && s[GONE + i] > 0) return false
        return !(u.locks && u.play[mv] == Play.PROTECT)
    }

    /** Another single-target attack does everything [mv] does to [t] at least as well, so trying both is a waste. */
    private fun beaten(s: DoubleArray, i: Int, u: Mon, mv: Int, t: Int): Boolean {
        val d = damage(s, i, mv, t, false)
        if (d <= 0) return true
        if (u.sideEffect[mv]) return false
        for (o in u.moves.indices) {
            if (o == mv || u.play[o] != Play.ATTACK || u.spread[o] || u.sucker[o] || u.recharges[o] || !allowed(s, i, u, o)) continue
            val e = damage(s, i, o, t, false)
            if (e < d || accuracy(i, o, t) < accuracy(i, mv, t) || u.prio[o] < u.prio[mv] || u.burden[o] > u.burden[mv]) continue
            if (e > d || accuracy(i, o, t) > accuracy(i, mv, t) || u.prio[o] > u.prio[mv] || u.burden[o] < u.burden[mv] || u.moves[o].id < u.moves[mv].id) return true
        }
        return false
    }

    /** A quick plain attack for the look-ahead: the most expected damage, a KO worth half a Pokémon more. */
    private fun follow(s: DoubleArray, i: Int): Int {
        if (s[ALIVE + i] <= EPS) return IDLE
        val foe0 = (i and 2) xor 2
        val foe1 = foe0 + 1
        val stuck = s[STUCK + i].toInt() - 1
        val quiet0 = quiet(s, i, foe0)
        val quiet1 = quiet(s, i, foe1)
        var best = 0.0
        var code = IDLE
        for (mv in steady[i]) {
            val bits = bitsOf(i, mv)
            if (stuck >= 0 && stuck != mv || bits and POWER_HERB != 0 && s[GONE + i] > 0) continue
            if (bits and SPREAD != 0) {
                val multi = s[ALIVE + foe0] > EPS && s[ALIVE + foe1] > EPS || bits and HITS_PARTNER != 0 && s[ALIVE + (i xor 1)] > EPS
                var g = gain(s, i, mv, foe0, bits, multi, quiet0) + gain(s, i, mv, foe1, bits, multi, quiet1)
                if (bits and HITS_PARTNER != 0) g -= gain(s, i, mv, i xor 1, bits, multi, false)
                if (g > best + EPS) { best = g; code = codeOf(mv, -1) }
            } else {
                val g = gain(s, i, mv, foe0, bits, false, quiet0)
                if (g > best + EPS) { best = g; code = codeOf(mv, foe0) }
                val h = gain(s, i, mv, foe1, bits, false, quiet1)
                if (h > best + EPS) { best = h; code = codeOf(mv, foe1) }
            }
        }
        return code
    }

    /** Nothing in the battle so far changes what [i] does to [t], beyond the rows: no stages, burn, eaten Berry or Friend Guard. */
    private fun quiet(s: DoubleArray, i: Int, t: Int): Boolean =
        s[STAGE + i] == 0.0 && s[STAGE + 4 + i] == 0.0 && s[STAGE + 8 + i] == 0.0 && s[STAGE + t] == 0.0 && s[STAGE + 8 + t] == 0.0 && s[STAGE + 12 + t] == 0.0 &&
            s[BURN + i] == 0.0 && s[HELPED + i] == 0.0 && s[GONE + t] == 0.0 && traits[t] and FRIEND_GUARDED == 0

    private fun gain(s: DoubleArray, i: Int, mv: Int, t: Int, bits: Int, multi: Boolean, quiet: Boolean): Double {
        val alive = s[ALIVE + t]
        if (alive <= EPS) return 0.0
        val at = pair(i, mv, t)
        val d = if (quiet && bits and (HP_POWERED_BIT or STEELED) == 0) shares[at * 8 + rowOf(s, t, bits, multi)] else damage(s, i, mv, t, multi, bits)
        if (d == 0.0) return 0.0
        // d against HP / alive, both times alive.
        val all = d * alive
        return accuracies[at] * if (all >= s[HP + t] - EPS) s[HP + t] + alive * LIKELY else all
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

}
