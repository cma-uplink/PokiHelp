package app.pokihelp.core.domain.pro.prep

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.feature.speed.Order

/** [catch]: why the move may not land this turn ("charges first"), to show with it. */
data class CalcCell(val moveId: String, val minPercent: Double, val maxPercent: Double, val ko: KoResult?, val badge: String, val kind: VerdictKind, val catch: String? = null)
data class SpeedCompare(val mine: Int, val theirs: Int, val order: Order) // Order from SpeedLogic, Trick Room off
/** [myHit]: my best move into the threat; [theirHit]: its best of its usage moves into me; ranges over its top 3 spreads when asked. */
data class MassRow(val threat: ThreatSet, val myHit: CalcCell?, val theirHit: CalcCell?, val speed: SpeedCompare)
data class MassOptions(val doubles: Boolean, val spreads: Int = 1, val countIntimidate: Boolean = true)
interface MassCalc { fun run(data: GameData, mine: TeamSlot, threats: List<ThreatSet>, options: MassOptions, checkCancel: () -> Unit = {}): List<MassRow> }
