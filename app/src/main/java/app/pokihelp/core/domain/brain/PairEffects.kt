package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.DamageResult
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.RESIST_BERRIES
import app.pokihelp.core.domain.damage.SELF_LOWERING
import app.pokihelp.core.domain.damage.StatDrop
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.calcDamage
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.core.domain.damage.statDropBoosts
import app.pokihelp.feature.calc.SETUP_MOVES as SETUP_STAGES

// What moves do besides damage, for PairFight. The move data only says it in words, so the numbers stand here.

/** Moves whose whole job is a status, and the attacks that always give one. */
internal val STATUS_GIVEN: Map<String, Status> = mapOf(
    "willowisp" to Status.BURN, "inferno" to Status.BURN,
    "thunderwave" to Status.PARALYSIS, "glare" to Status.PARALYSIS, "stunspore" to Status.PARALYSIS, "nuzzle" to Status.PARALYSIS, "zapcannon" to Status.PARALYSIS,
    "spore" to Status.SLEEP, "sleeppowder" to Status.SLEEP, "hypnosis" to Status.SLEEP, "sing" to Status.SLEEP,
)

/** Stages a move always takes off its target. */
internal val FOE_DROPS: Map<String, Map<Stat, Int>> = SPEED_DROP_MOVES.associateWith { mapOf(Stat.SPE to if (it == "scaryface") 2 else 1) } + mapOf(
    "partingshot" to mapOf(Stat.ATK to 1, Stat.SPA to 1), "charm" to mapOf(Stat.ATK to 2), "featherdance" to mapOf(Stat.ATK to 2),
    "eerieimpulse" to mapOf(Stat.SPA to 2), "faketears" to mapOf(Stat.SPD to 2), "screech" to mapOf(Stat.DEF to 2),
    "snarl" to mapOf(Stat.SPA to 1), "strugglebug" to mapOf(Stat.SPA to 1), "mysticalfire" to mapOf(Stat.SPA to 1), "spiritbreak" to mapOf(Stat.SPA to 1),
    "skittersmack" to mapOf(Stat.SPA to 1), "breakingswipe" to mapOf(Stat.ATK to 1), "lunge" to mapOf(Stat.ATK to 1), "tropkick" to mapOf(Stat.ATK to 1),
    "chillingwater" to mapOf(Stat.ATK to 1), "firelash" to mapOf(Stat.DEF to 1), "appleacid" to mapOf(Stat.SPD to 1),
    "acidspray" to mapOf(Stat.SPD to 2), "luminacrash" to mapOf(Stat.SPD to 2), "memento" to mapOf(Stat.ATK to 2, Stat.SPA to 2),
)

/** Moves that make their user faint. The model plays the ones that also hit or weaken a foe; it has no bench, so not Healing Wish. */
internal val SELF_KO_MOVES = setOf("explosion", "selfdestruct", "mistyexplosion", "memento", "healingwish", "finalgambit")

/** Weakness Policy: +2 Attack and Sp. Atk, once, after a super-effective hit. */
internal const val WEAKNESS_POLICY = "weaknesspolicy"
/** Justified: +1 Attack per Dark hit taken. */
internal const val JUSTIFIED = "justified"
internal const val BEAT_UP = "beatup"
internal const val UNNERVE = "unnerve"
internal const val STEELY_SPIRIT = "steelyspirit"
internal const val KNOCK_OFF = "knockoff"

/** Items a [KNOCK_OFF] takes that a battle plays as used up: the ones that work once. */
internal val ONE_USE_ITEMS = RESIST_BERRIES.keys + setOf("sitrusberry", "lumberry", "focussash", "whiteherb", "mentalherb", WEAKNESS_POLICY)

/** The most Pokémon that add a hit to [BEAT_UP]: the four brought to a Doubles battle. */
internal const val BEAT_UP_HITS = 4

/**
 * [giver]'s [BEAT_UP] ([move]) into its own partner [taker], one hit per healthy member: each has the power its helper's base Attack
 * gives (a tenth of it, plus 5). [helpers]: the ones known to stand, [giver] first; up to [hits] in all, the missing ones as the mean
 * of the known.
 */
internal fun beatUpHits(data: GameData, move: Move, giver: Member, taker: Member, helpers: List<Member>, hits: Int = BEAT_UP_HITS): List<DamageResult> {
    val known = helpers.take(hits).map { it.species.baseStats.atk / 10 + 5 } // a Mega counts as the form it came from
    val powers = known + List(hits - known.size) { known.average().toInt() }
    return powers.map { calcDamage(giver.attacker, taker.defender, move.copy(power = it), Field(doubles = true), data.typeChart) }
}

