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

/**
 * The turn-by-turn duel of `core/domain/brain` on this page's terms. A side starts at its [Side.hpPercent]. A blow's HP is the HP
 * its user acts with on turn 1; the order is the one on the turn that decides the duel, and when a priority move gets that turn
 * (Wood Hammer, then Grassy Glide first), the blow names that move, so the order line and the move agree.
 */
fun turnDuel(data: GameData, mine: Threat, theirs: Threat, field: Field, trickRoom: Boolean = false, tailwind: Boolean = false): Bout {
    val inputs = CalcInputs(mine.side, theirs.side, field)
    val (mySpeed, foeSpeed) = sideSpeed(data, inputs, mine.side, tailwind) to sideSpeed(data, inputs, theirs.side, false)
    fun fighter(t: Threat, other: Side, speed: Int): Fighter {
        val moves = t.moves.filter { moveCatch(data, t.side, it, field) == null }.map(data.movesById::getValue) // charging on this field: no
        // No stat stepper here (it would land on whichever stat this placeholder move uses); the foe's Intimidate and the side's HP stay.
        val battler: Battler = attackerBattler(data, t.side.copy(boost = 0), data.movesById.values.first(), intimidates(data, other), speed)
        return Fighter(battler, moves, t.side.item == "sitrusberry")
    }
    fun ability(s: Side) = abilityOf(s, data.speciesById.getValue(s.speciesId))
    val d = Duel(data, fighter(mine, theirs.side, mySpeed), fighter(theirs, mine.side, foeSpeed), field)
        .result(mySpeed, foeSpeed, reversed = trickRoom) { m, isMine, hp ->
            (if (isMine) mine.side else theirs.side).let { s -> priorityOf(m, ability(s), hp * 100, if (groundedSide(data, s)) field.terrain else Terrain.NONE) } // Grassy Glide: grounded users only
        }
    fun move(h: DuelHit, isMine: Boolean) = d.finish?.takeIf { (d.decided == Order.FIRST) == isMine }?.moveId ?: h.moveId
    return Bout(
        d.mine?.let { Blow(move(it, true), if (d.order == Order.LAST) d.theirs?.foeHp ?: mine.side.hpPercent else mine.side.hpPercent, it.uses) },
        d.theirs?.let { Blow(move(it, false), if (d.order == Order.FIRST) d.mine?.foeHp ?: theirs.side.hpPercent else theirs.side.hpPercent, it.uses) },
        d.decided, d.matchup,
    )
}

val turnDuelJudge = DuelJudge { data, mine, theirs, field -> turnDuel(data, mine, theirs, field) }
