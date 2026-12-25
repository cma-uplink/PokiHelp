package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.DEF_AS_ATTACK
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.feature.teams.abilityIds

/** The attack stat a Pokémon's set runs on: its better one, or both when the two are close ([MIXED_RATIO]). */
enum class AttackSide { PHYSICAL, SPECIAL, BOTH }

/** The better attack must beat the other by this factor to set the side; under it the stats are close and a mixed set may fit. */
internal const val MIXED_RATIO = 1.1
/** A move players run on at least this share of sets has earned its place, even off the Pokémon's side (Snarl on Incineroar). */
internal const val USAGE_JUSTIFIES = 0.15
/** With usage, players who run Protect on fewer than this share of sets play the Pokémon without it (Incineroar pivots out). */
internal const val PROTECT_SKIP_SHARE = 0.25
/** Attacks that are neither same-type nor a job (speed control, a stat drop, a pivot): at most this many. */
internal const val MAX_COVERAGE = 2
/** Average base HP and defences at least this share of the better attack: a frame built for support, which may carry more status moves. */
internal const val SUPPORT_BULK = 0.85
/** Body Press fits when base Defense is at least this share of the better attack. */
private const val BODY_PRESS_DEF = 0.9

internal val CHOICE_ITEMS = setOf("choicescarf", "choiceband", "choicespecs")
internal const val ASSAULT_VEST = "assaultvest"

/**
 * What makes a set sensible for one Pokémon on one team (Fit team and Check gaps, owner 2026-12-25): moves from its learnset, its
 * better attack stat ([side]; no mixed set unless the stats are close or players run the move), same-type attacks first and at most
 * [MAX_COVERAGE] others, Protect unless the item or the role says otherwise, status moves only as many as its frame suits, the
 * team's speed [plan] (Trick Room: a −Speed nature and no Speed points; a fast plan: no −Speed nature) and no weather that fights
 * the team's [weather]. [problems] names every rule a set breaks; an empty set means it is sensible.
 */
