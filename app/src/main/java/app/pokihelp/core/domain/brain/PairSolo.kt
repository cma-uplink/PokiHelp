package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.FIRST_TURN_MOVES
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.MOLD_BREAKERS
import app.pokihelp.core.domain.damage.NEEDS_FOE_ATTACK
import app.pokihelp.core.domain.damage.QUICK_GUARD
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.WIDE_GUARD
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.choiceLocked
import app.pokihelp.core.domain.damage.defenseStat
import app.pokihelp.core.domain.damage.effectivePriority
import app.pokihelp.core.domain.damage.ignoresRedirection
import app.pokihelp.core.domain.damage.isGrounded
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.core.domain.damage.quickGuardBlocks
import app.pokihelp.core.domain.damage.resolveMove
import app.pokihelp.core.domain.damage.stageMultiplier
import app.pokihelp.core.domain.damage.wideGuardBlocks
import app.pokihelp.core.domain.pro.live.charges
import app.pokihelp.core.domain.pro.prep.takesSandChip

/** The job a move does in a [PairFight]; [NONE]: the model doesn't play it (Yawn, Perish Song, Substitute). */
internal enum class Play {
    ATTACK, FAKE_OUT, PROTECT, REDIRECT, TAILWIND, TRICK_ROOM, REFLECT, LIGHT_SCREEN, VEIL, TAUNT, ENCORE,
    HELPING_HAND, WIDE_GUARD, QUICK_GUARD, STATUS, DROP, SETUP, HEAL, BEAT_UP, NONE,
}

/** Burn, sand, Leftovers and Grassy Terrain, each turn. */
internal const val SIXTEENTH = 1.0 / 16
/** Contact moves of these abilities hit through Protect for a quarter of their damage. */
private val THROUGH_PROTECT = setOf("unseenfist", "piercingdrill")
/** Their power falls with the user's HP. */
private val HP_POWERED = setOf("eruption", "waterspout", "dragonenergy", FINAL_GAMBIT)
private const val LIFE_ORB_COST = 1.0 / 10

/** What a Pokémon and its moves are whoever else is out: worked out once per build and field ([PairTable.solo]). Arrays run along its moves. */
internal class PairSolo(private val me: Member, private val weather: Weather, terrain: Terrain) {
    private val field = Field(true, weather, terrain)
    val moves: List<Move> = me.moves.take(MOVES_PER_SLOT)
    val mold = me.ability in MOLD_BREAKERS
    val grounded = isGrounded(me.defender, me.ability, me.slot.item)
    private val seed = TERRAIN_SEEDS[me.slot.item]?.takeIf { it == terrainKind(terrain) }
    /** The Seed's +1 is on Defense (Electric, Grassy) or Sp. Def (Psychic, Misty). */
    val seedDef = seed != null && (seed == FieldKind.ELECTRIC || seed == FieldKind.GRASSY)
    val seeded = seed != null
    fun guarded(stat: Stat): Double = if (seed != null && (stat == Stat.DEF) == seedDef) 1.0 / stageMultiplier(1) else 1.0
    /** Stages the move leaves on its user (Coaching: see [PairFight]); null for none. */
    val own = Array(moves.size) { ownStages(moves[it], me.ability) }
    /** Its type once the user's ability has changed it, for Lightning Rod and Storm Drain. */
    val type = Array(moves.size) { AbilityEffects.typeAfterAbility(me.ability, resolveMove(moves[it], me.attacker, me.defender, field)) }
    val play = Array(moves.size) { playOf(moves[it]) }
    val attacks = BooleanArray(moves.size) { play[it] == Play.ATTACK }
    val prio = IntArray(moves.size) { effectivePriority(moves[it], me.ability, 100.0, terrain, grounded) }
    /** Priority once hurt (Gale Wings is gone). */
    val prioHurt = IntArray(moves.size) { effectivePriority(moves[it], me.ability, 50.0, terrain, grounded) }
    private val target = Array(moves.size) { t -> resolveMove(moves[t], me.attacker, me.defender, field).target }
    /** Intimidate changes what one of its attacks does. */
    val feelsIntimidate = me.damaging.any { m -> offenseStat(m).let { (me.attacker.boosts[it] ?: 0) != (me.attackerIntimidated.boosts[it] ?: 0) } }
    val spread = BooleanArray(moves.size) { attacks[it] && (target[it] == "allAdjacentFoes" || target[it] == "allAdjacent") }
    val hitsPartner = BooleanArray(moves.size) { attacks[it] && target[it] == "allAdjacent" }
    val sucker = BooleanArray(moves.size) { moves[it].id in NEEDS_FOE_ATTACK }
    val firstTurn = BooleanArray(moves.size) { moves[it].id in FIRST_TURN_MOVES }
    val physical = BooleanArray(moves.size) { moves[it].category == "Physical" }
    /** The stat it hits with, by [STAGED], and whose: the target's for Foul Play. */
    val scale = IntArray(moves.size) { STAGED.indexOf(offenseStat(moves[it])) }
    val foul = BooleanArray(moves.size) { moves[it].id in TARGET_ATTACK }
    val hitsDef = BooleanArray(moves.size) { defenseStat(moves[it]) == Stat.DEF }
    val crits = BooleanArray(moves.size) { moves[it].willCrit }
    val unaware = me.ability == "unaware"
    val hpPowered = BooleanArray(moves.size) { moves[it].id in HP_POWERED }
    val recharges = BooleanArray(moves.size) { moves[it].id in RECHARGE_MOVES }
    val powerHerb = BooleanArray(moves.size) { moves[it].has("charge") && me.slot.item == "powerherb" && charges(moves[it], weather, null, me.ability) }
    val pierces = BooleanArray(moves.size) { me.ability in THROUGH_PROTECT && moves[it].has("contact") }
    val raisesFirst = BooleanArray(moves.size) { moves[it].id in RAISES_FIRST }
    // What its own moves and the foes' items take off or give back, in shares of its HP.
    /** Magic Guard: only hits hurt it. */
    val proof = me.ability == "magicguard"
    val recoil = DoubleArray(moves.size) { recoilOf(moves[it], me.ability) }
    val drain = DoubleArray(moves.size) { drainOf(moves[it]) }
    val cost = DoubleArray(moves.size) { if (moves[it].id in SELF_KO_MOVES) 1.0 else if (proof) 0.0 else HP_COST[moves[it].id] ?: 0.0 }
    /** Its user faints. */
    val selfKo = BooleanArray(moves.size) { moves[it].id in SELF_KO_MOVES }
    /** Its user only faints when it hits. */
    val gambit = BooleanArray(moves.size) { moves[it].id == FINAL_GAMBIT }
    val steel = BooleanArray(moves.size) { attacks[it] && type[it] == "Steel" }
    val dark = BooleanArray(moves.size) { type[it] == "Dark" }
    val orb = DoubleArray(moves.size) { if (me.slot.item == "lifeorb" && !proof && !(me.ability == "sheerforce" && moves[it].secondary)) LIFE_ORB_COST else 0.0 }
    val touches = BooleanArray(moves.size) { moves[it].has("contact") && me.ability != "longreach" && !proof }
    /** Rough Skin and Rocky Helmet: what touching it costs a foe. */
    val thorns = (if (me.ability == "roughskin" || me.ability == "ironbarbs") 1.0 / 8 else 0.0) + if (me.slot.item == "rockyhelmet") 1.0 / 6 else 0.0
    val sandy = weather == Weather.SAND && takesSandChip(me.defender)
    val mends = (if (me.slot.item == "leftovers") SIXTEENTH else 0.0) + if (terrain == Terrain.GRASSY && grounded) SIXTEENTH else 0.0
    val lum = me.slot.item == "lumberry"
    val whiteHerb = me.slot.item == "whiteherb"
    val guts = me.ability == "guts"
    /** What a move leaves its user with, so a cheaper move of the same strength isn't thrown out. */
    val burden = DoubleArray(moves.size) { recoil[it] - drain[it] + cost[it] - 0.5 * (own[it]?.sum() ?: 0) }

