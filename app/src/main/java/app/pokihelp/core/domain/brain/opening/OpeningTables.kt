package app.pokihelp.core.domain.brain.opening

import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.brain.PROTECT_MOVES
import app.pokihelp.core.domain.brain.REDIRECT_MOVES
import app.pokihelp.core.domain.damage.Weather

/*
 * What the opening needs to know about moves and abilities that the data file does not say (it has no effects), checked against
 * Showdown's data/moves.ts and data/abilities.ts.
 */

/** What an action is, for the line's data and for whoever writes it down. */
enum class Act {
    ATTACK, FAKE_OUT, PROTECT, REDIRECT, TAILWIND, TRICK_ROOM, WEATHER, VEIL, SLEEP, STATUS, HELPING_HAND, WIDE_GUARD, QUICK_GUARD, TAUNT,
    ENCORE, AFTER_YOU, PARTING, SETUP, WAIT, MEGA, ENTER,
}

private val SLEEP_MOVES = setOf("sleeppowder", "spore", "hypnosis", "sing")
private val STATUS_MOVES = setOf("thunderwave", "glare", "stunspore", "willowisp", "scaryface")

/** What [move] is to the opening; null: a status move it does not play. */
fun actOf(move: Move): Act? = when (move.id) {
    "fakeout" -> Act.FAKE_OUT
    in PROTECT_MOVES -> Act.PROTECT
    in REDIRECT_MOVES -> Act.REDIRECT
    "tailwind" -> Act.TAILWIND
    "trickroom" -> Act.TRICK_ROOM
    in FIELD_WEATHER -> Act.WEATHER
    "auroraveil" -> Act.VEIL
    in SLEEP_MOVES -> Act.SLEEP
    in STATUS_MOVES -> Act.STATUS
    "helpinghand" -> Act.HELPING_HAND
    "wideguard" -> Act.WIDE_GUARD
    "quickguard" -> Act.QUICK_GUARD
    "taunt" -> Act.TAUNT
    "encore" -> Act.ENCORE
    "afteryou" -> Act.AFTER_YOU
    "partingshot" -> Act.PARTING
    in SETUP -> Act.SETUP
    else -> if (move.category == "Status") null else Act.ATTACK
}

internal val FIELD_WEATHER = mapOf("sunnyday" to Weather.SUN, "raindance" to Weather.RAIN, "sandstorm" to Weather.SAND, "snowscape" to Weather.SNOW, "chillyreception" to Weather.SNOW)
internal val ROCKS = mapOf("heatrock" to Weather.SUN, "damprock" to Weather.RAIN, "smoothrock" to Weather.SAND, "icyrock" to Weather.SNOW)

private fun stages(atk: Int = 0, spa: Int = 0, def: Int = 0, spd: Int = 0, spe: Int = 0) = intArrayOf(atk, spa, def, spd, spe)

/** Stat changes an attack leaves on its user: (Atk, Sp. Atk, Def, Sp. Def, Speed). */
internal val SELF_STAGES: Map<String, IntArray> = mapOf(
    "makeitrain" to stages(spa = -2), "dracometeor" to stages(spa = -2), "overheat" to stages(spa = -2), "leafstorm" to stages(spa = -2),
    "closecombat" to stages(def = -1, spd = -1), "armorcannon" to stages(def = -1, spd = -1), "headlongrush" to stages(def = -1, spd = -1),
    "superpower" to stages(atk = -1, def = -1), "clangingscales" to stages(def = -1), "hammerarm" to stages(spe = -1), "icehammer" to stages(spe = -1),
    "torchsong" to stages(spa = 1), "flamecharge" to stages(spe = 1), "aquastep" to stages(spe = 1), "trailblaze" to stages(spe = 1),
    "electroshot" to stages(spa = 1),
)