internal class FitRules(
    private val data: GameData, private val doubles: Boolean, private val species: Species, private val form: Species, private val ability: String?,
    val plan: SpeedPlan, private val weather: FieldKind?, usage: SlotUsage?,
) {
    private val base = form.baseStats
    private val atk = if (ability == "hugepower" || ability == "purepower") base.atk * 2 else base.atk
    val side: AttackSide = when {
        atk >= base.spa * MIXED_RATIO -> AttackSide.PHYSICAL
        base.spa >= atk * MIXED_RATIO -> AttackSide.SPECIAL
        else -> AttackSide.BOTH
    }
    private val shares: Map<String, Double> = usage?.moves?.associate { it.first.id to it.second }.orEmpty()
    /** Its frame suits support, or players run two status moves besides Protect in its top four. */
    val support: Boolean = (base.hp + base.def + base.spd) / 3.0 >= SUPPORT_BULK * maxOf(atk, base.spa) ||
        (usage?.moves?.take(MOVES_PER_SLOT)?.count { it.first.category == "Status" && it.first.id !in PROTECT_MOVES } ?: 0) >= 2
    val statusLimit = if (support) 3 else 1
    private val protectSkipped = shares.isNotEmpty() && PROTECT_MOVES.sumOf { shares[it] ?: 0.0 } < PROTECT_SKIP_SHARE
    private val canProtect = doubles && PROTECT_MOVES.any { it in species.learnset }
    private val stabOnSide = species.learnset.any { id -> data.movesById[id]?.let { isAttack(it) && stab(it) && onSide(it) } == true }
    /** Slow enough that Trick Room wants it slower still (under [TRICK_ROOM_TOO_FAST]). */
    val trickRoomMember: Boolean get() = (plan == SpeedPlan.TRICK_ROOM) && base.spe < TRICK_ROOM_TOO_FAST

    fun isAttack(m: Move) = m.category != "Status" && m.id != FAKE_OUT && (m.power > 0 || m.id in VARIABLE_POWER)
    /** Same type as the Pokémon once its ability has acted (Pixilate's Hyper Voice is Fairy). */
    fun stab(m: Move) = AbilityEffects.typeAfterAbility(ability, m) in form.types
    /** An attack that is a job, not coverage: speed control, a stat drop or a pivot. */
    fun job(m: Move) = MoveKinds.of(m).any { it == MoveKind.SPEED_CONTROL || it == MoveKind.STAT_DROP || it == MoveKind.PIVOT }

    /** On its side: status moves, Fake Out and Foul Play fit any Pokémon; Body Press needs the Defense. */
    fun onSide(m: Move): Boolean = when {
        m.category == "Status" || m.id == FAKE_OUT || m.id in TARGET_ATTACK -> true
        m.id in DEF_AS_ATTACK -> side != AttackSide.SPECIAL && base.def >= maxOf(atk, base.spa) * BODY_PRESS_DEF
        side == AttackSide.BOTH -> true
        side == AttackSide.PHYSICAL -> m.category == "Physical"
        else -> m.category == "Special"
    }

    /** Off its side, a move still fits when players run it, or as speed control outside Trick Room. */
    private fun justified(m: Move) = (shares[m.id] ?: 0.0) >= USAGE_JUSTIFIES || plan != SpeedPlan.TRICK_ROOM && MoveKind.SPEED_CONTROL in MoveKinds.of(m)

    private fun setupFits(m: Move) = when (m.id) {
        in PHYSICAL_SETUP -> side != AttackSide.SPECIAL
        in SPECIAL_SETUP -> side != AttackSide.PHYSICAL
        else -> true
    }

    private fun rivalWeather(m: Move) = FIELD_SETTER_MOVES[m.id]?.let { it.weather && weather != null && it != weather } == true

    /** Tailwind under Trick Room; Trick Room on a fast team from a Pokémon too fast to use it as a second mode. */
    private fun planClash(m: Move) = when (m.id) {
        "tailwind" -> plan == SpeedPlan.TRICK_ROOM
        "trickroom" -> plan.fastMode && base.spe > SLOW_BASE_SPEED
        else -> false
    }

    /** A move that charges a turn or hurts its user ([AWKWARD_MOVES]) fits only when players run it, or a charge move in its own weather. */
    private fun awkwardOk(m: Move) = m.id !in AWKWARD_MOVES || (shares[m.id] ?: 0.0) >= USAGE_JUSTIFIES || WEATHER_CHARGE_MOVES[m.id]?.let { it == weather } == true

    /** One move on its own: learnable, no recharge, on its side or justified, setup on its side, not awkward, no weather fight, no plan clash. */
    fun moveAllowed(m: Move): Boolean =
        m.id in species.learnset && m.id !in RECHARGE_MOVES && (onSide(m) || justified(m)) && setupFits(m) && awkwardOk(m) && !rivalWeather(m) && !planClash(m)

    /**
     * With close attack stats either side fits, but one set still uses one: attacks of both kinds mix only when every attack of the
     * smaller kind is justified (players run it, or speed control outside Trick Room). [mixedOut] names the ones that must go.
     */
    private fun mixed(attacks: List<Move>): Boolean = mixedOut(attacks).isNotEmpty()

    /** The attacks of the weaker stat's kind that nothing justifies; empty when the set is not mixed. */
    fun mixedOut(attacks: List<Move>): List<Move> {
        val phys = attacks.filter { it.category == "Physical" && it.id !in TARGET_ATTACK } // Body Press counts: a physical hit
        val spec = attacks.filter { it.category == "Special" }
        if (phys.isEmpty() || spec.isEmpty()) return emptyList()
        return (if (atk >= base.spa) spec else phys).filterNot(::justified)
    }

    /** An ability that sets a weather other than the team's own fights it. */
    fun abilityAllowed(id: String) = FIELD_SETTER_ABILITIES[id]?.let { !(it.weather && weather != null && it != weather) } ?: true

    /** The speed plan's nature and Speed points; a Trick Room setter never takes +Speed. */
    fun speedOk(nature: Nature, sp: Stats, moveIds: Collection<String>): Boolean {
        if ("trickroom" in moveIds && nature.plus == Stat.SPE) return false
        return when {
            trickRoomMember -> nature.minus == Stat.SPE && sp.spe == 0
            plan.fastMode -> nature.minus != Stat.SPE
            else -> true
        }
    }

    /** A nature that lowers the attack the set uses, or raises the one it doesn't, wastes itself. */
    fun natureFits(nature: Nature, attacks: List<Move>): Boolean {
        val phys = attacks.count { usesAttack(it) }
        val spec = attacks.count { it.category == "Special" }
        if (phys > 0 && spec == 0 && (nature.minus == Stat.ATK || nature.plus == Stat.SPA)) return false
        if (spec > 0 && phys == 0 && (nature.minus == Stat.SPA || nature.plus == Stat.ATK)) return false
        return true
    }

    /** Every rule [slot] breaks; empty when the set is sensible. */
    fun problems(slot: TeamSlot): Set<String> = buildSet {
        val ids = slot.moves.filterNotNull()
        val moves = ids.mapNotNull(data.movesById::get)
        if (ids.size != ids.distinct().size || moves.size != ids.size || moves.any { it.id !in species.learnset }) add(BREAK_LEARN)
        val attacks = moves.filter(::isAttack)
        if (moves.any { !moveAllowed(it) } || mixed(attacks)) add(BREAK_MOVE)
        if (attacks.count { !stab(it) && !job(it) } > MAX_COVERAGE) add(BREAK_COVERAGE)
        if (stabOnSide && attacks.none { stab(it) && onSide(it) }) add(BREAK_STAB)
        if (moves.count { it.category == "Status" && it.id !in PROTECT_MOVES } > statusLimit) add(BREAK_STATUS)
        if (attacks.size < (if (support) 1 else 2)) add(BREAK_ATTACKS)
        if (ids.size < MOVES_PER_SLOT) add(BREAK_FULL)
        val locked = slot.item in CHOICE_ITEMS || slot.item == ASSAULT_VEST
        if (locked && moves.any { it.category == "Status" }) add(BREAK_ITEM)
        if (needsProtect(slot) && ids.none { it in PROTECT_MOVES }) add(BREAK_PROTECT)
        if (!speedOk(slot.nature, slot.sp, ids)) add(BREAK_SPEED)
        if (!natureFits(slot.nature, attacks)) add(BREAK_NATURE)
        if (slot.ability != null && !form.isMega && !abilityAllowed(slot.ability) && abilityIds(species).any(::abilityAllowed)) add(BREAK_WEATHER)
    }

    /** Protect belongs on the set: Doubles, learnable, no Choice item or Assault Vest, not a Fake Out pivot, and players run it. */
    fun needsProtect(slot: TeamSlot): Boolean {
        val ids = slot.moves.filterNotNull()
        val locked = slot.item in CHOICE_ITEMS || slot.item == ASSAULT_VEST
        return canProtect && !locked && !protectSkipped && !(FAKE_OUT in ids && ids.any { it in PIVOT_MOVES })
    }
}

