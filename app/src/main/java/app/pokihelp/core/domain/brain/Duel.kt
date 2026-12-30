package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.effectivePriority
import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.damage.FIRST_TURN_MOVES
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.RESIST_BERRIES
import app.pokihelp.core.domain.damage.WEATHER_NEGATE
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.NEEDS_FOE_ATTACK
import app.pokihelp.core.domain.damage.suckerPunchSure
import app.pokihelp.core.domain.damage.calcMoveDamage
import app.pokihelp.core.domain.pro.live.charges
import app.pokihelp.core.domain.pro.live.meanDamage
import app.pokihelp.core.domain.pro.prep.takesSandChip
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
    /** Doubles: the move hits both foes (Heat Wave, Rock Slide), so it also hurts the partner. */
    val spread: Boolean = false,
    /** One use would KO; only the target's Focus Sash makes it two. */
    val sashed: Boolean = false,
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

/** A move this sure (90%) counts as sure enough to prefer for what else it does ([HIT_ORDER]). */
internal const val SURE_ENOUGH = 0.9

/**
 * Best hit first: fewer uses, then higher priority, then a sure-enough move ([SURE_ENOUGH]) over a less sure one, then among sure-enough
 * moves a spread move (it also hurts the foe's partner: Heat Wave over Flash Cannon at the same hits; coordinator 2026-12-27), then the
 * surer move, then more damage, then id.
 */
private val HIT_ORDER: Comparator<DuelHit> = compareBy<DuelHit>(
    { it.uses ?: Int.MAX_VALUE }, { -it.priority }, { if (it.accuracy >= SURE_ENOUGH) 0 else 1 },
    { if (it.spread && it.accuracy >= SURE_ENOUGH) 0 else 1 }, { -it.accuracy }, { -it.mean }, { it.moveId },
)

/** " (80% to hit)" for a move that can miss, else empty. */
fun hitNote(hit: DuelHit): String = if (hit.accuracy < 1.0) " (${(hit.accuracy * 100).roundToInt()}% to hit)" else ""

/** a against b (spec 5.3). [value]: 1 wins, 0.5 speed tie, 0 loses. [trOrder]: who moves first under Trick Room. */
data class DuelResult(
    val mine: DuelHit?, val theirs: DuelHit?, val order: Order, val matchup: Matchup, val trMatchup: Matchup = matchup, val trOrder: Order = order,
    /** The Speeds the order was read from (weather speed abilities and Unburden counted); 0 when not given. */
    val mySpeed: Int = 0, val theirSpeed: Int = 0,
) {
    val value: Double get() = cellValue(matchup)
    /** The same two hits with Speed order reversed (Trick Room); priority still goes first. */
    val trValue: Double get() = cellValue(trMatchup)
}

fun cellValue(m: Matchup): Double = when (m) { Matchup.WINS -> 1.0; Matchup.SPEED_TIE -> 0.5; Matchup.LOSES -> 0.0 }

/**
 * Uses to KO [b] with its one-use item counted once, as in the calc: a resist Berry halves the first hit only, a Focus Sash lives one
 * single hit from full HP (a move of several hits gets past it). [uses] when neither applies. [full]: expected damage per use while the
 * item holds.
 */
private fun usesOnce(b: Member, d: MoveDamage, uses: Int, full: Double, power: Double, acc: Double): Int {
    val item = b.slot.item ?: return uses
    if (d.sash) return if (uses == 1 && d.counts.keys.max() == 1) 2 else uses
    if (uses == 1 || d.hits.firstOrNull()?.effects?.none { it.id == item } != false || item !in RESIST_BERRIES) return uses
    // The first hit is halved; every later one lands in full.
    val later = full + d.hits[0].rolls.average() * power * acc
    return 1 + ceil((d.defenderHp - full) / later).toInt()
}

/**
 * [a]'s best hit on [b] through the calc's own damage path. Mean damage, not the exact KO program: the search runs tens of
 * thousands of duels (Ruling in the spec). A Sitrus Berry adds a quarter of HP when more than one use is needed. [hampered]: [a]'s
 * [Member.drawback] holds (Slow Start halves its Attack through the calc's own switch; Truant's hits count half).
 */
