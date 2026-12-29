package app.pokihelp.core.domain.pro.live

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.core.domain.pro.BattleView
import app.pokihelp.core.domain.pro.LiveHit
import app.pokihelp.core.domain.pro.fieldFor
import app.pokihelp.feature.calc.CalcInputs

/**
 * One pair in full: every known attack each way, best first, both Speeds as they are now (theirs with its likeliest set), and the pair
 * for the calculator, my hit into theirs. The same numbers as [liveMatchups], which keeps only the best of each side.
 */
class PairNumbers(val mine: List<LiveHit>, val theirs: List<LiveHit>, val mySpeed: Int, val theirSpeed: Int, val myForm: Species, val theirForm: Species, val calc: CalcInputs)

/** The numbers of my position [mine] and theirs [theirs]; null when one of them is empty. At most [max] moves a side. */
fun pairNumbers(data: GameData, view: BattleView, mine: Int, theirs: Int, max: Int = 4): PairNumbers? {
    val ctx = BattleContext(data, view)
    val me = ctx.me.getOrNull(mine) ?: return null
    val foe = ctx.foes.getOrNull(theirs) ?: return null
    fun ranked(l: List<Scored>, check: (Scored) -> Scored) = l.sortedWith(compareBy({ it.hit.charges }, { -it.hit.koChance }, { -it.mean })).take(max).map { check(it).hit }
    val my = ranked(ctx.myMoves(me).filter { calcSupports(it) }.mapNotNull { scoreMine(ctx, me, it, foe) }) { checkMine(ctx, me, foe, it) }
    val their = ranked(foe.moves.mapNotNull { scoreTheirs(ctx, foe, it, me) }) { checkTheirs(ctx, foe, me, it) }
    val top = foe.sets.first()
    // The calculator has one stage a side and no list of Intimidate drops: they count into the stage.
    val attacker = me.side.copy(moveId = my.firstOrNull()?.moveId ?: me.side.moveId, boost = (me.mon.atkStage - me.mon.intimidated).coerceIn(-6, 6), atkOnly = false, intimidated = 0)
    val defender = top.side.copy(moveId = their.firstOrNull()?.moveId, intimidated = 0)
    return PairNumbers(my, their, me.speed, top.speed, me.form, top.form, CalcInputs(attacker, defender, fieldFor(view.field, mineDefends = false), view.field.myTailwind, view.field.trickRoom))
}

/** What one use of [moveId] does, by who uses it: [mine] into their position [target], or their position [user] into mine. Null when it can't be worked out. */
fun moveNumbers(data: GameData, view: BattleView, mine: Boolean, user: Int, moveId: String, target: Int): LiveHit? {
    val ctx = BattleContext(data, view)
    val move = data.movesById[moveId]?.takeIf { calcSupports(it) } ?: return null
    val me = ctx.me.getOrNull(if (mine) user else target) ?: return null
    val foe = ctx.foes.getOrNull(if (mine) target else user) ?: return null
    return (if (mine) scoreMine(ctx, me, move, foe)?.let { checkMine(ctx, me, foe, it) } else scoreTheirs(ctx, foe, move, me)?.let { checkTheirs(ctx, foe, me, it) })?.hit
}
