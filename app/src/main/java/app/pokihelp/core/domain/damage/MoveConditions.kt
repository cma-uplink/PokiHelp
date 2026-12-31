package app.pokihelp.core.domain.damage

import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.Stat

// Tables and move rules from the Smogon damage calc (calc/src/mechanics/champions.ts, gen789.ts, util.ts, items.ts; MIT).

/** Abilities Mold Breaker, Teravolt and Turboblaze ignore (Smogon calc hasBreakableAbility). */
val BREAKABLE: Set<String> = setOf(
    "armortail", "aromaveil", "auraguard", "aurabreak", "battlearmor", "bigpecks", "bulletproof", "clearbody", "contrary", "damp",
    "dazzling", "disguise", "dryskin", "eartheater", "eelevate", "filter", "flashfire", "flowergift", "flowerveil", "fluffy",
    "friendguard", "furcoat", "goodasgold", "grasspelt", "guarddog", "heatproof", "heavymetal", "hypercutter", "iceface", "icescales",
    "illuminate", "immunity", "innerfocus", "insomnia", "keeneye", "leafguard", "levitate", "lightmetal", "lightningrod", "limber",
    "magicbounce", "magmaarmor", "marvelscale", "mindseye", "mirrorarmor", "motordrive", "multiscale", "oblivious", "overcoat",
    "owntempo", "pastelveil", "punkrock", "purifyingsalt", "queenlymajesty", "sandveil", "sapsipper", "shellarmor", "shielddust",
    "simple", "snowcloak", "solidrock", "soundproof", "stickyhold", "stormdrain", "sturdy", "suctioncups", "sweetveil",
    "tangledfeet", "telepathy", "terashell", "thermalexchange", "thickfat", "unaware", "vitalspirit", "voltabsorb", "waterabsorb",
    "waterbubble", "waterveil", "wellbakedbody", "whitesmoke", "windrider", "wonderguard", "wonderskin",
)

/** Moves whose type no ability changes. */
val NO_TYPE_CHANGE = setOf("weatherball", "terrainpulse", "struggle", "judgment", "naturalgift", "revelationdance", "technoblast", "multiattack")

/** -ate abilities: Normal moves become this type with ×1.2 power. */
val ATE = mapOf("aerilate" to "Flying", "pixilate" to "Fairy", "refrigerate" to "Ice", "galvanize" to "Electric", "dragonize" to "Dragon")

/** Blaze and friends: ×1.5 Attack for their type at 1/3 HP or less. */
val PINCH = mapOf("blaze" to "Fire", "torrent" to "Water", "overgrow" to "Grass", "swarm" to "Bug")

/** Type-boosting held items: ×1.2 power for their type. */
val BOOST_ITEMS: Map<String, String> = mapOf(
    "blackbelt" to "Fighting", "blackglasses" to "Dark", "charcoal" to "Fire", "dragonfang" to "Dragon", "fairyfeather" to "Fairy",
    "hardstone" to "Rock", "magnet" to "Electric", "metalcoat" to "Steel", "miracleseed" to "Grass", "mysticwater" to "Water",
    "nevermeltice" to "Ice", "poisonbarb" to "Poison", "sharpbeak" to "Flying", "silkscarf" to "Normal", "silverpowder" to "Bug",
    "softsand" to "Ground", "spelltag" to "Ghost", "twistedspoon" to "Psychic",
    "oddincense" to "Psychic", "rockincense" to "Rock", "roseincense" to "Grass", "seaincense" to "Water", "waveincense" to "Water",
    "dracoplate" to "Dragon", "dreadplate" to "Dark", "earthplate" to "Ground", "fistplate" to "Fighting", "flameplate" to "Fire",
    "icicleplate" to "Ice", "insectplate" to "Bug", "ironplate" to "Steel", "meadowplate" to "Grass", "mindplate" to "Psychic",
    "pixieplate" to "Fairy", "skyplate" to "Flying", "splashplate" to "Water", "spookyplate" to "Ghost", "stoneplate" to "Rock",
    "toxicplate" to "Poison", "zapplate" to "Electric",
)

