package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.damage.OHKO_MOVES

/*
 * Curated id tables (spec 5.1): champions.json has move flags since schema 2 (contact, pulse, sound...), but no roles or
 * effects, so these tables hold what flags can't say. New code reads a move's job through MoveKinds, the one lookup.
 * BrainTablesTest checks every id against the data; ids missing at run time are simply never matched.
 */

val PROTECT_MOVES = listOf("protect", "detect", "spikyshield", "kingsshield", "banefulbunker")
const val FAKE_OUT = "fakeout"
val REDIRECT_MOVES = listOf("followme", "ragepowder")
/** Half credit: they pull only one type of move. */
val REDIRECT_ABILITIES = setOf("lightningrod", "stormdrain")

/** Speed control credit by move (5.1). Trick Room's 1.0 drops to 0.5 with fewer than 2 slow members (scorer). */
val SPEED_CONTROL: Map<String, Double> = linkedMapOf(
    "tailwind" to 1.0, "trickroom" to 1.0,
    "icywind" to 0.6, "electroweb" to 0.6, "bulldoze" to 0.6,
    "rocktomb" to 0.4, "lowsweep" to 0.4, "scaryface" to 0.4,
    "thunderwave" to 0.4, "nuzzle" to 0.4, "glare" to 0.4,
)
val SPEED_DROP_MOVES = setOf("icywind", "electroweb", "bulldoze", "rocktomb", "lowsweep", "scaryface")
val PARALYSIS_MOVES = setOf("thunderwave", "nuzzle", "glare")
/** Prankster adds this to a member with one of these moves. */
val PRANKSTER_SPEED_MOVES = setOf("tailwind", "thunderwave")
const val PRANKSTER_BONUS = 0.2
const val SCARF_CREDIT = 0.3
/** Base Speed at or below this is a slow member (Trick Room). */
const val SLOW_BASE_SPEED = 60

/** The real Speed of a base-60 Pokémon with no Speed points and a plain nature: anything at or under it moves early under Trick Room. */
const val SLOW_SPEED = 80

/** Halves Speed and grounds its holder (the calc reads the same item id). */
const val IRON_BALL = "ironball"

enum class FieldKind(val label: String, val weather: Boolean) {
    SUN("sun", true), RAIN("rain", true), SAND("sand", true), SNOW("snow", true),
    ELECTRIC("Electric Terrain", false), GRASSY("Grassy Terrain", false), PSYCHIC("Psychic Terrain", false), MISTY("Misty Terrain", false),
}

/** Abilities that set a field (credit 1.0). */
val FIELD_SETTER_ABILITIES: Map<String, FieldKind> = mapOf(
    "drought" to FieldKind.SUN, "drizzle" to FieldKind.RAIN, "sandstream" to FieldKind.SAND, "snowwarning" to FieldKind.SNOW,
    "electricsurge" to FieldKind.ELECTRIC, "grassysurge" to FieldKind.GRASSY, "psychicsurge" to FieldKind.PSYCHIC,
)
/** Moves that set a field (credit 0.5). */
val FIELD_SETTER_MOVES: Map<String, FieldKind> = mapOf(
    "sunnyday" to FieldKind.SUN, "raindance" to FieldKind.RAIN, "sandstorm" to FieldKind.SAND, "snowscape" to FieldKind.SNOW,
    "chillyreception" to FieldKind.SNOW, "electricterrain" to FieldKind.ELECTRIC, "grassyterrain" to FieldKind.GRASSY,
    "psychicterrain" to FieldKind.PSYCHIC, "mistyterrain" to FieldKind.MISTY,
)
val FIELD_USER_ABILITIES: Map<String, Pair<FieldKind, Double>> = mapOf(
    "chlorophyll" to (FieldKind.SUN to 1.0), "solarpower" to (FieldKind.SUN to 1.0),
    "swiftswim" to (FieldKind.RAIN to 1.0), "raindish" to (FieldKind.RAIN to 0.3), "hydration" to (FieldKind.RAIN to 0.3),
    "sandrush" to (FieldKind.SAND to 1.0), "sandforce" to (FieldKind.SAND to 1.0), "sandveil" to (FieldKind.SAND to 0.3),
    "slushrush" to (FieldKind.SNOW to 1.0), "icebody" to (FieldKind.SNOW to 0.3), "snowcloak" to (FieldKind.SNOW to 0.3),
    "surgesurfer" to (FieldKind.ELECTRIC to 1.0),
)
val FIELD_USER_MOVES: Map<String, List<Pair<FieldKind, Double>>> = mapOf(
    "solarbeam" to listOf(FieldKind.SUN to 0.5), "solarblade" to listOf(FieldKind.SUN to 0.5), "electroshot" to listOf(FieldKind.RAIN to 0.5),
    "weatherball" to listOf(FieldKind.SUN to 0.5, FieldKind.RAIN to 0.5, FieldKind.SAND to 0.5, FieldKind.SNOW to 0.5),
    "hurricane" to listOf(FieldKind.RAIN to 0.5), "thunder" to listOf(FieldKind.RAIN to 0.5),
    "blizzard" to listOf(FieldKind.SNOW to 0.5), "auroraveil" to listOf(FieldKind.SNOW to 0.5),
    "risingvoltage" to listOf(FieldKind.ELECTRIC to 0.7),
    "terrainpulse" to listOf(FieldKind.ELECTRIC to 0.7, FieldKind.GRASSY to 0.7, FieldKind.PSYCHIC to 0.7),
    "grassyglide" to listOf(FieldKind.GRASSY to 0.7), "expandingforce" to listOf(FieldKind.PSYCHIC to 0.7),
)

