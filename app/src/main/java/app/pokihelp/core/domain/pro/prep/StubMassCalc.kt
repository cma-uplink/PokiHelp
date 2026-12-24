package app.pokihelp.core.domain.pro.prep

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.core.domain.damage.verdictKind
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import app.pokihelp.feature.speed.orderOf
import app.pokihelp.feature.teams.Hit
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.bestHit
import app.pokihelp.feature.teams.memberSide
import app.pokihelp.feature.teams.slotStats

/** PT0 stand-in (spec 5.8): [bestHit] both ways with each threat's top set, one spread; Intimidate and drops as [MassOptions.applyTo]. */
object StubMassCalc : MassCalc {
    override fun run(data: GameData, mine: TeamSlot, threats: List<ThreatSet>, options: MassOptions, checkCancel: () -> Unit): List<MassRow> {
        val me = Member.of(data, mine, options, mine = true) ?: return emptyList()
        return threats.mapNotNull { threat ->
            checkCancel()
            val them = Member.of(data, threat.slot, options, mine = false) ?: return@mapNotNull null
            MassRow(
                threat,
                myHit = bestHit(data, me.side, me.moves, them.side, options.doubles)?.cell(),
                theirHit = bestHit(data, them.side, them.moves, me.side, options.doubles)?.cell(),
                speed = SpeedCompare(me.speed, them.speed, orderOf(me.speed, them.speed, reversed = false)),
            )
        }
    }

    /** A slot as the calc sees it: its battle form, supported damaging moves and Speed (Scarf counted). */
    private class Member(val side: Side, val moves: List<String>, val speed: Int) {
        companion object {
            fun of(data: GameData, slot: TeamSlot, options: MassOptions, mine: Boolean): Member? {
                val species = battleSpecies(data, slot) ?: return null
                val stats = slotStats(data, slot, species) ?: return null
                val supported = moveOptions(data, species).filter { it.supported }.mapTo(HashSet()) { it.move.id }
                val side = options.applyTo(memberSide(data, slot, species), mine)
                return Member(side, slot.moves.filterNotNull().filter { it in supported }.distinct(), effectiveSpeed(stats.spe, SpeedMods(scarf = slot.item == "choicescarf")))
            }
        }
    }

    private fun Hit.cell() = CalcCell(move.id, damage.minPercent, damage.maxPercent, ko, badgeText(ko), verdictKind(ko), catch)
}