/** Resist berries: halve one super-effective hit of their type (Chilan: any Normal hit). */
val RESIST_BERRIES: Map<String, String> = mapOf(
    "chilanberry" to "Normal", "occaberry" to "Fire", "passhoberry" to "Water", "wacanberry" to "Electric", "rindoberry" to "Grass",
    "yacheberry" to "Ice", "chopleberry" to "Fighting", "kebiaberry" to "Poison", "shucaberry" to "Ground", "cobaberry" to "Flying",
    "payapaberry" to "Psychic", "tangaberry" to "Bug", "chartiberry" to "Rock", "kasibberry" to "Ghost", "habanberry" to "Dragon",
    "colburberry" to "Dark", "babiriberry" to "Steel", "roseliberry" to "Fairy",
)

/** One-hit KO moves: the target's HP if they hit. */
val OHKO_MOVES = setOf("fissure", "guillotine", "horndrill", "sheercold")

/** Each hit after the first rolls accuracy again, and a miss ends the move. */
val MULTI_ACCURACY = setOf("tripleaxel", "triplekick", "populationbomb")

/** Moves with no listed power whose damage the calc works out. */
val VARIABLE_POWER = setOf(
    "lowkick", "grassknot", "heavyslam", "heatcrash", "eruption", "waterspout", "dragonenergy", "reversal", "flail", "crushgrip",
    "wringout", "hardpress", "gyroball", "electroball", "seismictoss", "nightshade", "superfang", "finalgambit", "endeavor", "fling",
) + OHKO_MOVES

/** Moves whose power or success depends on the situation, so their listed power does not rank them. */
val CONDITIONAL_MOVES = setOf(
    "knockoff", "hex", "infernalparade", "barbbarrage", "acrobatics", "venoshock", "brine", "payback", "storedpower", "powertrip",
    "lastrespects", "ragefist", "poltergeist", "solarbeam", "solarblade", "assurance",
)

/** Moves that hit twice as hard when something happened first this turn or the last one ([Battler.moveOn]). */
val DOUBLED_MOVES = setOf("stompingtantrum", "temperflare", "lashout", "assurance", "avalanche", "round", "ficklebeam")

/** Moves that give back what the foe's last hit took this turn, and how many times over. */
val RETURN_MOVES: Map<String, Double> = mapOf("counter" to 2.0, "mirrorcoat" to 2.0, "metalburst" to 1.5, "comeuppance" to 1.5)

/**
 * Moves the calc can only work out once it knows more than the two Pokémon: the hit they return, who helps, how many Stockpiles.
 * The Damage tab asks for it; everything that ranks moves by itself leaves them out ([calcSupports]).
 */
val ASKING_MOVES: Set<String> = RETURN_MOVES.keys + setOf("beatup", "spitup")

/** Whether the calc can work out [move]'s damage from the two Pokémon alone. */
fun calcSupports(move: Move): Boolean = move.category != "Status" && (move.power > 0 || move.id in VARIABLE_POWER)

/** Weight after Heavy Metal, Light Metal and Float Stone (Showdown works in hectograms). */
internal fun weightOf(b: Battler, ability: String?): Double {
    var hg = Math.round(b.weightKg * 10).toInt()
    if (ability == "heavymetal") hg *= 2 else if (ability == "lightmetal") hg = maxOf(1, hg / 2)
    if (b.item == "floatstone") hg = maxOf(1, hg / 2)
    return maxOf(1, hg) / 10.0
}

private fun positiveStages(b: Battler) = b.boosts.values.sumOf { maxOf(0, it) } + b.otherRaises

