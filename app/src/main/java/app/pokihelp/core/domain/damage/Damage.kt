package app.pokihelp.core.domain.damage

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.TypeChart
import kotlinx.serialization.Serializable

enum class Weather { NONE, SUN, RAIN, SAND, SNOW }
enum class Terrain { NONE, GRASSY, ELECTRIC, PSYCHIC, MISTY }

/** Non-volatile status. [TOXIC] (badly poisoned) counts as poison everywhere: the calc does not track turns. */
@Serializable
enum class Status(val label: String) {
    NONE("Healthy"), BURN("Burned"), POISON("Poisoned"), TOXIC("Badly poisoned"), PARALYSIS("Paralyzed"), SLEEP("Asleep"), FREEZE("Frozen");

    /** Poisoned or badly poisoned (Merciless, Toxic Boost, Venoshock, Barb Barrage, Facade). */
    val poisoned: Boolean get() = this == POISON || this == TOXIC
}

data class Battler(
    val types: List<String>,
    val stats: Stats,                        // final level-50 stats (from statsAt50)
    val boosts: Map<Stat, Int> = emptyMap(), // -6..+6, e.g. Intimidate = ATK to -1
    val item: String? = null,                // item id, e.g. "lifeorb", "choiceband", "sitrusberry"
    val status: Status = Status.NONE,
    val grounded: Boolean = true,            // false for Flying types; Levitate, Eelevate and Air Balloon are read from ability and item
    val ability: String? = null,             // ability id; null = none that matters
    val hpPercent: Int = 100,                // current HP, 1..100
    val weightKg: Double = 0.0,
    val itemRemovable: Boolean = true,       // false: the Mega Stone this Pokémon uses (Knock Off gets no bonus)
    val abilityOn: Boolean = false,          // Analytic, Stakeout, Flash Fire or Slow Start switched on by the user
    val alliesFainted: Int = 0,              // Supreme Overlord, Last Respects
    val timesHit: Int = 0,                   // Rage Fist
    val otherRaises: Int = 0,                // Stored Power and Power Trip: raised stages besides [boosts]
    val speed: Int = stats.spe,              // effective Speed (Gyro Ball, Electro Ball)
    val movesLast: Boolean = false,          // Payback, Analytic
    val speciesId: String = "",              // Light Ball (Pikachu), Raging Bull (Tauros forms)
    val flingPower: Int = 0,                 // Fling: the held item's power (0 = no item, Fling fails)
    val hitBefore: Boolean = false,          // a later use: HP is no longer full and a used-up item is gone
    val allyAbility: String? = null,         // Doubles: its partner's ability, where it guards this one (Armor Tail, Queenly Majesty, Dazzling)
    val moveOn: Boolean = false,             // a DOUBLED_MOVES move whose condition holds this turn
    val stockpiles: Int = 0,                 // Spit Up
    val beatUp: List<Int> = emptyList(),     // Beat Up: the power of each hit, one per healthy member (the user's own first)
    val taken: List<Int> = emptyList(),      // RETURN_MOVES: the HP the foe's last hit took this turn by roll; 0 = it did not live or was not hit
    val returns: Int = Int.MAX_VALUE,        // RETURN_MOVES: how many turns in a row it lives that hit
) {
    val burned: Boolean get() = status == Status.BURN
    val curHp: Int get() = if (hpPercent >= 100) stats.hp else maxOf(1, stats.hp * hpPercent / 100)
}

@Serializable
data class Field(
    val doubles: Boolean = true,
    val weather: Weather = Weather.NONE,
    val terrain: Terrain = Terrain.NONE,
    val reflect: Boolean = false,
    val lightScreen: Boolean = false,
    val auroraVeil: Boolean = false,
    val helpingHand: Boolean = false,
    val friendGuard: Boolean = false,
    val crit: Boolean = false,
    val spreadHitsMultiple: Boolean = true, // doubles: does the spread move hit 2+ targets
    // Abilities an ally or the other foe brings: battery, powerspot, steelyspirit (the ally's), fairyaura, darkaura, aurabreak, the four Ruins.
    val fieldAbilities: Set<String> = emptySet(),
)

/** A modifier that changed the result: an ability, item or move id, and what it did ("×1.3", "120 BP"). */
data class Effect(val id: String, val note: String)

data class DamageResult(
    val rolls: List<Int>, // 16 values, rolls 85..100 in order
    val defenderHp: Int,
    val effectiveness: Double, // 0 when the move does nothing (type, ability, item, or a failed move)
    val effects: List<Effect> = emptyList(),
    val blockedBy: String? = null, // ability or item id (or "fails") when that, not the type, stops the move
    val accuracy: Int? = null,     // the move's final accuracy, null = never misses
) {
    val min: Int get() = rolls.min()
    val max: Int get() = rolls.max()
    val minPercent: Double get() = min * 100.0 / defenderHp
    val maxPercent: Double get() = max * 100.0 / defenderHp
}