fun bestDuelHit(
    data: GameData, a: Member, b: Member, doubles: Boolean, hampered: Boolean = false, weather: Weather? = null,
    /** False works every hit out again, for the test that keeping them changes nothing. */
    kept: Boolean = true,
    /**
     * Electro Shot without rain and Solar Beam without sun take two turns a hit. For the player's own side, whose team is known; a foe is
     * read as its team plays it, with the weather there.
     */
    charging: Boolean = false,
): DuelHit? {
    val field = Field(doubles = doubles, weather = weather ?: duelWeather(a, b))
    val d0 = a.drawback?.takeIf { hampered }
    val attacker = (if (b.ability == INTIMIDATE) a.attackerIntimidated else a.attacker).let { if (d0?.halfAtkSpe == true) it.copy(abilityOn = true) else it }
    val power = d0?.duelPower ?: 1.0
    // Sucker Punch counts only into a Pokémon that attacks every turn (suckerPunchSure): never a support or setup one.
    val sucker = suckerPunchSure(b.coverage.count { it.id != FAKE_OUT }, b.status.count { it.id !in PROTECT_MOVES }, b.moves.any { it.id in SETUP_MOVES })
    var best: DuelHit? = null
    fun work(move: Move): DuelHit? {
        // damageOf's own engine call, with both battlers built once per member instead of per move.
        val d = calcMoveDamage(attacker, b.defender, move, field, data.typeChart)
        if (d.effectiveness == 0.0) return null
        // Weighted by how many hits land: a 2-5 hit move averages 3.1 hits, not its most.
        val mean = meanDamage(d) * power
        if (mean <= 0.0) return null
        val hp = d.defenderHp
        // Expected damage: a move that misses one time in five lands 80% of its damage per use (coordinator 2026-12-27).
        val acc = hitChance(move, a.ability)
        val expected = mean * acc
        var uses = ceil(hp / expected).toInt()
        if (uses > 1 && b.slot.item == "sitrusberry") uses = ceil((hp + hp / 4) / expected).toInt()
        val plain = uses
        uses = usesOnce(b, d, uses, expected, power, acc)
        // Fake Out works on the first turn out only: it counts when one use is enough.
        if (move.id in FIRST_TURN_MOVES && uses > 1) return null
        return DuelHit(move.id, uses.takeIf { it <= MAX_HITS }, mean, effectivePriority(move, a.ability, 100.0, Terrain.NONE), d.minPercent * power, d.maxPercent * power, acc,
            spread = doubles && move.target == "allAdjacentFoes", sashed = d.sash && uses > plain)
    }
    for (move in a.damaging) {
        if (move.id in NEEDS_FOE_ATTACK && !sucker) continue
        // A drawback changes the attacker itself: those few are not kept.
        val hit = (if (d0 != null || !kept) work(move) else HitCache.hit(data, a, b, move, field, b.ability == INTIMIDATE) { work(move) })
            ?.let { h -> if (charging && charges(move, field.weather, a.slot.item, a.ability)) h.copy(uses = h.uses?.let { it * 2 }?.takeIf { it <= MAX_HITS }) else h } ?: continue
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

/** Speed abilities that double their holder's Speed in their weather. */
internal val WEATHER_SPEED = mapOf("swiftswim" to Weather.RAIN, "chlorophyll" to Weather.SUN, "sandrush" to Weather.SAND, "slushrush" to Weather.SNOW)

/** Its own moves that lower its stats: a White Herb goes on the first one. */
private val SELF_DROP_MOVES = setOf(
    "closecombat", "superpower", "overheat", "dracometeor", "leafstorm", "makeitrain", "fleurcannon", "psychoboost", "vcreate",
    "hammerarm", "icehammer", "clangingscales", "headlongrush", "armorcannon", "spinout", "dragonascent", "shellsmash",
)

/** When Unburden doubles a Pokémon's Speed in a duel: never, at once (White Herb against Intimidate) or from turn 2 on. */
internal enum class Unburden { NONE, AT_ONCE, FROM_TURN_2 }

/**
 * When [m]'s Unburden fires against [foe]: its White Herb goes at once on Intimidate, else on its own stat-lowering [own] move; a
 * Berry once [foe]'s hits ([theirs]) need more than one to KO it; a Gem on its first attack. Other items stay: no Speed change.
 */
internal fun unburdenOf(m: Member, foe: Member, own: DuelHit?, theirs: DuelHit?): Unburden {
    val item = m.slot.item
    if (m.ability != "unburden" || item == null) return Unburden.NONE
    return when {
        item == "whiteherb" && foe.ability == INTIMIDATE -> Unburden.AT_ONCE
        item == "whiteherb" && own?.moveId in SELF_DROP_MOVES -> Unburden.FROM_TURN_2
        item.endsWith("berry") && (theirs?.uses ?: Int.MAX_VALUE) > 1 -> Unburden.FROM_TURN_2
        item.endsWith("gem") && own != null -> Unburden.FROM_TURN_2
        else -> Unburden.NONE
    }
}

/**
 * [m]'s Speed in a duel: halved while Slow Start holds ([hampered]); doubled by its weather's speed ability in [weather] (Swift Swim,
 * Chlorophyll, Sand Rush, Slush Rush) and by Unburden once its item is gone ([itemGone]).
 */
fun duelSpeed(m: Member, hampered: Boolean, weather: Weather = Weather.NONE, itemGone: Boolean = false): Int {
    var s = if (hampered && m.drawback?.halfAtkSpe == true) m.speed / 2 else m.speed
    if (weather != Weather.NONE && WEATHER_SPEED[m.ability] == weather) s *= 2
    if (itemGone) s *= 2
    return s
}

/**
 * Member [a] against member [b]: higher priority of the two best moves goes first, else Speed (Scarf counted). Order reversed for
 * [DuelResult.trMatchup]. [hamperA] / [hamperB]: that side's ability drawback holds (no partner lifts it). [teamWeather]: the weather a
 * teammate of [a] sets (a Chlorophyll member beside Mega Charizard Y), else the duelists' own ([duelWeather]). [charging]: [a]'s charge
 * moves cost their extra turn ([bestDuelHit]).
 */
fun duel(data: GameData, a: Member, b: Member, doubles: Boolean, hamperA: Boolean = false, hamperB: Boolean = false, teamWeather: Weather? = null, charging: Boolean = false): DuelResult {
    return duelOf(a, b, bestDuelHit(data, a, b, doubles, hamperA, teamWeather, charging = charging), bestDuelHit(data, b, a, doubles, hamperB, teamWeather), hamperA, hamperB, teamWeather)
}

/**
 * [m]'s Focus Sash is gone after its own first turn: [own] costs it HP (recoil, half its HP for Steel Beam, or contact with [foe]'s
 * Rough Skin or Rocky Helmet), or the sand chips it. A Sash only holds from full HP.
 */
private fun breaksOwnSash(m: Member, foe: Member, own: DuelHit?, weather: Weather): Boolean {
    if (m.ability == "magicguard") return false
    if (weather == Weather.SAND && takesSandChip(m.defender)) return true
    val move = own?.let { h -> m.moves.firstOrNull { it.id == h.moveId } } ?: return false
    if (recoilOf(move, m.ability) > 0.0 || move.id in HP_COST) return true
    return move.has("contact") && m.ability != "longreach" && (foe.ability == "roughskin" || foe.ability == "ironbarbs" || foe.slot.item == "rockyhelmet")
}

/** [duel] from the two best hits already worked out. */
internal fun duelOf(a: Member, b: Member, mine: DuelHit?, theirs: DuelHit?, hamperA: Boolean = false, hamperB: Boolean = false, teamWeather: Weather? = null): DuelResult {
    val p1 = mine?.priority ?: 0
    val p2 = theirs?.priority ?: 0
    // The weather either side sets doubles a weather speed ability; Unburden doubles from the turn its item goes. With both sides
    // needing 2+ hits, turn 2's order decides the race, so an Unburden that fires after turn 1 counts then.
    val weather = teamWeather ?: duelWeather(a, b)
    val ua = unburdenOf(a, b, mine, theirs)
    val ub = unburdenOf(b, a, theirs, mine)
    val long = (mine?.uses ?: Int.MAX_VALUE) > 1 && (theirs?.uses ?: Int.MAX_VALUE) > 1
    fun gone(u: Unburden) = u == Unburden.AT_ONCE || u == Unburden.FROM_TURN_2 && long
    val sa = duelSpeed(a, hamperA, weather, gone(ua))
    val sb = duelSpeed(b, hamperB, weather, gone(ub))
    fun orderWith(reversed: Boolean) = duelOrder(p1, p2, sa, sb, reversed)
    val order = orderWith(false)
    val trOrder = orderWith(true)
    // A Sash holder that moves first and loses HP on its own turn no longer has the Sash when the answer comes: one hit is enough. With a
    // KO on its first use there is no answer.
    val bareB = mine?.sashed == true && theirs?.uses != 1 && breaksOwnSash(b, a, theirs, weather)
    val bareA = theirs?.sashed == true && mine?.uses != 1 && breaksOwnSash(a, b, mine, weather)
    fun mineIn(o: Order) = if (bareB && o != Order.FIRST) mine?.copy(uses = 1) else mine
    fun theirsIn(o: Order) = if (bareA && o != Order.LAST) theirs?.copy(uses = 1) else theirs
    fun result(o: Order) = matchupOf(mineIn(o)?.uses, theirsIn(o)?.uses, o)
    return DuelResult(mineIn(order), theirsIn(order), order, result(order), result(trOrder), trOrder, sa, sb)
}