/** The move's own power rule (Showdown basePowerCallback, Smogon calc calculateBasePower). 0 = the move fails. */
internal fun basePower(move: Move, attacker: Battler, defender: Battler, defAbility: String?, hit: Int, child: Boolean): Int {
    val p = move.power
    return when (move.id) {
        "payback" -> if (attacker.movesLast) p * 2 else p
        "electroball" -> {
            val r = if (defender.speed <= 0) 0 else attacker.speed / defender.speed
            if (r >= 4) 150 else if (r >= 3) 120 else if (r >= 2) 80 else if (r >= 1) 60 else 40
        }
        "gyroball" -> if (attacker.speed <= 0) 1 else minOf(150, 25 * defender.speed / attacker.speed + 1)
        "lowkick", "grassknot" -> {
            val w = weightOf(defender, defAbility)
            if (w >= 200) 120 else if (w >= 100) 100 else if (w >= 50) 80 else if (w >= 25) 60 else if (w >= 10) 40 else 20
        }
        "hex", "infernalparade" -> if (defender.status != Status.NONE) p * 2 else p
        "barbbarrage" -> if (defender.status.poisoned) p * 2 else p
        "heavyslam", "heatcrash" -> {
            // Whole hectograms, as Showdown compares them: a float ratio can fall a hair short of an exact multiple.
            val a = Math.round(weightOf(attacker, attacker.ability) * 10)
            val d = Math.round(weightOf(defender, defAbility) * 10)
            if (a >= 5 * d) 120 else if (a >= 4 * d) 100 else if (a >= 3 * d) 80 else if (a >= 2 * d) 60 else 40
        }
        "storedpower", "powertrip" -> 20 + 20 * positiveStages(attacker)
        "acrobatics" -> if (attacker.item == null) p * 2 else p
        "assurance" -> if (child || attacker.moveOn) p * 2 else p
        "stompingtantrum", "temperflare", "avalanche", "round" -> if (attacker.moveOn) p * 2 else p
        "spitup" -> 100 * attacker.stockpiles
        "beatup" -> attacker.beatUp.getOrElse(hit - 1) { p }
        "fling" -> attacker.flingPower
        "eruption", "waterspout", "dragonenergy" -> maxOf(1, 150 * attacker.curHp / attacker.stats.hp)
        "flail", "reversal" -> {
            val x = 48 * attacker.curHp / attacker.stats.hp
            if (x <= 1) 200 else if (x <= 4) 150 else if (x <= 9) 100 else if (x <= 16) 80 else if (x <= 32) 40 else 20
        }
        "tripleaxel" -> 20 * hit
        "triplekick" -> 10 * hit
        "crushgrip", "wringout" -> hpPower(defender, 120)
        "hardpress" -> hpPower(defender, 100)
        "lastrespects" -> 50 + 50 * attacker.alliesFainted
        "ragefist" -> minOf(350, 50 + 50 * attacker.timesHit)
        else -> p
    }
}

/** Crush Grip and Hard Press: [max] power at full HP, falling with the target's HP (Showdown's 4096-based rounding). */
private fun hpPower(defender: Battler, max: Int): Int {
    val ratio = 100 * (defender.curHp * 4096 / defender.stats.hp)
    return maxOf(1, (max * ratio + 2047) / 4096 / 100)
}

/** The move's conditional power modifier (Smogon calc calculateBPMods "Move effects"), or null. */
internal fun moveBpMod(
    move: Move, attacker: Battler, defender: Battler, defItem: String?, defAbility: String?, field: Field, effectiveness: Double,
    groundedAtk: Boolean,
): Int? = when {
    move.id == "facade" && (attacker.status == Status.BURN || attacker.status == Status.PARALYSIS || attacker.status.poisoned) -> 8192
    move.id == "venoshock" && defender.status.poisoned -> 8192
    (move.id == "lashout" || move.id == "ficklebeam") && attacker.moveOn -> 8192
    move.id == "brine" && defender.curHp * 2 <= defender.stats.hp -> 8192
    move.id == "expandingforce" && groundedAtk && field.terrain == Terrain.PSYCHIC -> 6144
    // Knock Off: ×1.5 while the target holds an item it can lose (not the Mega Stone it uses). Sticky Hold still takes the bonus.
    move.id == "knockoff" && defItem != null && defender.itemRemovable -> 6144
    move.id == "mistyexplosion" && groundedAtk && field.terrain == Terrain.MISTY -> 6144
    (move.id == "solarbeam" || move.id == "solarblade") && attacker.ability != "megasol" &&
        (field.weather == Weather.RAIN || field.weather == Weather.SAND || field.weather == Weather.SNOW) -> 2048
    (move.id == "collisioncourse" || move.id == "electrodrift") && effectiveness >= 2 -> 5461
    else -> null
}

