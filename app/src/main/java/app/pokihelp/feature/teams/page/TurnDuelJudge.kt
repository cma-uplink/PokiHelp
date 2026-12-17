package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.brain.Duel
import app.pokihelp.core.domain.brain.DuelHit
import app.pokihelp.core.domain.brain.Fighter
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.Field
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

/** The turn-by-turn duel of `core/domain/brain` on this page's terms. A side starts at its [Side.hpPercent]. */
fun turnDuel(data: GameData, mine: Threat, theirs: Threat, field: Field, trickRoom: Boolean = false, tailwind: Boolean = false): Bout {
    fun fighter(t: Threat, other: Side): Fighter {
        val moves = t.moves.filter { moveCatch(data, t.side, it, field) == null }.map(data.movesById::getValue) // charging on this field: no
        // attackerBattler only reads the move for a boost stepper, which is 0 here; it carries the side's HP.
        val battler: Battler = attackerBattler(data, t.side, data.movesById.values.first(), intimidates(data, other))
        return Fighter(battler, moves, t.side.item == "sitrusberry")
    }
    fun ability(s: Side) = abilityOf(s, data.speciesById.getValue(s.speciesId))
    val inputs = CalcInputs(mine.side, theirs.side, field)
    val d = Duel(data, fighter(mine, theirs.side), fighter(theirs, mine.side), field)
        .result(sideSpeed(data, inputs, mine.side, tailwind), sideSpeed(data, inputs, theirs.side, false), reversed = trickRoom) { m, isMine, hp ->
            (if (isMine) mine.side else theirs.side).let { s -> priorityOf(m, ability(s), hp * 100, if (groundedSide(data, s)) field.terrain else Terrain.NONE) } // Grassy Glide: grounded users only
        }
    fun hp(s: Side) = attackerBattler(data, s, data.movesById.values.first(), false).stats.hp
    fun left(h: DuelHit?, target: Side) = h?.let { (target.hpPercent - it.mean * 100 / hp(target)).toInt().coerceAtLeast(0) } ?: target.hpPercent
    return Bout(
        d.mine?.let { Blow(it.moveId, if (d.order == Order.LAST) left(d.theirs, mine.side) else mine.side.hpPercent, it.uses) },
        d.theirs?.let { Blow(it.moveId, if (d.order == Order.FIRST) left(d.mine, theirs.side) else theirs.side.hpPercent, it.uses) },
        d.decided, d.matchup, // the HP above is turn 1's; the order is the one that decides the duel
    )
}

val turnDuelJudge = DuelJudge { data, mine, theirs, field -> turnDuel(data, mine, theirs, field) }
