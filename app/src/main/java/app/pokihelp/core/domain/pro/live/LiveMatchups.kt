package app.pokihelp.core.domain.pro.live

import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.core.domain.pro.LiveHit
import app.pokihelp.core.domain.pro.LiveMatchup

/** A move's weighted numbers against one opponent: [hit] for the screen, [mean] (percent) to break KO ties. */
class Scored(val move: Move, val hit: LiveHit, val mean: Double)

/**
 * Spec 6.2: for each pair (my active i, their active j), my best and their best hit and the chance they move first. Damage per set
 * over the top 8 sets; KO chance is one use against current HP (Sitrus when held), times accuracy.
 */
fun liveMatchups(ctx: BattleContext): List<LiveMatchup> = ctx.me.filterNotNull().flatMap { m ->
    ctx.foes.filterNotNull().map { foe ->
        val mine = myBest(ctx, m, foe)
        val theirs = theirBest(ctx, foe, m)
        val first = foe.sets.sumOf { f ->
            f.p * ctx.theyFirst(ctx.myPriority(m, mine?.move), ctx.theirPriority(foe, f, theirs?.move), m.speed, f.speed)
        }
        LiveMatchup(m.pos, foe.pos, mine?.hit, theirs?.hit, first.coerceIn(0.0, 1.0))
    }
}

private val best = compareBy<Scored>({ -it.hit.koChance }, { -it.mean })

/** My supported damaging move with the highest weighted KO chance (ties: higher mean damage, then slot order). */
fun myBest(ctx: BattleContext, m: Me, foe: Foe): Scored? =
    ctx.myMoves(m).filter { calcSupports(it) }.mapNotNull { mv -> scoreMine(ctx, m, mv, foe) }.minWithOrNull(best)

/** Their known attack with the highest weighted KO chance into my exact build and current HP. */
fun theirBest(ctx: BattleContext, foe: Foe, m: Me): Scored? =
    foe.moves.mapNotNull { mv -> scoreTheirs(ctx, foe, mv, m) }.minWithOrNull(best)

fun scoreMine(ctx: BattleContext, m: Me, move: Move, foe: Foe): Scored? =
    scored(move, foe.sets.map { f -> Row(f.p, f.beliefP, ctx.mine(m, move, f), f.hp, f.sitrus) })

fun scoreTheirs(ctx: BattleContext, foe: Foe, move: Move, m: Me): Scored? =
    scored(move, foe.sets.map { f -> Row(f.p, f.beliefP, ctx.theirs(f, move, m.side), m.hp, m.sitrus) })

/** One set's damage: [p] over the top sets, [beliefP] in the belief, against [hp] current HP. */
private class Row(val p: Double, val beliefP: Double, val d: MoveDamage, val hp: Int, val sitrus: Boolean)

/** Weighted numbers over the rows (heaviest first); null when the move does nothing to any set. */
private fun scored(move: Move, rows: List<Row>): Scored? {
    if (rows.isEmpty() || rows.all { it.d.effectiveness == 0.0 }) return null
    val ko = rows.sumOf { it.p * koOnce(it.d, it.hp, it.sitrus) * accuracyOf(it.d) }
    val mean = rows.sumOf { it.p * meanDamage(it.d) * 100.0 / it.d.defenderHp }
    val top = rows.first().d
    val wide = rows.filter { it.beliefP >= RANGE_MIN_P }.ifEmpty { rows.take(1) }
    return Scored(move, LiveHit(move.id, top.minPercent, top.maxPercent, wide.minOf { it.d.minPercent }, wide.maxOf { it.d.maxPercent }, ko, accuracyOf(top)), mean)
}