/** Damage that ignores stats: Seismic Toss and Night Shade (level), Super Fang, Final Gambit, Endeavor. */
internal fun fixedDamage(id: String, attacker: Battler, defender: Battler): Int? = when (id) {
    "seismictoss", "nightshade" -> LEVEL
    "superfang" -> maxOf(1, defender.curHp / 2)
    "finalgambit" -> attacker.curHp
    "endeavor" -> maxOf(0, defender.curHp - attacker.curHp)
    else -> null
}

/** The defender after one hit of [move]: Knock Off takes a removable item, Air Balloon pops, Stamina and Weak Armor change Def. */
internal fun afterHit(defender: Battler, move: Move, attackerAbility: String?): Battler {
    val item = when {
        defender.item == null -> null
        // Mold Breaker ignores Sticky Hold, so Knock Off still takes the item.
        move.id == "knockoff" && defender.itemRemovable && (defender.ability != "stickyhold" || attackerAbility in MOLD_BREAKERS) -> null
        defender.item == "airballoon" -> null
        else -> defender.item
    }
    val def = defender.boosts[Stat.DEF] ?: 0
    val newDef = when {
        defender.ability == "stamina" -> def + 1
        defender.ability == "weakarmor" && move.category == "Physical" -> def - 1
        defender.ability == "watercompaction" && cap(move.type) == "Water" -> def + 2
        else -> def
    }.coerceIn(-6, 6)
    if (item == defender.item && newDef == def) return defender
    return defender.copy(item = item, boosts = defender.boosts + (Stat.DEF to newDef))
}

/** Hit counts and their odds. 2–5 hit moves: Showdown's 35/35/15/15 unless a count is set; Skill Link 5; Loaded Dice 4 or 5. */
fun hitCounts(move: Move, attacker: Battler, hits: Int?): Map<Int, Double> {
    if (move.id == "beatup") return mapOf(maxOf(1, attacker.beatUp.size) to 1.0)
    val range = MULTI_HIT[move.id] ?: return mapOf(1 to 1.0)
    if (range.min == range.max) return mapOf(range.min to 1.0)
    if (move.id in MULTI_ACCURACY) {
        // The count is how many hits are tried; accuracy decides how many land. Loaded Dice: Population Bomb tries 4 to 10.
        if (hits == null && move.id == "populationbomb" && attacker.item == "loadeddice") return (4..10).associateWith { 1.0 / 7 }
        return mapOf((hits ?: range.max).coerceIn(range.min, range.max) to 1.0)
    }
    if (attacker.ability == "skilllink") return mapOf(range.max to 1.0)
    if (hits != null) return mapOf(hits.coerceIn(range.min, range.max) to 1.0)
    if (attacker.item == "loadeddice") return mapOf(4 to 0.5, 5 to 0.5)
    return mapOf(2 to 0.35, 3 to 0.35, 4 to 0.15, 5 to 0.15)
}

/**
 * Final accuracy in percent, or null when the move cannot miss: weather (Thunder, Hurricane, Blizzard), No Guard, Compound Eyes,
 * Hustle, Wide Lens, Zoom Lens, and the target's Sand Veil, Snow Cloak or Bright Powder.
 */