/** Stages an attack changes on its own user when it lands, besides [SELF_LOWERING]'s. */
private val OWN_CHANGES: Map<String, Map<Stat, Int>> = mapOf(
    "closecombat" to mapOf(Stat.DEF to -1, Stat.SPD to -1), "armorcannon" to mapOf(Stat.DEF to -1, Stat.SPD to -1),
    "headlongrush" to mapOf(Stat.DEF to -1, Stat.SPD to -1), "superpower" to mapOf(Stat.DEF to -1), "clangingscales" to mapOf(Stat.DEF to -1),
    "hammerarm" to mapOf(Stat.SPE to -1), "icehammer" to mapOf(Stat.SPE to -1),
    "torchsong" to mapOf(Stat.SPA to 1), "flamecharge" to mapOf(Stat.SPE to 1), "trailblaze" to mapOf(Stat.SPE to 1), "aquastep" to mapOf(Stat.SPE to 1),
    "psyshieldbash" to mapOf(Stat.DEF to 1), "electroshot" to mapOf(Stat.SPA to 1), "meteorbeam" to mapOf(Stat.SPA to 1),
)

/** Their raise comes before the hit, so it counts for that hit too. */
internal val RAISES_FIRST = setOf("electroshot", "meteorbeam")

private val BOOSTS = SETUP_STAGES + ("clangoroussoul" to mapOf(Stat.ATK to 1, Stat.DEF to 1, Stat.SPA to 1, Stat.SPD to 1, Stat.SPE to 1))
internal const val COACHING = "coaching"
private val COACHED = mapOf(Stat.ATK to 1, Stat.DEF to 1)

/** Set-up worth a turn here: it raises an attacking stat or Speed. */
internal fun setsUp(move: Move): Boolean = move.category == "Status" && BOOSTS[move.id]?.any { it.value > 0 && it.key in setOf(Stat.ATK, Stat.SPA, Stat.SPE) } == true

/** What using a move costs its user, as a share of full HP. */
internal val HP_COST: Map<String, Double> = mapOf("clangoroussoul" to 1.0 / 3, "steelbeam" to 0.5)
/** Heal half the user's HP whatever the weather. */
internal val HALF_HEAL = setOf("recover", "roost", "softboiled", "slackoff", "milkdrink")
private val CRASH_MOVES = setOf("axekick", "highjumpkick", "supercellslam")

/** The share of the damage dealt that [move] costs a user with [ability]. */
internal fun recoilOf(move: Move, ability: String?): Double = when {
    !move.recoil || move.id in CRASH_MOVES || ability == "rockhead" || ability == "magicguard" -> 0.0
    move.id == "headsmash" || move.id == "lightofruin" -> 1.0 / 2
    move.id == "wildcharge" -> 1.0 / 4
    else -> 1.0 / 3
}

/** The share of the damage dealt that [move] heals its user. */
internal fun drainOf(move: Move): Double = if (move.category == "Status" || !move.has("heal")) 0.0 else if (move.id == "drainingkiss") 0.75 else 0.5

/** The stats a battle tracks stages for, in the order the stage arrays use. */
internal val STAGED = listOf(Stat.ATK, Stat.SPA, Stat.DEF, Stat.SPD, Stat.SPE)

private fun stages(change: Map<Stat, Int>): IntArray? = IntArray(STAGED.size) { change[STAGED[it]] ?: 0 }.takeIf { a -> a.any { it != 0 } }
private fun times(ability: String?) = when (ability) { "contrary" -> -1; "simple" -> 2; else -> 1 }

/** The stages [move] leaves on the Pokémon it raises or its own user, by [STAGED]; null for none. */
internal fun ownStages(move: Move, ability: String?): IntArray? {
    val change = when {
        move.id == COACHING -> COACHED
        move.category == "Status" -> BOOSTS[move.id].orEmpty()
        // A raise from an attack is an added effect: Sheer Force trades it away.
        else -> OWN_CHANGES[move.id].orEmpty().filterValues { it < 0 || ability != "sheerforce" || move.id in RAISES_FIRST } +
            (SELF_LOWERING[move.id]?.let { mapOf(offenseStat(move) to -it) }.orEmpty())
    }
    return stages(change.mapValues { it.value * times(ability) })
}

/** What a Weakness Policy does to its holder with [ability], by [STAGED]. */
internal fun policyStages(ability: String?): IntArray = stages(mapOf(Stat.ATK to 2 * times(ability), Stat.SPA to 2 * times(ability)))!!

/**
 * The stages [move] takes off a foe with ability [target], by [STAGED]; null when nothing changes. Which abilities stop, turn or answer a drop
 * is [statDropBoosts]' rule for Snarl. [mold]: the user has Mold Breaker.
 */
internal fun foeStages(move: Move, target: String?, mold: Boolean): IntArray? {
    val drops = FOE_DROPS[move.id] ?: return null
    // Mold Breaker gets past Clear Body, Contrary and Simple, not past the answers.
    val ability = target.takeIf { !mold || it == "defiant" || it == "competitive" }
    if (statDropBoosts(StatDrop.SNARL, ability).isEmpty()) return null
    val change = drops.mapValuesTo(HashMap()) { -it.value * times(ability) }
    val answer = when (ability) { "defiant" -> Stat.ATK; "competitive" -> Stat.SPA; else -> null }
    if (answer != null) change[answer] = (change[answer] ?: 0) + 2
    return stages(change)
}
