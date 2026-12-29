package app.pokihelp.core.domain.pro.live

import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.WEATHER_SETTERS
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.core.domain.pro.LiveHit
import app.pokihelp.core.domain.pro.LiveMatchup

/** A move's weighted numbers against one opponent: [hit] for the screen, [mean] (percent) to break KO ties. */
class Scored(val move: Move, val hit: LiveHit, val mean: Double)

/**
 * Spec 6.2: for each pair (my active i, their active j), my best and their best hit and the chance they move first. Damage per set
 * over the top 8 sets; KO chance is one use against current HP (Sitrus when held), times accuracy. Who moves first counts every set.
 */
fun liveMatchups(ctx: BattleContext): List<LiveMatchup> = ctx.me.filterNotNull().flatMap { m ->
    ctx.foes.filterNotNull().map { foe ->
        val mine = myBest(ctx, m, foe)
        val theirs = theirBest(ctx, foe, m)
        val myPriority = ctx.myPriority(m, mine?.move)
        val first = foe.allSpeeds.sumOf { s -> s.p * ctx.theyFirst(myPriority, ctx.theirPriority(foe, s.ability, theirs?.move), m.speed, s.speed) }
        LiveMatchup(m.pos, foe.pos, mine?.hit, theirs?.hit, first.coerceIn(0.0, 1.0))
    }
}

/** A hit that lands this turn first, then the likelier KO, then more damage. */
private val best = compareBy<Scored>({ it.hit.charges }, { -it.hit.koChance }, { -it.mean })

/** My supported damaging move ranked by [best] (ties: slot order). */
fun myBest(ctx: BattleContext, m: Me, foe: Foe): Scored? =
    ctx.myMoves(m).filter { calcSupports(it) }.mapNotNull { mv -> scoreMine(ctx, m, mv, foe) }.minWithOrNull(best)?.let { checkMine(ctx, m, foe, it) }

/** My hit [s] with the sets left out looked at, when it is close to sure. */
internal fun checkMine(ctx: BattleContext, m: Me, foe: Foe, s: Scored): Scored =
    if (sureForAll(s.hit) { ctx.survivors(foe, s.move, theyDefend = true).all { f -> koOnce(ctx.mine(m, s.move, f), f.hp, f.sitrus) >= SURE } }) s.coversAll() else s

/** Their known attack ranked by [best], into my exact build and current HP. */
fun theirBest(ctx: BattleContext, foe: Foe, m: Me): Scored? =
    foe.moves.mapNotNull { mv -> scoreTheirs(ctx, foe, mv, m) }.minWithOrNull(best)?.let { checkTheirs(ctx, foe, m, it) }

/** The same for their hit [s] on me. */
internal fun checkTheirs(ctx: BattleContext, foe: Foe, m: Me, s: Scored): Scored =
    if (sureForAll(s.hit) { ctx.survivors(foe, s.move, theyDefend = false).all { f -> koOnce(ctx.theirs(f, s.move, m.side), m.hp, m.sitrus) >= SURE } }) s.coversAll() else s

/** A KO this sure for the top sets counts as sure for all of them; then the sets left out are checked ([BattleContext.survivors]). */
private const val SURE = 1 - 1e-9

/** Only a near-certain chance from part of the belief is worth checking: below that the cap never applies. */
private inline fun sureForAll(h: LiveHit, restKoed: () -> Boolean) = h.share < 1.0 && h.koChance >= 0.9 && restKoed()

/** No set left out can survive: the numbers stand for all of them, so no "likely" cap ([cappedChance]). */
private fun Scored.coversAll() = Scored(move, hit.copy(share = 1.0), mean)

fun scoreMine(ctx: BattleContext, m: Me, move: Move, foe: Foe): Scored? =
    scored(move, foe.sets.map { f -> Row(f.p, ctx.mine(m, move, f), f.hp, f.sitrus) }, foe.share,
        charges(move, ctx.field.weather, m.mon.slot.item.takeUnless { m.mon.itemGone }, m.ability))

fun scoreTheirs(ctx: BattleContext, foe: Foe, move: Move, m: Me): Scored? =
    scored(move, foe.sets.map { f -> Row(f.p, ctx.theirs(f, move, m.side), m.hp, m.sitrus) }, foe.share,
        foe.sets.first().let { top -> charges(move, weatherWhenIn(ctx, foe, top), top.set.item.takeUnless { foe.mon.state.itemGone }, top.ability) })

/** The weather [foe] attacks in: a Mega that has yet to evolve does so before it moves and sets its own (Mega Charizard Y's sun). */
private fun weatherWhenIn(ctx: BattleContext, foe: Foe, top: FoeSet): Weather =
    WEATHER_SETTERS[top.ability]?.takeIf { top.form.isMega && !foe.mon.state.mega } ?: ctx.field.weather

/** One set's damage: [p] over the top sets, against [hp] current HP. */
private class Row(val p: Double, val d: MoveDamage, val hp: Int, val sitrus: Boolean)

/** Weighted numbers over the rows (heaviest first); null when the move does nothing to any set. */
private fun scored(move: Move, rows: List<Row>, share: Double, charges: Boolean): Scored? {
    if (rows.isEmpty() || rows.all { it.d.effectiveness == 0.0 }) return null
    val ko = rows.sumOf { it.p * koOnce(it.d, it.hp, it.sitrus) * accuracyOf(it.d) }
    val mean = rows.sumOf { it.p * meanDamage(it.d) * 100.0 / it.d.defenderHp }
    val top = rows.first()
    val (fewest, most) = hitsToKo(top.d, top.hp, top.sitrus)
    return Scored(move, LiveHit(
        move.id, top.d.minPercent, top.d.maxPercent, rows.minOf { it.d.minPercent }, rows.maxOf { it.d.maxPercent }, ko, accuracyOf(top.d),
        share, fewest, most, charges,
    ), mean)
}