fun moveAccuracy(move: Move, attacker: Battler, defender: Battler, field: Field): Int? {
    var acc = move.accuracy ?: return null
    if (attacker.ability == "noguard" || defender.ability == "noguard") return null
    when (move.id) {
        "thunder", "hurricane" -> if (field.weather == Weather.RAIN) return null else if (field.weather == Weather.SUN) acc = 50
        "blizzard" -> if (field.weather == Weather.SNOW) return null
        "sheercold" -> if ("ice" !in attacker.types.map { it.lowercase() }) acc = 20
    }
    if (move.id in OHKO_MOVES) return acc // only level changes OHKO accuracy; both sides are level 50
    val defAbility = defender.ability?.takeUnless { attacker.ability in MOLD_BREAKERS && it in BREAKABLE }
    val mods = buildList {
        if (attacker.ability == "compoundeyes") add(5325)
        if (attacker.ability == "hustle" && move.category == "Physical") add(3277)
        if (attacker.ability == "victorystar") add(4506)
        if (attacker.item == "widelens") add(4505)
        if (attacker.item == "zoomlens" && attacker.movesLast) add(4915)
        if (defAbility == "sandveil" && field.weather == Weather.SAND || defAbility == "snowcloak" && field.weather == Weather.SNOW) add(3277)
        if (defender.item == "brightpowder") add(3686)
    }
    return minOf(100, modify(acc, chain(mods)))
}

/** Cloud Nine and Air Lock: while either side has one, the weather has no effect. */
val WEATHER_NEGATE = setOf("cloudnine", "airlock")

/** [field] as the two abilities see it: no weather when either is Cloud Nine or Air Lock. */
fun weatherFor(field: Field, a: String?, b: String?): Field =
    if (field.weather != Weather.NONE && (a in WEATHER_NEGATE || b in WEATHER_NEGATE)) field.copy(weather = Weather.NONE) else field

/** The type each terrain boosts (Misty halves Dragon instead). */
val TERRAIN_TYPE = mapOf(Terrain.GRASSY to "Grass", Terrain.ELECTRIC to "Electric", Terrain.PSYCHIC to "Psychic", Terrain.MISTY to "Dragon")

/** Abilities that set the weather or terrain on switching in. */
val WEATHER_SETTERS = mapOf(
    "drought" to Weather.SUN, "orichalcumpulse" to Weather.SUN, "drizzle" to Weather.RAIN, "sandstream" to Weather.SAND, "snowwarning" to Weather.SNOW,
)
val TERRAIN_SETTERS = mapOf(
    "electricsurge" to Terrain.ELECTRIC, "hadronengine" to Terrain.ELECTRIC, "grassysurge" to Terrain.GRASSY,
    "psychicsurge" to Terrain.PSYCHIC, "mistysurge" to Terrain.MISTY,
)

/** Abilities that stop any stat drop a foe causes (Showdown). Mirror Armor sends the drop back to the foe. */
internal val DROP_BLOCKERS = setOf("clearbody", "whitesmoke", "fullmetalbody", "mirrorarmor")

/** Abilities that stop the foe's Intimidate (Showdown, Gen 8+). Mirror Armor sends the drop back to the Intimidate user. */
private val INTIMIDATE_BLOCKERS = DROP_BLOCKERS + setOf("hypercutter", "innerfocus", "oblivious", "owntempo", "scrappy")

/**
 * Showdown: the stage changes the foe's Intimidate leaves on a Pokémon with [ability]. Guard Dog turns it into Atk +1,
 * Contrary inverts it, Defiant answers the -1 with +2, Simple doubles it, Competitive answers it with SpA +2.
 */
fun intimidateBoosts(ability: String?): Map<Stat, Int> = when (ability) {
    in INTIMIDATE_BLOCKERS -> emptyMap()
    "guarddog", "contrary", "defiant" -> mapOf(Stat.ATK to 1)
    "simple" -> mapOf(Stat.ATK to -2)
    "competitive" -> mapOf(Stat.ATK to -1, Stat.SPA to 2)
    else -> mapOf(Stat.ATK to -1)
}