/** A member of the type uses the field: [stab] needs a damaging move of the type too, [grounded] a grounded member. */
data class TypeUse(val type: String, val weight: Double, val stab: Boolean, val grounded: Boolean = false)
val FIELD_TYPE_USERS: Map<FieldKind, TypeUse> = mapOf(
    FieldKind.SUN to TypeUse("Fire", 0.5, stab = true), FieldKind.RAIN to TypeUse("Water", 0.5, stab = true),
    FieldKind.SAND to TypeUse("Rock", 0.3, stab = false), FieldKind.SNOW to TypeUse("Ice", 0.3, stab = false),
    FieldKind.ELECTRIC to TypeUse("Electric", 0.5, stab = true, grounded = true),
    FieldKind.GRASSY to TypeUse("Grass", 0.5, stab = true, grounded = true),
    FieldKind.PSYCHIC to TypeUse("Psychic", 0.5, stab = true, grounded = true),
)

val PHYSICAL_SETUP = setOf("swordsdance", "dragondance", "bulkup", "bellydrum")
val SPECIAL_SETUP = setOf("nastyplot", "calmmind", "quiverdance")
/** Shell Smash raises both. */
val SETUP_MOVES = PHYSICAL_SETUP + SPECIAL_SETUP + "shellsmash"
val PIVOT_MOVES = setOf("uturn", "voltswitch", "flipturn", "partingshot")
val RECHARGE_MOVES = setOf("hyperbeam", "gigaimpact", "blastburn", "frenzyplant", "hydrocannon", "rockwrecker", "meteorassault")
/** Never suggested, on any set: a lost turn after it, or a one-hit KO that misses seven times in ten. A move the user holds stays. */
val NEVER_SUGGESTED = RECHARGE_MOVES + OHKO_MOVES
val SCREEN_MOVES = setOf("reflect", "lightscreen", "auroraveil")

/** Fail in most turns of a real battle: when the user is hit first, before it ate a Berry, without a terrain. Only where players run them. */
val UNRELIABLE_MOVES = setOf("focuspunch", "belch", "steelroller")

/**
 * Not in the spec's table: moves that charge a turn, faint or hurt the user, hit turns later, or often fail ([UNRELIABLE_MOVES]). Move choice takes
 * [AWKWARD_PENALTY] off them (and off negative-priority attacks); the charge moves are fine in their own weather.
 */
val AWKWARD_MOVES = setOf(
    "skyattack", "solarbeam", "solarblade", "fly", "bounce", "dig", "dive", "phantomforce", "meteorbeam", "electroshot",
    "explosion", "selfdestruct", "mistyexplosion", "finalgambit", "futuresight", "steelbeam", "lastresort",
) + UNRELIABLE_MOVES
val WEATHER_CHARGE_MOVES: Map<String, FieldKind> = mapOf("solarbeam" to FieldKind.SUN, "solarblade" to FieldKind.SUN, "electroshot" to FieldKind.RAIN)
const val AWKWARD_PENALTY = 30.0

/**
 * Power 0 in the data but typed damage (copy of TeamReport's private set, which is not ours to widen): they count for
 * coverage and score as 60 power for move choice, and stay out of damage.
 */
val VARIABLE_POWER = setOf(
    "lowkick", "grassknot", "heavyslam", "heatcrash", "gyroball", "electroball", "flail", "reversal", "crushgrip", "hardpress",
)
const val VARIABLE_POWER_VALUE = 60

const val INTIMIDATE = "intimidate"
val INTIMIDATE_PROOF = setOf("clearbody", "hypercutter", "whitesmoke", "mirrorarmor", "innerfocus", "owntempo", "oblivious", "scrappy", "guarddog")
val INTIMIDATE_PUNISHERS = setOf("defiant", "competitive", "rattled")

