package app.pokihelp.core.domain.pro.prep

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.speed.Order

/** [catch]: why the move may not land this turn ("charges first"), to show with it. */
data class CalcCell(val moveId: String, val minPercent: Double, val maxPercent: Double, val ko: KoResult?, val badge: String, val kind: VerdictKind, val catch: String? = null)
data class SpeedCompare(val mine: Int, val theirs: Int, val order: Order) // Order from SpeedLogic, Trick Room off
/** [myHit]: my best move into the threat; [theirHit]: its best of its usage moves into me; ranges over its top 3 spreads when asked. */
data class MassRow(val threat: ThreatSet, val myHit: CalcCell?, val theirHit: CalcCell?, val speed: SpeedCompare)
/**
 * [myAtkDrop], [theirAtkDrop], [mySpaDrop], [theirSpaDrop]: a −1 stage on that side's Attack (Intimidate) or Sp. Atk (Snarl) in
 * every row and spread, as that side's own ability takes it ([app.pokihelp.core.domain.damage.statDropBoosts]); "my" is the picked
 * Pokémon, "their" each threat. All off: the plain matchup. [abilityIntimidate]: each side's own Intimidate ability lowers the
 * other's Attack (the cheat sheet); Vs the meta leaves it off and says what it applies with the drops instead.
 */
data class MassOptions(
    val doubles: Boolean, val spreads: Int = 1,
    val myAtkDrop: Boolean = false, val theirAtkDrop: Boolean = false, val mySpaDrop: Boolean = false, val theirSpaDrop: Boolean = false,
    val abilityIntimidate: Boolean = false,
    // Icy Wind (Speed −1) and Parting Shot (Attack and Sp. Atk −1) on that side, through its ability like the others.
    val myIcyWind: Boolean = false, val theirIcyWind: Boolean = false, val myPartingShot: Boolean = false, val theirPartingShot: Boolean = false,
)

/** [side] as the mass calc runs it: its own Intimidate only with [MassOptions.abilityIntimidate], and the drops asked for that side ([mine] or theirs). */
fun MassOptions.applyTo(side: Side, mine: Boolean): Side = side.copy(
    intimidate = side.intimidate && abilityIntimidate,
    intimidated = if (if (mine) myAtkDrop else theirAtkDrop) 1 else 0,
    snarled = if (if (mine) mySpaDrop else theirSpaDrop) 1 else 0,
    icyWinds = if (if (mine) myIcyWind else theirIcyWind) 1 else 0,
    partingShots = if (if (mine) myPartingShot else theirPartingShot) 1 else 0,
)
interface MassCalc { fun run(data: GameData, mine: TeamSlot, threats: List<ThreatSet>, options: MassOptions, checkCancel: () -> Unit = {}): List<MassRow> }