/** A stat drop a foe forces on a Pokémon: Intimidate (Attack −1 as it comes in), Snarl (Sp. Atk −1), Icy Wind (Speed −1) or Parting Shot (Attack and Sp. Atk −1). */
enum class StatDrop { INTIMIDATE, SNARL, ICY_WIND, PARTING_SHOT }

/**
 * Showdown: the stage changes a foe's [drop] leaves on a Pokémon with [ability]. Intimidate is [intimidateBoosts]. Snarl is
 * stopped by Clear Body, White Smoke, Full Metal Body and Mirror Armor; Contrary turns it into SpA +1, Simple doubles it, Defiant
 * answers the drop with Atk +2 and Competitive with SpA +2. The Intimidate-only blockers and Guard Dog don't touch it. Icy Wind
 * follows the same rules on Speed. Parting Shot lowers two stats, so Defiant and Competitive answer twice; Hyper Cutter keeps the
 * Attack, and Soundproof and Good as Gold stop the move.
 */
fun statDropBoosts(drop: StatDrop, ability: String?): Map<Stat, Int> = when (drop) {
    StatDrop.INTIMIDATE -> intimidateBoosts(ability)
    StatDrop.SNARL -> when (ability) {
        in DROP_BLOCKERS -> emptyMap()
        "contrary" -> mapOf(Stat.SPA to 1)
        "simple" -> mapOf(Stat.SPA to -2)
        "defiant" -> mapOf(Stat.SPA to -1, Stat.ATK to 2)
        "competitive" -> mapOf(Stat.SPA to 1)
        else -> mapOf(Stat.SPA to -1)
    }
    StatDrop.ICY_WIND -> when (ability) {
        in DROP_BLOCKERS -> emptyMap()
        "contrary" -> mapOf(Stat.SPE to 1)
        "simple" -> mapOf(Stat.SPE to -2)
        "defiant" -> mapOf(Stat.SPE to -1, Stat.ATK to 2)
        "competitive" -> mapOf(Stat.SPE to -1, Stat.SPA to 2)
        else -> mapOf(Stat.SPE to -1)
    }
    StatDrop.PARTING_SHOT -> when (ability) {
        in DROP_BLOCKERS, "soundproof", "goodasgold" -> emptyMap()
        "hypercutter" -> mapOf(Stat.SPA to -1)
        "contrary" -> mapOf(Stat.ATK to 1, Stat.SPA to 1)
        "simple" -> mapOf(Stat.ATK to -2, Stat.SPA to -2)
        "defiant" -> mapOf(Stat.ATK to 3, Stat.SPA to -1)
        "competitive" -> mapOf(Stat.ATK to -1, Stat.SPA to 3)
        else -> mapOf(Stat.ATK to -1, Stat.SPA to -1)
    }
}

/** Chlorophyll, Swift Swim, Sand Rush and Slush Rush double Speed in their weather. */
fun doublesSpeedIn(ability: String?, w: Weather): Boolean =
    ability == "chlorophyll" && w == Weather.SUN || ability == "swiftswim" && w == Weather.RAIN ||
        ability == "sandrush" && w == Weather.SAND || ability == "slushrush" && w == Weather.SNOW

/**
 * Final Speed for the turn order and Gyro Ball / Electro Ball, as the Smogon calc's getFinalSpeed: the chained Tailwind, weather
 * and terrain abilities (Chlorophyll, Swift Swim, Sand Rush, Slush Rush, Surge Surfer), Quick Feet, Slow Start, Protosynthesis /
 * Quark Drive on Speed, Choice Scarf and Iron Ball, then paralysis halves it (not with Quick Feet). [b.speed] is ignored: this makes it.
 */
