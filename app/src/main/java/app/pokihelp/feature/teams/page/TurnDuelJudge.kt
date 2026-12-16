package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.brain.Duel
import app.pokihelp.core.domain.brain.DuelHit
import app.pokihelp.core.domain.brain.Fighter
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.pro.priorityOf
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.abilityOf
import app.pokihelp.feature.calc.attackerBattler
import app.pokihelp.feature.calc.intimidates
import app.pokihelp.feature.calc.sideSpeed
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.Threat
import app.pokihelp.feature.teams.moveCatch

/** The turn-by-turn duel of `core/domain/brain` as this page's [DuelJudge]. Moves that charge, fail when hit, or work once stay out. */
val turnDuelJudge = DuelJudge { data, mine, theirs, field ->
    fun fighter(t: Threat, other: Side): Fighter {
        val moves = t.moves.filter { it !in ONE_USE_MOVES && it !in SELF_KO_MOVES && moveCatch(data, t.side, it, field) == null }.map(data.movesById::getValue)
        // attackerBattler only reads the move for a boost stepper, which is 0 here.
        val battler: Battler = attackerBattler(data, t.side, data.movesById.values.first(), intimidates(data, other))
        return Fighter(battler, moves, t.side.item == "sitrusberry")
    }
    fun ability(s: Side) = abilityOf(s, data.speciesById.getValue(s.speciesId))
    val inputs = CalcInputs(mine.side, theirs.side, field)
    val d = Duel(data, fighter(mine, theirs.side), fighter(theirs, mine.side), field)
        .result(sideSpeed(data, inputs, mine.side, false), sideSpeed(data, inputs, theirs.side, false)) { m, isMine, hp -> (if (isMine) mine.side else theirs.side).let { s -> priorityOf(m, ability(s), hp * 100, if (groundedSide(data, s)) field.terrain else Terrain.NONE) } } // Grassy Glide: grounded users only
    fun hp(s: Side) = attackerBattler(data, s, data.movesById.values.first(), false).stats.hp
    fun left(h: DuelHit?, target: Side) = h?.let { (100 - it.mean * 100 / hp(target)).toInt().coerceAtLeast(0) } ?: 100
    Bout(
        d.mine?.let { Blow(it.moveId, if (d.order == Order.LAST) left(d.theirs, mine.side) else 100, it.uses) },
        d.theirs?.let { Blow(it.moveId, if (d.order == Order.FIRST) left(d.mine, theirs.side) else 100, it.uses) },
        d.order, d.matchup,
    )
}