/** +n = (2+n)/2, -n = 2/(2+n). */
fun stageMultiplier(stage: Int): Double =
    if (stage >= 0) (2 + stage) / 2.0 else 2.0 / (2 - stage)

internal fun applyStage(stat: Int, stage: Int): Int {
    val s = stage.coerceIn(-6, 6)
    return if (s >= 0) stat * (2 + s) / 2 else stat * 2 / (2 - s)
}

/** Showdown's battle.modify: x * mod/4096, rounded half down. */
internal fun modify(x: Int, mod4096: Int): Int = ((x.toLong() * mod4096 + 2047) / 4096).toInt()

/** Showdown's chainModify: folds 4096-based modifiers into one. */
internal fun chain(mods: List<Int>): Int = mods.fold(4096) { c, m -> (c * m + 2048) shr 12 }

internal fun cap(type: String): String {
    // The data spells types this way already: nothing to build then. The calc asks for every hit.
    if (type.isNotEmpty() && type[0] in 'A'..'Z' && (1 until type.length).all { type[it] in 'a'..'z' }) return type
    return type.lowercase().replaceFirstChar { it.uppercase() }
}

/** "×1.3": a 4096-based modifier as the result card shows it. */
internal fun times(mod4096: Int): String = TIMES[mod4096] ?: timesOf(mod4096).also { TIMES[mod4096] = it }

/** A few dozen modifiers exist, and every hit names the ones it used. */
private val TIMES = java.util.concurrent.ConcurrentHashMap<Int, String>()

private fun timesOf(mod4096: Int): String {
    val r = Math.round(mod4096 * 100.0 / 4096) / 100.0
    return "×" + if (r == Math.floor(r)) r.toInt().toString() else r.toString().trimEnd('0')
}

/** Move targets that hit more than one Pokémon (spread moves). */
val SPREAD_TARGETS = setOf("allAdjacent", "allAdjacentFoes")

/** Level 50 (Champions): fixed-damage moves deal this much. */
const val LEVEL = 50

/** What the calc looks up on every hit, built once. */
private val NO_ROLLS = List(16) { 0 }
private val NO_CRIT = setOf("battlearmor", "shellarmor")
private val NORMAL_FIGHTING = setOf("Normal", "Fighting")
private val HITS_GHOSTS = setOf("scrappy", "mindseye")
private val FIRE_PROOF = setOf("flashfire", "wellbakedbody")
private val WATER_PROOF = setOf("dryskin", "stormdrain", "waterabsorb")
private val ELECTRIC_PROOF = setOf("lightningrod", "motordrive", "voltabsorb")
private val FLOATS = setOf("levitate", "eelevate")
private val SUN_CHARGED = setOf("solarbeam", "solarblade")
private val GRASSY_HALVED = setOf("earthquake", "bulldoze")
private val SHEER_EXTRA = setOf("electroshot", "orderup")
private val SAND_TYPES = setOf("Rock", "Ground", "Steel")
private val DOUBLE_ATTACK = setOf("hugepower", "purepower")
private val FIRE_ICE = setOf("Fire", "Ice")
private val SCREEN_BREAKERS = setOf("brickbreak", "psychicfangs", "ragingbull")
private val FULL_HP_GUARDS = setOf("multiscale", "shadowshield")
private val CONTACT_GUARDS = setOf("fluffy", "auraguard")
private val WEAKNESS_GUARDS = setOf("solidrock", "filter", "prismarmor")
private val ANY_STAB = setOf("protean", "libero")

/** [id] is [type]'s own [suffix]: "fireaura", "firegem". */
private fun isTypes(id: String, type: String, suffix: String) = id.length == type.length + suffix.length && id.endsWith(suffix) && id.startsWith(type, ignoreCase = true)

/** Collects the modifiers that apply and, for the result card, what each one was. */
private class Mods(private val effects: MutableList<Effect>?) {
    val list = ArrayList<Int>()
    fun add(mod: Int, id: String? = null) {
        list += mod
        if (id != null) effects?.add(Effect(id, times(mod)))
    }
}

/**
 * Gen 9 damage for one hit, in the order of the Smogon calc's Champions mechanics (calc/src/mechanics/champions.ts), which follows
 * Showdown's champions mod. [hit] is the hit number within the move (Triple Axel's power, a resist berry or Multiscale on the first
 * hit only); [child] is Parental Bond's second strike. Special moves (see SpecialMoves.kt, MoveConditions.kt) pick other stats or
 * change type and power.
 */