fun finalSpeed(b: Battler, tailwind: Boolean, field: Field): Int {
    val ability = b.ability
    val w = field.weather
    val mods = ArrayList<Int>()
    if (tailwind) mods += 8192
    when {
        doublesSpeedIn(ability, w) || ability == "surgesurfer" && field.terrain == Terrain.ELECTRIC || ability == "unburden" && b.abilityOn -> mods += 8192
        ability == "quickfeet" && b.status != Status.NONE -> mods += 6144
        ability == "slowstart" && b.abilityOn -> mods += 2048
        paradoxStat(b, ability, field) == Stat.SPE -> mods += 6144
    }
    if (b.item == "choicescarf") mods += 6144
    if (b.item == "ironball") mods += 2048
    var s = modify(applyStage(b.stats.spe, b.boosts[Stat.SPE] ?: 0), chain(mods))
    if (b.status == Status.PARALYSIS && ability != "quickfeet") s = s * 50 / 100
    return s
}

/** Protosynthesis or Quark Drive: the stat it raises (sun or Electric Terrain), else null. Speed raises no damage stat. */
internal fun paradoxStat(b: Battler, ability: String?, field: Field): Stat? {
    val on = ability == "protosynthesis" && field.weather == Weather.SUN || ability == "quarkdrive" && field.terrain == Terrain.ELECTRIC
    if (!on) return null
    return listOf(Stat.ATK, Stat.DEF, Stat.SPA, Stat.SPD, Stat.SPE).maxByOrNull { b.stats[it] }
}

/** Abilities the calc applies (damage, immunity, Intimidate, accuracy, weight, hits). A default ability is picked from these first. */
/** Abilities that ignore the target's breakable abilities (Levitate, Multiscale, Sturdy, Sticky Hold...). */
val MOLD_BREAKERS = setOf("moldbreaker", "teravolt", "turboblaze")

val MODELLED_ABILITIES: Set<String> = WEATHER_SETTERS.keys + TERRAIN_SETTERS.keys + setOf(
    "intimidate", "adaptability", "aerilate", "analytic", "auraguard", "battlearmor", "blaze", "bulletproof", "compoundeyes",
    "darkaura", "defeatist", "dragonize", "dragonsmaw", "dryskin", "eartheater", "eelevate", "fairyaura", "filter", "firemane",
    "flareboost", "flashfire", "fluffy", "friendguard", "furcoat", "galvanize", "gorillatactics", "grasspelt", "guts", "heatproof",
    "heavymetal", "hugepower", "hustle", "icescales", "infiltrator", "ironfist", "levitate", "libero", "lightmetal", "lightningrod",
    "liquidvoice", "longreach", "marvelscale", "megalauncher", "megasol", "merciless", "mindseye", "moldbreaker", "motordrive",
    "multiscale", "neuroforce", "noguard", "normalize", "orichalcumpulse", "hadronengine", "overgrow", "parentalbond", "pixilate",
    "prismarmor", "protean", "protosynthesis", "punkrock", "purepower", "purifyingsalt", "quarkdrive", "queenlymajesty",
    "armortail", "reckless", "refrigerate", "ripen", "rockypayload", "sandforce", "sandveil", "sapsipper", "scrappy", "shadowshield",
    "sharpness", "sheerforce", "shellarmor", "skilllink", "slowstart", "sniper", "snowcloak", "solarpower", "solidrock",
    "soundproof", "stakeout", "stamina", "steelworker", "steelyspirit", "stormdrain", "strongjaw", "sturdy", "supremeoverlord",
    "swarm", "technician", "thickfat", "tintedlens", "torrent", "toughclaws", "toxicboost", "transistor", "turboblaze", "teravolt",
    "unaware", "unnerve", "voltabsorb", "waterabsorb", "waterbubble", "watercompaction", "weakarmor", "wellbakedbody",
    "wonderguard", "aurabreak", "swordofruin", "beadsofruin", "tabletsofruin", "vesselofruin", "dazzling", "stickyhold",
)
