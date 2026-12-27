package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.effectivePriority
import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.damage.FIRST_TURN_MOVES
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.WEATHER_NEGATE
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.NEEDS_FOE_ATTACK
import app.pokihelp.core.domain.damage.suckerPunchSure
import app.pokihelp.core.domain.damage.calcMoveDamage
import app.pokihelp.core.domain.pro.live.meanDamage
import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.orderOf
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.matchupOf
import app.pokihelp.core.data.Move
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * One side's best move in a duel: uses to KO by expected damage (mean damage times [accuracy]; null above [MAX_HITS]) and the mean
 * damage per use that lands. [minPercent] / [maxPercent]: the same use's lowest and top roll as a percent of the target's HP (the
 * matchup grid reads them). [accuracy]: the chance to hit, 1.0 for a move that never misses.
 */
data class DuelHit(
    val moveId: String, val uses: Int?, val mean: Double, val priority: Int, val minPercent: Double = 0.0, val maxPercent: Double = 0.0,
    val accuracy: Double = 1.0,
)

/**
 * [move]'s chance to hit from [attacker] (coordinator 2026-12-27: "Hydro Pump 80%, Focus Blast 70%"): its accuracy, raised by Compound
 * Eyes, sure with No Guard, and sure for Thunder and Hurricane in the rain or Blizzard in the snow the attacker's own ability sets.
 */
fun hitChance(move: Move, attacker: String?): Double {
    val acc = move.accuracy ?: return 1.0
    if (attacker == "noguard") return 1.0
    if (attacker == "drizzle" && move.id in RAIN_SURE || attacker == "snowwarning" && move.id == "blizzard") return 1.0
    val base = acc / 100.0
    return if (attacker == "compoundeyes") minOf(1.0, base * 1.3) else base
}

private val RAIN_SURE = setOf("thunder", "hurricane")

/** Best hit first: fewer uses, then higher priority, then the surer move, then more damage, then id. */
private val HIT_ORDER: Comparator<DuelHit> = compareBy<DuelHit>({ it.uses ?: Int.MAX_VALUE }, { -it.priority }, { -it.accuracy }, { -it.mean }, { it.moveId })

/** " (80% to hit)" for a move that can miss, else empty. */
fun hitNote(hit: DuelHit): String = if (hit.accuracy < 1.0) " (${(hit.accuracy * 100).roundToInt()}% to hit)" else ""

/** a against b (spec 5.3). [value]: 1 wins, 0.5 speed tie, 0 loses. [trOrder]: who moves first under Trick Room. */
data class DuelResult(val mine: DuelHit?, val theirs: DuelHit?, val order: Order, val matchup: Matchup, val trMatchup: Matchup = matchup, val trOrder: Order = order) {
    val value: Double get() = cellValue(matchup)
    /** The same two hits with Speed order reversed (Trick Room); priority still goes first. */
    val trValue: Double get() = cellValue(trMatchup)
}

fun cellValue(m: Matchup): Double = when (m) { Matchup.WINS -> 1.0; Matchup.SPEED_TIE -> 0.5; Matchup.LOSES -> 0.0 }

/**
 * [a]'s best hit on [b] through the calc's own damage path. Mean damage, not the exact KO program: the search runs tens of
 * thousands of duels (Ruling in the spec). A Sitrus Berry adds a quarter of HP when more than one use is needed. [hampered]: [a]'s
 * [Member.drawback] holds (Slow Start halves its Attack through the calc's own switch; Truant's hits count half).
 */