fun calcDamage(
    attacker: Battler, defender: Battler, dataMove: Move, rawField: Field, chart: TypeChart, hit: Int = 1, child: Boolean = false,
): DamageResult {
    val effects = if (hit == 1 && !child) ArrayList<Effect>() else null
    // Cloud Nine and Air Lock on either side: the weather has no effect.
    val field = weatherFor(rawField, attacker.ability, defender.ability)
    if (field.weather != rawField.weather) effects?.add(Effect(listOf(attacker.ability, defender.ability).first { it in WEATHER_NEGATE }!!, "cancels weather"))
    val hp = defender.stats.hp
    fun none(eff: Double, blocked: String? = null) = DamageResult(NO_ROLLS, hp, eff, effects.orEmpty(), blocked)
    if (dataMove.category == "Status") return none(0.0)

    var move = resolveMove(dataMove, attacker, defender, field)
    val atkAbility = attacker.ability
    // Mold Breaker ignores the target's breakable abilities (Levitate, Multiscale, Fur Coat...).
    val breaker = atkAbility in MOLD_BREAKERS
    val defAbility = defender.ability?.takeUnless { breaker && it in BREAKABLE }
    if (defAbility != defender.ability) effects?.add(Effect(atkAbility!!, "ignores ${defender.ability}"))
    val defItem = defender.item // after a hit, the caller passes the item that is left (see afterHit)
    val groundedDef = isGrounded(defender, defAbility, defItem)
    val groundedAtk = isGrounded(attacker, atkAbility, attacker.item)
    val megaSol = atkAbility == "megasol"

    val crit = (field.crit || move.willCrit || atkAbility == "merciless" && defender.status.poisoned) &&
        defAbility !in NO_CRIT

    // Type: -ate abilities turn Normal moves (not Weather Ball or Terrain Pulse), Liquid Voice turns sound moves into Water.
    var ate = false
    if (move.id !in NO_TYPE_CHANGE) {
        val ateType = ATE[atkAbility]
        if (ateType != null && cap(move.type) == "Normal") { move = move.copy(type = ateType); ate = true }
        else if (atkAbility == "normalize") { move = move.copy(type = "Normal"); ate = true }
        else if (atkAbility == "liquidvoice" && move.has("sound")) { move = move.copy(type = "Water"); effects?.add(Effect("liquidvoice", "Water")) }
    }
    val type = cap(move.type)
    val attackerTypes = attacker.types.map(::cap)
    val defenderTypes = defender.types.map(::cap)

    var effectiveness = defenderTypes.fold(1.0) { acc, t ->
        acc * when {
            t == "Ghost" && type in NORMAL_FIGHTING && atkAbility in HITS_GHOSTS -> 1.0
            // Showdown: a grounded Flying type (Iron Ball) loses only the Flying immunity; its other type still counts.
            t == "Flying" && type == "Ground" && defItem == "ironball" -> 1.0
            move.id == "freezedry" && t == "Water" -> 2.0
            move.id == "flyingpress" -> (chart[type]?.get(t) ?: 1.0) * (chart["Flying"]?.get(t) ?: 1.0)
            else -> chart[type]?.get(t) ?: 1.0
        }
    }
    if (effectiveness == 0.0) return none(0.0)
    if (move.id == "poltergeist" && defItem == null) return none(0.0, "fails")
    if (move.id == "steelroller" && field.terrain == Terrain.NONE) return none(0.0, "fails")

    // Priority after Gale Wings, Triage and Grassy Glide; Armor Tail and the like on the target or its partner, or Psychic Terrain, stop it.
    val priority = effectivePriority(move, atkAbility, attacker.hpPercent.toDouble(), field.terrain, groundedAtk)
    val allyGuard = if (field.doubles) defender.allyAbility ?: field.fieldAbilities.firstOrNull { it in PRIORITY_BLOCKERS } else null
    val priorityBlock = priorityBlock(move, priority, atkAbility, defender.ability, allyGuard, defender.types, groundedDef, field.terrain)
    // Abilities and items that make the target immune.
    val immuneBy = when {
        type == "Grass" && defAbility == "sapsipper" -> defAbility
        type == "Fire" && defAbility in FIRE_PROOF -> defAbility
        type == "Water" && defAbility in WATER_PROOF -> defAbility
        type == "Electric" && defAbility in ELECTRIC_PROOF -> defAbility
        type == "Ground" && defItem != "ironball" && defAbility in FLOATS -> defAbility
        type == "Ground" && defAbility == "eartheater" -> defAbility
        move.has("bullet") && defAbility == "bulletproof" -> defAbility
        move.has("sound") && defAbility == "soundproof" -> defAbility
        priorityBlock != null && priorityBlock != PSYCHIC_TERRAIN_BLOCK -> priorityBlock
        defAbility == "wonderguard" && effectiveness <= 1.0 -> defAbility
        type == "Ground" && defItem == "airballoon" -> defItem
        priorityBlock == PSYCHIC_TERRAIN_BLOCK -> priorityBlock
        else -> null
    }
    if (immuneBy != null) return none(0.0, immuneBy)

    if (move.id in OHKO_MOVES) {
        if (defAbility == "sturdy" || move.id == "sheercold" && "Ice" in defenderTypes) return none(0.0, if (defAbility == "sturdy") "sturdy" else null)
        return fixed(defender.curHp, hp, effectiveness, effects)
    }
    fixedDamage(move.id, attacker, defender)?.let { return fixed(it, hp, effectiveness, effects) }
    RETURN_MOVES[move.id]?.let { times ->
        if (attacker.taken.none { it > 0 }) return none(0.0, "fails")
        return DamageResult(attacker.taken.map { (it * times).toInt() }, hp, effectiveness, effects.orEmpty())
    }

    // Base power: the move's own rule (weight, HP, status, item...), then the chained modifiers.
    val power = basePower(move, attacker, defender, defAbility, hit, child)
    if (power <= 0) return none(0.0, "fails")
    if (power != dataMove.power && hit == 1 && !child && move.id != "beatup") effects?.add(Effect(move.id, "$power BP"))
    val bp = Mods(effects)
    // Weather and terrain effects carry the field's name and what they touched, for the result card: "Sun: Fire ×1.5".
    fun fieldEffect(id: String, what: String, mod: Int) { effects?.add(Effect(id, "$what ${times(mod)}")) }
    moveBpMod(move, attacker, defender, defItem, defAbility, field, effectiveness, groundedAtk)?.let {
        if (move.id in SUN_CHARGED) { bp.add(it); fieldEffect(field.weather.name.lowercase(), dataMove.name, it) }
        else bp.add(it, move.id)
    }
    if (field.helpingHand) bp.add(6144, "helpinghand")
    fun terrainId() = "${field.terrain.name.lowercase()}terrain"
    if (groundedAtk && TERRAIN_TYPE[field.terrain] == type && field.terrain != Terrain.MISTY) { bp.add(5325); fieldEffect(terrainId(), type, 5325) }
    if (groundedDef) {
        if (field.terrain == Terrain.MISTY && type == "Dragon") { bp.add(2048); fieldEffect(terrainId(), type, 2048) }
        if (field.terrain == Terrain.GRASSY && move.id in GRASSY_HALVED) { bp.add(2048); fieldEffect(terrainId(), dataMove.name, 2048) }
    }
    val physical = move.category == "Physical"
    when {
        atkAbility == "technician" && power <= 60 || atkAbility == "megalauncher" && move.has("pulse") ||
            atkAbility == "strongjaw" && move.has("bite") || atkAbility == "steelyspirit" && type == "Steel" ||
            atkAbility == "sharpness" && move.has("slicing") -> bp.add(6144, atkAbility)
        // Champions: Toxic Boost doubles base power (Showdown champions mod).
        atkAbility == "toxicboost" && attacker.status.poisoned && physical -> bp.add(8192, atkAbility)
        atkAbility == "flareboost" && attacker.burned && !physical -> bp.add(6144, atkAbility)
    }
    val fa = field.fieldAbilities
    fun isAura(id: String?) = id != null && isTypes(id, type, "aura")
    if (isAura(atkAbility) || isAura(defAbility) || fa.any(::isAura)) {
        val aura = "${type.lowercase()}aura"
        if (atkAbility == "aurabreak" || defAbility == "aurabreak" || "aurabreak" in fa) bp.add(3072, "aurabreak") else bp.add(5448, aura)
    }
    if (atkAbility == "sheerforce" && (move.secondary || move.id in SHEER_EXTRA) ||
        atkAbility == "sandforce" && field.weather == Weather.SAND && type in SAND_TYPES ||
        atkAbility == "analytic" && (attacker.movesLast || attacker.abilityOn) ||
        atkAbility == "toughclaws" && move.has("contact") ||
        atkAbility == "punkrock" && move.has("sound")
    ) bp.add(5325, atkAbility)
    // The ally's Battery and Power Spot sit here in the Smogon calc's order (calc/src/mechanics/gen789.ts).
    if ("battery" in fa && move.category == "Special") bp.add(5325, "battery")
    if ("powerspot" in fa) bp.add(5325, "powerspot")
    if (ate) bp.add(4915, atkAbility)
    if (atkAbility == "reckless" && move.recoil || atkAbility == "ironfist" && move.has("punch")) bp.add(4915, atkAbility)
    if (defAbility == "dryskin" && type == "Fire") bp.add(5120, defAbility)
    if (atkAbility == "supremeoverlord" && attacker.alliesFainted > 0) {
        bp.add(intArrayOf(4096, 4506, 4915, 5325, 5734, 6144)[minOf(5, attacker.alliesFainted)], atkAbility)
    }
    val atkItem = attacker.item
    when {
        atkItem != null && isTypes(atkItem, type, "gem") -> bp.add(5325, atkItem)
        atkItem != null && BOOST_ITEMS[atkItem] == type -> bp.add(4915, atkItem)
        atkItem == "muscleband" && physical || atkItem == "wiseglasses" && !physical -> bp.add(4505, atkItem)
    }
    val finalBp = maxOf(1, modify(power, chain(bp.list)))

    // Attack: the stage (Unaware and crits ignore some), Hustle, then the chained modifiers. Body Press and Foul Play pick other stats.
    val atkStat = offenseStat(move)
    val source = if (move.id in TARGET_ATTACK) defender else attacker
    var atkStage = source.boosts[atkStat] ?: 0
    if (atkStage != 0 && defAbility == "unaware") effects?.add(Effect("unaware", "ignores boosts"))
    if (crit && atkStage < 0 || defAbility == "unaware") atkStage = 0
    var a = applyStage(source.stats[atkStat], atkStage)
    if (atkAbility == "hustle" && physical) { a = a * 3 / 2; effects?.add(Effect("hustle", "×1.5")) } // pokeRound of x.5 rounds down
    val at = Mods(effects)
    val lowHp = attacker.curHp * 3 <= attacker.stats.hp
    when {
        atkAbility == "slowstart" && attacker.abilityOn && physical || atkAbility == "defeatist" && attacker.curHp * 2 <= attacker.stats.hp -> at.add(2048, atkAbility)
        atkAbility == "solarpower" && field.weather == Weather.SUN && !physical -> at.add(6144, atkAbility)
        atkAbility == "gorillatactics" && physical -> at.add(6144, atkAbility)
        atkAbility == "guts" && attacker.status != Status.NONE && physical ||
            lowHp && PINCH[atkAbility] == type -> at.add(6144, atkAbility)
        atkAbility == "flashfire" && attacker.abilityOn && type == "Fire" -> at.add(6144, atkAbility)
        atkAbility == "dragonsmaw" && type == "Dragon" || atkAbility == "firemane" && type == "Fire" ||
            atkAbility == "steelworker" && type == "Steel" || atkAbility == "rockypayload" && type == "Rock" -> at.add(6144, atkAbility)
        atkAbility == "transistor" && type == "Electric" -> at.add(5325, atkAbility)
        atkAbility == "waterbubble" && type == "Water" || atkAbility in DOUBLE_ATTACK && physical -> at.add(8192, atkAbility)
        atkAbility == "stakeout" && attacker.abilityOn -> at.add(8192, atkAbility)
    }
    // The ally's Steely Spirit: an Attack modifier in the Smogon calc, after the user's own ones; stacks with the user's own.
    if ("steelyspirit" in fa && type == "Steel") at.add(6144, "steelyspirit")
    if (defAbility == "thickfat" && type in FIRE_ICE || defAbility == "waterbubble" && type == "Fire" ||
        defAbility == "purifyingsalt" && type == "Ghost"
    ) at.add(2048, defAbility)
    if (defAbility == "heatproof" && type == "Fire") at.add(2048, defAbility)
    // Tablets and Vessel of Ruin on the target lower the attacker's Atk or Sp. Atk (not when the attacker has the same one).
    val ruinAtk = if (physical) "tabletsofruin" else "vesselofruin"
    if ((defAbility == ruinAtk || ruinAtk in fa) && atkAbility != ruinAtk) at.add(3072, ruinAtk)
    if (paradoxStat(attacker, atkAbility, field) == (if (physical) Stat.ATK else Stat.SPA)) at.add(5325, atkAbility)
    if (atkAbility == "hadronengine" && !physical && field.terrain == Terrain.ELECTRIC ||
        atkAbility == "orichalcumpulse" && physical && field.weather == Weather.SUN
    ) at.add(5461, atkAbility)
    // getDamage resets attackStat to atk/spa by category before the Modify event, so the user's Band also boosts Body Press and
    // Foul Play, and Def modifiers on a Body Press user (Snow, Eviolite) do not apply (sim/battle-actions.ts, Showdown 24c80ee).
    when {
        atkItem == "lightball" && attacker.speciesId.startsWith("pikachu") -> at.add(8192, atkItem)
        atkItem == if (physical) "choiceband" else "choicespecs" -> at.add(6144, atkItem)
    }
    a = maxOf(1, modify(a, chain(at.list)))

    // Defense: the stage (crits and Unaware ignore some), Sand or Snow (not against Mega Sol), then the chained modifiers.
    val defStat = defenseStat(move)
    val hitsPhysical = defStat == Stat.DEF
    var defStage = defender.boosts[defStat] ?: 0
    if (crit && defStage > 0 || atkAbility == "unaware") defStage = 0
    var d = applyStage(defender.stats[defStat], defStage)
    if (!megaSol) {
        if (field.weather == Weather.SAND && !hitsPhysical && "Rock" in defenderTypes) { d = modify(d, 6144); fieldEffect("sand", "Rock Sp. Def", 6144) }
        if (field.weather == Weather.SNOW && hitsPhysical && "Ice" in defenderTypes) { d = modify(d, 6144); fieldEffect("snow", "Ice Def", 6144) }
    }
    val df = Mods(effects)
    when {
        defAbility == "marvelscale" && defender.status != Status.NONE && hitsPhysical -> df.add(6144, defAbility)
        defAbility == "grasspelt" && field.terrain == Terrain.GRASSY && hitsPhysical -> df.add(6144, defAbility)
        defAbility == "furcoat" && hitsPhysical -> df.add(8192, defAbility)
    }
    val ruinDef = if (hitsPhysical) "swordofruin" else "beadsofruin"
    if ((atkAbility == ruinDef || ruinDef in fa) && defAbility != ruinDef) df.add(3072, ruinDef)
    if (paradoxStat(defender, defAbility, field) == defStat) df.add(5324, defAbility)
    if (defItem == "assaultvest" && !hitsPhysical) df.add(6144, defItem)
    d = maxOf(1, modify(d, chain(df.list)))

    var base = (2 * LEVEL / 5 + 2) * finalBp * a / d / 50 + 2
    if (field.doubles && field.spreadHitsMultiple && move.target in SPREAD_TARGETS) base = modify(base, 3072)
    if (child) base = modify(base, 1024)
    val sun = field.weather == Weather.SUN || megaSol
    val weatherMod = when {
        sun && type == "Fire" || field.weather == Weather.RAIN && !megaSol && type == "Water" -> 6144
        sun && type == "Water" || field.weather == Weather.RAIN && type == "Fire" -> 2048
        else -> 4096
    }
    if (weatherMod != 4096) {
        if (megaSol && field.weather != Weather.SUN) effects?.add(Effect("megasol", "$type ${times(weatherMod)}"))
        else fieldEffect(field.weather.name.lowercase(), type, weatherMod)
    }
    base = modify(base, weatherMod)
    if (crit) base = base * 3 / 2 // Showdown truncates the crit multiplier, not pokeRound

    val breaksScreens = move.id in SCREEN_BREAKERS
    val screen = !crit && !breaksScreens && atkAbility != "infiltrator" &&
        (field.auroraVeil || if (physical) field.reflect else field.lightScreen)
    if (atkAbility == "infiltrator" && (field.auroraVeil || if (physical) field.reflect else field.lightScreen)) effects?.add(Effect("infiltrator", "ignores screens"))
    val fm = Mods(effects)
    if (screen) fm.add(if (field.doubles) 2732 else 2048, if (field.auroraVeil) "auroraveil" else if (physical) "reflect" else "lightscreen")
    when {
        atkAbility == "neuroforce" && effectiveness > 1 -> fm.add(5120, atkAbility)
        atkAbility == "sniper" && crit -> fm.add(6144, atkAbility)
        atkAbility == "tintedlens" && effectiveness < 1 -> fm.add(8192, atkAbility)
    }
    val firstHit = hit == 1 && !child
    if (defAbility in FULL_HP_GUARDS && defender.hpPercent >= 100 && !defender.hitBefore && firstHit) fm.add(2048, defAbility)
    if (defAbility in CONTACT_GUARDS && move.has("contact") && atkAbility != "longreach") fm.add(2048, defAbility)
    else if (defAbility == "punkrock" && move.has("sound") || defAbility == "icescales" && !physical) fm.add(2048, defAbility)
    if (defAbility in WEAKNESS_GUARDS && effectiveness > 1) fm.add(3072, defAbility)
    if (field.friendGuard) fm.add(3072, "friendguard")
    if (defAbility == "fluffy" && type == "Fire") fm.add(8192, defAbility)
    when {
        atkItem == "expertbelt" && effectiveness > 1 -> fm.add(4915, atkItem)
        atkItem == "lifeorb" -> fm.add(5324, atkItem)
    }
    if (defItem != null && RESIST_BERRIES[defItem] == type && (effectiveness > 1 || type == "Normal") && firstHit &&
        atkAbility != "unnerve"
    ) fm.add(if (defAbility == "ripen") 1024 else 2048, defItem)
    val finalMod = chain(fm.list)

    val stab = 4096 + (if (type in attackerTypes || atkAbility in ANY_STAB) 2048 else 0) +
        (if (atkAbility == "adaptability" && type in attackerTypes) 2048 else 0)
    if (stab == 8192) effects?.add(Effect("adaptability", "×2 STAB"))
    val burn = physical && attacker.burned && atkAbility != "guts" && move.id != "facade"

    val rolls = (85..100).map { r ->
        var x = base * r / 100
        if (stab != 4096) x = modify(x, stab)
        x = (x * effectiveness).toInt() // powers of two: same as Showdown's repeated *2 or floor(/2)
        if (burn) x /= 2
        x = modify(x, finalMod)
        maxOf(1, x)
    }
    return DamageResult(rolls, hp, effectiveness, effects.orEmpty())
}