/** An attack that runs on the user's own Attack (Foul Play and Body Press use other stats). */
internal fun usesAttack(m: Move) = m.category == "Physical" && m.id !in TARGET_ATTACK && m.id !in DEF_AS_ATTACK

internal const val BREAK_LEARN = "learn"
internal const val BREAK_MOVE = "move"
internal const val BREAK_COVERAGE = "coverage"
internal const val BREAK_STAB = "stab"
internal const val BREAK_STATUS = "status"
internal const val BREAK_ATTACKS = "attacks"
internal const val BREAK_FULL = "full"
internal const val BREAK_ITEM = "item"
internal const val BREAK_PROTECT = "protect"
internal const val BREAK_SPEED = "speed"
internal const val BREAK_NATURE = "nature"
internal const val BREAK_WEATHER = "weather"

/** [rules] for slot [index] of [team]: its form, battle ability, the speed plan and weather of the others, and its usage. */
internal fun DefaultTeamBrain.fitRules(team: List<TeamSlot>, index: Int): FitRules? {
    val s = team.getOrNull(index) ?: return null
    val species = s.speciesId?.let(data.speciesById::get) ?: return null
    val form = app.pokihelp.feature.teams.battleSpecies(data, s) ?: return null
    val others = membersOf(team.filterIndexed { i, _ -> i != index })
    return FitRules(data, doubles, species, form, battleAbility(s, form), pickPlan(others), teamWeather(others).firstOrNull { it.weather }, builds.usageOf(s))
}