/** Effective BST bonus of power abilities. */
val POWER_BONUS: Map<String, Int> = mapOf("hugepower" to 80, "purepower" to 80) + listOf(
    "adaptability", "pixilate", "aerilate", "refrigerate", "dragonsmaw", "toughclaws", "sharpness", "technician", "sheerforce",
    "ironfist", "strongjaw", "megalauncher", "supremeoverlord",
).associateWith { 20 }

val RESIST_BERRY: Map<String, String> = mapOf(
    "Fire" to "occaberry", "Water" to "passhoberry", "Electric" to "wacanberry", "Grass" to "rindoberry", "Ice" to "yacheberry",
    "Fighting" to "chopleberry", "Poison" to "kebiaberry", "Ground" to "shucaberry", "Flying" to "cobaberry",
    "Psychic" to "payapaberry", "Bug" to "tangaberry", "Rock" to "chartiberry", "Ghost" to "kasibberry", "Dragon" to "habanberry",
    "Dark" to "colburberry", "Steel" to "babiriberry", "Fairy" to "roseliberry", "Normal" to "chilanberry",
)

val STATUS_SPREADERS = setOf("willowisp", "spore", "sleeppowder", "yawn", "thunderwave", "nuzzle", "glare", "toxic")
val TAUNT_MOVES = setOf("taunt", "encore")

val WEATHER_ROCKS: Map<String, FieldKind> = mapOf(
    "heatrock" to FieldKind.SUN, "damprock" to FieldKind.RAIN, "smoothrock" to FieldKind.SAND, "icyrock" to FieldKind.SNOW,
)
val TERRAIN_SEEDS: Map<String, FieldKind> = mapOf(
    "electricseed" to FieldKind.ELECTRIC, "grassyseed" to FieldKind.GRASSY, "psychicseed" to FieldKind.PSYCHIC, "mistyseed" to FieldKind.MISTY,
)
val TYPE_BOOSTERS: Map<String, String> = mapOf(
    "charcoal" to "Fire", "mysticwater" to "Water", "magnet" to "Electric", "miracleseed" to "Grass", "nevermeltice" to "Ice",
    "blackbelt" to "Fighting", "poisonbarb" to "Poison", "softsand" to "Ground", "sharpbeak" to "Flying", "twistedspoon" to "Psychic",
    "silverpowder" to "Bug", "hardstone" to "Rock", "spelltag" to "Ghost", "dragonfang" to "Dragon", "blackglasses" to "Dark",
    "metalcoat" to "Steel", "fairyfeather" to "Fairy", "silkscarf" to "Normal",
)

/** Every item an evaluator can suggest (5.7) besides Mega Stones; anything else is never suggested. */
val ADVISED_ITEMS: Set<String> = setOf(
    "choicescarf", "choiceband", "choicespecs", "lifeorb", "expertbelt", "focussash", "assaultvest", "sitrusberry", "leftovers",
    "rockyhelmet", "lightclay", "terrainextender", "weaknesspolicy", "lumberry", "mentalherb", "muscleband", "wiseglasses", "lightball",
) + WEATHER_ROCKS.keys + TERRAIN_SEEDS.keys + RESIST_BERRY.values + TYPE_BOOSTERS.keys

/*
 * More roles for the team page's "What your team brings". The grade doesn't count these.
 */

/** Moves that bring in a teammate: [PIVOT_MOVES] and the ones that don't attack. */
val SWITCH_MOVES = PIVOT_MOVES + setOf("chillyreception", "shedtail") // Baton Pass is left out: a slow pass, not a pivot
/** Sure Speed drops besides [SPEED_CONTROL]'s. */
val MORE_SPEED_DROPS = setOf("pounce", "drumbeating", "mudshot", "syrupbomb", "stringshot", "cottonspore")
val HEAL_MOVES = setOf(
    "recover", "roost", "softboiled", "slackoff", "milkdrink", "synthesis", "moonlight", "morningsun", "strengthsap", "wish", "healbell",
)
/** These need a partner: Doubles only. */
val ALLY_MOVES = setOf("helpinghand", "healpulse", "lifedew", "pollenpuff", "coaching", "decorate", "wideguard", "quickguard", "allyswitch")
/** Status moves and Snarl that weaken or stop a foe. */
val DISRUPT_MOVES = TAUNT_MOVES + setOf("disable", "willowisp", "spore", "sleeppowder", "hypnosis", "yawn", "snarl", "haze")
/** Abilities that help the partner: Doubles only. */
val ALLY_ABILITIES = setOf("hospitality", "friendguard", "healer", "armortail", "queenlymajesty", "aromaveil", "sweetveil")