fun bestDuelHit(data: GameData, a: Member, b: Member, doubles: Boolean, hampered: Boolean = false): DuelHit? {
    val field = Field(doubles = doubles, weather = duelWeather(a, b))
    val d0 = a.drawback?.takeIf { hampered }
    val attacker = (if (b.ability == INTIMIDATE) a.attackerIntimidated else a.attacker).let { if (d0?.halfAtkSpe == true) it.copy(abilityOn = true) else it }
    val power = d0?.duelPower ?: 1.0
    // Sucker Punch counts only into a Pokémon that attacks every turn (suckerPunchSure): never a support or setup one.
    val sucker = suckerPunchSure(b.coverage.count { it.id != FAKE_OUT }, b.status.count { it.id !in PROTECT_MOVES }, b.moves.any { it.id in SETUP_MOVES })
    var best: DuelHit? = null
    for (move in a.damaging) {
        if (move.id in NEEDS_FOE_ATTACK && !sucker) continue
        // damageOf's own engine call, with both battlers built once per member instead of per move.
        val d = calcMoveDamage(attacker, b.defender, move, field, data.typeChart)
        if (d.effectiveness == 0.0) continue
        // Weighted by how many hits land: a 2-5 hit move averages 3.1 hits, not its most.
        val mean = meanDamage(d) * power
        if (mean <= 0.0) continue
        val hp = d.defenderHp
        // Expected damage: a move that misses one time in five lands 80% of its damage per use (coordinator 2026-12-27).
        val acc = hitChance(move, a.ability)
        val expected = mean * acc
        var uses = ceil(hp / expected).toInt()
        if (uses > 1 && b.slot.item == "sitrusberry") uses = ceil((hp + hp / 4) / expected).toInt()
        // Fake Out works on the first turn out only: it counts when one use is enough.
        if (move.id in FIRST_TURN_MOVES && uses > 1) continue
        val hit = DuelHit(move.id, uses.takeIf { it <= MAX_HITS }, mean, effectivePriority(move, a.ability, 100.0, Terrain.NONE), d.minPercent * power, d.maxPercent * power, acc)
        val cur = best
        // Same hits to KO: the move that goes first wins the duel more often (Sucker Punch over Kowtow Cleave), so priority comes before
        // damage (coordinator 2026-12-27: dropping Kowtow Cleave must not "win" a duel Sucker Punch already won); then the move that
        // doesn't miss.
        if (cur == null || HIT_ORDER.compare(hit, cur) < 0) best = hit
    }
    return best
}

/**
 * The weather a duel between [a] and [b] is fought in: the one either sets by ability (Drought on Mega Charizard Y halves Water hits on
 * it). Both set one: the slower setter's, whose ability goes last and stays. None while Cloud Nine or Air Lock is out (coach 2026-12-27).
 */
internal fun duelWeather(a: Member, b: Member): Weather {
    if (a.ability in WEATHER_NEGATE || b.ability in WEATHER_NEGATE) return Weather.NONE
    val wa = abilityWeather(a.ability)
    val wb = abilityWeather(b.ability)
    return when {
        wa == null -> wb ?: Weather.NONE
        wb == null -> wa
        else -> if (a.speed < b.speed) wa else wb
    }
}

private fun abilityWeather(ability: String?): Weather? = when (FIELD_SETTER_ABILITIES[ability]) {
    FieldKind.SUN -> Weather.SUN
    FieldKind.RAIN -> Weather.RAIN
    FieldKind.SAND -> Weather.SAND
    FieldKind.SNOW -> Weather.SNOW
    else -> null
}

/** Who moves first: the higher priority, else the faster ([trickRoom]: the slower); equal Speed is a tie. */
fun duelOrder(myPriority: Int, theirPriority: Int, mySpeed: Int, theirSpeed: Int, trickRoom: Boolean): Order = when {
    myPriority > theirPriority -> Order.FIRST
    myPriority < theirPriority -> Order.LAST
    else -> orderOf(mySpeed, theirSpeed, reversed = trickRoom)
}

/** [m]'s Speed in a duel: halved while Slow Start holds ([hampered]). */
fun duelSpeed(m: Member, hampered: Boolean): Int = if (hampered && m.drawback?.halfAtkSpe == true) m.speed / 2 else m.speed

/**
 * Member [a] against member [b]: higher priority of the two best moves goes first, else Speed (Scarf counted). Order reversed for
 * [DuelResult.trMatchup]. [hamperA] / [hamperB]: that side's ability drawback holds (no partner lifts it).
 */
fun duel(data: GameData, a: Member, b: Member, doubles: Boolean, hamperA: Boolean = false, hamperB: Boolean = false): DuelResult {
    val mine = bestDuelHit(data, a, b, doubles, hamperA)
    val theirs = bestDuelHit(data, b, a, doubles, hamperB)
    val p1 = mine?.priority ?: 0
    val p2 = theirs?.priority ?: 0
    fun orderWith(reversed: Boolean) = duelOrder(p1, p2, duelSpeed(a, hamperA), duelSpeed(b, hamperB), reversed)
    val order = orderWith(false)
    val trOrder = orderWith(true)
    return DuelResult(mine, theirs, order, matchupOf(mine?.uses, theirs?.uses, order), matchupOf(mine?.uses, theirs?.uses, trOrder), trOrder)
}