private fun fixed(damage: Int, hp: Int, effectiveness: Double, effects: List<Effect>?) =
    DamageResult(List(16) { damage }, hp, effectiveness, effects.orEmpty())

/** Showdown isGrounded: Flying types, Levitate, Eelevate and Air Balloon float; an Iron Ball grounds. */
internal fun isGrounded(b: Battler, ability: String?, item: String?): Boolean =
    item == "ironball" || b.grounded && ability !in FLOATS && item != "airballoon"

/** One use of a move: one [DamageResult] per hit (a single hit for ordinary moves). */
data class MoveDamage(
    val hits: List<DamageResult>,
    /** Every hit of a later use: HP is no longer full, a used-up item is gone and a [SELF_LOWERING] move has lowered its user. */
    val later: List<DamageResult> = hits,
    /** How many of [hits] land, by chance (one entry for a set count; 2–5 hit moves left on "random" have four). */
    val counts: Map<Int, Double> = mapOf(hits.size to 1.0),
    /** The move's accuracy after modifiers; null never misses. */
    val accuracy: Int? = null,
    /** Hits after the first each roll accuracy again (Triple Axel, Population Bomb). */
    val multiAccuracy: Boolean = false,
    /** The target's current HP, where KO counting starts. */
    val startHp: Int = hits.first().defenderHp,
    /** The hit (0-based, in any use) after which Knock Off has taken the target's item: no Sitrus heal or Focus Sash after it. */
    val knockAt: Int? = null,
    /** Sturdy (not ignored by Mold Breaker) or a Focus Sash: a hit from full HP leaves 1 HP. Multi-hit moves get through. */
    val sturdy: Boolean = false,
    val sash: Boolean = false,
    /**
     * Every hit of this attacker's first use on a target something else has already hit: HP is no longer full (no Multiscale),
     * but the attacker is untouched (no self drop, Gem still held). A partner's Fake Out before a Draco Meteor, for example.
     */
    val struck: List<DamageResult> = hits,
    /** How often the user can use it at all: a returned hit needs a user that lives the foe's hit again and again. */
    val uses: Int = Int.MAX_VALUE,
) {
    val defenderHp: Int get() = hits.first().defenderHp
    val effectiveness: Double get() = hits.first().effectiveness
    private val fewest: Int get() = counts.keys.min()
    val min: Int get() = hits.take(fewest).sumOf { it.min }
    val max: Int get() = hits.sumOf { it.max }
    val minPercent: Double get() = min * 100.0 / defenderHp
    val maxPercent: Double get() = max * 100.0 / defenderHp
    /** The first hit's 16 rolls: every roll of a one-hit move. */
    val rolls: List<Int> get() = hits.first().rolls
    /** Every hit has the same rolls, so the screen can list them once. */
    val sameHits: Boolean get() = hits.all { it.rolls == hits.first().rolls }
    /** Sturdy or Focus Sash keeps the target at 1 HP: the first hit is from full HP and would KO. */
    val holdsOn: Boolean get() = (sturdy || sash) && startHp == defenderHp && hits.first().max >= defenderHp
    /** What changed the result, from the first hit, without repeats; plus Sturdy or Focus Sash when a hit from full HP would KO. */
    val effects: List<Effect> get() {
        val own = hits.flatMap { it.effects }.distinct()
        return if (holdsOn) own + Effect(if (sturdy) "sturdy" else "focussash", "holds on at 1 HP") else own
    }
}