    /** Wide Guard and Quick Guard stop these. */
    val wide = BooleanArray(moves.size) { wideGuardBlocks(moves[it].copy(target = target[it])) }
    val quick = BooleanArray(moves.size) { quickGuardBlocks(moves[it], prio[it]) }

    val free = BooleanArray(moves.size) { ignoresRedirection(moves[it], me.ability) }
    /** Moves by id, so ties always break the same way. */
    val order: IntArray = moves.indices.sortedBy { moves[it].id }.toIntArray()
    val locks = choiceLocked(me.slot.item) || me.ability == "gorillatactics"
    val hasStatus = moves.any { it.category == "Status" }
    val attacker = attacks.any { it }
    val maxHp = me.stats.hp.toDouble()
    val sash = me.slot.item == "focussash"
    val sturdy = me.ability == "sturdy"
    val disguise = me.ability == "disguise"
    val friendGuard = me.ability == "friendguard"

    private fun playOf(move: Move): Play = when {
        move.id == FAKE_OUT -> Play.FAKE_OUT
        move.id == BEAT_UP -> Play.BEAT_UP
        move.category != "Status" -> when {
            move !in me.damaging && move.id != FINAL_GAMBIT || charges(move, weather, me.slot.item, me.ability) -> Play.NONE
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
        move.id == "helpinghand" -> Play.HELPING_HAND
        move.id == WIDE_GUARD -> Play.WIDE_GUARD
        move.id == QUICK_GUARD -> Play.QUICK_GUARD
        move.id in STATUS_GIVEN -> Play.STATUS
        move.id in FOE_DROPS -> Play.DROP
        move.id == COACHING || setsUp(move) -> Play.SETUP
        move.id in HALF_HEAL -> Play.HEAL
        else -> Play.NONE
    }

    private fun terrainKind(t: Terrain): FieldKind? = when (t) {
        Terrain.ELECTRIC -> FieldKind.ELECTRIC
        Terrain.GRASSY -> FieldKind.GRASSY
        Terrain.PSYCHIC -> FieldKind.PSYCHIC
        Terrain.MISTY -> FieldKind.MISTY
        Terrain.NONE -> null
    }
}