/** Stat changes a move always leaves on its target. */
internal val TARGET_STAGES: Map<String, IntArray> = mapOf(
    "icywind" to stages(spe = -1), "electroweb" to stages(spe = -1), "bulldoze" to stages(spe = -1), "rocktomb" to stages(spe = -1),
    "lowsweep" to stages(spe = -1), "mudshot" to stages(spe = -1), "drumbeating" to stages(spe = -1), "pounce" to stages(spe = -1), "scaryface" to stages(spe = -2),
    "snarl" to stages(spa = -1), "strugglebug" to stages(spa = -1), "spiritbreak" to stages(spa = -1), "mysticalfire" to stages(spa = -1), "skittersmack" to stages(spa = -1),
    "breakingswipe" to stages(atk = -1), "lunge" to stages(atk = -1), "tropkick" to stages(atk = -1), "chillingwater" to stages(atk = -1), "bittermalice" to stages(atk = -1),
    "firelash" to stages(def = -1), "appleacid" to stages(spd = -1), "acidspray" to stages(spd = -2), "luminacrash" to stages(spd = -2),
    "partingshot" to stages(atk = -1, spa = -1),
)

/** Moves that raise the user's own stats. */
internal val SETUP: Map<String, IntArray> = mapOf(
    "swordsdance" to stages(atk = 2), "nastyplot" to stages(spa = 2), "calmmind" to stages(spa = 1, spd = 1), "dragondance" to stages(atk = 1, spe = 1),
    "quiverdance" to stages(spa = 1, spd = 1, spe = 1), "bulkup" to stages(atk = 1, def = 1), "shellsmash" to stages(2, 2, -1, -1, 2),
    "coil" to stages(atk = 1, def = 1), "tidyup" to stages(atk = 1, spe = 1), "irondefense" to stages(def = 2),
)

/** Recoil as a share of the damage done; a third when not listed. 0: the recoil is only for a miss. */
internal val RECOIL: Map<String, Double> = mapOf("headsmash" to 0.5, "lightofruin" to 0.5, "wildcharge" to 0.25, "supercellslam" to 0.0, "highjumpkick" to 0.0, "axekick" to 0.0)
internal val DRAIN = setOf("gigadrain", "drainpunch", "hornleech", "leechlife", "drainingkiss", "matchagotcha", "paraboliccharge", "bitterblade")
internal val SELF_KO = setOf("explosion", "selfdestruct", "mistyexplosion", "finalgambit", "memento")

/** Moves whose power follows the user's HP. */
internal val HP_MOVES = setOf("eruption", "waterspout", "dragonenergy", "flail", "reversal")
/** Moves that spend a turn charging or recharging whatever the weather. */
internal val SLOW_MOVES = setOf("skyattack", "fly", "bounce", "dig", "dive", "phantomforce", "shadowforce", "meteorbeam", "futuresight", "focuspunch", "hyperbeam", "gigaimpact", "steelroller")
internal val PIVOTS = setOf("uturn", "voltswitch", "flipturn", "partingshot")
internal val PIERCE_PROTECT = setOf("phantomforce", "shadowforce", "hyperspacehole", "hyperspacefury", "feint")

internal val POWDER = setOf("sleeppowder", "spore", "stunspore", "poisonpowder", "cottonspore", "magicpowder")
internal val NO_SLEEP = setOf("insomnia", "vitalspirit", "sweetveil", "purifyingsalt", "comatose")
/** Abilities that stop priority moves aimed at their side. */
internal val PRIORITY_WALLS = setOf("armortail", "queenlymajesty", "dazzling")
/** Abilities that ignore Follow Me and Rage Powder. */
internal val TRACKERS = setOf("stalwart", "propellertail")
internal val TYPE_MAGNETS = mapOf("lightningrod" to "Electric", "stormdrain" to "Water")
/** Abilities a foe cannot lower the stats of. */
internal val DROP_PROOF = setOf("clearbody", "whitesmoke", "fullmetalbody", "mirrorarmor")