/**
 * [b] after its own move lowered [stat] by [stages]. White Herb undoes the first drop.
 * shortcut: a third use in a row counts the drop once, so it reads a little high; carry stages per use if anyone needs it.
 */
private fun lowered(b: Battler, stat: Stat, stages: Int): Battler {
    val change = when {
        b.ability == "contrary" -> stages
        b.item == "whiteherb" -> 0
        b.ability == "simple" -> -2 * stages
        else -> -stages
    }
    return b.copy(boosts = b.boosts + (stat to ((b.boosts[stat] ?: 0) + change).coerceIn(-6, 6)))
}

/**
 * [move] as used: every hit through [calcDamage], and every hit of a later use. [hits] null = the move's default count (a 2–5 hit
 * move then follows Showdown's odds). Skill Link always hits five times; Parental Bond adds a quarter-power second strike.
 */
fun calcMoveDamage(attacker: Battler, defender: Battler, move: Move, field: Field, chart: TypeChart, hits: Int? = null): MoveDamage {
    val counts = hitCounts(move, attacker, hits)
    // A spread move that hits only one target is not a spread hit (Showdown spreadHit), so Parental Bond applies.
    val spread = field.doubles && field.spreadHitsMultiple && move.target in SPREAD_TARGETS
    // Showdown parentalbond.onPrepareHit: not charge moves (Solar Beam) or noparentalbond ones (Endeavor, Fling, Explosion).
    val parental = attacker.ability == "parentalbond" && move.id !in MULTI_HIT && move.id != "beatup" && move.id !in RETURN_MOVES && !spread && move.id !in OHKO_MOVES &&
        !move.has("charge") && !move.has("noparentalbond")
    var knockAt: Int? = null
    fun use(atk: Battler, def: Battler): Pair<List<DamageResult>, Battler> {
        var d = def
        // Only a hit that lands changes the target: a blocked hit (Air Balloon, Levitate) ends the move with the item kept.
        fun after(r: DamageResult, i: Int) {
            if (r.effectiveness <= 0.0) return
            val before = d.item
            d = afterHit(d, move, atk.ability)
            if (move.id == "knockoff" && before != null && d.item == null && knockAt == null) knockAt = i
        }
        val out = if (parental) listOf(
            calcDamage(atk, d, move, field, chart).also { after(it, 0) },
            calcDamage(atk, d, move, field, chart, hit = 2, child = true).also { after(it, 1) },
        ) else List(counts.keys.max()) { i -> calcDamage(atk, d, move, field, chart, hit = i + 1).also { after(it, i) } }
        return out to d
    }
    val (first, left) = use(attacker, defender)
    val sturdy = defender.ability == "sturdy" && attacker.ability !in MOLD_BREAKERS
    val sash = defender.item == "focussash"
    val landed = first.first().effectiveness > 0.0
    // A later use: HP is no longer full, a resist berry that worked is eaten, and a Gem is used up.
    val berryUsed = left.item in RESIST_BERRIES && first.any { r -> r.effects.any { it.id == left.item } }
    val laterDef = if (landed) left.copy(hitBefore = true, item = left.item.takeUnless { berryUsed }) else defender.copy(hitBefore = true)
    val noGem = if (attacker.item?.endsWith("gem") == true && first.any { r -> r.effects.any { it.id == attacker.item } }) attacker.copy(item = null) else attacker
    val laterAtk = SELF_LOWERING[move.id]?.takeIf { landed }?.let { lowered(noGem, offenseStat(move), it) } ?: noGem
    // Being hit before matters to Multiscale and Shadow Shield alone: without them, a use from the same state is the same use.
    val again = defender.ability !in FULL_HP_GUARDS
    val later = if (again && laterAtk === attacker && laterDef.item == defender.item && laterDef.boosts === defender.boosts) first else use(laterAtk, laterDef).first
    // The target already took another hit (its item as it was: only this move's own hit eats its resist berry).
    val knockFromUses = knockAt
    val struck = if (again) first else use(attacker, defender.copy(hitBefore = true)).first
    knockAt = knockFromUses
    return MoveDamage(
        first, later, if (parental) mapOf(2 to 1.0) else counts, moveAccuracy(move, attacker, defender, weatherFor(field, attacker.ability, defender.ability)),
        multiAccuracy = move.id in MULTI_ACCURACY && attacker.ability != "skilllink" && attacker.item != "loadeddice",
        startHp = defender.curHp, knockAt = knockAt, sturdy = sturdy, sash = sash, struck = struck, uses = if (move.id in RETURN_MOVES) attacker.returns else Int.MAX_VALUE,
    )
}
